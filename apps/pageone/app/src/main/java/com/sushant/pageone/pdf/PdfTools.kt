package com.sushant.pageone.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.net.Uri
import android.util.Log
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationText
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.File
import java.io.OutputStream

/** A file going into Merge: a PDF or an image (each image becomes one page). */
data class MergeItem(val uri: Uri, val name: String, val isImage: Boolean, val pages: Int, val size: Long)

enum class CompressLevel(val maxDim: Int, val quality: Float) { LIGHT(2200, 0.82f), BALANCED(1500, 0.65f), STRONG(1000, 0.45f) }

/** Editing work on PDFs (PDFBox-Android, Apache 2.0). Everything here runs off the main thread. */
object PdfTools {
    private const val TAG = "PageOneTools"

    /** The PDF's own title (document info), or null. */
    fun title(file: File, password: String?): String? = load(file, password).use { it.documentInformation?.title?.takeIf { t -> t.isNotBlank() } }

    internal fun load(file: File, password: String?): PDDocument =
        if (password != null) PDDocument.load(file, password, MemoryUsageSetting.setupTempFileOnly())
        else PDDocument.load(file, MemoryUsageSetting.setupTempFileOnly())

    /** Lines of text with their boxes (page points, top-left origin) — for practice mode on any Android version. */
    fun lineBoxes(file: File, password: String?, page: Int): List<OcrLine> = runCatching {
        load(file, password).use { d ->
            val lines = ArrayList<OcrLine>()
            val st = object : PDFTextStripper() {
                val cur = StringBuilder(); var box: RectF? = null
                override fun writeString(text: String, textPositions: MutableList<com.tom_roush.pdfbox.text.TextPosition>) {
                    for (tp in textPositions) {
                        val h = tp.heightDir.coerceAtLeast(tp.fontSizeInPt * 0.7f)
                        val l = tp.xDirAdj; val b = tp.yDirAdj + h * 0.25f; val t = tp.yDirAdj - h * 1.1f; val r = l + tp.widthDirAdj
                        val bx = box; if (bx == null) box = RectF(l, t, r, b) else bx.union(l, t, r, b)
                    }
                    cur.append(text)
                }
                override fun writeWordSeparator() { cur.append(' ') }
                override fun writeLineSeparator() { flush() }
                fun flush() { box?.let { if (cur.isNotBlank()) lines += OcrLine(RectF(it), cur.toString().trim()) }; cur.setLength(0); box = null }
            }
            st.sortByPosition = true; st.startPage = page + 1; st.endPage = page + 1
            st.getText(d); st.flush()
            lines
        }
    }.getOrDefault(emptyList())

    fun isEncrypted(file: File): Boolean = try { load(file, null).close(); false } catch (e: InvalidPasswordException) { true } catch (e: Exception) { false }

    fun decryptCopy(context: Context, src: File, password: String): File {
        val out = File(File(context.cacheDir, "open").apply { mkdirs() }, "dec_${src.path.hashCode().toUInt()}.pdf")
        try {
            load(src, password).use { d -> d.isAllSecurityToBeRemoved = true; d.save(out) }
        } catch (e: InvalidPasswordException) { throw PasswordNeeded(true) }
        return out
    }

    fun pageText(file: File, password: String?, page: Int): String = runCatching {
        load(file, password).use { d ->
            PDFTextStripper().apply { startPage = page + 1; endPage = page + 1 }.getText(d)
        }
    }.getOrDefault("")

    fun outline(file: File, password: String?): List<OutlineItem> = runCatching {
        load(file, password).use { d ->
            val out = ArrayList<OutlineItem>()
            fun walk(node: PDOutlineNode, level: Int) {
                for (item in node.children()) {
                    val page = runCatching { item.findDestinationPage(d)?.let { d.pages.indexOf(it) } ?: -1 }.getOrDefault(-1)
                    if (!item.title.isNullOrBlank()) out += OutlineItem(item.title.trim(), page, level)
                    if (out.size < 2000) walk(item, level + 1)
                }
            }
            d.documentCatalog.documentOutline?.let { walk(it, 0) }
            out
        }
    }.onFailure { Log.w(TAG, "outline: ${it.message}") }.getOrDefault(emptyList())

