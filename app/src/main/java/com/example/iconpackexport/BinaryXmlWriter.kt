package com.example.iconpackexport

import java.io.ByteArrayOutputStream

/**
 * Pure-Kotlin Android Binary XML (AXML) encoder (`RES_XML_TYPE = 0x0003`).
 * Produces spec-compliant binary `AndroidManifest.xml` and `res/xml/appfilter.xml` files
 * natively parsed by Android's `PackageParser` and `AssetManager` (API 26–36).
 */
internal object BinaryXmlWriter {

    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val RES_XML_TYPE = 0x0003
    private const val RES_XML_START_NAMESPACE_TYPE = 0x0100
    private const val RES_XML_END_NAMESPACE_TYPE = 0x0101
    private const val RES_XML_START_ELEMENT_TYPE = 0x0102
    private const val RES_XML_END_ELEMENT_TYPE = 0x0103
    private const val RES_XML_RESOURCE_MAP_TYPE = 0x0180

    const val ANDROID_NS = "http://schemas.android.com/apk/res/android"

    const val TYPE_REFERENCE = 0x01
    const val TYPE_STRING = 0x03
    const val TYPE_INT_DEC = 0x10
    const val TYPE_INT_BOOLEAN = 0x12

    data class XmlAttr(
        val namespace: String?,
        val name: String,
        val resId: Int, // 0 if no android.R.attr resource ID
        val valueType: Int,
        val rawString: String?, // non-null for TYPE_STRING
        val intData: Int = 0
    )

    data class XmlNode(
        val name: String,
        val attributes: List<XmlAttr> = emptyList(),
        val children: List<XmlNode> = emptyList()
    )

    fun encode(root: XmlNode, includeAndroidNamespace: Boolean = true): ByteArray {
        // 1. Collect all attribute names with non-zero Android resIds FIRST so string index == resMap index
        val resAttrMap = LinkedHashMap<String, Int>()
        val otherStrings = LinkedHashSet<String>()

        fun collectStrings(node: XmlNode) {
            otherStrings.add(node.name)
            node.attributes.forEach { attr ->
                if (attr.resId != 0) {
                    resAttrMap.putIfAbsent(attr.name, attr.resId)
                } else {
                    otherStrings.add(attr.name)
                }
                if (attr.namespace != null) otherStrings.add(attr.namespace)
                if (attr.rawString != null) otherStrings.add(attr.rawString)
            }
            node.children.forEach { collectStrings(it) }
        }

        if (includeAndroidNamespace) {
            otherStrings.add("android")
            otherStrings.add(ANDROID_NS)
        }
        collectStrings(root)

        // Build ordered string list: resAttrMap keys first, then remaining unique strings
        val stringList = ArrayList<String>(resAttrMap.size + otherStrings.size)
        val resIds = ArrayList<Int>(resAttrMap.size)
        resAttrMap.forEach { (name, id) ->
            stringList.add(name)
            resIds.add(id)
        }
        otherStrings.forEach { s ->
            if (!resAttrMap.containsKey(s)) {
                stringList.add(s)
            }
        }
        val stringIndex = HashMap<String, Int>(stringList.size * 2)
        stringList.forEachIndexed { idx, s -> stringIndex[s] = idx }

        fun idxOf(s: String?): Int = if (s == null) -1 else (stringIndex[s] ?: -1)

        // 2. Encode string pool (UTF-16LE)
        val stringPoolBytes = encodeStringPoolUtf16(stringList)

        // 3. Encode optional resource map
        val resMapBytes = if (resIds.isNotEmpty()) {
            val out = ByteArrayOutputStream()
            val chunkSize = 8 + resIds.size * 4
            out.writeU16(RES_XML_RESOURCE_MAP_TYPE)
            out.writeU16(8)
            out.writeU32(chunkSize)
            resIds.forEach { out.writeU32(it) }
            out.toByteArray()
        } else {
            ByteArray(0)
        }

        // 4. Encode XML tree chunks
        val body = ByteArrayOutputStream()
        var lineNum = 1

        if (includeAndroidNamespace) {
            val prefixIdx = idxOf("android")
            val uriIdx = idxOf(ANDROID_NS)
            body.writeU16(RES_XML_START_NAMESPACE_TYPE)
            body.writeU16(16)
            body.writeU32(24)
            body.writeU32(lineNum++)
            body.writeU32(-1)
            body.writeU32(prefixIdx)
            body.writeU32(uriIdx)
        }

        fun writeNode(node: XmlNode) {
            val startLine = lineNum++
            // Sort attributes: android namespace attributes ascending by resId first, then non-ns attrs
            val sortedAttrs = node.attributes.sortedWith(
                compareBy<XmlAttr> { it.resId == 0 }.thenBy { it.resId }.thenBy { it.name }
            )
            val attrCount = sortedAttrs.size
            val chunkSize = 36 + attrCount * 20

            body.writeU16(RES_XML_START_ELEMENT_TYPE)
            body.writeU16(16) // ResXMLTree_node header size
            body.writeU32(chunkSize)
            body.writeU32(startLine)
            body.writeU32(-1) // comment
            body.writeU32(-1) // element namespace
            body.writeU32(idxOf(node.name))
            body.writeU16(20) // attributeStart
            body.writeU16(20) // attributeSize
            body.writeU16(attrCount)
            body.writeU16(0) // idIndex
            body.writeU16(0) // classIndex
            body.writeU16(0) // styleIndex

            sortedAttrs.forEach { attr ->
                body.writeU32(idxOf(attr.namespace))
                body.writeU32(idxOf(attr.name))
                val rawStrIdx = if (attr.valueType == TYPE_STRING && attr.rawString != null) {
                    idxOf(attr.rawString)
                } else {
                    -1
                }
                body.writeU32(rawStrIdx)
                // Res_value (8 bytes)
                body.writeU16(8)
                body.write(0) // res0
                body.write(attr.valueType and 0xFF)
                val dataVal = if (attr.valueType == TYPE_STRING) rawStrIdx else attr.intData
                body.writeU32(dataVal)
            }

            node.children.forEach { writeNode(it) }

            body.writeU16(RES_XML_END_ELEMENT_TYPE)
            body.writeU16(16)
            body.writeU32(24)
            body.writeU32(lineNum++)
            body.writeU32(-1)
            body.writeU32(-1)
            body.writeU32(idxOf(node.name))
        }

        writeNode(root)

        if (includeAndroidNamespace) {
            val prefixIdx = idxOf("android")
            val uriIdx = idxOf(ANDROID_NS)
            body.writeU16(RES_XML_END_NAMESPACE_TYPE)
            body.writeU16(16)
            body.writeU32(24)
            body.writeU32(lineNum)
            body.writeU32(-1)
            body.writeU32(prefixIdx)
            body.writeU32(uriIdx)
        }

        val bodyBytes = body.toByteArray()
        val totalSize = 8 + stringPoolBytes.size + resMapBytes.size + bodyBytes.size
        val finalOut = ByteArrayOutputStream(totalSize)
        finalOut.writeU16(RES_XML_TYPE)
        finalOut.writeU16(8)
        finalOut.writeU32(totalSize)
        finalOut.write(stringPoolBytes)
        finalOut.write(resMapBytes)
        finalOut.write(bodyBytes)
        return finalOut.toByteArray()
    }

