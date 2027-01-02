package com.sushant.pageone.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.multipdf.LayerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDStream
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.ceil

/** Watermark drawn on each page. */
data class WatermarkSpec(
    val text: String = "BPSC · TRE · STET",
    val logo: String? = null,         // picture file in app storage
    val kind: Int = BOTH,             // 0 logo, 1 text, 2 both
    val position: Int = DIAGONAL,     // 0 diagonal centre, 1 band, 2 tiled, 3 corner
    val opacity: Float = 0.16f,
    val size: Float = 0.55f,          // 0..1 of page width
    val rotation: Float = -32f,
    val color: Int = 0xFF386947.toInt(),
    val fromPage: Int = 0,
    val toPage: Int = Int.MAX_VALUE,
) { companion object { const val LOGO = 0; const val TEXT = 1; const val BOTH = 2; const val DIAGONAL = 0; const val BAND = 1; const val TILED = 2; const val CORNER = 3 } }

/** Page numbers, plus an optional header and footer line. */
data class NumberSpec(
    val format: Int = 2,              // 0 "3", 1 "3 / 57", 2 "Page 3 of 57"
    val position: Int = 4,            // 0 top-left, 1 top-centre, 2 top-right, 3 bottom-left, 4 bottom-centre, 5 bottom-right
    val start: Int = 1,
    val header: String = "",
    val footer: String = "",
    val skipFirst: Boolean = false,
    val numbers: Boolean = true,
    val size: Float = 9f,
) {
    fun label(i: Int, count: Int): String {
        val n = start + i - (if (skipFirst) 1 else 0); val total = start + count - 1 - (if (skipFirst) 1 else 0)
        return when (format) { 0 -> "$n"; 1 -> "$n / $total"; else -> "Page $n of $total" }
    }
}

/** Lock (needToOpen = a password to open it; print/copy/edit = what others may do) or unlock a PDF. */
data class PasswordSpec(val remove: Boolean, val password: String, val needToOpen: Boolean, val print: Boolean, val copy: Boolean, val edit: Boolean)

/**
 * Watermark, page numbers and password (2.0.2, kept from the removed Edit PDF). They only add to a page — nothing
 * already in the PDF is changed — so they work on any PDF. Drawing uses Android's text engine (Hindi shapes
 * correctly), turned into a transparent layer on top of each page. Pages turned with /Rotate get the layer turned
 * to match, so it reads upright. Our watermark is tagged, so it can be taken off later.
 */
object Stamps {
    private val WM_KEY: COSName = COSName.getPDFName("PageOneWatermark")
    private const val OLD_WM_PREFIX = "PageOneWM"      // Edit PDF's watermark (before 2.0.2)

    fun apply(
        src: File, password: String?, out: File,
        watermark: WatermarkSpec? = null, numbers: NumberSpec? = null, lock: PasswordSpec? = null,
        removeOurWatermark: Boolean = false, onPage: (Int, Int) -> Unit = { _, _ -> },
    ) {
        val keep = ArrayList<PDDocument>()       // layer documents stay open until the PDF is saved (local: no sharing between saves)
        PdfTools.load(src, password).use { doc ->
            try {
                val count = doc.numberOfPages
                val logo = watermark?.logo?.let { runCatching { BitmapFactory.decodeFile(it) }.getOrNull() }
                for (p in 0 until count) {
                    val page = doc.getPage(p)
                    if (removeOurWatermark) removeWatermarks(doc, page)
                    val wmHere = watermark != null && p in watermark.fromPage..watermark.toPage
                    if (!wmHere && numbers == null) continue
                    onPage(p, count)
                    if (numbers != null && !(numbers.skipFirst && p == 0))
                        place(doc, page, keep, tag = false) { c, w, h -> drawNumbers(c, w, h, numbers, p, count) }
                    if (wmHere) place(doc, page, keep, tag = true) { c, w, h -> drawWatermark(c, w, h, watermark!!, logo) }
                }
                when {
                    lock == null -> if (password != null) doc.isAllSecurityToBeRemoved = false
                    lock.remove -> doc.isAllSecurityToBeRemoved = true
                    else -> {
                        val ap = AccessPermission().apply {
                            setCanPrint(lock.print); setCanPrintFaithful(lock.print); setCanExtractContent(lock.copy); setCanExtractForAccessibility(true)
                            setCanModify(lock.edit); setCanFillInForm(lock.edit); setCanModifyAnnotations(lock.edit); setCanAssembleDocument(lock.edit)
                        }
                        val restricted = !lock.print || !lock.copy || !lock.edit
                        // The owner password must differ from the open password, or opening with it grants every right
                        // and the print/copy/edit limits do nothing. With no limits, one password is enough.
                        val owner = if (lock.needToOpen && restricted) java.util.UUID.randomUUID().toString() + lock.password.reversed() else lock.password
                        doc.protect(StandardProtectionPolicy(owner, if (lock.needToOpen) lock.password else "", ap).apply { encryptionKeyLength = 256 })
                    }
                }
                out.outputStream().use { doc.save(it) }
            } finally { keep.forEach { runCatching { it.close() } } }
        }
    }