    fun formFields(file: File, password: String?): List<FormField> = runCatching {
        load(file, password).use { d ->
            val form = d.documentCatalog.acroForm ?: return@use emptyList<FormField>()
            val out = ArrayList<FormField>()
            for (f in form.fieldTree) {
                if (f !is PDTerminalField) continue
                for (w in f.widgets) {
                    val r = w.rectangle ?: continue
                    val pageObj = w.page
                    var idx = if (pageObj != null) d.pages.indexOf(pageObj) else -1
                    if (idx < 0) idx = (0 until d.numberOfPages).firstOrNull { i -> d.getPage(i).annotations.any { it.cosObject == w.cosObject } } ?: continue
                    val rect = PageSpace(d.getPage(idx)).rectToDisplay(r)
                    out += when (f) {
                        is PDTextField -> FormField(f.fullyQualifiedName, idx, rect, FormField.Kind.TEXT, f.valueAsString ?: "", false, f.isReadOnly, f.isMultiline)
                        is PDCheckBox -> FormField(f.fullyQualifiedName, idx, rect, FormField.Kind.CHECKBOX, "", f.isChecked, f.isReadOnly, false)
                        else -> FormField(f.fullyQualifiedName, idx, rect, FormField.Kind.OTHER, f.valueAsString ?: "", false, true, false)
                    }
                }
            }
            out
        }
    }.onFailure { Log.w(TAG, "forms: ${it.message}") }.getOrDefault(emptyList())

