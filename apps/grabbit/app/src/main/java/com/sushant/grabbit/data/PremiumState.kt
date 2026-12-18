package com.sushant.grabbit.data

import android.content.Context
import android.content.SharedPreferences

/**
 * What Grabbit has learnt about the saved YouTube login's Premium audio:
 *  - FOUND once a download really got Premium audio (774/141);
 *  - NONE after two downloads in a row didn't (a normal account): then downloads skip the slow Premium route
 *    for [NONE_FOR_MS] (3 days), after which Premium is tried again (he may have subscribed);
 *  - cleared by a new login, a log-out, or "Check again" in Settings.
 */
object PremiumState {
    const val NONE_FOR_MS = 3L * 24 * 60 * 60 * 1000
    enum class State { UNKNOWN, FOUND, NONE }

    private lateinit var p: SharedPreferences
    private var now: () -> Long = { System.currentTimeMillis() }

    fun init(ctx: Context) { p = ctx.getSharedPreferences("premium_state", Context.MODE_PRIVATE) }

    /** Test hook: plain map storage and a fake clock. */
    internal fun initForTest(prefs: SharedPreferences, clock: () -> Long) { p = prefs; now = clock }

    val state: State
        get() {
            if (!::p.isInitialized) return State.UNKNOWN
            return when (p.getString("state", "")) {
                "found" -> State.FOUND
                "none" -> if (now() - p.getLong("since", 0) < NONE_FOR_MS) State.NONE else State.UNKNOWN
                else -> State.UNKNOWN
            }
        }

    /** Whether a download should try the Premium route at all. */
    fun worthTrying(): Boolean = state != State.NONE

    /** After a Premium-route download: [got] = it really came as Premium audio. */
    fun record(got: Boolean) {
        if (!::p.isInitialized) return
        if (got) { p.edit().putString("state", "found").putInt("misses", 0).apply(); return }
        val misses = p.getInt("misses", 0) + 1
        if (misses >= 2) p.edit().putString("state", "none").putLong("since", now()).putInt("misses", 0).apply()
        else p.edit().putInt("misses", misses).apply()
    }

    fun reset() { if (::p.isInitialized) p.edit().clear().apply() }
}
