package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.model.WidgetCategory
import com.example.widget.AtelierWidgetUpdater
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

data class StandaloneIconEntry(
    val id: String,
    val packageName: String?,
    val appLabel: String,
    val sourceLabel: String,
    val fileName: String,
    val updatedAtMs: Long
)

data class BulkImportResult(
    val importedCount: Int,
    val skippedExistingCount: Int,
    val unmatchedCount: Int,
    val packLabel: String
)

data class BackupResult(
    val success: Boolean,
    val iconCount: Int,
    val message: String
)

data class SmartLauncherApplyResult(
    val launchedIntent: Boolean,
    val message: String
)

data class LauncherApplyRoute(
    val packageName: String,
    val label: String,
    val isSmartLauncher: Boolean,
    val hasDirectApplyRoute: Boolean
)

/**
 * Self-contained standalone Icon Pack repository stored in internal app storage
 * (`filesDir/standalone_icon_pack/`).
 *
 * Every icon imported from a third-party icon pack OR picked from Gallery is copied as a lossless
 * transparent 256x256 PNG here. Even if the user later deletes/uninstalls the original third-party
 * icon pack app, all copied icons remain permanently inside Atelier Widgets, power Recent Apps
 * widgets, appear in Smart Launcher 6's Edit Icon -> Atelier Icon Pack picker, and can be exported
 * to or restored from a portable `.zip` backup file.
 */
object StandaloneIconPackStore {

    private const val ROOT_DIR_NAME = "standalone_icon_pack"
    private const val ICONS_SUBDIR = "icons"
    private const val MANIFEST_FILE = "manifest.json"
    private const val MAX_ICON_PX = 256
    private const val MANIFEST_VERSION = 1

    private val lock = Any()

