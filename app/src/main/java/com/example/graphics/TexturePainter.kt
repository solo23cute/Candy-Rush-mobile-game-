package com.example.graphics

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withRotation
import androidx.core.graphics.withTranslation
import com.example.data.BiomeTheme
import com.example.data.GameCatalog
import com.example.data.MakerSkinDef
import com.example.data.RecolorMode
import com.example.data.SkinDef
import com.example.data.TrailDef
import com.example.data.TrailKind
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

object TexturePainter {

    fun loadAssetBitmap(context: Context, assetPath: String, maxDim: Int = 512): Bitmap? = runCatching {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
        var sample = 1
        while (opts.outWidth / sample > maxDim || opts.outHeight / sample > maxDim) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        context.assets.open(assetPath).use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()

    fun loadMaskedIconBitmap(
        context: Context,
        assetPath: String,
        size: Int = 128,
        circleClip: Boolean = true,
        darkCutoff: Int = 48
    ): Bitmap? {
        val raw = loadAssetBitmap(context, assetPath, maxDim = size * 2) ?: return null
        val scaled = raw.scale(size, size)
        if (raw !== scaled) raw.recycle()
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        val half = size / 2f
        val maxR = half * 0.94f
        for (y in 0 until size) {
            for (x in 0 until size) {
                val idx = y * size + x
                val c = pixels[idx]
                val r = (c ushr 16) and 0xFF
                val g = (c ushr 8) and 0xFF
                val b = c and 0xFF
                val luma = (r * 3 + g * 6 + b) / 10
                val dx = x - half
                val dy = y - half
                val dist = kotlin.math.sqrt(dx * dx + dy * dy)
                var alpha = (c ushr 24) and 0xFF
                if (circleClip && dist > maxR) {
                    alpha = 0
                } else if (circleClip && dist > maxR * 0.88f) {
                    val f = ((maxR - dist) / (maxR * 0.12f)).coerceIn(0f, 1f)
                    alpha = (alpha * f).toInt()
                }
                if (luma < darkCutoff) {
                    val f = ((luma - (darkCutoff * 0.35f)) / (darkCutoff * 0.65f)).coerceIn(0f, 1f)
                    alpha = (alpha * f).toInt()
                }
                pixels[idx] = (alpha shl 24) or (c and 0x00FFFFFF)
            }
        }
        val out = createBitmap(size, size)
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        scaled.recycle()
        return out
    }

    fun rgbToHsl(r: Int, g: Int, b: Int, out: FloatArray) {
        val rf = r / 255f
        val gf = g / 255f
        val bf = b / 255f
        val maxC = max(rf, max(gf, bf))
        val minC = min(rf, min(gf, bf))
        var h = 0f
        var s = 0f
        val l = (maxC + minC) * 0.5f
        if (maxC != minC) {
            val d = maxC - minC
            s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
            h = when (maxC) {
                rf -> (gf - bf) / d + (if (gf < bf) 6f else 0f)
                gf -> (bf - rf) / d + 2f
                else -> (rf - gf) / d + 4f
            }
            h /= 6f
        }
        out[0] = h
        out[1] = s
        out[2] = l
    }

    private fun hue2rgb(p: Float, q: Float, tIn: Float): Float {
        var t = tIn
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        if (t < 1f / 6f) return p + (q - p) * 6f * t
        if (t < 1f / 2f) return q
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f
        return p
    }

    fun hslToRgb(h: Float, s: Float, l: Float): Int {
        val r: Float
        val g: Float
        val b: Float
        if (s == 0f) {
            r = l; g = l; b = l
        } else {
            val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
            val p = 2f * l - q
            r = hue2rgb(p, q, h + 1f / 3f)
            g = hue2rgb(p, q, h)
            b = hue2rgb(p, q, h - 1f / 3f)
        }
        val ri = (r * 255f).roundToInt().coerceIn(0, 255)
        val gi = (g * 255f).roundToInt().coerceIn(0, 255)
        val bi = (b * 255f).roundToInt().coerceIn(0, 255)
        return Color.argb(255, ri, gi, bi)
    }

    /**
     * The average color of the body of [source]. Eye, pupil and mouth pixels are skipped, so a
     * bright eye does not wash the color out.
     */
    fun averageBodyColor(source: Bitmap): Int? {
        val size = 96
        val scaled = source.scale(size, size)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        val hsl = FloatArray(3)
        var sx = 0f
        var sy = 0f
        var satSum = 0f
        var lightSum = 0f
        var n = 0
        for (c in pixels) {
            if (((c ushr 24) and 0xFF) < 8) continue
            if (isFeaturePixel(c, hsl)) continue
            val angle = hsl[0] * 6.2831855f
            val w = hsl[1].coerceAtLeast(0.05f)
            sx += kotlin.math.cos(angle) * w
            sy += kotlin.math.sin(angle) * w
            satSum += hsl[1]
            lightSum += hsl[2]
            n++
        }
        if (n == 0) return null
        var hue = kotlin.math.atan2(sy, sx) / 6.2831855f
        if (hue < 0f) hue += 1f
        val sat = (satSum / n).coerceIn(0.05f, 0.95f)
        val light = (lightSum / n).coerceIn(0.08f, 0.92f)
        return hslToRgb(hue, sat, light)
    }

    /** One texel of a mirrored tile, so a repeated picture shows no hard seam. */
    private fun mirrorTile(v: Int, size: Int): Int {
        val m = v % (size * 2)
        return if (m < size) m else size * 2 - 1 - m
    }

    /**
     * Fills [source] with the pattern of [pattern], repeated over the texture, so the pattern sits
     * on the model without a UV seam. The shading of [source] and its eyes stay.
     */
    fun patternOnModelBitmap(
        source: Bitmap?,
        pattern: Bitmap?,
        repeat: Int = 3,
        size: Int = 512,
        onlyEyes: Boolean = false,
        preserveEyes: Boolean = true
    ): Bitmap? {
        if (source == null || pattern == null) return null
        val out = source.scale(size, size).copy(Bitmap.Config.ARGB_8888, true)
        val pat = pattern.scale(size, size)
        val outPx = IntArray(size * size)
        val patPx = IntArray(size * size)
        out.getPixels(outPx, 0, size, 0, 0, size, size)
        pat.getPixels(patPx, 0, size, 0, 0, size, size)
        // A model without eyes takes the pattern on its whole body.
        val eyes = if (preserveEyes) eyeMask(source, size, onlyEyes) else null
        val hsl = FloatArray(3)
        // The mean body light keeps a dark model dark and a bright model bright.
        var lightSum = 0f
        var count = 0
        for (i in outPx.indices) {
            if (eyes != null && eyes[i] != 0) continue
            val c = outPx[i]
            rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
            lightSum += hsl[2]
            count++
        }
        val meanLight = if (count == 0) 0.5f else (lightSum / count).coerceAtLeast(0.08f)
        val r = repeat.coerceAtLeast(1)
        val modelHsl = FloatArray(3)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val i = y * size + x
                if (eyes != null && eyes[i] != 0) {
                    outPx[i] = eyes[i]
                    continue
                }
                val p = patPx[mirrorTile(y * r, size) * size + mirrorTile(x * r, size)]
                if (((p ushr 24) and 0xFF) < 8) continue
                val m = outPx[i]
                rgbToHsl((m ushr 16) and 0xFF, (m ushr 8) and 0xFF, m and 0xFF, modelHsl)
                rgbToHsl((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF, hsl)
                val light = (hsl[2] * (modelHsl[2] / meanLight)).coerceIn(0.05f, 0.95f)
                val rgb = hslToRgb(hsl[0], hsl[1], light)
                outPx[i] = (0xFF shl 24) or (rgb and 0x00FFFFFF)
            }
        }
        out.setPixels(outPx, 0, size, 0, 0, size, size)
        return out
    }

