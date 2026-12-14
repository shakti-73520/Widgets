package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs

data class InstalledIconPack(
    val packageName: String,
    val label: String
)

data class ParsedIconPack(
    val packageName: String,
    val componentToDrawable: Map<String, String>,
    val packageToDrawable: Map<String, String>,
    val allDrawableNames: List<String>,
    val iconBacks: List<String>,
    val iconMask: String?,
    val iconUpon: String?,
    val scale: Float
)

/**
 * Full Android Icon Pack parser (appfilter.xml + iconback/iconmask/iconupon) and per-app manual
 * custom icon override store.
 *
 * Lets users apply the exact same Icon Pack installed for Smart Launcher 6 AND manually override
 * individual app icons with custom transparent PNGs or specific icons from any installed Icon Pack.
 */
object IconPackManager {

    private const val PREFS_NAME = "atelier_icon_pack_prefs_v1"
    private const val KEY_ACTIVE_PACK = "active_icon_pack_pkg"
    private const val PREFIX_PACK_OVERRIDE = "override_pack_"
    private const val CUSTOM_ICONS_DIR = "custom_app_icons"

    private val ICON_PACK_ACTIONS = listOf(
        "org.adw.launcher.THEMES",
        "org.adw.launcher.icons.ACTION_PICK_ICON",
        "com.novalauncher.THEME",
        "com.teslacoilsw.launcher.THEME",
        "com.gau.go.launcherex.theme",
        "com.anddoes.launcher.THEME",
        "ginlemon.smartlauncher.THEMES",
        "com.fede.launcher.THEME_ICONPACK",
        "com.dlto.atom.launcher.THEME"
    )

    private val parsedPackCache = HashMap<String, ParsedIconPack>()
    private val resolvedBitmapCache = LruCache<String, Bitmap>(80)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun customIconDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, CUSTOM_ICONS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun customPngFile(context: Context, packageName: String): File {
        val safeName = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(customIconDir(context), "$safeName.png")
    }

    fun getActiveIconPackPackage(context: Context): String? =
        prefs(context).getString(KEY_ACTIVE_PACK, null)?.takeIf { it.isNotBlank() }

    fun setActiveIconPackPackage(context: Context, packageName: String?) {
        prefs(context).edit().apply {
            if (packageName.isNullOrBlank()) remove(KEY_ACTIVE_PACK)
            else putString(KEY_ACTIVE_PACK, packageName)
        }.apply()
        clearCaches()
    }

    fun clearCaches() {
        resolvedBitmapCache.evictAll()
    }

    fun hasCustomOverride(context: Context, packageName: String): Boolean {
        if (customPngFile(context, packageName).exists()) return true
        return !prefs(context).getString(PREFIX_PACK_OVERRIDE + packageName, null).isNullOrBlank()
    }

    fun getCustomOverrideLabel(context: Context, packageName: String): String? {
        if (customPngFile(context, packageName).exists()) return "Custom Image"
        val raw = prefs(context).getString(PREFIX_PACK_OVERRIDE + packageName, null)
        if (!raw.isNullOrBlank() && raw.contains('|')) {
            return "Pack Icon"
        }
        return null
    }

    fun saveCustomImageOverride(context: Context, packageName: String, bitmap: Bitmap): Boolean {
        return try {
            val maxSide = 256
            val scaled = if (bitmap.width > maxSide || bitmap.height > maxSide) {
                val scale = maxSide.toFloat() / maxOf(bitmap.width, bitmap.height).toFloat()
                val tw = (bitmap.width * scale).toInt().coerceAtLeast(1)
                val th = (bitmap.height * scale).toInt().coerceAtLeast(1)
                HighClarityImageScaler.resampleBicubicPreservingAlpha(bitmap, tw, th, isOpaque = false)
            } else {
                bitmap
            }
            val file = customPngFile(context, packageName)
            FileOutputStream(file).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (scaled !== bitmap) scaled.recycle()
            prefs(context).edit().remove(PREFIX_PACK_OVERRIDE + packageName).apply()
            clearCaches()
            true
        } catch (_: Exception) {
            false
        }
    }

