package com.example.widget.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.data.IconPackManager
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeClass
import com.example.model.WidgetTheme
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.min

/**
 * Shared layout grid descriptor so in-app previews and live clickable RemoteViews match 1:1.
 */
data class RecentAppsGridSpec(
    val row1Count: Int,
    val row2Count: Int,
    val isVertical: Boolean = false
) {
    val useTwoRows: Boolean get() = row2Count > 0
}

object WidgetUtilityRenderers {

    fun isVerticalRecentAppsLayout(
        widthDp: Int,
        heightDp: Int,
        variantIndex: Int = 0
    ): Boolean {
        val safeW = widthDp.coerceAtLeast(1)
        val safeH = heightDp.coerceAtLeast(1)
        val isTall = safeH > safeW * 1.15f
        val isNarrowStrip = safeW < 105 && safeH >= 130
        val preferVertical = variantIndex == 3 && safeW <= safeH * 1.15f
        return isTall || isNarrowStrip || preferVertical
    }

    fun computeRecentAppsGrid(
        count: Int,
        widthDp: Int,
        heightDp: Int,
        variantIndex: Int = 0
    ): RecentAppsGridSpec {
        val safeCount = count.coerceIn(1, 8)
        val safeW = widthDp.coerceAtLeast(1)
        val safeH = heightDp.coerceAtLeast(1)

        if (isVerticalRecentAppsLayout(safeW, safeH, variantIndex)) {
            val verticalRatio = safeH.toFloat() / safeW.toFloat()
            val singleColumn = safeW < 118 ||
                verticalRatio >= 1.75f ||
                safeCount <= 5 ||
                (variantIndex == 3 && safeW < 140)
            if (singleColumn) {
                return RecentAppsGridSpec(row1Count = safeCount, row2Count = 0, isVertical = true)
            }
            val col1 = ceil(safeCount / 2.0).toInt().coerceAtMost(4)
            val col2 = (safeCount - col1).coerceAtLeast(0)
            return RecentAppsGridSpec(row1Count = col1, row2Count = col2, isVertical = true)
        }

        val aspect = safeW.toFloat() / safeH.toFloat()
        val slimSingleRow = safeH < 108 && safeW >= safeCount * 32
        val standardSingleRow = safeCount <= 5 && aspect >= 1.55f
        val wideSingleRow = aspect >= 2.55f && safeH < 135
        if (slimSingleRow || standardSingleRow || wideSingleRow) {
            return RecentAppsGridSpec(row1Count = safeCount, row2Count = 0, isVertical = false)
        }
        val row1 = ceil(safeCount / 2.0).toInt().coerceAtMost(4)
        val row2 = (safeCount - row1).coerceAtLeast(0)
        return RecentAppsGridSpec(row1Count = row1, row2Count = row2, isVertical = false)
    }

