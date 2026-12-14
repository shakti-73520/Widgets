package com.example.widget.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import com.example.model.CustomStaticWidget
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders ultra-HD (1320×1020) transparent-alpha bespoke Shloka Plaques for each of the
 * 6 signature Theme Worlds using native Devanagari shaping (zero typos, razor-sharp typography)
 * framed inside physically sculpted 3D tactile theme plaques with matching top crests & verse pills.
 */
object ShlokaPlaqueRenderer {

    private data class ShlokaSpec(
        val theme: WidgetTheme,
        val line1: String,
        val line2: String,
        val essence: String,
        val verseLabel: String,
        val pillStart: Int,
        val pillEnd: Int,
        val pillRim: Int,
        val pillText: Int
    )

    private const val NATIVE_WIDTH = 1320
    private const val NATIVE_HEIGHT = 1020

    private val plaqueCache = HashMap<CustomStaticWidget, Bitmap>()

    fun getOrRenderBuiltInPlaque(context: Context, item: CustomStaticWidget): Bitmap? {
        if (item == CustomStaticWidget.BHAGAVAD_GITA_6_5) return null
        val cached = plaqueCache[item]
        if (cached != null && !cached.isRecycled) return cached

        WidgetFontCache.ensureLoaded(context)
        val spec = specFor(item) ?: return null
        val bitmap = Bitmap.createBitmap(NATIVE_WIDTH, NATIVE_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawPlaque(canvas, NATIVE_WIDTH.toFloat(), NATIVE_HEIGHT.toFloat(), item, spec)
        plaqueCache[item] = bitmap
        return bitmap
    }

    private fun specFor(item: CustomStaticWidget): ShlokaSpec? = when (item) {
        CustomStaticWidget.SHLOKA_CLOUD_PLUSH -> ShlokaSpec(
            theme = WidgetTheme.CLOUD_PLUSH,
            line1 = "बन्धुरात्मात्मनस्तस्य",
            line2 = "येनात्मैवात्मना जितः ॥",
            essence = "To one who conquers the mind, it is the finest friend.",
            verseLabel = "भगवद्गीता 6.6",
            pillStart = Color.parseColor("#B685E0"),
            pillEnd = Color.parseColor("#8352B5"),
            pillRim = Color.parseColor("#F7CF6E"),
            pillText = Color.parseColor("#FFFDF6")
        )
        CustomStaticWidget.SHLOKA_RETRO_CARTRIDGE -> ShlokaSpec(
            theme = WidgetTheme.RETRO_CARTRIDGE,
            line1 = "कर्मण्येवाधिकारस्ते",
            line2 = "मा फलेषु कदाचन ॥",
            essence = "Focus on noble action alone, never anxiety of fruit.",
            verseLabel = "भगवद्गीता 2.47",
            pillStart = Color.parseColor("#354A2C"),
            pillEnd = Color.parseColor("#1D2E1A"),
            pillRim = Color.parseColor("#8FA86C"),
            pillText = Color.parseColor("#E3F0B5")
        )
        CustomStaticWidget.SHLOKA_VEDIC_BRASS -> ShlokaSpec(
            theme = WidgetTheme.VEDIC_BRASS,
            line1 = "श्रद्धावाँल्लभते ज्ञानं",
            line2 = "तत्परः संयतेन्द्रियः ॥",
            essence = "The devoted, disciplined seeker attains supreme wisdom.",
            verseLabel = "भगवद्गीता 4.39",
            pillStart = Color.parseColor("#9E2516"),
            pillEnd = Color.parseColor("#63130B"),
            pillRim = Color.parseColor("#EFC96F"),
            pillText = Color.parseColor("#FFF0BA")
        )
        CustomStaticWidget.SHLOKA_KYOTO_MATCHA -> ShlokaSpec(
            theme = WidgetTheme.KYOTO_MATCHA,
            line1 = "योगस्थः कुरु कर्माणि",
            line2 = "समत्वं योग उच्यते ॥",
            essence = "Act steadfast in balance — equanimity is true Yoga.",
            verseLabel = "भगवद्गीता 2.48",
            pillStart = Color.parseColor("#4B703D"),
            pillEnd = Color.parseColor("#2D4825"),
            pillRim = Color.parseColor("#D8C18B"),
            pillText = Color.parseColor("#F7F9EE")
        )
        CustomStaticWidget.SHLOKA_TACTILE_MECHANICAL -> ShlokaSpec(
            theme = WidgetTheme.TACTILE_MECHANICAL,
            line1 = "यतो यतो निश्चरति",
            line2 = "मनश्चञ्चलमस्थिरम् ॥",
            essence = "Wherever the restless mind wanders, guide it back to focus.",
            verseLabel = "भगवद्गीता 6.26",
            pillStart = Color.parseColor("#F08A1A"),
            pillEnd = Color.parseColor("#B85C08"),
            pillRim = Color.parseColor("#FFD28A"),
            pillText = Color.parseColor("#14171D")
        )
        CustomStaticWidget.SHLOKA_LIQUID_GLASS -> ShlokaSpec(
            theme = WidgetTheme.LIQUID_GLASS,
            line1 = "योगः कर्मसु कौशलम्",
            line2 = "बुद्धियुक्तो जहातीह ॥",
            essence = "Poised excellence and mastery in action is true Yoga.",
            verseLabel = "भगवद्गीता 2.50",
            pillStart = Color.parseColor("#3B78E8"),
            pillEnd = Color.parseColor("#7D49D6"),
            pillRim = Color.parseColor("#B5F4FF"),
            pillText = Color.parseColor("#F8FDFF")
        )
        CustomStaticWidget.BHAGAVAD_GITA_6_5 -> null
    }

    private fun drawPlaque(
        canvas: Canvas,
        width: Float,
        height: Float,
        item: CustomStaticWidget,
        spec: ShlokaSpec
    ) {
        val theme = spec.theme
        // Leave graceful upper breathing room so the sculpted 3D crest crowns the plaque cleanly!
        val topCrownSpace = height * 0.145f
        val bodyH = height - topCrownSpace

        canvas.save()
        canvas.translate(0f, topCrownSpace)
        val config = WidgetConfig(theme = theme, cornerRadiusFactor = 0.72f, surfaceOpacity = 1f)
        val chassis = ThemeWorldChassisPainter.drawWorldChassisOrNull(
            canvas = canvas,
            width = width,
            height = bodyH,
            theme = theme,
            config = config,
            compactDock = false
        ) ?: return
        canvas.restore()

        // Translate content bounds back into full-canvas coordinates
        val bounds = RectF(
            chassis.contentBounds.left,
            chassis.contentBounds.top + topCrownSpace,
            chassis.contentBounds.right,
            chassis.contentBounds.bottom + topCrownSpace
        )

        // Draw bespoke sculpted 3D crest crowning the top center of each Theme World plaque!
        drawThemeCrest(canvas, width * 0.5f, topCrownSpace + bodyH * 0.06f, min(width, height), item)

        // Typography layout inside plaque face
        val cx = bounds.centerX()
        val innerW = bounds.width()
        val innerH = bounds.height()

        val sanskritSize = (innerH * 0.175f).coerceIn(66f, 114f)
        val sanskritTypeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)

        val l1Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = sanskritSize
            typeface = sanskritTypeface
            textAlign = Paint.Align.CENTER
            isSubpixelText = true
        }
        // Fit width dynamically if line is wide
        val maxLineW = maxOf(l1Paint.measureText(spec.line1), l1Paint.measureText(spec.line2))
        val fittedSize = if (maxLineW > innerW * 0.92f) {
            sanskritSize * ((innerW * 0.92f) / maxLineW)
        } else {
            sanskritSize
        }