    fun recolorSkinBitmap(
        source: Bitmap?,
        skin: SkinDef,
        size: Int = 512,
        onlyEyes: Boolean = false,
        preserveEyes: Boolean = true
    ): Bitmap? {
        if (source == null) return null
        val scaled = source.scale(size, size)
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        val targetHue = GameCatalog.SKIN_HUES[skin.id]
        val satMult = GameCatalog.SKIN_SAT[skin.id] ?: 1f
        val lightMult = GameCatalog.SKIN_LIGHT[skin.id] ?: 1f
        val hsl = FloatArray(3)
        // The eyes come from the mask of the model texture, so no color rule decides here.
        // A model without eyes, like Donut Sphere, takes the skin on its whole body.
        val eyes = if (preserveEyes) eyeMask(source, size, onlyEyes) else null
        // A whole-body model takes the light of the skin, not the light of its own cream.
        val bodyMean = if (onlyEyes && eyes != null) meanBodyLight(pixels, eyes) else 0.5f
        val skinLight = (0.55f * lightMult).coerceIn(0.30f, 0.85f)
        for (i in pixels.indices) {
            val eye = if (eyes != null) eyes[i] else 0
            if (eye != 0) {
                pixels[i] = eye
                continue
            }
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            rgbToHsl(r, g, b, hsl)
            val s = hsl[1]
            val l = hsl[2]
            val hue = targetHue ?: hsl[0]
            val sat = (s * satMult).coerceAtMost(0.95f)
            val lum = if (onlyEyes) {
                (skinLight + 0.10f * (l - bodyMean)).coerceIn(0.06f, 0.92f)
            } else {
                (l * lightMult).coerceIn(0.06f, 0.92f)
            }
            val rgb = hslToRgb(hue, sat, lum)
            pixels[i] = (a shl 24) or (rgb and 0x00FFFFFF)
        }
        val out = createBitmap(size, size)
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        if (scaled !== source) scaled.recycle()
        return out
    }

    /** Largest texture side that the eye search reads. Keeps the cost low on a phone. */
    private const val FEATURE_SAMPLE = 512

    /** True for eye, pupil and mouth pixels: grey, very dark or very bright. */
    internal fun isFeaturePixel(c: Int, hsl: FloatArray): Boolean {
        if (((c ushr 24) and 0xFF) < 8) return false
        rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
        return hsl[1] <= 0.11f || hsl[2] <= 0.14f || hsl[2] >= 0.90f
    }

    /**
     * True for the eyes of a model that paints its whole body: the dark eye and its grey shine.
     * A model with a cream face uses this rule, so its cream takes the skin colour and only the
     * eyes stay. The bright mark of [isFeaturePixel] is not used here.
     */
    internal fun isEyeOnlyPixel(c: Int, hsl: FloatArray): Boolean {
        if (((c ushr 24) and 0xFF) < 8) return false
        rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
        return hsl[1] <= 0.11f || hsl[2] <= 0.14f
    }

    /**
     * The middle light of the body of a texture, with the eye pixels left out. A whole-body model
     * uses it to keep a little of its own shading when a skin replaces its light.
     */
    private fun meanBodyLight(pixels: IntArray, eyes: IntArray?): Float {
        val hsl = FloatArray(3)
        var sum = 0f
        var n = 0
        var i = 0
        while (i < pixels.size) {
            if (eyes == null || eyes[i] == 0) {
                val c = pixels[i]
                if (((c ushr 24) and 0xFF) >= 8) {
                    rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
                    sum += hsl[2]
                    n++
                }
            }
            // Every third pixel is enough for a mean and keeps the work small on a phone.
            i += 3
        }
        return if (n == 0) 0.5f else (sum / n).coerceAtLeast(0.05f)
    }

    /**
     * The middle lightness of a texture: the body tone of the model. Eye pixels are only a small
     * part of a texture, so the median is the fur.
     */
    private fun medianLight(pixels: IntArray): Float {
        val buckets = IntArray(64)
        var n = 0
        val hsl = FloatArray(3)
        var i = 0
        // Read part of the pixels, so a large texture stays fast on a phone.
        while (i < pixels.size) {
            val c = pixels[i]
            if (((c ushr 24) and 0xFF) >= 8) {
                rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
                buckets[(hsl[2] * 63f).toInt().coerceIn(0, 63)]++
                n++
            }
            i += 7
        }
        if (n == 0) return 0.5f
        var acc = 0
        for (b in 0 until 64) {
            acc += buckets[b]
            if (acc * 2 >= n) return (b + 0.5f) / 64f
        }
        return 0.5f
    }

    /**
     * The eye mask of [source] at [size]: the color of each eye, pupil or mouth pixel, or zero
     * where the pixel is body. The mask is read once from the model texture. After that every
     * path keeps these pixels as they are, so no color rule decides what an eye is.
     * A small eye island fades into the fur color when a texture is scaled down, so each pixel of
     * the mask takes the strongest detail pixel of its block. Whites and blacks win.
     * The bright mark of the rule is fixed at 0.90. A pale model has fur as bright as that, and a
     * fixed mark would take the whole body for eyes, so no skin could paint it. On a pale texture
     * only pixels brighter than the fur count, and a dark or normal texture keeps the fixed rule.
     */
    fun eyeMask(source: Bitmap, size: Int, onlyEyes: Boolean = false): IntArray {
        val hiSize = min(source.width, FEATURE_SAMPLE)
        val hi = when {
            hiSize != source.width -> source.scale(hiSize, hiSize)
            size > hiSize -> source.scale(size, size)
            else -> source
        }
        val side = hi.width
        val hiPixels = IntArray(side * side)
        hi.getPixels(hiPixels, 0, side, 0, 0, side, side)
        val brightCut = max(0.90f, medianLight(hiPixels) + 0.02f)
        val mask = IntArray(size * size)
        val hsl = FloatArray(3)
        for (y in 0 until size) {
            val y0 = y * side / size
            val y1 = (((y + 1) * side + size - 1) / size).coerceAtMost(side)
            for (x in 0 until size) {
                val x0 = x * side / size
                val x1 = (((x + 1) * side + size - 1) / size).coerceAtMost(side)
                var best = 0
                var bestScore = -1f
                for (yy in y0 until max(y0 + 1, y1)) {
                    val row = yy * side
                    for (xx in x0 until max(x0 + 1, x1)) {
                        val c = hiPixels[row + xx]
                        // A model that paints its whole body keeps only its dark eyes and the grey
                        // shine in them. Any other model keeps the rule it always had.
                        // The bright mark of isFeaturePixel is 0.90. On a pale model the fur is
                        // that bright, so the bright mark moves up to brightCut: only pixels
                        // brighter than the fur count as eyes, and the body takes the skin.
                        val isEye = if (onlyEyes) isEyeOnlyPixel(c, hsl)
                        else isFeaturePixel(c, hsl) && (hsl[2] < 0.90f || hsl[2] >= brightCut)
                        if (isEye) {
                            val score = abs(hsl[2] - 0.5f)
                            if (score > bestScore) {
                                bestScore = score
                                best = c
                            }
                        }
                    }
                }
                mask[y * size + x] = best
            }
        }
        if (hi !== source) hi.recycle()
        return mask
    }