    /**
     * Renders the Recent Apps widget surface (pure clean icons only, matched directly to icon height/width).
     * Automatically adapts between horizontal 1-row/2-row docks and vertical 1×4 / 2-column strips.
     * - On home screen (`forRemoteViews == true`), draws only optional recessed icon wells so the
     *   overlay ImageViews remain crisp & individually clickable.
     * - In-app preview (`forRemoteViews == false`), draws the real resolved Icon Pack / Custom icons!
     */
    fun drawRecentApps(
        context: Context,
        canvas: Canvas,
        bounds: RectF,
        widthDp: Int,
        heightDp: Int,
        config: WidgetConfig,
        snapshot: LiveDeviceSnapshot,
        forRemoteViews: Boolean
    ) {
        val theme = config.theme
        val count = config.recentAppCount.coerceIn(3, 8)
        val grid = computeRecentAppsGrid(count, widthDp, heightDp, config.variantIndex)

        val padX = when {
            grid.isVertical -> bounds.width() * 0.025f
            config.variantIndex == 2 -> bounds.width() * 0.008f
            else -> bounds.width() * 0.02f
        }
        val padY = when {
            grid.isVertical -> bounds.height() * 0.015f
            config.variantIndex == 2 -> bounds.height() * 0.01f
            else -> bounds.height() * 0.03f
        }
        val area = RectF(
            bounds.left + padX,
            bounds.top + padY,
            bounds.right - padX,
            bounds.bottom - padY
        )

        val tracks = if (grid.useTwoRows) 2 else 1
        val trackGap = if (tracks == 2) {
            val baseDim = if (grid.isVertical) area.width() else area.height()
            (baseDim * 0.06f).coerceIn(4f, 12f)
        } else {
            0f
        }
        val trackSpan = if (grid.isVertical) {
            (area.width() - trackGap * (tracks - 1)) / tracks.toFloat()
        } else {
            (area.height() - trackGap * (tracks - 1)) / tracks.toFloat()
        }

        // Compute cell rectangles in slot order for both horizontal and vertical layouts
        val cellRects = ArrayList<RectF>(count)
        for (t in 0 until tracks) {
            val itemsInTrack = if (t == 0) grid.row1Count else grid.row2Count
            if (itemsInTrack <= 0) continue
            if (grid.isVertical) {
                val left = area.left + t * (trackSpan + trackGap)
                val cellH = area.height() / itemsInTrack.toFloat()
                for (i in 0 until itemsInTrack) {
                    val top = area.top + i * cellH
                    cellRects.add(RectF(left, top, left + trackSpan, top + cellH))
                }
            } else {
                val top = area.top + t * (trackSpan + trackGap)
                val cellW = area.width() / itemsInTrack.toFloat()
                for (i in 0 until itemsInTrack) {
                    val left = area.left + i * cellW
                    cellRects.add(RectF(left, top, left + cellW, top + trackSpan))
                }
            }
        }

        // Variant 1 ("Soft Wells") draws recessed sculpted cushions behind each app slot
        if (config.variantIndex == 1 && (snapshot.hasUsagePermission || !forRemoteViews)) {
            val wellFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = WidgetSurfacePainter.withAlpha(
                    if (theme.isDark) Color.WHITE else theme.innerBorder,
                    if (theme.isDark) 0.08f else 0.14f
                )
            }
            val wellStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
                color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.35f)
            }
            for (cell in cellRects) {
                val wellSide = if (grid.isVertical) {
                    min(cell.width() * 0.94f, cell.height() * 0.88f).coerceAtLeast(18f)
                } else {
                    min(cell.width() * 0.88f, cell.height() * 0.94f).coerceAtLeast(18f)
                }
                val cx = cell.centerX()
                val cy = cell.centerY()
                val well = RectF(
                    cx - wellSide * 0.5f,
                    cy - wellSide * 0.5f,
                    cx + wellSide * 0.5f,
                    cy + wellSide * 0.5f
                )
                val rad = (wellSide * 0.26f).coerceIn(8f, 20f)
                canvas.drawRoundRect(well, rad, rad, wellFill)
                canvas.drawRoundRect(well, rad, rad, wellStroke)
            }
        }

        if (forRemoteViews) {
            // Interactive overlay handles icons and direct launch click PendingIntents on home screen
            return
        }

        // In-app live preview: pure icon-only dock/rail matched tightly to icon size
        val apps = snapshot.recentApps.take(count)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val fillRatioW = when {
            grid.isVertical -> 0.92f
            config.variantIndex == 2 -> 0.88f
            else -> 0.84f
        }
        val fillRatioH = when {
            grid.isVertical -> 0.86f
            config.variantIndex == 2 -> 0.95f
            else -> 0.90f
        }

        if (!snapshot.hasUsagePermission && apps.isEmpty()) {
            val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = WidgetSurfacePainter.withAlpha(theme.accentPrimary, 0.16f)
            }
            val slotRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2f
                color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.55f)
            }
            cellRects.forEachIndexed { idx, cell ->
                val cx = cell.centerX()
                val cy = cell.centerY()
                val iconSize = min(cell.width() * fillRatioW, cell.height() * fillRatioH).coerceAtLeast(18f)
                val iconRect = RectF(
                    cx - iconSize * 0.5f,
                    cy - iconSize * 0.5f,
                    cx + iconSize * 0.5f,
                    cy + iconSize * 0.5f
                )
                canvas.drawRoundRect(iconRect, iconSize * 0.26f, iconSize * 0.26f, slotPaint)
                canvas.drawRoundRect(iconRect, iconSize * 0.26f, iconSize * 0.26f, slotRing)
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = "${idx + 1}",
                    x = cx,
                    baselineY = cy + iconSize * 0.15f,
                    textSize = (iconSize * 0.36f).coerceIn(11f, 22f),
                    typeface = WidgetFontCache.uiFont(),
                    color = theme.primaryInk,
                    theme = theme,
                    bold = true
                )
            }
            return
        }

        for (i in cellRects.indices) {
            if (i >= apps.size) break
            val cell = cellRects[i]
            val entry = apps[i]
            val cx = cell.centerX()
            val cy = cell.centerY()
            val iconSize = min(cell.width() * fillRatioW, cell.height() * fillRatioH).coerceAtLeast(20f)
            val dst = RectF(
                cx - iconSize * 0.5f,
                cy - iconSize * 0.5f,
                cx + iconSize * 0.5f,
                cy + iconSize * 0.5f
            )
            val bmp = IconPackManager.resolveAppIconBitmap(
                context = context,
                packageName = entry.packageName,
                sizePx = iconSize.toInt().coerceIn(72, 224)
            )
            canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        }
    }

    /**
     * Renders Today's Live Screen Time & Focus Goal widget across all themes and sizes.
     */
    fun drawScreenTime(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snapshot: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val minDim = min(bounds.width(), bounds.height())

        if (!snapshot.hasUsagePermission) {
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = "SCREEN TIME",
                x = bounds.centerX(),
                baselineY = bounds.centerY() - minDim * 0.14f,
                textSize = (minDim * 0.15f).coerceIn(13f, 24f),
                typeface = WidgetFontCache.displayFont(theme),
                color = theme.accentPrimary,
                theme = theme,
                bold = true,
                letterSpacing = 0.08f
            )
            WidgetSurfacePainter.drawAtelierDivider(canvas, bounds.centerX(), bounds.centerY() - minDim * 0.02f, bounds.width() * 0.36f, theme)
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = "Tap to Grant Usage Access",
                x = bounds.centerX(),
                baselineY = bounds.centerY() + minDim * 0.22f,
                textSize = (minDim * 0.13f).coerceIn(11f, 20f),
                typeface = WidgetFontCache.uiFont(),
                color = theme.primaryInk,
                theme = theme,
                bold = true
            )
            return
        }

        val totalMins = snapshot.screenTimeTotalMins
        val goalMins = config.screenTimeGoalMins.coerceAtLeast(30)
        val progress = (totalMins.toFloat() / goalMins.toFloat()).coerceIn(0f, 1f)
        val totalText = formatMinutes(totalMins)
        val goalText = "OF ${formatMinutes(goalMins)} GOAL"
        val isOverGoal = totalMins > goalMins
        val meterColor = if (isOverGoal) Color.parseColor("#E5483B") else theme.accentPrimary

        // Compact 1x1 or 2x1 -> clean centered gauge/total
        if (sizeClass == WidgetSizeClass.MICRO_1X1 || sizeClass == WidgetSizeClass.PILL_2X1) {
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = "TODAY",
                x = bounds.centerX(),
                baselineY = bounds.top + bounds.height() * 0.24f,
                textSize = (minDim * 0.14f).coerceIn(10f, 16f),
                typeface = WidgetFontCache.uiFont(),
                color = theme.secondaryInk,
                theme = theme,
                bold = true,
                letterSpacing = 0.10f
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = totalText,
                x = bounds.centerX(),
                baselineY = bounds.centerY() + minDim * 0.14f,
                textSize = (minDim * 0.34f).coerceIn(22f, 48f),
                typeface = WidgetFontCache.displayFont(theme),
                color = theme.primaryInk,
                theme = theme,
                bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = goalText,
                x = bounds.centerX(),
                baselineY = bounds.bottom - bounds.height() * 0.08f,
                textSize = (minDim * 0.11f).coerceIn(9f, 15f),
                typeface = WidgetFontCache.monoFont(),
                color = meterColor,
                theme = theme,
                bold = true
            )
            return
        }

        when (config.variantIndex) {
            0 -> {
                // Focus Dial + Top Apps list side by side on wide, or stacked on square
                val wide = bounds.width() > bounds.height() * 1.25f
                if (wide) {
                    val dialR = (min(bounds.width() * 0.21f, bounds.height() * 0.41f)).coerceAtLeast(32f)
                    val dialCx = bounds.left + dialR * 1.18f
                    val dialCy = bounds.centerY() + bounds.height() * 0.03f
                    WidgetSurfacePainter.drawPrecisionGauge(
                        canvas = canvas,
                        cx = dialCx,
                        cy = dialCy,
                        radius = dialR,
                        fraction = progress,
                        centerValue = totalText,
                        subLabel = "TODAY",
                        theme = theme,
                        accentColor = meterColor
                    )

                    val listLeft = dialCx + dialR * 1.35f
                    val listRight = bounds.right - bounds.width() * 0.02f
                    drawTopAppsBars(
                        canvas = canvas,
                        area = RectF(listLeft, bounds.top + bounds.height() * 0.06f, listRight, bounds.bottom - bounds.height() * 0.04f),
                        header = goalText,
                        snapshot = snapshot,
                        theme = theme,
                        accentColor = meterColor,
                        maxItems = 3
                    )
                } else {
                    val dialR = (minDim * 0.34f).coerceAtLeast(30f)
                    WidgetSurfacePainter.drawPrecisionGauge(
                        canvas = canvas,
                        cx = bounds.centerX(),
                        cy = bounds.top + dialR * 1.18f,
                        radius = dialR,
                        fraction = progress,
                        centerValue = totalText,
                        subLabel = "TODAY",
                        theme = theme,
                        accentColor = meterColor
                    )
                    val topApp = snapshot.topUsageApps.firstOrNull()
                    val sub = if (topApp != null) {
                        "TOP: ${ellipsizeText(topApp.appLabel, 12)} (${formatMinutes(topApp.minutesToday)})"
                    } else {
                        goalText
                    }
                    WidgetSurfacePainter.drawSculptedText(
                        canvas = canvas,
                        text = sub,
                        x = bounds.centerX(),
                        baselineY = bounds.bottom - bounds.height() * 0.04f,
                        textSize = (minDim * 0.095f).coerceIn(10f, 16f),
                        typeface = WidgetFontCache.uiFont(),
                        color = theme.secondaryInk,
                        theme = theme,
                        bold = true
                    )
                }
            }

            1 -> {
                // Ranked Top Apps Horizontal Bars
                drawTopAppsBars(
                    canvas = canvas,
                    area = bounds,
                    header = "TODAY  •  $totalText",
                    snapshot = snapshot,
                    theme = theme,
                    accentColor = meterColor,
                    maxItems = if (sizeClass == WidgetSizeClass.STUDIO_4X3) 4 else 3
                )
            }

            else -> {
                // Compact Meter with Hero Total + Sculpted Goal Bar
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = "DAILY SCREEN TIME",
                    x = bounds.centerX(),
                    baselineY = bounds.top + bounds.height() * 0.18f,
                    textSize = (minDim * 0.11f).coerceIn(10f, 17f),
                    typeface = WidgetFontCache.uiFont(),
                    color = theme.secondaryInk,
                    theme = theme,
                    bold = true,
                    letterSpacing = 0.10f
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = totalText,
                    x = bounds.centerX(),
                    baselineY = bounds.top + bounds.height() * 0.56f,
                    textSize = (minDim * 0.36f).coerceIn(28f, 58f),
                    typeface = WidgetFontCache.displayFont(theme),
                    color = theme.primaryInk,
                    theme = theme,
                    bold = true
                )
                val barH = (bounds.height() * 0.11f).coerceIn(10f, 18f)
                val barRect = RectF(
                    bounds.left + bounds.width() * 0.06f,
                    bounds.top + bounds.height() * 0.68f,
                    bounds.right - bounds.width() * 0.06f,
                    bounds.top + bounds.height() * 0.68f + barH
                )
                drawLinearProgressBar(canvas, barRect, progress, theme, meterColor)
                val remain = (goalMins - totalMins)
                val footer = if (remain >= 0) "${formatMinutes(remain)} remaining of ${formatMinutes(goalMins)} goal"
                else "${formatMinutes(-remain)} over ${formatMinutes(goalMins)} goal"
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = footer,
                    x = bounds.centerX(),
                    baselineY = bounds.bottom - bounds.height() * 0.02f,
                    textSize = (minDim * 0.095f).coerceIn(10f, 15f),
                    typeface = WidgetFontCache.uiFont(),
                    color = theme.secondaryInk,
                    theme = theme,
                    bold = true
                )
            }
        }
    }

    private fun drawTopAppsBars(
        canvas: Canvas,
        area: RectF,
        header: String,
        snapshot: LiveDeviceSnapshot,
        theme: WidgetTheme,
        accentColor: Int,
        maxItems: Int
    ) {
        val headerSize = (area.height() * 0.11f).coerceIn(11f, 17f)
        WidgetSurfacePainter.drawSculptedText(
            canvas = canvas,
            text = header,
            x = area.left,
            baselineY = area.top + headerSize,
            textSize = headerSize,
            typeface = WidgetFontCache.uiFont(),
            color = theme.accentPrimary,
            theme = theme,
            align = Paint.Align.LEFT,
            bold = true,
            letterSpacing = 0.06f
        )

        val items = snapshot.topUsageApps.take(maxItems)
        if (items.isEmpty()) {
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = "No app usage recorded yet today",
                x = area.centerX(),
                baselineY = area.centerY() + headerSize * 0.5f,
                textSize = (area.height() * 0.11f).coerceIn(11f, 16f),
                typeface = WidgetFontCache.uiFont(),
                color = theme.secondaryInk,
                theme = theme
            )
            return
        }

        val listTop = area.top + headerSize * 1.65f
        val rowStep = (area.bottom - listTop) / items.size.coerceAtLeast(1)
        val labelSize = (rowStep * 0.34f).coerceIn(10f, 16f)
        val barH = (rowStep * 0.24f).coerceIn(6f, 12f)

        items.forEachIndexed { idx, app ->
            val yTop = listTop + idx * rowStep
            val nameY = yTop + labelSize
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = ellipsizeText(app.appLabel, 14),
                x = area.left,
                baselineY = nameY,
                textSize = labelSize,
                typeface = WidgetFontCache.uiFont(),
                color = theme.primaryInk,
                theme = theme,
                align = Paint.Align.LEFT,
                bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = formatMinutes(app.minutesToday),
                x = area.right,
                baselineY = nameY,
                textSize = labelSize,
                typeface = WidgetFontCache.monoFont(),
                color = theme.secondaryInk,
                theme = theme,
                align = Paint.Align.RIGHT,
                bold = true
            )
            val barTop = nameY + (rowStep * 0.14f).coerceIn(3f, 7f)
            val barRect = RectF(area.left, barTop, area.right, barTop + barH)
            val barTint = if (idx == 0) accentColor else theme.accentSecondary
            drawLinearProgressBar(canvas, barRect, app.shareFraction.coerceAtLeast(0.06f), theme, barTint)
        }
    }

    /**
     * Renders the Interactive Habit Tally & Streak Counter widget.
     * Left 28% = sculpted "-" button, Center 44% = count & streak, Right 28% = sculpted "+" button,
     * aligning 1:1 with the three clickable zones in widget_habit_counter_host.xml!
     */
    fun drawHabitCounter(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig
    ) {
        val theme = config.theme
        val minDim = min(bounds.width(), bounds.height())
        val count = config.habitCount.coerceAtLeast(0)
        val target = config.habitTarget.coerceAtLeast(1)
        val progress = (count.toFloat() / target.toFloat()).coerceIn(0f, 1f)
        val goalReached = count >= target
        val title = config.habitTitle.trim().ifBlank { "DAILY HABIT" }.uppercase(Locale.US)

        // Tactile circular - and + buttons positioned cleanly inside left & right interactive zones
        val btnR = (min(bounds.width() * 0.115f, bounds.height() * 0.24f)).coerceIn(16f, 36f)
        val btnCy = bounds.centerY() + bounds.height() * 0.04f
        val minusCx = bounds.left + btnR * 1.15f
        val plusCx = bounds.right - btnR * 1.15f

        drawTactileStepperButton(canvas, minusCx, btnCy, btnR, isPlus = false, theme = theme)
        drawTactileStepperButton(canvas, plusCx, btnCy, btnR, isPlus = true, theme = theme)

        val centerLeft = minusCx + btnR * 1.2f
        val centerRight = plusCx - btnR * 1.2f
        val centerX = (centerLeft + centerRight) * 0.5f
        val centerW = (centerRight - centerLeft).coerceAtLeast(40f)

        // Title header pill
        val titleSize = (minDim * 0.11f).coerceIn(10f, 17f)
        WidgetSurfacePainter.drawSculptedText(
            canvas = canvas,
            text = ellipsizeText(title, 15),
            x = centerX,
            baselineY = bounds.top + titleSize * 1.25f,
            textSize = titleSize,
            typeface = WidgetFontCache.uiFont(),
            color = theme.accentPrimary,
            theme = theme,
            bold = true,
            letterSpacing = 0.07f
        )

        when (config.variantIndex) {
            1 -> {
                // Progress Ring centered between - and +
                val ringR = (min(centerW * 0.44f, bounds.height() * 0.31f)).coerceAtLeast(22f)
                WidgetSurfacePainter.drawPrecisionGauge(
                    canvas = canvas,
                    cx = centerX,
                    cy = btnCy,
                    radius = ringR,
                    fraction = progress,
                    centerValue = "$count/$target",
                    subLabel = if (goalReached) "DONE" else "TODAY",
                    theme = theme,
                    accentColor = if (goalReached) Color.parseColor("#2EAD67") else theme.accentPrimary
                )
            }

            2 -> {
                // Hero count + Milestone Track
                val heroSize = (min(centerW * 0.34f, bounds.height() * 0.36f)).coerceIn(24f, 52f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = "$count / $target",
                    x = centerX,
                    baselineY = btnCy + heroSize * 0.12f,
                    textSize = heroSize,
                    typeface = WidgetFontCache.displayFont(theme),
                    color = theme.primaryInk,
                    theme = theme,
                    bold = true
                )
                val barH = (bounds.height() * 0.09f).coerceIn(7f, 14f)
                val barRect = RectF(
                    centerLeft + centerW * 0.04f,
                    btnCy + heroSize * 0.36f,
                    centerRight - centerW * 0.04f,
                    btnCy + heroSize * 0.36f + barH
                )
                drawLinearProgressBar(
                    canvas,
                    barRect,
                    progress,
                    theme,
                    if (goalReached) Color.parseColor("#2EAD67") else theme.accentPrimary
                )
            }

            else -> {
                // Sculpted Tally Plaque
                val heroSize = (min(centerW * 0.38f, bounds.height() * 0.40f)).coerceIn(26f, 58f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = "$count",
                    x = centerX,
                    baselineY = btnCy + heroSize * 0.24f,
                    textSize = heroSize,
                    typeface = WidgetFontCache.displayFont(theme),
                    color = theme.primaryInk,
                    theme = theme,
                    bold = true
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas = canvas,
                    text = "OF $target TARGET",
                    x = centerX,
                    baselineY = btnCy + heroSize * 0.54f,
                    textSize = (minDim * 0.095f).coerceIn(9f, 15f),
                    typeface = WidgetFontCache.monoFont(),
                    color = theme.secondaryInk,
                    theme = theme,
                    bold = true
                )
            }
        }

        // Bottom streak / status pill
        if (config.showDetailRow && sizeClass != WidgetSizeClass.MICRO_1X1) {
            val streakLabel = when {
                goalReached && config.habitStreak > 0 -> "GOAL MET  •  ${config.habitStreak}D STREAK"
                goalReached -> "DAILY GOAL MET ✓"
                config.habitStreak > 0 -> "${config.habitStreak} DAY STREAK"
                else -> "TAP − OR + TO TALLY"
            }
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = streakLabel,
                x = centerX,
                baselineY = bounds.bottom - bounds.height() * 0.03f,
                textSize = (minDim * 0.092f).coerceIn(9f, 14f),
                typeface = WidgetFontCache.uiFont(),
                color = if (goalReached) Color.parseColor("#2EAD67") else theme.secondaryInk,
                theme = theme,
                bold = true,
                letterSpacing = 0.04f
            )
        }
    }

    /**
     * Renders the Sticky Note / Formula Pin / Daily Checklist widget across all themes and sizes.
     */
    fun drawQuickNote(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig
    ) {
        val theme = config.theme
        val minDim = min(bounds.width(), bounds.height())
        val title = config.noteTitle.trim().ifBlank { "STICKY NOTE" }.uppercase(Locale.US)
        val rawBody = config.noteBody.trim().ifBlank { "Tap to write your note, formula, or daily checklist." }

        val titleSize = (minDim * 0.12f).coerceIn(11f, 19f)
        val headerY = bounds.top + titleSize * 1.2f

        if (config.variantIndex == 2) {
            // Variant 2: Centered Pinned Memo highlight plaque
            WidgetSurfacePainter.drawSculptedText(
                canvas = canvas,
                text = ellipsizeText(title, 20),
                x = bounds.centerX(),
                baselineY = headerY,
                textSize = titleSize,
                typeface = WidgetFontCache.uiFont(),
                color = theme.accentPrimary,
                theme = theme,
                bold = true,
                letterSpacing = 0.10f
            )
            WidgetSurfacePainter.drawAtelierDivider(canvas, bounds.centerX(), headerY + titleSize * 0.6f, bounds.width() * 0.36f, theme)

            val bodyTop = headerY + titleSize * 1.35f
            val bodySize = (minDim * 0.135f).coerceIn(13f, 23f)
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = bodySize
                typeface = WidgetFontCache.editorialFont()
                color = theme.primaryInk
                textAlign = Paint.Align.CENTER
            }
            val lines = wrapTextLines(rawBody, bodyPaint, bounds.width() * 0.88f, maxLines = 5)
            val lineH = bodySize * 1.32f
            val totalTextH = lines.size * lineH
            val startY = bodyTop + ((bounds.bottom - bodyTop - totalTextH) * 0.5f).coerceAtLeast(0f) + bodySize * 0.85f
            lines.forEachIndexed { idx, line ->
                canvas.drawText(line, bounds.centerX(), startY + idx * lineH, bodyPaint)
            }
            return
        }

        // Variant 0 ("Parchment Note") & Variant 1 ("Focus Checklist")
        WidgetSurfacePainter.drawSculptedText(
            canvas = canvas,
            text = ellipsizeText(title, 22),
            x = bounds.left,
            baselineY = headerY,
            textSize = titleSize,
            typeface = WidgetFontCache.displayFont(theme),
            color = theme.accentPrimary,
            theme = theme,
            align = Paint.Align.LEFT,
            bold = true,
            letterSpacing = 0.06f
        )

        val ruleY = headerY + titleSize * 0.52f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.6f
            color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.55f)
        }
        canvas.drawLine(bounds.left, ruleY, bounds.right, ruleY, dividerPaint)

        val isChecklist = config.variantIndex == 1
        val bodySize = when (sizeClass) {
            WidgetSizeClass.MICRO_1X1 -> (minDim * 0.13f).coerceIn(11f, 15f)
            WidgetSizeClass.PILL_2X1 -> (minDim * 0.14f).coerceIn(12f, 17f)
            else -> (minDim * 0.115f).coerceIn(13f, 20f)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = bodySize
            typeface = Typeface.create(WidgetFontCache.uiFont(), Typeface.NORMAL)
            color = theme.primaryInk
            textAlign = Paint.Align.LEFT
        }
        val bulletIndent = if (isChecklist) bodySize * 1.25f else 0f
        val lineH = bodySize * 1.38f
        val contentTop = ruleY + bodySize * 0.45f
        val maxLines = ((bounds.bottom - contentTop) / lineH).toInt().coerceIn(1, 8)
        val lines = wrapTextLines(rawBody, bodyPaint, (bounds.width() - bulletIndent).coerceAtLeast(40f), maxLines)

        val ruledLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1f
            color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.22f)
        }
        val bulletPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentPrimary
        }

        lines.forEachIndexed { idx, line ->
            val baseline = contentTop + bodySize * 0.92f + idx * lineH
            if (baseline > bounds.bottom + 2f) return@forEachIndexed
            if (isChecklist) {
                val r = (bodySize * 0.22f).coerceIn(3f, 5.5f)
                canvas.drawCircle(bounds.left + r * 1.4f, baseline - bodySize * 0.30f, r, bulletPaint)
            } else {
                canvas.drawLine(bounds.left, baseline + bodySize * 0.24f, bounds.right, baseline + bodySize * 0.24f, ruledLinePaint)
            }
            canvas.drawText(line, bounds.left + bulletIndent, baseline, bodyPaint)
        }
    }

    private fun drawTactileStepperButton(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        isPlus: Boolean,
        theme: WidgetTheme
    ) {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = if (isPlus) {
                LinearGradient(
                    cx, cy - radius, cx, cy + radius,
                    theme.accentPrimary,
                    theme.accentSecondary,
                    Shader.TileMode.CLAMP
                )
            } else {
                LinearGradient(
                    cx, cy - radius, cx, cy + radius,
                    WidgetSurfacePainter.withAlpha(theme.innerBorder, if (theme.isDark) 0.35f else 0.24f),
                    WidgetSurfacePainter.withAlpha(theme.shadowTint, if (theme.isDark) 0.55f else 0.18f),
                    Shader.TileMode.CLAMP
                )
            }
        }
        canvas.drawCircle(cx, cy, radius, fillPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (radius * 0.09f).coerceIn(1.4f, 3f)
            color = WidgetSurfacePainter.withAlpha(if (isPlus) theme.highlightRim else theme.innerBorder, 0.85f)
        }
        canvas.drawCircle(cx, cy, radius, rimPaint)

        val glyphPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isPlus) Color.WHITE else theme.primaryInk
            strokeWidth = (radius * 0.17f).coerceIn(2.4f, 5f)
            strokeCap = Paint.Cap.ROUND
        }
        val arm = radius * 0.42f
        canvas.drawLine(cx - arm, cy, cx + arm, cy, glyphPaint)
        if (isPlus) {
            canvas.drawLine(cx, cy - arm, cx, cy + arm, glyphPaint)
        }
    }

    private fun drawLinearProgressBar(
        canvas: Canvas,
        rect: RectF,
        fraction: Float,
        theme: WidgetTheme,
        accentColor: Int
    ) {
        val r = rect.height() * 0.5f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WidgetSurfacePainter.withAlpha(theme.secondaryInk, if (theme.isDark) 0.22f else 0.16f)
        }
        canvas.drawRoundRect(rect, r, r, trackPaint)
        val fillW = (rect.width() * fraction.coerceIn(0f, 1f)).coerceAtLeast(rect.height())
        val fillRect = RectF(rect.left, rect.top, (rect.left + fillW).coerceAtMost(rect.right), rect.bottom)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                fillRect.left, fillRect.top, fillRect.right, fillRect.top,
                accentColor,
                theme.accentSecondary,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(fillRect, r, r, fillPaint)
    }

    private fun wrapTextLines(
        text: String,
        paint: Paint,
        maxWidth: Float,
        maxLines: Int
    ): List<String> {
        val out = ArrayList<String>(maxLines)
        val paragraphs = text.split('\n')
        for (rawPara in paragraphs) {
            if (out.size >= maxLines) break
            val para = rawPara.trim()
            if (para.isEmpty()) continue
            val words = para.split(Regex("\\s+"))
            var current = StringBuilder()
            for (word in words) {
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (paint.measureText(candidate) <= maxWidth) {
                    current = StringBuilder(candidate)
                } else {
                    if (current.isNotEmpty()) {
                        out.add(current.toString())
                        if (out.size >= maxLines) break
                    }
                    current = StringBuilder(word)
                }
            }
            if (current.isNotEmpty() && out.size < maxLines) {
                out.add(current.toString())
            }
        }
        if (out.size == maxLines && paragraphs.size > maxLines) {
            val last = out.last()
            if (!last.endsWith("…")) {
                out[out.lastIndex] = ellipsizeText(last, (last.length - 1).coerceAtLeast(4))
            }
        }
        return out
    }

    fun formatMinutes(totalMins: Int): String {
        val safe = totalMins.coerceAtLeast(0)
        val h = safe / 60
        val m = safe % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    private fun ellipsizeText(text: String, maxChars: Int): String {
        val trimmed = text.trim()
        return if (trimmed.length <= maxChars) trimmed else trimmed.take((maxChars - 1).coerceAtLeast(1)) + "…"
    }
}
