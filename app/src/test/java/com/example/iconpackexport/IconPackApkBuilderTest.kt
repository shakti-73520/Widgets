package com.example.iconpackexport

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Base64

class IconPackApkBuilderTest {

    // Valid 1x1 transparent PNG
    private val samplePng = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg=="
    )

    @Test
    fun generatesValidV2SignedResourceIconPackApk() {
        val tempDir = File("build/tmp/iconpack_test")
        tempDir.mkdirs()
        val identity = ApkV2Signer.loadOrCreateSigningIdentity(File(tempDir, "keys"))

        val specs = listOf(
            ExportedAppIconSpec(
                resName = "ic_0000",
                componentInfos = listOf("ComponentInfo{com.whatsapp/com.whatsapp.Main}"),
                pngBytes = samplePng
            ),
            ExportedAppIconSpec(
                resName = "ic_0001",
                componentInfos = listOf("ComponentInfo{com.android.chrome/com.google.android.apps.chrome.Main}"),
                pngBytes = samplePng
            )
        )

        val apkBytes = IconPackApkBuilder.compileRawApkBytes(
            packageName = IconPackApkBuilder.EXPORTED_PACK_PACKAGE,
            appName = IconPackApkBuilder.EXPORTED_PACK_LABEL,
            versionCode = 1001,
            packLauncherPng = samplePng,
            appIcons = specs,
            identity = identity
        )

        val outApk = File(tempDir, "test_exported_pack.apk")
        outApk.writeBytes(apkBytes)
        assertTrue("APK should be non-empty", outApk.exists() && outApk.length() > 1000L)
    }
}
