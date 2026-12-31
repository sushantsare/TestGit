package com.sushant.cueone.data

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import android.util.Xml
import androidx.annotation.RequiresApi
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.zip.ZipInputStream
import org.xmlpull.v1.XmlPullParser

/** Reads the text of a picked file: plain text, Word (.docx) or PDF. */
object ScriptFile {
    enum class Problem { UNREADABLE, NO_TEXT, OLD_WORD, PDF_TOO_NEW, TOO_BIG }

    sealed interface Result {
        data class Ok(val title: String, val body: String) : Result
        data class Failed(val why: Problem) : Result
    }

    val MIME = arrayOf(
        "text/*", "application/pdf", "application/msword",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    )

    private const val MAX_BYTES = 20_000_000
    private const val MAX_CHARS = 400_000

    fun read(context: Context, uri: Uri): Result = try {
        text(context, uri)
    } catch (_: IOException) {
        Result.Failed(Problem.UNREADABLE)
    } catch (_: SecurityException) {
        Result.Failed(Problem.UNREADABLE)
    } catch (_: org.xmlpull.v1.XmlPullParserException) {
        Result.Failed(Problem.UNREADABLE)
    } catch (_: IllegalArgumentException) {
        Result.Failed(Problem.UNREADABLE)
    }

    private fun text(context: Context, uri: Uri): Result {
        val r = context.contentResolver
        val head = r.openInputStream(uri)?.use { it.readUpTo(HEAD) } ?: ByteArray(0)
        val text = when {
            head.startsWith(PDF) -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM) pdf(context, uri) else return Result.Failed(Problem.PDF_TOO_NEW)

            head.startsWith(ZIP) -> r.openInputStream(uri)?.use(::docx).orEmpty()

            head.startsWith(OLE) -> return Result.Failed(Problem.OLD_WORD)

            else -> {
                val bytes = r.openInputStream(uri)?.use { it.readUpTo(MAX_BYTES + 1) } ?: ByteArray(0)
                if (bytes.size > MAX_BYTES) return Result.Failed(Problem.TOO_BIG)
                decode(bytes)
            }
        }
        val clean = tidy(text)
        return when {
            clean.isBlank() -> Result.Failed(Problem.NO_TEXT)
            clean.length > MAX_CHARS -> Result.Failed(Problem.TOO_BIG)
            else -> Result.Ok(nameOf(context, uri), clean)
        }
    }

    private fun nameOf(context: Context, uri: Uri): String = context.contentResolver
        .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }.orEmpty().substringBeforeLast('.').replace('_', ' ').trim()

    /** UTF-8 (with or without a mark), UTF-16 with a mark, otherwise the old Windows encoding. */
    @Suppress("MagicNumber") // the first bytes that mark each encoding
    fun decode(b: ByteArray): String {
        fun mark(vararg v: Int) = b.size >= v.size && v.indices.all { b[it] == v[it].toByte() }
        return when {
            mark(0xEF, 0xBB, 0xBF) -> String(b, 3, b.size - 3, Charsets.UTF_8)

            mark(0xFF, 0xFE) -> String(b, 2, b.size - 2, Charsets.UTF_16LE)

            mark(0xFE, 0xFF) -> String(b, 2, b.size - 2, Charsets.UTF_16BE)

            else -> runCatching {
                Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(b)).toString()
            }.getOrElse { String(b, Charset.forName("windows-1252")) }
        }
    }

    /** Paragraphs, tabs and line breaks of word/document.xml; everything else in the file is ignored. */
    fun docx(input: InputStream): String {
        ZipInputStream(input).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: return ""
                if (e.name != "word/document.xml") continue
                val xml = zip.readUpTo(MAX_BYTES)
                return paragraphs(ByteArrayInputStream(xml))
            }
        }
    }

    private fun paragraphs(xml: InputStream): String {
        val p = Xml.newPullParser()
        p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        p.setInput(xml, null)
        val out = StringBuilder()
        var inText = false
        while (true) {
            when (p.next()) {
                XmlPullParser.END_DOCUMENT -> return out.toString()

                XmlPullParser.START_TAG -> when (p.name) {
                    "w:t" -> inText = true
                    "w:tab" -> out.append(' ')
                    "w:br", "w:cr" -> out.append('\n')
                }

                XmlPullParser.TEXT -> if (inText) out.append(p.text)

                XmlPullParser.END_TAG -> when (p.name) {
                    "w:t" -> inText = false
                    "w:p" -> out.append('\n')
                }
            }
        }
    }

    @RequiresApi(Build.VERSION_CODES.VANILLA_ICE_CREAM)
    private fun pdf(context: Context, uri: Uri): String {
        val fd = context.contentResolver.openFileDescriptor(uri, "r") ?: return ""
        return fd.use {
            PdfRenderer(it).use { doc ->
                buildString {
                    for (i in 0 until doc.pageCount) {
                        if (length > MAX_CHARS) break
                        doc.openPage(i).use { page -> page.textContents.forEach { t -> append(t.text) } }
                        append("\n\n")
                    }
                }
            }
        }
    }

    /** Same line ends everywhere, no trailing blanks, never more than one empty line in a row. */
    fun tidy(s: String): String = s.replace("\r\n", "\n").replace('\r', '\n').replace("\u0000", "")
        .lineSequence().map { it.trimEnd() }.joinToString("\n").replace(Regex("\n{3,}"), "\n\n").trim()

    private fun InputStream.readUpTo(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(BUFFER)
        while (out.size() < max) {
            val n = read(buf, 0, minOf(buf.size, max - out.size()))
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    private fun ByteArray.startsWith(v: IntArray) = size >= v.size && v.indices.all { this[it] == v[it].toByte() }

    private const val HEAD = 8
    private const val BUFFER = 16_384
    private val PDF = intArrayOf(0x25, 0x50, 0x44, 0x46)
    private val ZIP = intArrayOf(0x50, 0x4B, 0x03, 0x04)
    private val OLE = intArrayOf(0xD0, 0xCF, 0x11, 0xE0)
}
