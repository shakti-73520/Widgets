package com.example

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.DeviceTelemetryReader
import com.example.data.IconPackManager
import com.example.data.WidgetConfigStore
import com.example.model.WidgetCategory
import com.example.ui.screens.WidgetStudioScreen
import com.example.ui.theme.AtelierWidgetsTheme
import com.example.widget.AtelierLiveSyncController
import com.example.widget.AtelierWidgetUpdater
import com.example.widget.SmartLauncherBridge
import kotlinx.coroutines.delay

class WidgetConfigureActivity : ComponentActivity() {

    private var appWidgetId: Int = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setResult(RESULT_CANCELED)

        appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }

        val appWidgetManager = AppWidgetManager.getInstance(this)
        val explicitCategoryId = intent?.getStringExtra(EXTRA_CATEGORY_ID)
        val providerInfo = appWidgetManager.getAppWidgetInfo(appWidgetId)
        val category = if (explicitCategoryId != null) {
            WidgetCategory.fromId(explicitCategoryId)
        } else {
            SmartLauncherBridge.categoryForProviderClassName(providerInfo?.provider?.className)
        }

        val isVerticalProvider = providerInfo?.provider?.className?.endsWith("RecentAppsVerticalWidgetProvider") == true
        val initialConfig = WidgetConfigStore.loadWidgetConfig(
            context = this,
            appWidgetId = appWidgetId,
            fallbackCategory = category,
            fallbackVariantIndex = if (isVerticalProvider) 3 else 0
        )

        setContent {
            AtelierWidgetsTheme {
                var config by remember { mutableStateOf(initialConfig) }
                val startVertical = category == WidgetCategory.RECENT_APPS && (isVerticalProvider || initialConfig.variantIndex == 3)
                var previewW by remember { mutableIntStateOf(if (startVertical) 72 else category.defaultWidthDp) }
                var previewH by remember { mutableIntStateOf(if (startVertical) 268 else category.defaultHeightDp) }
                var iconVersion by remember { mutableIntStateOf(0) }
                var snapshot by remember {
                    mutableStateOf(DeviceTelemetryReader.readSnapshot(this@WidgetConfigureActivity, config.quoteIndex))
                }
                val lifecycleOwner = LocalLifecycleOwner.current

                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            DeviceTelemetryReader.invalidateUsageCache()
                            snapshot = DeviceTelemetryReader.readSnapshot(this@WidgetConfigureActivity, config.quoteIndex)
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                LaunchedEffect(config.quoteIndex) {
                    while (true) {
                        snapshot = DeviceTelemetryReader.readSnapshot(this@WidgetConfigureActivity, config.quoteIndex)
                        val now = System.currentTimeMillis()
                        delay((1000L - (now % 1000L) + 15L).coerceIn(100L, 1050L))
                    }
                }

                WidgetStudioScreen(
                    category = category,
                    config = config,
                    snapshot = snapshot,
                    previewWidthDp = previewW,
                    previewHeightDp = previewH,
                    primaryActionLabel = "Apply to Home Screen Widget",
                    isConfigureMode = true,
                    onBack = { finish() },
                    onConfigChange = { transform ->
                        val prevVariant = config.variantIndex
                        val next = transform(config)
                        config = next
                        if (category == WidgetCategory.RECENT_APPS) {
                            if (prevVariant != 3 && next.variantIndex == 3) {
                                previewW = 72
                                previewH = 268
                            } else if (prevVariant == 3 && next.variantIndex != 3) {
                                previewW = category.defaultWidthDp
                                previewH = category.defaultHeightDp
                            }
                        }
                    },
                    onPreviewSizeChange = { w, h ->
                        previewW = w
                        previewH = h
                    },
                    onPrimaryAction = {
                        WidgetConfigStore.saveWidgetConfig(this@WidgetConfigureActivity, appWidgetId, config)
                        AtelierWidgetUpdater.updateSingleWidget(
                            context = this@WidgetConfigureActivity,
                            appWidgetManager = appWidgetManager,
                            appWidgetId = appWidgetId,
                            category = category
                        )
                        AtelierWidgetUpdater.scheduleNextMinuteTick(this@WidgetConfigureActivity)
                        if (WidgetConfigStore.isLiveSyncEnabled(this@WidgetConfigureActivity)) {
                            AtelierLiveSyncController.startLiveSync(this@WidgetConfigureActivity, allowIdleKeepAlive = true)
                        }
                        val resultValue = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                        setResult(RESULT_OK, resultValue)
                        finish()
                    },
                    iconVersion = iconVersion,
                    onIconsChanged = {
                        IconPackManager.clearCaches()
                        iconVersion++
                        AtelierWidgetUpdater.refreshCategories(
                            this@WidgetConfigureActivity,
                            setOf(WidgetCategory.RECENT_APPS)
                        )
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_CATEGORY_ID = "extra_widget_category_id"
    }
}