    /** True when any page carries a watermark PageOne added (so "Remove watermark" can be offered). */
    fun hasOurWatermark(src: File, password: String?): Boolean = runCatching {
        PdfTools.load(src, password).use { doc -> doc.pages.any { page -> watermarkNames(page).isNotEmpty() } }
    }.getOrDefault(false)

    private fun watermarkNames(page: PDPage): List<COSName> {
        val res = page.resources ?: return emptyList()
        return res.xObjectNames.filter { n ->
            n.name.startsWith(OLD_WM_PREFIX) || runCatching { (res.getXObject(n) as? PDFormXObject)?.cosObject?.getBoolean(WM_KEY, false) == true }.getOrDefault(false)
        }
    }

    /** Our watermark forms are emptied in place: nothing else on the page is touched. */
    private fun removeWatermarks(doc: PDDocument, page: PDPage) {
        val res = page.resources ?: return
        for (n in watermarkNames(page)) {
            val f = res.getXObject(n) as? PDFormXObject ?: continue
            val empty = PDFormXObject(PDStream(doc))
            empty.bBox = f.bBox
            res.put(n, empty)
        }
    }

    /** Draw with Android's canvas on a transparent page-sized layer, import it as a form and show it on top of [page]. */
    private fun place(doc: PDDocument, page: PDPage, keep: MutableList<PDDocument>, tag: Boolean, draw: (Canvas, Float, Float) -> Unit) {
        val crop = page.cropBox
        val rot = ((page.rotation % 360) + 360) % 360
        val turned = rot == 90 || rot == 270
        val dw = if (turned) crop.height else crop.width      // size as the page is shown
        val dh = if (turned) crop.width else crop.height
        val W = ceil(dw).toInt().coerceAtLeast(1); val H = ceil(dh).toInt().coerceAtLeast(1)
        val pd = android.graphics.pdf.PdfDocument()
        val pg = pd.startPage(android.graphics.pdf.PdfDocument.PageInfo.Builder(W, H, 1).create())
        draw(pg.canvas, W.toFloat(), H.toFloat()); pd.finishPage(pg)
        val bytes = ByteArrayOutputStream().also { pd.writeTo(it) }.toByteArray(); pd.close()
        val od = PDDocument.load(bytes); keep += od
        val form = LayerUtility(doc).importPageAsForm(od, 0)
        if (tag) form.cosObject.setBoolean(WM_KEY, true)
        // map the shown (upright) page onto the page's own space, undoing /Rotate
        val x0 = crop.lowerLeftX; val y0 = crop.lowerLeftY; val w = crop.width; val h = crop.height
        val m = when (rot) {
            90 -> Matrix(0f, 1f, -1f, 0f, x0 + w, y0)
            180 -> Matrix(-1f, 0f, 0f, -1f, x0 + w, y0 + h)
            270 -> Matrix(0f, -1f, 1f, 0f, x0, y0 + h)
            else -> Matrix(1f, 0f, 0f, 1f, x0, y0 + h - H)
        }
        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
            cs.saveGraphicsState(); cs.transform(m); cs.drawForm(form); cs.restoreGraphicsState()
        }
    }

    // ---------- drawing (page points, y down, origin top-left of the page as shown)

    fun drawWatermark(c: Canvas, w: Float, h: Float, s: WatermarkSpec, logo: Bitmap?) {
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

    fun drawNumbers(c: Canvas, w: Float, h: Float, s: NumberSpec, i: Int, count: Int) {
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
}