    /**
     * Encodes a UTF-16LE `ResStringPool` chunk padded to a 4-byte boundary.
     * Shared by both [BinaryXmlWriter] and [ArscTableWriter].
     */
    fun encodeStringPoolUtf16(strings: List<String>): ByteArray {
        val offsets = IntArray(strings.size)
        val stringsData = ByteArrayOutputStream()

        strings.forEachIndexed { i, str ->
            offsets[i] = stringsData.size()
            val len = str.length
            if (len < 0x8000) {
                stringsData.writeU16(len)
            } else {
                stringsData.writeU16(((len shr 16) and 0x7FFF) or 0x8000)
                stringsData.writeU16(len and 0xFFFF)
            }
            for (c in str) {
                stringsData.writeU16(c.code)
            }
            stringsData.writeU16(0) // UTF-16 null terminator
        }

        // Pad string data to 4-byte alignment
        while (stringsData.size() % 4 != 0) {
            stringsData.write(0)
        }
        val rawStrings = stringsData.toByteArray()

        val headerSize = 28
        val offsetsBytesSize = strings.size * 4
        val stringsStart = headerSize + offsetsBytesSize
        val totalSize = stringsStart + rawStrings.size

        val out = ByteArrayOutputStream(totalSize)
        out.writeU16(RES_STRING_POOL_TYPE)
        out.writeU16(headerSize)
        out.writeU32(totalSize)
        out.writeU32(strings.size) // stringCount
        out.writeU32(0) // styleCount
        out.writeU32(0) // flags (UTF-16LE, unsorted)
        out.writeU32(stringsStart)
        out.writeU32(0) // stylesStart
        offsets.forEach { out.writeU32(it) }
        out.write(rawStrings)
        return out.toByteArray()
    }
}

internal fun ByteArrayOutputStream.writeU16(v: Int) {
    write(v and 0xFF)
    write((v ushr 8) and 0xFF)
}

internal fun ByteArrayOutputStream.writeU32(v: Int) {
    write(v and 0xFF)
    write((v ushr 8) and 0xFF)
    write((v ushr 16) and 0xFF)
    write((v ushr 24) and 0xFF)
}

internal fun ByteArrayOutputStream.writeU64(v: Long) {
    for (shift in 0 until 64 step 8) {
        write(((v ushr shift) and 0xFFL).toInt())
    }
}
