package com.example.graphics

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect

/**
 * Draws the whole UV set of one model over its own texture: every triangle is a thin line, so
 * each island of the model can be seen in one picture. The mesh keeps these places, so the same
 * picture is right before and after a skin goes on the model.
 */
object UvLayoutPainter {

    /** A [size] x [size] picture: the texture with the UV lines of [mesh] on top. */
    fun draw(mesh: MeshData, texture: Bitmap?, size: Int = 512): Bitmap {
        val out = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.rgb(26, 20, 38))
        if (texture != null) {
            canvas.drawBitmap(texture, null, Rect(0, 0, size, size), Paint(Paint.FILTER_BITMAP_FLAG))
        }
        val line = Paint().apply {
            isAntiAlias = true
            color = Color.argb(210, 120, 230, 255)
            style = Paint.Style.STROKE
            strokeWidth = 1f
        }
        val v = mesh.vertices
        val idx = mesh.indices
        val count = v.size / 8
        if (count == 0 || idx.isEmpty()) return out
        // A model with many triangles is thinned, so the islands stay readable.
        val step = (((idx.size / 3) / 9000).coerceAtLeast(1)) * 3
        var i = 0
        while (i + 2 < idx.size) {
            val a = idx[i]
            val b = idx[i + 1]
            val c = idx[i + 2]
            if (a in 0 until count && b in 0 until count && c in 0 until count) {
                val ax = u(v[a * 8 + 6], size)
                val ay = u(v[a * 8 + 7], size)
                val bx = u(v[b * 8 + 6], size)
                val by = u(v[b * 8 + 7], size)
                val cx = u(v[c * 8 + 6], size)
                val cy = u(v[c * 8 + 7], size)
                canvas.drawLine(ax, ay, bx, by, line)
                canvas.drawLine(bx, by, cx, cy, line)
                canvas.drawLine(cx, cy, ax, ay, line)
            }
            i += step
        }
        return out
    }

    /** One UV number to a pixel, wrapped so a UV outside 0..1 still lands in the picture. */
    private fun u(value: Float, size: Int): Float {
        val wrapped = value - kotlin.math.floor(value)
        return wrapped * (size - 1)
    }
}
