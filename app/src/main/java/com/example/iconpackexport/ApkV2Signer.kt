package com.example.iconpackexport

import java.io.ByteArrayOutputStream
import java.io.File
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Pure-Kotlin ZIP packager (with 4-byte aligned uncompressed `resources.arsc` required by Android 11+)
 * and **APK Signature Scheme v2** (`0x7109871a`) signer using a persistent local RSA-2048 keypair
 * and self-signed X.509 v3 DER certificate.
 *
 * Keeping the same keypair inside app-private storage ensures subsequent rebuilds of the user's
 * Exported Icon Pack APK update seamlessly in-place on Android without uninstalling first.
 */
internal object ApkV2Signer {

    private const val APK_SIG_BLOCK_MAGIC = "APK Sig Block 42"
    private const val APK_SIGNATURE_SCHEME_V2_BLOCK_ID = 0x7109871a
    private const val SIG_ALGO_RSA_PKCS1_V1_5_WITH_SHA256 = 0x0103
    private const val CHUNK_SIZE_BYTES = 1024 * 1024 // 1 MiB

    data class ZipInputFile(
        val name: String,
        val bytes: ByteArray,
        val storeUncompressed: Boolean = false,
        val align4Bytes: Boolean = false
    )

    data class SigningIdentity(
        val privateKey: PrivateKey,
        val publicKey: PublicKey,
        val x509CertDer: ByteArray
    )

    fun loadOrCreateSigningIdentity(storageDir: File): SigningIdentity {
        if (!storageDir.exists()) storageDir.mkdirs()
        val privFile = File(storageDir, "export_v2_priv.pk8")
        val pubFile = File(storageDir, "export_v2_pub.x509")
        val certFile = File(storageDir, "export_v2_cert.der")

        if (privFile.exists() && pubFile.exists() && certFile.exists()) {
            try {
                val kf = KeyFactory.getInstance("RSA")
                val priv = kf.generatePrivate(PKCS8EncodedKeySpec(privFile.readBytes()))
                val pub = kf.generatePublic(X509EncodedKeySpec(pubFile.readBytes()))
                val cert = certFile.readBytes()
                if (cert.isNotEmpty()) {
                    return SigningIdentity(priv, pub, cert)
                }
            } catch (_: Exception) {
                // Regenerate below if corrupted
            }
        }

        val kpg = KeyPairGenerator.getInstance("RSA")
        kpg.initialize(2048)
        val kp = kpg.generateKeyPair()
        val certDer = buildSelfSignedX509Cert(kp)

        privFile.writeBytes(kp.private.encoded)
        pubFile.writeBytes(kp.public.encoded)
        certFile.writeBytes(certDer)
        return SigningIdentity(kp.private, kp.public, certDer)
    }

