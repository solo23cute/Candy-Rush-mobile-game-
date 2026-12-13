package com.example.graphics

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.core.graphics.withRotation
import com.example.data.GameCatalog
import com.example.data.PatternDef
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

data class PatternMaps(
    val color: Bitmap,
    val bump: Bitmap
)

object PatternLabPainter {

    fun generatePattern(patternId: String, size: Int = 512): PatternMaps {
        val colorBmp = createBitmap(size, size)
        val bumpBmp = createBitmap(size, size)
        val cCanvas = Canvas(colorBmp)
        val bCanvas = Canvas(bumpBmp)
        val rng = Random(patternId.hashCode() * 31 + 17)
        val scale = size / 512f

        when (patternId) {
            "uv_checker" -> drawUvChecker(cCanvas, bCanvas, size, scale)
            "uv_arrows" -> drawUvArrows(cCanvas, bCanvas, size, scale)
            "uv_wire" -> drawUvWire(cCanvas, bCanvas, size, scale)
            "uv_gradient" -> drawUvGradient(colorBmp, bCanvas, size)
            "lilac_fur" -> drawLilacFur(cCanvas, bCanvas, size, scale, rng)
            "rainbow_fur" -> drawRainbowFur(cCanvas, bCanvas, size, scale, rng)
            "crochet" -> drawCrochet(cCanvas, bCanvas, size, scale)
            "tartan" -> drawTartan(cCanvas, bCanvas, size, scale)
            "quilted" -> drawQuilted(cCanvas, bCanvas, size, scale)
            "denim" -> drawDenim(cCanvas, bCanvas, size, scale)
            "cow" -> drawCow(cCanvas, bCanvas, size, scale, rng)
            "tiger" -> drawTiger(cCanvas, bCanvas, size, scale, rng)
            "leopard" -> drawLeopard(cCanvas, bCanvas, size, scale, rng)
            "zebra" -> drawZebra(cCanvas, bCanvas, size, scale)
            "dalmatian" -> drawDalmatian(cCanvas, bCanvas, size, scale, rng)
            "candy_cane" -> drawCandyCane(cCanvas, bCanvas, size)
            "polka" -> drawPolka(cCanvas, bCanvas, size, scale)
            "strawberry" -> drawStrawberry(cCanvas, bCanvas, size, scale)
            "watermelon" -> drawWatermelon(cCanvas, bCanvas, size, scale)
            "donut_sprinkles" -> drawDonutSprinkles(cCanvas, bCanvas, size, scale, rng)
            "honeycomb" -> drawHoneycomb(cCanvas, bCanvas, size, scale)
            "scales" -> drawScales(cCanvas, bCanvas, size, scale)
            "circuit" -> drawCircuit(cCanvas, bCanvas, size, scale, rng)
            "magma" -> drawMagma(cCanvas, bCanvas, size, scale, rng)
            "frost" -> drawFrost(cCanvas, bCanvas, size, scale, rng)
            "galaxy" -> drawGalaxy(cCanvas, bCanvas, size, scale, rng)
            "holo" -> drawHolo(cCanvas, bCanvas, size, scale)
            "tie_dye" -> drawTieDye(cCanvas, bCanvas, size, scale)
            "marbled" -> drawMarbled(cCanvas, bCanvas, size, scale)
            "pixel_8bit" -> drawPixel8Bit(cCanvas, bCanvas, size, scale, rng)
            "camo" -> drawCamo(cCanvas, bCanvas, size, scale, rng)
            "kawaii" -> drawKawaii(cCanvas, bCanvas, size, scale)
            else -> drawLilacFur(cCanvas, bCanvas, size, scale, rng)
        }
        return PatternMaps(colorBmp, bumpBmp)
    }

    fun composePlayableTexture(
        patternId: String,
        tileRepeat: Int,
        bumpEnabled: Boolean,
        preserveEyes: Boolean,
        baseAlbedoForEyes: Bitmap?,
        roughnessScan: Bitmap?,
        size: Int = 512
    ): Bitmap {
        val raw = generatePattern(patternId, size)
        val tiledColor = tileBitmap(raw.color, tileRepeat, size)
        val tiledBump = tileBitmap(raw.bump, tileRepeat, size)
        raw.color.recycle()
        raw.bump.recycle()

        val shaded = if (bumpEnabled) {
            applyBumpRelief(tiledColor, tiledBump)
        } else {
            tiledColor.copy(Bitmap.Config.ARGB_8888, true)
        }
        tiledColor.recycle()
        tiledBump.recycle()

        val roughApplied = if (roughnessScan != null) {
            val modulated = applyRoughnessModulation(shaded, roughnessScan)
            shaded.recycle()
            modulated
        } else {
            shaded
        }

        if (!preserveEyes || baseAlbedoForEyes == null) {
            return roughApplied
        }

        val eyeRef = baseAlbedoForEyes.scale(size, size)
        val outPixels = IntArray(size * size)
        val refPixels = IntArray(size * size)
        roughApplied.getPixels(outPixels, 0, size, 0, 0, size, size)
        eyeRef.getPixels(refPixels, 0, size, 0, 0, size, size)
        val hsl = FloatArray(3)
        for (i in refPixels.indices) {
            val c = refPixels[i]
            val r = (c ushr 16) and 0xFF
            val g = (c ushr 8) and 0xFF
            val b = c and 0xFF
            TexturePainter.rgbToHsl(r, g, b, hsl)
            val sat = hsl[1]
            val lum = hsl[2]
            if (sat <= 0.11f || lum <= 0.14f || lum >= 0.90f) {
                outPixels[i] = c
            }
        }
        val finalBmp = createBitmap(size, size)
        finalBmp.setPixels(outPixels, 0, size, 0, 0, size, size)
        roughApplied.recycle()
        if (eyeRef !== baseAlbedoForEyes) eyeRef.recycle()
        return finalBmp
    }

