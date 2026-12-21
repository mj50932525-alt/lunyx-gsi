package com.example.ui.screens

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.GsiPlayer
import com.example.data.ProjectionMode
import com.example.data.Team
import com.example.data.VisualizerConfig
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusLive
import com.example.ui.theme.StatusWarning
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

private const val FIXED_WORLD_RANGE = 4000f

@Composable
fun TacticalCanvas(
    players: List<GsiPlayer>,
    config: VisualizerConfig,
    mapName: String,
    modifier: Modifier = Modifier
) {
    val namePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, android.graphics.Color.BLACK)
        }
    }
    val metaPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
            setShadowLayer(3f, 0f, 1f, android.graphics.Color.BLACK)
        }
    }
    val badgePaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textAlign = Paint.Align.LEFT
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        }
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0A0F17))
            .border(1.dp, BorderHairline, RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = "2D tactical spectator visualization for $mapName"
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w < 16f || h < 16f) return@Canvas

            val center = Offset(w * 0.5f, h * 0.5f)
            val density = this.density

            // Grid background
            val gridColor = Color(0xFF1A2436)
            val gridDivs = 8
            for (i in 1 until gridDivs) {
                val gx = (w * i) / gridDivs
                val gy = (h * i) / gridDivs
                drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
            }

            // Origin tactical rings
            val ringStroke = Stroke(
                width = 1.1f * density,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f))
            )
            drawCircle(
                color = Color(0xFF223047),
                radius = min(w, h) * 0.22f,
                center = center,
                style = ringStroke
            )
            drawCircle(
                color = Color(0xFF1E2B40),
                radius = min(w, h) * 0.39f,
                center = center,
                style = ringStroke
            )

            // Crosshair axes
            val axisColor = Color(0xFF2A3B54)
            drawLine(axisColor, Offset(center.x, 0f), Offset(center.x, h), strokeWidth = 1.4f)
            drawLine(axisColor, Offset(0f, center.y), Offset(w, center.y), strokeWidth = 1.4f)

            // Corner HUD telemetry stamps
            badgePaint.textSize = 10f * density
            badgePaint.color = Color(0xFF6B809C).toArgb()
            drawContext.canvas.nativeCanvas.drawText(
                "PROJ: ${config.projectionMode.label.uppercase()}",
                12f * density,
                18f * density,
                badgePaint
            )
            drawContext.canvas.nativeCanvas.drawText(
                "MAP: ${mapName.uppercase()}",
                12f * density,
                h - 10f * density,
                badgePaint
            )

            if (!config.espEnabled) {
                metaPaint.textSize = 12f * density
                metaPaint.color = Color(0xFF8FA1B8).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "VISUALIZATION PAUSED",
                    center.x,
                    center.y,
                    metaPaint
                )
                return@Canvas
            }

            val visible = players.filter { config.showDeadPlayers || it.health > 0 }
            if (visible.isEmpty()) {
                metaPaint.textSize = 12f * density
                metaPaint.color = Color(0xFF8FA1B8).toArgb()
                drawContext.canvas.nativeCanvas.drawText(
                    "WAITING FOR GSI SPECTATOR POSTS",
                    center.x,
                    center.y,
                    metaPaint
                )
                return@Canvas
            }

            // World-to-screen projection
            var minX = -FIXED_WORLD_RANGE * 0.5f
            var maxX = FIXED_WORLD_RANGE * 0.5f
            var minY = -FIXED_WORLD_RANGE * 0.5f
            var maxY = FIXED_WORLD_RANGE * 0.5f

            if (config.projectionMode == ProjectionMode.AUTO_FIT) {
                minX = visible.minOf { it.x }
                maxX = visible.maxOf { it.x }
                minY = visible.minOf { it.y }
                maxY = visible.maxOf { it.y }
                val spanX = max(600f, (maxX - minX) * 1.25f)
                val spanY = max(600f, (maxY - minY) * 1.25f)
                val cx = (minX + maxX) * 0.5f
                val cy = (minY + maxY) * 0.5f
                minX = cx - spanX * 0.5f
                maxX = cx + spanX * 0.5f
                minY = cy - spanY * 0.5f
                maxY = cy + spanY * 0.5f
            }

            val innerPad = 40f * density
            val usableW = max(1f, w - innerPad * 2f)
            val usableH = max(1f, h - innerPad * 2f)
            val scale = min(usableW / max(1f, maxX - minX), usableH / max(1f, maxY - minY))
            val midX = (minX + maxX) * 0.5f
            val midY = (minY + maxY) * 0.5f

            val lineAnchor = Offset(center.x, h - 10f * density)
            val halfBox = (config.boxSize * 0.5f) * density
            val strokePx = config.lineThickness * density

            // Pass 1: Line ESP markers underneath boxes
            if (config.lineEsp) {
                visible.forEach { player ->
                    val screen = Offset(
                        center.x + (player.x - midX) * scale,
                        center.y - (player.y - midY) * scale
                    )
                    val base = when (player.team) {
                        Team.CT -> config.ctColor
                        Team.T -> config.tColor
                        Team.UNKNOWN -> Color(0xFFA8B5C8)
                    }
                    val alpha = if (player.health > 0) 0.45f else 0.16f
                    drawLine(
                        color = base.copy(alpha = alpha),
                        start = lineAnchor,
                        end = screen,
                        strokeWidth = strokePx
                    )
                }
            }

            // Pass 2: Boxes, facing vectors, pips, names, health
            visible.forEach { player ->
                val screen = Offset(
                    center.x + (player.x - midX) * scale,
                    center.y - (player.y - midY) * scale
                )
                val alive = player.health > 0
                val base = when (player.team) {
                    Team.CT -> config.ctColor
                    Team.T -> config.tColor
                    Team.UNKNOWN -> Color(0xFFA8B5C8)
                }
                val color = if (alive) base else base.copy(alpha = 0.35f)

                if (config.boxEsp) {
                    drawCornerBox(
                        center = screen,
                        halfSize = halfBox,
                        color = color,
                        thickness = max(1.4f * density, strokePx)
                    )
                } else {
                    drawCircle(color = color, radius = 5.5f * density, center = screen)
                }

                // Facing vector tick
                val fwdLen = hypot(player.forwardX, player.forwardY)
                if (alive && fwdLen > 0.05f) {
                    val nx = player.forwardX / fwdLen
                    val ny = player.forwardY / fwdLen
                    val tip = Offset(
                        screen.x + nx * (halfBox + 9f * density),
                        screen.y - ny * (halfBox + 9f * density)
                    )
                    drawLine(color, screen, tip, strokeWidth = 1.6f * density)
                }

                // Center pip
                drawCircle(
                    color = if (alive) Color.White.copy(alpha = 0.92f) else Color.White.copy(alpha = 0.35f),
                    radius = 2.4f * density,
                    center = screen
                )

                // Player name
                if (config.showNames) {
                    namePaint.textSize = 10.5f * density
                    namePaint.color = if (alive) Color(0xFFEAF0F8).toArgb() else Color(0xFF7D8FA8).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        player.name,
                        screen.x,
                        screen.y - halfBox - 5f * density,
                        namePaint
                    )
                }

                // Health bar & numeric HP
                if (config.showHealth) {
                    val barW = max(30f * density, halfBox * 2f + 8f * density)
                    val barH = 4f * density
                    val barTop = screen.y + halfBox + 5f * density
                    val ratio = (player.health / 100f).coerceIn(0f, 1f)
                    val hpColor = when {
                        player.health <= 25 -> StatusError
                        player.health <= 55 -> StatusWarning
                        else -> StatusLive
                    }
                    drawRoundRect(
                        color = Color(0xFF0E1522),
                        topLeft = Offset(screen.x - barW * 0.5f, barTop),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(2f * density)
                    )
                    if (ratio > 0f) {
                        drawRoundRect(
                            color = hpColor,
                            topLeft = Offset(screen.x - barW * 0.5f, barTop),
                            size = Size(barW * ratio, barH),
                            cornerRadius = CornerRadius(2f * density)
                        )
                    }
                    metaPaint.textSize = 9f * density
                    metaPaint.color = Color(0xFFB3C3D8).toArgb()
                    drawContext.canvas.nativeCanvas.drawText(
                        "${player.health} HP",
                        screen.x,
                        barTop + barH + 9.5f * density,
                        metaPaint
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawCornerBox(
    center: Offset,
    halfSize: Float,
    color: Color,
    thickness: Float
) {
    val x0 = center.x - halfSize
    val y0 = center.y - halfSize
    val x1 = center.x + halfSize
    val y1 = center.y + halfSize
    val corner = max(5f * density, halfSize * 0.52f)

    // Translucent fill & hairline box outline
    drawRect(
        color = color.copy(alpha = 0.12f),
        topLeft = Offset(x0, y0),
        size = Size(halfSize * 2f, halfSize * 2f)
    )
    drawRect(
        color = color.copy(alpha = 0.34f),
        topLeft = Offset(x0, y0),
        size = Size(halfSize * 2f, halfSize * 2f),
        style = Stroke(width = 1f * density)
    )

    // Corner brackets
    drawLine(color, Offset(x0, y0), Offset(x0 + corner, y0), thickness)
    drawLine(color, Offset(x0, y0), Offset(x0, y0 + corner), thickness)
    drawLine(color, Offset(x1, y0), Offset(x1 - corner, y0), thickness)
    drawLine(color, Offset(x1, y0), Offset(x1, y0 + corner), thickness)
    drawLine(color, Offset(x0, y1), Offset(x0 + corner, y1), thickness)
    drawLine(color, Offset(x0, y1), Offset(x0, y1 - corner), thickness)
    drawLine(color, Offset(x1, y1), Offset(x1 - corner, y1), thickness)
    drawLine(color, Offset(x1, y1), Offset(x1, y1 - corner), thickness)
}
