package com.example.iconpackexport

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.IconPackManager
import com.example.data.StandaloneIconPackStore
import java.io.ByteArrayOutputStream
import java.io.File

data class ExportedAppIconSpec(
    val resName: String,
    val componentInfos: List<String>,
    val pngBytes: ByteArray
)

data class ExportedPackBuildResult(
    val success: Boolean,
    val apkFile: File?,
    val totalAppsExported: Int,
    val savedCustomCount: Int,
    val systemFallbackCount: Int,
    val versionCode: Int,
    val message: String
)

data class ExportedPackStatus(
    val isInstalled: Boolean,
    val installedVersionCode: Long,
    val lastBuiltVersionCode: Long,
    val hasPendingApkToInstall: Boolean,
    val needsUpdate: Boolean
)

/**
 * Compiles a genuine, pure resource-only (`android:hasCode="false"`, zero `.dex`, zero permissions)
 * Android Icon Pack APK (`com.aistudio.ateliericonpack.export`) right on the user's device,
 * containing:
 *  - Every saved custom / imported icon from [StandaloneIconPackStore]
 *  - A crisp non-adaptive PNG icon for every unsaved installed app on the phone
 *  - Compiled binary `AndroidManifest.xml`, `res/xml/appfilter.xml`, `assets/appfilter.xml`,
 *    and 4-byte aligned uncompressed `resources.arsc`
 *  - APK Signature Scheme v2 signed with a persistent local RSA-2048 certificate
 *
 * Once installed (or updated in-place), Smart Launcher 6 reads this APK natively via
 * `ginlemon.smartlauncher.setGSLTHEME` and renders 100% of the user's current icons in its
 * Apply Preview screen and across Home screen + App page.
 */
object IconPackApkBuilder {

    const val EXPORTED_PACK_PACKAGE = "com.aistudio.ateliericonpack.export"
    const val EXPORTED_PACK_LABEL = "Atelier Icon Pack"
    private const val EXPORT_APK_FILE_NAME = "AtelierExportedIconPack.apk"
    private const val PREFS_NAME = "atelier_exported_pack_prefs_v1"
    private const val KEY_LAST_BUILT_VERSION = "last_built_version_code"
    private const val KEY_LAST_EXPORT_ICON_HASH = "last_export_icon_hash"
    private const val EXPORT_ICON_SIZE_PX = 192

