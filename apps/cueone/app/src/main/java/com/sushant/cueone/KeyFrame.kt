package com.sushant.cueone

import android.annotation.SuppressLint
import android.content.Context
import android.view.KeyEvent
import android.widget.FrameLayout

/**
 * Holds the whole app and sees key presses first. After a touch, Android uses up the next Enter to look for something
 * to focus, and many Bluetooth remotes send exactly that key. Only this early call comes before it.
 */
@SuppressLint("ViewConstructor")
class KeyFrame(context: Context, private val onKey: (KeyEvent) -> Boolean) : FrameLayout(context) {
    init { isFocusableInTouchMode = true }

    override fun dispatchKeyEventPreIme(event: KeyEvent): Boolean = onKey(event) || super.dispatchKeyEventPreIme(event)

    /** Early key presses only reach a view that has the focus or holds the one that has it. */
    override fun onWindowFocusChanged(hasWindowFocus: Boolean) {
        super.onWindowFocusChanged(hasWindowFocus)
        if (hasWindowFocus && !hasFocus()) requestFocus()
    }
}