    /**
     * Returns [body] at [size], with the eye and mouth pixels of [eyeSource] drawn on top.
     * A picture used as a skin has no eyes of its own, so the eyes of the model stay on it.
     */
    fun stampFeaturePixels(
        body: Bitmap,
        eyeSource: Bitmap,
        size: Int = 512,
        onlyEyes: Boolean = false
    ): Bitmap {
        val out = body.scale(size, size).copy(Bitmap.Config.ARGB_8888, true)
        val eyes = eyeMask(eyeSource, size, onlyEyes)
        val pixels = IntArray(size * size)
        out.getPixels(pixels, 0, size, 0, 0, size, size)
        for (i in pixels.indices) {
            val eye = eyes[i]
            if (eye != 0) pixels[i] = eye
        }
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        return out
    }

    /**
     * The plush picture as a shop card: the toy is cropped out of the grey background and centred,
     * so the card shows the plush itself, with the eyes it already has.
     */
    fun plushCardBitmap(photo: Bitmap, size: Int = 96): Bitmap {
        val w = photo.width
        val h = photo.height
        val pixels = IntArray(w * h)
        photo.getPixels(pixels, 0, w, 0, 0, w, h)
        val hsl = FloatArray(3)
        var x0 = w
        var y0 = h
        var x1 = 0
        var y1 = 0
        for (y in 0 until h step 4) {
            val row = y * w
            for (x in 0 until w step 4) {
                val c = pixels[row + x]
                rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
                // The background is grey, so only the coloured fur marks the toy.
                if (hsl[1] <= 0.15f || hsl[2] <= 0.12f || hsl[2] >= 0.92f) continue
                if (x < x0) x0 = x
                if (y < y0) y0 = y
                if (x > x1) x1 = x
                if (y > y1) y1 = y
            }
        }
        val boxW = x1 - x0
        val boxH = y1 - y0
        val small = boxW < w / 10 || boxH < h / 10
        val crop = if (small) {
            photo
        } else {
            val margin = (min(boxW, boxH) * 0.08f).toInt()
            val left = (x0 - margin).coerceAtLeast(0)
            val top = (y0 - margin).coerceAtLeast(0)
            val right = (x1 + margin).coerceAtMost(w)
            val bottom = (y1 + margin).coerceAtMost(h)
            Bitmap.createBitmap(photo, left, top, right - left, bottom - top)
        }
        val out = createBitmap(size, size)
        val canvas = Canvas(out)
        canvas.drawColor(0xFFC8C8CD.toInt())
        val scale = size.toFloat() / max(crop.width, crop.height)
        val dw = crop.width * scale
        val dh = crop.height * scale
        canvas.drawBitmap(
            crop,
            null,
            android.graphics.RectF(
                (size - dw) / 2f,
                (size - dh) / 2f,
                (size + dw) / 2f,
                (size + dh) / 2f
            ),
            Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        )
        if (crop !== photo) crop.recycle()
        return out
    }

    /** The fur colour of a plush photo: the most common coloured hue, with its mean tone. */
    fun dominantFurColor(photo: Bitmap): Int {
        val sample = 96
        val small = photo.scale(sample, sample)
        val pixels = IntArray(sample * sample)
        small.getPixels(pixels, 0, sample, 0, 0, sample, sample)
        if (small !== photo) small.recycle()
        val count = FloatArray(36)
        val sumSat = FloatArray(36)
        val sumLum = FloatArray(36)
        val hsl = FloatArray(3)
        for (c in pixels) {
            rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
            if (hsl[1] < 0.15f || hsl[2] < 0.18f || hsl[2] > 0.88f) continue
            val slot = (hsl[0] * 36).toInt().coerceIn(0, 35)
            count[slot] += 1f
            sumSat[slot] += hsl[1]
            sumLum[slot] += hsl[2]
        }
        var best = 0
        for (i in count.indices) if (count[i] > count[best]) best = i
        if (count[best] < 30f) return 0xB07CF0
        return hslToRgb(
            (best + 0.5f) / 36f,
            (sumSat[best] / count[best]).coerceIn(0.2f, 0.85f),
            (sumLum[best] / count[best]).coerceIn(0.25f, 0.75f)
        )
    }

    /**
     * Plush skin: the model's own fur detail in the fur colour of [photo], with the eyes and
     * details of the model kept. A square photo cannot be used as a UV texture, so only its
     * colour is copied, not the picture itself.
     */
    fun plushSkinBitmap(
        base: Bitmap,
        photo: Bitmap,
        size: Int = 512,
        onlyEyes: Boolean = false,
        preserveEyes: Boolean = true
    ): Bitmap {
        val furColor = dominantFurColor(photo)
        val furHsl = FloatArray(3)
        rgbToHsl(Color.red(furColor), Color.green(furColor), Color.blue(furColor), furHsl)

        val out = base.scale(size, size).copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(size * size)
        out.getPixels(pixels, 0, size, 0, 0, size, size)
        val eyes = if (preserveEyes) eyeMask(base, size, onlyEyes) else null
        val hsl = FloatArray(3)
        for (i in pixels.indices) {
            val eye = if (eyes != null) eyes[i] else 0
            if (eye != 0) {
                pixels[i] = eye
                continue
            }
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
            // The fur detail of the model stays, so the skin looks furry and not flat.
            val newSat = (hsl[1] * 0.55f + furHsl[1] * 0.75f).coerceIn(0.12f, 0.85f)
            val newLum = (furHsl[2] * 0.55f + hsl[2] * 0.45f).coerceIn(0.08f, 0.90f)
            val rgb = hslToRgb(furHsl[0], newSat, newLum)
            pixels[i] = (a shl 24) or (rgb and 0x00FFFFFF)
        }
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        return out
    }

