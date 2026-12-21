package com.example.viewmodel

import android.content.Context
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ConnectionMode
import com.example.data.GeneratedFile
import com.example.data.GsiListenerCallback
import com.example.data.GsiPlayer
import com.example.data.GsiUpdateEvent
import com.example.data.LocalGsiHttpServer
import com.example.data.ProjectGenerator
import com.example.data.ProjectionMode
import com.example.data.SampleTelemetry
import com.example.data.VisualizerConfig
import com.example.data.ZipPackager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

enum class AppTab(val route: String) {
    TACTICAL("tactical"),
    PROJECT("project"),
    EXPORT("export")
}

data class TelemetryUiState(
    val connectionMode: ConnectionMode = ConnectionMode.PREVIEW_SAMPLE,
    val mapName: String = SampleTelemetry.SAMPLE_MAP_NAME,
    val players: List<GsiPlayer> = SampleTelemetry.snapshot(0f),
    val packetsOk: Int = 0,
    val authErrors: Int = 0,
    val lastError: String? = null,
    val listenerActive: Boolean = false
)

class LunyxViewModel : ViewModel() {

    private val _activeTab = MutableStateFlow(AppTab.TACTICAL)
    val activeTab: StateFlow<AppTab> = _activeTab.asStateFlow()

    private val _config = MutableStateFlow(VisualizerConfig())
    val config: StateFlow<VisualizerConfig> = _config.asStateFlow()

    private val _telemetry = MutableStateFlow(TelemetryUiState())
    val telemetry: StateFlow<TelemetryUiState> = _telemetry.asStateFlow()

    private val _selectedFile = MutableStateFlow<GeneratedFile?>(null)
    val selectedFile: StateFlow<GeneratedFile?> = _selectedFile.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val generatedFiles: StateFlow<List<GeneratedFile>> = _config
        .map { ProjectGenerator.generateProjectFiles(it) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.Eagerly,
            initialValue = ProjectGenerator.generateProjectFiles(_config.value)
        )

    private val httpServer = LocalGsiHttpServer()

    init {
        startSamplePreviewTicker()
    }

