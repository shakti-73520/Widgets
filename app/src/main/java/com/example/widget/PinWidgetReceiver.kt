package com.example.widget

import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.WidgetConfigStore
import com.example.model.CountdownFormat
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme

class PinWidgetReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_WIDGET_PINNED) return
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val customStaticId = intent.getStringExtra(EXTRA_CUSTOM_STATIC_ID)
        if (customStaticId != null) {
            val rotation = intent.getFloatExtra(EXTRA_CUSTOM_STATIC_ROTATION, 0f)
            val token = intent.getLongExtra(EXTRA_CUSTOM_STATIC_TOKEN, System.currentTimeMillis())
            if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                WidgetConfigStore.saveCustomStaticWidget(context, appWidgetId, customStaticId, rotation, token)
                com.example.data.UserCustomWidgetStore.bakePinnedInstancePng(
                    context = context,
                    appWidgetId = appWidgetId,
                    customId = customStaticId,
                    rotationDegrees = rotation,
                    token = token
                )
                AtelierWidgetUpdater.updateCustomStaticWidget(
                    context = context,
                    appWidgetManager = AppWidgetManager.getInstance(context),
                    appWidgetId = appWidgetId
                )
            }
            return
        }

        val category = WidgetCategory.fromId(intent.getStringExtra(EXTRA_CATEGORY_ID))
        val config = WidgetConfig(
            theme = WidgetTheme.fromId(intent.getStringExtra(EXTRA_THEME_ID)),
            variantIndex = intent.getIntExtra(EXTRA_VARIANT_INDEX, 0).coerceIn(0, 2),
            use24Hour = intent.getBooleanExtra(EXTRA_USE_24H, false),
            showSeconds = intent.getBooleanExtra(EXTRA_SHOW_SECONDS, false),
            showDetailRow = intent.getBooleanExtra(EXTRA_SHOW_DETAIL, true),
            cornerRadiusFactor = intent.getFloatExtra(EXTRA_CORNER_FACTOR, 0.65f),
            surfaceOpacity = intent.getFloatExtra(EXTRA_OPACITY, 1.0f),
            quoteIndex = intent.getIntExtra(EXTRA_QUOTE_INDEX, 0),
            countdownTitle = intent.getStringExtra(EXTRA_COUNTDOWN_TITLE)?.takeIf { it.isNotBlank() } ?: "NEET",
            countdownTargetDate = intent.getStringExtra(EXTRA_COUNTDOWN_DATE)?.takeIf { it.isNotBlank() } ?: "2027-05-02",
            countdownFormat = CountdownFormat.fromId(intent.getStringExtra(EXTRA_COUNTDOWN_FORMAT))
        )

        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            WidgetConfigStore.saveWidgetConfig(context, appWidgetId, config)
            AtelierWidgetUpdater.updateSingleWidget(
                context = context,
                appWidgetManager = AppWidgetManager.getInstance(context),
                appWidgetId = appWidgetId,
                category = category
            )
            AtelierWidgetUpdater.scheduleNextMinuteTick(context)
            AtelierLiveSyncController.ensureRunningIfEnabled(context, fromForeground = false)
        }
    }

    companion object {
        const val ACTION_WIDGET_PINNED = "com.example.action.ATELIER_WIDGET_PINNED"
        const val EXTRA_CATEGORY_ID = "extra_category_id"
        const val EXTRA_THEME_ID = "extra_theme_id"
        const val EXTRA_VARIANT_INDEX = "extra_variant_index"
        const val EXTRA_USE_24H = "extra_use_24h"
        const val EXTRA_SHOW_SECONDS = "extra_show_seconds"
        const val EXTRA_SHOW_DETAIL = "extra_show_detail"
        const val EXTRA_CORNER_FACTOR = "extra_corner_factor"
        const val EXTRA_OPACITY = "extra_opacity"
        const val EXTRA_QUOTE_INDEX = "extra_quote_index"
        const val EXTRA_COUNTDOWN_TITLE = "extra_countdown_title"
        const val EXTRA_COUNTDOWN_DATE = "extra_countdown_date"
        const val EXTRA_COUNTDOWN_FORMAT = "extra_countdown_format"
        const val EXTRA_CUSTOM_STATIC_ID = "extra_custom_static_id"
        const val EXTRA_CUSTOM_STATIC_ROTATION = "extra_custom_static_rotation"
        const val EXTRA_CUSTOM_STATIC_TOKEN = "extra_custom_static_token"
    }
}
