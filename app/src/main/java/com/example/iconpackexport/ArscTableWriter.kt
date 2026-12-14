package com.example.iconpackexport

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin Android `resources.arsc` (`RES_TABLE_TYPE = 0x0002`) compiler.
 * Generates a valid binary resource table mapping:
 *  - Type 1 (`drawable`, `0x7f01xxxx`): `ic_pack_launcher` + every exported app icon PNG path
 *  - Type 2 (`xml`,      `0x7f020000`): `appfilter` -> `res/xml/appfilter.xml`
 *  - Type 3 (`string`,   `0x7f030000`): `app_name` -> `"Atelier Icon Pack"`
 */
internal object ArscTableWriter {

    private const val RES_TABLE_TYPE = 0x0002
    private const val RES_TABLE_PACKAGE_TYPE = 0x0200
    private const val RES_TABLE_TYPE_TYPE = 0x0201
    private const val RES_TABLE_TYPE_SPEC_TYPE = 0x0202

    const val RES_ID_DRAWABLE_LAUNCHER = 0x7f010000
    const val RES_ID_XML_APPFILTER = 0x7f020000
    const val RES_ID_STRING_APP_NAME = 0x7f030000

    data class DrawableRes(
        val resName: String,
        val zipPath: String
    )

    fun encode(
        packageName: String,
        appName: String,
        drawables: List<DrawableRes>,
        appfilterZipPath: String = "res/xml/appfilter.xml"
    ): ByteArray {
        // 1. Build global string pool (values for drawables, xml, string)
        val globalStrings = ArrayList<String>(drawables.size + 2)
        val drawableValueIndices = IntArray(drawables.size)
        drawables.forEachIndexed { i, d ->
            drawableValueIndices[i] = globalStrings.size
            globalStrings.add(d.zipPath)
        }
        val appfilterValueIndex = globalStrings.size
        globalStrings.add(appfilterZipPath)
        val appNameValueIndex = globalStrings.size
        globalStrings.add(appName)

        val globalPoolBytes = BinaryXmlWriter.encodeStringPoolUtf16(globalStrings)

        // 2. Build typeStrings pool: 1=drawable, 2=xml, 3=string
        val typePoolBytes = BinaryXmlWriter.encodeStringPoolUtf16(listOf("drawable", "xml", "string"))

        // 3. Build keyStrings pool
        val keyStrings = ArrayList<String>(drawables.size + 2)
        val drawableKeyIndices = IntArray(drawables.size)
        drawables.forEachIndexed { i, d ->
            drawableKeyIndices[i] = keyStrings.size
            keyStrings.add(d.resName)
        }
        val appfilterKeyIndex = keyStrings.size
        keyStrings.add("appfilter")
        val appNameKeyIndex = keyStrings.size
        keyStrings.add("app_name")

        val keyPoolBytes = BinaryXmlWriter.encodeStringPoolUtf16(keyStrings)

        // 4. Encode Type 1 (drawable) - use NODPI density (65535 = 0xFFFF) so PNG icons stay crisp 1:1
        val drawableSpec = encodeTypeSpec(typeId = 1, entryCount = drawables.size)
        val drawableType = encodeTypeChunk(
            typeId = 1,
            keyIndices = drawableKeyIndices,
            valueStringIndices = drawableValueIndices,
            density = 0xFFFF
        )

        // 5. Encode Type 2 (xml) - default config
        val xmlSpec = encodeTypeSpec(typeId = 2, entryCount = 1)
        val xmlType = encodeTypeChunk(
            typeId = 2,
            keyIndices = intArrayOf(appfilterKeyIndex),
            valueStringIndices = intArrayOf(appfilterValueIndex),
            density = 0
        )

        // 6. Encode Type 3 (string) - default config
        val stringSpec = encodeTypeSpec(typeId = 3, entryCount = 1)
        val stringType = encodeTypeChunk(
            typeId = 3,
            keyIndices = intArrayOf(appNameKeyIndex),
            valueStringIndices = intArrayOf(appNameValueIndex),
            density = 0
        )

        // 7. Assemble RES_TABLE_PACKAGE_TYPE chunk (headerSize = 288)
        val pkgHeaderSize = 288
        val pkgBodySize = typePoolBytes.size + keyPoolBytes.size +
            drawableSpec.size + drawableType.size +
            xmlSpec.size + xmlType.size +
            stringSpec.size + stringType.size
        val pkgTotalSize = pkgHeaderSize + pkgBodySize

        val pkgOut = ByteArrayOutputStream(pkgTotalSize)
        pkgOut.writeU16(RES_TABLE_PACKAGE_TYPE)
        pkgOut.writeU16(pkgHeaderSize)
        pkgOut.writeU32(pkgTotalSize)
        pkgOut.writeU32(0x7F) // package id

        // Package name: fixed 128 UTF-16 chars (256 bytes)
        for (i in 0 until 128) {
            val ch = if (i < packageName.length) packageName[i].code else 0
            pkgOut.writeU16(ch)
        }
        pkgOut.writeU32(pkgHeaderSize) // typeStrings offset from package start
        pkgOut.writeU32(3) // lastPublicType
        pkgOut.writeU32(pkgHeaderSize + typePoolBytes.size) // keyStrings offset
        pkgOut.writeU32(keyStrings.size) // lastPublicKey
        pkgOut.writeU32(0) // typeIdOffset

        pkgOut.write(typePoolBytes)
        pkgOut.write(keyPoolBytes)
        pkgOut.write(drawableSpec)
        pkgOut.write(drawableType)
        pkgOut.write(xmlSpec)
        pkgOut.write(xmlType)
        pkgOut.write(stringSpec)
        pkgOut.write(stringType)

        val pkgBytes = pkgOut.toByteArray()

        // 8. Wrap in RES_TABLE_TYPE header (headerSize = 12)
        val totalSize = 12 + globalPoolBytes.size + pkgBytes.size
        val out = ByteArrayOutputStream(totalSize)
        out.writeU16(RES_TABLE_TYPE)
        out.writeU16(12)
        out.writeU32(totalSize)
        out.writeU32(1) // packageCount
        out.write(globalPoolBytes)
        out.write(pkgBytes)
        return out.toByteArray()
    }