    // Standard Android framework attribute resource IDs
    private const val ATTR_LABEL = 0x01010001
    private const val ATTR_ICON = 0x01010002
    private const val ATTR_NAME = 0x01010003
    private const val ATTR_HAS_CODE = 0x0101000c
    private const val ATTR_EXPORTED = 0x01010010
    private const val ATTR_MIN_SDK = 0x0101020c
    private const val ATTR_VERSION_CODE = 0x0101021b
    private const val ATTR_VERSION_NAME = 0x0101021c
    private const val ATTR_TARGET_SDK = 0x01010270
    private const val ATTR_COMPILE_SDK = 0x01010572
    private const val ATTR_COMPILE_SDK_CODENAME = 0x01010573

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun exportApkFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "standalone_icon_pack")
        if (!dir.exists()) dir.mkdirs()
        return File(dir, EXPORT_APK_FILE_NAME)
    }

    private fun signingKeyDir(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "standalone_icon_pack/signing_key")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun inspectStatus(context: Context): ExportedPackStatus {
        val pm = context.packageManager
        val installedVer = try {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(EXPORTED_PACK_PACKAGE, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(EXPORTED_PACK_PACKAGE, 0)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) info.longVersionCode
            else @Suppress("DEPRECATION") info.versionCode.toLong()
        } catch (_: Exception) {
            -1L
        }
        val lastBuilt = prefs(context).getLong(KEY_LAST_BUILT_VERSION, 0L)
        val apkExists = exportApkFile(context).let { it.exists() && it.length() > 1024L }
        val isInstalled = installedVer > 0L
        val currentHash = computeCurrentPackSignatureHash(context)
        val lastHash = prefs(context).getString(KEY_LAST_EXPORT_ICON_HASH, null)
        val needsUpdate = !isInstalled ||
            (lastBuilt > installedVer) ||
            (lastHash != null && lastHash != currentHash)
        return ExportedPackStatus(
            isInstalled = isInstalled,
            installedVersionCode = installedVer.coerceAtLeast(0L),
            lastBuiltVersionCode = lastBuilt,
            hasPendingApkToInstall = apkExists && lastBuilt > installedVer,
            needsUpdate = needsUpdate
        )
    }

    private fun computeCurrentPackSignatureHash(context: Context): String {
        val entries = StandaloneIconPackStore.loadAllEntries(context)
        return entries.joinToString("|") { "${it.packageName}:${it.updatedAtMs}" }.hashCode().toString()
    }

    /**
     * Collects every installed launchable app on the device (capturing all launchable components),
     * packages each app's saved standalone icon OR crisp non-adaptive system icon into a signed
     * resource-only Icon Pack APK ready for 1-tap Android install & Smart Launcher 6 Apply Route.
     */
    fun buildExportedIconPackApk(
        context: Context,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> }
    ): ExportedPackBuildResult {
        return try {
            val pm = context.packageManager
            val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(mainIntent, 0)
            }

            // Group all launchable ComponentInfo strings by package name
            val componentsByPkg = LinkedHashMap<String, LinkedHashSet<String>>()
            resolved.forEach { info ->
                val act = info.activityInfo ?: return@forEach
                val pkg = act.packageName ?: return@forEach
                if (pkg == EXPORTED_PACK_PACKAGE) return@forEach
                val className = act.name ?: return@forEach
                val comp = "ComponentInfo{$pkg/$className}"
                componentsByPkg.getOrPut(pkg) { LinkedHashSet() }.add(comp)
            }

            val savedByPkg = StandaloneIconPackStore.loadEntriesByPackage(context)
            val specs = ArrayList<ExportedAppIconSpec>(componentsByPkg.size)
            var savedCount = 0
            var systemCount = 0
            val total = componentsByPkg.size

            var idx = 0
            componentsByPkg.forEach { (pkg, comps) ->
                val savedEntry = savedByPkg[pkg]
                val pngBytes: ByteArray? = if (savedEntry != null) {
                    val bmp = StandaloneIconPackStore.loadEntryBitmap(context, savedEntry, EXPORT_ICON_SIZE_PX)
                    if (bmp != null) {
                        savedCount++
                        encodePngBytes(bmp).also { bmp.recycle() }
                    } else null
                } else {
                    val bmp = renderNonAdaptiveSystemIcon(context, pkg, EXPORT_ICON_SIZE_PX)
                    if (bmp != null) {
                        systemCount++
                        encodePngBytes(bmp).also { bmp.recycle() }
                    } else null
                }

                if (pngBytes != null && pngBytes.isNotEmpty()) {
                    val resName = "ic_${idx.toString().padStart(4, '0')}"
                    specs.add(
                        ExportedAppIconSpec(
                            resName = resName,
                            componentInfos = comps.toList(),
                            pngBytes = pngBytes
                        )
                    )
                }
                idx++
                if (idx % 6 == 0 || idx == total) {
                    onProgress(idx, total)
                }
            }

            // Build launcher badge icon for the exported pack itself
            val packLauncherPng = buildPackLauncherIconPng(context)

            // Monotonically increasing versionCode so Android treats every rebuild as an in-place Update
            val status = inspectStatus(context)
            val nowSec = (System.currentTimeMillis() / 1000L).toInt().coerceAtLeast(1)
            val nextVersionCode = maxOf(
                nowSec,
                (status.installedVersionCode + 1L).toInt(),
                (status.lastBuiltVersionCode + 1L).toInt()
            )

            val identity = ApkV2Signer.loadOrCreateSigningIdentity(signingKeyDir(context))
            val apkBytes = compileRawApkBytes(
                packageName = EXPORTED_PACK_PACKAGE,
                appName = EXPORTED_PACK_LABEL,
                versionCode = nextVersionCode,
                packLauncherPng = packLauncherPng,
                appIcons = specs,
                identity = identity
            )

            val outFile = exportApkFile(context)
            val tmpFile = File(outFile.parentFile, "$EXPORT_APK_FILE_NAME.tmp")
            tmpFile.writeBytes(apkBytes)
            if (outFile.exists()) outFile.delete()
            tmpFile.renameTo(outFile)

            prefs(context).edit()
                .putLong(KEY_LAST_BUILT_VERSION, nextVersionCode.toLong())
                .putString(KEY_LAST_EXPORT_ICON_HASH, computeCurrentPackSignatureHash(context))
                .apply()

            ExportedPackBuildResult(
                success = true,
                apkFile = outFile,
                totalAppsExported = specs.size,
                savedCustomCount = savedCount,
                systemFallbackCount = systemCount,
                versionCode = nextVersionCode,
                message = "Built Atelier Icon Pack with ${specs.size} apps ($savedCount saved + $systemCount non-adaptive system icons)."
            )
        } catch (e: Exception) {
            ExportedPackBuildResult(
                success = false,
                apkFile = null,
                totalAppsExported = 0,
                savedCustomCount = 0,
                systemFallbackCount = 0,
                versionCode = 0,
                message = "Export build failed: ${e.localizedMessage ?: "Unexpected error"}"
            )
        }
    }

    /**
     * Pure JVM-testable APK compiler. Produces a complete, APK Signature Scheme v2 signed,
     * Android 11–16 compliant resource-only Icon Pack APK.
     */
    internal fun compileRawApkBytes(
        packageName: String,
        appName: String,
        versionCode: Int,
        packLauncherPng: ByteArray,
        appIcons: List<ExportedAppIconSpec>,
        identity: ApkV2Signer.SigningIdentity
    ): ByteArray {
        // 1. Build drawable resource list: index 0 MUST be ic_pack_launcher (0x7f010000)
        val drawables = ArrayList<ArscTableWriter.DrawableRes>(appIcons.size + 1)
        drawables.add(
            ArscTableWriter.DrawableRes(
                resName = "ic_pack_launcher",
                zipPath = "res/drawable-nodpi/ic_pack_launcher.png"
            )
        )
        appIcons.forEach { icon ->
            drawables.add(
                ArscTableWriter.DrawableRes(
                    resName = icon.resName,
                    zipPath = "res/drawable-nodpi/${icon.resName}.png"
                )
            )
        }

        // 2. Compile resources.arsc
        val arscBytes = ArscTableWriter.encode(
            packageName = packageName,
            appName = appName,
            drawables = drawables
        )

        // 3. Compile binary AndroidManifest.xml
        val manifestBytes = encodeExportManifest(
            packageName = packageName,
            versionCode = versionCode,
            versionName = "1.0.$versionCode"
        )

        // 4. Compile BOTH binary res/xml/appfilter.xml AND plain UTF-8 assets/appfilter.xml
        val appfilterBinary = encodeBinaryAppFilter(appIcons)
        val appfilterText = encodePlainTextAppFilter(appIcons).toByteArray(Charsets.UTF_8)

        // 5. Assemble ZIP entries (resources.arsc MUST be STORED + 4-byte aligned for Android 11+!)
        val zipEntries = ArrayList<ApkV2Signer.ZipInputFile>(appIcons.size + 5)
        zipEntries.add(ApkV2Signer.ZipInputFile("AndroidManifest.xml", manifestBytes, storeUncompressed = false))
        zipEntries.add(ApkV2Signer.ZipInputFile("res/xml/appfilter.xml", appfilterBinary, storeUncompressed = false))
        zipEntries.add(ApkV2Signer.ZipInputFile("assets/appfilter.xml", appfilterText, storeUncompressed = false))
        zipEntries.add(
            ApkV2Signer.ZipInputFile(
                name = "res/drawable-nodpi/ic_pack_launcher.png",
                bytes = packLauncherPng,
                storeUncompressed = true,
                align4Bytes = true
            )
        )
        appIcons.forEach { icon ->
            zipEntries.add(
                ApkV2Signer.ZipInputFile(
                    name = "res/drawable-nodpi/${icon.resName}.png",
                    bytes = icon.pngBytes,
                    storeUncompressed = true,
                    align4Bytes = true
                )
            )
        }
        zipEntries.add(
            ApkV2Signer.ZipInputFile(
                name = "resources.arsc",
                bytes = arscBytes,
                storeUncompressed = true,
                align4Bytes = true
            )
        )

        return ApkV2Signer.buildAndSignV2Apk(zipEntries, identity)
    }

    /**
     * Renders an unsaved app's system icon as a crisp **non-adaptive** standalone PNG bitmap:
     * - If the app uses an Android 8+ [AdaptiveIconDrawable], composites it cleanly into a smooth
     *   non-adaptive rounded icon silhouette (no raw square adaptive bleed).
     * - If the app already uses a legacy non-adaptive drawable, preserves its exact alpha shape.
     */
    fun renderNonAdaptiveSystemIcon(context: Context, packageName: String, sizePx: Int = 192): Bitmap? {
        val drawable = try {
            context.packageManager.getApplicationIcon(packageName)
        } catch (_: Exception) {
            return null
        }
        return drawableToNonAdaptiveBitmap(drawable, sizePx)
    }

    fun drawableToNonAdaptiveBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is AdaptiveIconDrawable) {
            val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(out)
            val margin = sizePx * 0.045f
            val innerSize = sizePx - margin * 2f
            val clipPath = Path().apply {
                addRoundRect(
                    RectF(margin, margin, sizePx - margin, sizePx - margin),
                    innerSize * 0.24f,
                    innerSize * 0.24f,
                    Path.Direction.CW
                )
            }
            val saveCount = canvas.save()
            canvas.clipPath(clipPath)
            val left = margin.toInt()
            val top = margin.toInt()
            val right = (sizePx - margin).toInt()
            val bottom = (sizePx - margin).toInt()
            drawable.setBounds(left, top, right, bottom)
            drawable.draw(canvas)
            canvas.restoreToCount(saveCount)
            return out
        }

        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            return IconPackManager.fitIntoSquareTransparent(drawable.bitmap, sizePx)
        }

        val out = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val pad = (sizePx * 0.03f).toInt()
        drawable.setBounds(pad, pad, sizePx - pad, sizePx - pad)
        drawable.draw(canvas)
        return out
    }

    /**
     * Launches Android's system Package Installer for the newly compiled Exported Icon Pack APK.
     * If "Install unknown apps" permission is needed on Android 8+, opens the exact permission toggle
     * for Atelier Widgets first.
     */
    fun launchInstallExportedApk(context: Context, apkFile: File): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            !context.packageManager.canRequestPackageInstalls()
        ) {
            return try {
                val permIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                "Allow 'Install unknown apps' for Atelier Widgets once, then return and tap Install Exported Pack."
            } catch (_: Exception) {
                "Enable 'Install unknown apps' for Atelier Widgets in Android Settings, then try again."
            }
        }

        val apkUri = try {
            FileProvider.getUriForFile(
                context.applicationContext,
                "${context.packageName}.widgetfiles",
                apkFile
            )
        } catch (_: Exception) {
            return "Could not prepare exported APK URI."
        }

        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return try {
            context.startActivity(installIntent)
            null
        } catch (e: Exception) {
            "Could not launch Android package installer: ${e.localizedMessage ?: "error"}"
        }
    }

    /**
     * Sends Smart Launcher 6's native Apply Route (`ginlemon.smartlauncher.setGSLTHEME`) pointing
     * to our installed Exported Icon Pack APK (`com.aistudio.ateliericonpack.export`) so Smart
     * Launcher 6 previews and applies 100% of your saved + non-adaptive system icons!
     */
    fun applyExportedPackToSmartLauncher(context: Context): Pair<Boolean, String> {
        val targetPkg = if (inspectStatus(context).isInstalled) {
            EXPORTED_PACK_PACKAGE
        } else {
            context.packageName
        }
        val applyIntent = Intent("ginlemon.smartlauncher.setGSLTHEME").apply {
            putExtra("package", targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(applyIntent)
            true to if (targetPkg == EXPORTED_PACK_PACKAGE) {
                "Opened Smart Launcher 6 Apply Preview with all your exported icons!"
            } else {
                "Opened Smart Launcher 6 apply route. Build & install the Exported Pack first so all custom icons appear."
            }
        } catch (_: Exception) {
            false to "Smart Launcher 6 apply route could not be opened. Select 'Atelier Icon Pack' inside Smart Launcher -> Global Appearance -> Icon Appearance."
        }
    }

    private fun buildPackLauncherIconPng(context: Context): ByteArray {
        val bmp = try {
            val d = context.getDrawable(R.mipmap.ic_launcher)
            if (d != null) drawableToNonAdaptiveBitmap(d, 192) else null
        } catch (_: Exception) {
            null
        } ?: Bitmap.createBitmap(192, 192, Bitmap.Config.ARGB_8888).apply {
            val c = Canvas(this)
            val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD4AF37.toInt() }
            c.drawRoundRect(RectF(12f, 12f, 180f, 180f), 42f, 42f, p)
        }
        return encodePngBytes(bmp).also { bmp.recycle() }
    }

    private fun encodePngBytes(bitmap: Bitmap): ByteArray {
        val baos = ByteArrayOutputStream(8192)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, baos)
        return baos.toByteArray()
    }

    private fun encodeExportManifest(
        packageName: String,
        versionCode: Int,
        versionName: String
    ): ByteArray {
        val themeActions = listOf(
            "org.adw.launcher.THEMES",
            "com.novalauncher.THEME",
            "ginlemon.smartlauncher.THEMES",
            "com.anddoes.launcher.THEME",
            "com.teslacoilsw.launcher.THEME",
            "com.gau.go.launcherex.theme"
        )
        val intentFilters = themeActions.map { actionName ->
            BinaryXmlWriter.XmlNode(
                name = "intent-filter",
                children = listOf(
                    BinaryXmlWriter.XmlNode(
                        name = "action",
                        attributes = listOf(
                            androidStrAttr("name", ATTR_NAME, actionName)
                        )
                    ),
                    BinaryXmlWriter.XmlNode(
                        name = "category",
                        attributes = listOf(
                            androidStrAttr("name", ATTR_NAME, "android.intent.category.DEFAULT")
                        )
                    )
                )
            )
        }

        val activityNode = BinaryXmlWriter.XmlNode(
            name = "activity",
            attributes = listOf(
                androidRefAttr("label", ATTR_LABEL, ArscTableWriter.RES_ID_STRING_APP_NAME),
                androidRefAttr("icon", ATTR_ICON, ArscTableWriter.RES_ID_DRAWABLE_LAUNCHER),
                androidStrAttr("name", ATTR_NAME, "android.app.Activity"),
                androidBoolAttr("exported", ATTR_EXPORTED, true)
            ),
            children = intentFilters
        )

        val applicationNode = BinaryXmlWriter.XmlNode(
            name = "application",
            attributes = listOf(
                androidRefAttr("label", ATTR_LABEL, ArscTableWriter.RES_ID_STRING_APP_NAME),
                androidRefAttr("icon", ATTR_ICON, ArscTableWriter.RES_ID_DRAWABLE_LAUNCHER),
                androidBoolAttr("hasCode", ATTR_HAS_CODE, false)
            ),
            children = listOf(activityNode)
        )

        val usesSdkNode = BinaryXmlWriter.XmlNode(
            name = "uses-sdk",
            attributes = listOf(
                androidIntAttr("minSdkVersion", ATTR_MIN_SDK, 26),
                androidIntAttr("targetSdkVersion", ATTR_TARGET_SDK, 34)
            )
        )

        val manifestNode = BinaryXmlWriter.XmlNode(
            name = "manifest",
            attributes = listOf(
                androidIntAttr("versionCode", ATTR_VERSION_CODE, versionCode),
                androidStrAttr("versionName", ATTR_VERSION_NAME, versionName),
                androidIntAttr("compileSdkVersion", ATTR_COMPILE_SDK, 34),
                androidStrAttr("compileSdkVersionCodename", ATTR_COMPILE_SDK_CODENAME, "14"),
                BinaryXmlWriter.XmlAttr(
                    namespace = null,
                    name = "package",
                    resId = 0,
                    valueType = BinaryXmlWriter.TYPE_STRING,
                    rawString = packageName
                )
            ),
            children = listOf(usesSdkNode, applicationNode)
        )

        return BinaryXmlWriter.encode(manifestNode, includeAndroidNamespace = true)
    }

    private fun encodeBinaryAppFilter(appIcons: List<ExportedAppIconSpec>): ByteArray {
        val children = ArrayList<BinaryXmlWriter.XmlNode>(appIcons.size + 1)
        children.add(
            BinaryXmlWriter.XmlNode(
                name = "scale",
                attributes = listOf(
                    BinaryXmlWriter.XmlAttr(
                        namespace = null,
                        name = "factor",
                        resId = 0,
                        valueType = BinaryXmlWriter.TYPE_STRING,
                        rawString = "1.0"
                    )
                )
            )
        )
        appIcons.forEach { icon ->
            icon.componentInfos.forEach { comp ->
                children.add(
                    BinaryXmlWriter.XmlNode(
                        name = "item",
                        attributes = listOf(
                            BinaryXmlWriter.XmlAttr(
                                namespace = null,
                                name = "component",
                                resId = 0,
                                valueType = BinaryXmlWriter.TYPE_STRING,
                                rawString = comp
                            ),
                            BinaryXmlWriter.XmlAttr(
                                namespace = null,
                                name = "drawable",
                                resId = 0,
                                valueType = BinaryXmlWriter.TYPE_STRING,
                                rawString = icon.resName
                            )
                        )
                    )
                )
            }
        }
        val root = BinaryXmlWriter.XmlNode(name = "resources", children = children)
        return BinaryXmlWriter.encode(root, includeAndroidNamespace = false)
    }

    private fun encodePlainTextAppFilter(appIcons: List<ExportedAppIconSpec>): String {
        val sb = StringBuilder(appIcons.size * 96 + 128)
        sb.append("<?xml version=\"1.0\" encoding=\"utf-8\"?>\n<resources>\n")
        sb.append("    <scale factor=\"1.0\" />\n")
        appIcons.forEach { icon ->
            icon.componentInfos.forEach { comp ->
                sb.append("    <item component=\"")
                sb.append(escapeXml(comp))
                sb.append("\" drawable=\"")
                sb.append(escapeXml(icon.resName))
                sb.append("\" />\n")
            }
        }
        sb.append("</resources>\n")
        return sb.toString()
    }

    private fun escapeXml(s: String): String = s
        .replace("&", "&amp;")
        .replace("\"", "&quot;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    private fun androidStrAttr(name: String, resId: Int, value: String) = BinaryXmlWriter.XmlAttr(
        namespace = BinaryXmlWriter.ANDROID_NS,
        name = name,
        resId = resId,
        valueType = BinaryXmlWriter.TYPE_STRING,
        rawString = value
    )

    private fun androidIntAttr(name: String, resId: Int, value: Int) = BinaryXmlWriter.XmlAttr(
        namespace = BinaryXmlWriter.ANDROID_NS,
        name = name,
        resId = resId,
        valueType = BinaryXmlWriter.TYPE_INT_DEC,
        rawString = null,
        intData = value
    )

    private fun androidBoolAttr(name: String, resId: Int, value: Boolean) = BinaryXmlWriter.XmlAttr(
        namespace = BinaryXmlWriter.ANDROID_NS,
        name = name,
        resId = resId,
        valueType = BinaryXmlWriter.TYPE_INT_BOOLEAN,
        rawString = null,
        intData = if (value) -1 else 0
    )

    private fun androidRefAttr(name: String, resId: Int, refId: Int) = BinaryXmlWriter.XmlAttr(
        namespace = BinaryXmlWriter.ANDROID_NS,
        name = name,
        resId = resId,
        valueType = BinaryXmlWriter.TYPE_REFERENCE,
        rawString = null,
        intData = refId
    )
}
