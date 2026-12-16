package com.fayad.albumwall

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.SweepGradient
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** Draws the wallpaper bitmaps. No Android UI needed, so it also runs in the background service. */
object WallpaperRenderer {

    fun render(art: Bitmap, style: WallStyle, w: Int, h: Int, title: String, artist: String): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        if (style == WallStyle.COVER) {
            drawCrop(c, art, RectF(0f, 0f, w.toFloat(), h.toFloat()))
            return out
        }
        val bg = blurred(art, w, h)
        c.drawBitmap(bg, 0f, 0f, null)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply { color = Color.argb(if (style == WallStyle.BLUR) 55 else 80, 0, 0, 0) })
        when (style) {
            WallStyle.SQUARE -> drawSquare(c, art, w, h)
            WallStyle.CD -> drawCd(c, art, bg, w, h, ((title.hashCode() and 0x7fffffff) % 360).toFloat())
            WallStyle.CARD -> drawCard(c, art, w, h, title, artist, glass = false)
            WallStyle.GLASS -> drawCard(c, art, w, h, title, artist, glass = true)
            else -> {}
        }
        return out
    }

    // ---------- helpers ----------

    private fun smoothPaint() = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

    private fun drawCrop(c: Canvas, src: Bitmap, dst: RectF) {
        val sr = src.width.toFloat() / src.height
        val dr = dst.width() / dst.height()
        val rect = if (sr > dr) {
            val nw = (src.height * dr).toInt()
            Rect((src.width - nw) / 2, 0, (src.width + nw) / 2, src.height)
        } else {
            val nh = (src.width / dr).toInt()
            Rect(0, (src.height - nh) / 2, src.width, (src.height + nh) / 2)
        }
        c.drawBitmap(src, rect, dst, smoothPaint())
    }

    private fun cropTo(src: Bitmap, w: Int, h: Int): Bitmap {
        val out = Bitmap.createBitmap(max(1, w), max(1, h), Bitmap.Config.ARGB_8888)
        drawCrop(Canvas(out), src, RectF(0f, 0f, out.width.toFloat(), out.height.toFloat()))
        return out
    }

    private fun blurred(src: Bitmap, w: Int, h: Int): Bitmap {
        val bw = 96
        val bh = max(1, (bw.toFloat() * h / w).roundToInt())
        val mid = cropTo(src, bw * 2, bh * 2)
        val small = Bitmap.createScaledBitmap(mid, bw, bh, true)
        boxBlur(small, 5, 3)
        val big = Bitmap.createScaledBitmap(small, w, h, true)
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val p = Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(1.3f) })
        }
        Canvas(out).drawBitmap(big, 0f, 0f, p)
        return out
    }

    private fun boxBlur(bmp: Bitmap, radius: Int, passes: Int) {
        val w = bmp.width
        val h = bmp.height
        val a = IntArray(w * h)
        val b = IntArray(w * h)
        bmp.getPixels(a, 0, w, 0, 0, w, h)
        repeat(passes) {
            blurPass(a, b, w, h, radius, true)
            blurPass(b, a, w, h, radius, false)
        }
        bmp.setPixels(a, 0, w, 0, 0, w, h)
    }

    private fun blurPass(src: IntArray, dst: IntArray, w: Int, h: Int, r: Int, horizontal: Boolean) {
        val lines = if (horizontal) h else w
        val len = if (horizontal) w else h
        val n = 2 * r + 1
        for (l in 0 until lines) {
            var sr = 0
            var sg = 0
            var sb = 0
            for (i in -r..r) {
                val k = i.coerceIn(0, len - 1)
                val p = src[if (horizontal) l * w + k else k * w + l]
                sr += (p shr 16) and 255
                sg += (p shr 8) and 255
                sb += p and 255
            }
            for (i in 0 until len) {
                val di = if (horizontal) l * w + i else i * w + l
                dst[di] = (0xFF shl 24) or ((sr / n) shl 16) or ((sg / n) shl 8) or (sb / n)
                val ka = (i + r + 1).coerceIn(0, len - 1)
                val kr = (i - r).coerceIn(0, len - 1)
                val pa = src[if (horizontal) l * w + ka else ka * w + l]
                val pr = src[if (horizontal) l * w + kr else kr * w + l]
                sr += ((pa shr 16) and 255) - ((pr shr 16) and 255)
                sg += ((pa shr 8) and 255) - ((pr shr 8) and 255)
                sb += (pa and 255) - (pr and 255)
            }
        }
    }

    private fun roundedArt(c: Canvas, art: Bitmap, dst: RectF, rad: Float) {
        val cropped = cropTo(art, dst.width().roundToInt(), dst.height().roundToInt())
        val sh = BitmapShader(cropped, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val m = Matrix()
        m.setTranslate(dst.left, dst.top)
        sh.setLocalMatrix(m)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.shader = sh
        c.drawRoundRect(dst, rad, rad, p)
    }

    private fun softShadow(c: Canvas, r: RectF, rad: Float, blur: Float, alpha: Int) {
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = Color.rgb(24, 24, 26)
        p.setShadowLayer(blur, 0f, blur * 0.35f, Color.argb(alpha, 0, 0, 0))
        val inner = RectF(r)
        inner.inset(1.5f, 1.5f)
        c.drawRoundRect(inner, rad, rad, p)
    }

    private fun drawText(c: Canvas, text: String, x: Float, baseline: Float, maxW: Float, size: Float, col: Int, medium: Boolean) {
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG)
        p.color = col
        p.textSize = size
        p.typeface = Typeface.create(if (medium) "sans-serif-medium" else "sans-serif", Typeface.NORMAL)
        val t = TextUtils.ellipsize(text, p, maxW, TextUtils.TruncateAt.END).toString()
        c.drawText(t, x, baseline, p)
    }

    // ---------- styles ----------

    private fun drawSquare(c: Canvas, art: Bitmap, w: Int, h: Int) {
        val s = w * 0.84f
        val r = RectF((w - s) / 2f, h * 0.47f - s / 2f, (w + s) / 2f, h * 0.47f + s / 2f)
        softShadow(c, r, s * 0.06f, s * 0.07f, 130)
        roundedArt(c, art, r, s * 0.06f)
    }

    private fun drawCd(c: Canvas, art: Bitmap, bg: Bitmap, w: Int, h: Int, rotDeg: Float) {
        val d = w * 0.84f
        val cx = w / 2f
        val cy = h * 0.47f
        val r = d / 2f

        val shadow = Paint(Paint.ANTI_ALIAS_FLAG)
        shadow.color = Color.rgb(24, 24, 26)
        shadow.setShadowLayer(r * 0.12f, 0f, r * 0.05f, Color.argb(130, 0, 0, 0))
        c.drawCircle(cx, cy, r - 1.5f, shadow)

        val sq = cropTo(art, d.roundToInt(), d.roundToInt())
        val discShader = BitmapShader(sq, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        val m = Matrix()
        m.postRotate(rotDeg, sq.width / 2f, sq.height / 2f)
        m.postTranslate(cx - sq.width / 2f, cy - sq.height / 2f)
        discShader.setLocalMatrix(m)
        val disc = Paint(Paint.ANTI_ALIAS_FLAG)
        disc.shader = discShader
        c.drawCircle(cx, cy, r, disc)

        val sheen = Paint(Paint.ANTI_ALIAS_FLAG)
        sheen.shader = SweepGradient(
            cx, cy,
            intArrayOf(0x00FFFFFF, 0x4DFFFFFF, 0x00FFFFFF, 0x4DFFFFFF, 0x00FFFFFF),
            floatArrayOf(0f, 0.125f, 0.5f, 0.625f, 1f),
        )
        c.drawCircle(cx, cy, r, sheen)

        val groove = Paint(Paint.ANTI_ALIAS_FLAG)
        groove.style = Paint.Style.STROKE
        groove.color = Color.argb(38, 255, 255, 255)
        groove.strokeWidth = 1.5f
        for (f in listOf(0.35f, 0.5f, 0.65f, 0.8f, 0.92f)) c.drawCircle(cx, cy, r * f, groove)

        val hubR = r * 0.17f
        val hub = Paint(Paint.ANTI_ALIAS_FLAG)
        hub.color = Color.argb(150, 232, 232, 238)
        c.drawCircle(cx, cy, hubR, hub)
        val hubEdge = Paint(Paint.ANTI_ALIAS_FLAG)
        hubEdge.style = Paint.Style.STROKE
        hubEdge.color = Color.argb(210, 255, 255, 255)
        hubEdge.strokeWidth = max(2f, r * 0.015f)
        c.drawCircle(cx, cy, hubR, hubEdge)

        val hole = Paint(Paint.ANTI_ALIAS_FLAG)
        hole.shader = BitmapShader(bg, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, r * 0.06f, hole)

        val rim = Paint(Paint.ANTI_ALIAS_FLAG)
        rim.style = Paint.Style.STROKE
        rim.color = Color.argb(90, 255, 255, 255)
        rim.strokeWidth = 2f
        c.drawCircle(cx, cy, r - 1f, rim)
    }

    private fun drawCard(c: Canvas, art: Bitmap, w: Int, h: Int, title: String, artist: String, glass: Boolean) {
        val cw = w * 0.84f
        val pad = cw * 0.06f
        val artS = cw - pad * 2
        val textH = cw * 0.26f
        val ch = pad + artS + textH
        val left = (w - cw) / 2f
        val top = h * 0.48f - ch / 2f
        val rect = RectF(left, top, left + cw, top + ch)
        val rad = cw * 0.08f

        if (glass) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Color.argb(48, 255, 255, 255)
            c.drawRoundRect(rect, rad, rad, fill)
            val edge = Paint(Paint.ANTI_ALIAS_FLAG)
            edge.style = Paint.Style.STROKE
            edge.color = Color.argb(115, 255, 255, 255)
            edge.strokeWidth = 2f
            c.drawRoundRect(rect, rad, rad, edge)
        } else {
            softShadow(c, rect, rad, cw * 0.06f, 80)
            val fill = Paint(Paint.ANTI_ALIAS_FLAG)
            fill.color = Color.argb(247, 255, 255, 255)
            c.drawRoundRect(rect, rad, rad, fill)
        }

        val ar = RectF(left + pad, top + pad, left + pad + artS, top + pad + artS)
        roundedArt(c, art, ar, cw * 0.05f)

        val titleColor = if (glass) Color.WHITE else Color.rgb(20, 20, 22)
        val artistColor = if (glass) Color.argb(200, 255, 255, 255) else Color.rgb(120, 120, 128)
        val y1 = ar.bottom + textH * 0.45f
        drawText(c, title, left + pad, y1, artS, cw * 0.062f, titleColor, true)
        drawText(c, artist, left + pad, y1 + cw * 0.07f, artS, cw * 0.047f, artistColor, false)
    }
}