    private fun rootDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, ROOT_DIR_NAME)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun iconsDir(context: Context): File {
        val dir = File(rootDir(context), ICONS_SUBDIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun manifestFile(context: Context): File = File(rootDir(context), MANIFEST_FILE)

    fun getIconFile(context: Context, entry: StandaloneIconEntry): File =
        File(iconsDir(context), sanitizeFileName(entry.fileName))

    fun getShareableContentUri(context: Context, entry: StandaloneIconEntry): Uri? {
        val file = getIconFile(context, entry)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            FileProvider.getUriForFile(
                context.applicationContext,
                "${context.packageName}.widgetfiles",
                file
            )
        } catch (_: Exception) {
            null
        }
    }

    fun loadAllEntries(context: Context): List<StandaloneIconEntry> = synchronized(lock) {
        val file = manifestFile(context)
        if (!file.exists()) return emptyList()
        return try {
            val raw = file.readText(Charsets.UTF_8)
            val root = JSONObject(raw)
            val arr = root.optJSONArray("entries") ?: return emptyList()
            val dir = iconsDir(context)
            val result = ArrayList<StandaloneIconEntry>(arr.length())
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val fileName = sanitizeFileName(obj.optString("fileName"))
                if (id.isBlank() || fileName.isBlank()) continue
                val iconFile = File(dir, fileName)
                if (!iconFile.exists() || iconFile.length() <= 0L) continue
                val pkg = obj.optString("packageName").trim().ifBlank { null }
                val label = obj.optString("appLabel").trim().ifBlank {
                    pkg?.substringAfterLast('.') ?: "Custom Icon"
                }
                val source = obj.optString("sourceLabel").trim().ifBlank { "Standalone Pack" }
                val updated = obj.optLong("updatedAtMs", iconFile.lastModified())
                result.add(
                    StandaloneIconEntry(
                        id = id,
                        packageName = pkg,
                        appLabel = label,
                        sourceLabel = source,
                        fileName = fileName,
                        updatedAtMs = updated
                    )
                )
            }
            result.sortedWith(
                compareBy<StandaloneIconEntry> { it.appLabel.lowercase() }
                    .thenByDescending { it.updatedAtMs }
            )
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun loadEntriesByPackage(context: Context): Map<String, StandaloneIconEntry> {
        val map = LinkedHashMap<String, StandaloneIconEntry>()
        loadAllEntries(context).forEach { entry ->
            val pkg = entry.packageName
            if (!pkg.isNullOrBlank()) {
                map[pkg] = entry
            }
        }
        return map
    }

    fun countSavedIcons(context: Context): Int = loadAllEntries(context).size

    fun loadIconBitmap(context: Context, packageName: String, sizePx: Int = 144): Bitmap? {
        val entry = loadEntriesByPackage(context)[packageName] ?: return null
        return loadEntryBitmap(context, entry, sizePx)
    }

    fun loadEntryBitmap(
        context: Context,
        entry: StandaloneIconEntry,
        sizePx: Int = 144
    ): Bitmap? {
        val file = getIconFile(context, entry)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val opts = BitmapFactory.Options().apply {
                inScaled = false
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            if (sizePx <= 0 || (raw.width == sizePx && raw.height == sizePx)) {
                raw
            } else {
                IconPackManager.fitIntoSquareTransparent(raw, sizePx).also { raw.recycle() }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun saveAppIconBitmap(
        context: Context,
        packageName: String,
        appLabel: String,
        bitmap: Bitmap,
        sourceLabel: String,
        notifyWidgets: Boolean = true
    ): StandaloneIconEntry? {
        val prepared = prepareSquareIconBitmap(bitmap, MAX_ICON_PX)
        val fileName = buildPackageFileName(packageName)
        val entry = synchronized(lock) {
            val destFile = File(iconsDir(context), fileName)
            val savedOk = writeBitmapPng(destFile, prepared)
            if (!savedOk) {
                if (prepared !== bitmap) prepared.recycle()
                return null
            }
            val existing = loadAllEntries(context).toMutableList()
            val idx = existing.indexOfFirst { it.packageName == packageName }
            val nextEntry = StandaloneIconEntry(
                id = if (idx >= 0) existing[idx].id else "pkg_${UUID.randomUUID().toString().take(8)}",
                packageName = packageName,
                appLabel = appLabel.trim().ifBlank { packageName.substringAfterLast('.') },
                sourceLabel = sourceLabel.trim().ifBlank { "Custom" },
                fileName = fileName,
                updatedAtMs = System.currentTimeMillis()
            )
            if (idx >= 0) {
                val oldFileName = existing[idx].fileName
                if (oldFileName != fileName) {
                    File(iconsDir(context), sanitizeFileName(oldFileName)).delete()
                }
                existing[idx] = nextEntry
            } else {
                existing.add(nextEntry)
            }
            writeManifest(context, existing)
            nextEntry
        }
        if (prepared !== bitmap) prepared.recycle()
        if (notifyWidgets) {
            IconPackManager.clearCaches()
            AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
        }
        return entry
    }

    fun saveExtraGalleryIcon(
        context: Context,
        label: String,
        bitmap: Bitmap
    ): StandaloneIconEntry? {
        val prepared = prepareSquareIconBitmap(bitmap, MAX_ICON_PX)
        val id = "extra_${UUID.randomUUID().toString().take(10)}"
        val fileName = "${id}.png"
        val entry = synchronized(lock) {
            val destFile = File(iconsDir(context), fileName)
            if (!writeBitmapPng(destFile, prepared)) {
                if (prepared !== bitmap) prepared.recycle()
                return null
            }
            val existing = loadAllEntries(context).toMutableList()
            val nextEntry = StandaloneIconEntry(
                id = id,
                packageName = null,
                appLabel = label.trim().ifBlank { "Custom Icon" },
                sourceLabel = "Gallery",
                fileName = fileName,
                updatedAtMs = System.currentTimeMillis()
            )
            existing.add(nextEntry)
            writeManifest(context, existing)
            nextEntry
        }
        if (prepared !== bitmap) prepared.recycle()
        return entry
    }

    fun deleteEntry(context: Context, id: String, notifyWidgets: Boolean = true): Boolean {
        val removed = synchronized(lock) {
            val existing = loadAllEntries(context).toMutableList()
            val target = existing.firstOrNull { it.id == id } ?: return@synchronized false
            existing.removeAll { it.id == id }
            File(iconsDir(context), sanitizeFileName(target.fileName)).delete()
            writeManifest(context, existing)
            true
        }
        if (removed && notifyWidgets) {
            IconPackManager.clearCaches()
            AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
        }
        return removed
    }

    fun deleteByPackage(context: Context, packageName: String): Boolean {
        val entry = loadEntriesByPackage(context)[packageName] ?: return false
        return deleteEntry(context, entry.id, notifyWidgets = true)
    }

    /**
     * Bulk-copies standalone PNG icons for all installed phone apps from [iconPackPkg] into
     * Atelier Widgets' internal storage so uninstalling [iconPackPkg] later never loses any icon.
     */
    fun importAllFromIconPack(
        context: Context,
        iconPackPkg: String,
        iconPackLabel: String,
        overwriteExisting: Boolean = false,
        includeMaskedUnthemed: Boolean = true,
        onProgress: (processed: Int, total: Int) -> Unit = { _, _ -> }
    ): BulkImportResult {
        val apps = RecentAppsEngine.queryAllLaunchableApps(
            context = context,
            includeLaunchersAndKeyboards = true
        )
        val existingByPkg = loadEntriesByPackage(context)
        var imported = 0
        var skipped = 0
        var unmatched = 0
        val total = apps.size

        apps.forEachIndexed { index, app ->
            if (!overwriteExisting && existingByPkg.containsKey(app.packageName)) {
                skipped++
            } else {
                val bmp = IconPackManager.resolveBitmapFromSpecificPack(
                    context = context,
                    packageName = app.packageName,
                    iconPackPkg = iconPackPkg,
                    sizePx = MAX_ICON_PX,
                    includeMaskedUnthemed = includeMaskedUnthemed
                )
                if (bmp != null) {
                    val saved = saveAppIconBitmap(
                        context = context,
                        packageName = app.packageName,
                        appLabel = app.appLabel,
                        bitmap = bmp,
                        sourceLabel = "Imported: $iconPackLabel",
                        notifyWidgets = false
                    )
                    bmp.recycle()
                    if (saved != null) imported++ else unmatched++
                } else {
                    unmatched++
                }
            }
            if (index % 5 == 0 || index == total - 1) {
                onProgress(index + 1, total)
            }
        }

        if (imported > 0) {
            IconPackManager.clearCaches()
            AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
        }

        return BulkImportResult(
            importedCount = imported,
            skippedExistingCount = skipped,
            unmatchedCount = unmatched,
            packLabel = iconPackLabel
        )
    }

    /**
     * Exports the entire standalone icon pack (manifest.json + all lossless PNGs) to a user-chosen
     * `.zip` backup file via Storage Access Framework.
     */
    fun exportBackupZip(context: Context, outputUri: Uri): BackupResult {
        val entries = loadAllEntries(context)
        if (entries.isEmpty()) {
            return BackupResult(
                success = false,
                iconCount = 0,
                message = "No icons saved in your standalone pack yet. Import an icon pack or pick gallery icons first."
            )
        }
        return try {
            val resolver = context.applicationContext.contentResolver
            val outStream = resolver.openOutputStream(outputUri)
                ?: return BackupResult(false, 0, "Could not open backup destination file.")
            var exportedIcons = 0
            ZipOutputStream(outStream.buffered()).use { zos ->
                // 1. Write manifest.json
                val manifestBytes = buildManifestJson(entries).toString(2).toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry(MANIFEST_FILE))
                zos.write(manifestBytes)
                zos.closeEntry()

                // 2. Write every icon PNG
                val dir = iconsDir(context)
                entries.forEach { entry ->
                    val safeName = sanitizeFileName(entry.fileName)
                    val iconFile = File(dir, safeName)
                    if (iconFile.exists() && iconFile.length() > 0L) {
                        zos.putNextEntry(ZipEntry("$ICONS_SUBDIR/$safeName"))
                        FileInputStream(iconFile).use { fis ->
                            fis.copyTo(zos)
                        }
                        zos.closeEntry()
                        exportedIcons++
                    }
                }
            }
            BackupResult(
                success = true,
                iconCount = exportedIcons,
                message = "Exported $exportedIcons icons to backup file."
            )
        } catch (e: Exception) {
            BackupResult(
                success = false,
                iconCount = 0,
                message = "Backup export failed: ${e.localizedMessage ?: "I/O error"}"
            )
        }
    }

    /**
     * Restores a standalone icon pack from a previously exported `.zip` backup file.
     * Hardened against Zip Slip and malformed archives; merges cleanly with existing entries.
     */
    fun importBackupZip(context: Context, inputUri: Uri): BackupResult {
        return try {
            val resolver = context.applicationContext.contentResolver
            val inStream = resolver.openInputStream(inputUri)
                ?: return BackupResult(false, 0, "Could not read selected backup file.")

            var manifestJsonStr: String? = null
            val extractedIcons = LinkedHashMap<String, ByteArray>()

            ZipInputStream(inStream.buffered()).use { zis ->
                var zipEntry = zis.nextEntry
                while (zipEntry != null) {
                    val rawName = zipEntry.name ?: ""
                    // Strict Zip Slip prevention
                    if (!zipEntry.isDirectory && !rawName.contains("..") && !rawName.startsWith("/") && !rawName.contains("\\")) {
                        val bytes = readZipEntryCapped(zis, maxBytes = 8 * 1024 * 1024)
                        if (rawName == MANIFEST_FILE) {
                            manifestJsonStr = bytes.toString(Charsets.UTF_8)
                        } else if (rawName.startsWith("$ICONS_SUBDIR/") && rawName.endsWith(".png", ignoreCase = true)) {
                            val baseName = sanitizeFileName(rawName.substringAfter("$ICONS_SUBDIR/"))
                            if (baseName.isNotBlank() && bytes.isNotEmpty()) {
                                extractedIcons[baseName] = bytes
                            }
                        }
                    }
                    zis.closeEntry()
                    zipEntry = zis.nextEntry
                }
            }

            if (manifestJsonStr.isNullOrBlank() && extractedIcons.isEmpty()) {
                return BackupResult(
                    success = false,
                    iconCount = 0,
                    message = "Selected file is not a valid Atelier Icon Pack backup."
                )
            }

            var restoredCount = 0
            synchronized(lock) {
                val existing = loadAllEntries(context).toMutableList()
                val dir = iconsDir(context)
                val now = System.currentTimeMillis()

                if (!manifestJsonStr.isNullOrBlank()) {
                    val root = JSONObject(manifestJsonStr!!)
                    val arr = root.optJSONArray("entries")
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val safeFileName = sanitizeFileName(obj.optString("fileName"))
                            val pngBytes = extractedIcons[safeFileName] ?: continue
                            // Verify valid image bytes before saving
                            val probe = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size)
                                ?: continue
                            probe.recycle()

                            val pkg = obj.optString("packageName").trim().ifBlank { null }
                            val targetFileName = if (!pkg.isNullOrBlank()) {
                                buildPackageFileName(pkg)
                            } else {
                                safeFileName
                            }
                            File(dir, targetFileName).writeBytes(pngBytes)

                            val id = obj.optString("id").trim().ifBlank {
                                if (!pkg.isNullOrBlank()) "pkg_${UUID.randomUUID().toString().take(8)}"
                                else "extra_${UUID.randomUUID().toString().take(10)}"
                            }
                            val label = obj.optString("appLabel").trim().ifBlank {
                                pkg?.substringAfterLast('.') ?: targetFileName.removeSuffix(".png")
                            }
                            val source = obj.optString("sourceLabel").trim().ifBlank { "Restored Backup" }

                            val nextEntry = StandaloneIconEntry(
                                id = id,
                                packageName = pkg,
                                appLabel = label,
                                sourceLabel = source,
                                fileName = targetFileName,
                                updatedAtMs = obj.optLong("updatedAtMs", now)
                            )

                            val matchIdx = if (!pkg.isNullOrBlank()) {
                                existing.indexOfFirst { it.packageName == pkg }
                            } else {
                                existing.indexOfFirst { it.id == id }
                            }
                            if (matchIdx >= 0) {
                                existing[matchIdx] = nextEntry
                            } else {
                                existing.add(nextEntry)
                            }
                            restoredCount++
                        }
                    }
                } else {
                    // Fallback: restore raw PNGs from icons/ folder if manifest was absent
                    extractedIcons.forEach { (safeFileName, pngBytes) ->
                        val probe = BitmapFactory.decodeByteArray(pngBytes, 0, pngBytes.size) ?: return@forEach
                        probe.recycle()
                        val id = "restored_${UUID.randomUUID().toString().take(8)}"
                        val targetName = "${id}.png"
                        File(dir, targetName).writeBytes(pngBytes)
                        existing.add(
                            StandaloneIconEntry(
                                id = id,
                                packageName = null,
                                appLabel = safeFileName.removeSuffix(".png"),
                                sourceLabel = "Restored Backup",
                                fileName = targetName,
                                updatedAtMs = now
                            )
                        )
                        restoredCount++
                    }
                }

                writeManifest(context, existing)
            }

            if (restoredCount > 0) {
                IconPackManager.clearCaches()
                AtelierWidgetUpdater.refreshCategories(context, setOf(WidgetCategory.RECENT_APPS))
            }

            BackupResult(
                success = restoredCount > 0,
                iconCount = restoredCount,
                message = if (restoredCount > 0) {
                    "Restored $restoredCount icons into your standalone pack."
                } else {
                    "No valid icons found in the selected backup file."
                }
            )
        } catch (e: Exception) {
            BackupResult(
                success = false,
                iconCount = 0,
                message = "Restore failed: ${e.localizedMessage ?: "Invalid backup archive"}"
            )
        }
    }

    /**
     * Inspects installed home launchers and checks whether Smart Launcher's direct apply route
     * (`ginlemon.smartlauncher.setGSLTHEME`) is available on this device.
     */
    fun inspectInstalledLauncherRoutes(context: Context): List<LauncherApplyRoute> {
        val pm = context.packageManager
        val slApplyIntent = Intent("ginlemon.smartlauncher.setGSLTHEME")
        val hasSlRoute = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(slApplyIntent, PackageManager.ResolveInfoFlags.of(0)) != null
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(slApplyIntent, 0) != null
            }
        } catch (_: Exception) {
            false
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homes = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
        } catch (_: Exception) {
            emptyList()
        }

        val seen = LinkedHashSet<String>()
        val routes = ArrayList<LauncherApplyRoute>()
        val slPackages = setOf("ginlemon.flowerfree", "ginlemon.flowerpro")

        homes.forEach { info ->
            val pkg = info.activityInfo?.packageName ?: return@forEach
            if (pkg == "android" || pkg == context.packageName || !seen.add(pkg)) return@forEach
            val isSl = pkg in slPackages
            val label = if (isSl) {
                "Smart Launcher"
            } else {
                info.loadLabel(pm).toString().trim().ifBlank { pkg.substringAfterLast('.') }
            }
            routes.add(
                LauncherApplyRoute(
                    packageName = pkg,
                    label = label,
                    isSmartLauncher = isSl,
                    hasDirectApplyRoute = isSl && hasSlRoute
                )
            )
        }

        // Ensure Smart Launcher appears first if installed via package query even if not in HOME list
        if (routes.none { it.isSmartLauncher }) {
            val installedSlPkg = slPackages.firstOrNull { pkg ->
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageInfo(pkg, 0)
                    }
                    true
                } catch (_: Exception) {
                    false
                }
            }
            if (installedSlPkg != null) {
                routes.add(
                    0,
                    LauncherApplyRoute(
                        packageName = installedSlPkg,
                        label = "Smart Launcher",
                        isSmartLauncher = true,
                        hasDirectApplyRoute = hasSlRoute
                    )
                )
            }
        }

        return routes.sortedByDescending { it.isSmartLauncher }
    }

    fun openDefaultLauncherSettings(context: Context): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Opens Smart Launcher 6's native icon-pack apply route (`ginlemon.smartlauncher.setGSLTHEME`)
     * pointing to our compiled Exported Icon Pack APK when installed so Smart Launcher previews
     * and applies all saved + non-adaptive system icons cleanly.
     */
    fun requestSmartLauncherIconPack(context: Context): SmartLauncherApplyResult {
        val (launched, msg) = com.example.iconpackexport.IconPackApkBuilder.applyExportedPackToSmartLauncher(context)
        if (launched) {
            return SmartLauncherApplyResult(launchedIntent = true, message = msg)
        }
        val pm = context.packageManager
        val slLaunch = pm.getLaunchIntentForPackage("ginlemon.flowerfree")
            ?: pm.getLaunchIntentForPackage("ginlemon.flowerpro")
        if (slLaunch != null) {
            try {
                slLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(slLaunch)
                return SmartLauncherApplyResult(
                    launchedIntent = true,
                    message = "Opened Smart Launcher 6. Select 'Atelier Icon Pack' in Global Appearance -> Icon Appearance."
                )
            } catch (_: Exception) {
                // Fall through
            }
        }
        return SmartLauncherApplyResult(launchedIntent = false, message = msg)
    }

    private fun prepareSquareIconBitmap(src: Bitmap, maxSide: Int): Bitmap {
        if (src.width == maxSide && src.height == maxSide && src.config == Bitmap.Config.ARGB_8888) {
            return src
        }
        return IconPackManager.fitIntoSquareTransparent(src, maxSide)
    }

    private fun writeBitmapPng(file: File, bitmap: Bitmap): Boolean {
        return try {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            FileOutputStream(tmp).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            if (file.exists()) file.delete()
            tmp.renameTo(file)
        } catch (_: Exception) {
            false
        }
    }

    private fun writeManifest(context: Context, entries: List<StandaloneIconEntry>) {
        val json = buildManifestJson(entries).toString(2)
        val file = manifestFile(context)
        val tmp = File(file.parentFile, "$MANIFEST_FILE.tmp")
        tmp.writeText(json, Charsets.UTF_8)
        if (file.exists()) file.delete()
        tmp.renameTo(file)
    }

    private fun buildManifestJson(entries: List<StandaloneIconEntry>): JSONObject {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    if (!e.packageName.isNullOrBlank()) put("packageName", e.packageName)
                    put("appLabel", e.appLabel)
                    put("sourceLabel", e.sourceLabel)
                    put("fileName", sanitizeFileName(e.fileName))
                    put("updatedAtMs", e.updatedAtMs)
                }
            )
        }
        return JSONObject().apply {
            put("version", MANIFEST_VERSION)
            put("exportedAtMs", System.currentTimeMillis())
            put("entries", arr)
        }
    }

    private fun buildPackageFileName(packageName: String): String {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "pkg_${safePkg}.png"
    }

    private fun sanitizeFileName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
        return base.replace(Regex("[^a-zA-Z0-9._-]"), "_")
    }

    private fun readZipEntryCapped(zis: ZipInputStream, maxBytes: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        while (true) {
            val read = zis.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) break
            baos.write(buf, 0, read)
        }
        return baos.toByteArray()
    }
}