    private fun encodeTypeSpec(typeId: Int, entryCount: Int): ByteArray {
        val headerSize = 16
        val totalSize = headerSize + entryCount * 4
        val out = ByteArrayOutputStream(totalSize)
        out.writeU16(RES_TABLE_TYPE_SPEC_TYPE)
        out.writeU16(headerSize)
        out.writeU32(totalSize)
        out.write(typeId and 0xFF)
        out.write(0) // res0
        out.writeU16(0) // res1
        out.writeU32(entryCount)
        repeat(entryCount) { out.writeU32(0) }
        return out.toByteArray()
    }

    private fun encodeTypeChunk(
        typeId: Int,
        keyIndices: IntArray,
        valueStringIndices: IntArray,
        density: Int
    ): ByteArray {
        val entryCount = keyIndices.size
        // ResTable_type header: 20 bytes fixed + 64 bytes ResTable_config = 84 bytes
        val configSize = 64
        val headerSize = 20 + configSize
        val entriesStart = headerSize + entryCount * 4
        val entrySize = 16 // 8-byte ResTable_entry + 8-byte Res_value
        val totalSize = entriesStart + entryCount * entrySize

        val out = ByteArrayOutputStream(totalSize)
        out.writeU16(RES_TABLE_TYPE_TYPE)
        out.writeU16(headerSize)
        out.writeU32(totalSize)
        out.write(typeId and 0xFF)
        out.write(0) // flags
        out.writeU16(0) // reserved
        out.writeU32(entryCount)
        out.writeU32(entriesStart)

        // ResTable_config (64 bytes): size at [0..3], mcc/mnc [4..7], locale [8..11],
        // orientation [12], touchscreen [13], density (uint16) at [14..15]
        val config = ByteArray(configSize)
        config[0] = (configSize and 0xFF).toByte()
        config[1] = ((configSize ushr 8) and 0xFF).toByte()
        config[14] = (density and 0xFF).toByte()
        config[15] = ((density ushr 8) and 0xFF).toByte()
        out.write(config)

        // Entry offset table
        for (i in 0 until entryCount) {
            out.writeU32(i * entrySize)
        }

        // Entries (ResTable_entry + Res_value)
        for (i in 0 until entryCount) {
            // ResTable_entry (8 bytes)
            out.writeU16(8) // size
            out.writeU16(0) // flags (simple value)
            out.writeU32(keyIndices[i])
            // Res_value (8 bytes)
            out.writeU16(8) // size
            out.write(0) // res0
            out.write(BinaryXmlWriter.TYPE_STRING) // dataType = TYPE_STRING (0x03)
            out.writeU32(valueStringIndices[i])
        }
        return out.toByteArray()
    }
}