    fun saveIconPackDrawableOverride(
        context: Context,
        packageName: String,
        iconPackPkg: String,
        drawableName: String
    ) {
        customPngFile(context, packageName).delete()
        prefs(context).edit()
            .putString(PREFIX_PACK_OVERRIDE + packageName, "$iconPackPkg|$drawableName")
            .apply()
        clearCaches()
    }

    fun clearOverride(context: Context, packageName: String) {
        customPngFile(context, packageName).delete()
        prefs(context).edit().remove(PREFIX_PACK_OVERRIDE + packageName).apply()
        clearCaches()
    }

    /**
     * Discovers all installed third-party Android Icon Packs compatible with Smart Launcher / ADW / Nova.
     */
    fun discoverInstalledIconPacks(context: Context): List<InstalledIconPack> {
        val pm = context.packageManager
        val discovered = LinkedHashMap<String, String>()

        ICON_PACK_ACTIONS.forEach { action ->
            val intent = Intent(action)
            val resolved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(intent, 0)
                }
            } catch (_: Exception) {
                emptyList()
            }
            resolved.forEach { info ->
                val pkg = info.activityInfo?.packageName ?: return@forEach
                if (pkg == context.packageName || pkg == com.example.iconpackexport.IconPackApkBuilder.EXPORTED_PACK_PACKAGE) return@forEach
                if (!discovered.containsKey(pkg)) {
                    val label = info.loadLabel(pm)?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        ?: pkg.substringAfterLast('.')
                    discovered[pkg] = label
                }
            }
        }
        return discovered.entries
            .map { InstalledIconPack(packageName = it.key, label = it.value) }
            .sortedBy { it.label.lowercase() }
    }

    fun getParsedIconPack(context: Context, iconPackPkg: String): ParsedIconPack? {
        parsedPackCache[iconPackPkg]?.let { return it }
        val pm = context.packageManager
        val packRes = try {
            pm.getResourcesForApplication(iconPackPkg)
        } catch (_: Exception) {
            return null
        }

        val componentMap = HashMap<String, String>(512)
        val packageMap = HashMap<String, String>(512)
        val drawableSet = LinkedHashSet<String>(512)
        val iconBacks = ArrayList<String>()
        var iconMask: String? = null
        var iconUpon: String? = null
        var scale = 1.0f

        fun parseFromPullParser(parser: XmlPullParser) {
            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                if (eventType == XmlPullParser.START_TAG) {
                    when (parser.name.lowercase()) {
                        "item" -> {
                            val component = parser.getAttributeValue(null, "component")?.trim()
                            val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                            if (!component.isNullOrBlank() && !drawable.isNullOrBlank()) {
                                componentMap[component] = drawable
                                componentMap[component.lowercase()] = drawable
                                drawableSet.add(drawable)
                                // Extract package name from ComponentInfo{pkg/activity}
                                val inside = component.substringAfter("ComponentInfo{", "").substringBefore("}", "")
                                val pkg = inside.substringBefore('/').trim()
                                if (pkg.isNotBlank()) {
                                    if (!packageMap.containsKey(pkg)) {
                                        packageMap[pkg] = drawable
                                    }
                                    val lowerPkg = pkg.lowercase()
                                    if (!packageMap.containsKey(lowerPkg)) {
                                        packageMap[lowerPkg] = drawable
                                    }
                                }
                            }
                        }
                        "iconback" -> {
                            for (i in 0 until parser.attributeCount) {
                                val v = parser.getAttributeValue(i)
                                if (!v.isNullOrBlank()) iconBacks.add(v)
                            }
                        }
                        "iconmask" -> {
                            if (parser.attributeCount > 0) iconMask = parser.getAttributeValue(0)
                        }
                        "iconupon" -> {
                            if (parser.attributeCount > 0) iconUpon = parser.getAttributeValue(0)
                        }
                        "scale" -> {
                            val factor = parser.getAttributeValue(null, "factor")?.toFloatOrNull()
                            if (factor != null && factor in 0.3f..1.4f) scale = factor
                        }
                    }
                }
                eventType = parser.next()
            }
        }

        var parsed = false
        // 1. Try res/xml/appfilter.xml
        val xmlResId = packRes.getIdentifier("appfilter", "xml", iconPackPkg)
        if (xmlResId != 0) {
            try {
                val parser = packRes.getXml(xmlResId)
                parseFromPullParser(parser)
                parsed = componentMap.isNotEmpty() || packageMap.isNotEmpty()
            } catch (_: Exception) {
                // Fall back to assets / raw
            }
        }

        // 2. Try assets/appfilter.xml
        if (!parsed) {
            try {
                packRes.assets.open("appfilter.xml").use { stream ->
                    val factory = XmlPullParserFactory.newInstance()
                    val parser = factory.newPullParser()
                    parser.setInput(stream, "UTF-8")
                    parseFromPullParser(parser)
                    parsed = componentMap.isNotEmpty() || packageMap.isNotEmpty()
                }
            } catch (_: Exception) {
                // Fall back to res/raw
            }
        }

        // 3. Try res/raw/appfilter.xml (used by several icon pack dashboards)
        if (!parsed) {
            val rawResId = packRes.getIdentifier("appfilter", "raw", iconPackPkg)
            if (rawResId != 0) {
                try {
                    packRes.openRawResource(rawResId).use { stream ->
                        val factory = XmlPullParserFactory.newInstance()
                        val parser = factory.newPullParser()
                        parser.setInput(stream, "UTF-8")
                        parseFromPullParser(parser)
                    }
                } catch (_: Exception) {
                    // Pack may not ship standard appfilter
                }
            }
        }

        val result = ParsedIconPack(
            packageName = iconPackPkg,
            componentToDrawable = componentMap,
            packageToDrawable = packageMap,
            allDrawableNames = drawableSet.toList(),
            iconBacks = iconBacks,
            iconMask = iconMask,
            iconUpon = iconUpon,
            scale = scale
        )
        parsedPackCache[iconPackPkg] = result
        return result
    }

    /**
     * Resolves the crispest icon bitmap for [packageName] following priority:
     * 1. User's Standalone Atelier Icon Pack (copied PNGs that survive uninstalling third-party packs!)
     * 2. User's manual custom transparent PNG override
     * 3. User's manual icon-pack drawable override for this app
     * 4. Active installed Icon Pack (exact ComponentInfo match -> package match -> pack iconback/mask)
     * 5. System installed app icon fallback
     */
    fun resolveAppIconBitmap(
        context: Context,
        packageName: String,
        sizePx: Int = 144
    ): Bitmap {
        val activePack = getActiveIconPackPackage(context).orEmpty()
        val cacheKey = "$packageName|$activePack|$sizePx"
        resolvedBitmapCache.get(cacheKey)?.takeIf { !it.isRecycled }?.let { return it }

        val resolved: Bitmap? =
            StandaloneIconPackStore.loadIconBitmap(context, packageName, sizePx)
                ?: loadCustomPngOverride(context, packageName, sizePx)
                ?: loadManualPackDrawableOverride(context, packageName, sizePx)
                ?: loadFromActiveIconPack(context, packageName, activePack, sizePx)
                ?: loadSystemAppIcon(context, packageName, sizePx)

        val finalBmp = resolved ?: Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        finalBmp.setHasMipMap(true)
        resolvedBitmapCache.put(cacheKey, finalBmp)
        return finalBmp
    }

    fun loadIconPackDrawableBitmap(
        context: Context,
        iconPackPkg: String,
        drawableName: String,
        sizePx: Int = 128
    ): Bitmap? {
        return try {
            val packRes = context.packageManager.getResourcesForApplication(iconPackPkg)
            val drawable = loadDrawableByName(packRes, iconPackPkg, drawableName) ?: return null
            drawableToBitmap(drawable, sizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun loadCustomPngOverride(context: Context, packageName: String, sizePx: Int): Bitmap? {
        val file = customPngFile(context, packageName)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            if (raw.width == sizePx && raw.height == sizePx) {
                raw
            } else {
                fitIntoSquareTransparent(raw, sizePx).also { raw.recycle() }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun loadManualPackDrawableOverride(context: Context, packageName: String, sizePx: Int): Bitmap? {
        val spec = prefs(context).getString(PREFIX_PACK_OVERRIDE + packageName, null) ?: return null
        val sep = spec.indexOf('|')
        if (sep <= 0) return null
        val packPkg = spec.substring(0, sep)
        val drawableName = spec.substring(sep + 1)
        return loadIconPackDrawableBitmap(context, packPkg, drawableName, sizePx)
    }

    /**
     * Finds the exact drawable name inside [parsed] for [packageName], checking both the primary
     * launch activity and all declared launcher activities plus case-insensitive package fallback.
     */
    fun findMatchingDrawableName(
        context: Context,
        packageName: String,
        parsed: ParsedIconPack
    ): String? {
        val pm = context.packageManager
        val launchComp = try {
            pm.getLaunchIntentForPackage(packageName)?.component
        } catch (_: Exception) {
            null
        }
        if (launchComp != null) {
            val exactKey = "ComponentInfo{${launchComp.packageName}/${launchComp.className}}"
            parsed.componentToDrawable[exactKey]?.let { return it }
            parsed.componentToDrawable[exactKey.lowercase()]?.let { return it }
        }
        return parsed.packageToDrawable[packageName]
            ?: parsed.packageToDrawable[packageName.lowercase()]
    }

    /**
     * Counts how many of [packageNames] have a native themed icon drawable inside [iconPackPkg].
     */
    fun countNativeMatchesInPack(
        context: Context,
        iconPackPkg: String,
        packageNames: List<String>
    ): Int {
        val parsed = getParsedIconPack(context, iconPackPkg) ?: return 0
        val packRes = try {
            context.packageManager.getResourcesForApplication(iconPackPkg)
        } catch (_: Exception) {
            return 0
        }
        var count = 0
        packageNames.forEach { pkg ->
            val drawableName = findMatchingDrawableName(context, pkg, parsed)
            if (!drawableName.isNullOrBlank()) {
                val resId = packRes.getIdentifier(drawableName, "drawable", iconPackPkg)
                    .takeIf { it != 0 }
                    ?: packRes.getIdentifier(drawableName, "mipmap", iconPackPkg)
                if (resId != 0) count++
            }
        }
        return count
    }

    /**
     * Resolves [packageName]'s icon from a specific installed third-party Icon Pack so
     * [StandaloneIconPackStore] can copy a crisp standalone PNG into internal storage.
     */
    fun resolveBitmapFromSpecificPack(
        context: Context,
        packageName: String,
        iconPackPkg: String,
        sizePx: Int = 256,
        includeMaskedUnthemed: Boolean = true
    ): Bitmap? {
        if (iconPackPkg.isBlank()) return null
        val parsed = getParsedIconPack(context, iconPackPkg) ?: return null
        val pm = context.packageManager
        val packRes = try {
            pm.getResourcesForApplication(iconPackPkg)
        } catch (_: Exception) {
            return null
        }

        val drawableName = findMatchingDrawableName(context, packageName, parsed)
        if (!drawableName.isNullOrBlank()) {
            val d = loadDrawableByName(packRes, iconPackPkg, drawableName)
            if (d != null) return drawableToBitmap(d, sizePx)
        }

        // If unthemed in this pack, optionally apply pack's iconback / iconmask / iconupon styling
        if (includeMaskedUnthemed && (parsed.iconBacks.isNotEmpty() || parsed.iconMask != null || parsed.iconUpon != null)) {
            val baseIcon = loadSystemAppIcon(context, packageName, sizePx) ?: return null
            return applyIconPackMask(packRes, iconPackPkg, parsed, packageName, baseIcon, sizePx)
        }

        return null
    }

    private fun loadFromActiveIconPack(
        context: Context,
        packageName: String,
        activePackPkg: String,
        sizePx: Int
    ): Bitmap? = resolveBitmapFromSpecificPack(
        context = context,
        packageName = packageName,
        iconPackPkg = activePackPkg,
        sizePx = sizePx,
        includeMaskedUnthemed = true
    )

    private fun applyIconPackMask(
        packRes: Resources,
        iconPackPkg: String,
        pack: ParsedIconPack,
        appPkg: String,
        baseIcon: Bitmap,
        sizePx: Int
    ): Bitmap {
        val result = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // 1. Background plate (iconback)
        if (pack.iconBacks.isNotEmpty()) {
            val idx = abs(appPkg.hashCode()) % pack.iconBacks.size
            loadDrawableByName(packRes, iconPackPkg, pack.iconBacks[idx])?.let { back ->
                back.setBounds(0, 0, sizePx, sizePx)
                back.draw(canvas)
            }
        }

        // 2. Scaled app icon
        val scaledSize = (sizePx * pack.scale.coerceIn(0.55f, 1.0f)).toInt().coerceAtLeast(16)
        val offset = (sizePx - scaledSize) / 2
        val iconLayer = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val iconCanvas = Canvas(iconLayer)
        iconCanvas.drawBitmap(
            baseIcon,
            null,
            Rect(offset, offset, offset + scaledSize, offset + scaledSize),
            paint
        )

        // 3. Optional mask
        pack.iconMask?.let { maskName ->
            loadDrawableByName(packRes, iconPackPkg, maskName)?.let { maskDrawable ->
                val maskBmp = drawableToBitmap(maskDrawable, sizePx)
                val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
                }
                iconCanvas.drawBitmap(maskBmp, 0f, 0f, maskPaint)
                maskBmp.recycle()
            }
        }
        canvas.drawBitmap(iconLayer, 0f, 0f, paint)
        iconLayer.recycle()

        // 4. Optional foreground sheen/overlay (iconupon)
        pack.iconUpon?.let { uponName ->
            loadDrawableByName(packRes, iconPackPkg, uponName)?.let { upon ->
                upon.setBounds(0, 0, sizePx, sizePx)
                upon.draw(canvas)
            }
        }

        return result
    }

    private fun loadDrawableByName(res: Resources, packPkg: String, name: String): Drawable? {
        val resId = res.getIdentifier(name, "drawable", packPkg)
            .takeIf { it != 0 }
            ?: res.getIdentifier(name, "mipmap", packPkg)
        if (resId == 0) return null
        return try {
            res.getDrawable(resId, null)
        } catch (_: Exception) {
            null
        }
    }

    fun loadSystemAppIcon(context: Context, packageName: String, sizePx: Int): Bitmap? {
        return com.example.iconpackexport.IconPackApkBuilder.renderNonAdaptiveSystemIcon(
            context = context,
            packageName = packageName,
            sizePx = sizePx
        )
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) {
                return src.copy(Bitmap.Config.ARGB_8888, false)
            }
            return fitIntoSquareTransparent(src, sizePx)
        }
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(canvas)
        return out
    }

    fun fitIntoSquareTransparent(src: Bitmap, sizePx: Int): Bitmap {
        val scale = minOf(sizePx.toFloat() / src.width.coerceAtLeast(1), sizePx.toFloat() / src.height.coerceAtLeast(1))
        val tw = (src.width * scale).toInt().coerceAtLeast(1)
        val th = (src.height * scale).toInt().coerceAtLeast(1)
        val resampled = HighClarityImageScaler.resampleBicubicPreservingAlpha(
            src = src,
            targetW = tw,
            targetH = th,
            isOpaque = false
        )
        if (tw == sizePx && th == sizePx) return resampled
        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val left = (sizePx - tw) / 2f
        val top = (sizePx - th) / 2f
        canvas.drawBitmap(resampled, left, top, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
        if (resampled !== src) resampled.recycle()
        return out
    }
}
