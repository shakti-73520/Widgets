package com.example.widget.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import com.example.model.CountdownFormat
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeClass
import com.example.model.WidgetTheme
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.min

object WidgetTelemetryAndCockpitRenderers {

    fun drawTelemetry(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()
        val ramStr = String.format(Locale.US, "%.1f/%.0fGB", snap.ramUsedGb, snap.ramTotalGb)
        val storStr = String.format(Locale.US, "%.0fGB FREE", snap.storageFreeGb)

        // Micro 1x1 -> Single clean RAM gauge
        if (sizeClass == WidgetSizeClass.MICRO_1X1) {
            WidgetSurfacePainter.drawPrecisionGauge(
                canvas, cx, cy, min(w, h) * 0.42f, snap.ramPercent / 100f,
                "${snap.ramPercent}%", "RAM", theme
            )
            return
        }

        // Variant 1 = Command Bars
        if (config.variantIndex == 1) {
            val lblSize = (h * 0.115f).coerceIn(10f, 20f)
            val barH = (h * 0.11f).coerceIn(8f, 18f)
            val left = bounds.left + w * 0.03f
            val right = bounds.right - w * 0.03f

            WidgetSurfacePainter.drawSculptedText(
                canvas, "MEMORY  •  $ramStr", left, bounds.top + h * 0.18f,
                lblSize, WidgetFontCache.monoFont(), theme.primaryInk, theme, align = Paint.Align.LEFT, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.ramPercent}%", right, bounds.top + h * 0.18f,
                lblSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme, align = Paint.Align.RIGHT, bold = true
            )
            WidgetSurfacePainter.drawCraftProgressBar(
                canvas, RectF(left, bounds.top + h * 0.25f, right, bounds.top + h * 0.25f + barH),
                snap.ramPercent / 100f, theme
            )

            WidgetSurfacePainter.drawSculptedText(
                canvas, "STORAGE  •  $storStr", left, bounds.top + h * 0.58f,
                lblSize, WidgetFontCache.monoFont(), theme.primaryInk, theme, align = Paint.Align.LEFT, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.storagePercent}%", right, bounds.top + h * 0.58f,
                lblSize, WidgetFontCache.monoFont(), theme.accentSecondary, theme, align = Paint.Align.RIGHT, bold = true
            )
            WidgetSurfacePainter.drawCraftProgressBar(
                canvas, RectF(left, bounds.top + h * 0.65f, right, bounds.top + h * 0.65f + barH),
                snap.storagePercent / 100f, theme, theme.accentSecondary, theme.accentPrimary
            )