    /**
     * Recolors the body of a texture. With [preserveEyes] on, pixels that are grey, very dark,
     * very bright, or a different hue from the body (eyes, mouths, badges) keep their color.
     *
     * [mode] picks how the colour goes on, as in the skin studio:
     *  - [RecolorMode.FUR] recolors the fur and keeps its own shade,
     *  - [RecolorMode.TINT] puts the colour over any image and keeps its detail,
     *  - [RecolorMode.DUOTONE] turns the light and dark of the image into a strong ramp.
     * [tintStrength] runs from 0.25 (light) to 1.50 (strong).
     */
    fun recolorMakerBitmap(
        source: Bitmap?,
        makerSkin: MakerSkinDef?,
        customColorHex: Int?,
        size: Int = 512,
        preserveEyes: Boolean = true,
        mode: RecolorMode = RecolorMode.FUR,
        tintStrength: Float = 1f,
        onlyEyes: Boolean = false
    ): Bitmap? {
        if (source == null) return null
        val out = source.scale(size, size).copy(Bitmap.Config.ARGB_8888, true)
        if (makerSkin?.original == true) return out
        val pixels = IntArray(size * size)
        out.getPixels(pixels, 0, size, 0, 0, size, size)
        val hsl = FloatArray(3)
        val customHsl = FloatArray(3)
        val eyes = if (preserveEyes) eyeMask(source, size, onlyEyes) else null
        val isCustom = makerSkin == null && customColorHex != null
        if (customColorHex != null) {
            rgbToHsl(Color.red(customColorHex), Color.green(customColorHex), Color.blue(customColorHex), customHsl)
        }
        val strength = tintStrength.coerceIn(0.25f, 1.5f)
        // How much of the new colour goes over the old pixel. 1.0 replaces it.
        val blend = min(1f, strength)
        // A whole-body model has a very light face and a dark back. Under a skin the light comes
        // from the skin, so the cream belly shows the colour, and only a little of the model's own
        // shading stays to keep the shape.
        val bodyMean = if (onlyEyes) meanBodyLight(pixels, eyes) else 0.5f
        val skinLight = if (!onlyEyes) 0.5f else {
            (if (isCustom) customHsl[2] * 0.85f else 0.55f * makerSkin!!.lightMult)
                .coerceIn(0.30f, 0.85f)
        }

        for (i in pixels.indices) {
            if (eyes != null && eyes[i] != 0) {
                pixels[i] = eyes[i]
                continue
            }
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            rgbToHsl(r, g, b, hsl)
            val sat = hsl[1]
            val lum = hsl[2]
            val px = i % size
            val py = i / size
            val hue = if (isCustom) {
                customHsl[0]
            } else {
                val ms = makerSkin!!
                if (ms.rainbow) ((px.toFloat() / size) * 0.85f + (py.toFloat() / size) * 0.45f) % 1f else ms.hue
            }
            val rgb = when (mode) {
                // Fur: the fur keeps its own light and dark, only the colour changes.
                RecolorMode.FUR -> {
                    val newSat = if (isCustom) {
                        (max(0.35f, customHsl[1]) * strength).coerceAtMost(0.95f)
                    } else {
                        (sat * makerSkin!!.satMult * strength).coerceAtMost(0.95f)
                    }
                    val newLum = when {
                        onlyEyes -> (skinLight + 0.10f * (lum - bodyMean)).coerceIn(0.06f, 0.92f)
                        isCustom -> (lum * (customHsl[2] / 0.5f)).coerceIn(0.08f, 0.88f)
                        else -> (lum * makerSkin!!.lightMult).coerceIn(0.06f, 0.92f)
                    }
                    hslToRgb(hue, newSat, newLum)
                }
                // Colorize: the colour goes over the image and the image detail stays.
                RecolorMode.TINT -> {
                    val targetSat = if (isCustom) {
                        max(0.18f, customHsl[1])
                    } else if (makerSkin!!.id == "shadow") {
                        0.35f
                    } else {
                        (max(0.55f, sat * 1.15f) * (makerSkin!!.satMult / 1.25f)).coerceAtMost(0.92f)
                    }
                    val newSat = (targetSat * strength).coerceAtMost(0.98f)
                    val newLum = when {
                        onlyEyes -> (skinLight + 0.10f * (lum - bodyMean)).coerceIn(0.05f, 0.94f)
                        isCustom -> (lum * (0.65f + customHsl[2] * 0.7f)).coerceIn(0.05f, 0.94f)
                        else -> (lum * makerSkin!!.lightMult).coerceIn(0.05f, 0.94f)
                    }
                    val t = hslToRgb(hue, newSat, newLum)
                    val tr = (t ushr 16) and 0xFF
                    val tg = (t ushr 8) and 0xFF
                    val tb = t and 0xFF
                    val nr = (r * (1f - blend) + tr * blend).roundToInt().coerceIn(0, 255)
                    val ng = (g * (1f - blend) + tg * blend).roundToInt().coerceIn(0, 255)
                    val nb = (b * (1f - blend) + tb * blend).roundToInt().coerceIn(0, 255)
                    (nr shl 16) or (ng shl 8) or nb
                }
                // Duotone: the bright and dark parts of the image become one strong ramp.
                RecolorMode.DUOTONE -> {
                    val tone = (0.299f * r + 0.587f * g + 0.114f * b) / 255f
                    val duoSat = if (isCustom) {
                        max(0.4f, customHsl[1])
                    } else if (makerSkin!!.id == "shadow") {
                        0.38f
                    } else {
                        0.86f
                    }
                    val duoLum = when {
                        // A whole-body model takes the light of the skin here too, so its cream
                        // belly shows the colour and does not stay pale.
                        onlyEyes -> (skinLight + 0.10f * (lum - bodyMean)).coerceIn(0.08f, 0.92f)
                        isCustom -> (0.12f + tone * (0.55f + customHsl[2] * 0.45f)).coerceIn(0.08f, 0.92f)
                        else -> ((0.12f + tone * 0.76f) * makerSkin!!.lightMult).coerceIn(0.06f, 0.92f)
                    }
                    hslToRgb(hue, (duoSat * strength).coerceAtMost(0.98f), duoLum)
                }
            }
            pixels[i] = (a shl 24) or (rgb and 0x00FFFFFF)
        }
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        return out
    }

    /**
     * A random fur tone from a picture: one colour taken from its pixels, made bright enough to
     * read as fur. A picture with no colour of its own gives a fresh random colour instead.
     */
    fun randomTone(source: Bitmap?, seed: Long = System.currentTimeMillis()): Int {
        val rng = Random(seed)
        if (source != null) {
            val small = source.scale(64, 64)
            val pixels = IntArray(64 * 64)
            small.getPixels(pixels, 0, 64, 0, 0, 64, 64)
            if (small !== source) small.recycle()
            val hsl = FloatArray(3)
            val picks = ArrayList<Int>()
            for (c in pixels) {
                if (((c ushr 24) and 0xFF) < 40) continue
                rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
                // Skip the white and near-black pixels: they are shine, shadow and the background.
                if (hsl[2] < 0.18f || hsl[2] > 0.86f) continue
                picks.add(c and 0x00FFFFFF)
            }
            if (picks.isNotEmpty()) {
                val c = picks[rng.nextInt(picks.size)]
                rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
                return hslToRgb(
                    hsl[0],
                    hsl[1].coerceIn(0.35f, 0.90f),
                    hsl[2].coerceIn(0.45f, 0.72f)
                )
            }
        }
        return hslToRgb(
            rng.nextFloat(),
            0.55f + rng.nextFloat() * 0.35f,
            0.50f + rng.nextFloat() * 0.12f
        )
    }

