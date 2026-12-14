package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.RemoteViews
import com.example.R
import com.example.data.DeviceTelemetryReader
import com.example.data.WidgetConfigStore
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.widget.render.WidgetCanvasRenderer

data class LauncherStatus(
    val isSmartLauncherInstalled: Boolean,
    val isSmartLauncherDefault: Boolean,
    val smartLauncherPackage: String?,
    val activeLauncherLabel: String,
    val supportsDirectPin: Boolean
)

sealed class PinRequestOutcome {
    data class Requested(val launcherName: String) : PinRequestOutcome()
    data class Unsupported(val reason: String) : PinRequestOutcome()
}

object SmartLauncherBridge {

    private val SMART_LAUNCHER_PACKAGES = listOf(
        "ginlemon.flowerfree",
        "ginlemon.flowerpro"
    )

    fun providerClassFor(
        category: WidgetCategory,
        variantIndex: Int = 0
    ): Class<out BaseAtelierWidgetProvider> = when (category) {
        WidgetCategory.CLOCK -> ClockWidgetProvider::class.java
        WidgetCategory.BATTERY -> BatteryWidgetProvider::class.java
        WidgetCategory.CALENDAR -> CalendarWidgetProvider::class.java
        WidgetCategory.TELEMETRY -> TelemetryWidgetProvider::class.java
        WidgetCategory.MANTRA -> MantraWidgetProvider::class.java
        WidgetCategory.COCKPIT -> CockpitWidgetProvider::class.java
        WidgetCategory.COUNTDOWN -> CountdownWidgetProvider::class.java
        WidgetCategory.RECENT_APPS -> if (variantIndex == 3) {
            RecentAppsVerticalWidgetProvider::class.java
        } else {
            RecentAppsWidgetProvider::class.java
        }
        WidgetCategory.SCREEN_TIME -> ScreenTimeWidgetProvider::class.java
        WidgetCategory.HABIT_COUNTER -> HabitCounterWidgetProvider::class.java
        WidgetCategory.QUICK_NOTE -> QuickNoteWidgetProvider::class.java
    }

    fun providerClassesFor(category: WidgetCategory): List<Class<out BaseAtelierWidgetProvider>> = when (category) {
        WidgetCategory.RECENT_APPS -> listOf(
            RecentAppsWidgetProvider::class.java,
            RecentAppsVerticalWidgetProvider::class.java
        )
        else -> listOf(providerClassFor(category))
    }

    fun categoryForProviderClassName(className: String?): WidgetCategory = when {
        className?.endsWith("BatteryWidgetProvider") == true -> WidgetCategory.BATTERY
        className?.endsWith("CalendarWidgetProvider") == true -> WidgetCategory.CALENDAR
        className?.endsWith("TelemetryWidgetProvider") == true -> WidgetCategory.TELEMETRY
        className?.endsWith("MantraWidgetProvider") == true -> WidgetCategory.MANTRA
        className?.endsWith("CockpitWidgetProvider") == true -> WidgetCategory.COCKPIT
        className?.endsWith("CountdownWidgetProvider") == true -> WidgetCategory.COUNTDOWN
        className?.endsWith("RecentAppsVerticalWidgetProvider") == true -> WidgetCategory.RECENT_APPS
        className?.endsWith("RecentAppsWidgetProvider") == true -> WidgetCategory.RECENT_APPS
        className?.endsWith("ScreenTimeWidgetProvider") == true -> WidgetCategory.SCREEN_TIME
        className?.endsWith("HabitCounterWidgetProvider") == true -> WidgetCategory.HABIT_COUNTER
        className?.endsWith("QuickNoteWidgetProvider") == true -> WidgetCategory.QUICK_NOTE
        else -> WidgetCategory.CLOCK
    }

    fun inspectLauncher(context: Context): LauncherStatus {
        val pm = context.packageManager
        val installedSmartPkg = SMART_LAUNCHER_PACKAGES.firstOrNull { pkg ->
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            } catch (_: Exception) {
                false
            }
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolvedHome = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
        } else {
            @Suppress("DEPRECATION")
            pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }
        val activePkg = resolvedHome?.activityInfo?.packageName
        val isSmartDefault = activePkg in SMART_LAUNCHER_PACKAGES
        val activeLabel = when {
            isSmartDefault -> "Smart Launcher 6"
            resolvedHome != null -> resolvedHome.loadLabel(pm).toString().takeIf { it.isNotBlank() } ?: "Home Screen"
            else -> "Smart Launcher 6"
        }

        val appWidgetManager = AppWidgetManager.getInstance(context)
        val supportsPin = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            appWidgetManager.isRequestPinAppWidgetSupported

