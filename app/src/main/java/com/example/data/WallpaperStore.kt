package com.example.data

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

data class WallpaperItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val isBuiltIn: Boolean,
    val assetPath: String? = null,
    val fileName: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val addedAtMs: Long = 0L
) {
    val suggestedSafFileName: String
        get() {
            val slug = title.lowercase()
                .replace(Regex("[^a-z0-9]+"), "_")
                .trim('_')
                .ifBlank { "atelier_wallpaper" }
            val ext = if ((assetPath ?: fileName).orEmpty().endsWith(".jpg", ignoreCase = true) ||
                (assetPath ?: fileName).orEmpty().endsWith(".jpeg", ignoreCase = true)
            ) "jpg" else "png"
            return "${slug}.$ext"
        }

    val suggestedMimeType: String
        get() = if (suggestedSafFileName.endsWith(".jpg")) "image/jpeg" else "image/png"
}

enum class WallpaperRouteKind {
    SMART_LAUNCHER_DIRECT,
    SYSTEM_CROP_AND_SET,
    APP_CHOOSER
}

data class WallpaperApplyRoute(
    val id: String,
    val label: String,
    val subtitle: String,
    val kind: WallpaperRouteKind,
    val targetPackage: String? = null,
    val targetActivity: String? = null,
    val intentAction: String? = null,
    val isSmartLauncher: Boolean = false
)

data class WallpaperOperationResult(
    val success: Boolean,
    val count: Int = 0,
    val message: String
)

/**
 * Manages built-in Atelier Wallpapers, user-imported Gallery wallpapers, SAF saving to device,
 * portable `.zip` backup/restore, and direct Smart Launcher 6 / Android Wallpaper apply routing.
 */
object WallpaperStore {

    private const val CUSTOM_DIR_NAME = "custom_wallpapers"
    private const val SHARE_DIR_NAME = "wallpapers_share"
    private const val MANIFEST_FILE_NAME = "wallpapers_manifest.json"
    private const val MAX_CUSTOM_IMPORT_SIDE = 3200

    private val SMART_LAUNCHER_PACKAGES = setOf(
        "ginlemon.flowerfree",
        "ginlemon.flowerpro"
    )

    val BUILT_IN_WALLPAPERS: List<WallpaperItem> = listOf(
        WallpaperItem(
            id = "builtin_royal_parchment_dock",
            title = "Royal Parchment Dock",
            subtitle = "Indigo dusk grain with navy & brass stitched dock plaque",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_royal_parchment_dock.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_cobalt_sky_dock",
            title = "Cobalt Sky Dock",
            subtitle = "Luminous sky parchment with cobalt & gold dock plaque",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_cobalt_sky_dock.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_scholar_celestial",
            title = "Scholar Celestial",
            subtitle = "Golden mandala sunbeams, science motifs & royal stitched dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_scholar_celestial.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_emerald_botanical",
            title = "Emerald Botanical",
            subtitle = "Vintage teal parchment leaves & sculpted emerald arch dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_emerald_botanical.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_pastel_cloud_dream",
            title = "Pastel Cloud Dream",
            subtitle = "Soft dreamy clouds, golden stars & pastel dock frame",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_pastel_cloud_dream.jpg",
            width = 765,
            height = 1360
        ),
        WallpaperItem(
            id = "builtin_cloud_plush_world",
            title = "Cloud Plush Horizon",
            subtitle = "Pastel cotton-candy sky & stitched lavender plush 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_cloud_plush.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_retro_cartridge_world",
            title = "Retro Cartridge Twilight",
            subtitle = "16-bit dithered twilight sky & olive LCD handheld 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_retro_cartridge.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_vedic_brass_world",
            title = "Vedic Temple Dawn",
            subtitle = "Lotus sandstone parchment & carved teak-brass 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_vedic_brass.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_kyoto_matcha_world",
            title = "Kyoto Matcha Mist",
            subtitle = "Handmade washi & matcha mist with brushed bamboo 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_kyoto_matcha.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_tactile_titanium_world",
            title = "Tactile Titanium Desk",
            subtitle = "Radial-brushed gunmetal titanium & knurled amber 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_tactile_mechanical.webp",
            width = 1600,
            height = 2556
        ),
        WallpaperItem(
            id = "builtin_liquid_crystal_world",
            title = "Liquid Aurora Crystal",
            subtitle = "Sapphire aurora sky & beveled refractive glass 2-row icon dock",
            isBuiltIn = true,
            assetPath = "wallpapers/wp_liquid_glass.webp",
            width = 1600,
            height = 2556
        )
    )

