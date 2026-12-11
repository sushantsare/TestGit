package com.sushant.pageone.pdf.edit

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/**
 * Draws overlays with Android's own text engine (so Hindi and every script shapes correctly), in page points.
 * The same code draws the live preview and the saved PDF, so what you see is what is saved.
 */
object Painter {
    fun typeface(s: TextStyle): Typeface {
        val base = when (s.family) { TextStyle.SERIF -> Typeface.SERIF; TextStyle.MONO -> Typeface.MONOSPACE; else -> Typeface.SANS_SERIF }
        val st = when { s.bold && s.italic -> Typeface.BOLD_ITALIC; s.bold -> Typeface.BOLD; s.italic -> Typeface.ITALIC; else -> Typeface.NORMAL }
        return Typeface.create(base, st)
    }

    fun paint(s: TextStyle) = TextPaint(Paint.ANTI_ALIAS_FLAG or Paint.SUBPIXEL_TEXT_FLAG).apply {
        textSize = s.size; color = s.color; typeface = typeface(s)
    }

    fun layout(text: String, s: TextStyle, width: Float): StaticLayout {
        val p = paint(s)
        val natural = p.fontMetrics.let { it.descent - it.ascent }.coerceAtLeast(0.1f)
        val mult = (s.spacing * s.size / natural).coerceIn(0.6f, 3f)
        val align = when (s.align) { PageReader.ALIGN_CENTER -> Layout.Alignment.ALIGN_CENTER; PageReader.ALIGN_RIGHT -> Layout.Alignment.ALIGN_OPPOSITE; else -> Layout.Alignment.ALIGN_NORMAL }
        val b = StaticLayout.Builder.obtain(text, 0, text.length, p, width.toInt().coerceAtLeast(1)).setAlignment(align).setLineSpacing(0f, mult).setIncludePad(false)
        if (s.align == PageReader.ALIGN_JUSTIFY && android.os.Build.VERSION.SDK_INT >= 26) b.setJustificationMode(Layout.JUSTIFICATION_MODE_INTER_WORD)
        return b.build()
    }

    /** Height a paragraph needs (points). */
    fun height(text: String, s: TextStyle, width: Float): Float = layout(text, s, width).height.toFloat()

    private val bitmapCache = android.util.LruCache<String, Bitmap>(8)
    private fun bitmap(file: String): Bitmap? = bitmapCache.get(file) ?: runCatching {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(file, o)
        var s = 1; while (maxOf(o.outWidth, o.outHeight) / s > 2400) s *= 2
        BitmapFactory.decodeFile(file, BitmapFactory.Options().apply { inSampleSize = s })
    }.getOrNull()?.also { bitmapCache.put(file, it) }

    fun draw(c: Canvas, items: List<Overlay>) { for (o in items) draw(c, o) }

