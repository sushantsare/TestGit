package com.sushant.pageone.pdf.edit

import android.graphics.PointF
import android.graphics.RectF

/** Text look for new or edited text. Sizes in points. */
data class TextStyle(
    val family: Int = SANS,           // 0 sans, 1 serif, 2 mono
    val size: Float = 12f,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val color: Int = 0xFF1F1F1F.toInt(),
    val align: Int = PageReader.ALIGN_LEFT,
    val spacing: Float = 1.18f,       // line height ÷ font size
) { companion object { const val SANS = 0; const val SERIF = 1; const val MONO = 2 } }

/** Everything drawn on top of a page (new text, pictures, shapes, stamps, signatures, black boxes, edited paragraphs). */
sealed class Overlay {
    abstract val page: Int
    abstract val box: RectF
    abstract fun moved(dx: Float, dy: Float, newBox: RectF? = null): Overlay

    data class Text(override val page: Int, override val box: RectF, val text: String, val style: TextStyle) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
    /** Picture from a file in app storage; [crop] is the part of the picture shown (0..1 fractions). */
    data class Picture(override val page: Int, override val box: RectF, val file: String, val crop: RectF = RectF(0f, 0f, 1f, 1f)) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
    data class Shape(override val page: Int, override val box: RectF, val kind: Int, val color: Int, val width: Float, val fill: Boolean) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
        companion object { const val LINE = 0; const val ARROW = 1; const val BOX = 2; const val CIRCLE = 3 }
    }
    data class Stamp(override val page: Int, override val box: RectF, val label: String, val color: Int, val symbol: Boolean) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
    /** Signature strokes, stored in a 0..1 box so they scale with [box]. */
    data class Ink(override val page: Int, override val box: RectF, val strokes: List<List<PointF>>, val color: Int, val width: Float) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
    data class BlackBox(override val page: Int, override val box: RectF) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
    /** Covers what's under it with the page colour (used where the original can't be removed, e.g. scanned pages). */
    data class Cover(override val page: Int, override val box: RectF, val color: Int) : Overlay() {
        override fun moved(dx: Float, dy: Float, newBox: RectF?) = copy(box = newBox ?: RectF(box).apply { offset(dx, dy) })
    }
}

/** A link area: a website or a page of this PDF. */
data class LinkSpec(val page: Int, val box: RectF, val url: String?, val toPage: Int?)

/** Watermark settings (also saved as presets). */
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

/** Page numbers, header and footer. */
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

/** Password: lock with an open password and/or permissions, or remove a password you know. */
data class PasswordSpec(val remove: Boolean, val password: String, val needToOpen: Boolean, val print: Boolean, val copy: Boolean, val edit: Boolean)

/** All edits for one PDF. Applied together when you save. */
data class EditSet(
    /** Paragraphs you changed: page → (block id → new text + style). */
    val textEdits: Map<Int, Map<Int, Overlay.Text>> = emptyMap(),
    /** Whole paragraphs or images moved up/down: page → (op index → dy). */
    val moves: Map<Int, Map<Int, Float>> = emptyMap(),
    /** Glyphs to remove for good (redact, find & remove, repeated items): page → (op → glyph indexes; empty set = whole op). */
    val removals: Map<Int, Map<Int, Set<Int>>> = emptyMap(),
    /** Images: page → (op → new box, or null to delete). */
    val imageBoxes: Map<Int, Map<Int, RectF?>> = emptyMap(),
    /** Parts of images to black out (redact a box over a picture): page → (op → boxes in page points). */
    val imageRedactions: Map<Int, Map<Int, List<RectF>>> = emptyMap(),
    /** Scanned pages cleaned (faint watermarks faded): page → strength 0..1. */
    val cleanScan: Map<Int, Float> = emptyMap(),
    /** Annotations to drop (junk links, others' watermark annotations): page → annotation indexes. */
    val dropAnnots: Map<Int, Set<Int>> = emptyMap(),
    val overlays: List<Overlay> = emptyList(),
    val links: List<LinkSpec> = emptyList(),
    val watermark: WatermarkSpec? = null,
    val removeOurWatermark: Boolean = false,
    val numbers: NumberSpec? = null,
    val password: PasswordSpec? = null,
) {
    val isEmpty get() = this == EditSet()
}