    private fun startSamplePreviewTicker() {
        viewModelScope.launch {
            var t = 0f
            while (isActive) {
                if (!_telemetry.value.listenerActive) {
                    _telemetry.update { state ->
                        if (state.connectionMode == ConnectionMode.PREVIEW_SAMPLE) {
                            state.copy(
                                mapName = SampleTelemetry.SAMPLE_MAP_NAME,
                                players = SampleTelemetry.snapshot(t)
                            )
                        } else state
                    }
                    t += 0.08f
                }
                delay(80L)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        _activeTab.value = tab
    }

    fun openFile(file: GeneratedFile) {
        _selectedFile.value = file
    }

    fun closeFileViewer() {
        _selectedFile.value = null
    }

    fun toggleControlPanel() {
        _config.update { it.copy(controlPanelOpen = !it.controlPanelOpen) }
    }

    fun setEspEnabled(enabled: Boolean) {
        _config.update { it.copy(espEnabled = enabled) }
    }

    fun setLineEsp(enabled: Boolean) {
        _config.update { it.copy(lineEsp = enabled) }
    }

    fun setBoxEsp(enabled: Boolean) {
        _config.update { it.copy(boxEsp = enabled) }
    }

    fun setShowNames(enabled: Boolean) {
        _config.update { it.copy(showNames = enabled) }
    }

    fun setShowHealth(enabled: Boolean) {
        _config.update { it.copy(showHealth = enabled) }
    }

    fun setShowDeadPlayers(enabled: Boolean) {
        _config.update { it.copy(showDeadPlayers = enabled) }
    }

    fun setCtColor(color: Color) {
        _config.update { it.copy(ctColor = color) }
    }

    fun setTColor(color: Color) {
        _config.update { it.copy(tColor = color) }
    }

    fun setLineThickness(value: Float) {
        _config.update { it.copy(lineThickness = value.coerceIn(1f, 5f)) }
    }

    fun setBoxSize(value: Float) {
        _config.update { it.copy(boxSize = value.coerceIn(16f, 64f)) }
    }

    fun setProjectionMode(mode: ProjectionMode) {
        _config.update { it.copy(projectionMode = mode) }
    }

    fun setProjectFolderName(name: String) {
        _config.update { it.copy(projectFolderName = name) }
    }

    fun setExecutableName(name: String) {
        _config.update { it.copy(executableName = name) }
    }

    fun setPort(portText: String) {
        val parsed = portText.filter { it.isDigit() }.toIntOrNull()
        if (parsed != null) {
            _config.update { it.copy(port = parsed.coerceIn(1024, 65535)) }
        }
    }

    fun setAuthToken(token: String) {
        _config.update { it.copy(authToken = token) }
    }

    fun regenerateToken() {
        val random = UUID.randomUUID().toString().replace("-", "").take(16).uppercase()
        _config.update { it.copy(authToken = "LUNYX-$random") }
        _messages.tryEmit("Generated new GSI auth token.")
    }

    fun toggleLocalHttpListener() {
        if (_telemetry.value.listenerActive) {
            httpServer.stop()
            _telemetry.update {
                it.copy(
                    listenerActive = false,
                    connectionMode = ConnectionMode.PREVIEW_SAMPLE,
                    mapName = SampleTelemetry.SAMPLE_MAP_NAME,
                    lastError = null
                )
            }
            _messages.tryEmit("Switched back to Sample Preview mode.")
            return
        }

        val currentCfg = _config.value
        _telemetry.update {
            it.copy(
                listenerActive = true,
                connectionMode = ConnectionMode.LIVE_LISTENING,
                mapName = "Waiting for CS2...",
                players = emptyList(),
                lastError = null
            )
        }

        httpServer.start(
            scope = viewModelScope,
            port = currentCfg.port,
            expectedToken = currentCfg.authToken,
            callback = object : GsiListenerCallback {
                override fun onListening(port: Int) {
                    _telemetry.update {
                        it.copy(
                            connectionMode = ConnectionMode.LIVE_LISTENING,
                            lastError = null
                        )
                    }
                    _messages.tryEmit("HTTP GSI listener active on :$port")
                }

                override fun onData(event: GsiUpdateEvent) {
                    _telemetry.update {
                        it.copy(
                            connectionMode = ConnectionMode.LIVE_CONNECTED,
                            mapName = event.mapName,
                            players = event.players,
                            packetsOk = it.packetsOk + 1,
                            lastError = null
                        )
                    }
                }

                override fun onAuthRejected(message: String) {
                    _telemetry.update {
                        it.copy(
                            connectionMode = ConnectionMode.AUTH_ERROR,
                            authErrors = it.authErrors + 1,
                            lastError = message
                        )
                    }
                }

                override fun onBadPayload(message: String) {
                    _telemetry.update { it.copy(lastError = message) }
                }

                override fun onError(message: String) {
                    _telemetry.update {
                        it.copy(
                            listenerActive = false,
                            connectionMode = ConnectionMode.SERVER_ERROR,
                            lastError = message
                        )
                    }
                    _messages.tryEmit("Listener error: $message")
                }

                override fun onStopped() {
                    // Handled explicitly on toggle stop or error
                }
            }
        )
    }

    fun exportZipToUri(context: Context, uri: Uri) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val cfg = _config.value
                val files = generatedFiles.value
                val rawBytes = ZipPackager.writeZipToUri(context, uri, cfg.projectFolderName, files)
                _messages.tryEmit("Saved ${cfg.projectFolderName}.zip (${files.size} files, ${rawBytes / 1024} KB raw)")
            } catch (ex: Exception) {
                _messages.tryEmit("Export failed: ${ex.message ?: "Unknown error"}")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun prepareShareZip(context: Context, onReady: (File) -> Unit) {
        if (_isExporting.value) return
        viewModelScope.launch {
            _isExporting.value = true
            try {
                val cfg = _config.value
                val files = generatedFiles.value
                val zipFile = ZipPackager.createShareableZipFile(context, cfg.projectFolderName, files)
                onReady(zipFile)
            } catch (ex: Exception) {
                _messages.tryEmit("ZIP packaging failed: ${ex.message ?: "Unknown error"}")
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun emitMessage(msg: String) {
        _messages.tryEmit(msg)
    }

    override fun onCleared() {
        httpServer.stop()
        super.onCleared()
    }
}