    fun applyRoughnessModulation(colorBmp: Bitmap, roughnessScan: Bitmap): Bitmap {
        val w = colorBmp.width
        val h = colorBmp.height
        val scaledRough = if (roughnessScan.width == w && roughnessScan.height == h) {
            roughnessScan
        } else {
            roughnessScan.scale(w, h)
        }
        val cPix = IntArray(w * h)
        val rPix = IntArray(w * h)
        colorBmp.getPixels(cPix, 0, w, 0, 0, w, h)
        scaledRough.getPixels(rPix, 0, w, 0, 0, w, h)
        for (i in cPix.indices) {
            val c = cPix[i]
            val rc = rPix[i]
            // Three.js MeshStandardMaterial reads green channel for roughness (low green = glossy)
            val rough = ((rc ushr 8) and 0xFF) / 255f
            val glossBoost = (1f - rough) * 26f - 6f
            val a = (c ushr 24) and 0xFF
            val r = (((c ushr 16) and 0xFF) + glossBoost).roundToByte()
            val g = (((c ushr 8) and 0xFF) + glossBoost).roundToByte()
            val b = ((c and 0xFF) + glossBoost).roundToByte()
            cPix[i] = (a shl 24) or (r shl 16) or (g shl 8) or b
        }
        val out = createBitmap(w, h)
        out.setPixels(cPix, 0, w, 0, 0, w, h)
        if (scaledRough !== roughnessScan) scaledRough.recycle()
        return out
    }

    fun buildAll32AtlasBitmap(patterns: List<PatternDef> = GameCatalog.LAB_PATTERNS): Bitmap {
        val cols = 4
        val rows = (patterns.size + cols - 1) / cols
        val cell = 256
        val labelH = 30
        val atlas = createBitmap(cols * cell, rows * (cell + labelH))
        val canvas = Canvas(atlas)
        canvas.drawColor(0xFF130C29.toInt())
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        patterns.forEachIndexed { idx, pat ->
            val col = idx % cols
            val row = idx / cols
            val x = col * cell
            val y = row * (cell + labelH)
            val maps = generatePattern(pat.id, cell)
            val shaded = applyBumpRelief(maps.color, maps.bump)
            maps.color.recycle()
            maps.bump.recycle()
            canvas.drawBitmap(shaded, x.toFloat(), y.toFloat(), null)
            shaded.recycle()
            canvas.drawText(pat.name, x + cell / 2f, y + cell + 20f, textPaint)
        }
        return atlas
    }

    private fun tileBitmap(src: Bitmap, repeat: Int, outSize: Int): Bitmap {
        val rep = repeat.coerceIn(1, 3)
        if (rep == 1 && src.width == outSize && src.height == outSize) {
            return src.copy(Bitmap.Config.ARGB_8888, false)
        }
        val out = createBitmap(outSize, outSize)
        val canvas = Canvas(out)
        val shader = BitmapShader(src, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        val matrix = Matrix().apply {
            val scale = outSize.toFloat() / (src.width.toFloat() * rep)
            setScale(scale, scale)
        }
        shader.setLocalMatrix(matrix)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader
        }
        canvas.drawRect(0f, 0f, outSize.toFloat(), outSize.toFloat(), paint)
        return out
    }

