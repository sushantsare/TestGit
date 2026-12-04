package com.sushant.videoplayer.data

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import java.io.File

/** Bookmarks with notes, exported as a text file or a PDF and shared with the share sheet. */
object Export {
    fun text(title: String, marks: List<BookmarkEntity>): String = buildString {
        append(title).append('\n').append("=".repeat(title.length.coerceAtMost(40))).append("\n\n")
        marks.groupBy { it.videoTitle }.forEach { (video, list) ->
            append(video).append('\n')
            list.sortedBy { it.positionMs }.forEach { append("  ").append(Fmt.duration(it.positionMs)).append("  ").append(it.note.ifBlank { "(no note)" }).append('\n') }
            append('\n')
        }
        append("Exported from Video Player")
    }

    fun pdf(context: Context, title: String, marks: List<BookmarkEntity>): File {
        val doc = PdfDocument()
        val w = 595; val h = 842; val margin = 48f
        val head = Paint().apply { textSize = 20f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); color = 0xFF2C3E8C.toInt(); isAntiAlias = true }
        val vid = Paint().apply { textSize = 13f; typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD); color = 0xFF1E1B16.toInt(); isAntiAlias = true }
        val time = Paint().apply { textSize = 11.5f; typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD); color = 0xFFB86A0E.toInt(); isAntiAlias = true }
        val body = Paint().apply { textSize = 11.5f; color = 0xFF3A342C.toInt(); isAntiAlias = true }
        var pageNo = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
        var c = page.canvas
        var y = margin + 10
        c.drawText(title, margin, y, head); y += 28
        fun newPageIfNeeded(need: Float) {
            if (y + need > h - margin) { doc.finishPage(page); pageNo++; page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create()); c = page.canvas; y = margin }
        }
        marks.groupBy { it.videoTitle }.forEach { (video, list) ->
            newPageIfNeeded(40f); y += 8
            c.drawText(video.take(80), margin, y, vid); y += 18
            list.sortedBy { it.positionMs }.forEach { b ->
                val lines = wrap(b.note.ifBlank { "(no note)" }, body, w - margin * 2 - 70)
                newPageIfNeeded(16f * lines.size + 4)
                c.drawText(Fmt.duration(b.positionMs), margin + 4, y, time)
                lines.forEach { l -> c.drawText(l, margin + 70, y, body); y += 16 }
                y += 2
            }
        }
        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, Fmt.safeFileName("$title bookmarks") + ".pdf")
        f.outputStream().use { doc.writeTo(it) }
        doc.close()
        return f
    }

    private fun wrap(t: String, p: Paint, max: Float): List<String> {
        val out = mutableListOf<String>()
        t.split('\n').forEach { para ->
            var line = ""
            para.split(' ').forEach { word ->
                val cand = if (line.isEmpty()) word else "$line $word"
                if (p.measureText(cand) <= max) line = cand else { if (line.isNotEmpty()) out += line; line = word }
            }
            out += line
        }
        return out
    }

    fun shareFile(context: Context, f: File, mime: String) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", f)
        context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareText(context: Context, title: String, text: String) {
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val f = File(dir, Fmt.safeFileName("$title bookmarks") + ".txt").apply { writeText(text) }
        shareFile(context, f, "text/plain")
    }
}
