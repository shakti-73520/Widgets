package com.example.widget

import android.app.AlarmManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.R
import com.example.WidgetConfigureActivity
import com.example.data.DeviceTelemetryReader
import com.example.data.WidgetConfigStore
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.widget.render.WidgetCanvasRenderer
import kotlin.math.roundToInt

abstract class BaseAtelierWidgetProvider(
    val category: WidgetCategory,
    val defaultVariantIndex: Int = 0
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            if (!WidgetConfigStore.hasWidgetConfig(context, appWidgetId)) {
                val pending = WidgetConfigStore.consumeOrReadPendingPinConfig(
                    context = context,
                    category = category,
                    consume = true,
                    fallbackVariantIndex = defaultVariantIndex
                )
                WidgetConfigStore.saveWidgetConfig(context, appWidgetId, pending)
            }
            AtelierWidgetUpdater.updateSingleWidget(context, appWidgetManager, appWidgetId, category)
        }
        if (appWidgetIds.isNotEmpty()) {
            AtelierWidgetUpdater.scheduleNextMinuteTick(context)
            AtelierLiveSyncController.ensureRunningIfEnabled(context, fromForeground = false)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        AtelierWidgetUpdater.updateSingleWidget(context, appWidgetManager, appWidgetId, category, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { WidgetConfigStore.deleteWidgetConfig(context, it) }
        if (AtelierWidgetUpdater.countPlacedWidgets(context) == 0) {
            AtelierWidgetUpdater.cancelMinuteTick(context)
            AtelierLiveSyncController.stopLiveSync(context)
        }
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        if (AtelierWidgetUpdater.countPlacedWidgets(context) == 0) {
            AtelierWidgetUpdater.cancelMinuteTick(context)
            AtelierLiveSyncController.stopLiveSync(context)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            AtelierWidgetUpdater.ACTION_CYCLE_MANTRA -> {
                val widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    WidgetConfigStore.cycleQuoteIndex(context, widgetId, category)
                    AtelierWidgetUpdater.updateSingleWidget(context, AppWidgetManager.getInstance(context), widgetId, category)
                }
            }
            AtelierWidgetUpdater.ACTION_HABIT_INCREMENT,
            AtelierWidgetUpdater.ACTION_HABIT_DECREMENT -> {
                val widgetId = intent.getIntExtra(
                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                    AppWidgetManager.INVALID_APPWIDGET_ID
                )
                if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
                    val delta = if (intent.action == AtelierWidgetUpdater.ACTION_HABIT_INCREMENT) 1 else -1
                    WidgetConfigStore.stepHabitCounter(context, widgetId, delta)
                    AtelierWidgetUpdater.updateSingleWidget(
                        context,
                        AppWidgetManager.getInstance(context),
                        widgetId,
                        WidgetCategory.HABIT_COUNTER
                    )
                }
            }
            AtelierWidgetUpdater.ACTION_REFRESH_WIDGETS,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_DATE_CHANGED,
            Intent.ACTION_POWER_CONNECTED,
            Intent.ACTION_POWER_DISCONNECTED,
            Intent.ACTION_BATTERY_LOW,
            Intent.ACTION_BATTERY_OKAY -> {
                AtelierWidgetUpdater.refreshAllWidgets(context)
                if (AtelierWidgetUpdater.countPlacedWidgets(context) > 0) {
                    AtelierWidgetUpdater.scheduleNextMinuteTick(context)
                    AtelierLiveSyncController.ensureRunningIfEnabled(context, fromForeground = false)
                }
            }
        }
    }
}

class ClockWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.CLOCK)
class BatteryWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.BATTERY)
class CalendarWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.CALENDAR)
class TelemetryWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.TELEMETRY)
class MantraWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.MANTRA)
class CockpitWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.COCKPIT)
class CountdownWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.COUNTDOWN)
class RecentAppsWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.RECENT_APPS)
class RecentAppsVerticalWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.RECENT_APPS, defaultVariantIndex = 3)
class ScreenTimeWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.SCREEN_TIME)
class HabitCounterWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.HABIT_COUNTER)
class QuickNoteWidgetProvider : BaseAtelierWidgetProvider(WidgetCategory.QUICK_NOTE)

/**
 * Standalone static custom widget provider (e.g., pixel-exact Bhagavad Gita 6.5 plaque).
 * Independent of themes/styles, no configuration required, scales proportionally on resize.
 */
class CustomStaticWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            if (!WidgetConfigStore.hasCustomStaticBinding(context, appWidgetId)) {
                val (pendingId, pendingRot, pendingToken) = WidgetConfigStore.readPendingCustomStaticWidget(context)
                WidgetConfigStore.saveCustomStaticWidget(context, appWidgetId, pendingId, pendingRot, pendingToken)
                com.example.data.UserCustomWidgetStore.bakePinnedInstancePng(
                    context = context,
                    appWidgetId = appWidgetId,
                    customId = pendingId,
                    rotationDegrees = pendingRot,
                    token = pendingToken
                )
            }
            AtelierWidgetUpdater.updateCustomStaticWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        AtelierWidgetUpdater.updateCustomStaticWidget(context, appWidgetManager, appWidgetId, newOptions)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        appWidgetIds.forEach { id ->
            WidgetConfigStore.deleteWidgetConfig(context, id)
            com.example.data.UserCustomWidgetStore.deletePinnedInstanceFiles(context, id)
        }
    }
}

object AtelierWidgetUpdater {

    const val ACTION_REFRESH_WIDGETS = "com.example.action.REFRESH_ATELIER_WIDGETS"
    const val ACTION_CYCLE_MANTRA = "com.example.action.CYCLE_ATELIER_MANTRA"
    const val ACTION_HABIT_INCREMENT = "com.example.action.HABIT_INCREMENT"
    const val ACTION_HABIT_DECREMENT = "com.example.action.HABIT_DECREMENT"
    private const val TICK_REQUEST_CODE = 88421