    /**
     * Packages [entries] into a valid ZIP archive with 4-byte alignment for stored entries
     * and signs the archive with APK Signature Scheme v2.
     */
    fun buildAndSignV2Apk(
        entries: List<ZipInputFile>,
        identity: SigningIdentity
    ): ByteArray {
        val zipContents = ByteArrayOutputStream()
        val centralDir = ByteArrayOutputStream()

        entries.forEach { entry ->
            val nameBytes = entry.name.toByteArray(Charsets.UTF_8)
            val crc = CRC32().apply { update(entry.bytes) }.value.toInt()
            val uncompressedSize = entry.bytes.size

            val method: Int
            val payload: ByteArray
            if (entry.storeUncompressed) {
                method = 0 // STORED
                payload = entry.bytes
            } else {
                val deflated = deflateRaw(entry.bytes)
                if (deflated.size < entry.bytes.size) {
                    method = 8 // DEFLATED
                    payload = deflated
                } else {
                    method = 0
                    payload = entry.bytes
                }
            }

            val localHeaderOffset = zipContents.size()
            val fixedHeaderLen = 30 + nameBytes.size
            val padLen = if (entry.align4Bytes && method == 0) {
                val rem = (localHeaderOffset + fixedHeaderLen) % 4
                if (rem == 0) 0 else (4 - rem)
            } else {
                0
            }

            // Local File Header (30 + name + extra)
            zipContents.writeU32(0x04034b50)
            zipContents.writeU16(20) // version needed
            zipContents.writeU16(0) // flags
            zipContents.writeU16(method)
            zipContents.writeU16(0) // mod time
            zipContents.writeU16(0x4E21) // mod date (fixed deterministic date)
            zipContents.writeU32(crc)
            zipContents.writeU32(payload.size)
            zipContents.writeU32(uncompressedSize)
            zipContents.writeU16(nameBytes.size)
            zipContents.writeU16(padLen)
            zipContents.write(nameBytes)
            repeat(padLen) { zipContents.write(0) }
            zipContents.write(payload)

            // Central Directory Header
            centralDir.writeU32(0x02014b50)
            centralDir.writeU16(20) // version made by
            centralDir.writeU16(20) // version needed
            centralDir.writeU16(0) // flags
            centralDir.writeU16(method)
            centralDir.writeU16(0) // mod time
            centralDir.writeU16(0x4E21) // mod date
            centralDir.writeU32(crc)
            centralDir.writeU32(payload.size)
            centralDir.writeU32(uncompressedSize)
            centralDir.writeU16(nameBytes.size)
            centralDir.writeU16(0) // extra len
            centralDir.writeU16(0) // comment len
            centralDir.writeU16(0) // disk start
            centralDir.writeU16(0) // internal attrs
            centralDir.writeU32(0) // external attrs
            centralDir.writeU32(localHeaderOffset)
            centralDir.write(nameBytes)
        }

        val section1Bytes = zipContents.toByteArray()
        val section3Bytes = centralDir.toByteArray()
        val originalCdOffset = section1Bytes.size
        val eocdForDigest = buildEocd(
            entryCount = entries.size,
            cdSize = section3Bytes.size,
            cdOffset = originalCdOffset
        )

        // Compute APK Signature Scheme v2 content digest across Section 1, Section 3 (CD), and EOCD
        val contentDigest = computeV2ContentDigest(section1Bytes, section3Bytes, eocdForDigest)

        // Build SignedData
        val digestsSeq = lengthPrefixed {
            writeLengthPrefixed {
                writeU32(SIG_ALGO_RSA_PKCS1_V1_5_WITH_SHA256)
                writeLengthPrefixed(contentDigest)
            }
        }
        val certsSeq = lengthPrefixed {
            writeLengthPrefixed(identity.x509CertDer)
        }
        val additionalAttrsSeq = lengthPrefixed { /* empty */ }

        val signedData = ByteArrayOutputStream().apply {
            write(digestsSeq)
            write(certsSeq)
            write(additionalAttrsSeq)
        }.toByteArray()

        // Sign SignedData with RSA-PKCS1-v1_5 SHA-256
        val signatureBytes = Signature.getInstance("SHA256withRSA").run {
            initSign(identity.privateKey)
            update(signedData)
            sign()
        }

        val signaturesSeq = lengthPrefixed {
            writeLengthPrefixed {
                writeU32(SIG_ALGO_RSA_PKCS1_V1_5_WITH_SHA256)
                writeLengthPrefixed(signatureBytes)
            }
        }
        val pubKeyDer = identity.publicKey.encoded

        val signerBytes = ByteArrayOutputStream().apply {
            writeLengthPrefixed(signedData)
            write(signaturesSeq)
            writeLengthPrefixed(pubKeyDer)
        }.toByteArray()

        val v2SchemeValue = lengthPrefixed {
            writeLengthPrefixed(signerBytes)
        }

        // Build APK Signing Block
        val pairLen = 4L + v2SchemeValue.size.toLong()
        val blockSizeAfterFirstField = (8L + pairLen) + 8L + 16L
        val apkSigBlock = ByteArrayOutputStream().apply {
            writeU64(blockSizeAfterFirstField)
            writeU64(pairLen)
            writeU32(APK_SIGNATURE_SCHEME_V2_BLOCK_ID)
            write(v2SchemeValue)
            writeU64(blockSizeAfterFirstField)
            write(APK_SIG_BLOCK_MAGIC.toByteArray(Charsets.US_ASCII))
        }.toByteArray()

        val finalCdOffset = section1Bytes.size + apkSigBlock.size
        val finalEocd = buildEocd(
            entryCount = entries.size,
            cdSize = section3Bytes.size,
            cdOffset = finalCdOffset
        )

        val finalApk = ByteArrayOutputStream(
            section1Bytes.size + apkSigBlock.size + section3Bytes.size + finalEocd.size
        )
        finalApk.write(section1Bytes)
        finalApk.write(apkSigBlock)
        finalApk.write(section3Bytes)
        finalApk.write(finalEocd)
        return finalApk.toByteArray()
    }