    private fun customDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, CUSTOM_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, SHARE_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun manifestFile(context: Context): File =
        File(customDir(context), MANIFEST_FILE_NAME)

    fun loadCustomWallpapers(context: Context): List<WallpaperItem> {
        val file = manifestFile(context)
        if (!file.exists()) return emptyList()
        return try {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("wallpapers") ?: return emptyList()
            val dir = customDir(context)
            val result = ArrayList<WallpaperItem>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
                val fileName = obj.optString("fileName").takeIf { it.isNotBlank() } ?: continue
                if (!File(dir, fileName).exists()) continue
                result.add(
                    WallpaperItem(
                        id = id,
                        title = obj.optString("title").ifBlank { "Custom Wallpaper" },
                        subtitle = obj.optString("subtitle").ifBlank { "Imported from Gallery" },
                        isBuiltIn = false,
                        fileName = fileName,
                        width = obj.optInt("width", 0),
                        height = obj.optInt("height", 0),
                        addedAtMs = obj.optLong("addedAtMs", 0L)
                    )
                )
            }
            result.sortedByDescending { it.addedAtMs }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadAllWallpapers(context: Context): List<WallpaperItem> =
        loadCustomWallpapers(context) + BUILT_IN_WALLPAPERS

    private fun saveCustomManifest(context: Context, items: List<WallpaperItem>) {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("subtitle", item.subtitle)
                    put("fileName", item.fileName ?: "")
                    put("width", item.width)
                    put("height", item.height)
                    put("addedAtMs", item.addedAtMs)
                }
            )
        }
        val root = JSONObject().apply {
            put("version", 1)
            put("exportedAtMs", System.currentTimeMillis())
            put("wallpapers", arr)
        }
        val target = manifestFile(context)
        val tmp = File(target.parentFile, "$MANIFEST_FILE_NAME.tmp")
        tmp.writeText(root.toString(2))
        if (target.exists()) target.delete()
        tmp.renameTo(target)
    }

    fun loadPreviewBitmap(
        context: Context,
        item: WallpaperItem,
        maxSidePx: Int = 540
    ): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            if (item.isBuiltIn && item.assetPath != null) {
                context.assets.open(item.assetPath).use { BitmapFactory.decodeStream(it, null, bounds) }
            } else if (item.fileName != null) {
                val f = File(customDir(context), item.fileName)
                if (!f.exists()) return null
                BitmapFactory.decodeFile(f.absolutePath, bounds)
            } else {
                return null
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while ((longest / sample) > maxSidePx * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = if (item.isBuiltIn && item.assetPath != null) {
                context.assets.open(item.assetPath).use { BitmapFactory.decodeStream(it, null, decodeOpts) }
            } else {
                val f = File(customDir(context), item.fileName!!)
                BitmapFactory.decodeFile(f.absolutePath, decodeOpts)
            } ?: return null

            val curLong = max(decoded.width, decoded.height)
            if (curLong > maxSidePx) {
                val scale = maxSidePx.toFloat() / curLong.toFloat()
                val nw = (decoded.width * scale).roundToInt().coerceAtLeast(1)
                val nh = (decoded.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(decoded, nw, nh, true)
                if (scaled !== decoded) decoded.recycle()
                scaled
            } else {
                decoded
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Imports a user-picked Gallery image (via zero-permission Photo Picker) into app-private
     * storage so it survives even if deleted from Gallery and can be backed up in `.zip`.
     */
    fun importFromGalleryUri(
        context: Context,
        sourceUri: Uri,
        title: String? = null
    ): WallpaperItem? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sample = 1
            val longest = max(bounds.outWidth, bounds.outHeight)
            while ((longest / sample) > MAX_CUSTOM_IMPORT_SIDE * 2) {
                sample *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sample
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBmp = context.contentResolver.openInputStream(sourceUri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val finalBmp = if (max(rawBmp.width, rawBmp.height) > MAX_CUSTOM_IMPORT_SIDE) {
                val scale = MAX_CUSTOM_IMPORT_SIDE.toFloat() / max(rawBmp.width, rawBmp.height).toFloat()
                val nw = (rawBmp.width * scale).roundToInt().coerceAtLeast(1)
                val nh = (rawBmp.height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawBmp, nw, nh, true).also {
                    if (it !== rawBmp) rawBmp.recycle()
                }
            } else {
                rawBmp
            }

            val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val hasAlpha = finalBmp.hasAlpha()
            val fileName = if (hasAlpha) "$id.png" else "$id.jpg"
            val outFile = File(customDir(context), fileName)
            FileOutputStream(outFile).use { fos ->
                if (hasAlpha) {
                    finalBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                } else {
                    finalBmp.compress(Bitmap.CompressFormat.JPEG, 96, fos)
                }
            }
            val w = finalBmp.width
            val h = finalBmp.height
            finalBmp.recycle()

            val existing = loadCustomWallpapers(context).toMutableList()
            val cleanTitle = title?.trim()?.takeIf { it.isNotBlank() }
                ?: "My Wallpaper #${existing.size + 1}"
            val newItem = WallpaperItem(
                id = id,
                title = cleanTitle,
                subtitle = "${w}×${h} • Imported from Gallery",
                isBuiltIn = false,
                fileName = fileName,
                width = w,
                height = h,
                addedAtMs = System.currentTimeMillis()
            )
            existing.add(0, newItem)
            saveCustomManifest(context, existing)
            newItem
        } catch (_: Exception) {
            null
        }
    }

    fun deleteCustomWallpaper(context: Context, id: String): Boolean {
        val current = loadCustomWallpapers(context)
        val target = current.firstOrNull { it.id == id } ?: return false
        target.fileName?.let { File(customDir(context), it).delete() }
        saveCustomManifest(context, current.filterNot { it.id == id })
        return true
    }

    /**
     * Saves the full-resolution wallpaper directly to the user's chosen mobile storage location
     * via Android Storage Access Framework (SAF, zero storage permissions).
     */
    fun saveWallpaperToSafUri(
        context: Context,
        item: WallpaperItem,
        outputUri: Uri
    ): WallpaperOperationResult {
        return try {
            val out = context.contentResolver.openOutputStream(outputUri)
                ?: return WallpaperOperationResult(false, 0, "Could not open destination file.")
            out.use { os ->
                if (item.isBuiltIn && item.assetPath != null) {
                    if (item.assetPath.endsWith(".jpg", ignoreCase = true) ||
                        item.assetPath.endsWith(".jpeg", ignoreCase = true)
                    ) {
                        context.assets.open(item.assetPath).use { it.copyTo(os) }
                    } else {
                        // Built-in WebP -> save as universal full-resolution PNG so every mobile gallery reads it
                        val bmp = context.assets.open(item.assetPath).use {
                            BitmapFactory.decodeStream(it)
                        } ?: return WallpaperOperationResult(false, 0, "Failed to decode wallpaper.")
                        try {
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, os)
                        } finally {
                            bmp.recycle()
                        }
                    }
                } else if (item.fileName != null) {
                    val f = File(customDir(context), item.fileName)
                    if (!f.exists()) {
                        return WallpaperOperationResult(false, 0, "Wallpaper file not found.")
                    }
                    FileInputStream(f).use { it.copyTo(os) }
                } else {
                    return WallpaperOperationResult(false, 0, "Invalid wallpaper entry.")
                }
            }
            WallpaperOperationResult(true, 1, "Saved \"${item.title}\" to your phone.")
        } catch (e: Exception) {
            WallpaperOperationResult(false, 0, "Save failed: ${e.localizedMessage ?: "Unexpected error"}")
        }
    }

    /**
     * Exports all user-added custom wallpapers (plus metadata manifest) into a single portable
     * `.zip` backup archive via SAF so they can be restored cleanly after a fresh install.
     */
    fun exportCustomBackupZip(context: Context, outputUri: Uri): WallpaperOperationResult {
        val customs = loadCustomWallpapers(context)
        if (customs.isEmpty()) {
            return WallpaperOperationResult(
                success = false,
                count = 0,
                message = "No custom Gallery wallpapers to export yet. Add a wallpaper from Gallery first."
            )
        }
        return try {
            val os = context.contentResolver.openOutputStream(outputUri)
                ?: return WallpaperOperationResult(false, 0, "Could not open backup file for writing.")
            val dir = customDir(context)
            val manifestArr = JSONArray()
            var written = 0
            ZipOutputStream(os).use { zos ->
                customs.forEach { item ->
                    val fname = item.fileName ?: return@forEach
                    val f = File(dir, fname)
                    if (!f.exists()) return@forEach
                    zos.putNextEntry(ZipEntry("wallpapers/$fname"))
                    FileInputStream(f).use { it.copyTo(zos) }
                    zos.closeEntry()
                    manifestArr.put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("title", item.title)
                            put("subtitle", item.subtitle)
                            put("fileName", fname)
                            put("width", item.width)
                            put("height", item.height)
                            put("addedAtMs", item.addedAtMs)
                        }
                    )
                    written++
                }
                val root = JSONObject().apply {
                    put("version", 1)
                    put("exportedAtMs", System.currentTimeMillis())
                    put("wallpapers", manifestArr)
                }
                zos.putNextEntry(ZipEntry(MANIFEST_FILE_NAME))
                zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            WallpaperOperationResult(
                success = true,
                count = written,
                message = "Exported $written custom wallpaper${if (written == 1) "" else "s"} to backup archive."
            )
        } catch (e: Exception) {
            WallpaperOperationResult(false, 0, "Export failed: ${e.localizedMessage ?: "Unexpected error"}")
        }
    }

    /**
     * Restores custom wallpapers from a previously exported `.zip` backup file via SAF.
     */
    fun restoreCustomBackupZip(context: Context, inputUri: Uri): WallpaperOperationResult {
        return try {
            val ins = context.contentResolver.openInputStream(inputUri)
                ?: return WallpaperOperationResult(false, 0, "Could not open selected backup file.")
            var manifestText: String? = null
            val extractedBytes = LinkedHashMap<String, ByteArray>()

            ZipInputStream(ins).use { zis ->
                var entry = zis.nextEntry
                while (entry != null) {
                    if (!entry.isDirectory) {
                        val safeName = entry.name.replace('\\', '/')
                        val baos = ByteArrayOutputStream()
                        val buf = ByteArray(8192)
                        var len = zis.read(buf)
                        while (len > 0) {
                            baos.write(buf, 0, len)
                            len = zis.read(buf)
                        }
                        if (safeName == MANIFEST_FILE_NAME || safeName.endsWith("/$MANIFEST_FILE_NAME")) {
                            manifestText = baos.toString("UTF-8")
                        } else if (safeName.startsWith("wallpapers/")) {
                            val baseName = File(safeName).name
                            if (baseName.isNotBlank() && !baseName.contains("..")) {
                                extractedBytes[baseName] = baos.toByteArray()
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (manifestText == null && extractedBytes.isEmpty()) {
                return WallpaperOperationResult(
                    success = false,
                    count = 0,
                    message = "Selected file is not a valid Atelier Wallpapers backup."
                )
            }

            val dir = customDir(context)
            val existingById = loadCustomWallpapers(context).associateBy { it.id }.toMutableMap()
            var restored = 0

            if (manifestText != null) {
                val root = JSONObject(manifestText!!)
                val arr = root.optJSONArray("wallpapers") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val fname = File(obj.optString("fileName")).name
                    val bytes = extractedBytes[fname] ?: continue
                    val id = obj.optString("id").ifBlank {
                        "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    }
                    File(dir, fname).writeBytes(bytes)
                    existingById[id] = WallpaperItem(
                        id = id,
                        title = obj.optString("title").ifBlank { "Restored Wallpaper" },
                        subtitle = obj.optString("subtitle").ifBlank { "Restored from Backup" },
                        isBuiltIn = false,
                        fileName = fname,
                        width = obj.optInt("width", 0),
                        height = obj.optInt("height", 0),
                        addedAtMs = obj.optLong("addedAtMs", System.currentTimeMillis())
                    )
                    restored++
                }
            } else {
                extractedBytes.forEach { (fname, bytes) ->
                    val id = "custom_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    val outName = "${id}_${fname}"
                    File(dir, outName).writeBytes(bytes)
                    existingById[id] = WallpaperItem(
                        id = id,
                        title = fname.substringBeforeLast('.').ifBlank { "Restored Wallpaper" },
                        subtitle = "Restored from Backup",
                        isBuiltIn = false,
                        fileName = outName,
                        addedAtMs = System.currentTimeMillis()
                    )
                    restored++
                }
            }

            saveCustomManifest(context, existingById.values.sortedByDescending { it.addedAtMs })
            WallpaperOperationResult(
                success = restored > 0,
                count = restored,
                message = if (restored > 0) {
                    "Restored $restored custom wallpaper${if (restored == 1) "" else "s"} from backup."
                } else {
                    "Backup archive contained no restorable wallpapers."
                }
            )
        } catch (e: Exception) {
            WallpaperOperationResult(false, 0, "Restore failed: ${e.localizedMessage ?: "Unexpected error"}")
        }
    }

    /**
     * Materializes the full-resolution wallpaper into a FileProvider-backed file so Smart Launcher 6
     * and Android's native Wallpaper Crop & Apply screen can read it at 100% HD clarity.
     */
    private fun prepareShareableWallpaperUri(context: Context, item: WallpaperItem): Pair<Uri, String>? {
        return try {
            val sDir = shareDir(context)
            // Keep share directory tidy (delete previous temp exports)
            sDir.listFiles()?.forEach { old ->
                if (old.name.startsWith("share_")) old.delete()
            }
            val mime = item.suggestedMimeType
            val ext = if (mime == "image/jpeg") "jpg" else "png"
            val outFile = File(sDir, "share_${item.id}.$ext")

            if (item.isBuiltIn && item.assetPath != null) {
                if (item.assetPath.endsWith(".jpg", ignoreCase = true) ||
                    item.assetPath.endsWith(".jpeg", ignoreCase = true)
                ) {
                    context.assets.open(item.assetPath).use { ins ->
                        FileOutputStream(outFile).use { ins.copyTo(it) }
                    }
                } else {
                    val bmp = context.assets.open(item.assetPath).use {
                        BitmapFactory.decodeStream(it)
                    } ?: return null
                    try {
                        FileOutputStream(outFile).use { fos ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                        }
                    } finally {
                        bmp.recycle()
                    }
                }
            } else if (item.fileName != null) {
                val src = File(customDir(context), item.fileName)
                if (!src.exists()) return null
                src.copyTo(outFile, overwrite = true)
            } else {
                return null
            }

            val authority = "${context.packageName}.widgetfiles"
            val contentUri = FileProvider.getUriForFile(context, authority, outFile)
            contentUri to mime
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Discovers live wallpaper apply routes on this phone, prioritizing Smart Launcher 6's native
     * wallpaper handler when registered, alongside Android's native Crop & Set Wallpaper UI.
     */
    fun queryWallpaperRoutes(context: Context): List<WallpaperApplyRoute> {
        val pm = context.packageManager
        val routes = ArrayList<WallpaperApplyRoute>()

        val probeActions = listOf(
            WallpaperManager.ACTION_CROP_AND_SET_WALLPAPER,
            Intent.ACTION_ATTACH_DATA
        )
        var smartRouteFound = false
        for (action in probeActions) {
            val probe = Intent(action).apply {
                type = "image/*"
            }
            val resolved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, 0)
                }
            } catch (_: Exception) {
                emptyList()
            }
            val slMatch = resolved.firstOrNull { it.activityInfo?.packageName in SMART_LAUNCHER_PACKAGES }
            if (slMatch != null && !smartRouteFound) {
                smartRouteFound = true
                routes.add(
                    WallpaperApplyRoute(
                        id = "sl6_direct",
                        label = "Smart Launcher 6",
                        subtitle = "Route full-HD image directly to Smart Launcher's wallpaper preview & apply",
                        kind = WallpaperRouteKind.SMART_LAUNCHER_DIRECT,
                        targetPackage = slMatch.activityInfo.packageName,
                        targetActivity = slMatch.activityInfo.name,
                        intentAction = action,
                        isSmartLauncher = true
                    )
                )
            }
        }

        routes.add(
            WallpaperApplyRoute(
                id = "system_crop_set",
                label = if (smartRouteFound) "System Wallpaper Preview" else "Wallpaper Apply Preview",
                subtitle = "Opens native Home / Lock screen crop & apply preview handled by Android",
                kind = WallpaperRouteKind.SYSTEM_CROP_AND_SET,
                isSmartLauncher = !smartRouteFound
            )
        )

        routes.add(
            WallpaperApplyRoute(
                id = "chooser_route",
                label = "Choose Wallpaper App",
                subtitle = "Pick Smart Launcher, Photos, Gallery, or System Wallpaper handler",
                kind = WallpaperRouteKind.APP_CHOOSER
            )
        )

        return routes
    }

    /**
     * Hands the full-resolution wallpaper URI off to Smart Launcher 6 or Android's native
     * wallpaper preview & apply flow. Nothing is forced behind the user's back—the launcher / OS
     * handles crop, Home screen, and Lock screen selection cleanly.
     */
    fun launchWallpaperRoute(
        context: Context,
        item: WallpaperItem,
        route: WallpaperApplyRoute
    ): WallpaperOperationResult {
        val prepared = prepareShareableWallpaperUri(context, item)
            ?: return WallpaperOperationResult(false, 0, "Could not prepare wallpaper file for handoff.")
        val (contentUri, mime) = prepared

        val pm = context.packageManager
        val grantTargets = HashSet<String>(SMART_LAUNCHER_PACKAGES)
        listOf(WallpaperManager.ACTION_CROP_AND_SET_WALLPAPER, Intent.ACTION_ATTACH_DATA).forEach { act ->
            try {
                val probe = Intent(act).apply { setDataAndType(contentUri, mime) }
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(probe, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(probe, 0)
                }
                list.forEach { info -> info.activityInfo?.packageName?.let { grantTargets.add(it) } }
            } catch (_: Exception) {
                // Best effort
            }
        }
        grantTargets.forEach { pkg ->
            try {
                context.grantUriPermission(pkg, contentUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Ignore uninstalled packages
            }
        }

        // 1. Direct Smart Launcher 6 route
        if (route.kind == WallpaperRouteKind.SMART_LAUNCHER_DIRECT && route.targetPackage != null) {
            val slIntent = Intent(route.intentAction ?: Intent.ACTION_ATTACH_DATA).apply {
                setDataAndType(contentUri, mime)
                putExtra("mimeType", mime)
                setPackage(route.targetPackage)
                if (route.targetActivity != null) {
                    setClassName(route.targetPackage, route.targetActivity)
                }
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            try {
                context.startActivity(slIntent)
                return WallpaperOperationResult(
                    true,
                    1,
                    "Routed \"${item.title}\" to Smart Launcher 6. Confirm apply inside Smart Launcher."
                )
            } catch (_: Exception) {
                // Fall through cleanly to native crop & set
            }
        }

        // 2. Native Android WallpaperManager Crop & Set Wallpaper route
        if (route.kind == WallpaperRouteKind.SYSTEM_CROP_AND_SET ||
            route.kind == WallpaperRouteKind.SMART_LAUNCHER_DIRECT
        ) {
            try {
                val wm = WallpaperManager.getInstance(context)
                val cropIntent = wm.getCropAndSetWallpaperIntent(contentUri).apply {
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(cropIntent)
                return WallpaperOperationResult(
                    true,
                    1,
                    "Opened wallpaper preview for \"${item.title}\". Choose Home / Lock screen to apply."
                )
            } catch (_: Exception) {
                // Fall through to ACTION_ATTACH_DATA chooser
            }
        }

        // 3. Universal ACTION_ATTACH_DATA chooser (Smart Launcher, System Wallpaper, Gallery, Photos)
        return try {
            val attach = Intent(Intent.ACTION_ATTACH_DATA).apply {
                addCategory(Intent.CATEGORY_DEFAULT)
                setDataAndType(contentUri, mime)
                putExtra("mimeType", mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(attach, "Apply Wallpaper via…").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            WallpaperOperationResult(
                true,
                1,
                "Choose Smart Launcher or Wallpaper to apply \"${item.title}\"."
            )
        } catch (e: Exception) {
            WallpaperOperationResult(
                false,
                0,
                "Could not open wallpaper route: ${e.localizedMessage ?: "No wallpaper handler found"}"
            )
        }
    }
}
