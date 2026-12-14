package com.example.data

import android.graphics.Bitmap
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * High-clarity image resampling and micro-contrast text enhancer for Custom Static Widgets.
 *
 * Why this exists:
 * Android's default [Bitmap.createScaledBitmap] and ImageView GPU scaling use a plain 2x2 bilinear
 * filter, which blurs fine 1px typography (such as Periodic Table element names and formulas)
 * whenever the rendered widget pixel box differs even slightly from the source image resolution.
 *
 * This engine:
 * 1. Pre-halves with exact 2x2 area averaging for steep downscales (< 0.5x) to prevent aliasing.
 * 2. Resamples to exact 1:1 widget physical pixels using a separable 4-tap Catmull-Rom bicubic
 *    filter in fixed-point integer math (premultiplied when alpha is present so transparent cutouts
 *    never develop dark edge halos).
 * 3. Applies a thresholded, halo-clamped 3x3 Gaussian unsharp clarity pass strictly on solid
 *    interior pixels (leaving transparent cutout borders and smooth gradients 100% untouched).
 */
object HighClarityImageScaler {

    private const val WEIGHT_SHIFT = 12
    private const val WEIGHT_SCALE = 1 shl WEIGHT_SHIFT // 4096
    private const val WEIGHT_HALF = 1 shl (WEIGHT_SHIFT - 1)