        return LauncherStatus(
            isSmartLauncherInstalled = installedSmartPkg != null,
            isSmartLauncherDefault = isSmartDefault,
            smartLauncherPackage = installedSmartPkg,
            activeLauncherLabel = activeLabel,
            supportsDirectPin = supportsPin
        )
    }

    fun requestPinWidget(
        context: Context,
        category: WidgetCategory,
        config: WidgetConfig
    ): PinRequestOutcome {
        val status = inspectLauncher(context)
        val appWidgetManager = AppWidgetManager.getInstance(context)

        // Persist pending preset so onUpdate AND PinWidgetReceiver apply the exact chosen design
        WidgetConfigStore.savePendingPinConfig(context, category, config)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !appWidgetManager.isRequestPinAppWidgetSupported) {
            return PinRequestOutcome.Unsupported(
                "Your current launcher doesn't allow direct widget pinning. Long-press your Smart Launcher 6 home screen and pick Atelier Widgets."
            )
        }

        val providerComponent = ComponentName(context, providerClassFor(category, config.variantIndex))
        val isVerticalRecent = (category == WidgetCategory.RECENT_APPS && config.variantIndex == 3)
        val previewW = if (isVerticalRecent) 72 else category.defaultWidthDp
        val previewH = if (isVerticalRecent) 268 else category.defaultHeightDp

        // Build live sculpted RemoteViews preview for the Smart Launcher 6 pin dialog
        val previewBundle = Bundle()
        try {
            val snapshot = DeviceTelemetryReader.readSnapshot(context, config.quoteIndex)
            val previewBitmap = WidgetCanvasRenderer.renderWidgetBitmap(
                context = context,
                category = category,
                config = config,
                snapshot = snapshot,
                widthDp = previewW,
                heightDp = previewH,
                forRemoteViews = (category != WidgetCategory.RECENT_APPS)
            )
            val previewViews = RemoteViews(context.packageName, R.layout.widget_atelier_host).apply {
                setImageViewBitmap(R.id.widget_canvas_image, previewBitmap)
            }
            previewBundle.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
        } catch (_: Exception) {
            // Fall back cleanly if launcher ignores custom preview
        }

        val callbackIntent = Intent(context, PinWidgetReceiver::class.java).apply {
            action = PinWidgetReceiver.ACTION_WIDGET_PINNED
            putExtra(PinWidgetReceiver.EXTRA_CATEGORY_ID, category.id)
            putExtra(PinWidgetReceiver.EXTRA_THEME_ID, config.theme.id)
            putExtra(PinWidgetReceiver.EXTRA_VARIANT_INDEX, config.variantIndex)
            putExtra(PinWidgetReceiver.EXTRA_USE_24H, config.use24Hour)
            putExtra(PinWidgetReceiver.EXTRA_SHOW_SECONDS, config.showSeconds)
            putExtra(PinWidgetReceiver.EXTRA_SHOW_DETAIL, config.showDetailRow)
            putExtra(PinWidgetReceiver.EXTRA_CORNER_FACTOR, config.cornerRadiusFactor)
            putExtra(PinWidgetReceiver.EXTRA_OPACITY, config.surfaceOpacity)
            putExtra(PinWidgetReceiver.EXTRA_QUOTE_INDEX, config.quoteIndex)
            putExtra(PinWidgetReceiver.EXTRA_COUNTDOWN_TITLE, config.countdownTitle)
            putExtra(PinWidgetReceiver.EXTRA_COUNTDOWN_DATE, config.countdownTargetDate)
            putExtra(PinWidgetReceiver.EXTRA_COUNTDOWN_FORMAT, config.countdownFormat.id)
            putExtra(PinWidgetReceiver.EXTRA_RECENT_COUNT, config.recentAppCount)
            putExtra(PinWidgetReceiver.EXTRA_SHOW_APP_LABELS, config.showAppLabels)
            putExtra(PinWidgetReceiver.EXTRA_SCREEN_TIME_GOAL, config.screenTimeGoalMins)
            putExtra(PinWidgetReceiver.EXTRA_HABIT_TITLE, config.habitTitle)
            putExtra(PinWidgetReceiver.EXTRA_HABIT_COUNT, config.habitCount)
            putExtra(PinWidgetReceiver.EXTRA_HABIT_TARGET, config.habitTarget)
            putExtra(PinWidgetReceiver.EXTRA_NOTE_TITLE, config.noteTitle)
            putExtra(PinWidgetReceiver.EXTRA_NOTE_BODY, config.noteBody)
        }

        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

        val successCallback = PendingIntent.getBroadcast(
            context,
            (System.currentTimeMillis() and 0x7FFFFFFF).toInt(),
            callbackIntent,
            flags
        )

        val accepted = appWidgetManager.requestPinAppWidget(
            providerComponent,
            previewBundle,
            successCallback
        )

        return if (accepted) {
            if (WidgetConfigStore.isLiveSyncEnabled(context)) {
                AtelierLiveSyncController.startLiveSync(context, allowIdleKeepAlive = true)
            }
            val targetName = if (status.isSmartLauncherDefault || status.isSmartLauncherInstalled) {
                "Smart Launcher 6"
            } else {
                status.activeLauncherLabel
            }
            PinRequestOutcome.Requested(targetName)
        } else {
            PinRequestOutcome.Unsupported(
                "Launcher declined the pin request. Add Atelier Widgets directly from Smart Launcher 6's widget drawer."
            )
        }
    }

    fun requestPinCustomStaticWidget(
        context: Context,
        item: com.example.model.CustomStaticWidget,
        rotationDegrees: Float = 0f
    ): PinRequestOutcome = requestPinCustomStaticById(
        context = context,
        customId = item.id,
        displayTitle = item.title,
        rotationDegrees = rotationDegrees,
        previewWidthDp = item.defaultWidthDp,
        previewHeightDp = item.defaultHeightDp
    )

    fun requestPinUserCustomWidget(
        context: Context,
        item: com.example.data.UserCustomStaticWidget,
        rotationDegrees: Float = item.rotationDegrees
    ): PinRequestOutcome = requestPinCustomStaticById(
        context = context,
        customId = item.id,
        displayTitle = item.title,
        rotationDegrees = rotationDegrees,
        previewWidthDp = item.defaultWidthDp(),
        previewHeightDp = item.defaultHeightDp()
    )

    private fun requestPinCustomStaticById(
        context: Context,
        customId: String,
        displayTitle: String,
        rotationDegrees: Float,
        previewWidthDp: Int,
        previewHeightDp: Int
    ): PinRequestOutcome {
        val status = inspectLauncher(context)
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val pinToken = System.currentTimeMillis() xor (System.nanoTime() shl 12)
        WidgetConfigStore.savePendingCustomStaticWidget(context, customId, rotationDegrees, pinToken)

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !appWidgetManager.isRequestPinAppWidgetSupported) {
            return PinRequestOutcome.Unsupported(
                "Your current launcher doesn't allow direct widget pinning. Add $displayTitle from Smart Launcher 6's widget drawer."
            )
        }

        val providerComponent = ComponentName(context, CustomStaticWidgetProvider::class.java)
        val previewBundle = Bundle()
        try {
            val previewBitmap = WidgetCanvasRenderer.renderCustomStaticById(
                context = context,
                customId = customId,
                rotationDegrees = rotationDegrees,
                widthDp = previewWidthDp,
                heightDp = previewHeightDp,
                forRemoteViews = true
            )
            val previewViews = RemoteViews(context.packageName, R.layout.widget_custom_static_host).apply {
                setImageViewBitmap(R.id.widget_canvas_image, previewBitmap)
            }
            previewBundle.putParcelable(AppWidgetManager.EXTRA_APPWIDGET_PREVIEW, previewViews)
        } catch (_: Exception) {
            // Fall back cleanly if launcher ignores custom preview
        }

        val callbackIntent = Intent(context, PinWidgetReceiver::class.java).apply {
            action = PinWidgetReceiver.ACTION_WIDGET_PINNED
            putExtra(PinWidgetReceiver.EXTRA_CUSTOM_STATIC_ID, customId)
            putExtra(PinWidgetReceiver.EXTRA_CUSTOM_STATIC_ROTATION, rotationDegrees)
            putExtra(PinWidgetReceiver.EXTRA_CUSTOM_STATIC_TOKEN, pinToken)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        val successCallback = PendingIntent.getBroadcast(
            context,
            ((pinToken xor (pinToken ushr 32)) and 0x7FFFFFFFL).toInt(),
            callbackIntent,
            flags
        )

        val accepted = appWidgetManager.requestPinAppWidget(providerComponent, previewBundle, successCallback)
        return if (accepted) {
            val targetName = if (status.isSmartLauncherDefault || status.isSmartLauncherInstalled) {
                "Smart Launcher 6"
            } else {
                status.activeLauncherLabel
            }
            PinRequestOutcome.Requested(targetName)
        } else {
            PinRequestOutcome.Unsupported(
                "Launcher declined the pin request. Add $displayTitle directly from Smart Launcher 6's widget drawer."
            )
        }
    }

    fun openSmartLauncher(context: Context): Boolean {
        val status = inspectLauncher(context)
        val pkg = status.smartLauncherPackage
        if (pkg != null) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return true
            }
        }
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(homeIntent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