    fun draw(c: Canvas, o: Overlay) {
        val b = o.box
        when (o) {
            is Overlay.Cover -> c.drawRect(b, Paint().apply { color = o.color })
            is Overlay.BlackBox -> c.drawRect(b, Paint().apply { color = Color.BLACK })
            is Overlay.Text -> { c.save(); c.translate(b.left, b.top); layout(o.text, o.style, b.width()).draw(c); c.restore() }
            is Overlay.Picture -> bitmap(o.file)?.let { bmp ->
                val src = android.graphics.Rect((o.crop.left * bmp.width).toInt(), (o.crop.top * bmp.height).toInt(), (o.crop.right * bmp.width).toInt(), (o.crop.bottom * bmp.height).toInt())
                c.drawBitmap(bmp, src, b, Paint(Paint.FILTER_BITMAP_FLAG))
            }
            is Overlay.Shape -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; strokeWidth = o.width; style = if (o.fill) Paint.Style.FILL_AND_STROKE else Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND }
                when (o.kind) {
                    Overlay.Shape.LINE -> c.drawLine(b.left, b.bottom, b.right, b.top, p.apply { style = Paint.Style.STROKE })
                    Overlay.Shape.ARROW -> {
                        p.style = Paint.Style.STROKE
                        c.drawLine(b.left, b.bottom, b.right, b.top, p)
                        val ang = atan2((b.top - b.bottom).toDouble(), (b.right - b.left).toDouble())
                        val head = (o.width * 4f).coerceAtLeast(7f)
                        val path = Path().apply {
                            moveTo(b.right, b.top)
                            lineTo((b.right - head * cos(ang - 0.45)).toFloat(), (b.top - head * sin(ang - 0.45)).toFloat())
                            lineTo((b.right - head * cos(ang + 0.45)).toFloat(), (b.top - head * sin(ang + 0.45)).toFloat()); close()
                        }
                        c.drawPath(path, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; style = Paint.Style.FILL })
                    }
                    Overlay.Shape.BOX -> c.drawRect(b, p)
                    else -> c.drawOval(b, p)
                }
            }
            is Overlay.Stamp -> {
                if (o.symbol) {
                    val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; textSize = b.height() * 0.9f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER }
                    c.drawText(o.label, b.centerX(), b.centerY() - (p.ascent() + p.descent()) / 2, p)
                } else {
                    val stroke = (b.height() * 0.07f).coerceAtLeast(1.2f)
                    c.drawRoundRect(RectF(b).apply { inset(stroke / 2, stroke / 2) }, b.height() * 0.16f, b.height() * 0.16f,
                        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; style = Paint.Style.STROKE; strokeWidth = stroke })
                    val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); letterSpacing = 0.06f; textAlign = Paint.Align.CENTER }
                    p.textSize = b.height() * 0.5f
                    while (p.measureText(o.label) > b.width() * 0.86f && p.textSize > 4f) p.textSize -= 0.5f
                    c.drawText(o.label, b.centerX(), b.centerY() - (p.ascent() + p.descent()) / 2, p)
                }
            }
            is Overlay.Ink -> {
                val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = o.color; strokeWidth = o.width; style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
                for (s in o.strokes) if (s.size > 1) {
                    val path = Path(); path.moveTo(b.left + s[0].x * b.width(), b.top + s[0].y * b.height())
                    for (pt in s.drop(1)) path.lineTo(b.left + pt.x * b.width(), b.top + pt.y * b.height())
                    c.drawPath(path, p)
                }
            }
        }
    }

    /** Watermark for one page ([logo] already loaded). */
    fun watermark(c: Canvas, w: Float, h: Float, s: WatermarkSpec, logo: Bitmap?) {
        val alpha = (s.opacity.coerceIn(0.03f, 1f) * 255).toInt()
        val target = w * s.size.coerceIn(0.1f, 1f)
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = s.color; this.alpha = alpha; typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD) }
        val showText = s.kind != WatermarkSpec.LOGO && s.text.isNotBlank()
        val showLogo = s.kind != WatermarkSpec.TEXT && logo != null
        fun unit(cx: Float, cy: Float, scale: Float, rot: Float) {
            c.save(); c.translate(cx, cy); c.rotate(rot)
            val logoSize = if (showLogo) target * scale * (if (showText) 0.22f else 0.5f) else 0f
            val gap = if (showLogo && showText) logoSize * 0.18f else 0f
            var textW = 0f
            if (showText) { tp.textSize = 40f; textW = tp.measureText(s.text); tp.textSize = 40f * (target * scale - logoSize - gap) / textW.coerceAtLeast(1f); textW = tp.measureText(s.text) }
            val total = logoSize + gap + textW
            var x = -total / 2
            if (showLogo) { c.drawBitmap(logo!!, null, RectF(x, -logoSize / 2, x + logoSize, logoSize / 2), Paint(Paint.FILTER_BITMAP_FLAG).apply { this.alpha = alpha }); x += logoSize + gap }
            if (showText) c.drawText(s.text, x, -(tp.ascent() + tp.descent()) / 2, tp)
            c.restore()
        }
        when (s.position) {
            WatermarkSpec.BAND -> unit(w / 2, h / 2, 1f, 0f)
            WatermarkSpec.TILED -> { var y = h * 0.14f; var row = 0; while (y < h) { var x = if (row % 2 == 0) w * 0.25f else w * 0.5f; while (x < w + 1) { unit(x, y, 0.42f, s.rotation); x += w * 0.5f }; y += h * 0.22f; row++ } }
            WatermarkSpec.CORNER -> unit(w - target * 0.3f - 18f, h - 26f, 0.55f, 0f)
            else -> unit(w / 2, h / 2, 1f, s.rotation)
        }
    }

    private val positions = listOf(0f to 0f, 0.5f to 0f, 1f to 0f, 0f to 1f, 0.5f to 1f, 1f to 1f)

    /** Page number + header + footer on one page. */
    fun numbers(c: Canvas, w: Float, h: Float, s: NumberSpec, i: Int, count: Int) {
        if (s.skipFirst && i == 0) return
        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(60, 60, 60); textSize = s.size; typeface = Typeface.SANS_SERIF }
        val margin = 22f
        fun at(text: String, pos: Int) {
            val (fx, fy) = positions[pos]
            p.textAlign = when (fx) { 0f -> Paint.Align.LEFT; 1f -> Paint.Align.RIGHT; else -> Paint.Align.CENTER }
            val x = when (fx) { 0f -> margin * 1.6f; 1f -> w - margin * 1.6f; else -> w / 2 }
            val y = if (fy == 0f) margin + s.size else h - margin
            c.drawText(text, x, y, p)
        }
        if (s.numbers) at(s.label(i, count), s.position)
        val top = s.position < 3
        if (s.header.isNotBlank()) at(s.header, if (top) (if (s.position == 0) 2 else 0) else 1)
        if (s.footer.isNotBlank()) at(s.footer, if (!top) (if (s.position == 3) 5 else 3) else 4)
    }

    fun today(): String = SimpleDateFormat("d MMM yyyy", Locale.ENGLISH).format(Date()).uppercase(Locale.ENGLISH)
}