    /**
     * Two colours on one model: the top of the body takes [topColor], the bottom takes
     * [bottomColor], with a soft band between them. The eyes, mouth and bright shine keep their
     * own colour. [split] is the place of the change, 0 at the top of the texture and 1 at the
     * bottom, and [band] is how soft the change is.
     */
    fun twoToneBitmap(
        source: Bitmap?,
        topColor: Int,
        bottomColor: Int,
        split: Float = 0.52f,
        band: Float = 0.16f,
        size: Int = 512,
        preserveEyes: Boolean = true,
        onlyEyes: Boolean = false
    ): Bitmap? {
        if (source == null) return null
        val out = source.scale(size, size).copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(size * size)
        out.getPixels(pixels, 0, size, 0, 0, size, size)
        val eyes = if (preserveEyes) eyeMask(source, size, onlyEyes) else null
        val topHsl = FloatArray(3)
        val botHsl = FloatArray(3)
        val hsl = FloatArray(3)
        rgbToHsl(Color.red(topColor), Color.green(topColor), Color.blue(topColor), topHsl)
        rgbToHsl(Color.red(bottomColor), Color.green(bottomColor), Color.blue(bottomColor), botHsl)
        // The hue is a circle, so the short way around gives the clean change of colour.
        var dh = botHsl[0] - topHsl[0]
        if (dh > 0.5f) dh -= 1f
        if (dh < -0.5f) dh += 1f
        val half = (band * 0.5f).coerceAtLeast(0.01f)
        for (i in pixels.indices) {
            if (eyes != null && eyes[i] != 0) {
                pixels[i] = eyes[i]
                continue
            }
            val c = pixels[i]
            val a = (c ushr 24) and 0xFF
            rgbToHsl((c ushr 16) and 0xFF, (c ushr 8) and 0xFF, c and 0xFF, hsl)
            val y = (i / size).toFloat() / size
            val t = ((y - split + half) / (half * 2f)).coerceIn(0f, 1f)
            val hue = ((topHsl[0] + dh * t) % 1f + 1f) % 1f
            val sat = (topHsl[1] + (botHsl[1] - topHsl[1]) * t).coerceIn(0.30f, 0.95f)
            val light = topHsl[2] + (botHsl[2] - topHsl[2]) * t
            // The fur keeps its own light and dark, so the model still looks furry.
            val lum = (hsl[2] / 0.5f * light).coerceIn(0.08f, 0.92f)
            val rgb = hslToRgb(hue, sat, lum)
            pixels[i] = (a shl 24) or (rgb and 0x00FFFFFF)
        }
        out.setPixels(pixels, 0, size, 0, 0, size, size)
        return out
    }

    fun drawnFurBitmap(colorRgb: Int, size: Int = 128): Bitmap {
        val bmp = createBitmap(size, size)
        val canvas = Canvas(bmp)
        canvas.drawColor(0xFF000000.toInt() or (colorRgb and 0x00FFFFFF))
        val rng = Random(colorRgb)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val palette = intArrayOf(Color.WHITE, Color.BLACK, 0xFF000000.toInt() or (colorRgb and 0x00FFFFFF))
        for (i in 0 until 10) {
            paint.color = palette[i % 3]
            paint.alpha = ((0.12f + rng.nextFloat() * 0.15f) * 255).toInt()
            val r = size * (0.08f + rng.nextFloat() * 0.2f)
            canvas.drawCircle(rng.nextFloat() * size, rng.nextFloat() * size, r, paint)
        }
        return bmp
    }

