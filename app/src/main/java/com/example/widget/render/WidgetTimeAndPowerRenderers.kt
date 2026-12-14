package com.example.widget.render

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import com.example.model.LiveDeviceSnapshot
import com.example.model.WidgetConfig
import com.example.model.WidgetSizeClass
import com.example.model.WidgetTheme
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object WidgetTimeAndPowerRenderers {

    fun drawClock(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val hourStr = if (config.use24Hour) String.format(Locale.US, "%02d", snap.hour24) else "${snap.hour12}"
        val minStr = String.format(Locale.US, "%02d", snap.minute)
        val secStr = String.format(Locale.US, "%02d", snap.second)
        val coreTime = if (config.showSeconds) "$hourStr:$minStr:$secStr" else "$hourStr:$minStr"
        val timeText = if (config.use24Hour) coreTime else "$coreTime ${snap.amPm}"
        val shortDate = "${snap.dayOfWeekShort}, ${snap.monthShort} ${snap.dayOfMonth}"
        val fullDate = "${snap.dayOfWeekFull} • ${snap.monthFull} ${snap.dayOfMonth}"

        // Variant 1 = Atelier Analog Dial
        if (config.variantIndex == 1) {
            drawAnalogClock(canvas, bounds, sizeClass, config, snap, shortDate, timeText)
            return
        }

        // Variant 2 = Dual Horizon (Local + UTC + Day Progress)
        if (config.variantIndex == 2) {
            drawDualHorizonClock(canvas, bounds, sizeClass, config, snap, hourStr, minStr, secStr, shortDate)
            return
        }

        // Variant 0 = Grand Digital (adapts structure dramatically per sizeClass)
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()

        when (sizeClass) {
            WidgetSizeClass.MICRO_1X1 -> {
                val numSize = min(w * 0.56f, h * 0.42f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, hourStr, cx, cy - numSize * 0.08f, numSize,
                    WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas, minStr, cx, cy + numSize * 0.72f, numSize,
                    WidgetFontCache.displayFont(theme), theme.accentPrimary, theme, bold = true
                )
                if (config.showSeconds) {
                    val sSize = (h * 0.14f).coerceIn(10f, 20f)
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, ":$secStr", cx, bounds.bottom - sSize * 0.15f,
                        sSize, WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.08f
                    )
                } else if (config.showDetailRow) {
                    val dSize = (h * 0.13f).coerceIn(10f, 20f)
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, "${snap.dayOfWeekShort} ${snap.dayOfMonth}", cx, bounds.bottom - dSize * 0.2f,
                        dSize, WidgetFontCache.uiFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.08f
                    )
                }
            }

            WidgetSizeClass.PILL_2X1 -> {
                val timeSize = min(h * 0.56f, w * (if (config.showSeconds) 0.155f else 0.21f))
                WidgetSurfacePainter.drawSculptedText(
                    canvas, coreTime, bounds.left + w * 0.04f, cy + timeSize * 0.34f,
                    timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                    align = Paint.Align.LEFT, bold = true
                )
                val rightX = bounds.right - w * 0.04f
                val subSize = (h * 0.22f).coerceIn(11f, 22f)
                if (!config.use24Hour) {
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, snap.amPm, rightX, cy - subSize * 0.12f,
                        subSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme,
                        align = Paint.Align.RIGHT, bold = true
                    )
                }
                WidgetSurfacePainter.drawSculptedText(
                    canvas, shortDate, rightX, cy + subSize * 1.1f,
                    subSize * 0.85f, WidgetFontCache.uiFont(), theme.secondaryInk, theme,
                    align = Paint.Align.RIGHT, bold = true, letterSpacing = 0.05f
                )
            }

            WidgetSizeClass.SQUARE_2X2 -> {
                val timeSize = min(w * (if (config.showSeconds) 0.24f else 0.34f), h * 0.30f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, coreTime, cx, cy - h * 0.02f,
                    timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                )
                if (!config.use24Hour) {
                    val amSize = (h * 0.11f).coerceIn(11f, 20f)
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, snap.amPm, cx, bounds.top + h * 0.20f,
                        amSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme, bold = true, letterSpacing = 0.14f
                    )
                }
                WidgetSurfacePainter.drawAtelierDivider(canvas, cx, cy + h * 0.12f, w * 0.34f, theme)
                val dateSize = (h * 0.115f).coerceIn(11f, 22f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, shortDate, cx, cy + h * 0.31f,
                    dateSize, WidgetFontCache.uiFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.09f
                )
            }

            WidgetSizeClass.WIDE_4X2 -> {
                val isRoyal = theme == WidgetTheme.ROYAL_HELM
                val widthMul = when {
                    config.showSeconds && !config.use24Hour -> 0.132f
                    config.showSeconds -> 0.155f
                    isRoyal -> 0.185f
                    else -> 0.165f
                }
                val timeSize = min(h * (if (isRoyal) 0.56f else 0.48f), w * widthMul)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, timeText, cx, bounds.top + h * (if (isRoyal) 0.48f else 0.50f),
                    timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                )
                WidgetSurfacePainter.drawAtelierDivider(
                    canvas, cx, bounds.top + h * (if (isRoyal) 0.67f else 0.68f),
                    w * (if (isRoyal) 0.29f else 0.34f), theme
                )
                if (config.showDetailRow) {
                    val dateSize = (h * (if (isRoyal) 0.175f else 0.145f)).coerceIn(12f, 34f)
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, shortDate, cx, bounds.bottom - h * (if (isRoyal) 0.05f else 0.07f),
                        dateSize, if (isRoyal) WidgetFontCache.royalSubFont() else WidgetFontCache.uiFont(),
                        theme.secondaryInk, theme, bold = true, letterSpacing = if (isRoyal) 0.06f else 0.12f
                    )
                }
            }

            WidgetSizeClass.STUDIO_4X3 -> {
                val phase = when (snap.hour24) {
                    in 5..11 -> "MORNING EDITION"
                    in 12..16 -> "AFTERNOON EDITION"
                    in 17..20 -> "EVENING EDITION"
                    else -> "NOCTURNE EDITION"
                }
                val topSize = (h * 0.075f).coerceIn(11f, 20f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "$phase  •  WK ${snap.weekOfYear}", cx, bounds.top + h * 0.13f,
                    topSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme, bold = true, letterSpacing = 0.14f
                )
                val timeSize = min(h * 0.36f, w * (if (config.showSeconds) 0.135f else 0.185f))
                WidgetSurfacePainter.drawSculptedText(
                    canvas, timeText, cx, cy + timeSize * 0.12f,
                    timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                )
                WidgetSurfacePainter.drawAtelierDivider(canvas, cx, cy + h * 0.20f, w * 0.36f, theme)
                val dateSize = (h * 0.095f).coerceIn(13f, 24f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, fullDate.uppercase(Locale.getDefault()), cx, cy + h * 0.34f,
                    dateSize, WidgetFontCache.royalSubFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.08f
                )
                val barW = w * 0.72f
                val barH = (h * 0.055f).coerceIn(7f, 14f)
                WidgetSurfacePainter.drawCraftProgressBar(
                    canvas,
                    RectF(cx - barW * 0.5f, bounds.bottom - barH * 1.4f, cx + barW * 0.5f, bounds.bottom - barH * 0.4f),
                    snap.dayProgress, theme
                )
            }
        }
    }

    private fun drawAnalogClock(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot,
        shortDate: String,
        timeText: String
    ) {
        val theme = config.theme
        val isWide = sizeClass == WidgetSizeClass.WIDE_4X2 || sizeClass == WidgetSizeClass.PILL_2X1
        val dialRadius = if (isWide) {
            min(bounds.height() * 0.44f, bounds.width() * 0.21f)
        } else {
            min(bounds.width(), bounds.height()) * (if (sizeClass == WidgetSizeClass.STUDIO_4X3) 0.34f else 0.43f)
        }
        val dialCx = if (isWide) bounds.left + dialRadius + bounds.width() * 0.06f else bounds.centerX()
        val dialCy = if (sizeClass == WidgetSizeClass.STUDIO_4X3) bounds.top + dialRadius + bounds.height() * 0.06f else bounds.centerY()

        val dialBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WidgetSurfacePainter.withAlpha(theme.secondaryInk, if (theme.isDark) 0.12f else 0.08f)
        }
        canvas.drawCircle(dialCx, dialCy, dialRadius, dialBg)
        val dialRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (dialRadius * 0.055f).coerceIn(1.8f, 5f)
            color = theme.innerBorder
        }
        canvas.drawCircle(dialCx, dialCy, dialRadius, dialRing)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
        for (i in 0 until 12) {
            val angle = (i * 30f - 90f) * PI.toFloat() / 180f
            val isMajor = i % 3 == 0
            tickPaint.strokeWidth = if (isMajor) (dialRadius * 0.055f).coerceAtLeast(2f) else (dialRadius * 0.025f).coerceAtLeast(1.2f)
            tickPaint.color = if (isMajor) theme.accentPrimary else theme.secondaryInk
            val rIn = dialRadius * (if (isMajor) 0.74f else 0.83f)
            val rOut = dialRadius * 0.92f
            canvas.drawLine(
                dialCx + cos(angle) * rIn, dialCy + sin(angle) * rIn,
                dialCx + cos(angle) * rOut, dialCy + sin(angle) * rOut,
                tickPaint
            )
        }

        val hourAngle = (((snap.hour12 % 12) + snap.minute / 60f) * 30f - 90f) * PI.toFloat() / 180f
        val minAngle = ((snap.minute + snap.second / 60f) * 6f - 90f) * PI.toFloat() / 180f
        val secAngle = (snap.second * 6f - 90f) * PI.toFloat() / 180f

        val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryInk
            strokeWidth = (dialRadius * 0.085f).coerceIn(3f, 8f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            dialCx, dialCy,
            dialCx + cos(hourAngle) * dialRadius * 0.50f,
            dialCy + sin(hourAngle) * dialRadius * 0.50f,
            hourPaint
        )

        val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.accentPrimary
            strokeWidth = (dialRadius * 0.055f).coerceIn(2.2f, 5.5f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            dialCx, dialCy,
            dialCx + cos(minAngle) * dialRadius * 0.72f,
            dialCy + sin(minAngle) * dialRadius * 0.72f,
            minPaint
        )

        // Precision live sweeping seconds hand with classic horology tail counterweight
        val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E53935")
            strokeWidth = (dialRadius * 0.026f).coerceIn(1.4f, 3.2f)
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            dialCx - cos(secAngle) * dialRadius * 0.18f,
            dialCy - sin(secAngle) * dialRadius * 0.18f,
            dialCx + cos(secAngle) * dialRadius * 0.80f,
            dialCy + sin(secAngle) * dialRadius * 0.80f,
            secPaint
        )

        val pinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentSecondary }
        canvas.drawCircle(dialCx, dialCy, (dialRadius * 0.085f).coerceIn(3f, 7f), pinPaint)

        if (isWide) {
            val textX = dialCx + dialRadius + bounds.width() * 0.07f
            val availW = bounds.right - textX
            val numSize = min(bounds.height() * 0.36f, availW * (if (config.showSeconds) 0.185f else 0.25f))
            WidgetSurfacePainter.drawSculptedText(
                canvas, timeText, textX, bounds.centerY() - bounds.height() * 0.02f,
                numSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                align = Paint.Align.LEFT, bold = true
            )
            val dateSize = (bounds.height() * 0.145f).coerceIn(11f, 22f)
            WidgetSurfacePainter.drawSculptedText(
                canvas, shortDate, textX, bounds.centerY() + bounds.height() * 0.24f,
                dateSize, WidgetFontCache.royalSubFont(), theme.secondaryInk, theme,
                align = Paint.Align.LEFT, bold = true, letterSpacing = 0.08f
            )
        } else if (sizeClass == WidgetSizeClass.STUDIO_4X3) {
            val bottomY = dialCy + dialRadius + bounds.height() * 0.12f
            WidgetSurfacePainter.drawSculptedText(
                canvas, timeText, bounds.centerX(), bottomY,
                (bounds.height() * (if (config.showSeconds) 0.105f else 0.125f)).coerceIn(14f, 34f),
                WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, shortDate, bounds.centerX(), bottomY + bounds.height() * 0.095f,
                (bounds.height() * 0.072f).coerceIn(11f, 20f),
                WidgetFontCache.royalSubFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.10f
            )
        }
    }

    private fun drawDualHorizonClock(
        canvas: Canvas,
        bounds: RectF,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot,
        hourStr: String,
        minStr: String,
        secStr: String,
        shortDate: String
    ) {
        val theme = config.theme
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val w = bounds.width()
        val h = bounds.height()
        val pctDay = (snap.dayProgress * 100f).toInt()
        val dualTime = if (config.showSeconds) "$hourStr:$minStr:$secStr" else "$hourStr:$minStr"

        if (sizeClass == WidgetSizeClass.MICRO_1X1) {
            WidgetSurfacePainter.drawPrecisionGauge(
                canvas, cx, cy, min(w, h) * 0.42f, snap.dayProgress,
                "$hourStr:$minStr", if (config.showSeconds) ":$secStr" else "$pctDay% DAY", theme
            )
            return
        }

        val timeSize = min(h * 0.38f, w * (if (config.showSeconds) 0.12f else 0.16f))
        WidgetSurfacePainter.drawSculptedText(
            canvas, dualTime, bounds.left + w * 0.03f, bounds.top + h * 0.42f,
            timeSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
            align = Paint.Align.LEFT, bold = true
        )
        val utcSize = (h * 0.15f).coerceIn(11f, 24f)
        WidgetSurfacePainter.drawSculptedText(
            canvas, snap.utcTimeFormatted, bounds.right - w * 0.03f, bounds.top + h * 0.34f,
            utcSize, WidgetFontCache.monoFont(), theme.accentPrimary, theme,
            align = Paint.Align.RIGHT, bold = true
        )
        WidgetSurfacePainter.drawSculptedText(
            canvas, shortDate, bounds.right - w * 0.03f, bounds.top + h * 0.56f,
            utcSize * 0.82f, WidgetFontCache.uiFont(), theme.secondaryInk, theme,
            align = Paint.Align.RIGHT, bold = true, letterSpacing = 0.06f
        )

        val barH = (h * 0.10f).coerceIn(8f, 16f)
        val barRect = RectF(bounds.left + w * 0.03f, bounds.bottom - barH * 2.1f, bounds.right - w * 0.03f, bounds.bottom - barH * 1.1f)
        WidgetSurfacePainter.drawCraftProgressBar(canvas, barRect, snap.dayProgress, theme)
        val capSize = (h * 0.11f).coerceIn(9f, 17f)
        WidgetSurfacePainter.drawSculptedText(
            canvas, "DAYLIGHT HORIZON  •  $pctDay% ELAPSED", cx, bounds.bottom - capSize * 0.1f,
            capSize, WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.08f
        )
    }

    fun drawBattery(
        context: Context,
        canvas: Canvas,
        chassis: ChassisBounds,
        fullWidth: Float,
        fullHeight: Float,
        sizeClass: WidgetSizeClass,
        config: WidgetConfig,
        snap: LiveDeviceSnapshot
    ) {
        val theme = config.theme
        val bounds = chassis.contentBounds
        val plate = chassis.innerPlateRect
        val cx = plate.centerX()
        val w = bounds.width()
        val h = bounds.height()
        val isRoyal = theme == WidgetTheme.ROYAL_HELM
        val pctText = "${snap.batteryLevel}%"
        val statusText = if (snap.isCharging) "Charging..." else snap.batteryHealthLabel
        val voltsText = String.format(Locale.US, "%.2fV", snap.batteryVoltageMv / 1000f)
        val tempText = String.format(Locale.US, "%.1f°C", snap.batteryTempC)
        val accent = when {
            snap.isCharging || snap.batteryLevel > 30 -> Color.parseColor("#00E676")
            snap.batteryLevel > 15 -> Color.parseColor("#FFCA28")
            else -> Color.parseColor("#FF5252")
        }

        // Helper for crisp translucent status pill that reads clearly over BOTH filled & unfilled regions
        fun drawContrastBadgePill(
            label: String,
            pillCx: Float,
            pillCy: Float,
            textSizePx: Float,
            maxPillWidth: Float
        ) {
            val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = textSizePx
                typeface = Typeface.create(WidgetFontCache.monoFont(), Typeface.BOLD)
                letterSpacing = 0.06f
                textAlign = Paint.Align.CENTER
                color = Color.parseColor("#F5FFF9")
            }
            val measuredW = pillTextPaint.measureText(label)
            val padX = textSizePx * 0.95f
            val pillW = (measuredW + padX * 2f).coerceAtMost(maxPillWidth)
            val pillH = textSizePx * 1.90f
            val pillRect = RectF(
                pillCx - pillW * 0.5f,
                pillCy - pillH * 0.5f,
                pillCx + pillW * 0.5f,
                pillCy + pillH * 0.5f
            )
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (theme.isDark) Color.parseColor("#A610151C") else Color.parseColor("#B814211A")
            }
            canvas.drawRoundRect(pillRect, pillH * 0.5f, pillH * 0.5f, bgPaint)
            val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (pillH * 0.055f).coerceIn(1f, 2f)
                color = WidgetSurfacePainter.withAlpha(Color.WHITE, 0.30f)
            }
            canvas.drawRoundRect(pillRect, pillH * 0.5f, pillH * 0.5f, rimPaint)
            val fm = pillTextPaint.fontMetrics
            val baseline = pillCy - (fm.ascent + fm.descent) * 0.5f
            canvas.drawText(label, pillCx, baseline, pillTextPaint)
        }

        // Variant 2 = Liquid Capsule OVER soft full-container live fill
        if (config.variantIndex == 2) {
            WidgetSurfacePainter.drawFullContainerBatteryFill(
                context, canvas, chassis, fullWidth, fullHeight,
                snap.batteryLevel, snap.isCharging, theme, config, softTintMode = true
            )
            when (sizeClass) {
                WidgetSizeClass.MICRO_1X1 -> {
                    val capH = h * 0.56f
                    val capW = (capH * 0.62f).coerceAtMost(w * 0.50f)
                    WidgetSurfacePainter.drawLiquidBatteryCapsule(
                        context, canvas,
                        RectF(cx - capW * 0.5f, bounds.top + h * 0.02f, cx + capW * 0.5f, bounds.top + h * 0.02f + capH),
                        snap.batteryLevel, snap.isCharging, theme
                    )
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, pctText, cx, bounds.bottom - h * 0.04f,
                        (h * 0.27f).coerceIn(16f, 36f), WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                    )
                }

                WidgetSizeClass.SQUARE_2X2 -> {
                    val capH = h * 0.46f
                    val capW = (capH * 0.62f).coerceAtMost(w * 0.40f)
                    WidgetSurfacePainter.drawLiquidBatteryCapsule(
                        context, canvas,
                        RectF(cx - capW * 0.5f, bounds.top + h * 0.02f, cx + capW * 0.5f, bounds.top + h * 0.02f + capH),
                        snap.batteryLevel, snap.isCharging, theme
                    )
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, pctText, cx, bounds.top + h * 0.76f,
                        (h * 0.25f).coerceIn(22f, 46f), WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                    )
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, statusText, cx, bounds.bottom - h * 0.04f,
                        (h * 0.115f).coerceIn(11f, 22f), WidgetFontCache.royalSubFont(), theme.secondaryInk, theme, bold = true
                    )
                }

                else -> {
                    val capH = h * (if (sizeClass == WidgetSizeClass.STUDIO_4X3) 0.58f else if (isRoyal) 0.80f else 0.76f)
                    val capW = (capH * 0.628f).coerceAtMost(w * 0.28f)
                    val capLeft = bounds.left + w * (if (isRoyal) 0.055f else 0.05f)
                    val capTop = bounds.top + h * 0.05f
                    WidgetSurfacePainter.drawLiquidBatteryCapsule(
                        context, canvas,
                        RectF(capLeft, capTop, capLeft + capW, capTop + capH),
                        snap.batteryLevel, snap.isCharging, theme
                    )

                    val infoX = capLeft + capW + w * 0.065f
                    val rightAvail = bounds.right - infoX - w * 0.03f
                    val pctSize = min(h * (if (isRoyal) 0.54f else 0.48f), rightAvail * 0.48f)
                    val pctBaseY = capTop + capH * 0.58f
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, pctText, infoX, pctBaseY,
                        pctSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                        align = Paint.Align.LEFT, bold = true
                    )

                    val subSize = (h * (if (isRoyal) 0.155f else 0.145f)).coerceIn(11f, 28f)
                    val subY = pctBaseY + subSize * 1.42f
                    WidgetSurfacePainter.drawSculptedText(
                        canvas, statusText, infoX, subY,
                        subSize, if (isRoyal) WidgetFontCache.royalSubFont() else WidgetFontCache.uiFont(),
                        theme.secondaryInk, theme, align = Paint.Align.LEFT, bold = true
                    )

                    if (sizeClass != WidgetSizeClass.PILL_2X1) {
                        val statusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                            textSize = subSize
                            typeface = Typeface.create(WidgetFontCache.royalSubFont(), Typeface.BOLD)
                        }
                        val statusW = statusPaint.measureText(statusText)
                        val miniLeft = infoX + statusW + w * 0.032f
                        val miniRight = (bounds.right - w * 0.035f).coerceAtLeast(miniLeft + 38f)
                        val miniH = (subSize * 1.05f).coerceIn(12f, 30f)
                        if (miniRight - miniLeft >= 34f) {
                            val miniRect = RectF(miniLeft, subY - miniH * 0.84f, miniRight, subY + miniH * 0.16f)
                            if (isRoyal) {
                                WidgetSurfacePainter.drawRoyalMiniBatteryBar(canvas, miniRect, snap.batteryLevel)
                            } else {
                                WidgetSurfacePainter.drawCraftProgressBar(canvas, miniRect, snap.batteryLevel / 100f, theme, accent, theme.accentSecondary)
                            }
                        }
                    }

                    if (sizeClass == WidgetSizeClass.WIDE_4X2 && config.showDetailRow) {
                        WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.045f, w * 0.30f, theme)
                    } else if (sizeClass == WidgetSizeClass.STUDIO_4X3) {
                        WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.20f, w * 0.40f, theme)
                        drawContrastBadgePill(
                            "TEMP $tempText  •  $voltsText  •  ${snap.batteryHealthLabel.uppercase(Locale.getDefault())}",
                            cx, bounds.bottom - h * 0.07f,
                            (h * 0.068f).coerceIn(10f, 18f), w * 0.94f
                        )
                    }
                }
            }
            return
        }

        // Variant 0 ("Full Container" — Default across ALL 7 themes!) & Variant 1 ("Fill & Telemetry")
        // Entire inner container acts as the live battery fill matching the Smart Launcher full-container design!
        val fillRect = WidgetSurfacePainter.drawFullContainerBatteryFill(
            context, canvas, chassis, fullWidth, fullHeight,
            snap.batteryLevel, snap.isCharging, theme, config, softTintMode = false
        )

        val plateW = plate.width()
        val plateH = plate.height()
        // Safe vertical center inside the plate (slightly lowered on Royal Helm to clear the golden helm wheel cleanly)
        val safeTop = if (isRoyal) bounds.top else plate.top + plateH * 0.08f
        val safeBottom = if (isRoyal) bounds.bottom else plate.bottom - plateH * 0.08f
        val safeH = (safeBottom - safeTop).coerceAtLeast(plateH * 0.55f)
        val safeCy = (safeTop + safeBottom) * 0.5f

        val isTelemetryVariant = config.variantIndex == 1
        val showBottomPill = when {
            isTelemetryVariant -> true
            sizeClass == WidgetSizeClass.MICRO_1X1 -> snap.isCharging
            sizeClass == WidgetSizeClass.PILL_2X1 -> snap.isCharging && config.showDetailRow
            else -> config.showDetailRow
        }

        val numCenterY = if (showBottomPill && sizeClass != WidgetSizeClass.PILL_2X1) {
            safeTop + safeH * (if (isTelemetryVariant) 0.42f else 0.45f)
        } else {
            safeCy
        }

        val maxWidthFactor = when (pctText.length) {
            4 -> 0.27f // "100%"
            3 -> 0.34f // "50%"
            else -> 0.40f
        }
        val heightFactor = when {
            sizeClass == WidgetSizeClass.MICRO_1X1 -> if (showBottomPill) 0.42f else 0.48f
            sizeClass == WidgetSizeClass.PILL_2X1 -> 0.62f
            isTelemetryVariant -> 0.48f
            else -> 0.56f
        }
        val pctSize = min(safeH * heightFactor, plateW * maxWidthFactor).coerceIn(22f, 150f)
        val displayTf = WidgetFontCache.displayFont(theme)
        val measurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = pctSize
            typeface = Typeface.create(displayTf, Typeface.BOLD)
        }
        val fm = measurePaint.fontMetrics
        val baselineY = numCenterY - (fm.ascent + fm.descent) * 0.5f

        WidgetSurfacePainter.drawSplitContrastPercentText(
            canvas = canvas,
            text = pctText,
            cx = cx,
            baselineY = baselineY,
            textSize = pctSize,
            typeface = displayTf,
            plateRect = plate,
            fillRect = fillRect,
            theme = theme
        )

        if (showBottomPill) {
            val pillLabel = when {
                isTelemetryVariant && sizeClass == WidgetSizeClass.MICRO_1X1 ->
                    if (snap.isCharging) "⚡ $tempText" else tempText
                isTelemetryVariant && sizeClass == WidgetSizeClass.PILL_2X1 ->
                    if (snap.isCharging) "⚡ $tempText • $voltsText" else "$tempText • $voltsText"
                isTelemetryVariant -> {
                    val prefix = if (snap.isCharging) "⚡ CHARGING" else snap.batteryHealthLabel.uppercase(Locale.getDefault())
                    "$prefix  •  $tempText  •  $voltsText"
                }
                sizeClass == WidgetSizeClass.MICRO_1X1 -> "⚡ CHG"
                sizeClass == WidgetSizeClass.STUDIO_4X3 -> {
                    val prefix = if (snap.isCharging) "⚡ CHARGING" else snap.batteryHealthLabel.uppercase(Locale.getDefault())
                    "$prefix  •  $tempText  •  $voltsText"
                }
                else -> if (snap.isCharging) "⚡ CHARGING" else snap.batteryHealthLabel.uppercase(Locale.getDefault())
            }
            val pillTextSize = when (sizeClass) {
                WidgetSizeClass.MICRO_1X1 -> (safeH * 0.115f).coerceIn(9f, 14f)
                WidgetSizeClass.PILL_2X1 -> (safeH * 0.135f).coerceIn(9f, 14f)
                WidgetSizeClass.STUDIO_4X3 -> (safeH * 0.082f).coerceIn(11f, 19f)
                else -> (safeH * 0.105f).coerceIn(10f, 18f)
            }
            val pillCy = when (sizeClass) {
                WidgetSizeClass.PILL_2X1 -> safeBottom - pillTextSize * 0.95f
                else -> safeBottom - safeH * (if (isTelemetryVariant) 0.14f else 0.12f)
            }
            drawContrastBadgePill(
                label = pillLabel,
                pillCx = cx,
                pillCy = pillCy,
                textSizePx = pillTextSize,
                maxPillWidth = plateW * 0.88f
            )
        }
    }

    fun drawCalendar(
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

        // Variant 2 = Year Progress Matrix
        if (config.variantIndex == 2) {
            val yearFrac = (snap.dayOfYear.toFloat() / snap.totalDaysInYear.toFloat()).coerceIn(0f, 1f)
            val yearPct = (yearFrac * 100f).toInt()
            WidgetSurfacePainter.drawSculptedText(
                canvas, "${snap.year} ALMANAC", bounds.left + w * 0.03f, bounds.top + h * 0.19f,
                (h * 0.115f).coerceIn(11f, 22f), WidgetFontCache.monoFont(), theme.accentPrimary, theme,
                align = Paint.Align.LEFT, bold = true, letterSpacing = 0.10f
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "$yearPct%", bounds.right - w * 0.03f, bounds.top + h * 0.21f,
                (h * 0.16f).coerceIn(14f, 28f), WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
                align = Paint.Align.RIGHT, bold = true
            )
            // 12-month dot matrix (2 rows of 6 or 1 row of 12)
            val cols = if (w > h * 1.4f) 12 else 6
            val rows = 12 / cols
            val cellW = (w * 0.92f) / cols
            val cellH = (h * 0.38f) / rows
            val curMonthIdx = ((snap.dayOfYear - 1) * 12 / snap.totalDaysInYear).coerceIn(0, 11)
            val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val r = min(cellW, cellH) * 0.30f
            for (m in 0 until 12) {
                val col = m % cols
                val row = m / cols
                val px = bounds.left + w * 0.04f + cellW * (col + 0.5f)
                val py = bounds.top + h * 0.32f + cellH * (row + 0.5f)
                dotPaint.color = when {
                    m < curMonthIdx -> theme.accentPrimary
                    m == curMonthIdx -> theme.accentSecondary
                    else -> WidgetSurfacePainter.withAlpha(theme.secondaryInk, 0.24f)
                }
                canvas.drawCircle(px, py, if (m == curMonthIdx) r * 1.18f else r, dotPaint)
            }
            val barH = (h * 0.07f).coerceIn(7f, 14f)
            WidgetSurfacePainter.drawCraftProgressBar(
                canvas,
                RectF(bounds.left + w * 0.03f, bounds.bottom - barH * 3.1f, bounds.right - w * 0.03f, bounds.bottom - barH * 2.1f),
                yearFrac, theme
            )
            WidgetSurfacePainter.drawSculptedText(
                canvas, "DAY ${snap.dayOfYear} OF ${snap.totalDaysInYear}  •  WEEK ${snap.weekOfYear}",
                cx, bounds.bottom - h * 0.02f,
                (h * 0.09f).coerceIn(9f, 17f), WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
            )
            return
        }

        // Variant 1 OR small sizes -> Tactile Desk Flip Folio
        if (config.variantIndex == 1 || sizeClass == WidgetSizeClass.MICRO_1X1 || sizeClass == WidgetSizeClass.PILL_2X1) {
            if (sizeClass == WidgetSizeClass.PILL_2X1) {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "${snap.dayOfMonth}", bounds.left + w * 0.05f, cy + h * 0.26f,
                    h * 0.66f, WidgetFontCache.displayFont(theme), theme.accentPrimary, theme,
                    align = Paint.Align.LEFT, bold = true
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas, snap.dayOfWeekFull.uppercase(Locale.getDefault()), bounds.right - w * 0.05f, cy - h * 0.04f,
                    (h * 0.20f).coerceIn(12f, 22f), WidgetFontCache.uiFont(), theme.primaryInk, theme,
                    align = Paint.Align.RIGHT, bold = true
                )
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "${snap.monthShort} ${snap.year} • WK ${snap.weekOfYear}", bounds.right - w * 0.05f, cy + h * 0.26f,
                    (h * 0.15f).coerceIn(10f, 18f), WidgetFontCache.monoFont(), theme.secondaryInk, theme,
                    align = Paint.Align.RIGHT, bold = true
                )
            } else {
                WidgetSurfacePainter.drawSculptedText(
                    canvas, snap.monthShort, cx, bounds.top + h * 0.20f,
                    (h * 0.145f).coerceIn(11f, 24f), WidgetFontCache.monoFont(), theme.accentPrimary, theme, bold = true, letterSpacing = 0.18f
                )
                val daySize = min(w * 0.50f, h * 0.44f)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "${snap.dayOfMonth}", cx, cy + daySize * 0.34f,
                    daySize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme, bold = true
                )
                WidgetSurfacePainter.drawAtelierDivider(canvas, cx, bounds.bottom - h * 0.20f, w * 0.30f, theme)
                WidgetSurfacePainter.drawSculptedText(
                    canvas, "${snap.dayOfWeekShort} • WK ${snap.weekOfYear}", cx, bounds.bottom - h * 0.05f,
                    (h * 0.115f).coerceIn(10f, 20f), WidgetFontCache.uiFont(), theme.secondaryInk, theme, bold = true, letterSpacing = 0.08f
                )
            }
            return
        }

        // Variant 0 (Square / Wide / Studio) -> Editorial Month Calendar Grid
        val headerSize = (h * 0.105f).coerceIn(12f, 26f)
        WidgetSurfacePainter.drawSculptedText(
            canvas, "${snap.monthFull.uppercase(Locale.getDefault())} ${snap.year}",
            bounds.left + w * 0.02f, bounds.top + headerSize * 1.05f,
            headerSize, WidgetFontCache.displayFont(theme), theme.primaryInk, theme,
            align = Paint.Align.LEFT, bold = true, letterSpacing = 0.06f
        )
        WidgetSurfacePainter.drawSculptedText(
            canvas, "WK ${snap.weekOfYear}",
            bounds.right - w * 0.02f, bounds.top + headerSize * 1.02f,
            headerSize * 0.72f, WidgetFontCache.monoFont(), theme.accentPrimary, theme,
            align = Paint.Align.RIGHT, bold = true
        )

        val dayLabels = listOf("S", "M", "T", "W", "T", "F", "S")
        val gridTop = bounds.top + headerSize * 1.65f
        val colW = w / 7f
        val lblSize = (h * 0.072f).coerceIn(9f, 17f)
        for (c in 0..6) {
            WidgetSurfacePainter.drawSculptedText(
                canvas, dayLabels[c], bounds.left + colW * (c + 0.5f), gridTop + lblSize,
                lblSize, WidgetFontCache.monoFont(), theme.secondaryInk, theme, bold = true
            )
        }

        val cellsTop = gridTop + lblSize * 1.55f
        val totalSlots = snap.firstDayOfMonthOffset + snap.daysInMonth
        val rowCount = ((totalSlots + 6) / 7).coerceIn(4, 6)
        val rowH = (bounds.bottom - cellsTop) / rowCount.toFloat()
        val numSize = min(colW * 0.44f, rowH * 0.54f).coerceIn(10f, 22f)
        val todayBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = theme.accentPrimary }

        for (day in 1..snap.daysInMonth) {
            val slot = snap.firstDayOfMonthOffset + (day - 1)
            val col = slot % 7
            val row = slot / 7
            val cellCx = bounds.left + colW * (col + 0.5f)
            val cellCy = cellsTop + rowH * (row + 0.5f)
            val isToday = day == snap.dayOfMonth
            if (isToday) {
                val pillR = min(colW, rowH) * 0.44f
                canvas.drawCircle(cellCx, cellCy, pillR, todayBg)
            }
            WidgetSurfacePainter.drawSculptedText(
                canvas, "$day", cellCx, cellCy + numSize * 0.36f,
                numSize, WidgetFontCache.uiFont(),
                if (isToday) Color.WHITE else theme.primaryInk,
                theme, bold = isToday
            )
        }
    }
}
