package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Interests
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Interests
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Wallpaper
import androidx.compose.material3.Icon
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.screens.CollectionsLookbookScreen
import com.example.ui.screens.CustomWidgetsScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.IconPackStudioScreen
import com.example.ui.screens.SmartLauncherHubScreen
import com.example.ui.screens.WallpapersScreen
import com.example.ui.screens.WidgetStudioScreen
import com.example.ui.theme.AtelierWidgetsTheme
import com.example.viewmodel.AtelierStudioViewModel
import com.example.viewmodel.StudioTab

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AtelierWidgetsTheme {
                AtelierAppRoot()
            }
        }
    }
}

@Composable
private fun AtelierAppRoot(
    viewModel: AtelierStudioViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // Foreground sync service starts regardless of notification permission result
        viewModel.toggleLiveSync(true)
    }

    val handleToggleLiveSync: (Boolean) -> Unit = { enabled ->
        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                viewModel.toggleLiveSync(true)
            } else {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            viewModel.toggleLiveSync(enabled)
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onAppResumed()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearSnackbar()
    }

    val studioCategory = state.studioCategory
    if (studioCategory != null) {
        WidgetStudioScreen(
            category = studioCategory,
            config = state.studioConfig,
            snapshot = state.snapshot,
            previewWidthDp = state.previewWidthDp,
            previewHeightDp = state.previewHeightDp,
            primaryActionLabel = if (state.launcherStatus.isSmartLauncherInstalled) {
                "Request Smart Launcher 6 to Add Widget"
            } else {
                "Pin Widget to Home Screen"
            },
            isConfigureMode = false,
            onBack = viewModel::closeStudio,
            onConfigChange = viewModel::updateStudioConfig,
            onPreviewSizeChange = viewModel::updatePreviewSize,
            onPrimaryAction = {
                viewModel.requestPinToSmartLauncher(studioCategory, state.studioConfig)
            },
            iconVersion = state.iconVersion,
            onIconsChanged = viewModel::notifyIconsChanged
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}"),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        StudioTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}"),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }
                }

                when (state.activeTab) {
                    StudioTab.GALLERY -> GalleryScreen(
                        state = state,
                        onSelectCategoryFilter = viewModel::selectCategoryFilter,
                        onSelectThemeFamily = viewModel::selectThemeFamily,
                        onSelectGlobalTheme = viewModel::selectGlobalTheme,
                        onSelectGalleryVariant = viewModel::selectGalleryVariant,
                        onSelectCountdownFormat = viewModel::selectDefaultCountdownFormat,
                        onSelectRecentAppCount = viewModel::selectDefaultRecentAppCount,
                        onOpenStudio = { category -> viewModel.openStudio(category) },
                        onQuickPin = { category, config ->
                            viewModel.requestPinToSmartLauncher(category, config)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    StudioTab.COLLECTIONS -> CollectionsLookbookScreen(
                        state = state,
                        onSelectColorFinish = viewModel::selectGlobalTheme,
                        onApplyThemeAndBrowse = { theme ->
                            viewModel.selectGlobalTheme(theme)
                            viewModel.selectTab(StudioTab.GALLERY)
                        },
                        onOpenStudioWithTheme = { category, theme ->
                            viewModel.openStudio(category, initialTheme = theme)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    StudioTab.CUSTOM -> CustomWidgetsScreen(
                        userCustomWidgets = state.userCustomWidgets,
                        hiddenBuiltInIds = state.hiddenBuiltInCustomIds,
                        onPinBuiltInStaticWidget = viewModel::requestPinCustomStaticWidget,
                        onDeleteBuiltInStaticWidget = viewModel::deleteBuiltInCustomWidget,
                        onRestoreBuiltInStaticWidgets = viewModel::restoreBuiltInCustomWidgets,
                        onImportAndSaveCustomWidget = viewModel::importAndSaveCustomWidget,
                        onUpdateUserCustomWidget = viewModel::updateUserCustomWidget,
                        onDeleteUserCustomWidget = viewModel::deleteUserCustomWidget,
                        onPinUserCustomWidget = viewModel::requestPinUserCustomWidget,
                        onShowMessage = viewModel::showSnackbarMessage,
                        modifier = Modifier.weight(1f)
                    )

                    StudioTab.ICON_PACK -> IconPackStudioScreen(
                        iconVersion = state.iconVersion,
                        onIconsChanged = viewModel::notifyIconsChanged,
                        onShowMessage = viewModel::showSnackbarMessage,
                        modifier = Modifier.weight(1f)
                    )

                    StudioTab.WALLPAPERS -> WallpapersScreen(
                        onShowMessage = viewModel::showSnackbarMessage,
                        modifier = Modifier.weight(1f)
                    )

                    StudioTab.LAUNCHER -> SmartLauncherHubScreen(
                        state = state,
                        onRefreshAllWidgets = viewModel::refreshAllHomeWidgets,
                        onOpenSmartLauncher = viewModel::openSmartLauncher,
                        onOpenStudio = { category -> viewModel.openStudio(category) },
                        onToggleLiveSync = handleToggleLiveSync,
                        onOpenBatterySettings = viewModel::openBatteryUnrestrictedSettings,
                        onOpenExactAlarmSettings = viewModel::openExactAlarmSettings,
                        onOpenUsageAccessSettings = viewModel::openUsageAccessSettings,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.GALLERY -> if (selected) Icons.Filled.GridView else Icons.Outlined.GridView
    StudioTab.COLLECTIONS -> if (selected) Icons.Filled.Palette else Icons.Outlined.Palette
    StudioTab.CUSTOM -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    StudioTab.ICON_PACK -> if (selected) Icons.Filled.Interests else Icons.Outlined.Interests
    StudioTab.WALLPAPERS -> if (selected) Icons.Filled.Wallpaper else Icons.Outlined.Wallpaper
    StudioTab.LAUNCHER -> if (selected) Icons.Filled.RocketLaunch else Icons.Outlined.RocketLaunch
}
