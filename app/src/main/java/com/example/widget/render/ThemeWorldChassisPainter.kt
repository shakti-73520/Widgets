package com.example.widget.render

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Dedicated, physically sculpted 3D chassis painter for the 6 signature Theme Worlds:
 * 1. Cloud Plush (quilted marshmallow pillow bezel, pastel piping, satin-gold stars)
 * 2. Retro Cartridge (16-bit matte handheld casing, stepped pixel bevels, emerald LED, olive LCD)
 * 3. Vedic Brass (hand-carved teak sandalwood grain, hammered temple brass brackets, diya glow)
 * 4. Kyoto Matcha (kiln-speckled ceramic stoneware, brushed bamboo side rails, washi & Hanko seal)
 * 5. Tactile Titanium (CNC brushed gunmetal, chamfered lip, 4 hex socket bolts, knurled amber bar)
 * 6. Liquid Crystal (thick 3D beveled refractive acrylic slab, aurora caustics & prism rim)
 */
object ThemeWorldChassisPainter {

    private fun withAlpha(color: Int, alphaFraction: Float): Int =
        WidgetSurfacePainter.withAlpha(color, alphaFraction)

    fun drawWorldChassisOrNull(
        canvas: Canvas,
        width: Float,
        height: Float,
        theme: WidgetTheme,
        config: WidgetConfig,
        compactDock: Boolean = false
    ): ChassisBounds? = when (theme) {
        WidgetTheme.CLOUD_PLUSH -> drawCloudPlushChassis(canvas, width, height, config, compactDock)
        WidgetTheme.RETRO_CARTRIDGE -> drawRetroCartridgeChassis(canvas, width, height, config, compactDock)
        WidgetTheme.VEDIC_BRASS -> drawVedicBrassChassis(canvas, width, height, config, compactDock)
        WidgetTheme.KYOTO_MATCHA -> drawKyotoMatchaChassis(canvas, width, height, config, compactDock)
        WidgetTheme.TACTILE_MECHANICAL -> drawTactileMechanicalChassis(canvas, width, height, config, compactDock)
        WidgetTheme.LIQUID_GLASS -> drawLiquidGlassChassis(canvas, width, height, config, compactDock)
        else -> null
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 1. CLOUD PLUSH — 3D Quilted Marshmallow Pillow, Stitched Piping & Gold Stars
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawCloudPlushChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.68f, 1f)
        val pad = if (compactDock) (minDim * 0.032f).coerceIn(3f, 10f) else (minDim * 0.048f).coerceIn(5f, 18f)
        val outer = RectF(pad, pad, width - pad, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.24f + 0.14f * config.cornerRadiusFactor))
            .coerceIn(18f, min(outer.width(), outer.height()) * 0.44f)
        val bezel = if (compactDock) (minDim * 0.068f).coerceIn(6f, 16f) else (minDim * 0.088f).coerceIn(8f, 26f)

        // Soft lavender-rose grounded pillow shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#8A6BA8"), 0.36f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left + 1f, outer.top + bezel * 0.36f, outer.right - 1f, outer.bottom + bezel * 0.44f),
            r, r, shadowPaint
        )

        // Outer plump cushion rim (soft cream top -> lavender blush bottom)
        val cushionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.left, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#FFFDFB"), opacity),
                    withAlpha(Color.parseColor("#FBEFF8"), opacity),
                    withAlpha(Color.parseColor("#DFC8F2"), opacity),
                    withAlpha(Color.parseColor("#C2A4DF"), opacity)
                ),
                floatArrayOf(0f, 0.35f, 0.78f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, cushionPaint)

        // Quilted pillow dimple grooves along top & bottom cushion edges
        canvas.save()
        val outerClip = Path().apply { addRoundRect(outer, r, r, Path.Direction.CW) }
        canvas.clipPath(outerClip)
        if (!compactDock && outer.width() > 140f) {
            val tuftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (minDim * 0.009f).coerceIn(1.2f, 2.4f)
                color = withAlpha(Color.parseColor("#C5A5DF"), 0.48f * opacity)
            }
            val tuftHiPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (minDim * 0.008f).coerceIn(1f, 2f)
                color = withAlpha(Color.WHITE, 0.75f * opacity)
            }
            val count = (outer.width() / (bezel * 2.8f)).toInt().coerceIn(3, 8)
            val spanStart = outer.left + r * 0.75f
            val spanEnd = outer.right - r * 0.75f
            if (spanEnd > spanStart) {
                for (i in 0..count) {
                    val x = spanStart + (spanEnd - spanStart) * (i.toFloat() / count.toFloat())
                    canvas.drawLine(x, outer.top, x, outer.top + bezel * 0.92f, tuftPaint)
                    canvas.drawLine(x + 1.5f, outer.top, x + 1.5f, outer.top + bezel * 0.92f, tuftHiPaint)
                    canvas.drawLine(x, outer.bottom - bezel * 0.92f, x, outer.bottom, tuftPaint)
                    canvas.drawLine(x + 1.5f, outer.bottom - bezel * 0.92f, x + 1.5f, outer.bottom, tuftHiPaint)
                }
            }
        }
        // Soft glossy marshmallow specular puff along top rim
        val topPuff = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.left, outer.top + bezel * 1.4f,
                withAlpha(Color.WHITE, 0.85f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outer.left, outer.top, outer.right, outer.top + bezel * 1.4f, topPuff)
        canvas.restore()

        // Outer subtle lilac piping outline
        val outerBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.011f).coerceIn(1.5f, 3f)
            color = withAlpha(Color.parseColor("#CCAEE4"), 0.85f * opacity)
        }
        canvas.drawRoundRect(outer, r, r, outerBorder)

        // Recessed creamy marshmallow inner cushion face
        val inner = RectF(outer.left + bezel, outer.top + bezel, outer.right - bezel, outer.bottom - bezel)
        val innerR = (r - bezel * 0.65f).coerceAtLeast(10f)

        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.centerX(), inner.top + inner.height() * 0.25f,
                maxOf(inner.width(), inner.height()) * 0.9f,
                intArrayOf(
                    withAlpha(Color.parseColor("#FFFFFA"), opacity),
                    withAlpha(Color.parseColor("#FFF6F1"), opacity),
                    withAlpha(Color.parseColor("#F8EAF5"), opacity)
                ),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, facePaint)

        // Soft recessed inner pillow wall shadow (gives real 3D plush pocket depth!)
        val innerLip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (bezel * 0.26f).coerceIn(2f, 5.5f)
            color = withAlpha(Color.parseColor("#CFAFE4"), 0.72f * opacity)
        }
        canvas.drawRoundRect(inner, innerR, innerR, innerLip)

        // Stitched pastel thread seam inside the pillow pocket
        val stitchInset = (minDim * 0.028f).coerceIn(4f, 10f)
        val stitchRect = RectF(
            inner.left + stitchInset, inner.top + stitchInset,
            inner.right - stitchInset, inner.bottom - stitchInset
        )
        val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.009f).coerceIn(1.3f, 2.5f)
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(Color.parseColor("#D59BC3"), 0.82f * opacity)
            pathEffect = DashPathEffect(floatArrayOf(minDim * 0.032f, minDim * 0.022f), 0f)
        }
        canvas.drawRoundRect(
            stitchRect,
            (innerR - stitchInset * 0.6f).coerceAtLeast(6f),
            (innerR - stitchInset * 0.6f).coerceAtLeast(6f),
            stitchPaint
        )

        // Puffy satin-gold star studs nestled snugly inside the curved pillow corners (never floating outside!)
        if (minDim >= 95f) {
            val starR = (bezel * 0.48f).coerceIn(5f, 12.5f)
            val cornerIn = maxOf(innerR * 0.44f, stitchInset + starR * 1.15f)
            val stars = if (compactDock) {
                listOf(
                    inner.left + cornerIn to inner.top + cornerIn,
                    inner.right - cornerIn to inner.bottom - cornerIn
                )
            } else {
                listOf(
                    inner.left + cornerIn to inner.top + cornerIn,
                    inner.right - cornerIn to inner.top + cornerIn,
                    inner.left + cornerIn to inner.bottom - cornerIn,
                    inner.right - cornerIn to inner.bottom - cornerIn
                )
            }
            stars.forEach { (sx, sy) ->
                drawPuffyGoldStar(canvas, sx, sy, starR, opacity)
            }
        }

        val cPadX = stitchInset + (minDim * 0.036f).coerceIn(4f, 14f)
        val cPadY = stitchInset + (minDim * 0.028f).coerceIn(3f, 11f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 2. RETRO CARTRIDGE — 16-Bit Matte Handheld Shell, Power LED & Backlit LCD
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawRetroCartridgeChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.72f, 1f)
        val pad = if (compactDock) (minDim * 0.028f).coerceIn(3f, 9f) else (minDim * 0.042f).coerceIn(4f, 15f)
        val outer = RectF(pad, pad, width - pad, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.07f + 0.07f * config.cornerRadiusFactor))
            .coerceIn(7f, 22f)
        val bezel = if (compactDock) (minDim * 0.068f).coerceIn(6f, 15f) else (minDim * 0.092f).coerceIn(9f, 28f)
        val step = (minDim * 0.016f).coerceIn(2f, 5f)

        // Chunky hard-edge retro cast shadow (crisp tactile 16-bit offset)
        val hardShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#3B372B"), 0.52f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left + step * 0.4f, outer.top + step * 1.4f, outer.right + step * 0.4f, outer.bottom + step * 1.4f),
            r, r, hardShadow
        )

        // Matte molded handheld putty-gray plastic casing
        val shellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#D5CFC0"), opacity),
                    withAlpha(Color.parseColor("#BCB5A2"), opacity),
                    withAlpha(Color.parseColor("#8D8775"), opacity)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, shellPaint)

        // Crisp 2-tone plastic bevel highlight (top/left bright, bottom/right dark)
        val hiBevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (step * 0.85f).coerceIn(1.8f, 3.8f)
            color = withAlpha(Color.parseColor("#F5F0E1"), 0.90f * opacity)
        }
        canvas.drawLine(outer.left + r, outer.top + hiBevel.strokeWidth * 0.6f, outer.right - r, outer.top + hiBevel.strokeWidth * 0.6f, hiBevel)
        val loBevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (step * 0.95f).coerceIn(2f, 4.2f)
            color = withAlpha(Color.parseColor("#575245"), 0.85f * opacity)
        }
        canvas.drawRoundRect(outer, r, r, loBevel)

        // Side molded cartridge grip grooves on left & right shell edges
        if (!compactDock && outer.height() > 120f) {
            val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (step * 0.7f).coerceIn(1.5f, 3.2f)
                strokeCap = Paint.Cap.ROUND
                color = withAlpha(Color.parseColor("#736D5D"), 0.78f * opacity)
            }
            val grooveHi = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = (step * 0.45f).coerceIn(1f, 2f)
                strokeCap = Paint.Cap.ROUND
                color = withAlpha(Color.parseColor("#EAE5D5"), 0.7f * opacity)
            }
            val gLen = (bezel * 0.46f).coerceIn(4f, 12f)
            val midY = outer.centerY()
            val gap = (step * 2.1f).coerceIn(5f, 11f)
            for (k in -2..2) {
                val gy = midY + k * gap
                if (gy > outer.top + r * 1.4f && gy < outer.bottom - r * 1.4f) {
                    canvas.drawLine(outer.left + step, gy, outer.left + step + gLen, gy, groovePaint)
                    canvas.drawLine(outer.left + step, gy + groovePaint.strokeWidth * 0.7f, outer.left + step + gLen, gy + groovePaint.strokeWidth * 0.7f, grooveHi)
                    canvas.drawLine(outer.right - step - gLen, gy, outer.right - step, gy, groovePaint)
                    canvas.drawLine(outer.right - step - gLen, gy + groovePaint.strokeWidth * 0.7f, outer.right - step, gy + groovePaint.strokeWidth * 0.7f, grooveHi)
                }
            }
        }

        // Dark charcoal recessed screen bezel frame
        val screenBezel = RectF(
            outer.left + bezel * 0.62f,
            outer.top + bezel * 0.62f,
            outer.right - bezel * 0.62f,
            outer.bottom - bezel * 0.62f
        )
        val screenBezelR = (r * 0.72f).coerceAtLeast(6f)
        val darkSurround = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#4D5258"), opacity)
        }
        canvas.drawRoundRect(screenBezel, screenBezelR, screenBezelR, darkSurround)

        // Glowing emerald POWER LED dot on upper-left of dark bezel!
        val ledCx = screenBezel.left + bezel * 0.25f
        val ledCy = screenBezel.top + min(screenBezel.height() * 0.28f, bezel * 1.15f)
        val ledR = (bezel * 0.16f).coerceIn(2.6f, 5.5f)
        val ledGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                ledCx, ledCy, ledR * 2.6f,
                withAlpha(Color.parseColor("#54FF8B"), 0.85f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(ledCx, ledCy, ledR * 2.6f, ledGlow)
        val ledCore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#7CFF9E"), opacity)
        }
        canvas.drawCircle(ledCx, ledCy, ledR, ledCore)

        // Authentic backlit olive-sage GameBoy LCD display panel
        val lcdInset = bezel * 0.44f
        val inner = RectF(
            screenBezel.left + lcdInset * 1.18f,
            screenBezel.top + lcdInset * 0.82f,
            screenBezel.right - lcdInset * 0.82f,
            screenBezel.bottom - lcdInset * 0.82f
        )
        val innerR = (screenBezelR * 0.55f).coerceAtLeast(4f)
        val lcdPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.right, inner.bottom,
                withAlpha(Color.parseColor("#DDE8B4"), opacity),
                withAlpha(Color.parseColor("#C2D28B"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, lcdPaint)

        // Subtle pixel dot-matrix grid + recessed top LCD glass shadow inside LCD
        canvas.save()
        val innerClip = Path().apply { addRoundRect(inner, innerR, innerR, Path.Direction.CW) }
        canvas.clipPath(innerClip)
        val matrixPaint = Paint().apply {
            strokeWidth = 1f
            color = withAlpha(Color.parseColor("#475E38"), 0.11f * opacity)
        }
        val gridStep = (minDim * 0.045f).coerceIn(6f, 12f)
        var gx = inner.left + gridStep
        while (gx < inner.right) {
            canvas.drawLine(gx, inner.top, gx, inner.bottom, matrixPaint)
            gx += gridStep
        }
        var gy = inner.top + gridStep
        while (gy < inner.bottom) {
            canvas.drawLine(inner.left, gy, inner.right, gy, matrixPaint)
            gy += gridStep
        }
        val lcdInnerShadow = Paint().apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.left, inner.top + step * 3.5f,
                withAlpha(Color.parseColor("#2E3E22"), 0.34f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(inner.left, inner.top, inner.right, inner.top + step * 3.5f, lcdInnerShadow)
        canvas.restore()

        // Crisp dark inner LCD lip
        val lcdBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (step * 0.65f).coerceIn(1.5f, 3f)
            color = withAlpha(Color.parseColor("#35442B"), 0.85f * opacity)
        }
        canvas.drawRoundRect(inner, innerR, innerR, lcdBorder)

        // Pixel corner brackets inside LCD
        if (!compactDock && minDim >= 105f) {
            val bLen = (minDim * 0.055f).coerceIn(6f, 14f)
            val bPad = (step * 1.4f).coerceIn(4f, 9f)
            val bPaint = Paint().apply {
                style = Paint.Style.STROKE
                strokeWidth = (step * 0.55f).coerceIn(1.4f, 2.6f)
                color = withAlpha(Color.parseColor("#3C5532"), 0.52f * opacity)
            }
            // Top-left & bottom-right pixel corners
            canvas.drawLine(inner.left + bPad, inner.top + bPad + bLen, inner.left + bPad, inner.top + bPad, bPaint)
            canvas.drawLine(inner.left + bPad, inner.top + bPad, inner.left + bPad + bLen, inner.top + bPad, bPaint)
            canvas.drawLine(inner.right - bPad - bLen, inner.bottom - bPad, inner.right - bPad, inner.bottom - bPad, bPaint)
            canvas.drawLine(inner.right - bPad, inner.bottom - bPad - bLen, inner.right - bPad, inner.bottom - bPad, bPaint)
        }

        val cPadX = (minDim * 0.048f).coerceIn(6f, 18f)
        val cPadY = (minDim * 0.036f).coerceIn(4f, 14f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 3. VEDIC BRASS — Hand-Carved Teak Sandalwood & Hammered Temple Brass
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawVedicBrassChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.70f, 1f)
        val pad = if (compactDock) (minDim * 0.028f).coerceIn(3f, 10f) else (minDim * 0.044f).coerceIn(5f, 16f)
        val outer = RectF(pad, pad, width - pad, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.10f + 0.08f * config.cornerRadiusFactor))
            .coerceIn(10f, 26f)
        val bezel = if (compactDock) (minDim * 0.068f).coerceIn(6f, 15f) else (minDim * 0.088f).coerceIn(9f, 25f)

        // Warm deep temple shadow
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#240D03"), 0.46f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left, outer.top + bezel * 0.34f, outer.right, outer.bottom + bezel * 0.42f),
            r, r, shadow
        )

        // Hand-carved rich dark teak sandalwood outer frame
        val teakPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#7D4925"), opacity),
                    withAlpha(Color.parseColor("#542D14"), opacity),
                    withAlpha(Color.parseColor("#311708"), opacity)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, teakPaint)

        // Subtle carved wood grain striations clipped to the teak frame
        canvas.save()
        val outerClip = Path().apply { addRoundRect(outer, r, r, Path.Direction.CW) }
        canvas.clipPath(outerClip)
        val grainPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.2f
            color = withAlpha(Color.parseColor("#261004"), 0.24f * opacity)
        }
        val gStep = (bezel * 0.34f).coerceIn(3.5f, 8f)
        var y = outer.top + gStep
        while (y < outer.bottom) {
            canvas.drawLine(outer.left, y, outer.right, y + 1.5f, grainPaint)
            y += gStep
        }
        canvas.restore()

        // Outer antique burnished brass rim pinstripe
        val outerBrassRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.011f).coerceIn(1.5f, 3.2f)
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#F5D889"), 0.92f * opacity),
                    withAlpha(Color.parseColor("#B88429"), 0.85f * opacity),
                    withAlpha(Color.parseColor("#7D5413"), 0.88f * opacity)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, outerBrassRim)

        // Hammered temple brass L-shaped corner brackets!
        val bLen = (minDim * 0.16f).coerceIn(14f, 44f)
        val bThick = (bezel * 0.54f).coerceIn(4.5f, 13f)
        drawBrassCornerBracket(canvas, outer.left, outer.top, bLen, bThick, dx = 1f, dy = 1f, r = r * 0.5f, opacity = opacity)
        drawBrassCornerBracket(canvas, outer.right, outer.top, bLen, bThick, dx = -1f, dy = 1f, r = r * 0.5f, opacity = opacity)
        drawBrassCornerBracket(canvas, outer.left, outer.bottom, bLen, bThick, dx = 1f, dy = -1f, r = r * 0.5f, opacity = opacity)
        drawBrassCornerBracket(canvas, outer.right, outer.bottom, bLen, bThick, dx = -1f, dy = -1f, r = r * 0.5f, opacity = opacity)

        // Domed antique brass studs along top & bottom teak rail
        if (!compactDock && outer.width() > 150f) {
            val studR = (bezel * 0.19f).coerceIn(2.2f, 4.8f)
            val studPaint = Paint(Paint.ANTI_ALIAS_FLAG)
            val studs = listOf(0.32f, 0.50f, 0.68f)
            studs.forEach { frac ->
                val sx = outer.left + outer.width() * frac
                val syTop = outer.top + bezel * 0.46f
                val syBot = outer.bottom - bezel * 0.46f
                listOf(syTop, syBot).forEach { sy ->
                    studPaint.shader = RadialGradient(
                        sx - studR * 0.3f, sy - studR * 0.3f, studR * 1.4f,
                        withAlpha(Color.parseColor("#FFF0B0"), opacity),
                        withAlpha(Color.parseColor("#996A1C"), opacity),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(sx, sy, studR, studPaint)
                }
            }
        }

        // Recessed ivory palm-leaf parchment inner face
        val inner = RectF(outer.left + bezel, outer.top + bezel, outer.right - bezel, outer.bottom - bezel)
        val innerR = (r * 0.62f).coerceAtLeast(7f)

        val parchment = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.centerX(), inner.top + inner.height() * 0.28f,
                maxOf(inner.width(), inner.height()) * 0.85f,
                intArrayOf(
                    withAlpha(Color.parseColor("#FFF9E8"), opacity),
                    withAlpha(Color.parseColor("#F7E8C7"), opacity),
                    withAlpha(Color.parseColor("#E6CDA0"), opacity)
                ),
                floatArrayOf(0f, 0.62f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, parchment)

        // Warm top diya golden aura & delicate temple inner border
        canvas.save()
        val innerClip = Path().apply { addRoundRect(inner, innerR, innerR, Path.Direction.CW) }
        canvas.clipPath(innerClip)
        val diyaGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.centerX(), inner.top,
                minDim * 0.72f,
                withAlpha(Color.parseColor("#FFB942"), 0.22f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(inner, diyaGlow)
        canvas.restore()

        // Inner double antique brass temple inlay hairline
        val inlayOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.012f).coerceIn(1.8f, 3.4f)
            color = withAlpha(Color.parseColor("#C69335"), 0.88f * opacity)
        }
        canvas.drawRoundRect(inner, innerR, innerR, inlayOuter)

        val fPad = (minDim * 0.026f).coerceIn(4f, 9f)
        val inlayInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.006f).coerceIn(1f, 1.8f)
            color = withAlpha(Color.parseColor("#A46D22"), 0.45f * opacity)
        }
        canvas.drawRoundRect(
            RectF(inner.left + fPad, inner.top + fPad, inner.right - fPad, inner.bottom - fPad),
            (innerR - fPad * 0.5f).coerceAtLeast(4f),
            (innerR - fPad * 0.5f).coerceAtLeast(4f),
            inlayInner
        )

        val cPadX = fPad + (minDim * 0.042f).coerceIn(5f, 15f)
        val cPadY = fPad + (minDim * 0.032f).coerceIn(4f, 12f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 4. KYOTO MATCHA — Speckled Ceramic Stoneware, Brushed Bamboo & Hanko Seal
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawKyotoMatchaChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.70f, 1f)
        val pad = if (compactDock) (minDim * 0.028f).coerceIn(3f, 9f) else (minDim * 0.044f).coerceIn(5f, 16f)
        val bambooW = if (compactDock) (minDim * 0.045f).coerceIn(4f, 10f) else (minDim * 0.056f).coerceIn(6f, 16f)

        val outer = RectF(pad + bambooW * 0.45f, pad, width - pad - bambooW * 0.45f, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.12f + 0.09f * config.cornerRadiusFactor))
            .coerceIn(11f, 28f)
        val bezel = if (compactDock) (minDim * 0.062f).coerceIn(5f, 14f) else (minDim * 0.078f).coerceIn(7f, 22f)

        // Soft natural shoji drop shadow
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#3A3122"), 0.28f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left - bambooW * 0.3f, outer.top + bezel * 0.32f, outer.right + bambooW * 0.3f, outer.bottom + bezel * 0.38f),
            r, r, shadow
        )

        // Left & right brushed natural bamboo cylindrical rails (matching Kyoto Matcha wallpaper!)
        drawBambooSideRail(canvas, pad, outer.top + r * 0.35f, pad + bambooW, outer.bottom - r * 0.35f, opacity)
        drawBambooSideRail(canvas, width - pad - bambooW, outer.top + r * 0.35f, width - pad, outer.bottom - r * 0.35f, opacity)

        // Glazed ivory stoneware ceramic outer tray
        val ceramicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#F5F0E3"), opacity),
                    withAlpha(Color.parseColor("#E5DCC9"), opacity),
                    withAlpha(Color.parseColor("#C7BA9F"), opacity)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, ceramicPaint)

        // Authentic kiln-speckle iron micro-dots on the stoneware ceramic rim!
        canvas.save()
        val outerClip = Path().apply { addRoundRect(outer, r, r, Path.Direction.CW) }
        canvas.clipPath(outerClip)
        val specklePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val speckleCount = if (compactDock) 38 else 72
        for (i in 0 until speckleCount) {
            val h1 = ((i * 7919 + 104729) % 1000) / 1000f
            val h2 = ((i * 6271 + 31337) % 1000) / 1000f
            val h3 = ((i * 3571 + 17) % 100) / 100f
            val sx = outer.left + outer.width() * h1
            val sy = outer.top + outer.height() * h2
            val sr = (minDim * (0.0035f + 0.0045f * h3)).coerceIn(0.9f, 2.4f)
            specklePaint.color = withAlpha(Color.parseColor("#543A22"), (0.28f + 0.38f * h3) * opacity)
            canvas.drawCircle(sx, sy, sr, specklePaint)
        }
        // Ceramic top gloss sheen
        val glazeSheen = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.left, outer.top + bezel * 1.15f,
                withAlpha(Color.WHITE, 0.72f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(outer.left, outer.top, outer.right, outer.top + bezel * 1.15f, glazeSheen)
        canvas.restore()

        // Ceramic stoneware edge outline
        val ceramicEdge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.009f).coerceIn(1.3f, 2.5f)
            color = withAlpha(Color.parseColor("#ADA086"), 0.78f * opacity)
        }
        canvas.drawRoundRect(outer, r, r, ceramicEdge)

        // Recessed ceremonial matcha-washi paper inner glaze face
        val inner = RectF(outer.left + bezel, outer.top + bezel, outer.right - bezel, outer.bottom - bezel)
        val innerR = (r - bezel * 0.65f).coerceAtLeast(8f)

        val matchaFace = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.right, inner.bottom,
                withAlpha(Color.parseColor("#F3F6EA"), opacity),
                withAlpha(Color.parseColor("#DCE5CB"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, matchaFace)

        // Subtle shoji sunlight glaze & handmade washi fibers inside face
        canvas.save()
        val innerClip = Path().apply { addRoundRect(inner, innerR, innerR, Path.Direction.CW) }
        canvas.clipPath(innerClip)
        val fiberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = 1.1f
            color = withAlpha(Color.parseColor("#8C9A7A"), 0.18f * opacity)
        }
        for (i in 0 until 18) {
            val fx = inner.left + inner.width() * (((i * 4931 + 19) % 100) / 100f)
            val fy = inner.top + inner.height() * (((i * 8117 + 43) % 100) / 100f)
            val len = (minDim * (0.04f + 0.05f * ((i * 23) % 10) / 10f)).coerceIn(6f, 24f)
            val angle = (((i * 37) % 180) - 90) * PI / 180.0
            canvas.drawLine(fx, fy, fx + (cos(angle) * len).toFloat(), fy + (sin(angle) * len).toFloat(), fiberPaint)
        }
        canvas.restore()

        // Inner celadon glaze lip
        val innerGlazeRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.01f).coerceIn(1.5f, 3f)
            color = withAlpha(Color.parseColor("#9BA987"), 0.72f * opacity)
        }
        canvas.drawRoundRect(inner, innerR, innerR, innerGlazeRim)

        // Signature glossy vermilion Hanko lacquer seal stamp in bottom-right corner
        if (minDim >= 95f) {
            val sealSz = (minDim * 0.072f).coerceIn(9f, 20f)
            val sPad = (bezel * 0.62f).coerceIn(5f, 12f)
            val sealRect = RectF(
                inner.right - sPad - sealSz,
                inner.bottom - sPad - sealSz,
                inner.right - sPad,
                inner.bottom - sPad
            )
            val hankoFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    sealRect.left, sealRect.top, sealRect.right, sealRect.bottom,
                    withAlpha(Color.parseColor("#DC4632"), 0.94f * opacity),
                    withAlpha(Color.parseColor("#A52315"), 0.94f * opacity),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(sealRect, sealSz * 0.22f, sealSz * 0.22f, hankoFill)
            val hankoGlyph = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (sealSz * 0.11f).coerceAtLeast(1f)
                color = withAlpha(Color.parseColor("#FDF4E8"), 0.85f * opacity)
            }
            val hp = sealSz * 0.24f
            canvas.drawRect(sealRect.left + hp, sealRect.top + hp, sealRect.right - hp, sealRect.bottom - hp, hankoGlyph)
            canvas.drawLine(sealRect.centerX(), sealRect.top + hp, sealRect.centerX(), sealRect.bottom - hp, hankoGlyph)
        }

        val cPadX = (minDim * 0.056f).coerceIn(6f, 18f)
        val cPadY = (minDim * 0.042f).coerceIn(4f, 14f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 5. TACTILE TITANIUM — CNC Brushed Gunmetal, Hex Bolts & Knurled Amber Bar
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawTactileMechanicalChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.72f, 1f)
        val pad = if (compactDock) (minDim * 0.026f).coerceIn(3f, 9f) else (minDim * 0.042f).coerceIn(4f, 15f)
        val outer = RectF(pad, pad, width - pad, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.09f + 0.09f * config.cornerRadiusFactor))
            .coerceIn(9f, 26f)
        val bezel = if (compactDock) (minDim * 0.072f).coerceIn(6f, 16f) else (minDim * 0.092f).coerceIn(9f, 26f)

        // Deep industrial cast shadow
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.BLACK, 0.58f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left, outer.top + bezel * 0.32f, outer.right, outer.bottom + bezel * 0.42f),
            r, r, shadow
        )

        // CNC-machined gunmetal anodized titanium outer block
        val metalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#6A727F"), opacity),
                    withAlpha(Color.parseColor("#404752"), opacity),
                    withAlpha(Color.parseColor("#252A32"), opacity),
                    withAlpha(Color.parseColor("#181C22"), opacity)
                ),
                floatArrayOf(0f, 0.36f, 0.72f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, metalPaint)

        // Fine horizontal brushed-aluminum hairline grain
        canvas.save()
        val outerClip = Path().apply { addRoundRect(outer, r, r, Path.Direction.CW) }
        canvas.clipPath(outerClip)
        val brushLight = Paint().apply {
            strokeWidth = 1f
            color = withAlpha(Color.WHITE, 0.07f * opacity)
        }
        val brushDark = Paint().apply {
            strokeWidth = 1f
            color = withAlpha(Color.BLACK, 0.14f * opacity)
        }
        var by = outer.top + 2f
        var toggle = false
        while (by < outer.bottom) {
            canvas.drawLine(outer.left, by, outer.right, by, if (toggle) brushLight else brushDark)
            toggle = !toggle
            by += 3.2f
        }
        canvas.restore()

        // Razor-crisp chamfered silver specular edge
        val chamferPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.011f).coerceIn(1.4f, 3f)
            shader = LinearGradient(
                outer.left, outer.top, outer.left, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#C8D4E6"), 0.85f * opacity),
                    withAlpha(Color.parseColor("#545E6E"), 0.35f * opacity),
                    withAlpha(Color.parseColor("#0B0D11"), 0.85f * opacity)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, chamferPaint)

        // 4 CNC recessed stainless hex socket screws in the bezel corners!
        if (minDim >= 90f) {
            val boltR = (bezel * 0.30f).coerceIn(3f, 7.2f)
            val bOff = bezel * 0.52f
            val bolts = listOf(
                outer.left + bOff to outer.top + bOff,
                outer.right - bOff to outer.top + bOff,
                outer.left + bOff to outer.bottom - bOff,
                outer.right - bOff to outer.bottom - bOff
            )
            bolts.forEach { (bx, by2) ->
                drawHexSocketBolt(canvas, bx, by2, boltR, opacity)
            }
        }

        // Signature knurled signal-amber anodized brass grip roller along bottom bezel edge!
        if (outer.width() > 110f) {
            val barW = (outer.width() * 0.42f).coerceIn(40f, outer.width() - bezel * 2.8f)
            val barH = (bezel * 0.62f).coerceIn(5.5f, 14f)
            val barRect = RectF(
                outer.centerX() - barW * 0.5f,
                outer.bottom - barH * 0.94f,
                outer.centerX() + barW * 0.5f,
                outer.bottom + barH * 0.06f
            )
            val brassBar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    barRect.left, barRect.top, barRect.left, barRect.bottom,
                    intArrayOf(
                        withAlpha(Color.parseColor("#FFB94C"), opacity),
                        withAlpha(Color.parseColor("#E2861B"), opacity),
                        withAlpha(Color.parseColor("#7D4408"), opacity)
                    ),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(barRect, barH * 0.42f, barH * 0.42f, brassBar)

            // Cross-hatched precision knurling marks
            canvas.save()
            val barClip = Path().apply { addRoundRect(barRect, barH * 0.42f, barH * 0.42f, Path.Direction.CW) }
            canvas.clipPath(barClip)
            val knurlPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                strokeWidth = 1.1f
                color = withAlpha(Color.parseColor("#4F2904"), 0.52f * opacity)
            }
            val kStep = (barH * 0.52f).coerceIn(3.5f, 7f)
            var kx = barRect.left - barH
            while (kx < barRect.right + barH) {
                canvas.drawLine(kx, barRect.top, kx + barH, barRect.bottom, knurlPaint)
                canvas.drawLine(kx + barH, barRect.top, kx, barRect.bottom, knurlPaint)
                kx += kStep
            }
            canvas.restore()
        }

        // Recessed smoked-OLED dark glass faceplate
        val inner = RectF(outer.left + bezel, outer.top + bezel, outer.right - bezel, outer.bottom - bezel)
        val innerR = (r * 0.68f).coerceAtLeast(6f)
        val oledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.right, inner.bottom,
                withAlpha(Color.parseColor("#181D25"), opacity),
                withAlpha(Color.parseColor("#0B0E13"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, oledPaint)

        // Subtle telemetry hairlines + top-left amber studio rim glow inside OLED glass
        canvas.save()
        val innerClip = Path().apply { addRoundRect(inner, innerR, innerR, Path.Direction.CW) }
        canvas.clipPath(innerClip)
        val gridPaint = Paint().apply {
            strokeWidth = 1f
            color = withAlpha(Color.parseColor("#6B778A"), 0.12f * opacity)
        }
        val gStep = (minDim * 0.12f).coerceIn(14f, 28f)
        var gx = inner.left + gStep
        while (gx < inner.right) {
            canvas.drawLine(gx, inner.top, gx, inner.bottom, gridPaint)
            gx += gStep
        }
        var gy = inner.top + gStep
        while (gy < inner.bottom) {
            canvas.drawLine(inner.left, gy, inner.right, gy, gridPaint)
            gy += gStep
        }
        val amberAura = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.centerX(), inner.bottom,
                minDim * 0.72f,
                withAlpha(Color.parseColor("#FF8C1A"), 0.14f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(inner, amberAura)
        canvas.restore()

        // Machined recessed inner channel rim
        val innerRim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.01f).coerceIn(1.4f, 2.8f)
            color = withAlpha(Color.parseColor("#545F70"), 0.72f * opacity)
        }
        canvas.drawRoundRect(inner, innerR, innerR, innerRim)

        val cPadX = (minDim * 0.052f).coerceIn(6f, 18f)
        val cPadY = (minDim * 0.038f).coerceIn(4f, 14f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // 6. LIQUID CRYSTAL — Thick 3D Beveled Refractive Acrylic & Prism Aurora Rim
    // ─────────────────────────────────────────────────────────────────────────
    private fun drawLiquidGlassChassis(
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        compactDock: Boolean
    ): ChassisBounds {
        val minDim = min(width, height)
        val opacity = config.surfaceOpacity.coerceIn(0.66f, 1f)
        val pad = if (compactDock) (minDim * 0.028f).coerceIn(3f, 9f) else (minDim * 0.044f).coerceIn(5f, 16f)
        val outer = RectF(pad, pad, width - pad, height - pad)
        val r = (min(outer.width(), outer.height()) * (0.20f + 0.14f * config.cornerRadiusFactor))
            .coerceIn(16f, min(outer.width(), outer.height()) * 0.42f)
        val bezel = if (compactDock) (minDim * 0.062f).coerceIn(5f, 14f) else (minDim * 0.076f).coerceIn(7f, 21f)

        // Luminous floating optical shadow with sapphire tint
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#04091E"), 0.54f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outer.left, outer.top + bezel * 0.40f, outer.right, outer.bottom + bezel * 0.48f),
            r, r, shadow
        )

        // Thick 3D beveled refractive acrylic outer rim (cyan -> violet -> pearl-rose prism!)
        val prismBezel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#A4F4FF"), 0.90f * opacity),
                    withAlpha(Color.parseColor("#6E9CFF"), 0.82f * opacity),
                    withAlpha(Color.parseColor("#9F7BFF"), 0.82f * opacity),
                    withAlpha(Color.parseColor("#FF9ED6"), 0.90f * opacity)
                ),
                floatArrayOf(0f, 0.34f, 0.68f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, prismBezel)

        // Translucent frosted sapphire inner glass slab
        val inner = RectF(outer.left + bezel, outer.top + bezel, outer.right - bezel, outer.bottom - bezel)
        val innerR = (r - bezel * 0.62f).coerceAtLeast(10f)

        val glassBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.right, inner.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#222F5E"), 0.92f * opacity),
                    withAlpha(Color.parseColor("#141C40"), 0.94f * opacity),
                    withAlpha(Color.parseColor("#1A173B"), 0.94f * opacity)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, glassBody)

        // Internal aurora caustic light blooms + sweeping diagonal liquid-glass specular sheen
        canvas.save()
        val innerClip = Path().apply { addRoundRect(inner, innerR, innerR, Path.Direction.CW) }
        canvas.clipPath(innerClip)

        val cyanCaustic = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.left + inner.width() * 0.18f, inner.top + inner.height() * 0.16f,
                maxOf(inner.width(), inner.height()) * 0.72f,
                withAlpha(Color.parseColor("#5CEBFF"), 0.36f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(inner, cyanCaustic)

        val roseCaustic = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                inner.right - inner.width() * 0.14f, inner.bottom - inner.height() * 0.14f,
                maxOf(inner.width(), inner.height()) * 0.70f,
                withAlpha(Color.parseColor("#FF7BC6"), 0.34f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(inner, roseCaustic)

        // Curved optical glass reflection wave along upper half
        val liquidSheen = Path().apply {
            moveTo(inner.left, inner.top)
            lineTo(inner.right, inner.top)
            lineTo(inner.right, inner.top + inner.height() * 0.30f)
            quadTo(
                inner.centerX(), inner.top + inner.height() * 0.14f,
                inner.left, inner.top + inner.height() * 0.44f
            )
            close()
        }
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                inner.left, inner.top, inner.left, inner.top + inner.height() * 0.44f,
                withAlpha(Color.WHITE, 0.28f * opacity),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(liquidSheen, sheenPaint)
        canvas.restore()

        // Outer crisp crystal top-edge specular refraction stroke
        val outerSpecular = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.013f).coerceIn(1.6f, 3.6f)
            shader = LinearGradient(
                outer.left, outer.top, outer.right, outer.bottom,
                intArrayOf(
                    withAlpha(Color.WHITE, 0.96f * opacity),
                    withAlpha(Color.parseColor("#88E8FF"), 0.55f * opacity),
                    withAlpha(Color.parseColor("#FFAAE0"), 0.78f * opacity)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outer, r, r, outerSpecular)

        // Inner double-bevel crystal refraction rim
        val innerBevel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.010f).coerceIn(1.3f, 2.8f)
            shader = LinearGradient(
                inner.left, inner.top, inner.right, inner.bottom,
                intArrayOf(
                    withAlpha(Color.WHITE, 0.78f * opacity),
                    withAlpha(Color.parseColor("#5CEBFF"), 0.42f * opacity),
                    withAlpha(Color.WHITE, 0.65f * opacity)
                ),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(inner, innerR, innerR, innerBevel)

        // Pure optical specular glint streak centered along top crystal edge
        val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (minDim * 0.012f).coerceIn(1.6f, 3.4f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                outer.centerX() - outer.width() * 0.26f, outer.top,
                outer.centerX() + outer.width() * 0.26f, outer.top,
                intArrayOf(Color.TRANSPARENT, withAlpha(Color.WHITE, 0.95f * opacity), Color.TRANSPARENT),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(
            outer.centerX() - outer.width() * 0.26f, outer.top + bezel * 0.34f,
            outer.centerX() + outer.width() * 0.26f, outer.top + bezel * 0.34f,
            glintPaint
        )

        val cPadX = (minDim * 0.056f).coerceIn(6f, 18f)
        val cPadY = (minDim * 0.040f).coerceIn(4f, 14f)
        return ChassisBounds(
            contentBounds = RectF(inner.left + cPadX, inner.top + cPadY, inner.right - cPadX, inner.bottom - cPadY),
            innerPlateRect = inner,
            innerPlateRadius = innerR
        )
    }

    // ─────────────────────────────────────────────────────────────────────────
    // BESPOKE THEME WORLD HERO TYPOGRAPHY STYLING
    // ─────────────────────────────────────────────────────────────────────────
    fun drawWorldHeroTextOrNull(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        textSize: Float,
        typeface: Typeface,
        color: Int,
        theme: WidgetTheme,
        align: Paint.Align,
        letterSpacing: Float
    ): Boolean {
        if (textSize < 26f || color != theme.primaryInk) return false
        return when (theme) {
            WidgetTheme.CLOUD_PLUSH -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = textSize
                    this.typeface = typeface
                    this.textAlign = align
                    this.letterSpacing = letterSpacing
                    this.strokeJoin = Paint.Join.ROUND
                    this.strokeCap = Paint.Cap.ROUND
                }
                val sh = (textSize * 0.048f).coerceIn(2f, 6f)
                p.style = Paint.Style.FILL
                p.color = Color.parseColor("#429668B8")
                canvas.drawText(text, x, baselineY + sh, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = (textSize * 0.085f).coerceIn(2.5f, 7.5f)
                p.color = Color.parseColor("#FFF8FD")
                canvas.drawText(text, x, baselineY, p)
                p.style = Paint.Style.FILL
                p.shader = LinearGradient(
                    0f, baselineY - textSize * 0.78f, 0f, baselineY + textSize * 0.1f,
                    Color.parseColor("#73488F"), Color.parseColor("#422354"), Shader.TileMode.CLAMP
                )
                canvas.drawText(text, x, baselineY, p)
                true
            }
            WidgetTheme.RETRO_CARTRIDGE -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = textSize
                    this.typeface = typeface
                    this.textAlign = align
                    this.letterSpacing = letterSpacing
                }
                val off = (textSize * 0.055f).coerceIn(2f, 5.5f)
                // Crisp hard-edge LCD ghost pixel shadow
                p.color = Color.parseColor("#55526B3E")
                canvas.drawText(text, x + off * 0.7f, baselineY + off, p)
                p.color = Color.parseColor("#162A18")
                canvas.drawText(text, x, baselineY, p)
                true
            }
            WidgetTheme.VEDIC_BRASS -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = textSize
                    this.typeface = typeface
                    this.textAlign = align
                    this.letterSpacing = letterSpacing
                }
                val off = (textSize * 0.042f).coerceIn(1.8f, 5f)
                p.color = Color.parseColor("#384A2208")
                canvas.drawText(text, x, baselineY + off, p)
                p.color = Color.parseColor("#D9B87A")
                canvas.drawText(text, x, baselineY - off * 0.35f, p)
                p.shader = LinearGradient(
                    0f, baselineY - textSize * 0.78f, 0f, baselineY + textSize * 0.1f,
                    Color.parseColor("#5A280E"), Color.parseColor("#2F1205"), Shader.TileMode.CLAMP
                )
                canvas.drawText(text, x, baselineY, p)
                true
            }
            WidgetTheme.LIQUID_GLASS -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    this.textSize = textSize
                    this.typeface = typeface
                    this.textAlign = align
                    this.letterSpacing = letterSpacing
                }
                val off = (textSize * 0.045f).coerceIn(1.5f, 5f)
                // Luminous cyan-frost aura glow behind crystal numerals
                p.color = Color.parseColor("#445CEBFF")
                canvas.drawText(text, x, baselineY + off, p)
                p.alpha = 255
                p.shader = LinearGradient(
                    0f, baselineY - textSize * 0.78f, 0f, baselineY + textSize * 0.1f,
                    Color.parseColor("#FFFFFF"), Color.parseColor("#D4F2FF"), Shader.TileMode.CLAMP
                )
                canvas.drawText(text, x, baselineY, p)
                true
            }
            else -> false
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // SHARED TACTILE HARDWARE ORNAMENT HELPERS
    // ─────────────────────────────────────────────────────────────────────────
    fun drawPuffyGoldStar(canvas: Canvas, cx: Float, cy: Float, r: Float, opacity: Float) {
        val path = Path()
        val innerR = r * 0.48f
        for (i in 0 until 10) {
            val rad = (-90.0 + i * 36.0) * PI / 180.0
            val curR = if (i % 2 == 0) r else innerR
            val px = cx + (cos(rad) * curR).toFloat()
            val py = cy + (sin(rad) * curR).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()

        val sh = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#8A5B14"), 0.35f * opacity)
        }
        canvas.save()
        canvas.translate(0f, r * 0.18f)
        canvas.drawPath(path, sh)
        canvas.restore()

        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.25f, cy - r * 0.28f, r * 1.35f,
                intArrayOf(
                    withAlpha(Color.parseColor("#FFF4B8"), opacity),
                    withAlpha(Color.parseColor("#F3BD46"), opacity),
                    withAlpha(Color.parseColor("#C9831B"), opacity)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(path, fill)
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (r * 0.14f).coerceIn(1f, 2.2f)
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(Color.parseColor("#A56712"), 0.72f * opacity)
        }
        canvas.drawPath(path, stroke)
    }

    private fun drawBrassCornerBracket(
        canvas: Canvas,
        cornerX: Float,
        cornerY: Float,
        len: Float,
        thick: Float,
        dx: Float,
        dy: Float,
        r: Float,
        opacity: Float
    ) {
        val brass = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cornerX, cornerY, cornerX + dx * len, cornerY + dy * len,
                intArrayOf(
                    withAlpha(Color.parseColor("#F5D684"), opacity),
                    withAlpha(Color.parseColor("#C89434"), opacity),
                    withAlpha(Color.parseColor("#8C5D16"), opacity)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val hRect = RectF(
            minOf(cornerX, cornerX + dx * len),
            minOf(cornerY, cornerY + dy * thick),
            maxOf(cornerX, cornerX + dx * len),
            maxOf(cornerY, cornerY + dy * thick)
        )
        val vRect = RectF(
            minOf(cornerX, cornerX + dx * thick),
            minOf(cornerY, cornerY + dy * len),
            maxOf(cornerX, cornerX + dx * thick),
            maxOf(cornerY, cornerY + dy * len)
        )
        val cr = (r * 0.45f).coerceIn(2f, thick * 0.5f)
        canvas.drawRoundRect(hRect, cr, cr, brass)
        canvas.drawRoundRect(vRect, cr, cr, brass)

        // Tiny domed brass rivet at corner junction
        val rx = cornerX + dx * (thick * 0.52f)
        val ry = cornerY + dy * (thick * 0.52f)
        val rr = (thick * 0.25f).coerceIn(1.5f, 3.8f)
        val rivet = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#FFF2BE"), 0.9f * opacity)
        }
        canvas.drawCircle(rx, ry, rr, rivet)
    }

    private fun drawBambooSideRail(
        canvas: Canvas,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        opacity: Float
    ) {
        val rect = RectF(left, top, right, bottom)
        val w = rect.width().coerceAtLeast(2f)
        val bamboo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                left, top, right, top,
                intArrayOf(
                    withAlpha(Color.parseColor("#9E773D"), opacity),
                    withAlpha(Color.parseColor("#DFBE7E"), opacity),
                    withAlpha(Color.parseColor("#F2D9A2"), opacity),
                    withAlpha(Color.parseColor("#9C743B"), opacity)
                ),
                floatArrayOf(0f, 0.35f, 0.60f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, w * 0.46f, w * 0.46f, bamboo)

        // Realistic bamboo node rings
        val nodePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (w * 0.16f).coerceIn(1.2f, 2.6f)
            color = withAlpha(Color.parseColor("#7E5B28"), 0.72f * opacity)
        }
        val n1 = top + rect.height() * 0.33f
        val n2 = top + rect.height() * 0.67f
        canvas.drawLine(left + 1f, n1, right - 1f, n1, nodePaint)
        canvas.drawLine(left + 1f, n2, right - 1f, n2, nodePaint)
    }

    fun drawHexSocketBolt(canvas: Canvas, cx: Float, cy: Float, r: Float, opacity: Float) {
        // Recessed counterbore ring
        val bore = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#111419"), 0.85f * opacity)
        }
        canvas.drawCircle(cx, cy, r * 1.18f, bore)

        // Machined stainless steel bolt head
        val head = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - r * 0.32f, cy - r * 0.32f, r * 1.35f,
                withAlpha(Color.parseColor("#E3EAF4"), opacity),
                withAlpha(Color.parseColor("#545E6E"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, r, head)

        // Precision 6-sided Allen hex socket cavity in center
        val hex = Path()
        val hr = r * 0.50f
        for (i in 0 until 6) {
            val a = (i * 60.0) * PI / 180.0
            val hx = cx + (cos(a) * hr).toFloat()
            val hy = cy + (sin(a) * hr).toFloat()
            if (i == 0) hex.moveTo(hx, hy) else hex.lineTo(hx, hy)
        }
        hex.close()
        val cavity = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#1E232B"), 0.92f * opacity)
        }
        canvas.drawPath(hex, cavity)
    }
}