    fun updateSingleWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        category: WidgetCategory,
        explicitOptions: Bundle? = null,
        sharedSnapshot: com.example.model.LiveDeviceSnapshot? = null
    ) {
        val config = WidgetConfigStore.loadWidgetConfig(context, appWidgetId, category)
        val options = explicitOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
        val snapshot = if (sharedSnapshot != null && category != WidgetCategory.MANTRA) {
            sharedSnapshot
        } else {
            DeviceTelemetryReader.readSnapshot(context, config.quoteIndex)
        }

        // On Android 12+, if launcher supplies exact SizeF list (including Smart Launcher 6),
        // map every SizeF to a tailored responsive RemoteViews for seamless drag-resize morphing!
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!sizes.isNullOrEmpty() && sizes.size <= 4) {
                val minW = if (category == WidgetCategory.RECENT_APPS) 48 else 80
                val minH = if (category == WidgetCategory.RECENT_APPS) 36 else 80
                val mapping = sizes.associateWith { size ->
                    buildRemoteViewsForSize(
                        context = context,
                        appWidgetId = appWidgetId,
                        category = category,
                        config = config,
                        widthDp = size.width.roundToInt().coerceAtLeast(minW),
                        heightDp = size.height.roundToInt().coerceAtLeast(minH),
                        snapshot = snapshot
                    )
                }
                appWidgetManager.updateAppWidget(appWidgetId, RemoteViews(mapping))
                return
            }
        }

        val (widthDp, heightDp) = resolveDimensionsDp(context, options, category, config)
        val views = buildRemoteViewsForSize(
            context = context,
            appWidgetId = appWidgetId,
            category = category,
            config = config,
            widthDp = widthDp,
            heightDp = heightDp,
            snapshot = snapshot
        )
        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    private fun buildRemoteViewsForSize(
        context: Context,
        appWidgetId: Int,
        category: WidgetCategory,
        config: WidgetConfig,
        widthDp: Int,
        heightDp: Int,
        snapshot: com.example.model.LiveDeviceSnapshot
    ): RemoteViews {
        val bitmap = WidgetCanvasRenderer.renderWidgetBitmap(
            context = context,
            category = category,
            config = config,
            snapshot = snapshot,
            widthDp = widthDp,
            heightDp = heightDp,
            forRemoteViews = true
        )

        // 1. Live Recent Apps: hybrid interactive dock with 3-8 individually clickable app icons
        if (category == WidgetCategory.RECENT_APPS) {
            return RecentAppsRemoteViewsBuilder.build(
                context = context,
                appWidgetId = appWidgetId,
                config = config,
                widthDp = widthDp,
                heightDp = heightDp,
                snapshot = snapshot,
                backgroundBitmap = bitmap
            )
        }

        // 2. Interactive Habit Tally: dedicated -, configure, and + tap zones
        if (category == WidgetCategory.HABIT_COUNTER) {
            val views = RemoteViews(context.packageName, R.layout.widget_habit_counter_host)
            views.setImageViewBitmap(R.id.widget_canvas_image, bitmap)

            val decIntent = Intent(context, HabitCounterWidgetProvider::class.java).apply {
                action = ACTION_HABIT_DECREMENT
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val incIntent = Intent(context, HabitCounterWidgetProvider::class.java).apply {
                action = ACTION_HABIT_INCREMENT
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            val cfgIntent = Intent(context, WidgetConfigureActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(WidgetConfigureActivity.EXTRA_CATEGORY_ID, category.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            views.setOnClickPendingIntent(
                R.id.habit_btn_minus,
                PendingIntent.getBroadcast(
                    context,
                    appWidgetId + 50_000,
                    decIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            views.setOnClickPendingIntent(
                R.id.habit_btn_plus,
                PendingIntent.getBroadcast(
                    context,
                    appWidgetId + 60_000,
                    incIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            views.setOnClickPendingIntent(
                R.id.habit_btn_center,
                PendingIntent.getActivity(
                    context,
                    appWidgetId + 20_000,
                    cfgIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            )
            return views
        }

        val views = RemoteViews(context.packageName, R.layout.widget_atelier_host)
        views.setImageViewBitmap(R.id.widget_canvas_image, bitmap)

        val tapIntent = if (category == WidgetCategory.MANTRA) {
            val cycle = Intent(context, MantraWidgetProvider::class.java).apply {
                action = ACTION_CYCLE_MANTRA
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            PendingIntent.getBroadcast(
                context,
                appWidgetId + 40_000,
                cycle,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else if (category == WidgetCategory.SCREEN_TIME && !snapshot.hasUsagePermission) {
            val permIntent = Intent(android.provider.Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                data = android.net.Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            PendingIntent.getActivity(
                context,
                appWidgetId + 75_000,
                permIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            val configIntent = Intent(context, WidgetConfigureActivity::class.java).apply {
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                putExtra(WidgetConfigureActivity.EXTRA_CATEGORY_ID, category.id)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            PendingIntent.getActivity(
                context,
                appWidgetId + 20_000,
                configIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        views.setOnClickPendingIntent(R.id.widget_root, tapIntent)
        return views
    }

    private fun resolveDimensionsDp(
        context: Context,
        options: Bundle,
        category: WidgetCategory,
        config: WidgetConfig
    ): Pair<Int, Int> {
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0)
        val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0)
        val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0)
        val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0)

        val width = if (isLandscape) maxW.takeIf { it > 0 } ?: minW else minW.takeIf { it > 0 } ?: maxW
        val height = if (isLandscape) minH.takeIf { it > 0 } ?: maxH else maxH.takeIf { it > 0 } ?: minH

        val defaultW = if (category == WidgetCategory.RECENT_APPS && config.variantIndex == 3) 72 else category.defaultWidthDp
        val defaultH = if (category == WidgetCategory.RECENT_APPS && config.variantIndex == 3) 268 else category.defaultHeightDp
        val finalW = if (width > 20) width else defaultW
        val finalH = if (height > 20) height else defaultH
        return finalW to finalH
    }

    private fun resolveCustomWidgetTargetPx(
        context: Context,
        options: Bundle?
    ): Pair<Int, Int> {
        if (options == null) return 0 to 0
        val dm = context.resources.displayMetrics
        val isLandscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        var widthDp = 0f
        var heightDp = 0f

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val sizes: ArrayList<SizeF>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
            } else {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)
            }
            if (!sizes.isNullOrEmpty()) {
                val chosen = if (sizes.size == 1) {
                    sizes[0]
                } else if (isLandscape) {
                    sizes.maxByOrNull { it.width } ?: sizes[0]
                } else {
                    sizes.maxByOrNull { it.height } ?: sizes[0]
                }
                widthDp = chosen.width
                heightDp = chosen.height
            }
        }

        if (widthDp <= 20f || heightDp <= 20f) {
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).toFloat()
            val maxW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 0).toFloat()
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 0).toFloat()
            val maxH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).toFloat()

            widthDp = if (isLandscape) {
                if (maxW > 0f) maxW else minW
            } else {
                if (minW > 0f) minW else maxW
            }
            heightDp = if (isLandscape) {
                if (minH > 0f) minH else maxH
            } else {
                if (maxH > 0f) maxH else minH
            }
        }

        if (widthDp <= 20f || heightDp <= 20f) return 0 to 0
        val pxW = (widthDp * dm.density).roundToInt().coerceAtLeast(1)
        val pxH = (heightDp * dm.density).roundToInt().coerceAtLeast(1)
        return pxW to pxH
    }

    fun updateCustomStaticWidget(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        explicitOptions: Bundle? = null
    ) {
        val customId = WidgetConfigStore.loadCustomStaticWidget(context, appWidgetId)
        val rotationDegrees = WidgetConfigStore.loadCustomStaticRotation(context, appWidgetId)
        val token = WidgetConfigStore.loadCustomStaticToken(context, appWidgetId)

        // 1. Native zero-loss resource path for unrotated built-in Bhagavad Gita 6.5 plaque
        if (rotationDegrees == 0f && customId == com.example.model.CustomStaticWidget.BHAGAVAD_GITA_6_5.id) {
            val views = RemoteViews(context.packageName, R.layout.widget_custom_static_host).apply {
                setImageViewResource(R.id.widget_canvas_image, R.drawable.widget_custom_gita_6_5)
            }
            appWidgetManager.updateAppWidget(appWidgetId, views)
            return
        }

        // 2. Direct Ultra-HD 1:1 Pixel-Matched Tight Bitmap delivery
        // Read exact widget bounds from Smart Launcher / AppWidgetManager so the image is resampled
        // via Catmull-Rom bicubic + subtle text clarity to exact physical screen pixels (zero GPU
        // fractional bilinear blur!).
        val dm = context.resources.displayMetrics
        val options = explicitOptions ?: appWidgetManager.getAppWidgetOptions(appWidgetId)
        val (targetPxW, targetPxH) = resolveCustomWidgetTargetPx(context, options)

        val screenPixels = dm.widthPixels.toLong() * dm.heightPixels.toLong()
        val tier1Pixels = (screenPixels * 1.25).toLong().coerceIn(1_800_000L, 4_200_000L)
        val tier2Pixels = (screenPixels * 0.78).toLong().coerceIn(1_200_000L, 2_400_000L)
        val tier3Pixels = 780_000L

        val tiers = listOf(
            tier1Pixels to false,
            tier2Pixels to true,
            tier3Pixels to true
        )

        for ((budgetPixels, allowRgb565) in tiers) {
            val tightBitmap = com.example.data.UserCustomWidgetStore.loadTightWidgetBitmap(
                context = context,
                appWidgetId = appWidgetId,
                customId = customId,
                rotationDegrees = rotationDegrees,
                token = token,
                maxPixels = budgetPixels,
                allowRgb565IfOpaque = allowRgb565,
                targetWidthPx = targetPxW,
                targetHeightPx = targetPxH,
                densityDpi = dm.densityDpi,
                enhanceClarity = true
            ) ?: break

            try {
                val views = RemoteViews(context.packageName, R.layout.widget_custom_static_host).apply {
                    setImageViewBitmap(R.id.widget_canvas_image, tightBitmap)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
                return
            } catch (_: Exception) {
                // Retry next lower memory tier if device enforces a tighter RemoteViews limit
            }
        }

        // 3. Last-resort FileProvider URI fallback
        val instanceFile = com.example.data.UserCustomWidgetStore.findExistingPinnedInstanceFile(context, appWidgetId, token)
        if (instanceFile != null && instanceFile.exists()) {
            try {
                val authority = "${context.packageName}.widgetfiles"
                val contentUri = androidx.core.content.FileProvider.getUriForFile(context, authority, instanceFile)
                grantLauncherReadPermission(context, contentUri)
                val views = RemoteViews(context.packageName, R.layout.widget_custom_static_host).apply {
                    setImageViewUri(R.id.widget_canvas_image, contentUri)
                }
                appWidgetManager.updateAppWidget(appWidgetId, views)
            } catch (_: Exception) {
                // Best-effort fallback
            }
        }
    }

    private fun grantLauncherReadPermission(context: Context, uri: android.net.Uri) {
        val packages = mutableSetOf(
            "ginlemon.flowerfree",
            "ginlemon.flowerpro",
            "com.android.systemui",
            "com.google.android.apps.nexuslauncher",
            "com.sec.android.app.launcher",
            "com.miui.home",
            "com.oneplus.launcher",
            "com.oppo.launcher",
            "com.teslacoilsw.launcher",
            "app.lawnchair"
        )
        try {
            val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.queryIntentActivities(
                    homeIntent,
                    android.content.pm.PackageManager.ResolveInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.queryIntentActivities(homeIntent, 0)
            }
            resolved.forEach { info ->
                info.activityInfo?.packageName?.let { packages.add(it) }
            }
        } catch (_: Exception) {
            // Best-effort launcher discovery
        }
        packages.forEach { pkg ->
            try {
                context.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Package not installed on this device
            }
        }
    }

    fun refreshAllWidgets(context: Context) {
        refreshCategories(context, WidgetCategory.entries.toSet())
        val manager = AppWidgetManager.getInstance(context)
        val customIds = manager.getAppWidgetIds(ComponentName(context, CustomStaticWidgetProvider::class.java))
        customIds.forEach { id -> updateCustomStaticWidget(context, manager, id) }
    }

    fun refreshCategories(context: Context, categories: Set<WidgetCategory>) {
        val manager = AppWidgetManager.getInstance(context)
        val sharedSnapshot = DeviceTelemetryReader.readSnapshot(context, 0)
        categories.forEach { category ->
            SmartLauncherBridge.providerClassesFor(category).forEach { providerClass ->
                val component = ComponentName(context, providerClass)
                val ids = manager.getAppWidgetIds(component)
                ids.forEach { id ->
                    updateSingleWidget(context, manager, id, category, sharedSnapshot = sharedSnapshot)
                }
            }
        }
    }

    /**
     * Selectively updates ONLY placed widgets that visibly display second-level motion
     * (Digital Clock / Cockpit with showSeconds enabled, Analog Clock with sweeping seconds hand,
     * or Countdown Live D:H:M:S variant).
     */
    fun refreshSecondTickWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        val sharedSnapshot = DeviceTelemetryReader.readSnapshot(context, 0)
        var updatedAny = false

        val clockIds = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        clockIds.forEach { id ->
            val cfg = WidgetConfigStore.loadWidgetConfig(context, id, WidgetCategory.CLOCK)
            if (cfg.showSeconds || cfg.variantIndex == 1) {
                updateSingleWidget(context, manager, id, WidgetCategory.CLOCK, sharedSnapshot = sharedSnapshot)
                updatedAny = true
            }
        }

        val cockpitIds = manager.getAppWidgetIds(ComponentName(context, CockpitWidgetProvider::class.java))
        cockpitIds.forEach { id ->
            val cfg = WidgetConfigStore.loadWidgetConfig(context, id, WidgetCategory.COCKPIT)
            if (cfg.showSeconds) {
                updateSingleWidget(context, manager, id, WidgetCategory.COCKPIT, sharedSnapshot = sharedSnapshot)
                updatedAny = true
            }
        }

        val countdownIds = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
        countdownIds.forEach { id ->
            val cfg = WidgetConfigStore.loadWidgetConfig(context, id, WidgetCategory.COUNTDOWN)
            if (cfg.countdownFormat.ticksEverySecond) {
                updateSingleWidget(context, manager, id, WidgetCategory.COUNTDOWN, sharedSnapshot = sharedSnapshot)
                updatedAny = true
            }
        }

        return updatedAny
    }

    fun hasAnyTimeWidgets(context: Context): Boolean {
        val manager = AppWidgetManager.getInstance(context)
        val clockIds = manager.getAppWidgetIds(ComponentName(context, ClockWidgetProvider::class.java))
        val cockpitIds = manager.getAppWidgetIds(ComponentName(context, CockpitWidgetProvider::class.java))
        val countdownIds = manager.getAppWidgetIds(ComponentName(context, CountdownWidgetProvider::class.java))
        return clockIds.isNotEmpty() || cockpitIds.isNotEmpty() || countdownIds.isNotEmpty()
    }

    fun scheduleNextMinuteTick(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ClockWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGETS
        }
        val pi = PendingIntent.getBroadcast(
            context,
            TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val now = System.currentTimeMillis()
        val nextMinute = ((now / 60_000L) + 1L) * 60_000L + 120L
        try {
            val canExact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pi)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pi)
            }
        } catch (_: SecurityException) {
            try {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC, nextMinute, pi)
            } catch (_: Exception) {
                // Ignore if alarm scheduling is restricted
            }
        }
    }

    fun cancelMinuteTick(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, ClockWidgetProvider::class.java).apply {
            action = ACTION_REFRESH_WIDGETS
        }
        val pi = PendingIntent.getBroadcast(
            context,
            TICK_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pi)
    }

    fun countPlacedWidgets(context: Context): Int {
        val manager = AppWidgetManager.getInstance(context)
        val themedCount = WidgetCategory.entries.sumOf { category ->
            SmartLauncherBridge.providerClassesFor(category).sumOf { providerClass ->
                manager.getAppWidgetIds(ComponentName(context, providerClass)).size
            }
        }
        val customCount = manager.getAppWidgetIds(ComponentName(context, CustomStaticWidgetProvider::class.java)).size
        return themedCount + customCount
    }
}
