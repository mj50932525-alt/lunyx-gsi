package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WifiTethering
import androidx.compose.material.icons.filled.WifiTetheringOff
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ConnectionMode
import com.example.data.GsiPlayer
import com.example.data.ProjectionMode
import com.example.data.Team
import com.example.data.VisualizerConfig
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusLive
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceElevated
import com.example.viewmodel.TelemetryUiState
import java.util.Locale

private val CtColorSwatches = listOf(
    Color(0xFF4DA6FF),
    Color(0xFF38BDF8),
    Color(0xFF2DD4BF),
    Color(0xFF818CF8),
    Color(0xFFE2E8F0)
)

private val TColorSwatches = listOf(
    Color(0xFFFFB347),
    Color(0xFFFB923C),
    Color(0xFFF87171),
    Color(0xFFFACC15),
    Color(0xFFF472B6)
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TacticalPreviewScreen(
    telemetry: TelemetryUiState,
    config: VisualizerConfig,
    onTogglePanel: () -> Unit,
    onToggleListener: () -> Unit,
    onEspEnabledChange: (Boolean) -> Unit,
    onLineEspChange: (Boolean) -> Unit,
    onBoxEspChange: (Boolean) -> Unit,
    onShowNamesChange: (Boolean) -> Unit,
    onShowHealthChange: (Boolean) -> Unit,
    onShowDeadChange: (Boolean) -> Unit,
    onCtColorChange: (Color) -> Unit,
    onTColorChange: (Color) -> Unit,
    onLineThicknessChange: (Float) -> Unit,
    onBoxSizeChange: (Float) -> Unit,
    onProjectionModeChange: (ProjectionMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val ctAlive = telemetry.players.count { it.team == Team.CT && it.health > 0 }
    val tAlive = telemetry.players.count { it.team == Team.T && it.health > 0 }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Status & Mode Strip
        item {
            ConnectionBanner(
                telemetry = telemetry,
                port = config.port,
                panelOpen = config.controlPanelOpen,
                onTogglePanel = onTogglePanel,
                onToggleListener = onToggleListener
            )
        }

        // Error banner if any
        if (!telemetry.lastError.isNullOrBlank()) {
            item {
                Surface(
                    color = StatusError.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = telemetry.lastError,
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
            }
        }

        // Score & Map pill row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = SurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = config.ctColor,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = telemetry.mapName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Surface(
                    color = SurfaceCard,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, BorderHairline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CT $ctAlive",
                            style = MaterialTheme.typography.labelLarge,
                            color = config.ctColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "VS",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "$tAlive T",
                            style = MaterialTheme.typography.labelLarge,
                            color = config.tColor,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Live 2D Tactical Canvas
        item {
            TacticalCanvas(
                players = telemetry.players,
                config = config,
                mapName = telemetry.mapName,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(310.dp)
                    .testTag("tactical_canvas")
            )
        }

        // Spectator roster quick strip
        if (telemetry.players.isNotEmpty()) {
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(telemetry.players, key = { it.steamId }) { player ->
                        RosterChip(player = player, ctColor = config.ctColor, tColor = config.tColor)
                    }
                }
            }
        }

        // Collapsible Control Panel (F8 shortcut mirrored!)
        item {
            AnimatedVisibility(
                visible = config.controlPanelOpen,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Surface(
                    color = SurfaceCard,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("control_panel_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Control Panel",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Mirrors Windows Dear ImGui controls · Shortcut F8",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                color = SurfaceElevated,
                                shape = RoundedCornerShape(6.dp),
                                border = BorderStroke(1.dp, BorderHairline)
                            ) {
                                Text(
                                    text = "F8",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = config.ctColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Master Enable switch
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Enable Visualization",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Show or pause the 2D tactical spectator markers",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.espEnabled,
                                onCheckedChange = onEspEnabledChange,
                                colors = SwitchDefaults.colors(checkedTrackColor = config.ctColor),
                                modifier = Modifier.testTag("toggle_esp_enabled")
                            )
                        }

                        HorizontalDivider(color = BorderHairline)

                        // Toggle chips
                        Text(
                            text = "OVERLAY MARKERS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            MarkerChip("Line ESP", config.lineEsp, config.ctColor, "toggle_line_esp") {
                                onLineEspChange(!config.lineEsp)
                            }
                            MarkerChip("Box ESP", config.boxEsp, config.ctColor, "toggle_box_esp") {
                                onBoxEspChange(!config.boxEsp)
                            }
                            MarkerChip("Names", config.showNames, config.ctColor, "toggle_names") {
                                onShowNamesChange(!config.showNames)
                            }
                            MarkerChip("Health", config.showHealth, config.ctColor, "toggle_health") {
                                onShowHealthChange(!config.showHealth)
                            }
                            MarkerChip("Eliminated", config.showDeadPlayers, config.tColor, "toggle_dead") {
                                onShowDeadChange(!config.showDeadPlayers)
                            }
                        }

                        HorizontalDivider(color = BorderHairline)

                        // Projection mode selector
                        Text(
                            text = "PROJECTION MODE",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("projection_selector")
                        ) {
                            ProjectionMode.entries.forEachIndexed { index, mode ->
                                SegmentedButton(
                                    selected = config.projectionMode == mode,
                                    onClick = { onProjectionModeChange(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(index, ProjectionMode.entries.size),
                                    colors = SegmentedButtonDefaults.colors(
                                        activeContainerColor = config.ctColor.copy(alpha = 0.2f),
                                        activeContentColor = config.ctColor,
                                        activeBorderColor = config.ctColor.copy(alpha = 0.55f)
                                    )
                                ) {
                                    Text(
                                        text = mode.label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            }
                        }

                        // Sliders
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Line Thickness",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = String.format(Locale.US, "%.1f px", config.lineThickness),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = config.ctColor
                                )
                            }
                            Slider(
                                value = config.lineThickness,
                                onValueChange = onLineThicknessChange,
                                valueRange = 1.0f..5.0f,
                                colors = SliderDefaults.colors(
                                    thumbColor = config.ctColor,
                                    activeTrackColor = config.ctColor
                                ),
                                modifier = Modifier.testTag("slider_line_thickness")
                            )
                        }

                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Box Size",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${config.boxSize.toInt()} px",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = config.ctColor
                                )
                            }
                            Slider(
                                value = config.boxSize,
                                onValueChange = onBoxSizeChange,
                                valueRange = 16f..64f,
                                colors = SliderDefaults.colors(
                                    thumbColor = config.ctColor,
                                    activeTrackColor = config.ctColor
                                ),
                                modifier = Modifier.testTag("slider_box_size")
                            )
                        }

                        HorizontalDivider(color = BorderHairline)

                        // Team color swatches
                        ColorSwatchRow(
                            label = "CT Team Color",
                            selected = config.ctColor,
                            swatches = CtColorSwatches,
                            onSelect = onCtColorChange
                        )
                        ColorSwatchRow(
                            label = "T Team Color",
                            selected = config.tColor,
                            swatches = TColorSwatches,
                            onSelect = onTColorChange
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectionBanner(
    telemetry: TelemetryUiState,
    port: Int,
    panelOpen: Boolean,
    onTogglePanel: () -> Unit,
    onToggleListener: () -> Unit
) {
    val (dotColor, statusText) = when (telemetry.connectionMode) {
        ConnectionMode.PREVIEW_SAMPLE -> StatusInfo to "PREVIEW · SAMPLE GSI"
        ConnectionMode.LIVE_LISTENING -> StatusWarning to "LISTENING :$port"
        ConnectionMode.LIVE_CONNECTED -> StatusLive to "LIVE :$port (${telemetry.packetsOk} PKT)"
        ConnectionMode.AUTH_ERROR -> StatusError to "AUTH ERROR (401)"
        ConnectionMode.SERVER_ERROR -> StatusError to "SERVER ERROR"
    }

    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Column {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (telemetry.listenerActive) "Accepting LAN POSTs on :$port"
                        else "Tap LAN icon to listen on :$port",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onToggleListener,
                    shape = RoundedCornerShape(10.dp),
                    color = if (telemetry.listenerActive) StatusLive.copy(alpha = 0.16f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (telemetry.listenerActive) StatusLive else BorderHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_listener_button")
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (telemetry.listenerActive) Icons.Filled.WifiTethering else Icons.Filled.WifiTetheringOff,
                            contentDescription = "Toggle local HTTP GSI listener",
                            tint = if (telemetry.listenerActive) StatusLive else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Surface(
                    onClick = onTogglePanel,
                    shape = RoundedCornerShape(10.dp),
                    color = if (panelOpen) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else SurfaceElevated,
                    border = BorderStroke(1.dp, if (panelOpen) MaterialTheme.colorScheme.primary else BorderHairline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_panel_button")
                ) {
                    Box(
                        modifier = Modifier.size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Toggle control panel (F8)",
                            tint = if (panelOpen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MarkerChip(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = {
            Text(text = label, style = MaterialTheme.typography.labelMedium)
        },
        leadingIcon = if (selected) {
            {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else null,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = accent.copy(alpha = 0.18f),
            selectedLabelColor = accent,
            selectedLeadingIconColor = accent
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = true,
            selected = selected,
            selectedBorderColor = accent.copy(alpha = 0.5f),
            borderColor = BorderHairline
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun RosterChip(
    player: GsiPlayer,
    ctColor: Color,
    tColor: Color
) {
    val teamCol = when (player.team) {
        Team.CT -> ctColor
        Team.T -> tColor
        Team.UNKNOWN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val alive = player.health > 0
    Surface(
        color = SurfaceCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, if (alive) teamCol.copy(alpha = 0.35f) else BorderHairline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(if (alive) teamCol else teamCol.copy(alpha = 0.3f))
            )
            Text(
                text = player.name,
                style = MaterialTheme.typography.labelMedium,
                color = if (alive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "${player.health}",
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    !alive -> MaterialTheme.colorScheme.onSurfaceVariant
                    player.health <= 25 -> StatusError
                    player.health <= 55 -> StatusWarning
                    else -> StatusLive
                }
            )
        }
    }
}

@Composable
private fun ColorSwatchRow(
    label: String,
    selected: Color,
    swatches: List<Color>,
    onSelect: (Color) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            swatches.forEach { swatch ->
                val isSelected = swatch == selected
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .clickable { onSelect(swatch) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(if (isSelected) 24.dp else 20.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) Color.White else Color.Black.copy(alpha = 0.35f),
                                shape = CircleShape
                            )
                    )
                }
            }
        }
    }
}
