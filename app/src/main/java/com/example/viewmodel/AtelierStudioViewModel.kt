package com.example.viewmodel

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.DeviceTelemetryReader
import com.example.data.IconPackManager
import com.example.data.RecentAppsEngine
import com.example.data.UserCustomStaticWidget
import com.example.data.UserCustomWidgetStore
import com.example.model.CountdownFormat
import com.example.model.CustomStaticWidget
import com.example.model.LiveDeviceSnapshot
import com.example.model.ThemeFamily
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import com.example.widget.AtelierLiveSyncController
import com.example.widget.AtelierWidgetUpdater
import com.example.widget.LauncherStatus
import com.example.widget.LiveSyncDiagnostics
import com.example.widget.PinRequestOutcome
import com.example.widget.SmartLauncherBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StudioTab(val label: String) {
    GALLERY("Gallery"),
    COLLECTIONS("Themes"),
    CUSTOM("Custom"),
    ICON_PACK("Icons"),
    WALLPAPERS("Walls"),
    LAUNCHER("SL6 Hub")
}

data class StudioUiState(
    val activeTab: StudioTab = StudioTab.GALLERY,
    val selectedCategoryFilter: WidgetCategory? = null,
    val activeGlobalTheme: WidgetTheme = WidgetTheme.ROYAL_HELM,
    val lastAtelierClassicTheme: WidgetTheme = WidgetTheme.HOROLOGIUM,
    val galleryVariants: Map<WidgetCategory, Int> = WidgetCategory.entries.associateWith { 0 },
    val defaultCountdownTitle: String = "NEET",
    val defaultCountdownDate: String = "2027-05-02",
    val defaultCountdownFormat: CountdownFormat = CountdownFormat.DAYS,
    val defaultRecentAppCount: Int = 5,
    val iconVersion: Int = 0,
    val userCustomWidgets: List<UserCustomStaticWidget> = emptyList(),
    val hiddenBuiltInCustomIds: Set<String> = emptySet(),
    val studioCategory: WidgetCategory? = null,
    val studioConfig: WidgetConfig = WidgetConfig(),
    val previewWidthDp: Int = 330,
    val previewHeightDp: Int = 208,
    val snapshot: LiveDeviceSnapshot,
    val launcherStatus: LauncherStatus,
    val liveSync: LiveSyncDiagnostics,
    val placedWidgetCount: Int = 0,
    val snackbarMessage: String? = null
)

class AtelierStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(
        StudioUiState(
            userCustomWidgets = UserCustomWidgetStore.loadAll(application),
            hiddenBuiltInCustomIds = UserCustomWidgetStore.hiddenBuiltInIds(application),
            snapshot = DeviceTelemetryReader.readSnapshot(application, 0),
            launcherStatus = SmartLauncherBridge.inspectLauncher(application),
            liveSync = AtelierLiveSyncController.inspect(application),
            placedWidgetCount = AtelierWidgetUpdater.countPlacedWidgets(application)
        )
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private val instantTelemetryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            refreshTelemetry()
        }
    }
    private var receiverRegistered = false

    init {
        val ctx = getApplication<Application>()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        try {
            ContextCompat.registerReceiver(ctx, instantTelemetryReceiver, filter, ContextCompat.RECEIVER_EXPORTED)
            receiverRegistered = true
        } catch (_: Exception) {
            // Fallback to 1-second coroutine loop
        }

        // Wall-clock-aligned 1-second live telemetry loop so previews sync sec-to-sec
        viewModelScope.launch {
            while (isActive) {
                val now = System.currentTimeMillis()
                val sleepMs = (1000L - (now % 1000L) + 15L).coerceIn(100L, 1050L)
                delay(sleepMs)
                refreshTelemetry()
            }
        }

        // Observe live sync service running state and tick timestamp immediately
        viewModelScope.launch {
            combine(
                AtelierLiveSyncController.isServiceRunning,
                AtelierLiveSyncController.lastSyncTimestampMs
            ) { _, _ -> Unit }.collect {
                val appCtx = getApplication<Application>()
                _uiState.update { current ->
                    current.copy(liveSync = AtelierLiveSyncController.inspect(appCtx))
                }
            }
        }
    }

    override fun onCleared() {
        if (receiverRegistered) {
            try {
                getApplication<Application>().unregisterReceiver(instantTelemetryReceiver)
            } catch (_: IllegalArgumentException) {
                // Already unregistered
            }
            receiverRegistered = false
        }
        super.onCleared()
    }

    fun refreshTelemetry() {
        val ctx = getApplication<Application>()
        _uiState.update { current ->
            current.copy(
                snapshot = DeviceTelemetryReader.readSnapshot(ctx, current.studioConfig.quoteIndex),
                launcherStatus = SmartLauncherBridge.inspectLauncher(ctx),
                liveSync = AtelierLiveSyncController.inspect(ctx),
                placedWidgetCount = AtelierWidgetUpdater.countPlacedWidgets(ctx)
            )
        }
    }

    fun onAppResumed() {
        val ctx = getApplication<Application>()
        DeviceTelemetryReader.invalidateUsageCache()
        AtelierLiveSyncController.ensureRunningIfEnabled(ctx, fromForeground = true)
        refreshTelemetry()
    }

    fun notifyIconsChanged() {
        val ctx = getApplication<Application>()
        IconPackManager.clearCaches()
        AtelierWidgetUpdater.refreshCategories(ctx, setOf(WidgetCategory.RECENT_APPS))
        _uiState.update { it.copy(iconVersion = it.iconVersion + 1) }
    }

    fun openUsageAccessSettings() {
        val ctx = getApplication<Application>()
        val opened = RecentAppsEngine.openUsageAccessSettings(ctx)
        if (!opened) {
            _uiState.update {
                it.copy(snackbarMessage = "Open Android Settings -> Special app access -> Usage access -> Atelier Widgets.")
            }
        }
    }

    fun toggleLiveSync(enabled: Boolean) {
        val ctx = getApplication<Application>()
        if (enabled) {
            val started = AtelierLiveSyncController.startLiveSync(ctx, allowIdleKeepAlive = true)
            AtelierWidgetUpdater.refreshAllWidgets(ctx)
            _uiState.update {
                it.copy(
                    liveSync = AtelierLiveSyncController.inspect(ctx),
                    snackbarMessage = if (started) {
                        "Live 1s Sync Engine started. Clock, battery, and telemetry now sync in real time."
                    } else {
                        "Live Sync enabled with exact-alarm fallback."
                    }
                )
            }
        } else {
            AtelierLiveSyncController.stopLiveSync(ctx)
            _uiState.update {
                it.copy(
                    liveSync = AtelierLiveSyncController.inspect(ctx),
                    snackbarMessage = "Live 1s Sync Engine paused. Standard alarm refresh remains active."
                )
            }
        }
    }

    fun openBatteryUnrestrictedSettings() {
        val ctx = getApplication<Application>()
        val opened = AtelierLiveSyncController.openBatteryOptimizationSettings(ctx)
        if (!opened) {
            _uiState.update {
                it.copy(snackbarMessage = "Open Android Settings -> Apps -> Atelier Widgets -> Battery -> Unrestricted.")
            }
        }
    }

    fun openExactAlarmSettings() {
        val ctx = getApplication<Application>()
        val opened = AtelierLiveSyncController.openExactAlarmSettings(ctx)
        if (!opened) {
            _uiState.update {
                it.copy(snackbarMessage = "Exact alarm precision is already managed automatically on your Android version.")
            }
        }
    }

    fun selectTab(tab: StudioTab) {
        _uiState.update { it.copy(activeTab = tab) }
        refreshTelemetry()
    }

    fun selectCategoryFilter(category: WidgetCategory?) {
        _uiState.update { it.copy(selectedCategoryFilter = category) }
    }

    fun selectThemeFamily(family: ThemeFamily) {
        _uiState.update { current ->
            val targetTheme = if (family == ThemeFamily.ATELIER_CLASSIC) {
                current.lastAtelierClassicTheme
            } else {
                family.defaultTheme()
            }
            current.copy(
                activeGlobalTheme = targetTheme,
                studioConfig = current.studioConfig.copy(theme = targetTheme)
            )
        }
    }

    fun selectGlobalTheme(theme: WidgetTheme) {
        _uiState.update { current ->
            val rememberedClassic = if (theme.family == ThemeFamily.ATELIER_CLASSIC) {
                theme
            } else {
                current.lastAtelierClassicTheme
            }
            current.copy(
                activeGlobalTheme = theme,
                lastAtelierClassicTheme = rememberedClassic,
                studioConfig = current.studioConfig.copy(theme = theme)
            )
        }
    }

    fun selectGalleryVariant(category: WidgetCategory, variantIndex: Int) {
        _uiState.update { current ->
            val updated = current.galleryVariants.toMutableMap()
            updated[category] = variantIndex.coerceIn(0, category.variants.lastIndex.coerceAtLeast(0))
            current.copy(galleryVariants = updated)
        }
    }

    fun selectDefaultCountdownFormat(format: CountdownFormat) {
        _uiState.update { current ->
            current.copy(
                defaultCountdownFormat = format,
                studioConfig = current.studioConfig.copy(countdownFormat = format)
            )
        }
    }

    fun selectDefaultRecentAppCount(count: Int) {
        val clamped = count.coerceIn(3, 8)
        _uiState.update { current ->
            current.copy(
                defaultRecentAppCount = clamped,
                studioConfig = current.studioConfig.copy(recentAppCount = clamped)
            )
        }
    }

    fun openStudio(category: WidgetCategory, initialTheme: WidgetTheme? = null, initialVariant: Int? = null) {
        _uiState.update { current ->
            val theme = initialTheme ?: current.activeGlobalTheme
            val variant = (initialVariant ?: current.galleryVariants[category] ?: 0)
                .coerceIn(0, category.variants.lastIndex.coerceAtLeast(0))
            val isVerticalRecent = (category == WidgetCategory.RECENT_APPS && variant == 3)
            current.copy(
                studioCategory = category,
                studioConfig = current.studioConfig.copy(
                    theme = theme,
                    variantIndex = variant,
                    countdownTitle = current.defaultCountdownTitle,
                    countdownTargetDate = current.defaultCountdownDate,
                    countdownFormat = current.defaultCountdownFormat,
                    recentAppCount = current.defaultRecentAppCount
                ),
                previewWidthDp = if (isVerticalRecent) 72 else category.defaultWidthDp,
                previewHeightDp = if (isVerticalRecent) 268 else category.defaultHeightDp
            )
        }
    }

    fun closeStudio() {
        _uiState.update { it.copy(studioCategory = null) }
    }

    fun updateStudioConfig(transform: (WidgetConfig) -> WidgetConfig) {
        val ctx = getApplication<Application>()
        _uiState.update { current ->
            val prevVariant = current.studioConfig.variantIndex
            val next = transform(current.studioConfig)
            val updatedSnap = if (next.quoteIndex != current.studioConfig.quoteIndex) {
                DeviceTelemetryReader.readSnapshot(ctx, next.quoteIndex)
            } else {
                current.snapshot
            }
            val rememberedClassic = if (next.theme.family == ThemeFamily.ATELIER_CLASSIC) {
                next.theme
            } else {
                current.lastAtelierClassicTheme
            }
            val isRecent = current.studioCategory == WidgetCategory.RECENT_APPS
            val nextPreviewW = when {
                isRecent && prevVariant != 3 && next.variantIndex == 3 -> 72
                isRecent && prevVariant == 3 && next.variantIndex != 3 -> WidgetCategory.RECENT_APPS.defaultWidthDp
                else -> current.previewWidthDp
            }
            val nextPreviewH = when {
                isRecent && prevVariant != 3 && next.variantIndex == 3 -> 268
                isRecent && prevVariant == 3 && next.variantIndex != 3 -> WidgetCategory.RECENT_APPS.defaultHeightDp
                else -> current.previewHeightDp
            }
            current.copy(
                studioConfig = next,
                lastAtelierClassicTheme = rememberedClassic,
                defaultCountdownTitle = next.countdownTitle,
                defaultCountdownDate = next.countdownTargetDate,
                defaultCountdownFormat = next.countdownFormat,
                defaultRecentAppCount = next.recentAppCount,
                previewWidthDp = nextPreviewW,
                previewHeightDp = nextPreviewH,
                snapshot = updatedSnap
            )
        }
    }

    fun updatePreviewSize(widthDp: Int, heightDp: Int) {
        _uiState.update {
            it.copy(
                previewWidthDp = widthDp.coerceIn(48, 360),
                previewHeightDp = heightDp.coerceIn(44, 320)
            )
        }
    }

    fun requestPinToSmartLauncher(category: WidgetCategory, config: WidgetConfig) {
        val ctx = getApplication<Application>()
        val outcome = SmartLauncherBridge.requestPinWidget(ctx, category, config)
        val message = when (outcome) {
            is PinRequestOutcome.Requested ->
                "Sent ${category.shortTitle} (${config.theme.title}) to ${outcome.launcherName}. Live 1s sync armed."
            is PinRequestOutcome.Unsupported ->
                outcome.reason
        }
        _uiState.update {
            it.copy(
                snackbarMessage = message,
                liveSync = AtelierLiveSyncController.inspect(ctx),
                placedWidgetCount = AtelierWidgetUpdater.countPlacedWidgets(ctx)
            )
        }
    }

    fun requestPinCustomStaticWidget(item: CustomStaticWidget, rotationDegrees: Float = 0f) {
        val ctx = getApplication<Application>()
        val outcome = SmartLauncherBridge.requestPinCustomStaticWidget(ctx, item, rotationDegrees)
        val rotNote = if (rotationDegrees.toInt() != 0) " (${rotationDegrees.toInt()}°)" else ""
        val message = when (outcome) {
            is PinRequestOutcome.Requested ->
                "Sent ${item.title}$rotNote to ${outcome.launcherName}."
            is PinRequestOutcome.Unsupported ->
                outcome.reason
        }
        _uiState.update {
            it.copy(
                snackbarMessage = message,
                placedWidgetCount = AtelierWidgetUpdater.countPlacedWidgets(ctx)
            )
        }
    }

    fun deleteBuiltInCustomWidget(item: CustomStaticWidget) {
        val ctx = getApplication<Application>()
        UserCustomWidgetStore.hideBuiltIn(ctx, item.id)
        _uiState.update {
            it.copy(
                hiddenBuiltInCustomIds = UserCustomWidgetStore.hiddenBuiltInIds(ctx),
                snackbarMessage = "Removed ${item.title} from Custom tab. Pinned home widgets stay intact."
            )
        }
    }

    fun restoreBuiltInCustomWidgets() {
        val ctx = getApplication<Application>()
        UserCustomWidgetStore.restoreAllBuiltIns(ctx)
        _uiState.update {
            it.copy(
                hiddenBuiltInCustomIds = emptySet(),
                snackbarMessage = "Restored default signature plaques."
            )
        }
    }

    fun importAndSaveCustomWidget(
        bitmap: Bitmap,
        title: String,
        rotationDegrees: Float,
        pinImmediately: Boolean
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                UserCustomWidgetStore.importAndSave(ctx, bitmap, title, rotationDegrees)
            }
            if (saved == null) {
                _uiState.update { it.copy(snackbarMessage = "Failed to save custom transparent image.") }
                return@launch
            }
            val updatedList = withContext(Dispatchers.IO) { UserCustomWidgetStore.loadAll(ctx) }
            _uiState.update {
                it.copy(
                    userCustomWidgets = updatedList,
                    snackbarMessage = if (!pinImmediately) "Saved \"${saved.title}\" to Custom tab." else null
                )
            }
            if (pinImmediately) {
                requestPinUserCustomWidget(saved, rotationDegrees)
            }
        }
    }

    fun updateUserCustomWidget(
        id: String,
        rotationDegrees: Float,
        title: String,
        pinImmediately: Boolean
    ) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val updated = withContext(Dispatchers.IO) {
                UserCustomWidgetStore.updateRotationAndTitle(ctx, id, rotationDegrees, title)
            }
            val list = withContext(Dispatchers.IO) { UserCustomWidgetStore.loadAll(ctx) }
            _uiState.update {
                it.copy(
                    userCustomWidgets = list,
                    snackbarMessage = if (!pinImmediately && updated != null) {
                        "Saved \"${updated.title}\" (${updated.rotationDegrees.toInt()}°)."
                    } else null
                )
            }
            if (pinImmediately && updated != null) {
                requestPinUserCustomWidget(updated, rotationDegrees)
            }
        }
    }

    fun deleteUserCustomWidget(id: String) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { UserCustomWidgetStore.delete(ctx, id) }
            val list = withContext(Dispatchers.IO) { UserCustomWidgetStore.loadAll(ctx) }
            _uiState.update {
                it.copy(
                    userCustomWidgets = list,
                    snackbarMessage = "Deleted from Custom tab. Any copies pinned on your home screen remain intact."
                )
            }
        }
    }

    fun requestPinUserCustomWidget(item: UserCustomStaticWidget, rotationDegrees: Float = item.rotationDegrees) {
        val ctx = getApplication<Application>()
        val outcome = SmartLauncherBridge.requestPinUserCustomWidget(ctx, item, rotationDegrees)
        val message = when (outcome) {
            is PinRequestOutcome.Requested ->
                "Sent ${item.title} (${rotationDegrees.toInt()}°) to ${outcome.launcherName}."
            is PinRequestOutcome.Unsupported ->
                outcome.reason
        }
        _uiState.update {
            it.copy(
                snackbarMessage = message,
                placedWidgetCount = AtelierWidgetUpdater.countPlacedWidgets(ctx)
            )
        }
    }

    fun showSnackbarMessage(message: String) {
        _uiState.update { it.copy(snackbarMessage = message) }
    }

    fun refreshAllHomeWidgets() {
        val ctx = getApplication<Application>()
        AtelierWidgetUpdater.refreshAllWidgets(ctx)
        AtelierLiveSyncController.ensureRunningIfEnabled(ctx, fromForeground = true)
        refreshTelemetry()
        _uiState.update {
            it.copy(snackbarMessage = "Synced all placed widgets with live clock, battery, and RAM.")
        }
    }

    fun openSmartLauncher() {
        val ctx = getApplication<Application>()
        val launched = SmartLauncherBridge.openSmartLauncher(ctx)
        if (!launched) {
            _uiState.update {
                it.copy(snackbarMessage = "Could not open Smart Launcher 6 directly. Press Home to view your widgets.")
            }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