    fun frostingBitmap(theme: BiomeTheme): Bitmap {
        val w = 256
        val h = 256
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(theme.grassBase)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = theme.stripeColor
        for (i in 1 until 8 step 2) {
            c.drawRect((i * w) / 8f, 0f, ((i + 1) * w) / 8f, h.toFloat(), p)
        }
        val rng = Random(theme.name.hashCode())
        p.color = Color.argb(20, 255, 255, 255)
        for (i in 0 until 34) {
            c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, 6f + rng.nextFloat() * 22f, p)
        }
        p.style = Paint.Style.STROKE
        for (i in 0 until 9) {
            p.color = if (i % 2 == 1) Color.argb(102, 255, 255, 255) else Color.argb(76, 255, 196, 230)
            p.strokeWidth = 10f + (i % 3) * 6f
            val bx = ((i + 0.5f) / 9f) * w
            val path = Path()
            for (y in 0..h step 8) {
                val wave = sin((y.toFloat() / h) * PI * 4.0 + i * 0.8).toFloat() * 12f
                if (y == 0) path.moveTo(bx + wave, 0f) else path.lineTo(bx + wave, y.toFloat())
            }
            c.drawPath(path, p)
        }
        p.style = Paint.Style.FILL
        for (i in 0 until 230) {
            c.withTranslation(rng.nextFloat() * w, rng.nextFloat() * h) {
                withRotation(rng.nextFloat() * 180f) {
                    p.color = theme.sprinkles[i % theme.sprinkles.size]
                    drawRect(-4f, -1.4f, 4f, 1.4f, p)
                }
            }
        }
        p.color = Color.argb(230, 255, 255, 255)
        for (i in 0 until 40) {
            c.drawCircle(rng.nextFloat() * w, rng.nextFloat() * h, 1f + rng.nextFloat() * 2f, p)
        }
        return bmp
    }

    fun spongeBitmap(theme: BiomeTheme): Bitmap {
        val w = 256
        val h = 256
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(theme.sponge)
        val p = Paint()
        for (i in 0 until 4) {
            p.color = if (i % 2 == 1) theme.spongeDark else theme.spongeLight
            c.drawRect(0f, (i * h) / 4f, w.toFloat(), (i * h) / 4f + h / 8f, p)
        }
        val rng = Random(theme.name.hashCode() + 99)
        for (i in 0 until 750) {
            p.color = if (rng.nextBoolean()) Color.argb(18, 255, 255, 255) else Color.argb(26, 60, 25, 8)
            val x = rng.nextFloat() * w
            val y = rng.nextFloat() * h
            c.drawRect(x, y, x + 2f + rng.nextFloat() * 5f, y + 2f + rng.nextFloat() * 4f, p)
        }
        return bmp
    }

    /** Pink-and-cream tiled sidewalk from the Candy Critter Kingdom source file. */
    fun sidewalkBitmap(): Bitmap {
        val size = 256
        val tile = 64
        val bmp = createBitmap(size, size)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val cream = 0xFFFFF3D8.toInt()
        val pink = 0xFFFFB8D8.toInt()
        val grout = 0xFFFF8DBE.toInt()
        for (y in 0 until size step tile) {
            for (x in 0 until size step tile) {
                p.style = Paint.Style.FILL
                p.color = if (((x / tile) + (y / tile)) % 2 == 0) cream else pink
                c.drawRect(x.toFloat(), y.toFloat(), (x + tile).toFloat(), (y + tile).toFloat(), p)
            }
        }
        // Pink grout lines make the checker tiles read clearly from the chase camera.
        p.style = Paint.Style.STROKE
        p.strokeWidth = 6f
        p.color = grout
        for (y in 0..size step tile) {
            c.drawLine(0f, y.toFloat(), size.toFloat(), y.toFloat(), p)
            c.drawLine(y.toFloat(), 0f, y.toFloat(), size.toFloat(), p)
        }
        return bmp
    }

    fun waterBitmap(): Bitmap {
        val w = 256
        val h = 256
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val streaks = intArrayOf(
            Color.argb(115, 255, 255, 255),
            Color.argb(178, 255, 255, 255),
            Color.argb(36, 0, 0, 0)
        )
        val rng = Random(42)
        for (i in 0 until 80) {
            val y = rng.nextFloat() * h
            p.color = streaks[i % 3]
            p.strokeWidth = 1.5f + rng.nextFloat() * 4f
            val path = Path()
            path.moveTo(0f, y)
            for (px in 0..w step 16) {
                path.lineTo(px.toFloat(), y + sin(px * 0.05f + i) * 5f)
            }
            c.drawPath(path, p)
        }
        return bmp
    }

    fun waferBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFFF3CFA0.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFB87946.toInt()
            strokeWidth = 14f
            style = Paint.Style.STROKE
        }
        for (i in -h until w + h step 36) {
            c.drawLine(i.toFloat(), 0f, (i + h).toFloat(), h.toFloat(), p)
        }
        val seam = Paint().apply { color = 0x55753F1C }
        c.drawRect(0f, 0f, w.toFloat(), 5f, seam)
        c.drawRect(0f, h - 4f, w.toFloat(), h.toFloat(), seam)
        return bmp
    }

    fun chocoRoadBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFF7B4830.toInt())
        val p = Paint()
        // Beveled segmented chocolate slabs
        p.color = 0xFF91573B.toInt()
        c.drawRect(6f, 6f, w - 6f, h / 2f - 5f, p)
        c.drawRect(6f, h / 2f + 5f, w - 6f, h - 6f, p)
        p.color = 0x40FFFFFF
        c.drawRect(6f, 6f, w - 6f, 11f, p)
        c.drawRect(6f, h / 2f + 5f, w - 6f, h / 2f + 10f, p)
        p.color = 0xFF512B1A.toInt()
        c.drawRect(0f, h / 2f - 4f, w.toFloat(), h / 2f + 4f, p)
        c.drawRect(0f, 0f, 6f, h.toFloat(), p)
        c.drawRect(w - 6f, 0f, w.toFloat(), h.toFloat(), p)
        return bmp
    }

    fun waffleConeBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFFD99A5B.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFA66630.toInt()
            strokeWidth = 6f
            style = Paint.Style.STROKE
        }
        val step = 24
        for (i in -h until w + h step step) {
            c.drawLine(i.toFloat(), 0f, (i + h).toFloat(), h.toFloat(), p)
            c.drawLine((i + h).toFloat(), 0f, i.toFloat(), h.toFloat(), p)
        }
        p.color = 0x35FFE4B8
        p.strokeWidth = 3f
        for (i in -h until w + h step step) {
            c.drawLine(i + 4f, 0f, (i + h + 4f), h.toFloat(), p)
        }
        return bmp
    }

    fun chocolateBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFF5D321C.toInt())
        val p = Paint()
        val cell = 32
        for (gy in 0 until h step cell) {
            for (gx in 0 until w step cell) {
                p.color = 0xFF7A4526.toInt()
                c.drawRect(gx + 3f, gy + 3f, gx + cell - 3f, gy + cell - 3f, p)
                p.color = Color.argb(26, 255, 255, 255)
                c.drawRect(gx + 3f, gy + 3f, gx + cell - 3f, gy + 6f, p)
            }
        }
        return bmp
    }

    fun stripeBitmap(colorA: Int, colorB: Int): Bitmap {
        val w = 64
        val h = 64
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(colorB)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = colorA
            strokeWidth = 11f
            style = Paint.Style.STROKE
        }
        for (i in -h until w + h step 22) {
            c.drawLine(i.toFloat(), 0f, (i + h).toFloat(), h.toFloat(), p)
        }
        return bmp
    }

    fun peppermintPinwheelBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFFFFF8F6.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val wedges = 12
        val cx = w / 2f
        val cy = h / 2f
        for (k in 0 until wedges step 2) {
            p.color = 0xFFE62744.toInt()
            val path = Path()
            path.moveTo(cx, cy)
            val a0 = (k.toFloat() / wedges) * 2f * PI.toFloat()
            val a1 = ((k + 1).toFloat() / wedges) * 2f * PI.toFloat()
            val steps = 8
            for (s in 0..steps) {
                val u = s.toFloat() / steps
                val ang = a0 + u * 0.75f
                val r = u * w * 0.52f
                path.lineTo(cx + cos(ang) * r, cy + sin(ang) * r)
            }
            for (s in steps downTo 0) {
                val u = s.toFloat() / steps
                val ang = a1 + u * 0.75f
                val r = u * w * 0.52f
                path.lineTo(cx + cos(ang) * r, cy + sin(ang) * r)
            }
            path.close()
            c.drawPath(path, p)
        }
        return bmp
    }

    fun rainbowDiscBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val cols = intArrayOf(
            0xFFFF5C8D.toInt(), 0xFFFFB240.toInt(), 0xFFFFEA59.toInt(),
            0xFF6EF094.toInt(), 0xFF4CD6FF.toInt(), 0xFFB07CFF.toInt()
        )
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var i = 0
        var r = w / 2f
        while (r > 0f) {
            p.color = cols[i % cols.size]
            c.drawCircle(w / 2f, h / 2f, r, p)
            r -= 8f
            i++
        }
        return bmp
    }

    fun donutGlazeBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        // Warm golden-brown fried dough base
        c.drawColor(0xFFD68D4A.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        // Thick chocolate glaze over top & outer arch
        p.color = 0xFF532B19.toInt()
        c.drawRect(0f, 0f, w.toFloat(), h * 0.62f, p)
        for (i in 0 until 8) {
            val dx = (i + 0.5f) * (w / 8f)
            c.drawCircle(dx, h * 0.62f + (i % 2) * 5f, 10f, p)
        }
        // Highlight sheen on glaze
        p.color = 0x33FFFFFF
        c.drawRect(0f, 8f, w.toFloat(), 18f, p)
        // Colorful sprinkles on glaze
        val sprinkleCols = intArrayOf(0xFFFFFFFF.toInt(), 0xFFFF66A6.toInt(), 0xFF5EE8FF.toInt(), 0xFFFFE04D.toInt(), 0xFF8BE06A.toInt())
        val rng = Random(31)
        for (i in 0 until 45) {
            c.withTranslation(rng.nextFloat() * w, rng.nextFloat() * (h * 0.55f)) {
                withRotation(rng.nextFloat() * 180f) {
                    p.color = sprinkleCols[i % sprinkleCols.size]
                    drawRect(-5f, -2f, 5f, 2f, p)
                }
            }
        }
        return bmp
    }

    fun chevronPadBitmap(): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        c.drawColor(0xFF2B3446.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = 0xFF7ADCF2.toInt()
        c.drawRoundRect(RectF(6f, 6f, w - 6f, h - 6f), 14f, 14f, p)
        // Dual glowing golden chevrons pointing toward top (-Z)
        p.strokeWidth = 14f
        p.strokeCap = Paint.Cap.ROUND
        p.strokeJoin = Paint.Join.ROUND
        for (yOff in floatArrayOf(46f, 84f)) {
            p.color = 0xFFFFB830.toInt()
            val path = Path()
            path.moveTo(28f, yOff + 16f)
            path.lineTo(w / 2f, yOff - 14f)
            path.lineTo(w - 28f, yOff + 16f)
            c.drawPath(path, p)
            p.color = 0xFFFFF199.toInt()
            p.strokeWidth = 6f
            c.drawPath(path, p)
            p.strokeWidth = 14f
        }
        return bmp
    }

    fun discBitmap(colorA: Int, colorB: Int): Bitmap {
        val w = 128
        val h = 128
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        var i = 0
        var r = w / 2f
        while (r > 0f) {
            p.color = if (i % 2 == 1) colorA else colorB
            c.drawCircle(w / 2f, h / 2f, r, p)
            r -= 8f
            i++
        }
        return bmp
    }

    fun signBitmap(name: String): Bitmap {
        val w = 512
        val h = 160
        val bmp = createBitmap(w, h)
        val c = Canvas(bmp)
        val rect = RectF(8f, 8f, w - 8f, h - 8f)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFFFF6E2.toInt()
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFFE0286A.toInt()
            style = Paint.Style.STROKE
            strokeWidth = 12f
        }
        c.drawRoundRect(rect, 44f, 44f, bgPaint)
        c.drawRoundRect(rect, 44f, 44f, strokePaint)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF8A2B52.toInt()
            textSize = 52f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val y = h / 2f - (textPaint.descent() + textPaint.ascent()) / 2f
        c.drawText(name, w / 2f, y, textPaint)
        return bmp
    }

    fun coinBitmap(kind: String = "star"): Bitmap {
        val w = 128f
        val h = 128f
        val bmp = createBitmap(128, 128)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            w * 0.38f, h * 0.3f, w * 0.52f,
            intArrayOf(0xFFFFF6B8.toInt(), 0xFFFFD23A.toInt(), 0xFFD98600.toInt()),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawCircle(w / 2f, h / 2f, w * 0.47f, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 7f
        p.color = 0xFFC47600.toInt()
        c.drawCircle(w / 2f, h / 2f, w * 0.47f, p)
        p.strokeWidth = 5f
        p.color = 0xFFFFE98A.toInt()
        c.drawCircle(w / 2f, h / 2f, w * 0.36f, p)

        val path = Path()
        p.style = Paint.Style.FILL
        when (kind) {
            "heart" -> {
                p.shader = LinearGradient(0f, h * 0.3f, w, h * 0.75f, 0xFFFF9ECB.toInt(), 0xFFFF3D7F.toInt(), Shader.TileMode.CLAMP)
                path.moveTo(w / 2f, h * 0.72f)
                path.cubicTo(w * 0.08f, h * 0.46f, w * 0.26f, h * 0.18f, w / 2f, h * 0.38f)
                path.cubicTo(w * 0.74f, h * 0.18f, w * 0.92f, h * 0.46f, w / 2f, h * 0.72f)
            }
            "gem" -> {
                p.shader = LinearGradient(
                    0f, h * 0.24f, w, h * 0.76f,
                    intArrayOf(0xFFC8F6FF.toInt(), 0xFF4FC3FF.toInt(), 0xFF7A6BFF.toInt()),
                    floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP
                )
                path.moveTo(w / 2f, h * 0.24f)
                path.lineTo(w * 0.74f, h * 0.46f)
                path.lineTo(w / 2f, h * 0.76f)
                path.lineTo(w * 0.26f, h * 0.46f)
                path.close()
            }
            else -> {
                // Embossed wrapped candy emblem matching the image coins
                c.withTranslation(w / 2f, h / 2f) {
                    withRotation(-32f) {
                        p.color = 0xFFE39300.toInt()
                        val leftWrap = Path().apply {
                            moveTo(-12f, 0f)
                            lineTo(-32f, -15f)
                            lineTo(-27f, 0f)
                            lineTo(-32f, 15f)
                            close()
                        }
                        val rightWrap = Path().apply {
                            moveTo(12f, 0f)
                            lineTo(32f, -15f)
                            lineTo(27f, 0f)
                            lineTo(32f, 15f)
                            close()
                        }
                        drawPath(leftWrap, p)
                        drawPath(rightWrap, p)
                        drawOval(RectF(-18f, -13f, 18f, 13f), p)
                        p.color = 0xFFFFEC8C.toInt()
                        p.style = Paint.Style.STROKE
                        p.strokeWidth = 3f
                        drawOval(RectF(-18f, -13f, 18f, 13f), p)
                    }
                }
                return bmp
            }
        }
        c.drawPath(path, p)
        p.shader = null
        p.style = Paint.Style.STROKE
        p.strokeWidth = 4f
        p.color = Color.argb(230, 255, 255, 255)
        c.drawPath(path, p)
        return bmp
    }

    fun sparkBitmap(kind: String = "spark"): Bitmap {
        val w = 128f
        val h = 128f
        val bmp = createBitmap(128, 128)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = RadialGradient(
            w / 2f, h / 2f, w * 0.5f,
            intArrayOf(Color.argb(250, 255, 255, 255), Color.argb(216, 255, 248, 180), Color.argb(115, 120, 200, 255), Color.TRANSPARENT),
            floatArrayOf(0f, 0.3f, 0.65f, 1f), Shader.TileMode.CLAMP
        )
        c.drawCircle(w / 2f, h / 2f, w * 0.5f, p)
        p.shader = null
        p.color = 0xFFFFFBE0.toInt()
        val path = Path()
        when (kind) {
            "diamond" -> {
                path.moveTo(w / 2f, h * 0.1f)
                path.lineTo(w * 0.8f, h * 0.42f)
                path.lineTo(w / 2f, h * 0.9f)
                path.lineTo(w * 0.2f, h * 0.42f)
                path.close()
                c.drawPath(path, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 3f
                p.color = Color.argb(230, 120, 220, 255)
                c.drawPath(path, p)
            }
            "star" -> {
                for (i in 0 until 10) {
                    val r = if (i % 2 == 1) w * 0.2f else w * 0.42f
                    val a = -PI / 2.0 + (i * PI) / 5.0
                    val px = (w / 2f + cos(a) * r).toFloat()
                    val py = (h / 2f + sin(a) * r).toFloat()
                    if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                c.drawPath(path, p)
            }
            else -> {
                path.moveTo(w / 2f, h * 0.08f)
                path.quadTo(w * 0.55f, h * 0.45f, w * 0.92f, h / 2f)
                path.quadTo(w * 0.55f, h * 0.55f, w / 2f, h * 0.92f)
                path.quadTo(w * 0.45f, h * 0.55f, w * 0.08f, h / 2f)
                path.quadTo(w * 0.45f, h * 0.45f, w / 2f, h * 0.08f)
                c.drawPath(path, p)
            }
        }
        return bmp
    }

    fun trailBitmap(kind: TrailKind): Bitmap {
        val w = 64f
        val h = 64f
        val bmp = createBitmap(64, 64)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (kind) {
            TrailKind.BUBBLE -> {
                p.style = Paint.Style.STROKE
                p.color = Color.argb(242, 255, 255, 255)
                p.strokeWidth = w * 0.09f
                c.drawCircle(w / 2f, h / 2f, w * 0.42f, p)
                p.style = Paint.Style.FILL
                c.drawCircle(w * 0.38f, h * 0.36f, w * 0.1f, p)
            }
            TrailKind.STAR -> {
                p.color = Color.WHITE
                val path = Path()
                path.moveTo(w / 2f, h * 0.08f)
                path.quadTo(w * 0.56f, h * 0.44f, w * 0.92f, h / 2f)
                path.quadTo(w * 0.56f, h * 0.56f, w / 2f, h * 0.92f)
                path.quadTo(w * 0.44f, h * 0.56f, w * 0.08f, h / 2f)
                path.quadTo(w * 0.44f, h * 0.44f, w / 2f, h * 0.08f)
                c.drawPath(path, p)
            }
            TrailKind.HEART -> {
                p.color = Color.WHITE
                val path = Path()
                path.moveTo(w / 2f, h * 0.24f)
                path.cubicTo(w * 0.20f, h * 0.05f, w * 0.05f, h * 0.35f, w / 2f, h * 0.88f)
                path.cubicTo(w * 0.95f, h * 0.35f, w * 0.80f, h * 0.05f, w / 2f, h * 0.24f)
                c.drawPath(path, p)
            }
            TrailKind.FIREWORK -> {
                val cx = w / 2f; val cy = h / 2f
                p.color = Color.WHITE
                p.strokeCap = Paint.Cap.ROUND
                for (i in 0 until 12) {
                    val a = (i / 12f) * 2f * PI.toFloat()
                    p.strokeWidth = if (i % 3 == 0) 2.6f else 1.6f
                    c.drawLine(cx + cos(a) * w * 0.12f, cy + sin(a) * w * 0.12f, cx + cos(a) * w * 0.46f, cy + sin(a) * w * 0.46f, p)
                }
                p.style = Paint.Style.FILL
                c.drawCircle(cx, cy, w * 0.14f, p)
            }
            TrailKind.DRIZZLE -> {
                p.color = Color.WHITE
                p.style = Paint.Style.STROKE
                p.strokeCap = Paint.Cap.ROUND
                p.strokeJoin = Paint.Join.ROUND
                p.strokeWidth = w * 0.16f
                val path = Path()
                path.moveTo(w * 0.5f, h * 0.06f)
                path.quadTo(w * 0.28f, h * 0.34f, w * 0.46f, h * 0.58f)
                path.quadTo(w * 0.62f, h * 0.80f, w * 0.40f, h * 0.95f)
                c.drawPath(path, p)
                p.style = Paint.Style.FILL
                c.drawCircle(w * 0.40f, h * 0.95f, w * 0.10f, p)
                c.drawCircle(w * 0.72f, h * 0.72f, w * 0.07f, p)
                c.drawCircle(w * 0.24f, h * 0.46f, w * 0.06f, p)
            }
            TrailKind.GROUND_RIBBON -> {
                // Soft painted ribbon stamp: bright core fading to the edges.
                p.shader = RadialGradient(
                    w / 2f, h / 2f, w / 2f,
                    intArrayOf(Color.WHITE, Color.argb(235, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.62f, 1f), Shader.TileMode.CLAMP
                )
                c.drawOval(w * 0.08f, h * 0.02f, w * 0.92f, h * 0.98f, p)
            }
            TrailKind.FIRE -> {
                // Original flame teardrop with a hotter inner core.
                p.color = Color.WHITE
                val flame = Path()
                flame.moveTo(w * 0.50f, h * 0.02f)
                flame.cubicTo(w * 0.78f, h * 0.34f, w * 0.88f, h * 0.58f, w * 0.76f, h * 0.80f)
                flame.cubicTo(w * 0.64f, h * 0.98f, w * 0.36f, h * 0.98f, w * 0.24f, h * 0.80f)
                flame.cubicTo(w * 0.12f, h * 0.58f, w * 0.30f, h * 0.34f, w * 0.50f, h * 0.02f)
                c.drawPath(flame, p)
                p.color = Color.argb(220, 255, 255, 255)
                val core = Path()
                core.moveTo(w * 0.50f, h * 0.38f)
                core.cubicTo(w * 0.66f, h * 0.58f, w * 0.68f, h * 0.78f, w * 0.58f, h * 0.90f)
                core.cubicTo(w * 0.48f, h * 0.99f, w * 0.36f, h * 0.92f, w * 0.36f, h * 0.76f)
                core.cubicTo(w * 0.36f, h * 0.60f, w * 0.44f, h * 0.48f, w * 0.50f, h * 0.38f)
                c.drawPath(core, p)
            }
            TrailKind.LIGHTNING -> {
                // Original jagged lightning bolt.
                p.color = Color.WHITE
                p.strokeJoin = Paint.Join.ROUND
                val bolt = Path()
                bolt.moveTo(w * 0.58f, h * 0.02f)
                bolt.lineTo(w * 0.30f, h * 0.52f)
                bolt.lineTo(w * 0.48f, h * 0.52f)
                bolt.lineTo(w * 0.38f, h * 0.98f)
                bolt.lineTo(w * 0.74f, h * 0.42f)
                bolt.lineTo(w * 0.55f, h * 0.42f)
                bolt.close()
                c.drawPath(bolt, p)
            }
            else -> {
                p.shader = RadialGradient(
                    w / 2f, h / 2f, w / 2f,
                    intArrayOf(Color.WHITE, Color.argb(230, 255, 255, 255), Color.TRANSPARENT),
                    floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP
                )
                c.drawCircle(w / 2f, h / 2f, w / 2f, p)
            }
        }
        return bmp
    }

    fun trailPreviewBitmap(def: TrailDef): Bitmap? {
        if (def.colors.isEmpty()) return null
        val shape = trailBitmap(def.kind)
        val out = createBitmap(96, 64)
        val c = Canvas(out)
        val n = min(def.colors.size, 3)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until n) {
            val tinted = createBitmap(40, 40)
            val tc = Canvas(tinted)
            tc.drawBitmap(shape.scale(40, 40), 0f, 0f, null)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
            paint.color = 0xFF000000.toInt() or (def.colors[i] and 0x00FFFFFF)
            tc.drawRect(0f, 0f, 40f, 40f, paint)
            paint.xfermode = null
            val px = if (n == 1) 28f else 6f + i * 22f
            val py = 10f + (i % 2) * 12f
            c.drawBitmap(tinted, px, py, null)
            tinted.recycle()
        }
        shape.recycle()
        return out
    }
}
