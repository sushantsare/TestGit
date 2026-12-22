package com.sushant.cueone.test

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import kotlin.math.abs

/** The see-through text layer. Draws and handles touch in "reading" coordinates, turned by [turn] degrees. */
@SuppressLint("ViewConstructor")
class ScriptView(ctx: Context, private val script: String, private val follower: Follower, private val act: Actions) : View(ctx) {
    interface Actions { fun pause(on: Boolean); fun lock(on: Boolean); fun close() }

    private val dp = resources.displayMetrics.density
    private val text = SpannableString(script)
    private val dim = ForegroundColorSpan(0xFF8FA3B8.toInt())
    private val now = ForegroundColorSpan(0xFF0B2E6B.toInt())
    private val nowBg = BackgroundColorSpan(0xFFFFE45C.toInt())
    private val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 34 * dp; isFakeBoldText = true }
    private val small = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textSize = 13 * dp }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private var layout: StaticLayout? = null
    private val toRead = Matrix()

    /** Clockwise degrees the reading area is turned inside the window. */
    var turn = 0; private set
    private var lensSide = 0  // 0 top, 1 right, 2 left: keeps text clear of the front camera
    private var cw = 0f
    private var ch = 0f
    private var scroll = 0f
    private var dragging = false
    private var controlsUntil = 0L
    var paused = false; private set
    var locked = false; private set
    private var micOk = true
    private var level = 0f
    private var others = 0
    private var status = "Starting…"
    private var heard = ""

    private val padX get() = 20 * dp
    private val left get() = padX + if (lensSide == 2) 34 * dp else 0f
    private val right get() = cw - padX - if (lensSide == 1) 34 * dp else 0f
    private val top get() = (if (lensSide == 0) 38 * dp else 8 * dp) + 40 * dp

    fun setTurn(degrees: Int, side: Int) {
        if (degrees == turn && side == lensSide && layout != null) return
        turn = degrees; lensSide = side; build()
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) = build()

    private fun build() {
        if (width == 0 || height == 0) return
        if (turn % 180 == 0) { cw = width.toFloat(); ch = height.toFloat() } else { cw = height.toFloat(); ch = width.toFloat() }
        layout = StaticLayout.Builder.obtain(text, 0, text.length, tp, (right - left).toInt().coerceAtLeast(1))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, 1.12f).build()
        paint(); scroll = target(); invalidate()
    }

    /** Re-colours the words after the position changed. */
    fun paint() {
        text.removeSpan(dim); text.removeSpan(now); text.removeSpan(nowBg)
        val w = follower.words.getOrNull(follower.pos)
        text.setSpan(dim, 0, w?.start ?: text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        if (w != null) {
            text.setSpan(nowBg, w.start, w.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(now, w.start, w.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        invalidate()
    }

    fun mic(l: Float, silenced: Boolean, o: Int) { level = l; micOk = !silenced; others = o; invalidate() }
    fun heard(s: String) { heard = s; invalidate() }
    fun note(s: String) { status = s; invalidate() }

    private val readLine get() = (ch - top) * 0.28f
    private fun target(): Float {
        val l = layout ?: return 0f
        val at = follower.words.getOrNull(follower.pos)?.start ?: (text.length - 1).coerceAtLeast(0)
        return limit(l.getLineTop(l.getLineForOffset(at)) - readLine)
    }
    private fun limit(v: Float) = v.coerceIn(-readLine, ((layout?.height ?: 0) - readLine).coerceAtLeast(0f))

    override fun onDraw(c: Canvas) {
        val l = layout ?: return
        if (!dragging) {
            val t = target()
            if (abs(t - scroll) > 0.5f) { scroll += (t - scroll) * 0.14f; postInvalidateOnAnimation() } else scroll = t
        }
        c.drawColor(0xB3060B14.toInt())
        c.save()
        c.translate(width / 2f, height / 2f); c.rotate(turn.toFloat()); c.translate(-cw / 2, -ch / 2)
        c.save()
        c.clipRect(0f, top, cw, ch); c.translate(left, top - scroll); l.draw(c)
        c.restore()
        drawStatus(c)
        if (SystemClock.uptimeMillis() < controlsUntil || paused) { drawButtons(c); postInvalidateDelayed(200) }
        c.restore()
    }

    private fun drawStatus(c: Canvas) {
        val y = top - 40 * dp
        fill.color = if (micOk) 0xFF2ED47A.toInt() else 0xFFFF5A4F.toInt()
        c.drawCircle(left + 6 * dp, y + 10 * dp, 5 * dp, fill)
        c.drawRoundRect(RectF(left + 18 * dp, y + 7 * dp, left + 18 * dp + (level * 6).coerceAtMost(1f) * 46 * dp + 3 * dp, y + 13 * dp), 3 * dp, 3 * dp, fill)
        val m = if (paused) "Paused" else if (!micOk) "SILENCED by Android" else status
        small.color = Color.WHITE
        c.drawText("$m · other apps recording: $others", left + 74 * dp, y + 15 * dp, small)
        val tail = TextUtils.ellipsize("Heard: $heard", small, right - left, TextUtils.TruncateAt.START).toString()
        small.color = 0xFF9FD8FF.toInt(); c.drawText(tail, left, y + 34 * dp, small)
    }

    private fun labels() = listOf(if (paused) "Resume" else "Pause", "Restart", if (locked) "Unlock turn" else "Lock turn", "Close")
    private fun button(i: Int): RectF {
        val w = (right - left - 3 * 8 * dp) / 4
        return RectF(left + i * (w + 8 * dp), ch - 62 * dp, left + i * (w + 8 * dp) + w, ch - 12 * dp)
    }

    private fun drawButtons(c: Canvas) {
        labels().forEachIndexed { i, s ->
            val r = button(i)
            fill.color = 0xFFDCE6FF.toInt(); c.drawRoundRect(r, 25 * dp, 25 * dp, fill)
            small.color = 0xFF0B2E6B.toInt()
            c.drawText(s, r.centerX() - small.measureText(s) / 2, r.centerY() + 5 * dp, small)
        }
    }

    private var downX = 0f
    private var downY = 0f
    private var startScroll = 0f

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(e: MotionEvent): Boolean {
        toRead.reset(); toRead.setTranslate(-width / 2f, -height / 2f)
        toRead.postRotate(-turn.toFloat()); toRead.postTranslate(cw / 2, ch / 2)
        val p = floatArrayOf(e.x, e.y); toRead.mapPoints(p)
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downX = p[0]; downY = p[1]; startScroll = scroll }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                // the last point counts too: a quick flick can arrive with no moves in between
                if (!dragging && abs(p[1] - downY) > ViewConfiguration.get(context).scaledTouchSlop) dragging = true
                if (dragging) { scroll = limit(startScroll - (p[1] - downY)); invalidate() }
                if (e.actionMasked != MotionEvent.ACTION_MOVE) { if (dragging) endDrag() else if (e.actionMasked == MotionEvent.ACTION_UP) tap(p[0], p[1]) }
            }
        }
        return true
    }

    /** Whether the finger is moving the text; voice must not fight it. */
    val busy get() = dragging

    private fun endDrag() {
        val l = layout ?: return
        val line = l.getLineForVertical((scroll + readLine + 2 * dp).toInt())
        val i = follower.words.indexOfFirst { it.start >= l.getLineStart(line) }
        follower.moveTo(if (i < 0) follower.words.size else i)
        dragging = false
        Report.add("Finger scroll: now at word ${follower.pos}")
        paint()
    }

    private fun tap(x: Float, y: Float) {
        val shown = paused || SystemClock.uptimeMillis() < controlsUntil
        val hit = if (shown) (0..3).firstOrNull { button(it).contains(x, y) } else null
        controlsUntil = SystemClock.uptimeMillis() + 3000
        when (hit) {
            0 -> { paused = !paused; act.pause(paused) }
            1 -> { follower.moveTo(0); paint() }
            2 -> { locked = !locked; act.lock(locked) }
            3 -> act.close()
        }
        invalidate()
    }
}
