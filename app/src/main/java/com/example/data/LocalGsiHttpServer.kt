package com.example.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.nio.charset.StandardCharsets

data class GsiUpdateEvent(
    val mapName: String,
    val mapPhase: String,
    val players: List<GsiPlayer>,
    val receivedAtMillis: Long
)

interface GsiListenerCallback {
    fun onListening(port: Int)
    fun onData(event: GsiUpdateEvent)
    fun onAuthRejected(message: String)
    fun onBadPayload(message: String)
    fun onError(message: String)
    fun onStopped()
}

class LocalGsiHttpServer {

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    fun start(
        scope: CoroutineScope,
        port: Int,
        expectedToken: String,
        callback: GsiListenerCallback
    ) {
        stop()
        acceptJob = scope.launch(Dispatchers.IO) {
            try {
                val socket = ServerSocket(port, 16, InetAddress.getByName("0.0.0.0"))
                socket.reuseAddress = true
                serverSocket = socket
                callback.onListening(port)

                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: SocketException) {
                        break
                    }
                    launch(Dispatchers.IO) {
                        handleClient(client, expectedToken, callback)
                    }
                }
            } catch (ex: Exception) {
                callback.onError(ex.message ?: "Failed to bind port $port")
            } finally {
                stopSocketOnly()
                callback.onStopped()
            }
        }
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        stopSocketOnly()
    }

    private fun stopSocketOnly() {
        try {
            serverSocket?.close()
        } catch (_: Exception) {
            // Ignore close errors
        } finally {
            serverSocket = null
        }
    }

    private fun handleClient(
        socket: Socket,
        expectedToken: String,
        callback: GsiListenerCallback
    ) {
        socket.soTimeout = 4000
        socket.use { s ->
            val input = BufferedInputStream(s.getInputStream())
            val output = BufferedOutputStream(s.getOutputStream())

            val headerBytes = ByteArrayOutputStream()
            var prev3 = 0
            var prev2 = 0
            var prev1 = 0
            while (headerBytes.size() < 16_384) {
                val b = input.read()
                if (b == -1) break
                headerBytes.write(b)
                if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                    break
                }
                prev3 = prev2
                prev2 = prev1
                prev1 = b
            }

            val headerText = headerBytes.toString(StandardCharsets.UTF_8.name())
            val lines = headerText.split("\r\n")
            if (lines.isEmpty()) return

            val requestLine = lines[0]
            if (requestLine.startsWith("GET /health")) {
                writeHttpResponse(output, 200, "OK", "LUNYX-GSI-OK")
                return
            }

            if (!requestLine.startsWith("POST ")) {
                writeHttpResponse(output, 405, "Method Not Allowed", "Use POST for GSI payloads")
                return
            }

            var contentLength = 0
            for (line in lines.drop(1)) {
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    contentLength = line.substringAfter(":").trim().toIntOrNull() ?: 0
                }
            }

            if (contentLength <= 0 || contentLength > 2 * 1024 * 1024) {
                writeHttpResponse(output, 400, "Bad Request", "Invalid Content-Length")
                return
            }

            val body = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(body, offset, contentLength - offset)
                if (read == -1) break
                offset += read
            }

            val jsonRaw = String(body, 0, offset, StandardCharsets.UTF_8)
            val json = try {
                JSONObject(jsonRaw)
            } catch (ex: Exception) {
                callback.onBadPayload("JSON parse error: ${ex.message}")
                writeHttpResponse(output, 400, "Bad Request", "Malformed JSON")
                return
            }

            if (expectedToken.isNotBlank()) {
                val incomingToken = json.optJSONObject("auth")?.optString("token").orEmpty()
                if (incomingToken != expectedToken) {
                    callback.onAuthRejected("401 Unauthorized: auth.token mismatch")
                    writeHttpResponse(output, 401, "Unauthorized", "Token mismatch")
                    return
                }
            }

            val mapObj = json.optJSONObject("map")
            val mapName = mapObj?.optString("name")?.ifBlank { "No active map" } ?: "No active map"
            val mapPhase = mapObj?.optString("phase")?.ifBlank { "-" } ?: "-"

            val players = mutableListOf<GsiPlayer>()
            val allPlayers = json.optJSONObject("allplayers")
            if (allPlayers != null) {
                val keys = allPlayers.keys()
                while (keys.hasNext()) {
                    val steamId = keys.next()
                    val p = allPlayers.optJSONObject(steamId) ?: continue
                    val name = p.optString("name", "Player")
                    val teamStr = p.optString("team", "")
                    val team = when (teamStr.uppercase()) {
                        "CT" -> Team.CT
                        "T" -> Team.T
                        else -> Team.UNKNOWN
                    }
                    val health = p.optJSONObject("state")?.optInt("health", 0)?.coerceIn(0, 100) ?: 0
                    val posParts = parseVec3(p.optString("position", ""))
                    val fwdParts = parseVec3(p.optString("forward", ""))
                    if (posParts != null) {
                        players.add(
                            GsiPlayer(
                                steamId = steamId,
                                name = name,
                                team = team,
                                health = health,
                                x = posParts.first,
                                y = posParts.second,
                                z = posParts.third,
                                forwardX = fwdParts?.first ?: 0f,
                                forwardY = fwdParts?.second ?: 0f
                            )
                        )
                    }
                }
            }

            callback.onData(
                GsiUpdateEvent(
                    mapName = mapName,
                    mapPhase = mapPhase,
                    players = players,
                    receivedAtMillis = System.currentTimeMillis()
                )
            )
            writeHttpResponse(output, 200, "OK", "OK")
        }
    }

    private fun parseVec3(raw: String): Triple<Float, Float, Float>? {
        val parts = raw.replace(",", " ").trim().split(Regex("\\s+"))
        if (parts.size < 3) return null
        val x = parts[0].toFloatOrNull() ?: return null
        val y = parts[1].toFloatOrNull() ?: return null
        val z = parts[2].toFloatOrNull() ?: return null
        return Triple(x, y, z)
    }

    private fun writeHttpResponse(
        output: BufferedOutputStream,
        code: Int,
        reason: String,
        body: String
    ) {
        val bodyBytes = body.toByteArray(StandardCharsets.UTF_8)
        val response = "HTTP/1.1 $code $reason\r\n" +
            "Content-Type: text/plain; charset=utf-8\r\n" +
            "Content-Length: ${bodyBytes.size}\r\n" +
            "Connection: close\r\n\r\n"
        output.write(response.toByteArray(StandardCharsets.US_ASCII))
        output.write(bodyBytes)
        output.flush()
    }
}