        val line1Y = bounds.top + innerH * 0.28f
        val line2Y = line1Y + fittedSize * 1.24f

        drawSanskritLine(canvas, spec.line1, cx, line1Y, fittedSize, sanskritTypeface, theme)
        drawSanskritLine(canvas, spec.line2, cx, line2Y, fittedSize, sanskritTypeface, theme)

        // Sculpted ornamental divider
        val divY = line2Y + innerH * 0.085f
        WidgetSurfacePainter.drawAtelierDivider(canvas, cx, divY, innerW * 0.36f, theme)

        // Crisp English essence line
        val essenceY = divY + innerH * 0.125f
        val essenceTypeface = if (theme == WidgetTheme.RETRO_CARTRIDGE) {
            WidgetFontCache.monoFont()
        } else if (theme == WidgetTheme.KYOTO_MATCHA || theme == WidgetTheme.VEDIC_BRASS) {
            WidgetFontCache.editorialFont()
        } else {
            WidgetFontCache.royalSubFont()
        }
        val baseEssenceSize = (innerH * 0.062f).coerceIn(24f, 38f)
        val essencePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = baseEssenceSize
            typeface = Typeface.create(essenceTypeface, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            isSubpixelText = true
            color = theme.secondaryInk
        }
        val measuredEssence = essencePaint.measureText(spec.essence)
        if (measuredEssence > innerW * 0.92f) {
            essencePaint.textSize = baseEssenceSize * ((innerW * 0.92f) / measuredEssence)
        }
        canvas.drawText(spec.essence, cx, essenceY, essencePaint)