    private fun buildEocd(entryCount: Int, cdSize: Int, cdOffset: Int): ByteArray {
        return ByteArrayOutputStream(22).apply {
            writeU32(0x06054b50)
            writeU16(0) // disk number
            writeU16(0) // cd start disk
            writeU16(entryCount)
            writeU16(entryCount)
            writeU32(cdSize)
            writeU32(cdOffset)
            writeU16(0) // comment len
        }.toByteArray()
    }

    private fun computeV2ContentDigest(
        section1: ByteArray,
        section3: ByteArray,
        section4Eocd: ByteArray
    ): ByteArray {
        val sections = listOf(section1, section3, section4Eocd)
        val chunkDigests = ArrayList<ByteArray>()
        val sha256 = MessageDigest.getInstance("SHA-256")
        val lenBuf = ByteArray(4)

        sections.forEach { sec ->
            if (sec.isEmpty()) return@forEach
            var offset = 0
            while (offset < sec.size) {
                val len = minOf(CHUNK_SIZE_BYTES, sec.size - offset)
                sha256.reset()
                sha256.update(0xa5.toByte())
                putU32Le(lenBuf, len)
                sha256.update(lenBuf)
                sha256.update(sec, offset, len)
                chunkDigests.add(sha256.digest())
                offset += len
            }
        }

        sha256.reset()
        sha256.update(0x5a.toByte())
        putU32Le(lenBuf, chunkDigests.size)
        sha256.update(lenBuf)
        chunkDigests.forEach { sha256.update(it) }
        return sha256.digest()
    }

    private fun putU32Le(buf: ByteArray, v: Int) {
        buf[0] = (v and 0xFF).toByte()
        buf[1] = ((v ushr 8) and 0xFF).toByte()
        buf[2] = ((v ushr 16) and 0xFF).toByte()
        buf[3] = ((v ushr 24) and 0xFF).toByte()
    }

