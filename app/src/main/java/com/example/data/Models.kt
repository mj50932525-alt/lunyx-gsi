package com.example.data

import androidx.compose.ui.graphics.Color

enum class ProjectionMode(val label: String, val cppValue: Int) {
    AUTO_FIT("Auto-Fit", 0),
    FIXED_RANGE("Fixed 4000u", 1)
}

enum class Team(val label: String) {
    CT("CT"),
    T("T"),
    UNKNOWN("SPEC")
}

data class GsiPlayer(
    val steamId: String,
    val name: String,
    val team: Team,
    val health: Int,
    val x: Float,
    val y: Float,
    val z: Float,
    val forwardX: Float = 0f,
    val forwardY: Float = 0f
)

enum class ConnectionMode {
    PREVIEW_SAMPLE,
    LIVE_LISTENING,
    LIVE_CONNECTED,
    AUTH_ERROR,
    SERVER_ERROR
}

data class VisualizerConfig(
    val projectFolderName: String = "Lunyx-CS2-Spectator-ESP",
    val executableName: String = "LunyxCS2SpectatorESP",
    val port: Int = 3000,
    val authToken: String = "LUNYX-CS2-LOCAL-CHANGE-ME",
    val espEnabled: Boolean = true,
    val lineEsp: Boolean = true,
    val boxEsp: Boolean = true,
    val showNames: Boolean = true,
    val showHealth: Boolean = true,
    val showDeadPlayers: Boolean = false,
    val ctColor: Color = Color(0xFF4DA6FF),
    val tColor: Color = Color(0xFFFFB347),
    val lineThickness: Float = 1.8f,
    val boxSize: Float = 28f,
    val projectionMode: ProjectionMode = ProjectionMode.AUTO_FIT,
    val controlPanelOpen: Boolean = true
)

data class GeneratedFile(
    val relativePath: String,
    val fileName: String,
    val language: String,
    val description: String,
    val content: String
) {
    val byteSize: Int get() = content.toByteArray(Charsets.UTF_8).size
    val lineCount: Int get() = content.lines().size
}
