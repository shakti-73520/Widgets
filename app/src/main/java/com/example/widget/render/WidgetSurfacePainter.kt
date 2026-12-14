package com.example.widget.render

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.model.WidgetConfig
import com.example.model.WidgetTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object WidgetFontCache {
    private var cinzel: Typeface? = null
    private var spaceGrotesk: Typeface? = null
    private var plusJakarta: Typeface? = null
    private var jetbrainsMono: Typeface? = null
    private var playfair: Typeface? = null
    private var fredoka: Typeface? = null
    private var nunito: Typeface? = null

    fun ensureLoaded(context: Context) {
        if (cinzel == null) cinzel = safeFont(context, R.font.cinzel, Typeface.SERIF)
        if (spaceGrotesk == null) spaceGrotesk = safeFont(context, R.font.space_grotesk, Typeface.SANS_SERIF)
        if (plusJakarta == null) plusJakarta = safeFont(context, R.font.plus_jakarta_sans, Typeface.SANS_SERIF)
        if (jetbrainsMono == null) jetbrainsMono = safeFont(context, R.font.jetbrains_mono, Typeface.MONOSPACE)
        if (playfair == null) playfair = safeFont(context, R.font.playfair_display, Typeface.SERIF)
        if (fredoka == null) fredoka = safeFont(context, R.font.fredoka, Typeface.SANS_SERIF)
        if (nunito == null) nunito = safeFont(context, R.font.nunito, Typeface.SANS_SERIF)
    }

    private fun safeFont(context: Context, resId: Int, fallback: Typeface): Typeface {
        return try {
            ResourcesCompat.getFont(context, resId) ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    fun displayFont(theme: WidgetTheme): Typeface = when (theme) {
        WidgetTheme.ROYAL_HELM -> fredoka ?: Typeface.SANS_SERIF
        WidgetTheme.CLOUD_PLUSH -> fredoka ?: Typeface.SANS_SERIF
        WidgetTheme.RETRO_CARTRIDGE -> jetbrainsMono ?: Typeface.MONOSPACE
        WidgetTheme.VEDIC_BRASS -> cinzel ?: Typeface.SERIF
        WidgetTheme.KYOTO_MATCHA -> playfair ?: Typeface.SERIF
        WidgetTheme.TACTILE_MECHANICAL -> spaceGrotesk ?: Typeface.SANS_SERIF
        WidgetTheme.LIQUID_GLASS -> plusJakarta ?: Typeface.SANS_SERIF
        WidgetTheme.HOROLOGIUM -> cinzel ?: Typeface.SERIF
        WidgetTheme.OBSIDIAN_CHRONO -> spaceGrotesk ?: Typeface.SANS_SERIF
        WidgetTheme.KYOTO_CERAMIC -> playfair ?: Typeface.SERIF
        WidgetTheme.SOLSTICE_GLASS -> spaceGrotesk ?: Typeface.SANS_SERIF
        WidgetTheme.BAUHAUS_BRAUN -> spaceGrotesk ?: Typeface.SANS_SERIF
        WidgetTheme.BOTANICA_COPPER -> cinzel ?: Typeface.SERIF
    }

    fun royalSubFont(): Typeface = nunito ?: plusJakarta ?: Typeface.SANS_SERIF
    fun editorialFont(): Typeface = playfair ?: Typeface.SERIF
    fun uiFont(): Typeface = plusJakarta ?: Typeface.SANS_SERIF
    fun monoFont(): Typeface = jetbrainsMono ?: Typeface.MONOSPACE
}

object WidgetAssetCache {
    private var royalWideFrame: Bitmap? = null
    private var royalBatteryFrame: Bitmap? = null

    fun getRoyalWideFrame(context: Context): Bitmap? {
        if (royalWideFrame == null || royalWideFrame?.isRecycled == true) {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            royalWideFrame = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.frame_royal_helm_wide,
                opts
            )
        }
        return royalWideFrame
    }

    fun getRoyalBatteryFrame(context: Context): Bitmap? {
        if (royalBatteryFrame == null || royalBatteryFrame?.isRecycled == true) {
            val opts = BitmapFactory.Options().apply { inScaled = false }
            royalBatteryFrame = BitmapFactory.decodeResource(
                context.resources,
                R.drawable.ornament_royal_battery_frame,
                opts
            )
        }
        return royalBatteryFrame
    }

    private val customStaticBitmaps = HashMap<Int, Bitmap>()

    fun getCustomStaticBitmap(context: Context, resId: Int): Bitmap? {
        val cached = customStaticBitmaps[resId]
        if (cached != null && !cached.isRecycled) return cached
        val opts = BitmapFactory.Options().apply { inScaled = false }
        val decoded = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
        customStaticBitmaps[resId] = decoded
        return decoded
    }
}

data class ChassisBounds(
    val contentBounds: RectF,
    val innerPlateRect: RectF,
    val innerPlateRadius: Float
)

object WidgetSurfacePainter {

    fun withAlpha(color: Int, alphaFraction: Float): Int {
        val baseAlpha = Color.alpha(color)
        val outAlpha = (baseAlpha * alphaFraction.coerceIn(0f, 1f)).toInt().coerceIn(0, 255)
        return Color.argb(outAlpha, Color.red(color), Color.green(color), Color.blue(color))
    }

    fun drawAtelierChassis(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        theme: WidgetTheme,
        config: WidgetConfig,
        hideRoyalCrown: Boolean = false
    ): ChassisBounds {
        if (theme == WidgetTheme.ROYAL_HELM) {
            return drawRoyalHelmChassis(context, canvas, width, height, config, hideRoyalCrown = hideRoyalCrown)
        }
        ThemeWorldChassisPainter.drawWorldChassisOrNull(
            canvas = canvas,
            width = width,
            height = height,
            theme = theme,
            config = config,
            compactDock = hideRoyalCrown
        )?.let { return it }

        val minDim = min(width, height)
        val pad = if (hideRoyalCrown) {
            (minDim * 0.026f).coerceIn(2f, 10f)
        } else {
            (minDim * 0.045f).coerceIn(4f, 18f)
        }
        val outerRect = RectF(pad, pad, width - pad, height - pad)
        val cornerRadius = (minDim * (0.14f + 0.16f * config.cornerRadiusFactor)).coerceIn(12f, minDim * 0.42f)
        val bezelThickness = if (hideRoyalCrown) {
            (minDim * 0.046f).coerceIn(4f, 13f)
        } else {
            (minDim * 0.055f).coerceIn(5f, 18f)
        }
        val opacity = config.surfaceOpacity.coerceIn(0.65f, 1f)

        // 1. Soft grounded shadow beneath the sculpted chassis
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.shadowTint, 0.55f * opacity)
        }
        val shadowRect = RectF(
            outerRect.left,
            outerRect.top + bezelThickness * 0.42f,
            outerRect.right,
            outerRect.bottom + bezelThickness * 0.52f
        )
        canvas.drawRoundRect(shadowRect, cornerRadius, cornerRadius, shadowPaint)

        // 2. Sculpted outer metallic / ceramic / prism bezel
        val bezelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outerRect.left, outerRect.top,
                outerRect.right, outerRect.bottom,
                intArrayOf(
                    withAlpha(theme.bezelStart, opacity),
                    withAlpha(theme.bezelMid, opacity),
                    withAlpha(theme.bezelEnd, opacity)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outerRect, cornerRadius, cornerRadius, bezelPaint)

        // Top specular edge highlight on outer bezel
        val outerRimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.011f).coerceIn(1.5f, 3.5f)
            shader = LinearGradient(
                outerRect.left, outerRect.top,
                outerRect.left, outerRect.bottom,
                intArrayOf(
                    withAlpha(theme.highlightRim, 0.85f * opacity),
                    Color.TRANSPARENT,
                    withAlpha(theme.shadowTint, 0.45f * opacity)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        val rimInset = outerRimPaint.strokeWidth * 0.5f
        canvas.drawRoundRect(
            RectF(outerRect.left + rimInset, outerRect.top + rimInset, outerRect.right - rimInset, outerRect.bottom - rimInset),
            (cornerRadius - rimInset).coerceAtLeast(4f),
            (cornerRadius - rimInset).coerceAtLeast(4f),
            outerRimPaint
        )

        // 3. Recessed inner dial / faceplate
        val innerRect = RectF(
            outerRect.left + bezelThickness,
            outerRect.top + bezelThickness,
            outerRect.right - bezelThickness,
            outerRect.bottom - bezelThickness
        )
        val innerRadius = (cornerRadius - bezelThickness * 0.72f).coerceAtLeast(8f)

        val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                innerRect.left, innerRect.top,
                innerRect.right, innerRect.bottom,
                withAlpha(theme.faceStart, opacity),
                withAlpha(theme.faceEnd, opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(innerRect, innerRadius, innerRadius, facePaint)

        val innerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.008f).coerceIn(1.2f, 2.6f)
            color = withAlpha(theme.innerBorder, 0.75f * opacity)
        }
        canvas.drawRoundRect(innerRect, innerRadius, innerRadius, innerBorderPaint)

        // 4. Signature per-theme material craft details
        canvas.save()
        val innerClip = Path().apply { addRoundRect(innerRect, innerRadius, innerRadius, Path.Direction.CW) }
        canvas.clipPath(innerClip)
        drawThemeMaterialAtmosphere(canvas, innerRect, innerRadius, theme, opacity)
        canvas.restore()

        // 5. External bezel ornaments
        drawThemeHardwareOrnaments(canvas, outerRect, innerRect, bezelThickness, theme, opacity)

        val contentPadX = if (hideRoyalCrown) (minDim * 0.045f).coerceIn(5f, 16f) else (minDim * 0.065f).coerceIn(8f, 24f)
        val contentPadY = if (hideRoyalCrown) (minDim * 0.032f).coerceIn(3f, 12f) else contentPadX
        val content = RectF(
            innerRect.left + contentPadX,
            innerRect.top + contentPadY,
            innerRect.right - contentPadX,
            innerRect.bottom - contentPadY
        )
        return ChassisBounds(
            contentBounds = content,
            innerPlateRect = innerRect,
            innerPlateRadius = innerRadius
        )
    }

    private fun drawRoyalHelmChassis(
        context: Context,
        canvas: Canvas,
        width: Float,
        height: Float,
        config: WidgetConfig,
        hideRoyalCrown: Boolean = false
    ): ChassisBounds {
        val frameBmp = WidgetAssetCache.getRoyalWideFrame(context)
        val opacity = config.surfaceOpacity.coerceIn(0.65f, 1f)
        val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            alpha = (opacity * 255).toInt().coerceIn(0, 255)
        }
        val aspect = width / height.coerceAtLeast(1f)

        // Native 4x2 / wide banner ratio -> draw exact 100% pixel-identical Royal Helm 3D frame!
        // Skip when hideRoyalCrown == true (e.g. Recent Apps dock without the top chakra/wheel).
        if (!hideRoyalCrown && frameBmp != null && aspect in 1.28f..1.92f) {
            val dst = RectF(0f, 0f, width, height)
            canvas.drawBitmap(frameBmp, null, dst, bitmapPaint)
            val content = RectF(
                width * 0.125f,
                height * 0.355f,
                width * 0.875f,
                height * 0.855f
            )
            // Exact stitched inner parchment plate bounds of frame_royal_helm_wide.png
            val innerPlate = RectF(
                width * 0.095f,
                height * 0.285f,
                width * 0.905f,
                height * 0.888f
            )
            return ChassisBounds(
                contentBounds = content,
                innerPlateRect = innerPlate,
                innerPlateRadius = height * 0.128f
            )
        }

        // For crown-free dock OR tall (1x1, 2x2, 4x3) / ultra-wide (2x1, 4x1) aspect ratios:
        // Draw precision color-matched 3D glossy cobalt bezel + warm stitched parchment + crimson rivets!
        val minDim = min(width, height)
        val crownHeight = if (hideRoyalCrown) {
            0f
        } else if (minDim < 180f) {
            minDim * 0.24f
        } else {
            (minDim * 0.26f).coerceIn(28f, height * 0.34f)
        }
        val sidePad = if (hideRoyalCrown) (minDim * 0.032f).coerceIn(3f, 12f) else (minDim * 0.05f).coerceIn(5f, 18f)
        val bottomPad = if (hideRoyalCrown) (minDim * 0.025f).coerceIn(2f, 9f) else (minDim * 0.04f).coerceIn(4f, 14f)
        val topBezelY = if (hideRoyalCrown) bottomPad else crownHeight * 0.62f

        val outerRect = RectF(sidePad, topBezelY, width - sidePad, height - bottomPad)
        val radius = (min(outerRect.width(), outerRect.height()) * (0.16f + 0.14f * config.cornerRadiusFactor))
            .coerceIn(14f, min(outerRect.width(), outerRect.height()) * 0.36f)
        val bezelThick = if (hideRoyalCrown) {
            (min(outerRect.width(), outerRect.height()) * 0.056f).coerceIn(5f, 15f)
        } else {
            (min(outerRect.width(), outerRect.height()) * 0.068f).coerceIn(7f, 20f)
        }

        // Soft drop shadow
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#2A1604"), 0.34f * opacity)
        }
        canvas.drawRoundRect(
            RectF(outerRect.left, outerRect.top + bezelThick * 0.35f, outerRect.right, outerRect.bottom + bezelThick * 0.45f),
            radius, radius, shadowPaint
        )

        // Glossy royal cobalt 3D bezel matching frame_royal_helm_wide.png
        val cobaltPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                outerRect.left, outerRect.top, outerRect.left, outerRect.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#3D96F0"), opacity),
                    withAlpha(Color.parseColor("#1B62BA"), opacity),
                    withAlpha(Color.parseColor("#0D3B7D"), opacity)
                ),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(outerRect, radius, radius, cobaltPaint)

        // Glossy sky-blue specular highlight along top edge of bezel
        val rimHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (bezelThick * 0.24f).coerceIn(1.8f, 4f)
            shader = LinearGradient(
                outerRect.left, outerRect.top, outerRect.left, outerRect.bottom,
                intArrayOf(withAlpha(Color.parseColor("#B5E2FF"), 0.85f * opacity), Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f),
                Shader.TileMode.CLAMP
            )
        }
        val rOff = rimHighlight.strokeWidth * 0.6f
        canvas.drawRoundRect(
            RectF(outerRect.left + rOff, outerRect.top + rOff, outerRect.right - rOff, outerRect.bottom - rOff),
            (radius - rOff).coerceAtLeast(8f), (radius - rOff).coerceAtLeast(8f), rimHighlight
        )

        // Warm cream parchment inner plate
        val innerRect = RectF(
            outerRect.left + bezelThick,
            outerRect.top + bezelThick,
            outerRect.right - bezelThick,
            outerRect.bottom - bezelThick
        )
        val innerR = (radius - bezelThick * 0.68f).coerceAtLeast(10f)
        val parchmentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                innerRect.centerX(), innerRect.centerY(),
                maxOf(innerRect.width(), innerRect.height()) * 0.72f,
                withAlpha(Color.parseColor("#FDF5E2"), opacity),
                withAlpha(Color.parseColor("#F1DBB0"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(innerRect, innerR, innerR, parchmentPaint)

        // Recessed inner parchment lip shadow
        val innerLip = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (bezelThick * 0.20f).coerceIn(1.5f, 3.5f)
            color = withAlpha(Color.parseColor("#B9905B"), 0.65f * opacity)
        }
        canvas.drawRoundRect(innerRect, innerR, innerR, innerLip)

        // Signature warm-tan dashed stitched border
        val stitchInset = if (hideRoyalCrown) {
            (minDim * 0.032f).coerceIn(4f, 11f)
        } else {
            (minDim * 0.042f).coerceIn(6f, 15f)
        }
        val stitchRect = RectF(
            innerRect.left + stitchInset,
            innerRect.top + stitchInset,
            innerRect.right - stitchInset,
            innerRect.bottom - stitchInset
        )
        val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (minDim * 0.011f).coerceIn(1.5f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(Color.parseColor("#B2844F"), 0.85f * opacity)
            pathEffect = DashPathEffect(floatArrayOf(minDim * 0.036f, minDim * 0.024f), 0f)
        }
        canvas.drawRoundRect(
            stitchRect,
            (innerR - stitchInset * 0.75f).coerceAtLeast(6f),
            (innerR - stitchInset * 0.75f).coerceAtLeast(6f),
            stitchPaint
        )

        // Crimson-red curved bottom accent bar with gold pinstripe
        val botBarW = (outerRect.width() * 0.44f).coerceIn(48f, outerRect.width() * 0.56f)
        val botBarH = (bezelThick * 1.15f).coerceIn(8f, 22f)
        val botBarRect = RectF(
            outerRect.centerX() - botBarW * 0.5f,
            outerRect.bottom - botBarH * 0.88f,
            outerRect.centerX() + botBarW * 0.5f,
            outerRect.bottom + botBarH * 0.14f
        )
        val redMetalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                botBarRect.left, botBarRect.top, botBarRect.left, botBarRect.bottom,
                withAlpha(Color.parseColor("#EE4C3A"), opacity),
                withAlpha(Color.parseColor("#9E1B18"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(botBarRect, botBarH * 0.5f, botBarH * 0.5f, redMetalPaint)
        val goldTrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (botBarH * 0.14f).coerceIn(1.2f, 2.5f)
            color = withAlpha(Color.parseColor("#FAD476"), 0.9f * opacity)
        }
        canvas.drawRoundRect(
            RectF(botBarRect.left + 3f, botBarRect.top + 2.5f, botBarRect.right - 3f, botBarRect.bottom - 2.5f),
            botBarH * 0.4f, botBarH * 0.4f, goldTrimPaint
        )

        // Sculpted crimson side clasps with domed golden brass rivets
        val claspCount = if (outerRect.height() > 190f) 2 else 1
        val claspW = (bezelThick * 1.75f).coerceIn(14f, 34f)
        val claspH = (bezelThick * 2.15f).coerceIn(18f, 42f)
        val yPositions = if (claspCount == 2) {
            listOf(outerRect.top + outerRect.height() * 0.30f, outerRect.top + outerRect.height() * 0.72f)
        } else {
            listOf(outerRect.centerY())
        }
        yPositions.forEach { cy ->
            drawRoyalSideClasp(canvas, outerRect.left - claspW * 0.16f, cy, claspW, claspH, isLeft = true, opacity = opacity)
            drawRoyalSideClasp(canvas, outerRect.right + claspW * 0.16f, cy, claspW, claspH, isLeft = false, opacity = opacity)
        }

        // Composite the REAL 3D golden helm + blue/gold wings crown un-stretched at top center (unless hidden)!
        if (!hideRoyalCrown && frameBmp != null) {
            // In 1000x640 frame_royal_helm_wide.png, the crown & wings occupy x=240..760 (520px), y=0..232 (232px)
            // Aspect ratio = 520 / 232 = 2.24
            val srcCrown = Rect(242, 0, 758, 224)
            val targetCrownH = (crownHeight * 1.52f).coerceAtMost(height * 0.40f)
            val targetCrownW = (targetCrownH * (516f / 224f)).coerceAtMost(outerRect.width() * 0.78f)
            val resolvedH = targetCrownW * (224f / 516f)
            val dstCrown = RectF(
                outerRect.centerX() - targetCrownW * 0.5f,
                (topBezelY - resolvedH * 0.52f).coerceAtLeast(0f),
                outerRect.centerX() + targetCrownW * 0.5f,
                (topBezelY - resolvedH * 0.52f).coerceAtLeast(0f) + resolvedH
            )
            // Clip bottom cream strip gently so ONLY wheel + wings + red shoulder sit cleanly on the bezel
            canvas.save()
            val crownClip = Path().apply {
                addRect(dstCrown.left, dstCrown.top, dstCrown.right, topBezelY + bezelThick * 0.55f, Path.Direction.CW)
                addCircle(dstCrown.centerX(), topBezelY + resolvedH * 0.08f, resolvedH * 0.46f, Path.Direction.CW)
            }
            canvas.clipPath(crownClip)
            canvas.drawBitmap(frameBmp, srcCrown, dstCrown, bitmapPaint)
            canvas.restore()
        }

        val contentPadX = stitchInset + claspW * (if (hideRoyalCrown) 0.22f else 0.35f)
        val contentPadTop = if (hideRoyalCrown) {
            stitchInset + bezelThick * 0.12f
        } else {
            stitchInset + (if (minDim < 180f) crownHeight * 0.36f else crownHeight * 0.48f)
        }
        val contentPadBot = if (hideRoyalCrown) {
            stitchInset + bezelThick * 0.12f
        } else {
            stitchInset + bezelThick * 0.25f
        }
        val content = RectF(
            innerRect.left + contentPadX,
            innerRect.top + contentPadTop,
            innerRect.right - contentPadX,
            innerRect.bottom - contentPadBot
        )
        return ChassisBounds(
            contentBounds = content,
            innerPlateRect = innerRect,
            innerPlateRadius = innerR
        )
    }

    private fun drawRoyalSideClasp(
        canvas: Canvas,
        edgeX: Float,
        cy: Float,
        w: Float,
        h: Float,
        isLeft: Boolean,
        opacity: Float
    ) {
        val rect = if (isLeft) {
            RectF(edgeX, cy - h * 0.5f, edgeX + w, cy + h * 0.5f)
        } else {
            RectF(edgeX - w, cy - h * 0.5f, edgeX, cy + h * 0.5f)
        }
        val r = h * 0.44f
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(Color.parseColor("#380C08"), 0.42f * opacity)
        }
        canvas.drawRoundRect(RectF(rect.left, rect.top + 3f, rect.right, rect.bottom + 4f), r, r, shadow)

        val strapPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(
                    withAlpha(Color.parseColor("#F45D47"), opacity),
                    withAlpha(Color.parseColor("#C9261F"), opacity),
                    withAlpha(Color.parseColor("#851412"), opacity)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, r, r, strapPaint)

        // Domed golden rivet
        val rivetCx = if (isLeft) rect.right - w * 0.40f else rect.left + w * 0.40f
        val rivetR = (min(w, h) * 0.26f).coerceIn(3f, 8.5f)
        val rivetPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                rivetCx - rivetR * 0.3f, cy - rivetR * 0.3f, rivetR * 1.35f,
                withAlpha(Color.parseColor("#FFF4B8"), opacity),
                withAlpha(Color.parseColor("#C67E16"), opacity),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(rivetCx, cy, rivetR, rivetPaint)
    }

    private fun drawThemeMaterialAtmosphere(
        canvas: Canvas,
        rect: RectF,
        radius: Float,
        theme: WidgetTheme,
        opacity: Float
    ) {
        val minDim = min(rect.width(), rect.height())
        when (theme) {
            WidgetTheme.ROYAL_HELM,
            WidgetTheme.CLOUD_PLUSH,
            WidgetTheme.RETRO_CARTRIDGE,
            WidgetTheme.VEDIC_BRASS,
            WidgetTheme.KYOTO_MATCHA,
            WidgetTheme.TACTILE_MECHANICAL,
            WidgetTheme.LIQUID_GLASS -> Unit
            WidgetTheme.HOROLOGIUM -> {
                val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 1.2f
                    color = withAlpha(theme.innerBorder, 0.14f * opacity)
                }
                val cx = rect.centerX()
                val cy = rect.centerY()
                for (i in 1..4) {
                    canvas.drawCircle(cx, cy, minDim * (0.22f * i), ringPaint)
                }
                val stitchInset = (minDim * 0.036f).coerceIn(5f, 12f)
                val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.008f).coerceIn(1.2f, 2.4f)
                    color = withAlpha(theme.innerBorder, 0.55f * opacity)
                    pathEffect = DashPathEffect(floatArrayOf(minDim * 0.032f, minDim * 0.02f), 0f)
                }
                canvas.drawRoundRect(
                    RectF(rect.left + stitchInset, rect.top + stitchInset, rect.right - stitchInset, rect.bottom - stitchInset),
                    (radius - stitchInset).coerceAtLeast(4f),
                    (radius - stitchInset).coerceAtLeast(4f),
                    stitchPaint
                )
                val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        rect.left, rect.top, rect.centerX(), rect.centerY(),
                        withAlpha(Color.WHITE, 0.24f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect.left, rect.top, rect.right, rect.centerY() * 1.08f, sheenPaint)
            }

            WidgetTheme.OBSIDIAN_CHRONO -> {
                val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = 1f
                    color = withAlpha(theme.ornamentTint, 0.12f * opacity)
                }
                val step = (minDim * 0.11f).coerceIn(14f, 28f)
                var x = rect.left + step
                while (x < rect.right) {
                    canvas.drawLine(x, rect.top, x, rect.bottom, gridPaint)
                    x += step
                }
                var y = rect.top + step
                while (y < rect.bottom) {
                    canvas.drawLine(rect.left, y, rect.right, y, gridPaint)
                    y += step
                }
                val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.centerX(), rect.top,
                        minDim * 0.85f,
                        withAlpha(theme.accentPrimary, 0.18f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glowPaint)
            }

            WidgetTheme.KYOTO_CERAMIC -> {
                val kintsugi = Path().apply {
                    moveTo(rect.right - rect.width() * 0.28f, rect.top)
                    lineTo(rect.right - rect.width() * 0.20f, rect.top + rect.height() * 0.14f)
                    lineTo(rect.right - rect.width() * 0.11f, rect.top + rect.height() * 0.19f)
                    lineTo(rect.right, rect.top + rect.height() * 0.34f)
                }
                val goldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.012f).coerceIn(1.8f, 3.5f)
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                    color = withAlpha(theme.accentSecondary, 0.72f * opacity)
                }
                canvas.drawPath(kintsugi, goldPaint)
                val glaze = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.2f, rect.top + rect.height() * 0.15f,
                        minDim * 0.9f,
                        withAlpha(Color.WHITE, 0.35f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, glaze)
            }

            WidgetTheme.SOLSTICE_GLASS -> {
                val cyanGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.left + rect.width() * 0.18f, rect.top + rect.height() * 0.18f,
                        minDim * 0.85f,
                        withAlpha(theme.accentPrimary, 0.30f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                val roseGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.right - rect.width() * 0.15f, rect.bottom - rect.height() * 0.15f,
                        minDim * 0.85f,
                        withAlpha(theme.accentSecondary, 0.28f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, cyanGlow)
                canvas.drawRect(rect, roseGlow)
                val glossPath = Path().apply {
                    moveTo(rect.left, rect.top)
                    lineTo(rect.right, rect.top)
                    lineTo(rect.right, rect.top + rect.height() * 0.32f)
                    quadTo(rect.centerX(), rect.top + rect.height() * 0.18f, rect.left, rect.top + rect.height() * 0.42f)
                    close()
                }
                val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        rect.left, rect.top, rect.left, rect.top + rect.height() * 0.42f,
                        withAlpha(Color.WHITE, 0.18f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawPath(glossPath, glossPaint)
            }

            WidgetTheme.BAUHAUS_BRAUN -> {
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(theme.ornamentTint, 0.32f * opacity)
                }
                val dotR = (minDim * 0.009f).coerceIn(1.3f, 2.8f)
                val gap = dotR * 3.4f
                val cols = if (rect.width() > 220f) 5 else 3
                val rows = 2
                val startX = rect.right - (cols * gap) - minDim * 0.05f
                val startY = rect.top + minDim * 0.06f
                for (r in 0 until rows) {
                    for (c in 0 until cols) {
                        canvas.drawCircle(startX + c * gap, startY + r * gap, dotR, dotPaint)
                    }
                }
            }

            WidgetTheme.BOTANICA_COPPER -> {
                val centerGlow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        rect.centerX(), rect.centerY(),
                        minDim * 0.85f,
                        withAlpha(Color.parseColor("#245C4B"), 0.5f * opacity),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(rect, centerGlow)
                val stitchInset = (minDim * 0.036f).coerceIn(5f, 12f)
                val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.008f).coerceIn(1.2f, 2.3f)
                    color = withAlpha(theme.accentPrimary, 0.45f * opacity)
                    pathEffect = DashPathEffect(floatArrayOf(minDim * 0.028f, minDim * 0.018f), 0f)
                }
                canvas.drawRoundRect(
                    RectF(rect.left + stitchInset, rect.top + stitchInset, rect.right - stitchInset, rect.bottom - stitchInset),
                    (radius - stitchInset).coerceAtLeast(4f),
                    (radius - stitchInset).coerceAtLeast(4f),
                    stitchPaint
                )
            }
        }
    }

    private fun drawThemeHardwareOrnaments(
        canvas: Canvas,
        outer: RectF,
        inner: RectF,
        bezel: Float,
        theme: WidgetTheme,
        opacity: Float
    ) {
        val minDim = min(outer.width(), outer.height())
        if (minDim < 90f) return
        val screwR = (bezel * 0.34f).coerceIn(2.5f, 6.2f)
        val inset = bezel * 1.45f

        when (theme) {
            WidgetTheme.ROYAL_HELM,
            WidgetTheme.CLOUD_PLUSH,
            WidgetTheme.RETRO_CARTRIDGE,
            WidgetTheme.VEDIC_BRASS,
            WidgetTheme.KYOTO_MATCHA,
            WidgetTheme.TACTILE_MECHANICAL,
            WidgetTheme.LIQUID_GLASS -> Unit
            WidgetTheme.HOROLOGIUM, WidgetTheme.BOTANICA_COPPER -> {
                val corners = listOf(
                    inner.left + inset * 0.55f to inner.top + inset * 0.55f,
                    inner.right - inset * 0.55f to inner.top + inset * 0.55f,
                    inner.left + inset * 0.55f to inner.bottom - inset * 0.55f,
                    inner.right - inset * 0.55f to inner.bottom - inset * 0.55f
                )
                val rivetFill = Paint(Paint.ANTI_ALIAS_FLAG)
                val slotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(theme.shadowTint, 0.7f * opacity)
                    strokeWidth = (screwR * 0.28f).coerceAtLeast(1f)
                }
                corners.forEach { (cx, cy) ->
                    rivetFill.shader = RadialGradient(
                        cx - screwR * 0.3f, cy - screwR * 0.3f, screwR * 1.3f,
                        withAlpha(theme.highlightRim, opacity),
                        withAlpha(theme.bezelEnd, opacity),
                        Shader.TileMode.CLAMP
                    )
                    canvas.drawCircle(cx, cy, screwR, rivetFill)
                    canvas.drawLine(cx - screwR * 0.55f, cy - screwR * 0.55f, cx + screwR * 0.55f, cy + screwR * 0.55f, slotPaint)
                }
                val crownW = (outer.width() * 0.16f).coerceIn(26f, 64f)
                val crownH = (bezel * 0.92f).coerceIn(6f, 14f)
                val crownRect = RectF(
                    outer.centerX() - crownW * 0.5f,
                    outer.top - crownH * 0.12f,
                    outer.centerX() + crownW * 0.5f,
                    outer.top + crownH * 0.88f
                )
                val crownPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = LinearGradient(
                        crownRect.left, crownRect.top, crownRect.right, crownRect.bottom,
                        withAlpha(theme.highlightRim, opacity),
                        withAlpha(theme.bezelMid, opacity),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRoundRect(crownRect, crownH * 0.5f, crownH * 0.5f, crownPaint)
            }

            WidgetTheme.OBSIDIAN_CHRONO -> {
                val len = (minDim * 0.08f).coerceIn(8f, 20f)
                val pad = bezel * 0.72f
                val bracketPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (minDim * 0.012f).coerceIn(1.8f, 3.2f)
                    strokeCap = Paint.Cap.ROUND
                    color = withAlpha(theme.accentPrimary, 0.85f * opacity)
                }
                canvas.drawLine(inner.left + pad, inner.top + pad + len, inner.left + pad, inner.top + pad, bracketPaint)
                canvas.drawLine(inner.left + pad, inner.top + pad, inner.left + pad + len, inner.top + pad, bracketPaint)
                canvas.drawLine(inner.right - pad - len, inner.bottom - pad, inner.right - pad, inner.bottom - pad, bracketPaint)
                canvas.drawLine(inner.right - pad, inner.bottom - pad - len, inner.right - pad, inner.bottom - pad, bracketPaint)
            }

            WidgetTheme.KYOTO_CERAMIC -> {
                val sealSize = (minDim * 0.082f).coerceIn(10f, 22f)
                val sealPad = bezel * 0.85f
                val sealRect = RectF(
                    inner.right - sealPad - sealSize,
                    inner.bottom - sealPad - sealSize,
                    inner.right - sealPad,
                    inner.bottom - sealPad
                )
                val sealPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(theme.accentPrimary, 0.88f * opacity)
                }
                canvas.drawRoundRect(sealRect, sealSize * 0.18f, sealSize * 0.18f, sealPaint)
                val sealInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = (sealSize * 0.11f).coerceAtLeast(1f)
                    color = withAlpha(theme.faceStart, 0.85f * opacity)
                }
                val sPad = sealSize * 0.24f
                canvas.drawRect(
                    sealRect.left + sPad, sealRect.top + sPad,
                    sealRect.right - sPad, sealRect.bottom - sPad,
                    sealInner
                )
            }

            WidgetTheme.BAUHAUS_BRAUN -> {
                val dotR = (bezel * 0.42f).coerceIn(3f, 6.5f)
                val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = withAlpha(theme.accentPrimary, opacity)
                }
                canvas.drawCircle(inner.left + bezel * 1.1f, inner.top + bezel * 1.1f, dotR, dotPaint)
            }

            WidgetTheme.SOLSTICE_GLASS -> {
                val glintPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    strokeWidth = (minDim * 0.01f).coerceIn(1.5f, 3f)
                    strokeCap = Paint.Cap.ROUND
                    shader = LinearGradient(
                        outer.centerX() - outer.width() * 0.22f, outer.top,
                        outer.centerX() + outer.width() * 0.22f, outer.top,
                        intArrayOf(Color.TRANSPARENT, withAlpha(Color.WHITE, 0.9f * opacity), Color.TRANSPARENT),
                        floatArrayOf(0f, 0.5f, 1f),
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawLine(
                    outer.centerX() - outer.width() * 0.22f, outer.top + bezel * 0.35f,
                    outer.centerX() + outer.width() * 0.22f, outer.top + bezel * 0.35f,
                    glintPaint
                )
            }
        }
    }

    /**
     * Renders ultra-tactile 3D chocolate-brown beveled numerals identical to the reference art
     * when theme == ROYAL_HELM and textSize is hero-sized; renders refined sculpted depth otherwise.
     */
    fun drawSculptedText(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        textSize: Float,
        typeface: Typeface,
        color: Int,
        theme: WidgetTheme,
        align: Paint.Align = Paint.Align.CENTER,
        bold: Boolean = false,
        letterSpacing: Float = 0f
    ) {
        val resolvedTypeface = if (bold) Typeface.create(typeface, Typeface.BOLD) else typeface
        if (theme == WidgetTheme.ROYAL_HELM && textSize >= 32f && color == theme.primaryInk) {
            drawRoyal3DChocolateText(canvas, text, x, baselineY, textSize, resolvedTypeface, align, letterSpacing)
            return
        }
        if (ThemeWorldChassisPainter.drawWorldHeroTextOrNull(
                canvas = canvas,
                text = text,
                x = x,
                baselineY = baselineY,
                textSize = textSize,
                typeface = resolvedTypeface,
                color = color,
                theme = theme,
                align = align,
                letterSpacing = letterSpacing
            )
        ) {
            return
        }

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = resolvedTypeface
            this.textAlign = align
            this.letterSpacing = letterSpacing
        }
        val offset = (textSize * 0.042f).coerceIn(1.2f, 4.5f)
        paint.color = withAlpha(theme.shadowTint, if (theme.isDark) 0.72f else 0.24f)
        canvas.drawText(text, x, baselineY + offset, paint)

        if (!theme.isDark && textSize >= 24f) {
            paint.color = withAlpha(Color.WHITE, 0.42f)
            canvas.drawText(text, x, baselineY - offset * 0.35f, paint)
        }

        paint.color = color
        canvas.drawText(text, x, baselineY, paint)
    }

    fun drawRoyal3DChocolateText(
        canvas: Canvas,
        text: String,
        x: Float,
        baselineY: Float,
        textSize: Float,
        typeface: Typeface,
        align: Paint.Align = Paint.Align.CENTER,
        letterSpacing: Float = 0.02f
    ) {
        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = typeface
            this.textAlign = align
            this.letterSpacing = letterSpacing
            this.strokeJoin = Paint.Join.ROUND
            this.strokeCap = Paint.Cap.ROUND
        }

        // 1. Soft parchment drop shadow beneath letters
        val shadowOffset = (textSize * 0.048f).coerceIn(2f, 7f)
        basePaint.style = Paint.Style.FILL
        basePaint.color = Color.parseColor("#3B331806")
        canvas.drawText(text, x, baselineY + shadowOffset, basePaint)

        // 2. Subtle pale golden-cream outer embossed rim halo (like carved wood/enamel relief)
        basePaint.style = Paint.Style.STROKE
        basePaint.strokeWidth = (textSize * 0.115f).coerceIn(3f, 11f)
        basePaint.color = Color.parseColor("#EED69F")
        canvas.drawText(text, x, baselineY + shadowOffset * 0.25f, basePaint)

        // 3. Deep dark-roast chocolate outer bevel border
        basePaint.strokeWidth = (textSize * 0.072f).coerceIn(2.2f, 7.5f)
        basePaint.color = Color.parseColor("#3D1C09")
        canvas.drawText(text, x, baselineY, basePaint)

        // 4. Rich 3D caramel-to-chocolate vertical gradient body fill
        basePaint.style = Paint.Style.FILL
        basePaint.shader = LinearGradient(
            0f, baselineY - textSize * 0.78f,
            0f, baselineY + textSize * 0.10f,
            intArrayOf(
                Color.parseColor("#8D5229"),
                Color.parseColor("#6B3718"),
                Color.parseColor("#47200B")
            ),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawText(text, x, baselineY, basePaint)

        // 5. Inner upper-edge warm caramel bevel glint (shifted slightly up)
        basePaint.shader = null
        basePaint.style = Paint.Style.STROKE
        basePaint.strokeWidth = (textSize * 0.018f).coerceIn(0.8f, 2.2f)
        basePaint.color = Color.parseColor("#88B87E4E")
        canvas.drawText(text, x, baselineY - (textSize * 0.018f).coerceIn(0.8f, 2.2f), basePaint)
    }

    fun drawAtelierDivider(
        canvas: Canvas,
        centerX: Float,
        y: Float,
        halfWidth: Float,
        theme: WidgetTheme
    ) {
        val d = (halfWidth * 0.052f).coerceIn(3.5f, 8.5f)
        val dotGap = d * 2.4f
        val dotR = d * 0.42f

        // Left & right tapering golden spears (identical to attached Image 1 & Image 2)
        val leftLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (d * 0.42f).coerceIn(1.6f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                centerX - halfWidth, y,
                centerX - dotGap - dotR * 2f, y,
                intArrayOf(Color.TRANSPARENT, theme.ornamentTint),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(centerX - halfWidth, y, centerX - dotGap - dotR * 2.2f, y, leftLine)

        val rightLine = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (d * 0.42f).coerceIn(1.6f, 3.2f)
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                centerX + dotGap + dotR * 2f, y,
                centerX + halfWidth, y,
                intArrayOf(theme.ornamentTint, Color.TRANSPARENT),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawLine(centerX + dotGap + dotR * 2.2f, y, centerX + halfWidth, y, rightLine)

        val gemPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                centerX, y - d, centerX, y + d,
                Color.parseColor("#FFE08A"),
                theme.accentSecondary,
                Shader.TileMode.CLAMP
            )
        }
        // Center diamond
        val diamond = Path().apply {
            moveTo(centerX, y - d)
            lineTo(centerX + d, y)
            lineTo(centerX, y + d)
            lineTo(centerX - d, y)
            close()
        }
        canvas.drawPath(diamond, gemPaint)
        // Flanking tiny golden dots (• ◆ •)
        canvas.drawCircle(centerX - dotGap, y, dotR, gemPaint)
        canvas.drawCircle(centerX + dotGap, y, dotR, gemPaint)
    }

    fun drawPrecisionGauge(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        fraction: Float,
        centerValue: String,
        subLabel: String,
        theme: WidgetTheme,
        accentColor: Int = theme.accentPrimary
    ) {
        val clamped = fraction.coerceIn(0f, 1f)
        val stroke = (radius * 0.16f).coerceIn(5f, 18f)
        val arcRect = RectF(cx - radius, cy - radius, cx + radius, cy + radius)

        val outerRing = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (stroke * 0.22f).coerceAtLeast(1.4f)
            color = withAlpha(theme.innerBorder, 0.45f)
        }
        canvas.drawCircle(cx, cy, radius + stroke * 0.72f, outerRing)

        val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (radius * 0.025f).coerceIn(1.2f, 2.8f)
            strokeCap = Paint.Cap.ROUND
        }
        val tickCount = 24
        for (i in 0..tickCount) {
            val angleDeg = 140f + (260f * i / tickCount.toFloat())
            val rad = angleDeg * PI.toFloat() / 180f
            val active = (i / tickCount.toFloat()) <= clamped
            tickPaint.color = if (active) withAlpha(accentColor, 0.85f) else withAlpha(theme.secondaryInk, 0.28f)
            val rInner = radius - stroke * 0.95f
            val rOuter = radius - stroke * 0.58f
            canvas.drawLine(
                cx + cos(rad) * rInner,
                cy + sin(rad) * rInner,
                cx + cos(rad) * rOuter,
                cy + sin(rad) * rOuter,
                tickPaint
            )
        }

        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            color = withAlpha(theme.secondaryInk, if (theme.isDark) 0.20f else 0.16f)
        }
        canvas.drawArc(arcRect, 140f, 260f, false, trackPaint)

        val sweep = (260f * clamped).coerceAtLeast(4f)
        val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = stroke
            strokeCap = Paint.Cap.ROUND
            shader = LinearGradient(
                arcRect.left, arcRect.bottom, arcRect.right, arcRect.top,
                accentColor,
                theme.accentSecondary,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawArc(arcRect, 140f, sweep, false, activePaint)

        val endRad = (140f + sweep) * PI.toFloat() / 180f
        val tipPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        canvas.drawCircle(
            cx + cos(endRad) * radius,
            cy + sin(endRad) * radius,
            stroke * 0.26f,
            tipPaint
        )

        val valSize = (radius * 0.54f).coerceIn(14f, 44f)
        drawSculptedText(
            canvas = canvas,
            text = centerValue,
            x = cx,
            baselineY = cy + valSize * 0.22f,
            textSize = valSize,
            typeface = WidgetFontCache.displayFont(theme),
            color = theme.primaryInk,
            theme = theme,
            bold = true
        )
        if (subLabel.isNotEmpty()) {
            val lblSize = (radius * 0.24f).coerceIn(9f, 18f)
            drawSculptedText(
                canvas = canvas,
                text = subLabel,
                x = cx,
                baselineY = cy + radius * 0.62f,
                textSize = lblSize,
                typeface = WidgetFontCache.uiFont(),
                color = theme.secondaryInk,
                theme = theme,
                bold = true,
                letterSpacing = 0.08f
            )
        }
    }

    /**
     * Draws the exact glossy 3D golden liquid battery capsule matching attached Image 2
     * (using the extracted real 3D golden outer housing + dynamic real-time liquid fill + 3D golden bolt!).
     */
    fun drawLiquidBatteryCapsule(
        context: Context,
        canvas: Canvas,
        rect: RectF,
        levelPercent: Int,
        isCharging: Boolean,
        theme: WidgetTheme
    ) {
        val frameBmp = if (theme == WidgetTheme.ROYAL_HELM || theme == WidgetTheme.HOROLOGIUM) {
            WidgetAssetCache.getRoyalBatteryFrame(context)
        } else null

        if (frameBmp != null) {
            // Exact cavity proportions inside ornament_royal_battery_frame.png (220x350):
            // x: 32..188 (0.145..0.855), y: 60..308 (0.171..0.880)
            val cavity = RectF(
                rect.left + rect.width() * 0.145f,
                rect.top + rect.height() * 0.170f,
                rect.left + rect.width() * 0.855f,
                rect.top + rect.height() * 0.882f
            )
            val cavityR = cavity.width() * 0.11f

            canvas.save()
            val clipPath = Path().apply { addRoundRect(cavity, cavityR, cavityR, Path.Direction.CW) }
            canvas.clipPath(clipPath)

            // Warm translucent amber-gold interior chamber matching Image 2
            val chamberPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cavity.left, cavity.top, cavity.right, cavity.bottom,
                    intArrayOf(
                        Color.parseColor("#F5C96B"),
                        Color.parseColor("#E39C2A"),
                        Color.parseColor("#BA6F16")
                    ),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(cavity, chamberPaint)

            // Dynamic liquid level rising smoothly from 0% to 100%
            val frac = (levelPercent / 100f).coerceIn(0.06f, 1f)
            val liquidTop = cavity.bottom - cavity.height() * frac
            val (liqLight, liqMid, liqDark, meniscusCol) = when {
                isCharging || levelPercent > 35 -> QuadColor(
                    Color.parseColor("#8CF06E"),
                    Color.parseColor("#42B83B"),
                    Color.parseColor("#1D7825"),
                    Color.parseColor("#B8F992")
                )
                levelPercent > 18 -> QuadColor(
                    Color.parseColor("#FFE066"),
                    Color.parseColor("#F2A81D"),
                    Color.parseColor("#B5650B"),
                    Color.parseColor("#FFF0A6")
                )
                else -> QuadColor(
                    Color.parseColor("#FF8266"),
                    Color.parseColor("#E03A24"),
                    Color.parseColor("#8E160B"),
                    Color.parseColor("#FFB5A3")
                )
            }

            val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cavity.left, liquidTop, cavity.right, cavity.bottom,
                    intArrayOf(liqLight, liqMid, liqDark),
                    floatArrayOf(0f, 0.48f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(cavity.left, liquidTop, cavity.right, cavity.bottom, liquidPaint)

            // 3D elliptical meniscus top surface (exact glossy liquid cylinder effect from Image 2!)
            val ovalH = (cavity.width() * 0.16f).coerceIn(6f, 20f)
            val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = meniscusCol
            }
            canvas.drawOval(
                RectF(cavity.left - 2f, liquidTop - ovalH * 0.5f, cavity.right + 2f, liquidTop + ovalH * 0.5f),
                meniscusPaint
            )

            // Left curved glossy glass tube reflection bar
            val glossW = cavity.width() * 0.28f
            val glossRect = RectF(
                cavity.left + cavity.width() * 0.08f,
                cavity.top + cavity.height() * 0.04f,
                cavity.left + cavity.width() * 0.08f + glossW,
                cavity.bottom - cavity.height() * 0.05f
            )
            val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    glossRect.left, glossRect.top, glossRect.right, glossRect.top,
                    Color.parseColor("#66FFFFFF"),
                    Color.parseColor("#0DFFFFFF"),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(glossRect, glossW * 0.45f, glossW * 0.45f, glossPaint)
            canvas.restore()

            // Composite the REAL 3D glossy golden battery outer housing & terminal cap on top!
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(frameBmp, null, rect, bmpPaint)

            // Iconic tilted 3D beveled golden lightning bolt (identical silhouette to Image 2)
            drawRoyal3DLightningBolt(canvas, cavity, isCharging)
            return
        }

        // Procedural sculpted 3D battery capsule for Obsidian, Kyoto, Solstice, Bauhaus, Botanica
        val w = rect.width()
        val h = rect.height()
        val capW = w * 0.44f
        val capH = (h * 0.095f).coerceIn(5f, 14f)
        val bodyRect = RectF(rect.left, rect.top + capH * 0.85f, rect.right, rect.bottom)
        val bodyRadius = (w * 0.24f).coerceIn(8f, 24f)

        val capRect = RectF(
            rect.centerX() - capW * 0.5f, rect.top,
            rect.centerX() + capW * 0.5f, rect.top + capH * 1.15f
        )
        val metalPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.right, rect.bottom,
                intArrayOf(theme.bezelStart, theme.bezelMid, theme.bezelEnd),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(capRect, capH * 0.45f, capH * 0.45f, metalPaint)
        canvas.drawRoundRect(bodyRect, bodyRadius, bodyRadius, metalPaint)

        val wall = (w * 0.105f).coerceIn(4f, 11f)
        val cavity = RectF(bodyRect.left + wall, bodyRect.top + wall, bodyRect.right - wall, bodyRect.bottom - wall)
        val cavityR = (bodyRadius - wall * 0.6f).coerceAtLeast(5f)
        val cavityBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme.isDark) Color.parseColor("#0A0D12") else Color.parseColor("#2A2218")
        }
        canvas.drawRoundRect(cavity, cavityR, cavityR, cavityBg)

        val frac = (levelPercent / 100f).coerceIn(0.05f, 1f)
        val liquidTopColor = when {
            isCharging -> Color.parseColor("#57F2A5")
            levelPercent <= 20 -> Color.parseColor("#FF6A4D")
            levelPercent <= 45 -> Color.parseColor("#FFC845")
            else -> Color.parseColor("#3BE08C")
        }
        val liquidBotColor = when {
            isCharging -> Color.parseColor("#14A466")
            levelPercent <= 20 -> Color.parseColor("#B82516")
            levelPercent <= 45 -> Color.parseColor("#CC7A10")
            else -> Color.parseColor("#168B56")
        }

        canvas.save()
        val cavityClip = Path().apply { addRoundRect(cavity, cavityR, cavityR, Path.Direction.CW) }
        canvas.clipPath(cavityClip)

        val fillTop = cavity.bottom - cavity.height() * frac
        val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(cavity.left, fillTop, cavity.right, cavity.bottom, liquidTopColor, liquidBotColor, Shader.TileMode.CLAMP)
        }
        canvas.drawRect(cavity.left, fillTop, cavity.right, cavity.bottom, liquidPaint)

        val meniscusPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.WHITE, 0.55f) }
        canvas.drawRect(cavity.left, fillTop, cavity.right, (fillTop + wall * 0.55f).coerceAtMost(cavity.bottom), meniscusPaint)

        val glassReflection = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cavity.left, cavity.top, cavity.left + cavity.width() * 0.42f, cavity.top,
                withAlpha(Color.WHITE, 0.34f), Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(cavity.left, cavity.top, cavity.left + cavity.width() * 0.42f, cavity.bottom, glassReflection)
        canvas.restore()

        if (isCharging) {
            drawRoyal3DLightningBolt(canvas, cavity, true)
        }
    }

    private data class QuadColor(val a: Int, val b: Int, val c: Int, val d: Int)

    private fun drawRoyal3DLightningBolt(canvas: Canvas, cavity: RectF, isCharging: Boolean) {
        val bx = cavity.centerX()
        val by = cavity.centerY() + cavity.height() * 0.02f
        val bw = cavity.width() * 0.62f
        val bh = cavity.height() * 0.64f
        val bolt = Path().apply {
            moveTo(bx + bw * 0.24f, by - bh * 0.50f)
            lineTo(bx - bw * 0.46f, by + bh * 0.05f)
            lineTo(bx - bw * 0.04f, by + bh * 0.05f)
            lineTo(bx - bw * 0.22f, by + bh * 0.50f)
            lineTo(bx + bw * 0.46f, by - bh * 0.07f)
            lineTo(bx + bw * 0.06f, by - bh * 0.07f)
            close()
        }
        val alphaMul = if (isCharging) 1.0f else 0.78f

        // Soft cast shadow
        canvas.save()
        canvas.translate(0f, bh * 0.04f)
        val shadow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(Color.parseColor("#3D1E04"), 0.50f * alphaMul) }
        canvas.drawPath(bolt, shadow)
        canvas.restore()

        // Thick chocolate-bronze outer stroke (matches Image 2's iconic bold outline!)
        val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = (bw * 0.10f).coerceIn(2.2f, 6.5f)
            strokeJoin = Paint.Join.ROUND
            color = withAlpha(Color.parseColor("#8D4A0B"), alphaMul)
        }
        canvas.drawPath(bolt, outline)

        // Bright glossy gold gradient fill
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                bx - bw * 0.3f, by - bh * 0.5f, bx + bw * 0.3f, by + bh * 0.5f,
                intArrayOf(
                    withAlpha(Color.parseColor("#FFF8C8"), alphaMul),
                    withAlpha(Color.parseColor("#FFD245"), alphaMul),
                    withAlpha(Color.parseColor("#E89219"), alphaMul)
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(bolt, fill)
    }

    /**
     * Exact mini golden horizontal battery progress bar displayed beside "Charging..." in Image 2!
     */
    fun drawRoyalMiniBatteryBar(
        canvas: Canvas,
        rect: RectF,
        levelPercent: Int
    ) {
        val h = rect.height()
        val nibW = (h * 0.22f).coerceIn(3f, 8f)
        val body = RectF(rect.left, rect.top, rect.right - nibW * 0.85f, rect.bottom)
        val radius = h * 0.24f

        // Right terminal nib
        val nibH = h * 0.46f
        val nibRect = RectF(body.right - 1f, rect.centerY() - nibH * 0.5f, rect.right, rect.centerY() + nibH * 0.5f)
        val goldShell = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left, rect.top, rect.left, rect.bottom,
                intArrayOf(Color.parseColor("#FFE496"), Color.parseColor("#D4952B"), Color.parseColor("#9A6112")),
                floatArrayOf(0f, 0.5f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(nibRect, nibW * 0.4f, nibW * 0.4f, goldShell)
        canvas.drawRoundRect(body, radius, radius, goldShell)

        val wall = (h * 0.14f).coerceIn(2f, 5f)
        val cavity = RectF(body.left + wall, body.top + wall, body.right - wall, body.bottom - wall)
        val cavR = (radius - wall * 0.5f).coerceAtLeast(2f)
        val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#F5E3B8") }
        canvas.drawRoundRect(cavity, cavR, cavR, emptyPaint)

        // Glowing amber-to-emerald fill bar
        val fillFrac = (levelPercent / 100f).coerceIn(0.14f, 1f)
        val fillRect = RectF(cavity.left, cavity.top, cavity.left + cavity.width() * fillFrac, cavity.bottom)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                fillRect.left, fillRect.top, fillRect.right, fillRect.top,
                intArrayOf(Color.parseColor("#F7B831"), Color.parseColor("#6BD64B"), Color.parseColor("#2DA839")),
                floatArrayOf(0f, 0.45f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.save()
        val clip = Path().apply { addRoundRect(cavity, cavR, cavR, Path.Direction.CW) }
        canvas.clipPath(clip)
        canvas.drawRoundRect(fillRect, cavR, cavR, fillPaint)
        // Top gloss stripe
        val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#59FFFFFF") }
        canvas.drawRect(fillRect.left, fillRect.top, fillRect.right, fillRect.top + fillRect.height() * 0.38f, gloss)
        canvas.restore()
    }

    fun drawCraftProgressBar(
        canvas: Canvas,
        rect: RectF,
        fraction: Float,
        theme: WidgetTheme,
        accentStart: Int = theme.accentPrimary,
        accentEnd: Int = theme.accentSecondary
    ) {
        val radius = rect.height() * 0.5f
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(theme.secondaryInk, if (theme.isDark) 0.22f else 0.16f)
        }
        canvas.drawRoundRect(rect, radius, radius, trackPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
            color = withAlpha(theme.innerBorder, 0.5f)
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        val fillW = (rect.width() * fraction.coerceIn(0.04f, 1f)).coerceAtLeast(rect.height())
        val fillRect = RectF(rect.left, rect.top, rect.left + fillW, rect.bottom)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                fillRect.left, fillRect.top, fillRect.right, fillRect.bottom,
                accentStart, accentEnd, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(fillRect, radius, radius, fillPaint)

        val glossRect = RectF(
            fillRect.left + radius * 0.35f,
            fillRect.top + fillRect.height() * 0.14f,
            fillRect.right - radius * 0.35f,
            fillRect.top + fillRect.height() * 0.44f
        )
        if (glossRect.width() > 4f) {
            val gloss = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(Color.WHITE, 0.32f)
            }
            canvas.drawRoundRect(glossRect, glossRect.height() * 0.5f, glossRect.height() * 0.5f, gloss)
        }
    }

    /**
     * Fills the ENTIRE inner container of ANY theme proportionally to batteryLevel%
     * (horizontal left->right on wide/square, vertical bottom->top on tall portrait),
     * matching the attached Smart Launcher full-container battery design while preserving
     * every theme's sculpted outer bezel, stitches, and 3D crown!
     */
    fun drawFullContainerBatteryFill(
        context: Context,
        canvas: Canvas,
        chassis: ChassisBounds,
        fullWidth: Float,
        fullHeight: Float,
        levelPercent: Int,
        isCharging: Boolean,
        theme: WidgetTheme,
        config: WidgetConfig,
        softTintMode: Boolean = false
    ): RectF {
        val plate = chassis.innerPlateRect
        val radius = chassis.innerPlateRadius
        val frac = (levelPercent / 100f).coerceIn(0.03f, 1f)
        val isVertical = plate.height() > plate.width() * 1.18f

        val fillRect = if (isVertical) {
            RectF(plate.left, plate.bottom - plate.height() * frac, plate.right, plate.bottom)
        } else {
            RectF(plate.left, plate.top, plate.left + plate.width() * frac, plate.bottom)
        }

        // Theme-harmonized vibrant battery fill gradient (vivid Smart Launcher emerald/amber/crimson)
        val (startCol, endCol, edgeGlowCol) = when {
            isCharging || levelPercent > 30 -> Triple(
                Color.parseColor("#00E676"),
                Color.parseColor("#00C853"),
                Color.parseColor("#A5FFD6")
            )
            levelPercent > 15 -> Triple(
                Color.parseColor("#FFCA28"),
                Color.parseColor("#FF8F00"),
                Color.parseColor("#FFF0B3")
            )
            else -> Triple(
                Color.parseColor("#FF5252"),
                Color.parseColor("#D50000"),
                Color.parseColor("#FFB4B4")
            )
        }

        val alphaScale = (if (softTintMode) 0.42f else 0.94f) * config.surfaceOpacity.coerceIn(0.65f, 1f)

        canvas.save()
        val platePath = Path().apply { addRoundRect(plate, radius, radius, Path.Direction.CW) }
        canvas.clipPath(platePath)

        // Vibrant full-container fill block
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                fillRect.left, fillRect.top,
                fillRect.right, fillRect.bottom,
                withAlpha(startCol, alphaScale),
                withAlpha(endCol, alphaScale),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(fillRect, fillPaint)

        // Subtle luminous top glass sheen across filled region
        val glossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                fillRect.left, fillRect.top,
                fillRect.left, fillRect.top + fillRect.height() * 0.48f,
                withAlpha(Color.WHITE, if (softTintMode) 0.14f else 0.24f),
                Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(fillRect.left, fillRect.top, fillRect.right, fillRect.top + fillRect.height() * 0.48f, glossPaint)

        // Razor-crisp luminous split divider right along the charge boundary (like liquid edge)
        val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            strokeWidth = (min(plate.width(), plate.height()) * 0.014f).coerceIn(2f, 4.5f)
            color = withAlpha(edgeGlowCol, if (softTintMode) 0.55f else 0.90f)
        }
        if (isVertical) {
            canvas.drawLine(plate.left, fillRect.top, plate.right, fillRect.top, edgePaint)
        } else {
            canvas.drawLine(fillRect.right, plate.top, fillRect.right, plate.bottom, edgePaint)
        }

        // For Royal Helm, keep the signature stitched border crisp across the filled area too!
        if (theme == WidgetTheme.ROYAL_HELM) {
            val stitchInset = (min(plate.width(), plate.height()) * 0.032f).coerceIn(4f, 11f)
            val stitchPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (min(plate.width(), plate.height()) * 0.009f).coerceIn(1.3f, 2.8f)
                strokeCap = Paint.Cap.ROUND
                color = withAlpha(Color.parseColor("#8D5F2B"), 0.55f)
                pathEffect = DashPathEffect(floatArrayOf(min(plate.width(), plate.height()) * 0.042f, min(plate.width(), plate.height()) * 0.028f), 0f)
            }
            canvas.drawRoundRect(
                RectF(plate.left + stitchInset, plate.top + stitchInset, plate.right - stitchInset, plate.bottom - stitchInset),
                (radius - stitchInset * 0.7f).coerceAtLeast(6f),
                (radius - stitchInset * 0.7f).coerceAtLeast(6f),
                stitchPaint
            )
        }

        canvas.restore()

        // Re-overlay the 3D golden helm wheel crown on Royal Helm so the wheel sits cleanly ABOVE the green fill on all sizes!
        if (theme == WidgetTheme.ROYAL_HELM) {
            val aspect = fullWidth / fullHeight.coerceAtLeast(1f)
            val frameBmp = WidgetAssetCache.getRoyalWideFrame(context)
            if (frameBmp != null) {
                val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    alpha = (config.surfaceOpacity.coerceIn(0.65f, 1f) * 255).toInt()
                }
                if (aspect in 1.28f..1.92f) {
                    canvas.save()
                    val wheelClip = Path().apply {
                        addCircle(fullWidth * 0.50f, fullHeight * 0.195f, fullHeight * 0.172f, Path.Direction.CW)
                        addRect(fullWidth * 0.25f, 0f, fullWidth * 0.75f, fullHeight * 0.275f, Path.Direction.CW)
                    }
                    canvas.clipPath(wheelClip)
                    canvas.drawBitmap(frameBmp, null, RectF(0f, 0f, fullWidth, fullHeight), bmpPaint)
                    canvas.restore()
                } else {
                    val minDim = min(fullWidth, fullHeight)
                    val crownHeight = if (minDim < 180f) minDim * 0.24f else (minDim * 0.26f).coerceIn(28f, fullHeight * 0.34f)
                    val topBezelY = crownHeight * 0.62f
                    val sidePad = (minDim * 0.05f).coerceIn(5f, 18f)
                    val outerW = fullWidth - sidePad * 2f
                    val outerH = fullHeight - topBezelY - (minDim * 0.04f).coerceIn(4f, 14f)
                    val bezelThick = (min(outerW, outerH) * 0.068f).coerceIn(7f, 20f)
                    val srcCrown = Rect(242, 0, 758, 224)
                    val targetCrownH = (crownHeight * 1.52f).coerceAtMost(fullHeight * 0.40f)
                    val targetCrownW = (targetCrownH * (516f / 224f)).coerceAtMost(outerW * 0.78f)
                    val resolvedH = targetCrownW * (224f / 516f)
                    val topY = (topBezelY - resolvedH * 0.52f).coerceAtLeast(0f)
                    val dstCrown = RectF(
                        fullWidth * 0.5f - targetCrownW * 0.5f,
                        topY,
                        fullWidth * 0.5f + targetCrownW * 0.5f,
                        topY + resolvedH
                    )
                    canvas.save()
                    val crownClip = Path().apply {
                        addRect(dstCrown.left, dstCrown.top, dstCrown.right, topBezelY + bezelThick * 0.55f, Path.Direction.CW)
                        addCircle(dstCrown.centerX(), topBezelY + resolvedH * 0.08f, resolvedH * 0.46f, Path.Direction.CW)
                    }
                    canvas.clipPath(crownClip)
                    canvas.drawBitmap(frameBmp, srcCrown, dstCrown, bmpPaint)
                    canvas.restore()
                }
            }
        }

        return fillRect
    }

    /**
     * Renders huge iconic percentage text ("50%") with Smart Launcher-style dual-clip split contrast:
     * bright crisp contrast ink on the filled side and refined theme ink on the unfilled side!
     */
    fun drawSplitContrastPercentText(
        canvas: Canvas,
        text: String,
        cx: Float,
        baselineY: Float,
        textSize: Float,
        typeface: Typeface,
        plateRect: RectF,
        fillRect: RectF,
        theme: WidgetTheme
    ) {
        val boldTf = Typeface.create(typeface, Typeface.BOLD)

        // 1. Filled side clip -> crisp bright high-contrast ink (glowing white/mint on green fill!)
        canvas.save()
        canvas.clipRect(fillRect)
        val filledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.textSize = textSize
            this.typeface = boldTf
            this.textAlign = Paint.Align.CENTER
            this.letterSpacing = -0.02f
        }
        // Subtle shadow for crisp legibility on bright fill
        val off = (textSize * 0.036f).coerceIn(1.5f, 4.5f)
        filledPaint.color = Color.parseColor("#38003D1F")
        canvas.drawText(text, cx, baselineY + off, filledPaint)
        filledPaint.color = Color.parseColor("#ECFFF5")
        canvas.drawText(text, cx, baselineY, filledPaint)
        canvas.restore()

        // 2. Unfilled side clip -> theme's contrasting primary/silver ink
        val isVertical = plateRect.height() > plateRect.width() * 1.18f
        val unfilledRect = if (isVertical) {
            RectF(plateRect.left, plateRect.top, plateRect.right, fillRect.top)
        } else {
            RectF(fillRect.right, plateRect.top, plateRect.right, plateRect.bottom)
        }
        canvas.save()
        canvas.clipRect(unfilledRect)
        if (theme == WidgetTheme.ROYAL_HELM) {
            drawRoyal3DChocolateText(canvas, text, cx, baselineY, textSize, boldTf, Paint.Align.CENTER, -0.02f)
        } else {
            val unfilledPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.textSize = textSize
                this.typeface = boldTf
                this.textAlign = Paint.Align.CENTER
                this.letterSpacing = -0.02f
            }
            unfilledPaint.color = withAlpha(theme.shadowTint, if (theme.isDark) 0.65f else 0.22f)
            canvas.drawText(text, cx, baselineY + off, unfilledPaint)
            unfilledPaint.color = if (theme.isDark) Color.parseColor("#C7CFD9") else theme.primaryInk
            canvas.drawText(text, cx, baselineY, unfilledPaint)
        }
        canvas.restore()
    }
}