            if (config.showDetailRow && sizeClass != WidgetSizeClass.PILL_2X1) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "UPTIME ${snap.uptimeFormatted}  •  BATTERY ${snap.batteryLevel}%",
                    cx, bounds.bottom - h * 0.03f,
                    (h * 0.09f).coerceIn(9f, 17f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
                )
            }
            return
        }

        // Variant 2 = Cockpit Matrix (4 crisp telemetry tiles)
        if (config.variantIndex == 2) {
            val cols = if (sizeClass == WidgetSizeClass.PILL_2X1) 4 else 2
            val rows = 4 / cols
            val tileGap = min(w, h) * 0.06f
            val tileW = (w - tileGap * (cols - 1)) / cols
            val tileH = (h - tileGap * (rows - 1)) / rows
            val items = listOf(
                Triple("${snap.ramPercent}%", "MEMORY", theme.accentPrimary),
                Triple("${snap.storagePercent}%", "STORAGE", theme.accentSecondary),
                Triple("${snap.batteryLevel}%", "POWER", theme.primaryInk),
                Triple(snap.uptimeFormatted, "UPTIME", theme.primaryInk)
            )
            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = WidgetSurfacePainter.withAlpha(theme.secondaryInk, if (theme.isDark) 0.14f else 0.09f)
            }
            items.forEachIndexed { idx, (value, label, tint) ->
                val c = idx % cols
                val r = idx / cols
                val left = bounds.left + c * (tileW + tileGap)
                val top = bounds.top + r * (tileH + tileGap)
                val rect = RectF(left, top, left + tileW, top + tileH)
                val rad = min(tileW, tileH) * 0.18f
                canvas.drawRoundRect(rect, rad, rad, cardPaint)
                val vSize = min(tileH * 0.36f, tileW * 0.28f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, value, rect.centerX(), rect.centerY() + vSize * 0.12f,
                    vSize, WidgetFontCache.displayFont(theme), tint, theme, bold = true
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas, label, rect.centerX(), rect.bottom - tileH * 0.14f,
                    (tileH * 0.15f).coerceIn(9f, 16f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
                )
            }
            return
        }

        // Variant 0 = Twin Precision Rotary Dials
        val isStacked = sizeClass == WidgetSizeClass.SQUARE_2X2
        val radius = if (isStacked) {
            min(w * 0.21f, h * 0.26f)
        } else {
            min(w * 0.20f, h * 0.38f)
        }
        val dialY = if (sizeClass == WidgetSizeClass.STUDIO_4X3) bounds.top + h * 0.40f else cy
        val leftCx = bounds.left + w * 0.27f
        val rightCx = bounds.right - w * 0.27f

        WidgetSurfacePainter.drawPrecisionGauge(
            canvas, leftCx, dialY, radius, snap.ramPercent / 100f,
            "${snap.ramPercent}%", "RAM", theme, theme.accentPrimary
        )
        WidgetSurfacePainter.drawPrecisionGauge(
            canvas, rightCx, dialY, radius, snap.storagePercent / 100f,
            "${snap.storagePercent}%", "DISK", theme, theme.accentSecondary
        )
        if (sizeClass == WidgetSizeClass.STUDIO_4X3) {
            WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.22f, w * 0.40f, theme)
            WidgetSurfacePainter.drawSculptedText(
                canvas, "RAM $ramStr  •  $storStr  •  UP ${snap.uptimeFormatted}",
                cx, bounds.bottom - h * 0.08f,
                (h * 0.072f).coerceIn(10f, 18f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
            )
        }
    }

    fun drawMantra(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()

        val quoteFont = if (config.variantIndex == 1) WidgetFontCache.displayFont(theme) else WidgetFontCache.editorialFont()
        val maxTextW = w * 0.88f
        val baseSize = when (sizeClass) {
            WidgetSizeClass.MICRO_1X1 -> (min(w, h) * 0.145f).coerceIn(11f, 18f)
            WidgetSizeClass.PILL_2X1 -> (h * 0.19f).coerceIn(12f, 22f)
            WidgetSizeClass.SQUARE_2X2 -> (h * 0.115f).coerceIn(13f, 24f)
            WidgetSizeClass.WIDE_4X2 -> (h * 0.165f).coerceIn(15f, 28f)
            WidgetSizeClass.STUDIO_4X3 -> (h * 0.115f).coerceIn(18f, 34f)
        }

        // Ornamental opening quote glyph or Focus Stamp tag
        if (sizeClass != WidgetSizeClass.MICRO_1X1 && sizeClass != WidgetSizeClass.PILL_2X1) {
            val badgeText = when (config.variantIndex) {
                1 -> "DAILY FOCUS  •  #${String.format(Locale.US, "%02d", config.quoteIndex + 1)}"
                2 -> "✦  ATELIER ZEN  ✦"
                else -> "“"
            }
            val badgeSize = if (config.variantIndex == 0) (h * 0.22f).coerceIn(22f, 44f) else (h * 0.08f).coerceIn(10f, 18f)
            WidgetSurfacePainter.drawSculptedText(
                canvas, badgeText, cx, bounds.top + badgeSize * (if (config.variantIndex == 0) 0.92f else 1.2f),
                badgeSize, if (config.variantIndex == 0) WidgetFontCache.editorialFont() else WidgetFontCache.monoFont(),
                theme.accentPrimary, theme, bold = true, letterSpacing = if (config.variantIndex == 0) 0f else 0.14f
            )
        }

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseSize
            typeface = quoteFont
        }
        val lines = wrapText(snap.quoteText, textPaint, maxTextW, maxLines = if (sizeClass == WidgetSizeClass.PILL_2X1) 2 else 4)
        val lineHeight = baseSize * 1.28f
        val totalBlockH = lines.size * lineHeight
        val startY = cy - totalBlockH * 0.42f + baseSize * 0.5f

        lines.forEachIndexed { idx, line ->
            WidgetSurfacePainter.drawSculptedText(
                canvas, line, cx, startY + idx * lineHeight,
                baseSize, quoteFont, theme.primaryInk, theme, bold = config.variantIndex == 1
            )
        }

        if (config.showDetailRow && sizeClass != WidgetSizeClass.MICRO_1X1) {
            if (sizeClass != WidgetSizeClass.PILL_2X1) {
                WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.17f, w * 0.24f, theme)
            }
            WidgetSurfacePainter.drawSculptedText(
                canvas, "— ${snap.quoteAuthor.uppercase(Locale.getDefault())}  •  TAP TO CYCLE",
                cx, bounds.bottom - h * 0.04f,
                (h * 0.082f).coerceIn(9f, 16f), WidgetFontCache.monoFont(), theme.secondaryInk, theme,
                bold = true, letterSpacing = 0.08f
            )
        }
    }

    fun drawCockpit(
        context: Context,
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()
        val hourStr = if (config.use24Hour) String.format(Locale.US, "%02d", snap.hour24) else "${snap.hour12}"
        val minStr = String.format(Locale.US, "%02d", snap.minute)
        val secStr = String.format(Locale.US, "%02d", snap.second)
        val timeCompact = if (config.showSeconds) "$hourStr:$minStr:$secStr" else "$hourStr:$minStr"
        val dateLine = "${snap.dayOfWeekShort}, ${snap.monthShort} ${snap.dayOfMonth}"

        if (sizeClass == WidgetSizeClass.MICRO_1X1) {
            WidgetSurfacePainter.drawSculptedText(
                canvas, timeCompact, cx, cy - h * 0.04f,
                min(w, h) * (if (config.showSeconds) 0.22f else 0.32f),
                WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.batteryLevel}% • ${snap.dayOfMonth} ${snap.monthShort}", cx, cy + h * 0.28f,
                (h * 0.125f).coerceIn(10f, 18f), WidgetFontCache.monoFont(), theme.accentPrimary, theme, bold = true
            )
            return
        }

        // Variant 1 OR Pill 2x1 -> Sleek Horizontal Command Strip
        if (config.variantIndex == 1 || sizeClass == WidgetSizeClass.PILL_2X1) {
            val timeSize = min(h * 0.44f, w * (if (config.showSeconds) 0.135f else 0.17f))
            WidgetSurfacePainter.drawSculptedText(
                canvas, timeCompact, bounds.left + w * 0.03f, cy + timeSize * 0.16f,
                timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                align = Paint.Align.LEFT, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, dateLine, bounds.left + w * 0.03f, bounds.bottom - h * 0.05f,
                (h * 0.135f).coerceIn(10f, 18f), WidgetFontCache.uiFont(), theme.secondaryInk, theme,
                align = Paint.Align.LEFT, bold = true
            )
            val gaugeR = min(h * 0.36f, w * 0.14f)
            WidgetSurfacePainter.drawPrecisionGauge(
                canvas, bounds.right - gaugeR - w * 0.04f, cy, gaugeR,
                snap.batteryLevel / 100f, "${snap.batteryLevel}%", if (snap.isCharging) "CHG" else "BAT", theme
            )
            return
        }

        // Variant 2 -> Bento Quad inside unified bezel
        if (config.variantIndex == 2) {
            val gap = min(w, h) * 0.055f
            val halfW = (w - gap) * 0.5f
            val halfH = (h - gap) * 0.5f
            val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = WidgetSurfacePainter.withAlpha(theme.secondaryInk, if (theme.isDark) 0.14f else 0.09f)
            }
            val r = min(halfW, halfH) * 0.18f

            val t1 = RectF(bounds.left, bounds.top, bounds.left + halfW, bounds.top + halfH)
            val t2 = RectF(t1.right + gap, bounds.top, bounds.right, bounds.top + halfH)
            val t3 = RectF(bounds.left, t1.bottom + gap, bounds.left + halfW, bounds.bottom)
            val t4 = RectF(t1.right + gap, t1.bottom + gap, bounds.right, bounds.bottom)

            listOf(t1, t2, t3, t4).forEach { canvas.drawRoundRect(it, r, r, tileBg) }

            // Tile 1: Time
            WidgetSurfacePainter.drawSculptedText(
                canvas, timeCompact, t1.centerX(), t1.centerY() + halfH * 0.12f,
                min(halfH * 0.42f, halfW * (if (config.showSeconds) 0.21f else 0.30f)),
                WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, if (config.use24Hour) "24H TIME" else snap.amPm, t1.centerX(), t1.bottom - halfH * 0.12f,
                (halfH * 0.15f).coerceIn(9f, 16f), WidgetFontCache.monoFont(), theme.accentPrimary, theme, bold = true
            )

            // Tile 2: Date
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.dayOfMonth}", t2.centerX(), t2.centerY() + halfH * 0.12f,
                min(halfH * 0.46f, halfW * 0.34f), WidgetFontCache.displayFont(theme), theme.accentPrimary, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.dayOfWeekShort} ${snap.monthShort}", t2.centerX(), t2.bottom - halfH * 0.12f,
                (halfH * 0.15f).coerceIn(9f, 16f), WidgetFontCache.uiFont(), theme.secondaryInk, theme, bold = true
            )

            // Tile 3: Battery
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.batteryLevel}%", t3.centerX(), t3.centerY() + halfH * 0.10f,
                min(halfH * 0.38f, halfW * 0.30f), WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, if (snap.isCharging) "CHARGING" else "BATTERY", t3.centerX(), t3.bottom - halfH * 0.12f,
                (halfH * 0.14f).coerceIn(9f, 16f), WidgetFontCache.monoFont(), theme.accentSecondary, theme, bold = true
            )

            // Tile 4: Storage & RAM
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.storagePercent}%", t4.centerX(), t4.centerY() + halfH * 0.10f,
                min(halfH * 0.38f, halfW * 0.30f), WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "DISK • RAM ${snap.ramPercent}%", t4.centerX(), t4.bottom - halfH * 0.12f,
                (halfH * 0.135f).coerceIn(8f, 15f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
            )
            return
        }

        // Variant 0 = Flagship Master Dashboard
        val topH = h * 0.56f
        val timeSize = min(topH * 0.58f, w * (if (config.showSeconds) 0.128f else 0.175f))
        WidgetSurfacePainter.drawSculptedText(
            canvas, if (config.use24Hour) timeCompact else "$timeCompact ${snap.amPm}",
            bounds.left + w * 0.03f, bounds.top + topH * 0.52f,
            timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
            align = Paint.Align.LEFT, bold = true
        )
        WidgetSurfacePainter.drawSculptedText(
            canvas, "${snap.dayOfWeekFull.uppercase(Locale.getDefault())} • ${snap.monthShort} ${snap.dayOfMonth}",
            bounds.left + w * 0.03f, bounds.top + topH * 0.84f,
            (h * 0.092f).coerceIn(10f, 19f), WidgetFontCache.uiFont(), theme.secondaryInk, theme,
            align = Paint.Align.LEFT, bold = true, letterSpacing = 0.07f
        )

        // Sculpted mini battery capsule on top-right
        val capH = topH * 0.80f
        val capW = (capH * 0.56f).coerceAtMost(w * 0.18f)
        WidgetSurfacePainter.drawLiquidBatteryCapsule(
            context, canvas, RectF(bounds.right - capW - w * 0.03f, bounds.top + topH * 0.08f, bounds.right - w * 0.03f, bounds.top + topH * 0.08f + capH),
            snap.batteryLevel, snap.isCharging, theme
        )

        WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.top + topH + h * 0.05f, w * 0.44f, theme)

        // Bottom telemetry strip: Power + Memory + Storage
        val botY = bounds.top + topH + h * 0.24f
        val statSize = (h * 0.115f).coerceIn(12f, 24f)
        val lblSize = (h * 0.075f).coerceIn(9f, 16f)
        val cols = listOf(
            Triple("${snap.batteryLevel}%", if (snap.isCharging) "CHARGING" else "POWER", bounds.left + w * 0.16f),
            Triple("${snap.ramPercent}%", "MEMORY", cx),
            Triple("${snap.storagePercent}%", "STORAGE", bounds.right - w * 0.16f)
        )
        cols.forEach { (v, l, xPos) ->
            WidgetSurfacePainter.drawSculptedText(
                canvas, v, xPos, botY, statSize, WidgetFontCache.displayFont(theme), theme.accentPrimary, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, l, xPos, botY + lblSize * 1.45f, lblSize, WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
            )
        }
    }

    data class CountdownBreakdown(
        val isReached: Boolean,
        val totalDays: Int,
        val totalWeeks: Int,
        val daysAfterTotalWeeks: Int,
        val totalHours: Int,
        val calendarMonths: Int,
        val daysAfterMonths: Int,
        val weeksAfterMonths: Int,
        val daysAfterMonthsAndWeeks: Int,
        val remHours: Int,
        val remMins: Int,
        val remSecs: Int
    )

    private data class CountdownCell(
        val value: String,
        val label: String,
        val shortUnit: String,
        val isAccent: Boolean = false
    )

    fun computeCountdownBreakdown(nowMillis: Long, targetCal: Calendar): CountdownBreakdown {
        val diffMs = (targetCal.timeInMillis - nowMillis).coerceAtLeast(0L)
        if (diffMs == 0L) {
            return CountdownBreakdown(
                isReached = true,
                totalDays = 0,
                totalWeeks = 0,
                daysAfterTotalWeeks = 0,
                totalHours = 0,
                calendarMonths = 0,
                daysAfterMonths = 0,
                weeksAfterMonths = 0,
                daysAfterMonthsAndWeeks = 0,
                remHours = 0,
                remMins = 0,
                remSecs = 0
            )
        }
        val totalSecs = diffMs / 1000L
        val totalHours = (totalSecs / 3_600L).toInt()
        val totalDays = (totalSecs / 86_400L).toInt()
        val remHours = ((totalSecs % 86_400L) / 3_600L).toInt()
        val remMins = ((totalSecs % 3_600L) / 60L).toInt()
        val remSecs = (totalSecs % 60L).toInt()
        val totalWeeks = totalDays / 7
        val daysAfterTotalWeeks = totalDays % 7

        // Calendar-exact whole months from nowMillis up to targetCal
        var months = 0
        val probe = Calendar.getInstance().apply { timeInMillis = nowMillis }
        while (months < 1200) {
            val next = (probe.clone() as Calendar).apply { add(Calendar.MONTH, 1) }
            if (next.timeInMillis <= targetCal.timeInMillis) {
                probe.timeInMillis = next.timeInMillis
                months++
            } else {
                break
            }
        }
        val remAfterMonthsMs = (targetCal.timeInMillis - probe.timeInMillis).coerceAtLeast(0L)
        val daysAfterMonths = (remAfterMonthsMs / 86_400_000L).toInt()
        val weeksAfterMonths = daysAfterMonths / 7
        val daysAfterMonthsAndWeeks = daysAfterMonths % 7

        return CountdownBreakdown(
            isReached = false,
            totalDays = totalDays,
            totalWeeks = totalWeeks,
            daysAfterTotalWeeks = daysAfterTotalWeeks,
            totalHours = totalHours,
            calendarMonths = months,
            daysAfterMonths = daysAfterMonths,
            weeksAfterMonths = weeksAfterMonths,
            daysAfterMonthsAndWeeks = daysAfterMonthsAndWeeks,
            remHours = remHours,
            remMins = remMins,
            remSecs = remSecs
        )
    }

    fun drawCountdown(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val isRoyal = theme == WidgetTheme.ROYAL_HELM
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()
        val title = config.countdownTitle.trim().ifEmpty { "NEET" }.uppercase(Locale.getDefault()).take(18)

        val targetCal = parseIsoDateLocalMidnight(config.countdownTargetDate)
        val bd = computeCountdownBreakdown(snap.timeMillis, targetCal)
        val dateStamp = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.US)
            .format(targetCal.time)
            .uppercase(Locale.US)
        val numberFmt = NumberFormat.getIntegerInstance(Locale.US)

        // Subtle decorative badge pill for the event name (e.g. "NEET")
        fun drawEventSeal(label: String, pillCx: Float, pillCy: Float, fontSize: Float, maxW: Float) {
            val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = fontSize
                typeface = android.graphics.Typeface.create(WidgetFontCache.monoFont(), android.graphics.Typeface.BOLD)
                letterSpacing = 0.10f
                textAlign = Paint.Align.CENTER
                color = if (isRoyal) Color.parseColor("#FFF4D2") else if (theme.isDark) Color.parseColor("#FFFFFF") else Color.parseColor("#FFFDF7")
            }
            val measured = txtPaint.measureText(label)
            val padX = fontSize * 0.85f
            val pillW = (measured + padX * 2f).coerceAtMost(maxW)
            val pillH = fontSize * 1.72f
            val r = RectF(pillCx - pillW * 0.5f, pillCy - pillH * 0.5f, pillCx + pillW * 0.5f, pillCy + pillH * 0.5f)
            val bg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isRoyal) Color.parseColor("#C9261F") else theme.accentPrimary
            }
            canvas.drawRoundRect(r, pillH * 0.5f, pillH * 0.5f, bg)
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (pillH * 0.08f).coerceIn(1f, 2.2f)
                color = if (isRoyal) Color.parseColor("#FAD476") else WidgetSurfacePainter.withAlpha(theme.highlightRim, 0.7f)
            }
            canvas.drawRoundRect(r, pillH * 0.5f, pillH * 0.5f, rim)
            val fm = txtPaint.fontMetrics
            canvas.drawText(label, pillCx, pillCy - (fm.ascent + fm.descent) * 0.5f, txtPaint)
        }

        // Build unit cells & single-unit metadata according to selected CountdownFormat
        val fmt = config.countdownFormat
        val cells: List<CountdownCell> = when (fmt) {
            CountdownFormat.DAYS -> listOf(
                CountdownCell(
                    value = numberFmt.format(bd.totalDays),
                    label = if (bd.isReached) "ARRIVED" else if (bd.totalDays == 1) "DAY LEFT" else "DAYS LEFT",
                    shortUnit = "D"
                )
            )
            CountdownFormat.WEEKS -> listOf(
                CountdownCell(
                    value = numberFmt.format(bd.totalWeeks),
                    label = if (bd.isReached) "ARRIVED" else if (bd.totalWeeks == 1) "WEEK LEFT" else "WEEKS LEFT",
                    shortUnit = "W"
                )
            )
            CountdownFormat.MONTHS -> listOf(
                CountdownCell(
                    value = numberFmt.format(bd.calendarMonths),
                    label = if (bd.isReached) "ARRIVED" else if (bd.calendarMonths == 1) "MONTH LEFT" else "MONTHS LEFT",
                    shortUnit = "MO"
                )
            )
            CountdownFormat.HOURS -> listOf(
                CountdownCell(
                    value = numberFmt.format(bd.totalHours),
                    label = if (bd.isReached) "ARRIVED" else if (bd.totalHours == 1) "HOUR LEFT" else "HOURS LEFT",
                    shortUnit = "HR"
                )
            )
            CountdownFormat.MONTHS_WEEKS_DAYS -> listOf(
                CountdownCell("${bd.calendarMonths}", if (bd.calendarMonths == 1) "MONTH" else "MONTHS", "M"),
                CountdownCell("${bd.weeksAfterMonths}", if (bd.weeksAfterMonths == 1) "WEEK" else "WEEKS", "W"),
                CountdownCell("${bd.daysAfterMonthsAndWeeks}", if (bd.daysAfterMonthsAndWeeks == 1) "DAY" else "DAYS", "D", isAccent = true)
            )
            CountdownFormat.MONTHS_DAYS -> listOf(
                CountdownCell("${bd.calendarMonths}", if (bd.calendarMonths == 1) "MONTH" else "MONTHS", "M"),
                CountdownCell("${bd.daysAfterMonths}", if (bd.daysAfterMonths == 1) "DAY" else "DAYS", "D", isAccent = true)
            )
            CountdownFormat.WEEKS_DAYS -> listOf(
                CountdownCell("${bd.totalWeeks}", if (bd.totalWeeks == 1) "WEEK" else "WEEKS", "W"),
                CountdownCell("${bd.daysAfterTotalWeeks}", if (bd.daysAfterTotalWeeks == 1) "DAY" else "DAYS", "D", isAccent = true)
            )
            CountdownFormat.MONTHS_WEEKS_DAYS_HOURS -> listOf(
                CountdownCell("${bd.calendarMonths}", "MO", "M"),
                CountdownCell("${bd.weeksAfterMonths}", "WK", "W"),
                CountdownCell("${bd.daysAfterMonthsAndWeeks}", "DAY", "D"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remHours), "HR", "H", isAccent = true)
            )
            CountdownFormat.WEEKS_DAYS_HOURS_MINS -> listOf(
                CountdownCell("${bd.totalWeeks}", "WK", "W"),
                CountdownCell("${bd.daysAfterTotalWeeks}", "DAY", "D"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remHours), "HR", "H"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remMins), "MIN", "M", isAccent = true)
            )
            CountdownFormat.DAYS_HOURS_MINS_SECS -> listOf(
                CountdownCell(String.format(Locale.US, "%02d", bd.totalDays), "DAYS", "D"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remHours), "HRS", "H"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remMins), "MIN", "M"),
                CountdownCell(String.format(Locale.US, "%02d", bd.remSecs), "SEC", "S", isAccent = true)
            )
        }

        val detailCaption = when {
            bd.isReached -> "TARGET REACHED  •  $dateStamp"
            fmt == CountdownFormat.MONTHS && bd.daysAfterMonths > 0 -> "+${bd.daysAfterMonths}D  •  $dateStamp"
            fmt == CountdownFormat.WEEKS && bd.daysAfterTotalWeeks > 0 -> "+${bd.daysAfterTotalWeeks}D  •  $dateStamp"
            else -> dateStamp
        }

        val compactSummary = if (cells.size == 1) {
            "${cells[0].value} ${cells[0].label}"
        } else {
            cells.joinToString(" ") { "${it.value}${it.shortUnit}" }
        }

        // Helper: draws multi-unit row (either clean columns with dividers or recessed Chrono Tiles)
        fun drawUnitBand(
            bandRect: RectF,
            drawTiles: Boolean
        ) {
            val count = cells.size.coerceAtLeast(1)
            val bandW = bandRect.width()
            val bandH = bandRect.height()

            // Micro 1x1 compact handling for 3 or 4 units -> 2x2 grid so every unit stays crisp & readable
            if (sizeClass == WidgetSizeClass.MICRO_1X1 && count >= 3) {
                val cols = 2
                val rows = 2
                val gap = min(bandW, bandH) * 0.06f
                val cellW = (bandW - gap) * 0.5f
                val cellH = (bandH - gap) * 0.5f
                val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = WidgetSurfacePainter.withAlpha(
                        if (isRoyal) Color.parseColor("#8B5A2B") else theme.secondaryInk,
                        if (theme.isDark) 0.18f else 0.10f
                    )
                }
                val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.1f
                    color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.55f)
                }
                cells.forEachIndexed { idx, cell ->
                    val rIdx = idx / cols
                    val cIdx = idx % cols
                    val rect = RectF(
                        bandRect.left + cIdx * (cellW + gap),
                        bandRect.top + rIdx * (cellH + gap),
                        bandRect.left + cIdx * (cellW + gap) + cellW,
                        bandRect.top + rIdx * (cellH + gap) + cellH
                    )
                    if (drawTiles) {
                        val rr = min(cellW, cellH) * 0.22f
                        canvas.drawRoundRect(rect, rr, rr, tileBg)
                        canvas.drawRoundRect(rect, rr, rr, tileBorder)
                    }
                    val vSize = min(cellH * 0.52f, cellW * (if (cell.value.length >= 3) 0.44f else 0.56f)).coerceIn(11f, 24f)
                    val lSize = (cellH * 0.24f).coerceIn(7f, 11f)
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, cell.value, rect.centerX(), rect.centerY() + vSize * 0.10f,
                        vSize, WidgetFontCache.displayFont(theme),
                        if (cell.isAccent) theme.accentPrimary else theme.primaryInk, theme, bold = true
                    )
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, cell.label.take(3), rect.centerX(), rect.bottom - lSize * 0.35f,
                        lSize, WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
                    )
                }
                return
            }

            val gap = if (drawTiles) (bandW * 0.032f).coerceIn(4f, 12f) else 0f
            val slotW = (bandW - gap * (count - 1)) / count.toFloat()
            val maxChars = cells.maxOf { it.value.length }.coerceAtLeast(2)
            val widthPerChar = (slotW * (if (drawTiles) 0.84f else 0.90f)) / (maxChars * 0.62f)
            val valSize = min(
                bandH * (if (count == 1) 0.58f else if (drawTiles) 0.44f else 0.48f),
                widthPerChar
            ).coerceIn(13f, if (count == 1) 82f else 54f)
            val lblSize = min(
                bandH * (if (count == 1) 0.18f else 0.17f),
                slotW * 0.24f
            ).coerceIn(8f, 18f)

            val tileBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isRoyal) {
                    Color.parseColor("#24B68852")
                } else {
                    WidgetSurfacePainter.withAlpha(theme.secondaryInk, if (theme.isDark) 0.18f else 0.09f)
                }
            }
            val tileBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.25f
                color = WidgetSurfacePainter.withAlpha(theme.innerBorder, if (isRoyal) 0.72f else 0.50f)
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.25f
                color = WidgetSurfacePainter.withAlpha(theme.innerBorder, 0.55f)
            }

            cells.forEachIndexed { i, cell ->
                val left = bandRect.left + i * (slotW + gap)
                val slotRect = RectF(left, bandRect.top, left + slotW, bandRect.bottom)
                if (drawTiles) {
                    val rr = min(slotW, bandH) * 0.18f
                    canvas.drawRoundRect(slotRect, rr, rr, tileBg)
                    canvas.drawRoundRect(slotRect, rr, rr, tileBorder)
                } else if (i > 0) {
                    val divX = left
                    canvas.drawLine(
                        divX, bandRect.top + bandH * 0.16f,
                        divX, bandRect.bottom - bandH * 0.16f,
                        dividerPaint
                    )
                }

                val colColor = if (cell.isAccent && count > 1) theme.accentPrimary else theme.primaryInk
                val valY = slotRect.centerY() + valSize * 0.14f - lblSize * 0.42f
                val lblY = (valY + lblSize * 1.48f).coerceAtMost(slotRect.bottom - lblSize * 0.35f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, cell.value, slotRect.centerX(), valY,
                    valSize, WidgetFontCache.displayFont(theme), colColor, theme, bold = true
                )
                val labelText = if (count >= 4 || slotW < 64f) cell.label.take(4) else cell.label
                WidgetSurfacePainter.drawSculptedText(
                    canvas, labelText, slotRect.centerX(), lblY,
                    lblSize,
                    if (isRoyal && count == 1) WidgetFontCache.royalSubFont() else WidgetFontCache.monoFont(),
                    if (count == 1) theme.accentPrimary else theme.secondaryInk,
                    theme, bold = true, letterSpacing = if (count >= 4) 0.04f else 0.08f
                )
            }
        }

        // VARIANT 2 = Horizon Progress Bar Countdown (works with EVERY single or combined format!)
        if (config.variantIndex == 2) {
            val progress = (1f - (bd.totalDays.toFloat() / 365f)).coerceIn(0.06f, 1f)
            val badgeSize = (h * 0.12f).coerceIn(9f, 17f)
            WidgetSurfacePainter.drawSculptedText(
                canvas, title, bounds.left + w * 0.04f, bounds.top + h * 0.18f,
                badgeSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme,
                align = Paint.Align.LEFT, bold = true, letterSpacing = 0.10f
            )
            if (sizeClass != WidgetSizeClass.MICRO_1X1) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, fmt.shortLabel, bounds.right - w * 0.04f, bounds.top + h * 0.18f,
                    (h * 0.095f).coerceIn(8f, 14f), WidgetFontCache.monoFont(), theme.secondaryInk, theme,
                    align = Paint.Align.RIGHT, bold = true
                )
            }

            val barH = (h * 0.10f).coerceIn(7f, 15f)
            val barTop = bounds.bottom - barH * (if (config.showDetailRow) 2.45f else 1.35f)
            val bandRect = RectF(
                bounds.left + w * 0.03f,
                bounds.top + h * 0.24f,
                bounds.right - w * 0.03f,
                (barTop - h * 0.05f).coerceAtLeast(bounds.top + h * 0.45f)
            )
            drawUnitBand(bandRect, drawTiles = false)

            WidgetSurfacePainter.drawCraftProgressBar(
                canvas,
                RectF(bounds.left + w * 0.04f, barTop, bounds.right - w * 0.04f, barTop + barH),
                progress, theme
            )
            if (config.showDetailRow) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, detailCaption, cx, bounds.bottom - h * 0.03f,
                    (h * 0.095f).coerceIn(8f, 16f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
                )
            }
            return
        }

        // VARIANT 1 = Chrono Tiles (Recessed modular cards for every unit!)
        if (config.variantIndex == 1) {
            val badgeSize = (h * (if (sizeClass == WidgetSizeClass.MICRO_1X1) 0.125f else 0.115f)).coerceIn(9f, 18f)
            drawEventSeal(
                if (sizeClass == WidgetSizeClass.MICRO_1X1) title.take(8) else title,
                cx, bounds.top + h * 0.135f, badgeSize, w * 0.86f
            )
            val bottomReserve = if (config.showDetailRow && sizeClass != WidgetSizeClass.MICRO_1X1 && sizeClass != WidgetSizeClass.PILL_2X1) {
                h * 0.15f
            } else {
                h * 0.04f
            }
            val bandRect = RectF(
                bounds.left + w * 0.03f,
                bounds.top + h * 0.265f,
                bounds.right - w * 0.03f,
                bounds.bottom - bottomReserve
            )
            drawUnitBand(bandRect, drawTiles = true)

            if (config.showDetailRow && sizeClass != WidgetSizeClass.MICRO_1X1 && sizeClass != WidgetSizeClass.PILL_2X1) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, detailCaption, cx, bounds.bottom - h * 0.035f,
                    (h * 0.092f).coerceIn(8f, 16f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
                )
            }
            return
        }

        // VARIANT 0 (Default) = Atelier Seal (Flagship sculpted hero plaque for single & combined formats!)
        if (cells.size == 1 && sizeClass == WidgetSizeClass.PILL_2X1) {
            val hero = cells[0]
            val numSize = min(
                h * 0.62f,
                (w * 0.44f) / (hero.value.length.coerceAtLeast(2) * 0.56f)
            ).coerceIn(18f, 60f)
            WidgetSurfacePainter.drawSculptedText(
                canvas, hero.value, bounds.left + w * 0.05f, cy + numSize * 0.34f,
                numSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                align = Paint.Align.LEFT, bold = true
            )
            val rightX = bounds.right - w * 0.04f
            val badgeW = w * 0.44f
            drawEventSeal(title, rightX - badgeW * 0.45f, cy - h * 0.18f, (h * 0.155f).coerceIn(9f, 16f), badgeW)
            WidgetSurfacePainter.drawSculptedText(
                canvas, hero.label, rightX, cy + h * 0.14f,
                (h * 0.145f).coerceIn(9f, 16f), WidgetFontCache.monoFont(), theme.accentPrimary, theme,
                align = Paint.Align.RIGHT, bold = true, letterSpacing = 0.06f
            )
            if (config.showDetailRow) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, detailCaption, rightX, bounds.bottom - h * 0.05f,
                    (h * 0.125f).coerceIn(8f, 14f), WidgetFontCache.uiFont(), theme.secondaryInk, theme,
                    align = Paint.Align.RIGHT, bold = true
                )
            }
            return
        }

        val badgeSize = (h * (if (sizeClass == WidgetSizeClass.STUDIO_4X3) 0.085f else if (sizeClass == WidgetSizeClass.MICRO_1X1) 0.125f else 0.115f)).coerceIn(9f, 20f)
        drawEventSeal(
            if (sizeClass == WidgetSizeClass.MICRO_1X1) title.take(8) else title,
            cx, bounds.top + h * 0.14f, badgeSize, w * 0.84f
        )

        val showFooter = config.showDetailRow && sizeClass != WidgetSizeClass.MICRO_1X1 && sizeClass != WidgetSizeClass.PILL_2X1
        val bandRect = RectF(
            bounds.left + w * 0.03f,
            bounds.top + h * 0.26f,
            bounds.right - w * 0.03f,
            bounds.bottom - (if (showFooter) h * 0.20f else h * 0.05f)
        )
        drawUnitBand(bandRect, drawTiles = false)

        if (showFooter) {
            WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.155f, w * 0.34f, theme)
            WidgetSurfacePainter.drawSculptedText(
                canvas, detailCaption, cx, bounds.bottom - h * 0.03f,
                (h * 0.092f).coerceIn(8f, 17f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.06f
            )
        } else if (sizeClass == WidgetSizeClass.MICRO_1X1 && cells.size == 1 && config.showDetailRow) {
            // Keep clean single-unit micro footer if extra detail applies
            val microHint = if (bd.isReached) "ARRIVED" else compactSummary.take(12)
            if (microHint.isEmpty()) return
        }
    }

    fun parseIsoDateLocalMidnight(isoDate: String): java.util.Calendar {
        val cal = java.util.Calendar.getInstance()
        val parts = isoDate.trim().split("-")
        if (parts.size == 3) {
            val y = parts[0].toIntOrNull()
            val m = parts[1].toIntOrNull()
            val d = parts[2].toIntOrNull()
            if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
                cal.set(y, m - 1, d, 0, 0, 0)
                cal.set(java.util.Calendar.MILLISECOND, 0)
                return cal
            }
        }
        // Default fallback: +180 days from today
        cal.add(java.util.Calendar.DAY_OF_YEAR, 180)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 0)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        return cal
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float, maxLines: Int): List<String> {
        val words = text.split(" ")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) {
                    lines.add(current.toString())
                    if (lines.size >= maxLines) return lines
                }
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty() && lines.size < maxLines) {
            lines.add(current.toString())
        }
        return lines
    }
}
