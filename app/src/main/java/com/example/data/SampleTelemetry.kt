package com.example.data

import kotlin.math.cos
import kotlin.math.sin

object SampleTelemetry {

    const val SAMPLE_MAP_NAME = "de_mirage"

    private data class SeedPlayer(
        val steamId: String,
        val name: String,
        val team: Team,
        val health: Int,
        val baseX: Float,
        val baseY: Float,
        val z: Float,
        val phase: Float,
        val radius: Float
    )

    private val seeds = listOf(
        SeedPlayer("76561198000000001", "Valkyrie", Team.CT, 100, -1480f, 620f, -120f, 0.2f, 110f),
        SeedPlayer("76561198000000002", "Kestrel", Team.CT, 74, -460f, -1120f, -168f, 1.4f, 160f),
        SeedPlayer("76561198000000003", "Cipher", Team.CT, 48, 220f, -210f, -104f, 2.7f, 140f),
        SeedPlayer("76561198000000004", "Rook", Team.CT, 100, -1240f, -150f, -168f, 4.0f, 120f),
        SeedPlayer("76561198000000005", "Pulse", Team.CT, 0, 560f, -1420f, -128f, 0.9f, 0f),

        SeedPlayer("76561198000000006", "Specter", Team.T, 100, 1260f, -680f, -168f, 0.8f, 170f),
        SeedPlayer("76561198000000007", "Viper", Team.T, 86, 840f, 520f, -128f, 2.1f, 130f),
        SeedPlayer("76561198000000008", "Nomad", Team.T, 22, -190f, 890f, -168f, 3.5f, 150f),
        SeedPlayer("76561198000000009", "Ash", Team.T, 61, 610f, -130f, -104f, 4.8f, 120f),
        SeedPlayer("76561198000000010", "Kodiak", Team.T, 0, -680f, 1180f, -128f, 1.0f, 0f)
    )

    fun snapshot(timeSeconds: Float): List<GsiPlayer> = seeds.map { seed ->
        if (seed.health <= 0) {
            GsiPlayer(
                steamId = seed.steamId,
                name = seed.name,
                team = seed.team,
                health = 0,
                x = seed.baseX,
                y = seed.baseY,
                z = seed.z
            )
        } else {
            val angle = timeSeconds * 0.55f + seed.phase
            val dx = cos(angle) * seed.radius
            val dy = sin(angle * 0.85f) * seed.radius
            val fx = -sin(angle)
            val fy = cos(angle * 0.85f)
            GsiPlayer(
                steamId = seed.steamId,
                name = seed.name,
                team = seed.team,
                health = seed.health,
                x = seed.baseX + dx,
                y = seed.baseY + dy,
                z = seed.z,
                forwardX = fx,
                forwardY = fy
            )
        }
    }
}
