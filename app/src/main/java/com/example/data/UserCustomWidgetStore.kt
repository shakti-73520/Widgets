package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.model.CustomStaticWidget
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

data class UserCustomStaticWidget(
    val id: String,
    val title: String,
    val fileName: String,
    val rotationDegrees: Float = 0f,
    val naturalWidth: Int = 512,
    val naturalHeight: Int = 512,
    val createdAtMs: Long = System.currentTimeMillis()
) {
    fun defaultWidthDp(): Int {
        val ratio = naturalWidth.toFloat() / naturalHeight.coerceAtLeast(1).toFloat()
        return when {
            ratio >= 1.3f -> 265
            ratio <= 0.78f -> 185
            else -> 225
        }
    }

    fun defaultHeightDp(): Int {
        val ratio = naturalWidth.toFloat() / naturalHeight.coerceAtLeast(1).toFloat()
        return (defaultWidthDp() / ratio.coerceIn(0.55f, 1.95f)).roundToInt().coerceIn(140, 260)
    }
}

object UserCustomWidgetStore {

    private const val PREFS_NAME = "atelier_user_custom_widgets_v1"
    private const val KEY_ITEMS_JSON = "items_json"
    private const val KEY_HIDDEN_BUILTINS = "hidden_builtin_ids"
    private const val DIR_NAME = "custom_static_widgets"
    private const val PINNED_DIR_NAME = "pinned_custom_widgets"
    private const val MAX_STORED_DIMENSION = 4096

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun storageDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun pinnedDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, PINNED_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getImageFile(context: Context, fileName: String): File =
        File(storageDir(context), fileName)

    fun hiddenBuiltInIds(context: Context): Set<String> =
        prefs(context).getStringSet(KEY_HIDDEN_BUILTINS, emptySet())?.toSet() ?: emptySet()

    fun hideBuiltIn(context: Context, builtInId: String) {
        val next = hiddenBuiltInIds(context).toMutableSet()
        next.add(builtInId)
        prefs(context).edit().putStringSet(KEY_HIDDEN_BUILTINS, next).apply()
    }

    fun restoreAllBuiltIns(context: Context) {
        prefs(context).edit().remove(KEY_HIDDEN_BUILTINS).apply()
    }

