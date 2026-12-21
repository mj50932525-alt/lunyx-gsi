package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.VisualizerConfig
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusLive
import com.example.ui.theme.SurfaceCard
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TeamCtDefault
import com.example.ui.theme.TeamTDefault
import com.example.ui.theme.TextPrimary

@Composable
fun ExportBuildScreen(
    config: VisualizerConfig,
    isExporting: Boolean,
    onFolderNameChange: (String) -> Unit,
    onExeNameChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onTokenChange: (String) -> Unit,
    onRegenerateToken: () -> Unit,
    onSaveZip: () -> Unit,
    onShareZip: () -> Unit,
    onCopyMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val buildCmd = "cd path\\to\\${config.projectFolderName}\ncmake -S . -B build -A x64\ncmake --build build --config Release"
    val cs2CfgPath = "...\\Steam\\steamapps\\common\\Counter-Strike Global Offensive\\game\\csgo\\cfg\\"

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Customizer Card
        item {
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Export Configuration",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "Changes update src/main.cpp, CMakeLists.txt, CFG files, and README.md inside your ZIP automatically.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = config.projectFolderName,
                        onValueChange = onFolderNameChange,
                        label = { Text("Project Folder Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_folder_name")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = config.executableName,
                            onValueChange = onExeNameChange,
                            label = { Text("Executable") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.5f)
                                .testTag("input_exe_name")
                        )
                        OutlinedTextField(
                            value = config.port.toString(),
                            onValueChange = onPortChange,
                            label = { Text("Port") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .weight(0.8f)
                                .testTag("input_port")
                        )
                    }

                    OutlinedTextField(
                        value = config.authToken,
                        onValueChange = onTokenChange,
                        label = { Text("GSI Auth Token") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = onRegenerateToken,
                                modifier = Modifier.testTag("regenerate_token_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "Generate random GSI auth token",
                                    tint = TeamCtDefault
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_auth_token")
                    )

                    HorizontalDivider(color = BorderHairline)

                    Text(
                        text = "Synced Defaults: ${config.projectionMode.label} · Line ${String.format(java.util.Locale.US, "%.1f", config.lineThickness)}px · Box ${config.boxSize.toInt()}px",
                        style = MaterialTheme.typography.labelMedium,
                        color = StatusLive
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = onSaveZip,
                            enabled = !isExporting,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = TeamCtDefault,
                                contentColor = BgObsidian
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_save_zip_button")
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Download ZIP", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onShareZip,
                            enabled = !isExporting,
                            border = BorderStroke(1.dp, BorderHairline),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("export_share_zip_button")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = "Share ZIP", tint = TextPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share", color = TextPrimary)
                        }
                    }
                }
            }
        }

        // Windows Build Guide
        item {
            Surface(
                color = SurfaceCard,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Terminal,
                            contentDescription = null,
                            tint = TeamTDefault,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Windows Build Instructions",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                    }

                    StepItem("1", "Install Visual Studio 2022 (Desktop development with C++), CMake 3.20+, and Git on PATH.")
                    StepItem("2", "Extract the ZIP and open x64 Native Tools Command Prompt for VS 2022.")

                    CopyableCommandBlock(
                        label = "CMAKE BUILD (RELEASE)",
                        command = buildCmd,
                        onCopied = { onCopyMessage("Build commands copied.") }
                    )

                    StepItem("3", "Copy cfg\\gamestate_integration_lunyx.cfg into your CS2 cfg folder:")

                    CopyableCommandBlock(
                        label = "CS2 CFG DIRECTORY",
                        command = cs2CfgPath,
                        onCopied = { onCopyMessage("CS2 cfg path copied.") }
                    )

                    StepItem("4", "Run build\\Release\\${config.executableName}.exe, launch CS2, and spectate a match. Press F8 to toggle the panel.")
                }
            }
        }

        // Troubleshooting Notes
        item {
            Surface(
                color = SurfaceDark,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "TROUBLESHOOTING",
                        style = MaterialTheme.typography.labelMedium,
                        color = TeamTDefault
                    )
                    Text(
                        text = "• No players: ensure the CFG filename matches gamestate_integration_*.cfg and you are spectating (allplayers_* is spectator-only).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• 401 Unauthorized: verify auth.token in the CFG matches g_token in src/main.cpp.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "• Port ${config.port} in use: close conflicting apps or update both kListenPort and the CFG URI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun StepItem(number: String, text: String) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            color = SurfaceElevated,
            shape = RoundedCornerShape(6.dp),
            border = BorderStroke(1.dp, BorderHairline)
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                color = TeamCtDefault,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

@Composable
private fun CopyableCommandBlock(
    label: String,
    command: String,
    onCopied: () -> Unit
) {
    val clipboard = LocalClipboardManager.current
    Surface(
        color = BgObsidian,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, BorderHairline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 10.dp, end = 4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                IconButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(command))
                        onCopied()
                    }
                ) {
                    Icon(
                        imageVector = Icons.Filled.ContentCopy,
                        contentDescription = "Copy $label",
                        tint = TeamCtDefault,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = command,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary,
                modifier = Modifier.padding(end = 10.dp)
            )
        }
    }
}