    private fun deflateRaw(input: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(input)
        deflater.finish()
        val out = ByteArrayOutputStream(input.size)
        val buf = ByteArray(8192)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) out.write(buf, 0, n) else break
        }
        deflater.end()
        return out.toByteArray()
    }

    private fun lengthPrefixed(block: ByteArrayOutputStream.() -> Unit): ByteArray {
        val inner = ByteArrayOutputStream().apply(block).toByteArray()
        return ByteArrayOutputStream(4 + inner.size).apply {
            writeU32(inner.size)
            write(inner)
        }.toByteArray()
    }

    private fun ByteArrayOutputStream.writeLengthPrefixed(bytes: ByteArray) {
        writeU32(bytes.size)
        write(bytes)
    }

    private fun ByteArrayOutputStream.writeLengthPrefixed(block: ByteArrayOutputStream.() -> Unit) {
        val inner = ByteArrayOutputStream().apply(block).toByteArray()
        writeU32(inner.size)
        write(inner)
    }

    // ---- Minimal Pure-Kotlin ASN.1 DER Self-Signed X.509 v3 Certificate Generator ----

    private fun buildSelfSignedX509Cert(keyPair: KeyPair): ByteArray {
        // AlgorithmIdentifier: sha256WithRSAEncryption (OID 1.2.840.113549.1.1.11) + NULL
        val sha256WithRsaAlgId = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)),
            byteArrayOf(0x05, 0x00)
        )

        // Subject & Issuer DN: CN=Atelier Icon Pack
        val dn = derSequence(
            derSet(
                derSequence(
                    derOid(intArrayOf(2, 5, 4, 3)), // commonName
                    derUtf8String("Atelier Icon Pack")
                )
            )
        )

        // Validity: 2020-01-01 to 2049-12-31 (UTCTime)
        val validity = derSequence(
            derUtcTime("200101000000Z"),
            derUtcTime("491231235959Z")
        )

        // Version [0] EXPLICIT INTEGER v3 (2)
        val version = derExplicitTag(0xA0, derInteger(BigInteger.valueOf(2)))
        val serial = derInteger(BigInteger.valueOf(1))
        val spki = keyPair.public.encoded // Already DER SubjectPublicKeyInfo

        val tbsCertificate = derSequence(
            version,
            serial,
            sha256WithRsaAlgId,
            dn, // issuer
            validity,
            dn, // subject
            spki
        )

        val sig = Signature.getInstance("SHA256withRSA").run {
            initSign(keyPair.private)
            update(tbsCertificate)
            sign()
        }

        return derSequence(
            tbsCertificate,
            sha256WithRsaAlgId,
            derBitString(sig)
        )
    }

    private fun derSequence(vararg items: ByteArray): ByteArray = derTag(0x30, concat(*items))
    private fun derSet(vararg items: ByteArray): ByteArray = derTag(0x31, concat(*items))
    private fun derExplicitTag(tag: Int, inner: ByteArray): ByteArray = derTag(tag, inner)
    private fun derInteger(v: BigInteger): ByteArray = derTag(0x02, v.toByteArray())
    private fun derUtf8String(s: String): ByteArray = derTag(0x0C, s.toByteArray(Charsets.UTF_8))
    private fun derUtcTime(s: String): ByteArray = derTag(0x17, s.toByteArray(Charsets.US_ASCII))
    private fun derBitString(bytes: ByteArray): ByteArray {
        val body = ByteArray(bytes.size + 1)
        body[0] = 0 // unused bits = 0
        System.arraycopy(bytes, 0, body, 1, bytes.size)
        return derTag(0x03, body)
    }

    private fun derOid(arcs: IntArray): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(arcs[0] * 40 + arcs[1])
        for (i in 2 until arcs.size) {
            var v = arcs[i]
            val stack = IntArray(6)
            var count = 0
            stack[count++] = v and 0x7F
            v = v ushr 7
            while (v > 0) {
                stack[count++] = (v and 0x7F) or 0x80
                v = v ushr 7
            }
            for (k in count - 1 downTo 0) out.write(stack[k])
        }
        return derTag(0x06, out.toByteArray())
    }

    private fun derTag(tag: Int, content: ByteArray): ByteArray {
        val out = ByteArrayOutputStream(content.size + 6)
        out.write(tag)
        val len = content.size
        when {
            len < 0x80 -> out.write(len)
            len < 0x100 -> {
                out.write(0x81)
                out.write(len)
            }
            len < 0x10000 -> {
                out.write(0x82)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
            else -> {
                out.write(0x83)
                out.write((len ushr 16) and 0xFF)
                out.write((len ushr 8) and 0xFF)
                out.write(len and 0xFF)
            }
        }
        out.write(content)
        return out.toByteArray()
    }

    private fun concat(vararg chunks: ByteArray): ByteArray {
        val total = chunks.sumOf { it.size }
        val out = ByteArray(total)
        var pos = 0
        chunks.forEach {
            System.arraycopy(it, 0, out, pos, it.size)
            pos += it.size
        }
        return out
    }
}
