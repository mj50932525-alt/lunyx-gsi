package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ZipPackager
import com.example.ui.screens.CodeViewerOverlay
import com.example.ui.screens.ExportBuildScreen
import com.example.ui.screens.ProjectFilesScreen
import com.example.ui.screens.TacticalPreviewScreen
import com.example.ui.theme.BgObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.LunyxTheme
import com.example.ui.theme.SurfaceDark
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.TeamCtDefault
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.viewmodel.AppTab
import com.example.viewmodel.LunyxViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: LunyxViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LunyxTheme {
                LunyxApp(viewModel = viewModel)
            }
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val destinations = listOf(
    NavDestination(
        tab = AppTab.TACTICAL,
        labelRes = R.string.tab_preview,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_tab_tactical"
    ),
    NavDestination(
        tab = AppTab.PROJECT,
        labelRes = R.string.tab_files,
        selectedIcon = Icons.Filled.FolderZip,
        unselectedIcon = Icons.Outlined.FolderZip,
        testTag = "nav_tab_project"
    ),
    NavDestination(
        tab = AppTab.EXPORT,
        labelRes = R.string.tab_build,
        selectedIcon = Icons.Filled.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_export"
    )
)

@Composable
private fun LunyxApp(viewModel: LunyxViewModel) {
    val context = LocalContext.current
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val config by viewModel.config.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val files by viewModel.generatedFiles.collectAsStateWithLifecycle()
    val selectedFile by viewModel.selectedFile.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val createZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        if (uri != null) {
            viewModel.exportZipToUri(context, uri)
        }
    }

    val triggerSaveZip = {
        val safeName = config.projectFolderName.trim().ifEmpty { "Lunyx-CS2-Spectator-ESP" }
            .replace(Regex("[^A-Za-z0-9._-]"), "-")
        createZipLauncher.launch("$safeName.zip")
    }

    val triggerShareZip = {
        viewModel.prepareShareZip(context) { zipFile ->
            val shareIntent = ZipPackager.buildShareIntent(context, zipFile)
            context.startActivity(Intent.createChooser(shareIntent, "Share ${zipFile.name}"))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgObsidian)
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown && event.key == Key.F8) {
                    viewModel.toggleControlPanel()
                    true
                } else false
            }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = BgObsidian,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (selectedFile == null) {
                        LunyxTopBar(
                            port = config.port,
                            isExporting = isExporting,
                            onQuickSaveZip = triggerSaveZip
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && selectedFile == null) {
                        NavigationBar(
                            containerColor = SurfaceDark,
                            tonalElevation = 0.dp
                        ) {
                            destinations.forEach { dest ->
                                val selected = activeTab == dest.tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = TeamCtDefault,
                                        selectedTextColor = TeamCtDefault,
                                        indicatorColor = TeamCtDefault.copy(alpha = 0.16f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && selectedFile == null) {
                        NavigationRail(
                            containerColor = SurfaceDark,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.size(12.dp))
                            destinations.forEach { dest ->
                                val selected = activeTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = TeamCtDefault,
                                        selectedTextColor = TeamCtDefault,
                                        indicatorColor = TeamCtDefault.copy(alpha = 0.16f),
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)

                        val openFile = selectedFile
                        if (openFile != null) {
                            CodeViewerOverlay(
                                file = openFile,
                                onClose = { viewModel.closeFileViewer() },
                                onCopied = { viewModel.emitMessage(it) },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Crossfade(
                                targetState = activeTab,
                                label = "tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    AppTab.TACTICAL -> TacticalPreviewScreen(
                                        telemetry = telemetry,
                                        config = config,
                                        onTogglePanel = viewModel::toggleControlPanel,
                                        onToggleListener = viewModel::toggleLocalHttpListener,
                                        onEspEnabledChange = viewModel::setEspEnabled,
                                        onLineEspChange = viewModel::setLineEsp,
                                        onBoxEspChange = viewModel::setBoxEsp,
                                        onShowNamesChange = viewModel::setShowNames,
                                        onShowHealthChange = viewModel::setShowHealth,
                                        onShowDeadChange = viewModel::setShowDeadPlayers,
                                        onCtColorChange = viewModel::setCtColor,
                                        onTColorChange = viewModel::setTColor,
                                        onLineThicknessChange = viewModel::setLineThickness,
                                        onBoxSizeChange = viewModel::setBoxSize,
                                        onProjectionModeChange = viewModel::setProjectionMode,
                                        modifier = contentModifier
                                    )

                                    AppTab.PROJECT -> ProjectFilesScreen(
                                        config = config,
                                        files = files,
                                        isExporting = isExporting,
                                        onOpenFile = viewModel::openFile,
                                        onSaveZip = triggerSaveZip,
                                        onShareZip = triggerShareZip,
                                        modifier = contentModifier
                                    )

                                    AppTab.EXPORT -> ExportBuildScreen(
                                        config = config,
                                        isExporting = isExporting,
                                        onFolderNameChange = viewModel::setProjectFolderName,
                                        onExeNameChange = viewModel::setExecutableName,
                                        onPortChange = viewModel::setPort,
                                        onTokenChange = viewModel::setAuthToken,
                                        onRegenerateToken = viewModel::regenerateToken,
                                        onSaveZip = triggerSaveZip,
                                        onShareZip = triggerShareZip,
                                        onCopyMessage = viewModel::emitMessage,
                                        modifier = contentModifier
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LunyxTopBar(
    port: Int,
    isExporting: Boolean,
    onQuickSaveZip: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().background(SurfaceDark)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = TeamCtDefault.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Radar,
                            contentDescription = null,
                            tint = TeamCtDefault,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "LUNYX GSI",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                    Text(
                        text = "CS2 Spectator Studio · C++17 / DX11 · :$port",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }

            IconButton(
                onClick = onQuickSaveZip,
                enabled = !isExporting,
                modifier = Modifier.testTag("topbar_save_zip_button")
            ) {
                Surface(
                    color = SurfaceElevated,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Box(
                        modifier = Modifier.size(36.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = stringResource(R.string.cd_save_zip),
                            tint = TeamCtDefault,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = BorderHairline)
    }
}