        // Sculpted bottom Verse Seal Pill (echoing Bhagavad Gita 6.5's golden-rimmed badge!)
        val pillH = (innerH * 0.165f).coerceIn(76f, 108f)
        val pillW = (innerW * 0.56f).coerceIn(360f, 560f)
        val pillCy = bounds.bottom - pillH * 0.52f
        val pillRect = RectF(cx - pillW * 0.5f, pillCy - pillH * 0.5f, cx + pillW * 0.5f, pillCy + pillH * 0.5f)
        val pillR = if (theme == WidgetTheme.RETRO_CARTRIDGE) pillH * 0.22f else pillH * 0.5f

        // Pill grounded shadow
        val pillShadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = WidgetSurfacePainter.withAlpha(theme.shadowTint, 0.48f)
        }
        canvas.drawRoundRect(
            RectF(pillRect.left, pillRect.top + 6f, pillRect.right, pillRect.bottom + 8f),
            pillR, pillR, pillShadow
        )

        // Pill gradient body
        val pillFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.left, pillRect.bottom,
                spec.pillStart, spec.pillEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(pillRect, pillR, pillR, pillFill)

        // Top gloss band inside pill
        val pillGloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                pillRect.left, pillRect.top, pillRect.left, pillRect.centerY(),
                Color.parseColor("#44FFFFFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(
            RectF(pillRect.left + 8f, pillRect.top + 5f, pillRect.right - 8f, pillRect.centerY()),
            pillR * 0.7f, pillR * 0.7f, pillGloss
        )

        // Pill outer metallic/prism bezel ring
        val pillStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6.5f
            color = spec.pillRim
        }
        canvas.drawRoundRect(pillRect, pillR, pillR, pillStroke)

        // Twin domed side dots inside pill
        val dotR = (pillH * 0.095f).coerceIn(6f, 10f)
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = spec.pillRim }
        canvas.drawCircle(pillRect.left + pillH * 0.52f, pillCy, dotR, dotPaint)
        canvas.drawCircle(pillRect.right - pillH * 0.52f, pillCy, dotR, dotPaint)

        // Verse Devanagari text inside pill
        val versePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = pillH * 0.46f
            typeface = sanskritTypeface
            textAlign = Paint.Align.CENTER
            isSubpixelText = true
            color = spec.pillText
        }
        val fm = versePaint.fontMetrics
        val verseBaseline = pillCy - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(spec.verseLabel, cx, verseBaseline, versePaint)
    }

    private fun drawSanskritLine(
        canvas: Canvas,
        text: String,
        cx: Float,
        baselineY: Float,
        textSize: Float,
        typeface: Typeface,
        theme: WidgetTheme
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = typeface
            this.textAlign = Paint.Align.CENTER
            this.isSubpixelText = true
        }
        // Subtle 3D relief drop shadow
        paint.color = WidgetSurfacePainter.withAlpha(theme.shadowTint, if (theme.isDark) 0.75f else 0.28f)
        canvas.drawText(text, cx, baselineY + textSize * 0.048f, paint)

        // Soft upper highlight halo on light plaques, subtle glow on dark glass
        if (!theme.isDark) {
            paint.color = Color.parseColor("#88FFFFFF")
            canvas.drawText(text, cx, baselineY - textSize * 0.018f, paint)
        } else if (theme == WidgetTheme.LIQUID_GLASS) {
            paint.color = Color.parseColor("#445CEBFF")
            canvas.drawText(text, cx, baselineY + textSize * 0.025f, paint)
        }

        // Rich primary calligraphy fill (explicit alpha=255 so prior shadow alpha never dims shader fill!)
        paint.alpha = 255
        paint.shader = if (theme.isDark) {
            LinearGradient(
                0f, baselineY - textSize * 0.8f, 0f, baselineY + textSize * 0.1f,
                Color.WHITE, theme.primaryInk, Shader.TileMode.CLAMP
            )
        } else {
            LinearGradient(
                0f, baselineY - textSize * 0.8f, 0f, baselineY + textSize * 0.1f,
                theme.primaryInk, WidgetSurfacePainter.withAlpha(theme.primaryInk, 0.96f), Shader.TileMode.CLAMP
            )
        }
        canvas.drawText(text, cx, baselineY, paint)
    }

    private fun drawThemeCrest(
        canvas: Canvas,
        cx: Float,
        crestY: Float,
        minDim: Float,
        item: CustomStaticWidget
    ) {
        when (item) {
            CustomStaticWidget.SHLOKA_CLOUD_PLUSH -> {
                // 3D fluffy marshmallow triple-puff cloud crown + centered golden star!
                val r = minDim * 0.068f
                val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#388B6BA8") }
                val puffs = listOf(
                    Triple(cx - r * 1.35f, crestY + r * 0.20f, r * 0.78f),
                    Triple(cx + r * 1.35f, crestY + r * 0.20f, r * 0.78f),
                    Triple(cx - r * 0.65f, crestY - r * 0.18f, r * 0.92f),
                    Triple(cx + r * 0.65f, crestY - r * 0.18f, r * 0.92f),
                    Triple(cx, crestY - r * 0.45f, r * 1.05f)
                )
                puffs.forEach { (px, py, pr) -> canvas.drawCircle(px, py + 8f, pr, shadow) }
                val cloudFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx, crestY - r * 1.5f, cx, crestY + r * 1.0f,
                        intArrayOf(Color.WHITE, Color.parseColor("#FDF1FA"), Color.parseColor("#DEC5F2")),
                        floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                    )
                }
                puffs.forEach { (px, py, pr) -> canvas.drawCircle(px, py, pr, cloudFill) }
                ThemeWorldChassisPainter.drawPuffyGoldStar(canvas, cx, crestY - r * 0.12f, r * 0.56f, 1f)
            }

            CustomStaticWidget.SHLOKA_RETRO_CARTRIDGE -> {
                // Molded handheld cartridge notch tab with grip ribs & glowing emerald status bar
                val w = minDim * 0.34f
                val h = minDim * 0.095f
                val tab = RectF(cx - w * 0.5f, crestY - h * 0.78f, cx + w * 0.5f, crestY + h * 0.25f)
                val body = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(tab.left, tab.top, tab.left, tab.bottom, Color.parseColor("#D9D3C3"), Color.parseColor("#9B9583"), Shader.TileMode.CLAMP)
                }
                canvas.drawRoundRect(tab, 14f, 14f, body)
                val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.parseColor("#575245")
                }
                canvas.drawRoundRect(tab, 14f, 14f, rim)
                // Recessed dark label window + glowing green LED
                val win = RectF(tab.left + 26f, tab.top + 18f, tab.right - 26f, tab.bottom - 18f)
                canvas.drawRoundRect(win, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#2A3528") })
                val led = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#5CFF8D") }
                canvas.drawCircle(win.left + 28f, win.centerY(), 11f, led)
                val labelP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    textSize = win.height() * 0.52f
                    typeface = Typeface.create(WidgetFontCache.monoFont(), Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    color = Color.parseColor("#D8E6B0")
                }
                val fm = labelP.fontMetrics
                canvas.drawText("GITA • 16-BIT", win.centerX() + 14f, win.centerY() - (fm.ascent + fm.descent) * 0.5f, labelP)
            }

            CustomStaticWidget.SHLOKA_VEDIC_BRASS -> {
                // Sculpted hammered temple brass sacred lotus crest with glowing kumkum-gold gem!
                val r = minDim * 0.082f
                val brassPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx, crestY - r * 1.4f, cx, crestY + r * 0.6f,
                        intArrayOf(Color.parseColor("#FFF0A6"), Color.parseColor("#D9A033"), Color.parseColor("#855510")),
                        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                    )
                }
                val brassStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.parseColor("#5C3709")
                }
                // 5 symmetrical sculpted lotus petals
                val petalAngles = listOf(-56f, -28f, 0f, 28f, 56f)
                petalAngles.forEachIndexed { idx, deg ->
                    val len = if (idx == 2) r * 1.28f else if (idx == 1 || idx == 3) r * 1.05f else r * 0.84f
                    val pw = r * 0.36f
                    canvas.save()
                    canvas.translate(cx, crestY + r * 0.16f)
                    canvas.rotate(deg)
                    val petal = Path().apply {
                        moveTo(0f, 0f)
                        quadTo(-pw, -len * 0.55f, 0f, -len)
                        quadTo(pw, -len * 0.55f, 0f, 0f)
                        close()
                    }
                    canvas.drawPath(petal, brassPaint)
                    canvas.drawPath(petal, brassStroke)
                    canvas.restore()
                }
                // Warm sindoor-gold medallion center
                val med = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx - 6f, crestY - 6f, r * 0.42f,
                        Color.parseColor("#FF6842"), Color.parseColor("#9C1F12"), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, crestY, r * 0.34f, med)
                canvas.drawCircle(cx, crestY, r * 0.34f, brassStroke)
            }

            CustomStaticWidget.SHLOKA_KYOTO_MATCHA -> {
                // Brushed bamboo scroll top hanger bar with vermilion silk knot bead!
                val w = minDim * 0.38f
                val h = minDim * 0.044f
                val bar = RectF(cx - w * 0.5f, crestY - h * 0.9f, cx + w * 0.5f, crestY + h * 0.25f)
                val bamboo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(bar.left, bar.top, bar.left, bar.bottom, Color.parseColor("#F1D79D"), Color.parseColor("#A37A3D"), Shader.TileMode.CLAMP)
                }
                canvas.drawRoundRect(bar, h * 0.5f, h * 0.5f, bamboo)
                // Glossy vermilion lacquer center bead
                val beadR = h * 0.72f
                val bead = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx - beadR * 0.28f, bar.centerY() - beadR * 0.28f, beadR * 1.4f,
                        Color.parseColor("#FF6D55"), Color.parseColor("#9B1D12"), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, bar.centerY(), beadR, bead)
            }

            CustomStaticWidget.SHLOKA_TACTILE_MECHANICAL -> {
                // CNC-machined gunmetal mounting lug with twin hex bolts & amber LED strip
                val w = minDim * 0.32f
                val h = minDim * 0.088f
                val lug = RectF(cx - w * 0.5f, crestY - h * 0.82f, cx + w * 0.5f, crestY + h * 0.22f)
                val metal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(lug.left, lug.top, lug.left, lug.bottom, Color.parseColor("#6B7380"), Color.parseColor("#242931"), Shader.TileMode.CLAMP)
                }
                canvas.drawRoundRect(lug, 16f, 16f, metal)
                val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 3f; color = Color.parseColor("#A8B4C6")
                }
                canvas.drawRoundRect(lug, 16f, 16f, edge)
                ThemeWorldChassisPainter.drawHexSocketBolt(canvas, lug.left + 36f, lug.centerY(), 15f, 1f)
                ThemeWorldChassisPainter.drawHexSocketBolt(canvas, lug.right - 36f, lug.centerY(), 15f, 1f)
                // Glowing amber indicator capsule
                val ledW = w * 0.32f
                val ledH = 14f
                val ledRect = RectF(cx - ledW * 0.5f, lug.centerY() - ledH * 0.5f, cx + ledW * 0.5f, lug.centerY() + ledH * 0.5f)
                canvas.drawRoundRect(ledRect, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF9924") })
            }

            CustomStaticWidget.SHLOKA_LIQUID_GLASS -> {
                // Faceted optical prism crystal diamond crest with luminous cyan-rose sheen!
                val r = minDim * 0.072f
                val cy = crestY - r * 0.22f
                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        cx, cy, r * 1.9f,
                        Color.parseColor("#665CEBFF"), Color.TRANSPARENT, Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(cx, cy, r * 1.9f, glow)
                val gem = Path().apply {
                    moveTo(cx, cy - r)
                    lineTo(cx + r * 1.15f, cy)
                    lineTo(cx, cy + r * 0.85f)
                    lineTo(cx - r * 1.15f, cy)
                    close()
                }
                val gemFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        cx - r, cy - r, cx + r, cy + r,
                        intArrayOf(Color.parseColor("#D8FCFF"), Color.parseColor("#73B8FF"), Color.parseColor("#FFA6DF")),
                        floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(gem, gemFill)
                val gemStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE; strokeWidth = 4f; color = Color.WHITE
                }
                canvas.drawPath(gem, gemStroke)
            }

            CustomStaticWidget.BHAGAVAD_GITA_6_5 -> Unit
        }
    }
}
