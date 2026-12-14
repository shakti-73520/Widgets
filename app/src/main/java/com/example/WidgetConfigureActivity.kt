package com.example

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.DeviceTelemetryReader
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

        val initialConfig = WidgetConfigStore.loadWidgetConfig(this, appWidgetId, category)

        setContent {
            AtelierWidgetsTheme {
                var config by remember { mutableStateOf(initialConfig) }
                var previewW by remember { mutableIntStateOf(category.defaultWidthDp) }
                var previewH by remember { mutableIntStateOf(category.defaultHeightDp) }
                var snapshot by remember {
                    mutableStateOf(DeviceTelemetryReader.readSnapshot(this@WidgetConfigureActivity, config.quoteIndex))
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
                    onConfigChange = { transform -> config = transform(config) },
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
                    }
                )
            }
        }
    }

    companion object {
        const val EXTRA_CATEGORY_ID = "extra_widget_category_id"
    }
}