    private fun applyBumpRelief(colorBmp: Bitmap, bumpBmp: Bitmap): Bitmap {
        val w = colorBmp.width
        val h = colorBmp.height
        val cPix = IntArray(w * h)
        val bPix = IntArray(w * h)
        colorBmp.getPixels(cPix, 0, w, 0, 0, w, h)
        bumpBmp.getPixels(bPix, 0, w, 0, 0, w, h)
        val out = IntArray(w * h)
        for (y in 0 until h) {
            val ym = if (y > 0) y - 1 else h - 1
            val yp = if (y + 1 < h) y + 1 else 0
            for (x in 0 until w) {
                val xm = if (x > 0) x - 1 else w - 1
                val xp = if (x + 1 < w) x + 1 else 0
                val hL = (bPix[y * w + xm] and 0xFF)
                val hR = (bPix[y * w + xp] and 0xFF)
                val hU = (bPix[ym * w + x] and 0xFF)
                val hD = (bPix[yp * w + x] and 0xFF)
                val dx = (hL - hR) / 255f
                val dy = (hU - hD) / 255f
                val shade = (dx * 0.72f + dy * 0.82f) * 58f
                val c = cPix[y * w + x]
                val a = (c ushr 24) and 0xFF
                val r = (((c ushr 16) and 0xFF) + shade).roundToByte()
                val g = (((c ushr 8) and 0xFF) + shade).roundToByte()
                val b = ((c and 0xFF) + shade).roundToByte()
                out[y * w + x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
        }
        val res = createBitmap(w, h)
        res.setPixels(out, 0, w, 0, 0, w, h)
        return res
    }

    private fun Float.roundToByte(): Int = this.toInt().coerceIn(0, 255)

    private fun furStrokes(c: Canvas, b: Canvas, S: Int, scale: Float, count: Int, c1: Int, c2: Int, rng: Random) {
        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.3f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 1.4f * scale
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until count) {
            val x = rng.nextFloat() * S
            val y = rng.nextFloat() * S
            val len = (4f + rng.nextFloat() * 7f) * scale
            val ang = (-PI / 2.0 + (rng.nextFloat() - 0.5) * 0.9).toFloat()
            val dx = cos(ang) * len
            val dy = sin(ang) * len
            cp.color = if (rng.nextBoolean()) c1 else c2
            c.drawLine(x, y, x + dx, y + dy, cp)
            bp.color = if (rng.nextBoolean()) Color.WHITE else 0xFF999999.toInt()
            b.drawLine(x, y, x + dx, y + dy, bp)
        }
    }

    private fun drawUvChecker(c: Canvas, b: Canvas, S: Int, scale: Float) {
        val n = 8
        val st = S.toFloat() / n
        val qCols = intArrayOf(0xFFEF4444.toInt(), 0xFF3B82F6.toInt(), 0xFF22C55E.toInt(), 0xFFEAB308.toInt())
        val fill = Paint()
        val stroke = Paint().apply {
            style = Paint.Style.STROKE
            color = 0x59FFFFFF
            strokeWidth = 1.5f * scale
        }
        val txt = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f * scale
            typeface = Typeface.DEFAULT_BOLD
        }
        for (y in 0 until n) {
            for (x in 0 until n) {
                val q = (if (y < 4) 0 else 2) + (if (x < 4) 0 else 1)
                fill.color = if ((x + y) % 2 == 0) 0xFF1E1B4B.toInt() else qCols[q]
                val rx = x * st
                val ry = y * st
                c.drawRect(rx, ry, rx + st, ry + st, fill)
                c.drawRect(rx, ry, rx + st, ry + st, stroke)
                c.drawText("$x,$y", rx + 10f * scale, ry + 26f * scale, txt)
            }
        }
        stroke.color = Color.WHITE
        stroke.strokeWidth = 4f * scale
        c.drawLine(S / 2f, 0f, S / 2f, S.toFloat(), stroke)
        c.drawLine(0f, S / 2f, S.toFloat(), S / 2f, stroke)
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawUvArrows(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF0F172A.toInt())
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f * scale
        }
        val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val step = S / 8f
        for (i in 0 until 8) {
            for (j in 0 until 8) {
                val cx = (i + 0.5f) * step
                val cy = (j + 0.5f) * step
                ring.color = TexturePainter.hslToRgb((i * 45f) / 360f, 0.85f, 0.65f)
                c.drawCircle(cx, cy, 22f * scale, ring)
                val p = Path().apply {
                    moveTo(cx, cy - 13f * scale)
                    lineTo(cx + 9f * scale, cy + 8f * scale)
                    lineTo(cx - 9f * scale, cy + 8f * scale)
                    close()
                }
                c.drawPath(p, arrow)
            }
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawUvWire(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF1E103C.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF38BDF8.toInt()
            strokeWidth = 2f * scale
        }
        val step = (32f * scale).coerceAtLeast(8f)
        var i = 0f
        while (i <= S) {
            c.drawLine(i, 0f, i, S.toFloat(), p)
            c.drawLine(0f, i, S.toFloat(), i, p)
            i += step
        }
        p.color = 0x80F472B6.toInt()
        p.strokeWidth = 1f * scale
        var y = 0f
        while (y < S) {
            var x = 0f
            while (x < S) {
                c.drawLine(x, y, x + step, y + step, p)
                x += step
            }
            y += step
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawUvGradient(colorBmp: Bitmap, b: Canvas, S: Int) {
        val pixels = IntArray(S * S)
        for (y in 0 until S) {
            val g = ((y.toFloat() / S) * 255f).toInt().coerceIn(0, 255)
            for (x in 0 until S) {
                val r = ((x.toFloat() / S) * 255f).toInt().coerceIn(0, 255)
                pixels[y * S + x] = Color.argb(255, r, g, 200)
            }
        }
        colorBmp.setPixels(pixels, 0, S, 0, 0, S, S)
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawLilacFur(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFC8A8F8.toInt())
        b.drawColor(0xFF606060.toInt())
        val count = (12000 * scale * scale).toInt().coerceIn(1200, 14000)
        furStrokes(c, b, S, scale, count, 0xFFA87EF0.toInt(), 0x59FFFFFF, rng)
    }

    private fun drawRainbowFur(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        val grad = LinearGradient(
            0f, 0f, S.toFloat(), S.toFloat(),
            intArrayOf(0xFFFF4D6D.toInt(), 0xFFFFBE0B.toInt(), 0xFF38B000.toInt(), 0xFF00BBF9.toInt(), 0xFF9B5DE5.toInt()),
            floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, S.toFloat(), S.toFloat(), Paint().apply { shader = grad })
        b.drawColor(0xFF606060.toInt())
        val count = (12000 * scale * scale).toInt().coerceIn(1200, 14000)
        furStrokes(c, b, S, scale, count, 0x59FFFFFF, 0x20000000, rng)
    }

    private fun drawCrochet(c: Canvas, b: Canvas, S: Int, scale: Float) {
        val cols = intArrayOf(0xFFFFCFDF.toInt(), 0xFFFFF0B3.toInt(), 0xFFB8F2E6.toInt(), 0xFFC7CEEA.toInt(), 0xFFFBCFE8.toInt())
        val bh = S.toFloat() / cols.size
        val fill = Paint()
        cols.forEachIndexed { i, col ->
            fill.color = col
            c.drawRect(0f, i * bh, S.toFloat(), (i + 1) * bh + 2f, fill)
        }
        b.drawColor(0xFF505050.toInt())
        val vp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x8CFFFFFF.toInt()
            strokeWidth = 3f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val ap = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x386E465A
            strokeWidth = 1.6f * scale
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 3.2f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val step = 16f * scale
        var y = 8f * scale
        while (y < S) {
            var x = 8f * scale
            while (x < S) {
                val path = Path().apply {
                    moveTo(x - 6f * scale, y - 4f * scale)
                    lineTo(x, y + 5f * scale)
                    lineTo(x + 6f * scale, y - 4f * scale)
                }
                c.drawPath(path, vp)
                c.drawArc(RectF(x - 4f * scale, y + 1f * scale, x + 4f * scale, y + 9f * scale), 0f, 180f, false, ap)
                b.drawPath(path, bp)
                x += step
            }
            y += step
        }
    }

    private fun drawTartan(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFF472B6.toInt())
        b.drawColor(0xFF707070.toInt())
        val cp = Paint()
        val bp = Paint().apply { color = 0xFFBBBBBB.toInt() }
        val step = 64f * scale
        var i = 0f
        while (i < S) {
            cp.color = 0x7338BDF8
            c.drawRect(i, 0f, i + 28f * scale, S.toFloat(), cp)
            cp.color = 0x73FDE047
            c.drawRect(0f, i, S.toFloat(), i + 28f * scale, cp)
            cp.color = 0x8CFFFFFF.toInt()
            c.drawRect(i + 38f * scale, 0f, i + 44f * scale, S.toFloat(), cp)
            c.drawRect(0f, i + 38f * scale, S.toFloat(), i + 44f * scale, cp)
            b.drawRect(i, 0f, i + 28f * scale, S.toFloat(), bp)
            b.drawRect(0f, i, S.toFloat(), i + 28f * scale, bp)
            i += step
        }
    }

    private fun drawQuilted(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFE9D5FF.toInt())
        b.drawColor(0xFFD8D8D8.toInt())
        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFA855F7.toInt()
            strokeWidth = 3f * scale
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF202020.toInt()
            strokeWidth = 5f * scale
        }
        val step = 64f * scale
        var i = -S.toFloat()
        while (i < S * 2f) {
            c.drawLine(i, 0f, i + S, S.toFloat(), cp)
            c.drawLine(i + S, 0f, i, S.toFloat(), cp)
            b.drawLine(i, 0f, i + S, S.toFloat(), bp)
            b.drawLine(i + S, 0f, i, S.toFloat(), bp)
            i += step
        }
    }

    private fun drawDenim(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF2563EB.toInt())
        b.drawColor(0xFF707070.toInt())
        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x4793C5FD
            strokeWidth = 2f * scale
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFB0B0B0.toInt()
            strokeWidth = 2f * scale
        }
        val step = 8f * scale
        var i = -S.toFloat()
        while (i < S * 2f) {
            c.drawLine(i, 0f, i + S, S.toFloat(), cp)
            b.drawLine(i, 0f, i + S, S.toFloat(), bp)
            i += step
        }
        val stitch = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFFBBF24.toInt()
            strokeWidth = 4f * scale
            pathEffect = DashPathEffect(floatArrayOf(12f * scale, 8f * scale), 0f)
        }
        val m = 20f * scale
        c.drawRect(m, m, S - m, S - m, stitch)
    }

    private fun drawCow(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFFFFDF7.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF27272A.toInt() }
        for (i in 0 until 24) {
            val cx = rng.nextFloat() * S
            val cy = rng.nextFloat() * S
            val rx = (22f + rng.nextFloat() * 42f) * scale
            val ry = (18f + rng.nextFloat() * 34f) * scale
            val rot = rng.nextFloat() * 180f
            c.withRotation(rot, cx, cy) {
                drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            }
        }
        b.drawColor(0xFF707070.toInt())
        val furCount = (6000 * scale * scale).toInt().coerceIn(700, 7000)
        furStrokes(c, b, S, scale, furCount, 0x2EFFFFFF, 0x15000000, rng)
    }

    private fun drawTiger(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFF97316.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF18181B.toInt()
            strokeCap = Paint.Cap.ROUND
        }
        var y = 24f * scale
        while (y < S) {
            p.strokeWidth = (14f + rng.nextFloat() * 10f) * scale
            val path = Path()
            var x = 0f
            while (x <= S) {
                val wy = y + sin((x / scale) * 0.04f + (y / scale)) * 18f * scale
                if (x == 0f) path.moveTo(x, wy) else path.lineTo(x, wy)
                x += 16f * scale
            }
            c.drawPath(path, p)
            y += 54f * scale
        }
        b.drawColor(0xFF606060.toInt())
        val furCount = (6000 * scale * scale).toInt().coerceIn(700, 7000)
        furStrokes(c, b, S, scale, furCount, 0x33FFC878, 0x29000000, rng)
    }

    private fun drawLeopard(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFFBBF24.toInt())
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF451A03.toInt()
            strokeWidth = 7f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val center = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD97706.toInt() }
        for (i in 0 until 40) {
            val x = rng.nextFloat() * S
            val y = rng.nextFloat() * S
            val r = (14f + rng.nextFloat() * 14f) * scale
            c.drawArc(RectF(x - r, y - r, x + r, y + r), 12f, 285f, false, ring)
            c.drawCircle(x, y, r * 0.58f, center)
        }
        b.drawColor(0xFF707070.toInt())
        val furCount = (5500 * scale * scale).toInt().coerceIn(700, 6500)
        furStrokes(c, b, S, scale, furCount, 0x26FFFFFF, 0x26502800, rng)
    }

    private fun drawZebra(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFFAFAFA.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF18181B.toInt()
            strokeWidth = 18f * scale
            strokeCap = Paint.Cap.ROUND
        }
        var x = 20f * scale
        while (x < S) {
            val path = Path()
            var y = 0f
            while (y <= S) {
                val wx = x + sin((y / scale) * 0.03f + (x / scale)) * 22f * scale
                if (y == 0f) path.moveTo(wx, y) else path.lineTo(wx, y)
                y += 16f * scale
            }
            c.drawPath(path, p)
            x += 48f * scale
        }
        b.drawColor(0xFF757575.toInt())
    }

    private fun drawDalmatian(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(Color.WHITE)
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF18181B.toInt() }
        for (i in 0 until 75) {
            c.drawCircle(rng.nextFloat() * S, rng.nextFloat() * S, (6f + rng.nextFloat() * 15f) * scale, p)
        }
        b.drawColor(0xFF757575.toInt())
    }

    private fun drawCandyCane(c: Canvas, b: Canvas, S: Int) {
        c.drawColor(Color.WHITE)
        val cols = intArrayOf(0xFFFF5E8E.toInt(), Color.WHITE, 0xFF7EE8FA.toInt(), 0xFFFFE066.toInt())
        val step = (S * 2f) / 12f
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in -12 until 24) {
            p.color = cols[abs(i) % cols.size]
            val path = Path().apply {
                moveTo(i * step, 0f)
                lineTo(i * step + step * 0.6f, 0f)
                lineTo(i * step + step * 0.6f - S, S.toFloat())
                lineTo(i * step - S, S.toFloat())
                close()
            }
            c.drawPath(path, p)
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawPolka(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFFFF1F2.toInt())
        b.drawColor(0xFF707070.toInt())
        val cols = intArrayOf(0xFFFB7185.toInt(), 0xFF38BDF8.toInt(), 0xFFFACC15.toInt(), 0xFF4ADE80.toInt(), 0xFFC084FC.toInt())
        val cp = Paint(Paint.ANTI_ALIAS_FLAG)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val step = 64f * scale
        var row = 0
        var y = 32f * scale
        while (y < S) {
            var col = 0
            var x = 32f * scale
            while (x < S) {
                val ox = if (row % 2 == 0) 0f else 28f * scale
                val cx = (x + ox) % S
                cp.color = cols[(row + col) % cols.size]
                c.drawCircle(cx, y, 18f * scale, cp)
                b.drawCircle(cx, y, 18f * scale, bp)
                x += step
                col++
            }
            y += step
            row++
        }
    }

    private fun drawStrawberry(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFE11D48.toInt())
        b.drawColor(0xFFA0A0A0.toInt())
        val pit = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF9F1239.toInt() }
        val seed = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFDE047.toInt() }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF303030.toInt() }
        val step = 44f * scale
        var row = 0
        var y = 22f * scale
        while (y < S) {
            var x = 22f * scale
            while (x < S) {
                val sx = (x + if (row % 2 == 0) 0f else 22f * scale) % S
                c.drawOval(RectF(sx - 6f * scale, y - 9f * scale, sx + 6f * scale, y + 9f * scale), pit)
                c.drawOval(RectF(sx - 3.5f * scale, y - 6f * scale, sx + 3.5f * scale, y + 6f * scale), seed)
                b.drawOval(RectF(sx - 7f * scale, y - 10f * scale, sx + 7f * scale, y + 10f * scale), bp)
                x += step
            }
            y += step
            row++
        }
    }

    private fun drawWatermelon(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF84CC16.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF166534.toInt()
            strokeWidth = 24f * scale
            strokeCap = Paint.Cap.ROUND
        }
        var x = 32f * scale
        while (x < S) {
            val path = Path()
            var y = 0f
            while (y <= S) {
                val wx = x + sin((y / scale) * 0.08f) * 14f * scale
                if (y == 0f) path.moveTo(wx, y) else path.lineTo(wx, y)
                y += 12f * scale
            }
            c.drawPath(path, p)
            x += 84f * scale
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawDonutSprinkles(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFF9A8D4.toInt())
        b.drawColor(0xFF707070.toInt())
        val cols = intArrayOf(Color.WHITE, 0xFF38BDF8.toInt(), 0xFFFDE047.toInt(), 0xFF4ADE80.toInt(), 0xFFA855F7.toInt())
        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 6f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 6f * scale
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 160) {
            val x = rng.nextFloat() * S
            val y = rng.nextFloat() * S
            val a = rng.nextFloat() * PI.toFloat()
            val dx = cos(a) * 14f * scale
            val dy = sin(a) * 14f * scale
            cp.color = cols[i % cols.size]
            c.drawLine(x, y, x + dx, y + dy, cp)
            b.drawLine(x, y, x + dx, y + dy, bp)
        }
    }

    private fun drawHoneycomb(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF78350F.toInt())
        b.drawColor(Color.WHITE)
        val r = 32f * scale
        val dx = r * 1.5f
        val dy = r * sqrt(3f)
        val fillP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
        val strokeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
        val cols = (S / dx).toInt() + 2
        val rows = (S / dy).toInt() + 2
        for (col in -1 until cols) {
            for (row in -1 until rows) {
                val cx = col * dx
                val cy = row * dy + if (col % 2 == 0) 0f else dy / 2f
                val path = Path()
                for (k in 0 until 6) {
                    val a = (k / 6f) * 2f * PI.toFloat()
                    val px = cx + cos(a) * (r - 3f * scale)
                    val py = cy + sin(a) * (r - 3f * scale)
                    if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                fillP.color = 0xFFF59E0B.toInt()
                c.drawPath(path, fillP)
                strokeP.color = 0xFFFEF08A.toInt()
                strokeP.strokeWidth = 3f * scale
                c.drawPath(path, strokeP)

                fillP.color = 0xFF505050.toInt()
                b.drawPath(path, fillP)
                strokeP.color = Color.WHITE
                strokeP.strokeWidth = 4f * scale
                b.drawPath(path, strokeP)
            }
        }
    }

    private fun drawScales(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFF312E81.toInt())
        b.drawColor(0xFF404040.toInt())
        val cols = 8
        val rows = 14
        val sx = S.toFloat() / cols
        val sy = S.toFloat() / rows
        val cp = Paint(Paint.ANTI_ALIAS_FLAG)
        val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0x80FFFFFF.toInt()
            strokeWidth = 2f * scale
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG)
        for (r in -1..rows + 1) {
            for (col in -1..cols + 1) {
                val x = col * sx + if (r % 2 == 0) 0f else sx / 2f
                val y = r * sy
                cp.shader = RadialGradient(
                    x, y - 6f * scale, sx * 0.6f,
                    intArrayOf(0xFF67E8F9.toInt(), 0xFF818CF8.toInt(), 0xFFC084FC.toInt()),
                    floatArrayOf(0f, 0.65f, 1f),
                    Shader.TileMode.CLAMP
                )
                c.drawCircle(x, y, sx * 0.56f, cp)
                c.drawCircle(x, y, sx * 0.56f, rim)

                bp.shader = RadialGradient(
                    x, y, sx * 0.55f,
                    intArrayOf(Color.WHITE, 0xFF404040.toInt()),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                b.drawCircle(x, y, sx * 0.55f, bp)
            }
        }
    }

    private fun drawCircuit(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFF090D16.toInt())
        b.drawColor(0xFF404040.toInt())
        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val nodeP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        val bumpP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 4f * scale
        }
        for (i in 0 until 40) {
            val x1 = rng.nextInt(16) * 32f * scale
            val y1 = rng.nextInt(16) * 32f * scale
            val x2 = x1 + if (rng.nextBoolean()) 96f * scale else 0f
            val y2 = y1 + if (x2 == x1) 96f * scale else 64f * scale
            lineP.color = if (i % 3 == 0) 0xFFA855F7.toInt() else 0xFF22D3EE.toInt()
            val path = Path().apply {
                moveTo(x1, y1)
                lineTo(x2, y1)
                lineTo(x2, y2)
            }
            c.drawPath(path, lineP)
            c.drawCircle(x1, y1, 5f * scale, nodeP)
            c.drawCircle(x2, y2, 5f * scale, nodeP)
            b.drawPath(path, bumpP)
        }
    }

    private fun drawMagma(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFF1C1917.toInt())
        b.drawColor(0xFFE0E0E0.toInt())
        val outerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFF97316.toInt()
            strokeWidth = 10f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val innerP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFFFEF08A.toInt()
            strokeWidth = 3f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        val bumpP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xFF202020.toInt()
            strokeWidth = 12f * scale
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        for (i in 0 until 24) {
            var x = rng.nextFloat() * S
            var y = rng.nextFloat() * S
            val path = Path().apply { moveTo(x, y) }
            for (s in 0 until 7) {
                x += (rng.nextFloat() - 0.5f) * 90f * scale
                y += (rng.nextFloat() - 0.5f) * 90f * scale
                path.lineTo(x, y)
            }
            c.drawPath(path, outerP)
            c.drawPath(path, innerP)
            b.drawPath(path, bumpP)
        }
    }

    private fun drawFrost(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        val grad = LinearGradient(0f, 0f, 0f, S.toFloat(), 0xFFBAE6FD.toInt(), 0xFF38BDF8.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(0f, 0f, S.toFloat(), S.toFloat(), Paint().apply { shader = grad })
        b.drawColor(0xFF808080.toInt())
        val cp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = 0xD9FFFFFF.toInt()
            strokeWidth = 2.5f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            color = Color.WHITE
            strokeWidth = 2.5f * scale
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 26) {
            val cx = rng.nextFloat() * S
            val cy = rng.nextFloat() * S
            val r = (16f + rng.nextFloat() * 20f) * scale
            for (k in 0 until 6) {
                val a = (k / 6f) * 2f * PI.toFloat()
                val tx = cx + cos(a) * r
                val ty = cy + sin(a) * r
                c.drawLine(cx, cy, tx, ty, cp)
                b.drawLine(cx, cy, tx, ty, bp)
            }
        }
    }

    private fun drawGalaxy(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFF0B0824.toInt())
        val clouds = intArrayOf(0x667C3AED, 0x66EC4899, 0x6606B6D4)
        val gp = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 16) {
            val x = rng.nextFloat() * S
            val y = rng.nextFloat() * S
            val r = (80f + rng.nextFloat() * 110f) * scale
            gp.shader = RadialGradient(x, y, r, clouds[i % clouds.size], Color.TRANSPARENT, Shader.TileMode.CLAMP)
            c.drawRect(0f, 0f, S.toFloat(), S.toFloat(), gp)
        }
        val starP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        for (s in 0 until 160) {
            c.drawCircle(rng.nextFloat() * S, rng.nextFloat() * S, (0.8f + rng.nextFloat() * 2.2f) * scale, starP)
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawHolo(c: Canvas, b: Canvas, S: Int, scale: Float) {
        val cols = intArrayOf(0xFF67E8F9.toInt(), 0xFFF472B6.toInt(), 0xFFC084FC.toInt(), 0xFFFDE047.toInt(), 0xFF6EE7B7.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val step = (32f * scale).coerceAtLeast(8f)
        var yi = 0
        var y = 0f
        while (y < S) {
            var xi = 0
            var x = 0f
            while (x < S) {
                p.color = cols[(xi + yi) % cols.size]
                val t1 = Path().apply {
                    moveTo(x, y); lineTo(x + step, y); lineTo(x + step * 0.5f, y + step); close()
                }
                c.drawPath(t1, p)
                p.color = 0x73FFFFFF
                val t2 = Path().apply {
                    moveTo(x + step, y); lineTo(x + step, y + step); lineTo(x + step * 0.5f, y + step); close()
                }
                c.drawPath(t2, p)
                x += step
                xi++
            }
            y += step
            yi++
        }
        b.drawColor(0xFF909090.toInt())
    }

    private fun drawTieDye(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(Color.WHITE)
        val cols = intArrayOf(0xFFFF4D6D.toInt(), 0xFFFF9E00.toInt(), 0xFFFFEA00.toInt(), 0xFF38B000.toInt(), 0xFF00BBF9.toInt(), 0xFF9B5DE5.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 10f * scale
            strokeCap = Paint.Cap.ROUND
        }
        val cx = S / 2f
        val cy = S / 2f
        for (a in 0 until 360 step 4) {
            p.color = cols[(a / 15) % cols.size]
            val path = Path()
            var r = 0f
            while (r < S * 0.75f) {
                val rad = (a * PI.toFloat() / 180f) + (r / scale) * 0.014f
                val x = cx + cos(rad) * r
                val y = cy + sin(rad) * r
                if (r == 0f) path.moveTo(x, y) else path.lineTo(x, y)
                r += 8f * scale
            }
            c.drawPath(path, p)
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawMarbled(c: Canvas, b: Canvas, S: Int, scale: Float) {
        val grad = LinearGradient(
            0f, 0f, S.toFloat(), 0f,
            intArrayOf(0xFFFFD1E6.toInt(), 0xFFFFE9C6.toInt(), 0xFFD6F7E8.toInt(), 0xFFD4ECFF.toInt(), 0xFFEAD4FF.toInt()),
            floatArrayOf(0f, 0.25f, 0.5f, 0.75f, 1f),
            Shader.TileMode.CLAMP
        )
        c.drawRect(0f, 0f, S.toFloat(), S.toFloat(), Paint().apply { shader = grad })
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        for (i in 0 until 14) {
            p.color = if (i % 2 == 0) 0xA6FFFFFF.toInt() else 0x61F472B6
            p.strokeWidth = (18f + (i % 3) * 8f) * scale
            val bx = (i / 13f) * S
            val path = Path()
            var y = 0f
            while (y <= S) {
                val w = sin((y / S) * PI.toFloat() * 4f + i) * 34f * scale
                if (y == 0f) path.moveTo(bx + w, y) else path.lineTo(bx + w, y)
                y += 10f * scale
            }
            c.drawPath(path, p)
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawPixel8Bit(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        val sz = (32f * scale).coerceAtLeast(8f)
        val cols = intArrayOf(0xFFF472B6.toInt(), 0xFFFB7185.toInt(), 0xFFFACC15.toInt(), 0xFF4ADE80.toInt(), 0xFF38BDF8.toInt(), 0xFFA855F7.toInt())
        val fill = Paint()
        val stroke = Paint().apply {
            style = Paint.Style.STROKE
            color = 0x47FFFFFF
            strokeWidth = 1.5f * scale
        }
        val bp = Paint()
        var y = 0f
        while (y < S) {
            var x = 0f
            while (x < S) {
                fill.color = cols[rng.nextInt(cols.size)]
                c.drawRect(x, y, x + sz, y + sz, fill)
                c.drawRect(x, y, x + sz, y + sz, stroke)
                bp.color = if (rng.nextBoolean()) 0xFFC0C0C0.toInt() else 0xFF808080.toInt()
                val pad = 2f * scale
                b.drawRect(x + pad, y + pad, x + sz - pad, y + sz - pad, bp)
                x += sz
            }
            y += sz
        }
    }

    private fun drawCamo(c: Canvas, b: Canvas, S: Int, scale: Float, rng: Random) {
        c.drawColor(0xFFD8B4FE.toInt())
        val cols = intArrayOf(0xFFA7F3D0.toInt(), 0xFFFBCFE8.toInt(), 0xFFBAE6FD.toInt(), 0xFF8B5CF6.toInt())
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        for (i in 0 until 45) {
            p.color = cols[i % cols.size]
            val cx = rng.nextFloat() * S
            val cy = rng.nextFloat() * S
            val rx = (35f + rng.nextFloat() * 55f) * scale
            val ry = (22f + rng.nextFloat() * 38f) * scale
            c.withRotation(rng.nextFloat() * 180f, cx, cy) {
                drawOval(RectF(cx - rx, cy - ry, cx + rx, cy + ry), p)
            }
        }
        b.drawColor(0xFF808080.toInt())
    }

    private fun drawKawaii(c: Canvas, b: Canvas, S: Int, scale: Float) {
        c.drawColor(0xFFF5D0FE.toInt())
        b.drawColor(0xFF707070.toInt())
        val step = 64f * scale
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val bp = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        var row = 0
        var y = 32f * scale
        while (y < S) {
            var col = 0
            var x = 32f * scale
            while (x < S) {
                when ((row + col) % 5) {
                    0 -> { // Gold Star
                        p.color = 0xFFFACC15.toInt()
                        val star = starPath(x, y, 15f * scale, 7f * scale)
                        c.drawPath(star, p)
                        b.drawPath(star, bp)
                    }
                    1 -> { // Pink Heart
                        p.color = 0xFFEC4899.toInt()
                        val heart = heartPath(x, y, 13f * scale)
                        c.drawPath(heart, p)
                        b.drawPath(heart, bp)
                    }
                    2 -> { // Teal Sparkle
                        p.color = 0xFF2DD4BF.toInt()
                        val spark = sparkPath(x, y, 14f * scale)
                        c.drawPath(spark, p)
                        b.drawPath(spark, bp)
                    }
                    3 -> { // Lavender Crescent Moon
                        p.color = 0xFF7C3AED.toInt()
                        c.drawCircle(x, y, 12f * scale, p)
                        b.drawCircle(x, y, 12f * scale, bp)
                        p.color = 0xFFF5D0FE.toInt()
                        c.drawCircle(x + 5f * scale, y - 3f * scale, 10f * scale, p)
                    }
                    else -> { // Berry
                        p.color = 0xFFE11D48.toInt()
                        c.drawOval(RectF(x - 10f * scale, y - 10f * scale, x + 10f * scale, y + 13f * scale), p)
                        b.drawOval(RectF(x - 10f * scale, y - 10f * scale, x + 10f * scale, y + 13f * scale), bp)
                        p.color = 0xFF22C55E.toInt()
                        c.drawRect(x - 6f * scale, y - 13f * scale, x + 6f * scale, y - 8f * scale, p)
                        p.color = 0xFFFDE047.toInt()
                        c.drawCircle(x - 3f * scale, y, 1.5f * scale, p)
                        c.drawCircle(x + 3f * scale, y + 2f * scale, 1.5f * scale, p)
                    }
                }
                x += step
                col++
            }
            y += step
            row++
        }
    }

    private fun starPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val a = -PI / 2.0 + (i * PI) / 5.0
            val px = (cx + cos(a) * r).toFloat()
            val py = (cy + sin(a) * r).toFloat()
            if (i == 0) path.moveTo(px, py) else path.lineTo(px, py)
        }
        path.close()
        return path
    }

    private fun heartPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
        moveTo(cx, cy + r * 0.9f)
        cubicTo(cx - r * 1.4f, cy - r * 0.1f, cx - r * 0.8f, cy - r * 1.1f, cx, cy - r * 0.35f)
        cubicTo(cx + r * 0.8f, cy - r * 1.1f, cx + r * 1.4f, cy - r * 0.1f, cx, cy + r * 0.9f)
        close()
    }

    private fun sparkPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
        moveTo(cx, cy - r)
        quadTo(cx + r * 0.18f, cy - r * 0.18f, cx + r, cy)
        quadTo(cx + r * 0.18f, cy + r * 0.18f, cx, cy + r)
        quadTo(cx - r * 0.18f, cy + r * 0.18f, cx - r, cy)
        quadTo(cx - r * 0.18f, cy - r * 0.18f, cx, cy - r)
        close()
    }
}
