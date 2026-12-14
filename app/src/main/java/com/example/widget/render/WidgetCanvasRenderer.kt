package com.example.widget.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetCategory
import com.example.model.WidgetConfig
import com.example.model.classifyWidgetSize
import kotlin.math.roundToInt
import kotlin.math.sqrt

object WidgetCanvasRenderer {

    private const val REMOTE_VIEWS_MAX_PIXELS = 340_000

    fun renderWidgetBitmap(
        context: Context,
        category: WidgetCategory,
        config: WidgetConfig,
        snapshot: LiveDeviceSnapshot,
        widthDp: Int,
        heightDp: Int,
        forRemoteViews: Boolean = true
    ): Bitmap {
        WidgetFontCache.ensureLoaded(context)

        val isCompactDock = (category == WidgetCategory.RECENT_APPS)
        val safeWDp = widthDp.coerceIn(if (isCompactDock) 48 else 72, 640)
        val safeHDp = heightDp.coerceIn(if (isCompactDock) 36 else 72, 640)
        val density = context.resources.displayMetrics.density.coerceIn(1.5f, 3.5f)
        val targetScale = if (forRemoteViews) minOf(density, 2.5f) else minOf(density, 2.75f)

        val minPx = if (isCompactDock) 84 else 160
        var pxW = (safeWDp * targetScale).roundToInt().coerceAtLeast(minPx)
        var pxH = (safeHDp * targetScale).roundToInt().coerceAtLeast(minPx)

        val pixelBudget = if (forRemoteViews) REMOTE_VIEWS_MAX_PIXELS else 540_000
        val currentPixels = pxW.toLong() * pxH.toLong()
        if (currentPixels > pixelBudget) {
            val shrink = sqrt(pixelBudget.toDouble() / currentPixels.toDouble())
            pxW = (pxW * shrink).roundToInt().coerceAtLeast(minPx)
            pxH = (pxH * shrink).roundToInt().coerceAtLeast(minPx)
        }

        val bitmap = Bitmap.createBitmap(pxW, pxH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val chassis = WidgetSurfacePainter.drawAtelierChassis(
            context = context,
            canvas = canvas,
            width = pxW.toFloat(),
            height = pxH.toFloat(),
            theme = config.theme,
            config = config,
            hideRoyalCrown = (category == WidgetCategory.RECENT_APPS)
        )
        val contentBounds = chassis.contentBounds
        val sizeClass = classifyWidgetSize(safeWDp, safeHDp)

        when (category) {
            WidgetCategory.CLOCK -> WidgetTimeAndPowerRenderers.drawClock(
                canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.BATTERY -> WidgetTimeAndPowerRenderers.drawBattery(
                context, canvas, chassis, pxW.toFloat(), pxH.toFloat(), sizeClass, config, snapshot
            )
            WidgetCategory.CALENDAR -> WidgetTimeAndPowerRenderers.drawCalendar(
                canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.TELEMETRY -> WidgetTelemetryAndCockpitRenderers.drawTelemetry(
                canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.MANTRA -> WidgetTelemetryAndCockpitRenderers.drawMantra(
                canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.COCKPIT -> WidgetTelemetryAndCockpitRenderers.drawCockpit(
                context, canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.COUNTDOWN -> WidgetTelemetryAndCockpitRenderers.drawCountdown(
                canvas, contentBounds, sizeClass, config, snapshot
            )
            WidgetCategory.RECENT_APPS -> WidgetUtilityRenderers.drawRecentApps(
                context = context,
                canvas = canvas,
                bounds = contentBounds,
                widthDp = safeWDp,
                heightDp = safeHDp,
                config = config,
                snapshot = snapshot,
                forRemoteViews = forRemoteViews
            )
            WidgetCategory.SCREEN_TIME -> WidgetUtilityRenderers.drawScreenTime(
                canvas = canvas,
                bounds = contentBounds,
                sizeClass = sizeClass,
                config = config,
                snapshot = snapshot
            )
            WidgetCategory.HABIT_COUNTER -> WidgetUtilityRenderers.drawHabitCounter(
                canvas = canvas,
                bounds = contentBounds,
                sizeClass = sizeClass,
                config = config
            )
            WidgetCategory.QUICK_NOTE -> WidgetUtilityRenderers.drawQuickNote(
                canvas = canvas,
                bounds = contentBounds,
                sizeClass = sizeClass,
                config = config
            )
        }

        return bitmap
    }

    /**
     * Renders a standalone built-in static custom widget (e.g. Bhagavad Gita 6.5 plaque)
     * pixel-for-pixel faithfully while preserving its exact proportions at any widget size.
     */
    fun renderCustomStaticBitmap(
        context: Context,
        item: com.example.model.CustomStaticWidget,
        widthDp: Int,
        heightDp: Int,
        forRemoteViews: Boolean = true
    ): Bitmap {
        return renderCustomStaticById(
            context = context,
            customId = item.id,
            rotationDegrees = 0f,
            widthDp = widthDp,
            heightDp = heightDp,
            forRemoteViews = forRemoteViews
        )
    }

    /**
     * Renders either a built-in static plaque OR a user-imported transparent PNG widget
     * at any rotation angle and any resized widget dimensions with zero clipping.
     */
    fun renderCustomStaticById(
        context: Context,
        customId: String,
        rotationDegrees: Float,
        widthDp: Int,
        heightDp: Int,
        forRemoteViews: Boolean = true
    ): Bitmap {
        val userItem = com.example.data.UserCustomWidgetStore.findById(context, customId)
        val src: Bitmap? = if (userItem != null) {
            com.example.data.UserCustomWidgetStore.loadStoredBitmap(context, userItem)
        } else {
            val builtIn = com.example.model.CustomStaticWidget.fromId(customId)
            if (builtIn == com.example.model.CustomStaticWidget.BHAGAVAD_GITA_6_5) {
                WidgetAssetCache.getCustomStaticBitmap(context, com.example.R.drawable.widget_custom_gita_6_5)
            } else {
                ShlokaPlaqueRenderer.getOrRenderBuiltInPlaque(context, builtIn)
            }
        }

        if (src == null) {
            return Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        }

        val rendered = renderRotatedTransparentBitmap(
            context = context,
            src = src,
            rotationDegrees = rotationDegrees,
            widthDp = widthDp,
            heightDp = heightDp,
            forRemoteViews = forRemoteViews
        )
        if (userItem != null && rendered !== src) {
            src.recycle()
        }
        return rendered
    }

    /**
     * Renders any transparent ARGB_8888 bitmap rotated by [rotationDegrees] into its exact
     * tight unclipped bounding box with zero wasted blank sidebars and full alpha fidelity.
     */
    fun renderRotatedTransparentBitmap(
        context: Context,
        src: Bitmap,
        rotationDegrees: Float,
        widthDp: Int,
        heightDp: Int,
        forRemoteViews: Boolean = true
    ): Bitmap {
        val density = context.resources.displayMetrics.density.coerceIn(2.0f, 4.0f)
        val requestedSide = (maxOf(widthDp, heightDp).coerceIn(140, 1200) * density).roundToInt()
        val maxSide = if (forRemoteViews) {
            requestedSide.coerceIn(720, 1600)
        } else {
            requestedSide.coerceIn(640, 1280)
        }
        return com.example.data.UserCustomWidgetStore.createFullResRotatedBitmap(
            src = src,
            rotationDegrees = rotationDegrees,
            maxSide = maxSide
        )
    }
}
