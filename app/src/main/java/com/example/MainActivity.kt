package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StudioTab
import com.example.ui.MainUiState
import com.example.ui.MainViewModel
import com.example.ui.components.SavePresetDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoicesScreen
import com.example.ui.theme.VoiceStudioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel(
                factory = MainViewModel.factory(applicationContext)
            )
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            DisposableEffect(uiState.isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = if (uiState.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (uiState.isDarkTheme) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            VoiceStudioTheme(darkTheme = uiState.isDarkTheme) {
                VoiceStudioApp(
                    uiState = uiState,
                    viewModel = viewModel,
                )
            }
        }
    }
}

private data class NavDestination(
    val tab: StudioTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val NAV_DESTINATIONS = listOf(
    NavDestination(
        tab = StudioTab.STUDIO,
        labelRes = R.string.nav_studio,
        selectedIcon = Icons.Filled.GraphicEq,
        unselectedIcon = Icons.Outlined.GraphicEq,
        testTag = "nav_tab_studio",
    ),
    NavDestination(
        tab = StudioTab.VOICES,
        labelRes = R.string.nav_voices,
        selectedIcon = Icons.Filled.LibraryMusic,
        unselectedIcon = Icons.Outlined.LibraryMusic,
        testTag = "nav_tab_voices",
    ),
    NavDestination(
        tab = StudioTab.SETTINGS,
        labelRes = R.string.nav_settings,
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_tab_settings",
    ),
)

@Composable
fun VoiceStudioApp(
    uiState: MainUiState,
    viewModel: MainViewModel,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.consumeSnackbar()
        }
    }

    if (uiState.activeTab != StudioTab.STUDIO) {
        BackHandler {
            viewModel.selectTab(StudioTab.STUDIO)
        }
    }

    if (uiState.savePresetDialogVisible) {
        SavePresetDialog(
            formulaPreview = uiState.activeVoiceBadgeText,
            onDismiss = viewModel::dismissSavePresetDialog,
            onSave = viewModel::saveCurrentBlendPreset,
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                    ) {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavigationRail) {
                    NavigationRail {
                        NAV_DESTINATIONS.forEach { dest ->
                            val selected = uiState.activeTab == dest.tab
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label,
                                    )
                                },
                                label = { Text(label) },
                                modifier = Modifier.testTag(dest.testTag),
                            )
                        }
                    }
                }

                when (uiState.activeTab) {
                    StudioTab.STUDIO -> StudioScreen(
                        uiState = uiState,
                        onScriptChange = viewModel::updateScriptText,
                        onClearScript = viewModel::clearScriptText,
                        onPasteScript = viewModel::pasteScriptText,
                        onToggleBlending = viewModel::toggleBlending,
                        onToggleBlendingExpanded = viewModel::toggleBlendingExpanded,
                        onSelectSingleVoice = viewModel::selectSingleVoice,
                        onUpdateSlotVoice = viewModel::updateBlendSlotVoice,
                        onUpdateSlotWeight = viewModel::updateBlendSlotWeight,
                        onAddThirdVoice = viewModel::addThirdVoice,
                        onRemoveThirdVoice = viewModel::removeThirdVoice,
                        onOpenSavePreset = viewModel::openSavePresetDialog,
                        onUpdateSpeed = viewModel::updateSpeed,
                        onResetSpeed = viewModel::resetSpeed,
                        onGenerateAndPlay = viewModel::generateAndPlay,
                        onPause = viewModel::pausePlayback,
                        onStop = viewModel::stopPlayback,
                        onExportWav = viewModel::exportWav,
                        modifier = Modifier.fillMaxSize(),
                    )
                    StudioTab.VOICES -> VoicesScreen(
                        uiState = uiState,
                        onStartDownload = viewModel::startModelDownload,
                        onOpenSavePreset = viewModel::openSavePresetDialog,
                        onLoadPreset = viewModel::loadPreset,
                        onDeletePreset = viewModel::deletePreset,
                        onNavigateToStudio = { viewModel.selectTab(StudioTab.STUDIO) },
                        modifier = Modifier.fillMaxSize(),
                    )
                    StudioTab.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        onToggleDarkTheme = viewModel::setDarkTheme,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}