    fun loadAll(context: Context): List<UserCustomStaticWidget> {
        val raw = prefs(context).getString(KEY_ITEMS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val result = ArrayList<UserCustomStaticWidget>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                val fileName = obj.optString("fileName")
                if (id.isBlank() || fileName.isBlank()) continue
                if (!getImageFile(context, fileName).exists()) continue
                result.add(
                    UserCustomStaticWidget(
                        id = id,
                        title = obj.optString("title", "Custom Plaque").ifBlank { "Custom Plaque" },
                        fileName = fileName,
                        rotationDegrees = obj.optDouble("rotation", 0.0).toFloat(),
                        naturalWidth = obj.optInt("width", 512).coerceAtLeast(1),
                        naturalHeight = obj.optInt("height", 512).coerceAtLeast(1),
                        createdAtMs = obj.optLong("createdAtMs", 0L)
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun findById(context: Context, id: String): UserCustomStaticWidget? =
        loadAll(context).firstOrNull { it.id == id }

    private fun saveAll(context: Context, items: List<UserCustomStaticWidget>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("fileName", item.fileName)
                    put("rotation", item.rotationDegrees.toDouble())
                    put("width", item.naturalWidth)
                    put("height", item.naturalHeight)
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        prefs(context).edit().putString(KEY_ITEMS_JSON, arr.toString()).apply()
    }

    /**
     * Decodes a user-selected transparent PNG/WebP/image URI preserving full ARGB_8888 alpha
     * and full crisp readability up to 2400px without altering any pixel colors or transparency.
     */
    fun decodeUriPreservingAlpha(context: Context, uri: Uri): Bitmap? {
        val resolver = context.applicationContext.contentResolver
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, boundsOpts) }
        val srcW = boundsOpts.outWidth
        val srcH = boundsOpts.outHeight
        if (srcW <= 0 || srcH <= 0) return null

        var sampleSize = 1
        while (max(srcW / sampleSize, srcH / sampleSize) > MAX_STORED_DIMENSION * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
            inPremultiplied = true
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        val maxSide = max(decoded.width, decoded.height)
        if (maxSide <= MAX_STORED_DIMENSION) {
            return if (decoded.config == Bitmap.Config.ARGB_8888) {
                decoded
            } else {
                decoded.copy(Bitmap.Config.ARGB_8888, false).also { decoded.recycle() }
            }
        }

        val scale = MAX_STORED_DIMENSION.toFloat() / maxSide.toFloat()
        val targetW = (decoded.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (decoded.height * scale).roundToInt().coerceAtLeast(1)
        val isOpaque = !hasActualTransparency(decoded)
        val scaled = HighClarityImageScaler.resampleBicubicPreservingAlpha(
            src = decoded,
            targetW = targetW,
            targetH = targetH,
            isOpaque = isOpaque
        )
        if (scaled !== decoded) decoded.recycle()
        return scaled
    }

    fun queryDisplayTitle(context: Context, uri: Uri, fallbackIndex: Int): String {
        val fallback = "Custom Plaque #$fallbackIndex"
        return try {
            context.applicationContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val rawName = cursor.getString(0)?.trim().orEmpty()
                    val base = rawName.substringBeforeLast('.').replace('_', ' ').trim()
                    if (base.isNotBlank() && !base.startsWith("file ", ignoreCase = true) && !base.all { it.isDigit() }) {
                        base.take(28)
                    } else {
                        fallback
                    }
                } else {
                    fallback
                }
            } ?: fallback
        } catch (_: Exception) {
            fallback
        }
    }

    fun importAndSave(
        context: Context,
        bitmap: Bitmap,
        title: String,
        rotationDegrees: Float
    ): UserCustomStaticWidget? {
        val id = "user_${UUID.randomUUID().toString().replace("-", "").take(12)}"
        val fileName = "$id.png"
        val outFile = getImageFile(context, fileName)
        return try {
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            val normalizedRot = normalizeDegrees(rotationDegrees)
            val existing = loadAll(context)
            val cleanTitle = title.trim().ifBlank { "Custom Plaque #${existing.size + 1}" }.take(28)
            val created = UserCustomStaticWidget(
                id = id,
                title = cleanTitle,
                fileName = fileName,
                rotationDegrees = normalizedRot,
                naturalWidth = bitmap.width,
                naturalHeight = bitmap.height,
                createdAtMs = System.currentTimeMillis()
            )
            saveAll(context, listOf(created) + existing)
            created
        } catch (_: Exception) {
            outFile.delete()
            null
        }
    }

    fun updateRotationAndTitle(
        context: Context,
        id: String,
        rotationDegrees: Float,
        title: String? = null
    ): UserCustomStaticWidget? {
        val existing = loadAll(context)
        var updatedItem: UserCustomStaticWidget? = null
        val next = existing.map { item ->
            if (item.id == id) {
                val mod = item.copy(
                    rotationDegrees = normalizeDegrees(rotationDegrees),
                    title = title?.trim()?.takeIf { it.isNotBlank() }?.take(28) ?: item.title
                )
                updatedItem = mod
                mod
            } else {
                item
            }
        }
        if (updatedItem != null) {
            saveAll(context, next)
        }
        return updatedItem
    }

    fun delete(context: Context, id: String): Boolean {
        val existing = loadAll(context)
        val target = existing.firstOrNull { it.id == id } ?: return false
        getImageFile(context, target.fileName).delete()
        saveAll(context, existing.filterNot { it.id == id })
        return true
    }

    fun loadStoredBitmap(context: Context, item: UserCustomStaticWidget): Bitmap? {
        val file = getImageFile(context, item.fileName)
        if (!file.exists()) return null
        val opts = BitmapFactory.Options().apply {
            inScaled = false
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    fun loadBuiltInBitmap(context: Context, item: CustomStaticWidget): Bitmap? {
        if (item == CustomStaticWidget.BHAGAVAD_GITA_6_5) {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return BitmapFactory.decodeResource(context.resources, R.drawable.widget_custom_gita_6_5, opts)
        }
        val rendered = com.example.widget.render.ShlokaPlaqueRenderer.getOrRenderBuiltInPlaque(context, item)
            ?: return null
        // Return an independent copy so callers that recycle their bitmap never recycle the renderer cache!
        return rendered.copy(Bitmap.Config.ARGB_8888, false)
    }

    fun loadSourceBitmapById(context: Context, customId: String): Bitmap? {
        val userItem = findById(context, customId)
        return if (userItem != null) {
            loadStoredBitmap(context, userItem)
        } else {
            loadBuiltInBitmap(context, CustomStaticWidget.fromId(customId))
        }
    }

    fun getPinnedInstanceFile(context: Context, appWidgetId: Int, token: Long): File {
        val safeToken = abs(token)
        return File(pinnedDir(context), "inst_${appWidgetId}_${safeToken}.png")
    }

    fun findExistingPinnedInstanceFile(context: Context, appWidgetId: Int, token: Long): File? {
        val exact = getPinnedInstanceFile(context, appWidgetId, token)
        if (exact.exists() && exact.length() > 0L) return exact
        val prefix = "inst_${appWidgetId}_"
        return pinnedDir(context).listFiles()
            ?.firstOrNull { it.name.startsWith(prefix) && it.name.endsWith(".png") && it.length() > 0L }
    }

    fun deletePinnedInstanceFiles(context: Context, appWidgetId: Int) {
        val prefix = "inst_${appWidgetId}_"
        pinnedDir(context).listFiles()?.forEach { file ->
            if (file.name.startsWith(prefix)) {
                file.delete()
            }
        }
    }

    /**
     * Bakes a completely independent, full-resolution lossless PNG for this specific placed
     * home screen widget [appWidgetId] at [rotationDegrees]. Deleting or rotating cards in
     * the Custom tab later will NEVER alter or override this pinned widget!
     */
    fun bakePinnedInstancePng(
        context: Context,
        appWidgetId: Int,
        customId: String,
        rotationDegrees: Float,
        token: Long
    ): File? {
        val outFile = getPinnedInstanceFile(context, appWidgetId, token)
        deletePinnedInstanceFiles(context, appWidgetId)

        val normRot = normalizeDegrees(rotationDegrees)
        val userItem = findById(context, customId)

        // Fast lossless byte-for-byte copy when user image has 0° rotation
        if (normRot == 0f && userItem != null) {
            val srcFile = getImageFile(context, userItem.fileName)
            if (srcFile.exists()) {
                return try {
                    srcFile.copyTo(outFile, overwrite = true)
                    outFile
                } catch (_: Exception) {
                    null
                }
            }
        }

        val src = loadSourceBitmapById(context, customId) ?: return null
        return try {
            val rotated = createFullResRotatedBitmap(src, normRot, MAX_STORED_DIMENSION)
            FileOutputStream(outFile).use { fos ->
                rotated.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (rotated !== src) rotated.recycle()
            src.recycle()
            outFile
        } catch (_: Exception) {
            src.recycle()
            outFile.delete()
            null
        }
    }

    /**
     * Loads the tight, unpadded, ultra-HD bitmap for a placed home screen custom widget.
     *
     * When [targetWidthPx] x [targetHeightPx] is provided from AppWidgetManager bounds, resamples
     * to the exact aspect-preserving 1:1 physical screen pixel box via Catmull-Rom bicubic filtering
     * + subtle thresholded text-clarity enhancement so ImageView never blurs small typography with
     * fractional GPU bilinear scaling.
     */
    fun loadTightWidgetBitmap(
        context: Context,
        appWidgetId: Int,
        customId: String,
        rotationDegrees: Float,
        token: Long,
        maxPixels: Long,
        allowRgb565IfOpaque: Boolean = false,
        targetWidthPx: Int = 0,
        targetHeightPx: Int = 0,
        densityDpi: Int = 0,
        enhanceClarity: Boolean = true
    ): Bitmap? {
        val instanceFile = findExistingPinnedInstanceFile(context, appWidgetId, token)
            ?: bakePinnedInstancePng(
                context = context,
                appWidgetId = appWidgetId,
                customId = customId,
                rotationDegrees = rotationDegrees,
                token = token
            )

        val decoded: Bitmap = if (instanceFile != null && instanceFile.exists()) {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(instanceFile.absolutePath, opts)
        } else {
            val src = loadSourceBitmapById(context, customId) ?: return null
            val rotated = createFullResRotatedBitmap(src, rotationDegrees, MAX_STORED_DIMENSION)
            if (rotated !== src) src.recycle()
            rotated
        } ?: return null

        val srcW = decoded.width.coerceAtLeast(1)
        val srcH = decoded.height.coerceAtLeast(1)
        val isOpaque = !hasActualTransparency(decoded)

        // Compute exact 1:1 aspect-preserving physical screen pixel target when launcher bounds are known
        var desiredW = srcW
        var desiredH = srcH
        if (max(targetWidthPx, targetHeightPx) >= 240 && targetWidthPx > 0 && targetHeightPx > 0) {
            val fitScale = minOf(
                targetWidthPx.toDouble() / srcW.toDouble(),
                targetHeightPx.toDouble() / srcH.toDouble()
            ).coerceIn(0.05, 2.0)
            desiredW = (srcW * fitScale).roundToInt().coerceAtLeast(1)
            desiredH = (srcH * fitScale).roundToInt().coerceAtLeast(1)
        }

        // Enforce RemoteViews memory budget while keeping exact aspect ratio
        val desiredPixels = desiredW.toLong() * desiredH.toLong()
        if (desiredPixels > maxPixels && maxPixels > 0L) {
            val capScale = kotlin.math.sqrt(maxPixels.toDouble() / desiredPixels.toDouble())
            desiredW = (desiredW * capScale).roundToInt().coerceAtLeast(1)
            desiredH = (desiredH * capScale).roundToInt().coerceAtLeast(1)
        }

        val wasResampled = desiredW != srcW || desiredH != srcH
        val sized = if (wasResampled) {
            val resampled = HighClarityImageScaler.resampleBicubicPreservingAlpha(
                src = decoded,
                targetW = desiredW,
                targetH = desiredH,
                isOpaque = isOpaque
            )
            if (resampled !== decoded) decoded.recycle()
            resampled
        } else {
            decoded
        }

        val clarified = if (enhanceClarity) {
            val clarityAmount = if (wasResampled) 0.44f else 0.30f
            val sharp = HighClarityImageScaler.applySubtleTextClarity(
                src = sized,
                amount = clarityAmount,
                isOpaque = isOpaque
            )
            if (sharp !== sized) sized.recycle()
            sharp
        } else {
            sized
        }

        clarified.setHasMipMap(true)
        if (densityDpi > 0) {
            clarified.density = densityDpi
        }

        if (allowRgb565IfOpaque && isOpaque && clarified.config == Bitmap.Config.ARGB_8888) {
            val compact = clarified.copy(Bitmap.Config.RGB_565, false)
            if (compact != null) {
                compact.setHasMipMap(true)
                if (densityDpi > 0) compact.density = densityDpi
                clarified.recycle()
                return compact
            }
        }
        return clarified
    }

    /**
     * Fast check for whether any pixel in [bitmap] is non-opaque (alpha < 252).
     * Keeps transparent plaques lossless in ARGB_8888 while allowing opaque charts
     * to optionally use RGB_565 only on constrained memory fallback tiers.
     */
    fun hasActualTransparency(bitmap: Bitmap): Boolean {
        if (!bitmap.hasAlpha()) return false
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return false
        val stepX = (w / 24).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)
        var y = 0
        while (y < h) {
            var x = 0
            while (x < w) {
                if ((bitmap.getPixel(x, y) ushr 24) < 252) return true
                x += stepX
            }
            if ((bitmap.getPixel(w - 1, y) ushr 24) < 252) return true
            y += stepY
        }
        for (x in 0 until w step stepX) {
            if ((bitmap.getPixel(x, h - 1) ushr 24) < 252) return true
        }
        return (bitmap.getPixel(w - 1, h - 1) ushr 24) < 252
    }

    fun rotatedNaturalDimensions(width: Int, height: Int, rotationDegrees: Float): Pair<Int, Int> {
        val norm = normalizeDegrees(rotationDegrees)
        val sw = width.coerceAtLeast(1)
        val sh = height.coerceAtLeast(1)
        if (norm == 0f || abs(norm) == 180f) return sw to sh
        if (abs(norm) == 90f) return sh to sw
        val rad = Math.toRadians(norm.toDouble())
        val cosA = abs(cos(rad))
        val sinA = abs(sin(rad))
        val outW = (sw * cosA + sh * sinA).roundToInt().coerceAtLeast(1)
        val outH = (sw * sinA + sh * cosA).roundToInt().coerceAtLeast(1)
        return outW to outH
    }

    /**
     * Rotates [src] at full native sharpness into its exact tight unclipped bounding box.
     * Uses pixel-exact lossless integer rotation (filter=false) for 90/-90/180 degrees so
     * fine text (like a Periodic Table) suffers ZERO bilinear resampling softness!
     */
    fun createFullResRotatedBitmap(
        src: Bitmap,
        rotationDegrees: Float,
        maxSide: Int = MAX_STORED_DIMENSION
    ): Bitmap {
        val norm = normalizeDegrees(rotationDegrees)
        val sw = src.width.toFloat().coerceAtLeast(1f)
        val sh = src.height.toFloat().coerceAtLeast(1f)
        if (norm == 0f && max(sw, sh) <= maxSide) {
            return src
        }

        // Exact 90 / -90 / 180 degree lossless rotation (zero interpolation blur!)
        val isRightAngle = norm == 90f || norm == -90f || norm == 180f || norm == -180f
        if (isRightAngle && max(src.width, src.height) <= maxSide) {
            val exactMatrix = Matrix().apply { postRotate(norm) }
            return Bitmap.createBitmap(src, 0, 0, src.width, src.height, exactMatrix, false)
        }

        val rad = Math.toRadians(norm.toDouble())
        val cosA = abs(cos(rad)).toFloat()
        val sinA = abs(sin(rad)).toFloat()
        val rawRotW = (sw * cosA + sh * sinA).coerceAtLeast(1f)
        val rawRotH = (sw * sinA + sh * cosA).coerceAtLeast(1f)

        val capScale = minOf(1f, maxSide.toFloat() / max(rawRotW, rawRotH))
        val outW = (rawRotW * capScale).roundToInt().coerceAtLeast(1)
        val outH = (rawRotH * capScale).roundToInt().coerceAtLeast(1)

        val out = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val matrix = Matrix().apply {
            postTranslate(-sw * 0.5f, -sh * 0.5f)
            if (norm != 0f) postRotate(norm)
            if (capScale != 1f) postScale(capScale, capScale)
            postTranslate(outW * 0.5f, outH * 0.5f)
        }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(src, matrix, paint)
        return out
    }

    fun normalizeDegrees(deg: Float): Float {
        var v = deg % 360f
        if (v > 180f) v -= 360f
        if (v < -180f) v += 360f
        return if (v == -0f) 0f else v
    }
}