    /**
     * Write highlights, drawings, notes and form values into a copy of [src], saved to [out].
     * Annotations are drawn into the page itself so every PDF app shows them; notes also get a sticky-note popup.
     */
    fun saveEdits(src: File, password: String?, annots: List<Annot>, forms: Map<String, String>, checks: Map<String, Boolean>, out: OutputStream) {
        load(src, password).use { d ->
            d.isAllSecurityToBeRemoved = false
            d.documentCatalog.acroForm?.let { form ->
                for ((name, v) in forms) runCatching { (form.getField(name) as? PDTextField)?.setValue(v) }.onFailure { Log.w(TAG, "field $name: ${it.message}") }
                for ((name, c) in checks) runCatching { (form.getField(name) as? PDCheckBox)?.let { if (c) it.check() else it.unCheck() } }
            }
            for ((pageIdx, list) in annots.groupBy { it.page }) {
                if (pageIdx !in 0 until d.numberOfPages) continue
                val page = d.getPage(pageIdx)
                // marks are in page points as the page is shown (PdfRenderer turns /Rotate pages upright), so the
                // drawing is turned back to the page's own space (2.0.2: highlights on turned pages were misplaced)
                val space = PageSpace(page)
                fun x(v: Float) = v
                fun y(v: Float) = space.dh - v
                PDPageContentStream(d, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                    cs.saveGraphicsState(); cs.transform(space.matrix)
                    for (a in list) {
                        when (a) {
                            is Annot.Mark -> {
                                cs.saveGraphicsState()
                                val (r, g, b) = rgb(a.color)
                                if (a.underline) {
                                    cs.setStrokingColor(r, g, b); cs.setLineWidth(1.4f)
                                    for (rc in a.rects) { cs.moveTo(x(rc.left), y(rc.bottom) + 0.8f); cs.lineTo(x(rc.right), y(rc.bottom) + 0.8f) }
                                    cs.stroke()
                                } else {
                                    // a real highlighter: multiplied into the page, so the text stays fully dark in any PDF app
                                    cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { blendMode = com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode.MULTIPLY })
                                    cs.setNonStrokingColor(r, g, b)
                                    for (rc in a.rects) cs.addRect(x(rc.left), y(rc.bottom), rc.width(), rc.height())
                                    cs.fill()
                                }
                                cs.restoreGraphicsState()
                            }
                            is Annot.Ink -> if (a.points.size > 1) {
                                cs.saveGraphicsState()
                                val (r, g, b) = rgb(a.color)
                                if (a.marker) cs.setGraphicsStateParameters(PDExtendedGraphicsState().apply { blendMode = com.tom_roush.pdfbox.pdmodel.graphics.blend.BlendMode.MULTIPLY })
                                cs.setStrokingColor(r, g, b); cs.setLineWidth(a.width); cs.setLineCapStyle(1); cs.setLineJoinStyle(1)
                                cs.moveTo(x(a.points[0].x), y(a.points[0].y))
                                for (p in a.points.drop(1)) cs.lineTo(x(p.x), y(p.y))
                                cs.stroke()
                                cs.restoreGraphicsState()
                            }
                            is Annot.Note -> {
                                val s = Annot.NOTE_SIZE
                                cs.saveGraphicsState()
                                cs.setNonStrokingColor(0.97f, 0.85f, 0.32f)
                                cs.addRect(x(a.at.x), y(a.at.y + s), s, s); cs.fill()
                                cs.setStrokingColor(0.45f, 0.36f, 0.05f); cs.setLineWidth(1f)
                                for (i in 1..3) { cs.moveTo(x(a.at.x + 4), y(a.at.y + 4f * i + 1)); cs.lineTo(x(a.at.x + s - 4), y(a.at.y + 4f * i + 1)) }
                                cs.stroke()
                                cs.restoreGraphicsState()
                            }
                        }
                    }
                    cs.restoreGraphicsState()
                }
                for (n in list.filterIsInstance<Annot.Note>()) runCatching {
                    page.annotations.add(PDAnnotationText().apply {
                        rectangle = space.rectToUser(RectF(n.at.x, n.at.y, n.at.x + Annot.NOTE_SIZE, n.at.y + Annot.NOTE_SIZE))
                        contents = n.text
                    })
                }
            }
            d.save(out)
        }
    }

    /**
     * A page's own coordinates vs. the page as shown (points, y down from the top-left), taking /Rotate and the crop box
     * into account. [matrix] maps shown coordinates (y up) onto the page's own space.
     */
    internal class PageSpace(page: com.tom_roush.pdfbox.pdmodel.PDPage) {
        private val c = page.cropBox
        val rot = ((page.rotation % 360) + 360) % 360
        private val x0 = c.lowerLeftX; private val y0 = c.lowerLeftY; private val w = c.width; private val h = c.height
        val dw = if (rot == 90 || rot == 270) h else w
        val dh = if (rot == 90 || rot == 270) w else h
        val matrix: com.tom_roush.pdfbox.util.Matrix = when (rot) {
            90 -> com.tom_roush.pdfbox.util.Matrix(0f, 1f, -1f, 0f, x0 + w, y0)
            180 -> com.tom_roush.pdfbox.util.Matrix(-1f, 0f, 0f, -1f, x0 + w, y0 + h)
            270 -> com.tom_roush.pdfbox.util.Matrix(0f, -1f, 1f, 0f, x0, y0 + h)
            else -> com.tom_roush.pdfbox.util.Matrix(1f, 0f, 0f, 1f, x0, y0)
        }
        /** Shown point (y down) → page space. */
        fun toUser(dx: Float, dy: Float): android.graphics.PointF { val yu = dh - dy
            return when (rot) { 90 -> android.graphics.PointF(x0 + w - yu, y0 + dx); 180 -> android.graphics.PointF(x0 + w - dx, y0 + h - yu)
                270 -> android.graphics.PointF(x0 + yu, y0 + h - dx); else -> android.graphics.PointF(x0 + dx, y0 + yu) } }
        /** Page space → shown point (y down). */
        fun toDisplay(ux: Float, uy: Float): android.graphics.PointF = when (rot) {
            90 -> android.graphics.PointF(uy - y0, ux - x0); 180 -> android.graphics.PointF(x0 + w - ux, uy - y0)
            270 -> android.graphics.PointF(y0 + h - uy, w - (ux - x0)); else -> android.graphics.PointF(ux - x0, y0 + h - uy) }
        fun rectToUser(r: RectF): PDRectangle { val a = toUser(r.left, r.top); val b = toUser(r.right, r.bottom)
            return PDRectangle(minOf(a.x, b.x), minOf(a.y, b.y), kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y)) }
        fun rectToDisplay(r: PDRectangle): RectF { val a = toDisplay(r.lowerLeftX, r.lowerLeftY); val b = toDisplay(r.upperRightX, r.upperRightY)
            return RectF(minOf(a.x, b.x), minOf(a.y, b.y), maxOf(a.x, b.x), maxOf(a.y, b.y)) }
    }

    private fun rgb(c: Int) = Triple(Color.red(c) / 255f, Color.green(c) / 255f, Color.blue(c) / 255f)

    /** True when a PDF can't be read without its password. */
    fun needsPassword(f: File): Boolean = runCatching {
        android.os.ParcelFileDescriptor.open(f, android.os.ParcelFileDescriptor.MODE_READ_ONLY).use { pfd -> android.graphics.pdf.PdfRenderer(pfd).close() }; false
    }.getOrElse { it is SecurityException }

    /** True when a picture covers at least half of the page (a scan, a photo of a page). */
    internal fun mostlyPicture(page: com.tom_roush.pdfbox.pdmodel.PDPage): Boolean {
        val res = page.resources ?: return false
        val area = page.cropBox.width * page.cropBox.height
        if (area <= 0f) return false
        for (n in res.xObjectNames) {
            val x = runCatching { res.getXObject(n) }.getOrNull()
            if (x is com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject) {
                // the image's own size is a good guide: scans are drawn (nearly) full page
                if (x.width * x.height >= 250_000) return true
            }
        }
        return false
    }

    /** Merge PDFs and images in order into [out]. */
    fun merge(context: Context, items: List<MergeItem>, out: OutputStream, progress: (Int, Int) -> Unit) {
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { dest ->
            val merger = PDFMergerUtility()
            val opened = ArrayList<PDDocument>()
            try {
                items.forEachIndexed { i, item ->
                    progress(i, items.size)
                    if (item.isImage) addImagePage(context, dest, item.uri)
                    else {
                        val tmp = File(context.cacheDir, "merge_$i.pdf")
                        context.contentResolver.openInputStream(item.uri)?.use { inp -> tmp.outputStream().use { inp.copyTo(it) } }
                        val src = PDDocument.load(tmp, MemoryUsageSetting.setupTempFileOnly())
                        opened += src
                        merger.appendDocument(dest, src)
                    }
                }
                progress(items.size, items.size)
                dest.save(out)
            } finally {
                opened.forEach { runCatching { it.close() } }
                File(context.cacheDir, ".").listFiles()?.filter { it.name.startsWith("merge_") }?.forEach { it.delete() }
            }
        }
    }

    /** One page of the organiser: a page of [file] (turned by [rot]), or a blank page when [file] is null. */
    data class PageSpec(val file: File?, val index: Int, val rot: Int = 0, val blankW: Float = 595f, val blankH: Float = 842f)

    /** Build a new PDF from [specs] in order (reorder, rotate, delete, duplicate, blank pages, pages from other files). */
    fun organise(src: File, password: String?, specs: List<PageSpec>, out: OutputStream) {
        val docs = HashMap<String, PDDocument>()
        fun docOf(f: File) = docs.getOrPut(f.path) { if (f.path == src.path) load(src, password) else PDDocument.load(f, MemoryUsageSetting.setupTempFileOnly()) }
        try {
            PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { dest ->
                for (s in specs) {
                    if (s.file == null) { dest.addPage(PDPage(PDRectangle(s.blankW, s.blankH))); continue }
                    val p = dest.importPage(docOf(s.file).getPage(s.index))
                    p.rotation = ((p.rotation + s.rot) % 360 + 360) % 360
                }
                // a locked PDF stays locked with the same password (2.0.2)
                if (password != null) dest.protect(com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy(password, password,
                    com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission()).apply { encryptionKeyLength = 256 })
                dest.save(out)
            }
        } finally { docs.values.forEach { runCatching { it.close() } } }
    }

    /** Photos → a private one-page-per-photo PDF (to insert in the organiser). */
    fun imagesToPdf(context: Context, uris: List<Uri>, out: File) {
        PDDocument(MemoryUsageSetting.setupTempFileOnly()).use { d -> uris.forEach { addImagePage(context, d, it) }; d.save(out) }
    }

    private fun addImagePage(context: Context, dest: PDDocument, uri: Uri) {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2600) sample *= 2
        val bmp = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: throw IllegalStateException("Can't read image")
        val upright = ImageRotation.upright(context, uri, bmp)
        val img = JPEGFactory.createFromImage(dest, upright, 0.85f)
        val w = 595f; val h = w * upright.height / upright.width
        val page = PDPage(PDRectangle(w, h))
        dest.addPage(page)
        PDPageContentStream(dest, page).use { it.drawImage(img, 0f, 0f, w, h) }
        if (upright !== bmp) upright.recycle()
        bmp.recycle()
    }

    /** Copy the chosen pages (0-based, in order) into a new PDF. */
    fun extract(src: File, password: String?, pages: List<Int>, out: OutputStream) {
        load(src, password).use { s ->
            PDDocument().use { d ->
                for (i in pages) d.importPage(s.getPage(i))
                d.save(out)
            }
        }
    }

    fun pageCount(src: File, password: String?): Int = runCatching { load(src, password).use { it.numberOfPages } }.getOrDefault(0)

    /** Shrink by re-saving large photos inside the PDF as smaller JPEGs. Text and vector art stay sharp. */
    fun compress(src: File, password: String?, level: CompressLevel, out: OutputStream, progress: (Int, Int) -> Unit) {
        load(src, password).use { d ->
            val n = d.numberOfPages
            // 2.0.2: an image used on many pages (a logo, a letterhead) is squeezed once and the same result reused,
            // and images inside form XObjects are reached too. Each form is walked only once.
            val done = HashMap<com.tom_roush.pdfbox.cos.COSBase, PDImageXObject?>()
            val seenForms = HashSet<com.tom_roush.pdfbox.cos.COSBase>()
            fun squeeze(x: PDImageXObject, where: String): PDImageXObject? {
                val key = x.cosObject
                if (done.containsKey(key)) return done[key]
                var result: PDImageXObject? = null
                if (x.softMask == null && x.bitsPerComponent > 1 && !x.isStencil) runCatching {
                    val bmp = x.image ?: return@runCatching
                    val scale = minOf(1f, level.maxDim.toFloat() / maxOf(bmp.width, bmp.height))
                    val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true) else bmp
                    val jpg = JPEGFactory.createFromImage(d, scaled, level.quality)
                    if (jpg.cosObject.length < x.cosObject.length) result = jpg
                    if (scaled !== bmp) scaled.recycle()
                    bmp.recycle()
                }.onFailure { Log.w(TAG, "image $where: ${it.message}") }
                done[key] = result
                return result
            }
            fun walk(res: com.tom_roush.pdfbox.pdmodel.PDResources, where: String) {
                for (name in res.xObjectNames.toList()) {
                    when (val x = runCatching { res.getXObject(name) }.getOrNull()) {
                        is PDImageXObject -> squeeze(x, "$name $where")?.let { res.put(name, it) }
                        is com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject ->
                            if (seenForms.add(x.cosObject)) x.resources?.let { walk(it, "$where/$name") }
                        else -> {}
                    }
                }
            }
            for (i in 0 until n) {
                progress(i, n)
                val res = d.getPage(i).resources ?: continue
                walk(res, "p$i")
            }
            progress(n, n)
            d.save(out)
        }
    }
}