    /**
     * Resamples [src] to exact [targetW] x [targetH] using anti-aliased separable Catmull-Rom
     * bicubic interpolation while preserving full ARGB_8888 transparency without edge fringing.
     */
    fun resampleBicubicPreservingAlpha(
        src: Bitmap,
        targetW: Int,
        targetH: Int,
        isOpaque: Boolean
    ): Bitmap {
        val dstW = targetW.coerceAtLeast(1)
        val dstH = targetH.coerceAtLeast(1)
        var curW = src.width
        var curH = src.height
        if (curW == dstW && curH == dstH) return src

        var curPixels = IntArray(curW * curH)
        src.getPixels(curPixels, 0, curW, 0, 0, curW, curH)

        // Premultiply RGB by alpha so transparent pixels never bleed dark fringes into bright edges.
        if (!isOpaque) {
            premultiplyInPlace(curPixels)
        }

        // Exact 2x2 box pre-halving whenever downscale ratio is steeper than 0.5x
        while (curW > dstW * 2 && curH > dstH * 2) {
            val nextW = curW ushr 1
            val nextH = curH ushr 1
            curPixels = boxHalve2x2(curPixels, curW, curH, nextW, nextH, isOpaque)
            curW = nextW
            curH = nextH
        }

        val finalPixels = if (curW == dstW && curH == dstH) {
            curPixels
        } else {
            val horiz = if (curW == dstW) {
                curPixels
            } else {
                resampleHorizontalCatmullRom(curPixels, curW, curH, dstW, isOpaque)
            }
            if (curH == dstH) {
                horiz
            } else {
                resampleVerticalCatmullRom(horiz, dstW, curH, dstH, isOpaque)
            }
        }

        if (!isOpaque) {
            unpremultiplyInPlace(finalPixels)
        }

        return Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888).apply {
            setPixels(finalPixels, 0, dstW, 0, 0, dstW, dstH)
        }
    }

    /**
     * Subtle thresholded 3x3 unsharp clarity pass tuned for small high-density text on widgets.
     * - Keeps smooth gradients/photos clean via a noise deadzone (abs(diff) <= 3).
     * - Caps per-channel boost to prevent white ringing halos.
     * - Leaves transparent/anti-aliased cutout borders 100% bit-for-bit untouched.
     */
    fun applySubtleTextClarity(
        src: Bitmap,
        amount: Float = 0.42f,
        isOpaque: Boolean
    ): Bitmap {
        val w = src.width
        val h = src.height
        if (w < 3 || h < 3 || amount <= 0.01f) return src

        val srcPixels = IntArray(w * h)
        src.getPixels(srcPixels, 0, w, 0, 0, w, h)
        val outPixels = IntArray(w * h)

        // Copy outer 1px border untouched
        System.arraycopy(srcPixels, 0, outPixels, 0, w)
        System.arraycopy(srcPixels, (h - 1) * w, outPixels, (h - 1) * w, w)

        val amountFixed = (amount.coerceIn(0f, 0.85f) * 256f).roundToInt()
        val deadzone = 3
        val maxDelta = 52

        if (isOpaque) {
            for (y in 1 until h - 1) {
                val rowUp = (y - 1) * w
                val row = y * w
                val rowDn = (y + 1) * w
                outPixels[row] = srcPixels[row]
                outPixels[row + w - 1] = srcPixels[row + w - 1]

                for (x in 1 until w - 1) {
                    val idx = row + x
                    val c = srcPixels[idx]
                    val l = srcPixels[idx - 1]
                    val r = srcPixels[idx + 1]
                    val t = srcPixels[rowUp + x]
                    val b = srcPixels[rowDn + x]
                    val tl = srcPixels[rowUp + x - 1]
                    val tr = srcPixels[rowUp + x + 1]
                    val bl = srcPixels[rowDn + x - 1]
                    val br = srcPixels[rowDn + x + 1]

                    val cR = (c ushr 16) and 0xFF
                    val cG = (c ushr 8) and 0xFF
                    val cB = c and 0xFF

                    val blurR = (
                        (cR shl 2) +
                            (((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF) + ((t ushr 16) and 0xFF) + ((b ushr 16) and 0xFF) shl 1) +
                            ((tl ushr 16) and 0xFF) + ((tr ushr 16) and 0xFF) + ((bl ushr 16) and 0xFF) + ((br ushr 16) and 0xFF) + 8
                        ) ushr 4

                    val blurG = (
                        (cG shl 2) +
                            (((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF) + ((t ushr 8) and 0xFF) + ((b ushr 8) and 0xFF) shl 1) +
                            ((tl ushr 8) and 0xFF) + ((tr ushr 8) and 0xFF) + ((bl ushr 8) and 0xFF) + ((br ushr 8) and 0xFF) + 8
                        ) ushr 4

                    val blurB = (
                        (cB shl 2) +
                            ((l and 0xFF) + (r and 0xFF) + (t and 0xFF) + (b and 0xFF) shl 1) +
                            (tl and 0xFF) + (tr and 0xFF) + (bl and 0xFF) + (br and 0xFF) + 8
                        ) ushr 4

                    val nR = applyChannelClarity(cR, blurR, amountFixed, deadzone, maxDelta)
                    val nG = applyChannelClarity(cG, blurG, amountFixed, deadzone, maxDelta)
                    val nB = applyChannelClarity(cB, blurB, amountFixed, deadzone, maxDelta)

                    outPixels[idx] = (0xFF shl 24) or (nR shl 16) or (nG shl 8) or nB
                }
            }
        } else {
            for (y in 1 until h - 1) {
                val rowUp = (y - 1) * w
                val row = y * w
                val rowDn = (y + 1) * w
                outPixels[row] = srcPixels[row]
                outPixels[row + w - 1] = srcPixels[row + w - 1]

                for (x in 1 until w - 1) {
                    val idx = row + x
                    val c = srcPixels[idx]
                    val cA = c ushr 24
                    if (cA < 245) {
                        outPixels[idx] = c
                        continue
                    }
                    val l = srcPixels[idx - 1]
                    val r = srcPixels[idx + 1]
                    val t = srcPixels[rowUp + x]
                    val b = srcPixels[rowDn + x]
                    val tl = srcPixels[rowUp + x - 1]
                    val tr = srcPixels[rowUp + x + 1]
                    val bl = srcPixels[rowDn + x - 1]
                    val br = srcPixels[rowDn + x + 1]

                    // Never touch pixels adjacent to transparent/semi-transparent borders
                    if ((l ushr 24) < 245 || (r ushr 24) < 245 ||
                        (t ushr 24) < 245 || (b ushr 24) < 245 ||
                        (tl ushr 24) < 245 || (tr ushr 24) < 245 ||
                        (bl ushr 24) < 245 || (br ushr 24) < 245
                    ) {
                        outPixels[idx] = c
                        continue
                    }

                    val cR = (c ushr 16) and 0xFF
                    val cG = (c ushr 8) and 0xFF
                    val cB = c and 0xFF

                    val blurR = (
                        (cR shl 2) +
                            (((l ushr 16) and 0xFF) + ((r ushr 16) and 0xFF) + ((t ushr 16) and 0xFF) + ((b ushr 16) and 0xFF) shl 1) +
                            ((tl ushr 16) and 0xFF) + ((tr ushr 16) and 0xFF) + ((bl ushr 16) and 0xFF) + ((br ushr 16) and 0xFF) + 8
                        ) ushr 4

                    val blurG = (
                        (cG shl 2) +
                            (((l ushr 8) and 0xFF) + ((r ushr 8) and 0xFF) + ((t ushr 8) and 0xFF) + ((b ushr 8) and 0xFF) shl 1) +
                            ((tl ushr 8) and 0xFF) + ((tr ushr 8) and 0xFF) + ((bl ushr 8) and 0xFF) + ((br ushr 8) and 0xFF) + 8
                        ) ushr 4

                    val blurB = (
                        (cB shl 2) +
                            ((l and 0xFF) + (r and 0xFF) + (t and 0xFF) + (b and 0xFF) shl 1) +
                            (tl and 0xFF) + (tr and 0xFF) + (bl and 0xFF) + (br and 0xFF) + 8
                        ) ushr 4

                    val nR = applyChannelClarity(cR, blurR, amountFixed, deadzone, maxDelta)
                    val nG = applyChannelClarity(cG, blurG, amountFixed, deadzone, maxDelta)
                    val nB = applyChannelClarity(cB, blurB, amountFixed, deadzone, maxDelta)

                    outPixels[idx] = (c and 0xFF000000.toInt()) or (nR shl 16) or (nG shl 8) or nB
                }
            }
        }

        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply {
            setPixels(outPixels, 0, w, 0, 0, w, h)
        }
    }

    private fun applyChannelClarity(
        value: Int,
        blur: Int,
        amountFixed: Int,
        deadzone: Int,
        maxDelta: Int
    ): Int {
        val diff = value - blur
        if (abs(diff) <= deadzone) return value
        val rawDelta = (diff * amountFixed) / 256
        val delta = rawDelta.coerceIn(-maxDelta, maxDelta)
        return (value + delta).coerceIn(0, 255)
    }

    private fun premultiplyInPlace(pixels: IntArray) {
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = p ushr 24
            if (a == 255) continue
            if (a == 0) {
                pixels[i] = 0
                continue
            }
            val r = (((p ushr 16) and 0xFF) * a + 127) / 255
            val g = (((p ushr 8) and 0xFF) * a + 127) / 255
            val b = ((p and 0xFF) * a + 127) / 255
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun unpremultiplyInPlace(pixels: IntArray) {
        for (i in pixels.indices) {
            val p = pixels[i]
            val a = p ushr 24
            if (a == 255) continue
            if (a == 0) {
                pixels[i] = 0
                continue
            }
            val halfA = a ushr 1
            val r = ((((p ushr 16) and 0xFF) * 255 + halfA) / a).coerceIn(0, 255)
            val g = ((((p ushr 8) and 0xFF) * 255 + halfA) / a).coerceIn(0, 255)
            val b = (((p and 0xFF) * 255 + halfA) / a).coerceIn(0, 255)
            pixels[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
    }

    private fun boxHalve2x2(
        src: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        dstH: Int,
        isOpaque: Boolean
    ): IntArray {
        val out = IntArray(dstW * dstH)
        val maxX = srcW - 1
        val maxY = srcH - 1
        for (y in 0 until dstH) {
            val sy0 = y shl 1
            val sy1 = if (sy0 + 1 <= maxY) sy0 + 1 else maxY
            val r0 = sy0 * srcW
            val r1 = sy1 * srcW
            val outRow = y * dstW
            for (x in 0 until dstW) {
                val sx0 = x shl 1
                val sx1 = if (sx0 + 1 <= maxX) sx0 + 1 else maxX
                val p00 = src[r0 + sx0]
                val p10 = src[r0 + sx1]
                val p01 = src[r1 + sx0]
                val p11 = src[r1 + sx1]
                val a = if (isOpaque) {
                    255
                } else {
                    ((p00 ushr 24) + (p10 ushr 24) + (p01 ushr 24) + (p11 ushr 24) + 2) ushr 2
                }
                val r = (((p00 ushr 16) and 0xFF) + ((p10 ushr 16) and 0xFF) + ((p01 ushr 16) and 0xFF) + ((p11 ushr 16) and 0xFF) + 2) ushr 2
                val g = (((p00 ushr 8) and 0xFF) + ((p10 ushr 8) and 0xFF) + ((p01 ushr 8) and 0xFF) + ((p11 ushr 8) and 0xFF) + 2) ushr 2
                val b = ((p00 and 0xFF) + (p10 and 0xFF) + (p01 and 0xFF) + (p11 and 0xFF) + 2) ushr 2
                out[outRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        return out
    }

    private fun buildCatmullRomTable(srcLen: Int, dstLen: Int): Pair<IntArray, IntArray> {
        val indices = IntArray(dstLen * 4)
        val weights = IntArray(dstLen * 4)
        val scale = srcLen.toDouble() / dstLen.toDouble()
        val maxIdx = srcLen - 1

        for (i in 0 until dstLen) {
            val srcPos = (i + 0.5) * scale - 0.5
            val base = floor(srcPos).toInt()
            val t = srcPos - base
            val t2 = t * t
            val t3 = t2 * t

            val w0f = -0.5 * t + t2 - 0.5 * t3
            val w2f = 0.5 * t + 2.0 * t2 - 1.5 * t3
            val w3f = -0.5 * t2 + 0.5 * t3

            val k0 = (w0f * WEIGHT_SCALE).roundToInt()
            val k2 = (w2f * WEIGHT_SCALE).roundToInt()
            val k3 = (w3f * WEIGHT_SCALE).roundToInt()
            val k1 = WEIGHT_SCALE - k0 - k2 - k3

            val offset = i shl 2
            indices[offset] = (base - 1).coerceIn(0, maxIdx)
            indices[offset + 1] = base.coerceIn(0, maxIdx)
            indices[offset + 2] = (base + 1).coerceIn(0, maxIdx)
            indices[offset + 3] = (base + 2).coerceIn(0, maxIdx)

            weights[offset] = k0
            weights[offset + 1] = k1
            weights[offset + 2] = k2
            weights[offset + 3] = k3
        }
        return indices to weights
    }

    private fun resampleHorizontalCatmullRom(
        src: IntArray,
        srcW: Int,
        srcH: Int,
        dstW: Int,
        isOpaque: Boolean
    ): IntArray {
        val (idxTbl, wgtTbl) = buildCatmullRomTable(srcW, dstW)
        val out = IntArray(dstW * srcH)

        if (isOpaque) {
            for (y in 0 until srcH) {
                val srcRow = y * srcW
                val dstRow = y * dstW
                for (x in 0 until dstW) {
                    val o = x shl 2
                    val p0 = src[srcRow + idxTbl[o]]
                    val p1 = src[srcRow + idxTbl[o + 1]]
                    val p2 = src[srcRow + idxTbl[o + 2]]
                    val p3 = src[srcRow + idxTbl[o + 3]]

                    val k0 = wgtTbl[o]
                    val k1 = wgtTbl[o + 1]
                    val k2 = wgtTbl[o + 2]
                    val k3 = wgtTbl[o + 3]

                    val r = (((p0 ushr 16) and 0xFF) * k0 + ((p1 ushr 16) and 0xFF) * k1 + ((p2 ushr 16) and 0xFF) * k2 + ((p3 ushr 16) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT
                    val g = (((p0 ushr 8) and 0xFF) * k0 + ((p1 ushr 8) and 0xFF) * k1 + ((p2 ushr 8) and 0xFF) * k2 + ((p3 ushr 8) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT
                    val b = ((p0 and 0xFF) * k0 + (p1 and 0xFF) * k1 + (p2 and 0xFF) * k2 + (p3 and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT

                    out[dstRow + x] = (0xFF shl 24) or
                        (r.coerceIn(0, 255) shl 16) or
                        (g.coerceIn(0, 255) shl 8) or
                        b.coerceIn(0, 255)
                }
            }
        } else {
            for (y in 0 until srcH) {
                val srcRow = y * srcW
                val dstRow = y * dstW
                for (x in 0 until dstW) {
                    val o = x shl 2
                    val p0 = src[srcRow + idxTbl[o]]
                    val p1 = src[srcRow + idxTbl[o + 1]]
                    val p2 = src[srcRow + idxTbl[o + 2]]
                    val p3 = src[srcRow + idxTbl[o + 3]]

                    val k0 = wgtTbl[o]
                    val k1 = wgtTbl[o + 1]
                    val k2 = wgtTbl[o + 2]
                    val k3 = wgtTbl[o + 3]

                    val a = (((p0 ushr 24) * k0 + (p1 ushr 24) * k1 + (p2 ushr 24) * k2 + (p3 ushr 24) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, 255)
                    if (a == 0) {
                        out[dstRow + x] = 0
                        continue
                    }
                    val r = ((((p0 ushr 16) and 0xFF) * k0 + ((p1 ushr 16) and 0xFF) * k1 + ((p2 ushr 16) and 0xFF) * k2 + ((p3 ushr 16) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)
                    val g = ((((p0 ushr 8) and 0xFF) * k0 + ((p1 ushr 8) and 0xFF) * k1 + ((p2 ushr 8) and 0xFF) * k2 + ((p3 ushr 8) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)
                    val b = (((p0 and 0xFF) * k0 + (p1 and 0xFF) * k1 + (p2 and 0xFF) * k2 + (p3 and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)

                    out[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return out
    }

    private fun resampleVerticalCatmullRom(
        src: IntArray,
        width: Int,
        srcH: Int,
        dstH: Int,
        isOpaque: Boolean
    ): IntArray {
        val (idxTbl, wgtTbl) = buildCatmullRomTable(srcH, dstH)
        val out = IntArray(width * dstH)

        if (isOpaque) {
            for (y in 0 until dstH) {
                val o = y shl 2
                val r0 = idxTbl[o] * width
                val r1 = idxTbl[o + 1] * width
                val r2 = idxTbl[o + 2] * width
                val r3 = idxTbl[o + 3] * width

                val k0 = wgtTbl[o]
                val k1 = wgtTbl[o + 1]
                val k2 = wgtTbl[o + 2]
                val k3 = wgtTbl[o + 3]

                val dstRow = y * width
                for (x in 0 until width) {
                    val p0 = src[r0 + x]
                    val p1 = src[r1 + x]
                    val p2 = src[r2 + x]
                    val p3 = src[r3 + x]

                    val r = (((p0 ushr 16) and 0xFF) * k0 + ((p1 ushr 16) and 0xFF) * k1 + ((p2 ushr 16) and 0xFF) * k2 + ((p3 ushr 16) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT
                    val g = (((p0 ushr 8) and 0xFF) * k0 + ((p1 ushr 8) and 0xFF) * k1 + ((p2 ushr 8) and 0xFF) * k2 + ((p3 ushr 8) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT
                    val b = ((p0 and 0xFF) * k0 + (p1 and 0xFF) * k1 + (p2 and 0xFF) * k2 + (p3 and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT

                    out[dstRow + x] = (0xFF shl 24) or
                        (r.coerceIn(0, 255) shl 16) or
                        (g.coerceIn(0, 255) shl 8) or
                        b.coerceIn(0, 255)
                }
            }
        } else {
            for (y in 0 until dstH) {
                val o = y shl 2
                val r0 = idxTbl[o] * width
                val r1 = idxTbl[o + 1] * width
                val r2 = idxTbl[o + 2] * width
                val r3 = idxTbl[o + 3] * width

                val k0 = wgtTbl[o]
                val k1 = wgtTbl[o + 1]
                val k2 = wgtTbl[o + 2]
                val k3 = wgtTbl[o + 3]

                val dstRow = y * width
                for (x in 0 until width) {
                    val p0 = src[r0 + x]
                    val p1 = src[r1 + x]
                    val p2 = src[r2 + x]
                    val p3 = src[r3 + x]

                    val a = (((p0 ushr 24) * k0 + (p1 ushr 24) * k1 + (p2 ushr 24) * k2 + (p3 ushr 24) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, 255)
                    if (a == 0) {
                        out[dstRow + x] = 0
                        continue
                    }
                    val r = ((((p0 ushr 16) and 0xFF) * k0 + ((p1 ushr 16) and 0xFF) * k1 + ((p2 ushr 16) and 0xFF) * k2 + ((p3 ushr 16) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)
                    val g = ((((p0 ushr 8) and 0xFF) * k0 + ((p1 ushr 8) and 0xFF) * k1 + ((p2 ushr 8) and 0xFF) * k2 + ((p3 ushr 8) and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)
                    val b = (((p0 and 0xFF) * k0 + (p1 and 0xFF) * k1 + (p2 and 0xFF) * k2 + (p3 and 0xFF) * k3 + WEIGHT_HALF) shr WEIGHT_SHIFT).coerceIn(0, a)

                    out[dstRow + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
                }
            }
        }
        return out
    }
}
