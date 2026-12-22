@file:androidx.annotation.OptIn(markerClass = [androidx.media3.common.util.UnstableApi::class])

package com.sushant.tarang

import android.Manifest
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.sushant.tarang.data.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks through EVERY screen like a user (standing rule: every page is tested) with real songs on the emulator,
 * saving light and dark screenshots to Pictures/AppShots. Soft checks: problems are collected with a screenshot
 * and the test fails at the end if there were any.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val perms: GrantPermissionRule =
        if (Build.VERSION.SDK_INT >= 33) GrantPermissionRule.grant(Manifest.permission.READ_MEDIA_AUDIO)
        else GrantPermissionRule.grant(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)

    private val app get() = ApplicationProvider.getApplicationContext<TarangApp>()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private var shots = 0
    private var suffix = ""
    private val problems = mutableListOf<String>()

    private fun log(m: String) = Log.i("Walk", m)
    private fun problem(what: String) { problems += what; log("PROBLEM $what"); runCatching { shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) } }
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun waitTag(tag: String, ms: Long = 8_000, soft: Boolean = false): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it && !soft) problem("missing $tag") }
    private fun click(tag: String) {
        dismissSystemDialogs(); log("click $tag"); if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun clickTo(tag: String, expect: String) { click(tag); if (!waitTag(expect, 5_000, soft = true)) { log("retry $tag"); click(tag); waitTag(expect) } }
    private fun type(tag: String, text: String) { if (!waitTag(tag)) return; compose.onNodeWithTag(tag).performTextClearance(); compose.onNodeWithTag(tag).performTextInput(text); compose.waitForIdle() }
    private fun dismissSystemDialogs() {
        runCatching {
            val d = androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
            val wait = d.findObject(androidx.test.uiautomator.By.text("Wait"))
            if (wait != null && d.findObject(androidx.test.uiautomator.By.textContains("isn't responding")) != null) { wait.click(); Thread.sleep(500) }
        }
    }
    private fun back() {
        dismissSystemDialogs()
        InstrumentationRegistry.getInstrumentation().uiAutomation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        Thread.sleep(600); compose.waitForIdle()
    }
    /** Go to a bottom tab like a user: press back until the tab bar shows (it hides on inner screens), then tap. */
    private fun tab(r: String, expect: String) {
        repeat(4) { if (has("tab_$r")) return@repeat; back() }
        clickTo("tab_$r", expect)
    }
    private fun go(route: String, waitFor: String? = null) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        compose.waitForIdle(); waitFor?.let { waitTag(it) }; log("opened $route")
    }
    private fun shot(name: String) {
        compose.waitForIdle(); Thread.sleep(900); dismissSystemDialogs()
        val bmp: Bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot() ?: return
        val file = "%02d_%s%s.png".format(++shots, name, suffix)
        val cv = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, file); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
        }
        val cr = app.contentResolver
        cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)?.let { uri -> cr.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        log("shot $file")
    }
    private fun song(file: String): Song? = app.repo.library.value.songs.firstOrNull { it.fileName.equals(file, true) }.also { if (it == null) problem("song $file not in library") }

    @Test fun walkthroughEveryScreen() {
        try { walk() } catch (t: Throwable) {
            runCatching { shot("FAILED_here") }
            runCatching { compose.onRoot(useUnmergedTree = true).printToLog("WalkTree") }
            throw t
        }
        log("problems=${problems.size}")
        org.junit.Assert.assertTrue("Walkthrough problems: " + problems.joinToString("; "), problems.isEmpty())
    }

    private fun vm(): com.sushant.tarang.ui.MainVm { var v: com.sushant.tarang.ui.MainVm? = null; scenario.onActivity { v = it.vm }; return v!! }
    private fun queue(): List<Long> = vm().player.ui.value.queueIds
    private fun current(): Long? = vm().player.ui.value.currentId
    /** The full player's cover belongs to the song playing and sits exactly in the middle (no half-swiped row). */
    private fun coverOk(where: String): Boolean {
        val id = current() ?: return true
        val want = app.repo.library.value.byId[id]?.title ?: return true
        val node = runCatching { compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).fetchSemanticsNodes().firstOrNull() }.getOrNull()
        if (node == null) { problem("$where: no cover in the full player"); return false }
        val desc = runCatching { node.config[androidx.compose.ui.semantics.SemanticsProperties.ContentDescription].joinToString() }.getOrDefault("")
        var ok = true
        if (!desc.endsWith(want)) { problem("$where: cover shows '$desc' but '$want' is playing"); ok = false }
        val sheet = bounds("full_player")
        val c = node.boundsInRoot
        if (sheet != null && kotlin.math.abs((c.left + c.right) / 2f - (sheet.left + sheet.right) / 2f) > 4f) {
            problem("$where: cover is not centred (${c.left}..${c.right} in ${sheet.left}..${sheet.right})"); ok = false
        }
        if (kotlin.math.abs(c.width - c.height) > 4f) { problem("$where: cover is not square (${c.width} x ${c.height})"); ok = false }
        return ok
    }
    private fun title(): String = runCatching {
        compose.onAllNodesWithTag("player_title", useUnmergedTree = true).onFirst().fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text }
    }.getOrDefault("")
    private fun bounds(tag: String) = runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot }.getOrNull()
    private fun isFull() = has("full_player") && !has("mini_player")
    private fun isMini() = has("mini_player") && !has("full_player")
    private fun settle() { Thread.sleep(1300); compose.waitForIdle() }
    /**
     * Greeting: "Good morning" on one line beside the icon when it fits at full size, otherwise "Good" + icon on the row of
     * the Search | Settings pill and the second word below; nothing overlapping either way.
     */
    private fun checkGreeting(where: String) {
        val w1 = bounds("greet_word1"); val w2 = bounds("greet_word2"); val ic = bounds("greeting_icon"); val pill = bounds("open_search")
        if (w1 == null || w2 == null || ic == null || pill == null) { problem("$where: greeting parts missing"); return }
        fun mid(r: androidx.compose.ui.geometry.Rect) = (r.top + r.bottom) / 2f
        val pillRow = bounds("open_settings")?.let { pill.copy(right = it.right) } ?: pill
        if (mid(w1) < pill.top || mid(w1) > pill.bottom) problem("$where: 'Good' is not on the row of the Search | Settings buttons")
        if (mid(ic) < pill.top || mid(ic) > pill.bottom) problem("$where: the time-of-day icon is not on the first row")
        if (ic.right > pill.left + 1f) problem("$where: icon touches the Search | Settings buttons")
        if (w2.width < 4f) problem("$where: second word is empty")
        val oneLine = mid(w2) in pill.top..pill.bottom
        if (oneLine) {
            if (w2.left < w1.right - 1f) problem("$where: the two words overlap")
            if (ic.left < w2.right - 1f) problem("$where: icon overlaps the greeting")
            if (w2.right > pillRow.left) problem("$where: one-line greeting runs into the buttons")
        } else {
            if (ic.left < w1.right - 1f) problem("$where: icon overlaps 'Good'")
            if (w2.top < w1.bottom - 4f || w2.top < pill.bottom - 4f) problem("$where: second word is not below the first row")
            // it went to two lines, so the whole greeting must really not fit on one line beside the icon
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            if (w1.left + w1.width + 8f * dp + w2.width + 12f * dp + ic.width + 12f * dp < pill.left - 2f * dp) problem("$where: greeting split in two lines although it fits on one")
        }
    }
    /** Every segment of a pill group: equal width and height, label inside with room on both sides, ✓ only when it fits. */
    private fun checkPills(tags: List<String>, where: String) {
        val segs = tags.map { bounds(it) }
        if (segs.any { it == null }) { problem("$where: pill missing"); return }
        val w = segs.map { it!!.width }; val h = segs.map { it!!.height }
        if (w.max() - w.min() > 2f || h.max() - h.min() > 2f) problem("$where: pills are not all the same size ($w x $h)")
        tags.forEach { t ->
            val seg = bounds(t)!!
            val texts = compose.onAllNodes(hasParent(hasTestTag(t)) or hasAnyAncestor(hasTestTag(t)), useUnmergedTree = true).fetchSemanticsNodes()
                .filter { it.config.contains(androidx.compose.ui.semantics.SemanticsProperties.Text) }
            texts.forEach { n ->
                val b = n.boundsInRoot
                if (b.left < seg.left - 1f || b.right > seg.right + 1f) problem("$where: label of $t spills out of its pill")
                val l = b.left - seg.left; val r = seg.right - b.right
                if (!has("seg_check") && kotlin.math.abs(l - r) > 3f) problem("$where: $t label is not centred ($l vs $r)")
            }
        }
    }
    private val playingNow = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "Playing now")
    /** The song playing now must be marked as playing in this list, wherever it was started from. */
    private fun checkMarked(listTag: String, where: String) {
        val id = current() ?: return
        runCatching { compose.onNodeWithTag(listTag, useUnmergedTree = true).performScrollToNode(hasTestTag("song_$id")) }
        compose.waitForIdle(); Thread.sleep(300)
        val ok = compose.onAllNodes(hasTestTag("song_$id") and playingNow, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        if (!ok) problem("playing song not marked in $where") else shot("marked_in_${where.replace(' ', '_')}")
        val others = compose.onAllNodes(playingNow, useUnmergedTree = true).fetchSemanticsNodes()
            .count { androidx.compose.ui.semantics.SemanticsProperties.TestTag in it.config && it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag].startsWith("song_") }
        if (others > 1) problem("more than one song marked as playing in $where")
    }
    /** Big title and the top-bar buttons share one row. */
    private fun checkInlineTitle(where: String, buttonTag: String) {
        val t = bounds("page_title"); val b = bounds(buttonTag)
        if (t == null || b == null) { problem("$where: title or $buttonTag missing"); return }
        val c = (t.top + t.bottom) / 2f
        if (c < b.top || c > b.bottom) problem("$where: big title is not on the same row as the buttons")
        if (t.right > b.left + 1f) problem("$where: title overlaps the buttons")
    }

    /** While the player moves between full and mini, the cover must stay inside the player (never cut off mid-screen). */
    private fun checkCoverInside(at: String) {
        val c = bounds("player_cover"); val sheet = bounds("full_player") ?: bounds("mini_player")
        if (c == null || sheet == null) return
        val slack = 2f
        if (c.left < sheet.left - slack || c.right > sheet.right + slack || c.top < sheet.top - slack || c.bottom > sheet.bottom + slack)
            problem("cover outside the player at $at ($c vs $sheet)")
    }

    /** Pull the full player down part of the way, screenshot at 25/50/75 %, and let go. */
    private fun pullDownInSteps(startTag: String, name: String) {
        val node = compose.onAllNodesWithTag(startTag, useUnmergedTree = true).onFirst()
        val h = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.heightPixels.toFloat()
        node.performTouchInput { down(center) }
        listOf(25, 50, 75).forEach { pct ->
            node.performTouchInput { repeat(8) { moveBy(Offset(0f, h * 0.19f / 8f), delayMillis = 16) } }
            compose.waitForIdle(); checkCoverInside("$pct%"); shot("${name}_$pct")
            // the buttons change shape with the finger: halfway down, Play (playing) is still a cookie on its way to the
            // mini player's rounded square (it no longer jumps to a circle the moment the pull starts)
            if (pct == 50 && vm().player.ui.value.isPlaying && !has("btn_play_cookie")) problem("Play/Pause does not step through cookie shapes while the player closes")
        }
        node.performTouchInput { up() }
        settle()
    }

    /** Real screen pixels (what the eye sees). */
    private fun screen(): Bitmap? = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.copy(Bitmap.Config.ARGB_8888, false)
    /**
     * Holds [tag] down and checks that no press shade shows outside its own visible shape: every pixel around the shape that
     * had the page's colour before the press still has it. [around] = the page's colour is read just outside the element.
     */
    private fun checkPress(tag: String, where: String) {
        if (!waitTag(tag, 4000, soft = true)) { problem("$where: $tag missing for the press check"); return }
        compose.waitForIdle(); Thread.sleep(400)
        val b = bounds(tag) ?: return
        val x0 = b.left.toInt().coerceAtLeast(0); val y0 = b.top.toInt().coerceAtLeast(0)
        val before = screen() ?: return
        val node = compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst()
        // (the test drives the app's clock: long enough for the press to show, too short for a long press)
        compose.mainClock.autoAdvance = false
        node.performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(260); Thread.sleep(400)
        val after = screen()
        node.performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle(); Thread.sleep(200)
        if (after == null) return
        val x1 = b.right.toInt().coerceAtMost(before.width); val y1 = b.bottom.toInt().coerceAtMost(before.height)
        val page = before.getPixel((x0 - 3).coerceAtLeast(0), ((y0 + y1) / 2).coerceIn(0, before.height - 1))
        fun d(a: Int, c: Int) = maxOf(kotlin.math.abs((a shr 16 and 255) - (c shr 16 and 255)), kotlin.math.abs((a shr 8 and 255) - (c shr 8 and 255)), kotlin.math.abs((a and 255) - (c and 255)))
        var outside = 0; var shaded = 0
        // the button itself may stretch over the page (mini player): pixels that are the button's own colour, or its soft edge
        // (within 2 px of it), are the button, not a shade
        val own = before.getPixel(((x0 + x1) / 2).coerceIn(0, before.width - 1), (y0 + (y1 - y0) / 8).coerceIn(0, before.height - 1))
        val solid = d(own, page) > 8
        fun button(x: Int, y: Int) = solid && (-2..2).any { i -> (-2..2).any { j -> d(after.getPixel((x + i).coerceIn(0, after.width - 1), (y + j).coerceIn(0, after.height - 1)), own) <= 4 } }
        for (y in y0 until y1) for (x in x0 until x1) if (d(before.getPixel(x, y), page) <= 2) { outside++; if (d(after.getPixel(x, y), before.getPixel(x, y)) > 5 && !button(x, y)) shaded++ }
        log("press $where $tag outside=$outside shaded=$shaded")
        if (outside > 40 && shaded > outside * 0.02f + 12) problem("$where: pressing $tag shades outside its own shape ($shaded of $outside px)")
    }
    private fun playerParts(frame: String): Map<String, androidx.compose.ui.geometry.Rect> {
        val f = bounds(frame) ?: return emptyMap()
        return (listOf("player_cover", "player_title", "btn_prev", "btn_play", "btn_next").mapNotNull { t -> bounds(t)?.let { t to it.translate(-f.left, -f.top) } } + (frame to f)).toMap()
    }
    /** The bar over Up next / Lyrics is the mini player, moved up: same size, same pieces in the same places, same swipes. */
    private fun checkTopBar(mini: Map<String, androidx.compose.ui.geometry.Rect>) {
        settle()
        val bar = playerParts("panel_header")
        val m = mini["mini_player"]; val b = bar["panel_header"]
        if (m == null || b == null) { problem("top bar check: mini player or bar missing"); return }
        if (kotlin.math.abs(m.width - b.width) > 1.5f || kotlin.math.abs(m.height - b.height) > 1.5f || kotlin.math.abs(m.left - b.left) > 1.5f) problem("top bar is not the size of the mini player ($b vs $m)")
        listOf("player_cover", "btn_prev", "btn_play", "btn_next").forEach { t ->
            val x = mini[t]; val y = bar[t]
            if (x == null || y == null) problem("top bar check: $t missing")
            else if (kotlin.math.abs(x.left - y.left) > 2f || kotlin.math.abs(x.top - y.top) > 2f || kotlin.math.abs(x.width - y.width) > 2f || kotlin.math.abs(x.height - y.height) > 2f) problem("top bar: $t is not where it is in the mini player ($y vs $x)")
        }
        val was = current(); val i = queue().indexOf(was)
        fun swipe(left: Boolean) = compose.onNodeWithTag("panel_header", useUnmergedTree = true).performTouchInput {
            if (left) swipeLeft(startX = width * 0.55f, endX = width * 0.05f, durationMillis = 220) else swipeRight(startX = width * 0.1f, endX = width * 0.6f, durationMillis = 220) }
        if (i in 0 until queue().lastIndex) {
            swipe(true); settle(); shot("top_bar_after_swipe")
            if (current() == was) problem("top bar: swiping left did not play the next song")
            if (!has("panel_header")) problem("top bar: swiping left closed Up next / Lyrics")
            swipe(false); settle(); if (current() != was) problem("top bar: swiping right did not go back a song")
        }
        // pulling it down brings the full player back, without touching the queue
        val n = queue().size
        compose.onNodeWithTag("panel_header", useUnmergedTree = true).performTouchInput { down(Offset(width * 0.3f, centerY)); repeat(10) { moveBy(Offset(0f, 24f), delayMillis = 20) }; up() }
        settle()
        if (has("panel_header") || !has("full_player")) problem("top bar: pulling it down did not bring the full player back")
        if (queue().size != n) problem("top bar: pulling it down changed the queue")
        click("extra_lyrics"); Thread.sleep(1200)
    }
    /** The volume the player really has, sampled every 10 ms for [ms]. */
    private fun volumes(ms: Long, act: () -> Unit): List<Float> {
        val out = ArrayList<Float>(); val t0 = System.currentTimeMillis()
        act()
        while (System.currentTimeMillis() - t0 < ms) { out += app.hub.volume; Thread.sleep(10) }
        return out
    }

    private fun sleepLabel() = runCatching { compose.onNodeWithTag("extra_sleep_label", useUnmergedTree = true).fetchSemanticsNode()
        .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text } }.getOrDefault("")

    /** Sleep after 2 songs: a skipped song doesn't count, a finished one does, and the music stops exactly at the end of the last one. */
    private fun checkSleepSongs() {
        val p = vm().player
        fun toEnd() { scenario.onActivity { p.seekTo((p.ui.value.durationMs - 1_500).coerceAtLeast(0)) } }
        if (p.ui.value.queueIds.size < 4) { log("sleep songs: short queue ${p.ui.value.queueIds.size}") }
        scenario.onActivity { p.playAt(0) }; settle()
        click("extra_sleep"); waitTag("sleep_songs_2"); click("sleep_songs_2"); click("sleep_start"); Thread.sleep(1000)
        if (sleepLabel() != "2 songs") problem("Sleep after songs: the button says '${sleepLabel()}' instead of '2 songs'")
        shot("player_sleep_songs")
        p.next(); settle()
        if (sleepLabel() != "2 songs") problem("Sleep after songs: a skipped song was counted ('${sleepLabel()}')")
        val a = current(); toEnd()
        runCatching { compose.waitUntil(9_000) { current() != a } }.onFailure { problem("Sleep after songs: the next song did not start") }
        settle()
        if (sleepLabel() != "Last song") problem("Sleep after songs: the button says '${sleepLabel()}' instead of 'Last song'")
        click("extra_sleep"); waitTag("sleep_status"); shot("sheet_sleep_last_song"); back()
        // Fade out works for songs too: the last seconds of the last song get softer and softer
        val b = current(); val loud = app.hub.volume; scenario.onActivity { p.seekTo((p.ui.value.durationMs - 6_000).coerceAtLeast(0)) }; Thread.sleep(4_300); val soft = app.hub.volume
        log("sleep fade on the last song: $loud -> $soft"); if (soft > 0.75f || loud < 0.95f) problem("Sleep after songs: the last song did not fade out ($loud -> $soft)")
        runCatching { compose.waitUntil(9_000) { !p.ui.value.isPlaying } }.onFailure { problem("Sleep after songs: the music did not stop") }
        settle()
        if (current() != b) problem("Sleep after songs: it went on to the next song before stopping")
        if (p.ui.value.durationMs - p.ui.value.positionMs > 400) problem("Sleep after songs: stopped ${p.ui.value.durationMs - p.ui.value.positionMs} ms before the end")
        if (sleepLabel() != "Sleep") problem("Sleep after songs: the button still says '${sleepLabel()}' after stopping")
        // Play goes on with the next song, and the timer does not stop it again
        scenario.onActivity { p.play() }; Thread.sleep(2500)
        if (current() == b || !p.ui.value.isPlaying) problem("Sleep after songs: Play did not go on with the next song")
        // choosing minutes replaces songs, and the other way round
        click("extra_sleep"); click("sleep_songs_5"); click("sleep_start"); Thread.sleep(800); click("extra_sleep"); waitTag("sleep_update")
        if (runCatching { compose.onNodeWithTag("sleep_update").assertIsNotEnabled() }.isFailure) problem("Sleep: Update is on before anything changed")
        shot("sheet_sleep_running"); checkPills(listOf("sleep_off", "sleep_update"), "Sleep: Turn off and Update")
        click("sleep_15"); click("sleep_update"); Thread.sleep(800)
        if (app.hub.sleepSongs.value != 0 || app.hub.sleepEndsAt.value == 0L) problem("Sleep: minutes did not replace songs")
        // only Fade out changed: the minutes keep counting from where they were
        val ends = app.hub.sleepEndsAt.value; click("extra_sleep"); click("sleep_fade"); click("sleep_update"); Thread.sleep(800)
        if (app.hub.sleepEndsAt.value != ends || app.hub.sleepFade.value) problem("Sleep: switching Fade out restarted the timer or did not stick")
        if (app.prefs.now.sleepFade) problem("Sleep: Fade out is not remembered")
        click("extra_sleep"); click("sleep_fade"); click("sleep_songs_3"); click("sleep_update"); Thread.sleep(800)
        if (app.hub.sleepSongs.value != 3 || app.hub.sleepEndsAt.value != 0L) problem("Sleep: songs did not replace minutes")
        click("extra_sleep"); if (waitTag("sleep_off", 4000)) click("sleep_off") else back()
        Thread.sleep(600)
    }

    /** Wide commas, double spaces and missing capitals in the files never reach the screen, and each singer is listed alone. */
    private fun checkNames() {
        val lib = app.repo.library.value
        fun t(file: String) = song(file)?.title
        if (t("Pehli Nazar Mein.opus") != "Pehli Nazar Mein") problem("names: 'pehli nazar mein' shows as '${t("Pehli Nazar Mein.opus")}'")
        if (t("Chura Liya Hai Tumne.opus") != "Chura Liya Hai Tumne") problem("names: capitals title shows as '${t("Chura Liya Hai Tumne.opus")}'")
        val a = song("Kun Faya Kun.opus")?.artist
        if (a != "A. R. Rahman, Javed Ali") problem("names: wide comma shows as '$a'")
        listOf("Atif Aslam", "Javed Ali", "A. R. Rahman").forEach { n -> if (lib.artists.none { it.name == n }) problem("names: $n is not a separate artist (${lib.artists.map { it.name }})") }
        go(com.sushant.tarang.ui.R0.LIBRARY, "library"); click("libtab_artists"); Thread.sleep(800); shot("artists_tidy")
        click("libtab_songs")
        song("Tum Se Hi.opus")?.let { s ->
            val l = kotlinx.coroutines.runBlocking { app.repo.lyrics.find(s) }
            if (l == null || "inside the song" !in l.source) problem("lyrics inside an OPUS song were not found (${l?.source})")
        }
    }

    private fun tapAllow() {
        repeat(3) { compose.waitForIdle(); Thread.sleep(200) }     // the app shows Android's box only once its screen has moved on
        val d = androidx.test.uiautomator.UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
        val b = d.wait(androidx.test.uiautomator.Until.findObject(androidx.test.uiautomator.By.text(java.util.regex.Pattern.compile("allow", java.util.regex.Pattern.CASE_INSENSITIVE))), 5_000)
        if (b != null) { log("Android asked: tapped Allow"); b.click() } else log("Android did not ask")
        Thread.sleep(500)
    }
    private fun meta(id: Long, key: Int): String? { val r = android.media.MediaMetadataRetriever(); return try {
        r.setDataSource(app, android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)); r.extractMetadata(key) } catch (e: Exception) { "error ${e.message}" } finally { r.release() } }
    private fun coverColour(id: Long): Int? { val r = android.media.MediaMetadataRetriever(); return try {
        r.setDataSource(app, android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id))
        r.embeddedPicture?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }?.let { it.getPixel(it.width / 2, it.height / 2) } } finally { r.release() } }
    private fun print(s: Song): String? { val f = java.io.File(app.cacheDir, "print.song"); app.contentResolver.openInputStream(s.uri)!!.use { i -> f.outputStream().use { i.copyTo(it) } }
        return TagWriter.soundPrint(f).also { f.delete() } }
    private fun isGreen(c: Int?) = c != null && (c shr 8 and 255) > 150 && (c shr 16 and 255) < 110 && (c and 255) < 110

    /** Real edits typed on screen and saved into OPUS, MP3 and M4A files, read back with Android's own reader like another app would. */
    private fun checkSaving() {
        // a plain green picture to use as the new cover
        val pic = app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "green_cover.png"); put(MediaStore.Images.Media.MIME_TYPE, "image/png") })!!
        app.contentResolver.openOutputStream(pic)!!.use { Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(20, 200, 40)) }.compress(Bitmap.CompressFormat.PNG, 100, it) }
        for (file in listOf("Iktara.opus", "Kesariya.mp3", "Agar Tum Saath Ho.m4a")) runCatching {
            val s = song(file) ?: return@runCatching
            val ext = file.substringAfterLast('.'); val before = print(s); val liked = app.repo.isLiked(s.id)
            if (!liked) kotlinx.coroutines.runBlocking { app.repo.toggleLike(s.id) }
            // the song is playing while it is edited
            go(com.sushant.tarang.ui.R0.folder(s.folderPath), "song_list"); click("song_${s.id}"); Thread.sleep(3500)
            if (current() != s.id) { scenario.onActivity { vm().player.tapSong(s, listOf(s), "Folder", "x") }; Thread.sleep(2500) }
            val pos = vm().player.ui.value.positionMs
            go(com.sushant.tarang.ui.R0.edit(s.id), "edit_details"); Thread.sleep(1500)
            if (has("edit_blocked")) problem("$ext: Edit details says it can't be edited")
            val y = runCatching { compose.onNodeWithTag("edit_year").fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.EditableText].text }.getOrNull()
            if (y?.length != 4) problem("$ext: the Year box shows '$y' although the file has a year")
            type("edit_title", "Naya Gaana $ext"); type("edit_artist", "Test Singer, kk"); type("edit_album", "Test Album $ext"); type("edit_year", "1999"); type("edit_genre", "Ghazal")
            runCatching { compose.onNodeWithTag("edit_file_name").performScrollTo() }
            type("edit_file_name", "bad/name"); shot("edit_bad_name_$ext")
            if (runCatching { compose.onNodeWithTag("edit_save").assertIsNotEnabled() }.isFailure) problem("$ext: Save is on with a file name Android can't use")
            type("edit_file_name", "Naya $ext"); shot("edit_filled_$ext")
            click("edit_save"); tapAllow()
            runCatching { compose.waitUntil(15_000) { app.repo.library.value.byId[s.id]?.fileName == "Naya $ext.$ext" } }
            shot("edit_saved_$ext")
            val n = app.repo.library.value.byId[s.id]
            log("saved $ext -> $n")
            if (n == null) { problem("$ext: the song left the library after the edit"); return@runCatching }
            if (n.title != "Naya Gaana $ext" || n.album != "Test Album $ext" || n.year != 1999 || n.genre != "Ghazal") problem("$ext: Tarang shows '${n.title}' '${n.album}' ${n.year} '${n.genre}'")
            if (n.artist != "Test Singer, kk") problem("$ext: a name typed by hand was changed to '${n.artist}'")
            if (n.fileName != "Naya $ext.$ext") problem("$ext: the file is called '${n.fileName}'")
            val R = android.media.MediaMetadataRetriever::class
            val got = listOf(android.media.MediaMetadataRetriever.METADATA_KEY_TITLE, android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST, android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM, android.media.MediaMetadataRetriever.METADATA_KEY_GENRE).map { meta(s.id, it) }
            log("file says $ext $got date=${meta(s.id, android.media.MediaMetadataRetriever.METADATA_KEY_DATE)} year=${meta(s.id, android.media.MediaMetadataRetriever.METADATA_KEY_YEAR)} ${R.simpleName}")
            if (got != listOf("Naya Gaana $ext", "Test Singer, kk", "Test Album $ext", "Ghazal")) problem("$ext: the file itself says $got")
            if (before == null || print(n) != before) problem("$ext: the sound changed (or could not be compared: $before)")
            if (s.id !in app.repo.likedIds.value) problem("$ext: the like was lost with the rename")
            // still playing the same song from about the same place, with the new name in the notification
            Thread.sleep(1500)
            val u = vm().player.ui.value
            log("playing after edit $ext: ${u.isPlaying} pos $pos -> ${u.positionMs}")
            if (u.currentId != s.id || !u.isPlaying || u.positionMs < pos) problem("$ext: playback did not go on after saving (playing=${u.isPlaying}, ${pos}→${u.positionMs}, same=${u.currentId == s.id})")
            val dump = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand("dumpsys media_session").use { android.os.ParcelFileDescriptor.AutoCloseInputStream(it).bufferedReader().readText() }
            if ("Naya Gaana $ext" !in dump) problem("$ext: the lock screen / notification still has the old name")
            if (app.getSharedPreferences("widget", 0).getString("title", "") != "Naya Gaana $ext") problem("$ext: the widget still has the old name")
            // rename and edit together, again and again: Android must never lose the song
            for (k in 1..4) {
                val c = app.repo.library.value.byId[s.id] ?: break
                vm().requestEdit(c, TagEdit("Naya Gaana $ext", c.artist, "Test Album $ext", c.albumArtist, "200$k", c.genre, null, fileName = if (k == 4) "Naya $ext" else "naya $ext $k")); tapAllow()
                runCatching { compose.waitUntil(15_000) { app.repo.library.value.byId[s.id]?.year == 2000 + k } }
                Thread.sleep(2500)
                val row = app.contentResolver.query(s.uri, arrayOf("_display_name"), null, null, null)?.use { q -> if (q.moveToFirst()) q.getString(0) else null }
                log("rename round $k $ext: $row")
                if (row != (if (k == 4) "Naya $ext.$ext" else "naya $ext $k.$ext") || app.repo.library.value.byId[s.id] == null) problem("$ext: round $k of editing and renaming lost the song ($row)")
            }
            // new cover, saved the same way (only the picture picker is left out)
            vm().requestEdit(n, TagEdit(n.title, n.artist, n.album, n.albumArtist, "", n.genre, pic)); tapAllow()
            runCatching { compose.waitUntil(15_000) { isGreen(coverColour(s.id)) } }.onFailure { problem("$ext: the new cover is not in the file (${coverColour(s.id)?.let(Integer::toHexString)})") }
            Thread.sleep(1500)
            val shown = kotlinx.coroutines.runBlocking { app.repo.covers.load(n, 400) }?.let { it.getPixel(it.width / 2, it.height / 2) }
            if (!isGreen(shown)) problem("$ext: Tarang still shows the old cover")
            if (print(n) != before) problem("$ext: the sound changed with the cover")
            if (app.repo.library.value.byId[s.id]?.year != 0) problem("$ext: a cleared year came back")
            go(com.sushant.tarang.ui.R0.HOME, "home"); clickTo("mini_player", "full_player"); Thread.sleep(1500); shot("player_after_edit_$ext"); click("collapse")
            // lyrics into the file
            vm().requestSaveLyricsToFile(n, "[00:01.00]Pehli line\n[00:04.00]Doosri line"); tapAllow()
            runCatching { compose.waitUntil(15_000) { runCatching { TagWriter.readLyrics(app, app.repo.library.value.byId[s.id]!!) }.getOrNull()?.contains("Doosri") == true } }.onFailure { problem("$ext: lyrics are not in the file") }
            if (print(n) != before) problem("$ext: the sound changed with the lyrics")
            // a full rescan (Android's index) must not bring old values back
            Thread.sleep(2500); kotlinx.coroutines.runBlocking { app.repo.scan() }; Thread.sleep(1000)
            val z = app.repo.library.value.byId[s.id]
            if (z?.title != "Naya Gaana $ext" || z.artist != "Test Singer, kk" || z.year != 0 || z.fileName != "Naya $ext.$ext") problem("$ext: after a rescan it shows $z")
            app.contentResolver.query(s.uri, arrayOf("title", "artist", "album", "year", "_display_name", "_size"), null, null, null)?.use { c -> if (c.moveToFirst()) log("index $ext: " + (0..5).joinToString("|") { c.getString(it) ?: "null" }) }
        }.onFailure { problem("saving $file: ${it.javaClass.simpleName} ${it.message?.take(80)}") }
        // a WebM file with an .opus name can't hold details: said before anything is typed
        app.prefs.update { it.copy(foldersCustomized = true, excludedFolders = emptySet()) }
        runCatching { compose.waitUntil(8_000) { app.repo.library.value.songs.any { it.fileName == "Voice Clip.opus" } } }
        song("Voice Clip.opus")?.let { s -> go(com.sushant.tarang.ui.R0.edit(s.id), "edit_details"); if (!waitTag("edit_blocked", 5000, soft = true)) problem("a WebM file shows no 'can't hold details' note")
            if (has("edit_title")) problem("a WebM file still shows the detail fields"); shot("edit_blocked"); back() }
        runCatching { app.contentResolver.delete(pic, null, null) }
    }

    /** The card of a list page shrinks into a pill between Back and ⋮ with the scroll, keeps the name readable, and opens up again. */
    private fun checkPill(where: String) {
        if (!waitTag("song_rows", 5000)) return
        runCatching { compose.onNodeWithTag("song_rows").performScrollToIndex(0) }; settle()
        val name = where.replace(' ', '_'); val dp = app.resources.displayMetrics.density
        val card = bounds("list_card") ?: run { problem("$where: no header card"); return }
        // a finger moving up slowly: the card must follow in small steps, with no jump
        val seen = ArrayList<androidx.compose.ui.geometry.Rect>()
        compose.onNodeWithTag("song_rows").performTouchInput { down(Offset(centerX, height * 0.75f)) }
        repeat(30) { k ->
            compose.onNodeWithTag("song_rows").performTouchInput { moveBy(Offset(0f, -9f * dp), delayMillis = 16) }
            compose.waitForIdle(); (bounds("list_card") ?: bounds("list_pill"))?.let { seen += it }
            if (k == 14) shot("pill_half_$name")
            val at = seen.lastOrNull(); val bk = bounds("back")
            if (at != null && bk != null && at.left < bk.right - 1f && at.top < bk.bottom - 1f) problem("$where: the card slides behind Back at step $k ($at, back $bk)")
        }
        compose.onNodeWithTag("song_rows").performTouchInput { up() }; settle()
        val pill = bounds("list_pill")
        if (pill == null) { log("$where: list too short to scroll (${bounds("list_card")} of $card)"); if (bounds("list_card") != card) problem("$where: the card stopped half way"); return }
        if (seen.zipWithNext().any { (a, b) -> a.height - b.height > 14f * dp || b.height > a.height + 2f }) problem("$where: the card did not shrink evenly (${seen.map { it.height.toInt() }})")
        shot("pill_$name")
        screen()?.let { b ->      // the picture is a circle: its square's corner shows the pill, its middle the picture
            fun px(x: Float, y: Float) = b.getPixel((pill.left + x * dp).toInt(), (pill.top + y * dp).toInt())
            val own = px(22f, 2.5f)
            listOf(7f to 7f, 37f to 7f, 7f to 37f, 37f to 37f).forEach { (x, y) -> if (px(x, y) != own) problem("$where: the picture in the pill is not round (${Integer.toHexString(px(x, y))} at $x,$y, pill ${Integer.toHexString(own)})") }
            if (px(15f, 15f) == own && px(29f, 29f) == own)   // off-centre: a mosaic has a gap through its middle
                problem("$where: no picture in the pill")
        }
        val back = bounds("back"); val menu = bounds("list_menu"); val text = bounds("pill_name"); val act = bounds("play_all") ?: bounds("pill_bars")
        if (kotlin.math.abs(pill.height - 44f * dp) > 2f) problem("$where: the pill is ${pill.height / dp} dp high")
        if (back == null || back.right > pill.left || kotlin.math.abs(back.top - pill.top) > 2f || (menu != null && menu.left < pill.right)) problem("$where: the pill does not sit between Back and the menu ($back $pill $menu)")
        if (text == null || text.width < 10f || text.left < pill.left || (act != null && text.right > act.left)) problem("$where: the name does not fit in the pill ($text in $pill, button $act)")
        if (act != null && (act.right > pill.right || act.top < pill.top || act.bottom > pill.bottom)) problem("$where: the button sticks out of the pill")
        // a tap on the pill goes back to the top and the card opens up again
        compose.onNodeWithTag("list_pill").performTouchInput { click(Offset(width * 0.4f, height / 2f)) }; settle(); Thread.sleep(600)
        val again = bounds("list_card")
        if (again == null || kotlin.math.abs(again.height - card.height) > 2f || kotlin.math.abs(again.top - card.top) > 2f) problem("$where: the card did not come back ($again, was $card)")
    }

    private fun setupGuide() {
        app.prefs.setupDone = false
        scenario = ActivityScenario.launch(MainActivity::class.java)
        waitTag("setup"); Thread.sleep(1200); shot("setup_welcome")
        var guard = 0
        while (has("setup") && guard++ < 8) {
            if (compose.onAllNodes(hasText("notification", substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
                problem("setup guide still has a notifications step")
            if (compose.onAllNodes(hasText("offline", substring = true, ignoreCase = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
                problem("setup guide still has an offline claim line")
            click("setup_next"); Thread.sleep(900)
            if (has("setup")) shot("setup_step_$guard")
        }
        if (has("setup")) problem("setup guide did not finish")
        if (guard - 1 != 4) problem("setup guide should have 5 pages (4 Next taps), had ${guard - 1} taps")
        if (!app.prefs.setupDone) problem("setup guide not remembered")
        runCatching { scenario.close() }
    }

    private fun walk() {
        MediaSeed.run(app)
        app.prefs.update { Settings(themeMode = ThemeMode.LIGHT) }
        // ---- first launch: animation + step-by-step setup guide
        setupGuide()
        app.prefs.setupDone = true
        scenario = ActivityScenario.launch(MainActivity::class.java)

        // ---- Home (nothing played yet, so no mini player)
        waitTag("home")
        runCatching { compose.waitUntil(20_000) { app.repo.library.value.songs.size >= 10 } }.onFailure { problem("library did not load the test songs") }
        if (app.repo.library.value.songs.any { it.folderName == "WhatsApp Audio" }) problem("WhatsApp audio should be hidden by default")
        if (has("tab_stats")) problem("Stats tab should be gone from the dock")
        waitTag("greeting_icon")
        checkGreeting("Home")
        // every time of day keeps the same two-line layout
        listOf(8 to "morning", 14 to "afternoon", 19 to "evening", 23 to "night").forEach { (h, w) ->
            com.sushant.tarang.ui.screens.GreetingClock.hourOverride = h; Thread.sleep(500); compose.waitForIdle()
            checkGreeting("Home ($w)"); shot("home_greeting_$w")
        }
        com.sushant.tarang.ui.screens.GreetingClock.hourOverride = null; compose.waitForIdle()
        if (has("continue_card")) problem("the Continue listening banner should be gone")
        if (!has("open_search") || !has("open_settings")) problem("Home: Search / Settings buttons missing")
        shot("home_fresh")
        // Made for you: Liked songs and Shuffle all carry their icon in a solid contrasting circle over a blurred mosaic
        if (!has("mix_liked_icon") || !has("mix_shuffle_icon")) problem("Home: Liked songs / Shuffle all icons missing on their mosaic")
        val pillHome = bounds("open_search")

        // ---- Folders → folder → play all
        tab("folders", "folders"); shot("folders")
        checkInlineTitle("Folders", "open_search")
        // the Search | … pill sits in exactly the same spot on every tab
        bounds("open_search")?.let { b -> if (pillHome != null && (kotlin.math.abs(b.top - pillHome.top) > 2f || kotlin.math.abs(b.right - pillHome.right) > 60f)) problem("Folders: the Search pill is not where it is on Home (${b.top} vs ${pillHome.top})") }
        // swiping the folder list moves between Name · Songs · Recent
        run {
            val sel = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Selected, true)
            compose.onNodeWithTag("folders", useUnmergedTree = true).performTouchInput { swipeLeft(startX = right * 0.85f, endX = right * 0.15f, durationMillis = 250) }
            settle()
            if (compose.onAllNodes(hasTestTag("chip_Songs") and sel, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Folders: swiping left did not move to Songs")
            else shot("folders_swiped_to_songs")
            compose.onNodeWithTag("folders", useUnmergedTree = true).performTouchInput { swipeRight(startX = right * 0.15f, endX = right * 0.85f, durationMillis = 250) }
            settle()
            if (compose.onAllNodes(hasTestTag("chip_Name") and sel, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Folders: swiping right did not go back to Name")
        }
        if (!has("folders_summary")) problem("Folders: summary line missing")
        // the top stays in place: title and pills don't move while the list scrolls (exactly like Library)
        run {
            val t0 = bounds("page_title")?.top; val p0 = bounds("chip_Name")?.top; val s0 = bounds("folders_summary")?.top
            compose.onNodeWithTag("folders").performTouchInput { down(Offset(centerX, bottom * 0.6f)); repeat(8) { moveBy(Offset(0f, -20f), delayMillis = 16) } }
            shot("folders_scrolled_fixed_top")
            if (bounds("page_title")?.top != t0 || bounds("chip_Name")?.top != p0) problem("Folders: the title or the pills moved while scrolling")
            compose.onNodeWithTag("folders").performTouchInput { up() }; settle()
            log("folders summary $s0")
            compose.onNodeWithTag("folders").performTouchInput { swipeDown() }; settle()
        }
        val folderPills = bounds("chip_Name")
        checkPills(listOf("chip_Name", "chip_Songs", "chip_Recent"), "Folders sort")
        click("chip_Songs"); shot("folders_most_songs"); checkPills(listOf("chip_Name", "chip_Songs", "chip_Recent"), "Folders sort (Songs)")
        click("chip_Recent"); shot("folders_recent"); checkPills(listOf("chip_Name", "chip_Songs", "chip_Recent"), "Folders sort (Recent)")
        click("chip_Name")
        // grid view, remembered
        click("folders_view"); Thread.sleep(600); shot("folders_grid")
        if (!app.prefs.now.foldersGrid) problem("Folders: grid view not remembered")
        click("folders_view"); Thread.sleep(600)
        // long-press menu → pin: the folder moves into the Pinned row and is not listed twice
        compose.onNodeWithTag("folder_Old Hindi", useUnmergedTree = true).performTouchInput { longClick() }
        if (!waitTag("fmenu", 4000)) problem("Folders: long-press menu did not open") else {
            shot("folder_menu")
            listOf("fmenu_play", "fmenu_shuffle", "fmenu_next", "fmenu_queue", "fmenu_pin", "fmenu_playlist", "fmenu_hide").forEach { if (!has(it)) problem("folder menu: $it missing") }
            click("fmenu_pin"); Thread.sleep(800)
            if (!has("pinned_Old Hindi")) problem("Folders: pinned folder not in the Pinned row")
            if (has("folder_Old Hindi")) problem("Folders: pinned folder is listed twice")
            shot("folders_pinned")
            compose.onNodeWithTag("pinned_Old Hindi", useUnmergedTree = true).performTouchInput { longClick() }
            if (waitTag("fmenu_pin", 4000)) click("fmenu_pin"); Thread.sleep(800)
            if (has("pinned_Old Hindi") || !has("folder_Old Hindi")) problem("Folders: unpin did not put the folder back in the list")
        }
        // hide a folder from the menu; it can be switched back on in Settings → Folders to scan
        compose.onNodeWithTag("folder_Download", useUnmergedTree = true).performTouchInput { longClick() }
        if (waitTag("fmenu_hide", 4000)) {
            click("fmenu_hide"); Thread.sleep(1200)
            if (has("folder_Download")) problem("Folders: hidden folder still shown")
            if (!has("snack_action")) problem("Folders: no Undo after hiding a folder") else {
                shot("folder_hidden_undo"); click("snack_action"); Thread.sleep(1200)
                if (!has("folder_Download")) problem("Folders: Undo did not bring the hidden folder back")
                compose.onNodeWithTag("folder_Download", useUnmergedTree = true).performTouchInput { longClick() }
                if (waitTag("fmenu_hide", 4000)) click("fmenu_hide"); Thread.sleep(1200)
            }
            go(com.sushant.tarang.ui.R0.SCAN_FOLDERS, "scan_folders"); click("scanf_Download"); Thread.sleep(800); back()
            tab("folders", "folders"); Thread.sleep(800)
            if (!has("folder_Download")) problem("Folders: switching the folder back on did not bring it back")
        }
        clickTo("folder_Bollywood", "song_list"); Thread.sleep(700); shot("folder_detail")
        // header card: clear gap before the first song, same side edges as the song cards
        run {
            val h = bounds("list_card"); val first = song("Kesariya.mp3")?.let { bounds("song_${it.id}") }
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            if (h == null || first == null) problem("folder page: header or first song missing")
            else {
                val hl = h.left; val hr = h.right; val hb = h.bottom
                val sl = first.left; val sr = first.right; val st = first.top
                val gapDp = (st - hb) / dp
                if (gapDp < 12f) problem("folder page: first song card too close to the header ($gapDp dp)")
                if (kotlin.math.abs(sl - hl) > 2f || kotlin.math.abs(sr - hr) > 2f) problem("folder page: header ($hl..$hr) and song card ($sl..$sr) edges differ")
                if (kotlin.math.abs(hl - 12f * dp) > 2f) problem("folder page: cards are not 12dp from the screen edge (${hl / dp} dp)")
            }
        }
        click("list_menu"); if (!waitTag("fmenu_play", 4000, soft = true) || !has("fmenu_hide") || !has("fmenu_pin")) problem("folder page: ⋮ does not open the full folder menu") else shot("folder_page_menu")
        back(); Thread.sleep(500)
        waitTag("grow_cover", 3000, soft = true)
        click("play_all")
        if (!waitTag("mini_player", 10_000)) return
        Thread.sleep(2500); shot("folder_playing_mini")
        checkMarked("song_rows", "folder")
        checkPill("folder")
        // the folder playing now: ▶ has become the bars, in the same place, and a tap on them does nothing
        back(); settle()
        run {
            val bars = bounds("fbars_Bollywood"); val play = bounds("fplay_Old Hindi")
            if (bars == null || play == null) problem("Folders: the playing folder has no bars in place of its play button")
            else if (kotlin.math.abs(bars.left - play.left) > 1f || kotlin.math.abs(bars.right - play.right) > 1f) problem("Folders: the bars ($bars) are not in line with the play buttons ($play)")
            shot("folder_bars_playing")
            if (bars != null && play != null) screen()?.let { b ->      // the bars sit in the same coloured button as every ▶
                fun edge(r: androidx.compose.ui.geometry.Rect) = b.getPixel((r.left + r.width * 0.08f).toInt(), r.center.y.toInt())
                if (edge(bars) != edge(play)) problem("Folders: the bars' button is ${Integer.toHexString(edge(bars))}, a play button is ${Integer.toHexString(edge(play))}")
            }
            val q = queue(); val c = current(); click("fbars_Bollywood"); settle()
            if (!has("folders") || queue() != q || current() != c || !vm().player.ui.value.isPlaying) problem("Folders: tapping the bars did something")
            scenario.onActivity { vm().player.togglePlay() }; Thread.sleep(1200); shot("folder_bars_paused")
            if (compose.onAllNodes(hasTestTag("dancing_bars_paused") and hasAnyAncestor(hasTestTag("fbars_Bollywood")), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Folders: the bars don't stand still while paused")
            scenario.onActivity { vm().player.togglePlay() }; Thread.sleep(800)
            click("folders_view"); Thread.sleep(700); shot("folders_grid_bars"); if (!has("fbars_Bollywood")) problem("Folders grid: no bars on the playing folder"); click("folders_view"); Thread.sleep(500)
        }
        clickTo("folder_Bollywood", "song_list"); settle()
        song("Kesariya.mp3")?.let { s -> click("more_${s.id}"); waitTag("sheet"); shot("song_menu"); back() }

        val miniParts = playerParts("mini_player")
        // ---- full player
        clickTo("mini_player", "full_player"); Thread.sleep(1200); shot("player_full")
        if (!has("now_playing")) problem("top bar should say Now playing")
        if (!has("cover_carousel")) problem("cover carousel missing in the full player")
        fun playing() = compose.onAllNodesWithContentDescription("Pause", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
        val wasPlaying = playing()
        click("player_menu"); if (!waitTag("menu_speed", 4000)) problem("⋮ did not open the menu with Speed"); shot("player_menu")
        if (!has("menu_sound") || !has("menu_info") || !has("menu_edit")) problem("⋮ menu is missing Sound / Info / Edit details")
        if (has("menu_end_queue")) problem("the player ⋮ menu still has 'End the queue' (Clear queue lives in Up next)")
        back(); Thread.sleep(500)
        if (wasPlaying && !playing()) problem("⋮ paused the music")
        if (has("panel_header")) problem("ghost bar visible while Up next / Lyrics is closed")
        if (waitTag("peek_line", 4000)) shot("player_strip_up_next")
        waitTag("player_toolbar"); if (!has("extra_lyrics")) problem("Lyrics button missing in the toolbar")

        // ---- ⏮ ⏯ ⏭: Expressive cookies; Play is a 9-sided cookie while playing and a circle when paused; pressing squishes
        if (!playing()) { click("btn_play"); settle() }
        if (!has("btn_play_cookie")) problem("Play/Pause is not a cookie while playing")
        if (!has("btn_prev_cookie") || !has("btn_next_cookie")) problem("Previous / Next are not cookies")
        val bp = bounds("btn_play"); val bn = bounds("btn_next"); val bq = bounds("btn_prev")
        if (bp == null || bn == null || bq == null) problem("player buttons missing") else {
            if (kotlin.math.abs(bp.width - bp.height) > 2f) problem("Play cookie is not square")
            if (bn.width >= bp.width || bq.width >= bp.width) problem("Previous / Next should be smaller than Play")
            val sh = bounds("shuffle"); val rp = bounds("repeat")
            if (sh != null && sh.right > bq.left) problem("Shuffle overlaps Previous")
            if (rp != null && bn.right > rp.left) problem("Next overlaps Repeat")
        }
        val cover0 = bounds("player_cover")?.width ?: 0f
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("btn_next", useUnmergedTree = true).performTouchInput { down(center) }
        compose.mainClock.advanceTimeBy(400)
        val squished = bounds("btn_next")?.width ?: 0f
        shot("buttons_pressing_next")
        compose.onNodeWithTag("btn_next", useUnmergedTree = true).performTouchInput { cancel() }
        compose.mainClock.autoAdvance = true
        if (bn != null && !(squished < bn.width * 0.95f)) problem("pressing Next did not squish it (${bn.width} → $squished)")
        settle()
        // the background drifts while playing and stands still when paused. The test phones run with animations off
        // (= "Remove animations", where it rightly stays still), so they are switched on for this check. The test tool
        // drives the app's frame clock, so time is moved forward with it (real waiting would freeze the frames).
        run {
            val auto = InstrumentationRegistry.getInstrumentation().uiAutomation
            fun edge(): androidx.compose.ui.graphics.Color? = runCatching {
                val img = compose.onAllNodesWithTag("full_player", useUnmergedTree = true).onFirst().captureToImage().toPixelMap()
                img[(img.width * 0.03f).toInt(), (img.height * 0.45f).toInt()]
            }.getOrNull()
            fun far(a: androidx.compose.ui.graphics.Color?, b: androidx.compose.ui.graphics.Color?) =
                a != null && b != null && maxOf(kotlin.math.abs(a.red - b.red), kotlin.math.abs(a.green - b.green), kotlin.math.abs(a.blue - b.blue)) > 0.004f
            if (!vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(1200) }
            auto.executeShellCommand("settings put global animator_duration_scale 1.0").close(); Thread.sleep(1500)
            compose.mainClock.autoAdvance = false
            compose.mainClock.advanceTimeBy(500)
            val c1 = edge(); compose.mainClock.advanceTimeBy(4000); val c2 = edge()
            scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(800); compose.mainClock.advanceTimeBy(1500)
            val c3 = edge(); compose.mainClock.advanceTimeBy(3000); val c4 = edge()
            compose.mainClock.autoAdvance = true
            auto.executeShellCommand("settings put global animator_duration_scale 0").close(); Thread.sleep(1200)
            if (!far(c1, c2)) problem("the full player's background did not move while playing ($c1 → $c2)")
            if (far(c3, c4)) problem("the full player's background kept moving while paused ($c3 → $c4)")
            scenario.onActivity { it.vm.player.togglePlay() }; settle()
            shot("player_moving_background")
        }
        // pause: the cookie becomes a circle and the cover breathes in to 88%
        click("btn_play"); settle(); Thread.sleep(800)
        if (has("btn_play_cookie")) problem("Play/Pause did not become a circle when paused")
        val cover1 = bounds("player_cover")?.width ?: 0f
        shot("player_paused_breath")
        if (cover0 > 0f && !(cover1 < cover0 * 0.93f && cover1 > cover0 * 0.83f)) problem("cover did not shrink to about 88% when paused ($cover0 → $cover1)")
        click("btn_play"); settle(); Thread.sleep(800)
        val cover2 = bounds("player_cover")?.width ?: 0f
        if (cover0 > 0f && kotlin.math.abs(cover2 - cover0) > cover0 * 0.02f) problem("cover did not grow back when playing ($cover1 → $cover2)")
        if (!has("btn_play_cookie")) problem("Play/Pause did not turn back into a cookie")
        run {
            // shuffle and repeat show no message (the buttons themselves show the state)
            click("shuffle"); Thread.sleep(600)
            if (compose.onAllNodes(hasText("Shuffle on") or hasText("Shuffle off"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
                problem("shuffle still shows a message")
            click("shuffle"); Thread.sleep(400)
            // full-player messages show at the top, under "Now playing": never over the cover's controls, the seek bar,
            // Sleep · Lyrics · Playlist or the Up next strip, whatever their length
            vm().snack.tryEmit("A long test message that wraps onto two lines · it must not cover any of the player's controls")
            // an earlier message may still be showing; this one comes right after it
            runCatching { compose.waitUntil(10_000) { compose.onAllNodes(hasText("A long test message", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() } }
            Thread.sleep(500)
            val msg = compose.onAllNodes(hasText("A long test message", substring = true), useUnmergedTree = true)
                .fetchSemanticsNodes().map { it.boundsInRoot }.filter { it.height > 0f }.maxByOrNull { it.bottom }
            shot("player_message_position")
            if (msg == null) problem("full-player message not shown")
            else {
                listOf("extra_sleep", "peek_line", "seek", "btn_play", "shuffle", "repeat", "like", "collapse", "player_menu").forEach { t ->
                    val b = bounds(t)
                    if (b != null && msg.top < b.bottom - 1f && msg.bottom > b.top + 1f && msg.left < b.right && msg.right > b.left) problem("a message covers $t in the full player")
                }
            }
            Thread.sleep(4500)
        }
        if (!playing()) { click("btn_play"); settle() }

        // ---- pausing fades out, resuming rises; the switch turns it off; a pause Android makes itself stays instant
        run {
            if (!vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(1500) }
            scenario.onActivity { it.vm.player.seekTo(5000) }; Thread.sleep(1500)
            val toggle: () -> Unit = { scenario.onActivity { it.vm.player.togglePlay() } }
            val down = volumes(700, toggle)
            Thread.sleep(500)
            if (vm().player.ui.value.isPlaying) problem("fade: pause did not pause")
            val up = volumes(1100, toggle)
            log("fade down=${down.distinct().size}/${down.minOrNull()} up=${up.distinct().size}/${up.minOrNull()}..${up.lastOrNull()}")
            if (down.distinct().size < 6 || (down.minOrNull() ?: 1f) > 0.15f) problem("fade: pausing did not fade the sound out (${down.distinct()})")
            if (up.distinct().size < 8 || (up.minOrNull() ?: 1f) > 0.15f || up.last() < 0.99f) problem("fade: resuming did not rise to full volume (${up.distinct()})")
            if (!vm().player.ui.value.isPlaying) problem("fade: resume did not play")
            // pause then play again straight away: it carries on
            scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(120); scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(1200)
            if (!vm().player.ui.value.isPlaying || app.hub.volume < 0.99f) problem("fade: a quick pause and play got stuck (playing=${vm().player.ui.value.isPlaying} volume=${app.hub.volume})")
            app.prefs.update { it.copy(fadePause = false) }
            val off = volumes(600, toggle) + volumes(800, toggle)
            if (off.any { it < 0.99f }) problem("fade: the volume still changed with the switch off (${off.distinct()})")
            app.prefs.update { it.copy(fadePause = true) }; Thread.sleep(600)
        }
        // ---- pressing ⏮ ⏯ ⏭ shows no shade around the shapes, playing and paused
        run {
            app.prefs.update { it.copy(bgMotion = 0) }
            if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; settle() }
            listOf("btn_prev", "btn_play", "btn_next", "like", "collapse", "extra_sleep", "peek_line").forEach { checkPress(it, "full player") }
            app.prefs.update { it.copy(bgMotion = 2) }
            scenario.onActivity { it.vm.player.togglePlay() }; settle()
        }

        // ---- cover carousel: every swipe changes the song exactly once
        val t0 = title(); val c0 = current()
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeLeft(durationMillis = 220) }
        settle(); val t1 = title(); shot("carousel_after_swipe_left")
        if (t1 == t0) problem("swipe left did not change the song ($t0)")
        val i1 = queue().indexOf(current())
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeRight(durationMillis = 220) }
        settle()
        if (current() != c0) problem("swipe right did not go back to the previous song")
        // slow drag let go halfway: snaps back, song stays
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput {
            down(center); repeat(6) { moveBy(Offset(-12f, 0f), delayMillis = 30) }; Thread.sleep(200); up()
        }
        settle(); if (current() != c0) problem("a tiny sideways drag changed the song")
        // mid-swipe picture (old cover squeezed out, new one opening)
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { down(center); repeat(10) { moveBy(Offset(-24f, 0f), delayMillis = 16) } }
        shot("carousel_mid_swipe")
        compose.onAllNodesWithTag("cover_carousel", useUnmergedTree = true).onFirst().performTouchInput { repeat(10) { moveBy(Offset(-24f, 0f), delayMillis = 16) }; up() }
        settle()
        val i2 = queue().indexOf(current())
        if (i2 != i1) problem("a long slow swipe should move exactly one song (from ${i1 - 1} to $i2)")
        // two quick swipes = two songs
        repeat(2) { compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeLeft(durationMillis = 140) }; Thread.sleep(700) }
        settle()
        val i3 = queue().indexOf(current())
        if (i3 != i2 + 2) problem("two quick swipes should move two songs ($i2 → $i3)")
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeRight(durationMillis = 160) }; settle()
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeRight(durationMillis = 160) }; settle()
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeRight(durationMillis = 160) }; settle()

        settle(); coverOk("after carousel swipes")
        // ---- cover always follows the playing song (1.5.1)
        run {
            // quick Next taps: no bounce back, exactly +3, cover in place
            val q0 = queue().indexOf(current())
            repeat(3) { click("btn_next"); Thread.sleep(120) }
            settle(); Thread.sleep(600)
            val q1 = queue().indexOf(current())
            if (q0 >= 0 && q1 != (q0 + 3).coerceAtMost(queue().lastIndex)) problem("three quick Next taps went from $q0 to $q1 (a cover move changed the song)")
            coverOk("after quick Next taps"); shot("cover_after_quick_next")
            // songs change while nobody looks (like from the notification): jumps straight to the right cover
            scenario.onActivity { it.vm.player.next(); it.vm.player.next() }
            settle(); Thread.sleep(600); coverOk("after songs changed from outside")
            // half a swipe, then the song changes from outside before the finger lifts: the cover ends on the playing song
            compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { down(center); repeat(5) { moveBy(Offset(-20f, 0f), delayMillis = 16) } }
            scenario.onActivity { it.vm.player.previous() }
            Thread.sleep(300)
            compose.onAllNodesWithTag("cover_carousel", useUnmergedTree = true).onFirst().performTouchInput { up() }
            settle(); Thread.sleep(800); coverOk("after a swipe crossed a song change"); shot("cover_after_crossed_swipe")
            // pull the player down in the middle of a swipe: nothing changes, and it comes back in place
            val before = current()
            // (the swipe is let go and, while the row is still moving, the player is closed)
            compose.mainClock.autoAdvance = false
            compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { down(center); repeat(5) { moveBy(Offset(-30f, 0f), delayMillis = 16) }; up() }
            compose.mainClock.advanceTimeBy(48)
            scenario.onActivity { it.vm.let { _ -> } }
            compose.onNodeWithTag("collapse", useUnmergedTree = true).performClick()
            compose.mainClock.autoAdvance = true
            settle()
            if (current() != before) problem("pulling the player down mid-swipe changed the song")
            clickTo("mini_player", "full_player"); settle(); Thread.sleep(500); coverOk("reopened after an interrupted swipe")
            // leave the app while songs change, then come back: the first frames already show the playing song
            // (Home key, two songs change, then the app is brought back from Recents like a user would)
            val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
            ua.executeShellCommand("input keyevent KEYCODE_HOME").close(); Thread.sleep(2000)
            scenario.onActivity { it.vm.player.next() }; Thread.sleep(1500)
            scenario.onActivity { it.vm.player.next() }; Thread.sleep(1500)
            compose.mainClock.autoAdvance = false
            ua.executeShellCommand("am start -a android.intent.action.MAIN -c android.intent.category.LAUNCHER -f 0x10200000 -n com.sushant.tarang/.MainActivity").close()
            var waited = 0
            while (waited < 5000) {
                var resumed = false
                scenario.onActivity { resumed = it.lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) }
                if (resumed) break
                Thread.sleep(100); waited += 100
            }
            repeat(3) { compose.mainClock.advanceTimeByFrame(); coverOk("frame after coming back from Recents") }
            compose.mainClock.autoAdvance = true
            settle(); coverOk("after coming back from Recents"); shot("cover_after_recents")
            // open the player straight from the notification (app closed): right cover from the first frame
            click("collapse"); settle()
            val open = android.content.Intent(InstrumentationRegistry.getInstrumentation().targetContext, MainActivity::class.java)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(MainActivity.EXTRA_OPEN_PLAYER, true)
            runCatching { scenario.close() }
            scenario = ActivityScenario.launch(open); waitTag("full_player", 8000); Thread.sleep(400)
            shot("cover_opened_from_notification"); coverOk("opened from the notification")
            Thread.sleep(1500); coverOk("opened from the notification, settled")
            // One peek: the playing cover is a full centred square, the next one a slice at the right edge
            app.prefs.update { it.copy(carouselPeek = true) }; Thread.sleep(800)
            if (coverOk("One peek")) {
                val cur = queue().indexOf(current())
                val c = bounds("player_cover"); val nx = bounds("cover_${cur + 1}"); val sheet = bounds("full_player")
                if (cur + 1 < queue().size && (nx == null || c == null || sheet == null || nx.left < c.right || nx.left > sheet.right)) problem("One peek: next cover not peeking at the right edge")
                shot("cover_one_peek")
                compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput { swipeLeft(durationMillis = 220) }
                settle(); coverOk("One peek after a swipe")
            }
            app.prefs.update { it.copy(carouselPeek = false) }; Thread.sleep(500)
            // back to the start of the queue so the rest of the walk has songs ahead
            scenario.onActivity { it.vm.player.playAt(1) }; settle()
            if (!playing()) { click("btn_play"); settle() }
        }

        // ---- swipe down to the mini player: slow, in steps (screenshots at 25/50/75 %), fast, short, from different spots
        pullDownInSteps("player_cover", "pull_down_cover")
        if (!isMini()) { problem("slow pull down from the cover did not reach the mini player"); click("mini_player") } else shot("after_pull_down")
        clickTo("mini_player", "full_player"); settle()
        compose.onAllNodesWithTag("player_title", useUnmergedTree = true).onFirst().performTouchInput { swipeDown(startY = centerY, endY = centerY + 1400f, durationMillis = 120) }
        settle(); if (!isMini()) { problem("fast flick down from the title did not close the player"); click("collapse") }
        clickTo("mini_player", "full_player"); settle()
        compose.onAllNodesWithTag("now_playing", useUnmergedTree = true).onFirst().performTouchInput {
            down(center); repeat(10) { moveBy(Offset(0f, 14f), delayMillis = 40) }; up()
        }
        settle(); if (!isMini()) { problem("short slow pull down from the top bar stopped halfway"); click("collapse") }
        clickTo("mini_player", "full_player"); settle()
        // let go halfway: finishes in the drag direction (down)
        val sheetH = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.heightPixels.toFloat()
        compose.onAllNodesWithTag("player_cover", useUnmergedTree = true).onFirst().performTouchInput {
            down(center); repeat(20) { moveBy(Offset(0f, sheetH * 0.4f / 20f), delayMillis = 16) }; Thread.sleep(400); up()
        }
        settle(); if (!isMini()) problem("letting go halfway did not finish closing")
        // ---- mini player: sideways swipe stays inside the capsule; short pull up opens fully; fast flick up too
        val m0 = title()
        compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput {
            down(Offset(width * 0.3f, centerY)); repeat(6) { moveBy(Offset(-30f, 0f), delayMillis = 30) }
        }
        Thread.sleep(150); shot("mini_swipe_in_progress")
        compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { repeat(6) { moveBy(Offset(-40f, 0f), delayMillis = 20) }; up() }
        settle()
        if (title() == m0) problem("swipe on the mini player did not change the song")
        compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput {
            down(center); repeat(10) { moveBy(Offset(0f, -14f), delayMillis = 40) }; up()
        }
        settle(); if (!isFull()) problem("short pull up on the mini player stopped halfway")
        click("collapse"); settle()
        compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { swipeUp(startY = centerY, endY = centerY - 900f, durationMillis = 120) }
        settle(); if (!isFull()) problem("fast flick up on the mini player did not open it")
        // pulling the bottom strip down also closes it
        compose.onNodeWithTag("peek_line", useUnmergedTree = true).performTouchInput { swipeDown(startY = centerY, endY = centerY + 900f, durationMillis = 300) }
        if (!waitTag("mini_player", 5000, soft = true)) problem("swipe down on the bottom strip did not close the player")
        clickTo("mini_player", "full_player"); settle()

        // ---- shuffle and repeat
        val before = queue(); val cur = current()
        click("shuffle"); Thread.sleep(1500)
        val shuffled = queue()
        if (!vm().player.ui.value.shuffle) problem("shuffle did not turn on")
        if (current() != cur) problem("shuffle changed the song playing now")
        if (shuffled.firstOrNull() != cur) problem("after shuffle the current song should be first in Up next")
        if (shuffled.sorted() != before.sorted()) problem("shuffle lost or added songs")
        shot("player_shuffle_on")
        click("peek_line"); waitTag("queue_list"); Thread.sleep(600); shot("up_next_shuffled"); back(); settle()
        click("shuffle"); Thread.sleep(1500)
        if (vm().player.ui.value.shuffle) problem("shuffle did not turn off")
        if (queue() != before) problem("turning shuffle off did not bring back the original order")
        if (current() != cur) problem("shuffle off changed the song playing now")
        click("repeat"); Thread.sleep(600)
        if (vm().player.ui.value.repeat != androidx.media3.common.Player.REPEAT_MODE_ALL) problem("repeat did not turn to Repeat all")
        click("repeat"); Thread.sleep(600)
        if (vm().player.ui.value.repeat != androidx.media3.common.Player.REPEAT_MODE_ONE) problem("repeat did not turn to Repeat this song")
        shot("player_repeat_one")
        click("repeat"); Thread.sleep(600)
        if (vm().player.ui.value.repeat != androidx.media3.common.Player.REPEAT_MODE_OFF) problem("repeat did not turn off")

        // ---- Up next (one queue) and its tools
        click("btn_next"); Thread.sleep(1200); shot("player_next_song")
        val closedTop = bounds("panel")?.top
        click("peek_line"); waitTag("queue_list"); Thread.sleep(700); shot("player_up_next")
        if (compose.onAllNodesWithContentDescription("Remove", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
            problem("a remove (trash) icon is drawn behind Up next rows")
        if (!has("queue_menu")) problem("Up next ⋮ button missing")
        if (has("queue_locate")) problem("Locate shows although the playing song is in view")
        run {
            val m = bounds("queue_menu"); val r0 = bounds("queue_row_0") ?: bounds("queue_list")
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            if (m != null && r0 != null && (r0.top - m.bottom) / dp < 6f) problem("no gap between the Up next buttons and the first song (${(r0.top - m.bottom) / dp} dp)")
            if (m != null && kotlin.math.abs(m.width - m.height) > 2f) problem("⋮ alone should be a circle (${m.width} x ${m.height})")
            // scroll the playing song out of view: Locate slides in; tap it: back to the song, Locate hides
            // (the test queue fits on one screen, so songs are added for this check and removed afterwards)
            val n0 = queue().size
            scenario.onActivity { it.vm.player.addToQueue(app.repo.library.value.songs + app.repo.library.value.songs) }
            Thread.sleep(1200)
            val q = queue().size
            runCatching { compose.onNodeWithTag("queue_list", useUnmergedTree = true).performScrollToIndex(if (queue().indexOf(current()) < q / 2) q - 1 else 0) }
            Thread.sleep(700)
            if (!has("queue_locate")) problem("Locate did not appear when the playing song left the screen") else {
                shot("up_next_locate_shown")
                val l = bounds("queue_locate"); val m2 = bounds("queue_menu")
                if (l != null && m2 != null && (m2.left - l.right) / dp > 4f) problem("Locate and ⋮ are not a connected pair")
                click("queue_locate"); Thread.sleep(900)
                if (has("queue_locate")) problem("Locate did not hide after jumping to the playing song")
            }
            // the song changes while Up next is open: Locate must follow the NEW playing song (it used to watch the old one)
            run {
                val orig = queue().indexOf(current())
                if (has("queue_locate")) problem("Locate shows before the song change although the playing song is in view")
                val far = if (orig < q / 2) q - 1 else 0
                scenario.onActivity { it.vm.player.playAt(far) }; Thread.sleep(1500)
                if (!has("queue_locate")) problem("Locate did not appear when the song changed to one off screen (it watched the old song)")
                else shot("up_next_locate_after_song_change")
                scenario.onActivity { it.vm.player.playAt(orig) }; Thread.sleep(1200)
            }
            val total = queue().size
            scenario.onActivity { a -> for (k in total - 1 downTo n0) a.vm.player.removeAt(k) }
            Thread.sleep(1000)
            if (queue().size != n0) problem("could not restore the queue after the Locate check (${queue().size} vs $n0)")
        }
        val openTop = bounds("panel")?.top
        back(); settle()
        if (closedTop != null && openTop != null) {
            // short slow pull up, let go: it must open fully
            compose.onNodeWithTag("peek_line", useUnmergedTree = true).performTouchInput {
                down(center); repeat(10) { moveBy(Offset(0f, -14f), delayMillis = 40) }; Thread.sleep(300); up()
            }
            settle(); shot("panel_after_short_pull_up")
            val t1 = bounds("panel")?.top ?: closedTop
            if (kotlin.math.abs(t1 - openTop) > 8f) problem("Up next stopped halfway after a short pull up ($t1 vs $openTop)")
            // drag about half way up slowly and hold before letting go: still opens fully
            back(); settle()
            val half = (closedTop - openTop) * 0.45f
            compose.onNodeWithTag("peek_line", useUnmergedTree = true).performTouchInput {
                down(center); repeat(20) { moveBy(Offset(0f, -half / 20f), delayMillis = 30) }
            }
            Thread.sleep(150); compose.waitForIdle(); shot("panel_half_way")
            // the strip fades out as the page rises, so the finger is lifted through the page itself (same gesture)
            compose.onNodeWithTag("panel", useUnmergedTree = true).performTouchInput { advanceEventTime(400); up() }
            settle()
            val t2 = bounds("panel")?.top ?: closedTop
            if (kotlin.math.abs(t2 - openTop) > 8f) problem("Up next stopped halfway after a slow half pull ($t2 vs $openTop)")
            // short pull down on the open page: closes fully
            compose.onNodeWithTag("panel", useUnmergedTree = true).performTouchInput {
                down(Offset(centerX, 30f)); repeat(10) { moveBy(Offset(0f, 14f), delayMillis = 40) }; Thread.sleep(300); up()
            }
            settle(); shot("panel_after_short_pull_down")
            val t3 = bounds("panel")?.top ?: openTop
            if (kotlin.math.abs(t3 - closedTop) > 8f) problem("Up next stopped halfway after a short pull down ($t3 vs $closedTop)")
            if (kotlin.math.abs(t3 - closedTop) > 8f) back()
            settle()
            click("peek_line"); waitTag("queue_list"); Thread.sleep(500)
        }
        if (has("queue_2")) problem("old Queue 2 still shown")
        click("queue_menu"); waitTag("queue_save"); shot("queue_menu"); back()
        back(); settle()
        // ---- Lyrics (button) — a song without lyrics shows the add page
        click("extra_lyrics"); Thread.sleep(1500); shot("player_lyrics")
        if (!has("lyrics") && !has("lyrics_empty")) problem("Lyrics button did not open lyrics")
        checkTopBar(miniParts)
        // the top bar shows the song's progress, like the mini player
        run {
            val bar = bounds("panel_header"); val fill = bounds("bar_fill")
            val prog = vm().player.ui.value.progress
            if (bar == null || fill == null) problem("top bar progress fill missing")
            else if (prog > 0.05f && kotlin.math.abs(fill.width / bar.width - prog) > 0.08f) problem("top bar progress fill (${fill.width / bar.width}) does not match the song ($prog)")
        }
        back(); settle()
        // Sleep · Lyrics · Playlist: one connected group, equal heights, no gaps bigger than the joint
        run {
            val a = bounds("extra_sleep"); val b = bounds("extra_lyrics"); val c = bounds("extra_playlist")
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            if (a == null || b == null || c == null) problem("player toolbar parts missing")
            else {
                if (kotlin.math.abs(a.height - b.height) > 1f || kotlin.math.abs(b.height - c.height) > 1f) problem("toolbar pills have different heights")
                if ((b.left - a.right) / dp > 4f || (c.left - b.right) / dp > 4f) problem("toolbar pills are not connected")
            }
        }
        click("extra_sleep"); waitTag("sleep_30"); shot("sheet_sleep")
        // nothing chosen: Fade out and Start timer are grey; choosing lights them up but starts nothing
        fun off(t: String) = runCatching { compose.onNodeWithTag(t).assertIsNotEnabled() }.isSuccess
        if (!off("sleep_fade") || !off("sleep_start") || has("sleep_off")) problem("Sleep: Fade out / Start timer should be grey with nothing chosen")
        run { val a = bounds("sleep_90"); val b = bounds("sleep_songs_10"); val f = bounds("sleep_fade"); val g = bounds("sleep_start")
            if (a == null || b == null || f == null || g == null || !(a.bottom < b.top && b.bottom < f.top && f.bottom < g.top)) problem("Sleep: order should be time, songs, Fade out, button") }
        click("sleep_songs_3"); if (off("sleep_fade") || off("sleep_start")) problem("Sleep: choosing did not light up Fade out and Start timer")
        shot("sheet_sleep_chosen")
        if (app.hub.sleepSongs.value != 0) problem("Sleep: the timer started before Start timer was tapped")
        back(); Thread.sleep(500); if (app.hub.sleepSongs.value != 0 || app.hub.sleepEndsAt.value != 0L) problem("Sleep: leaving without Start timer still set one")
        click("extra_sleep"); waitTag("sleep_30")
        checkPills(listOf("sleep_15", "sleep_30", "sleep_45"), "Sleep timer first row")
        checkPills(listOf("sleep_60", "sleep_90"), "Sleep timer second row")
        checkPills(listOf("sleep_songs_1", "sleep_songs_2", "sleep_songs_3"), "Sleep after songs first row")
        checkPills(listOf("sleep_songs_5", "sleep_songs_10"), "Sleep after songs second row")
        click("sleep_30"); click("sleep_start"); Thread.sleep(1500)
        run {
            val label = runCatching { compose.onNodeWithTag("extra_sleep_label", useUnmergedTree = true).fetchSemanticsNode()
                .config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text } }.getOrDefault("")
            if (!label.contains("min")) problem("Sleep pill does not count down while the timer runs ('$label')")
            shot("player_sleep_countdown")
        }
        click("extra_sleep"); if (waitTag("sleep_off", 4000)) click("sleep_off") else back()
        Thread.sleep(800)
        checkSleepSongs()
        click("player_menu"); click("menu_speed"); waitTag("speed_slider"); shot("sheet_speed")
        checkPills(listOf("speed_0.75", "speed_1.0", "speed_1.25", "speed_1.5"), "Speed quick choices")
        back()
        click("player_menu"); click("menu_sound"); waitTag("sound"); shot("sheet_sound"); click("eq_switch"); click("preset_Bollywood"); shot("sheet_sound_eq_on")
        checkPills(listOf("preset_Flat", "preset_Bass", "preset_Vocal"), "Sound presets")
        back()
        click("player_menu"); click("menu_info"); waitTag("info"); shot("sheet_info")
        if (compose.onAllNodes(hasText("Close"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("Info sheet still has a stray Close button")
        back()
        click("extra_playlist"); waitTag("new_playlist"); shot("sheet_add_to_playlist"); back()
        click("like"); Thread.sleep(500); shot("player_liked")
        click("collapse"); waitTag("mini_player"); Thread.sleep(600)

        // ---- song with lyrics inside the file: live line + lyrics page
        song("Tum Se Hi.opus")?.let { s ->
            go(com.sushant.tarang.ui.R0.folder(s.folderPath), "song_list")
            click("song_${s.id}"); Thread.sleep(1500)
            if (waitTag("mini_player", 4000, soft = true)) shot("queue_replaced_undo")
            clickTo("mini_player", "full_player"); Thread.sleep(2500); shot("player_live_lyric")
            click("extra_lyrics"); Thread.sleep(2000); shot("player_lyrics_embedded"); back(); click("collapse"); waitTag("mini_player")
        }

        // ---- song with a synced .lrc next to it: the live line follows the music
        song("Raataan Lambiyan.opus")?.let { s ->
            // Android 13+ hides .lrc text files from apps unless a lyrics folder is picked, so add it the way a user does (Add .lrc file)
            val lrc = InstrumentationRegistry.getInstrumentation().context.assets.open("media/Bollywood/Raataan Lambiyan.lrc").bufferedReader().readText()
            vm().saveLyrics(s.id, lrc, ".lrc file")
            Thread.sleep(800)
            go(com.sushant.tarang.ui.R0.folder(s.folderPath), "song_list")
            click("song_${s.id}"); Thread.sleep(1200)
            clickTo("mini_player", "full_player")
            if (!waitTag("live_lyric", 8000, soft = true)) problem("live lyric line missing for a song with a synced .lrc file")
            Thread.sleep(2500); shot("player_live_lyric_synced")
            click("collapse"); waitTag("mini_player")
        }

        // ---- Library + floating selection toolbar
        tab("library", "library"); waitTag("songs_list"); shot("library_songs")
        checkInlineTitle("Library", "open_search")
        run { val a = folderPills; val b = bounds("libtab_songs")
            if (a == null || b == null || kotlin.math.abs(a.top - b.top) > 0.6f || kotlin.math.abs(a.bottom - b.bottom) > 0.6f) problem("Folders' pills ($a) are not at the same height as Library's ($b)") }
        run { val l = bounds("tab_library"); val f = bounds("tab_folders"); if (l == null || f == null || l.left > f.left) problem("bottom bar order should be Home · Library · Folders") }
        if (!has("sort")) problem("Library: Sort button missing")
        checkMarked("songs_list", "library")
        // the playing song is marked on its album and artist pages too
        val curSong = app.repo.library.value.byId[current()]
        curSong?.let { cs ->
            app.repo.library.value.albums.firstOrNull { a -> a.songs.any { it.id == cs.id } }?.let { a ->
                go(com.sushant.tarang.ui.R0.album(a.id), "song_list"); Thread.sleep(800); checkMarked("song_rows", "album"); back() }
            app.repo.library.value.artists.firstOrNull { a -> a.songs.any { it.id == cs.id } }?.let { a ->
                go(com.sushant.tarang.ui.R0.artist(a.name), "song_list"); Thread.sleep(800); checkMarked("song_rows", "artist"); back() }
            tab("library", "library")
        }
        bounds("open_search")?.let { b -> if (pillHome != null && kotlin.math.abs(b.top - pillHome.top) > 2f) problem("Library: the Search pill is not where it is on Home") }
        click("sort"); if (!waitTag("sort_sheet", 3000, soft = true)) problem("Library: Sort did not open the sort sheet") else {
            shot("library_sort_sheet")
            click("sort_sheet_Newest"); Thread.sleep(800)
            if (app.prefs.now.defaultSort != com.sushant.tarang.data.SongSort.DATE_ADDED) problem("Library: the chosen sort is not remembered")
            click("sort"); if (waitTag("sort_sheet_Name", 3000, soft = true)) click("sort_sheet_Name"); Thread.sleep(800)
        }
        val pillsBefore = bounds("libtab_songs")?.top
        click("select"); waitTag("selection_toolbar"); shot("library_select"); if (bounds("libtab_songs")?.top != pillsBefore) problem("Library: the pills moved when selecting")
        click("select_all"); Thread.sleep(400); shot("library_select_all")
        if (!has("selected_count_${app.repo.library.value.songs.size}") && compose.onAllNodesWithText("${app.repo.library.value.songs.size} selected", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Select all did not select every song")
        // everything is picked: the button turns into Deselect all, which keeps the mode open with nothing picked
        if (has("select_all") || !has("deselect_all")) problem("Library: Select all did not turn into Deselect all") else {
            click("deselect_all"); Thread.sleep(400); shot("library_deselect_all")
            if (!has("selection_toolbar")) problem("Library: Deselect all left the selection mode")
            if (compose.onAllNodesWithText("0 selected", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Library: Deselect all did not clear the selection")
            click("sel_delete"); Thread.sleep(400); if (has("confirm")) { problem("Library: Delete works with nothing selected"); back() }
            click("select_all"); Thread.sleep(300)
        }
        if (compose.onAllNodesWithText("Done", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("Library: selecting still shows a second way out (Done)")
        click("sel_delete")
        if (!waitTag("confirm", 3000, soft = true)) problem("Delete on the selection toolbar did not ask to confirm") else { shot("library_delete_confirm"); back(); Thread.sleep(400) }
        if (has("selection_toolbar")) back()
        Thread.sleep(500); if (!has("library")) { problem("leaving selection left the Library"); tab("library", "library") }
        // a long press starts selecting straight away
        compose.onAllNodes(hasTestTag("song_${app.repo.library.value.songs.minByOrNull { it.title.lowercase() }?.id}"), useUnmergedTree = true).onFirst().performTouchInput { longClick() }
        settle(); if (!has("selection_toolbar") || compose.onAllNodesWithText("1 selected", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Library: a long press did not start selecting")
        click("sel_close"); Thread.sleep(500); if (has("selection_toolbar")) problem("Library: × did not leave the selection")
        // section pills: connected, no ✓, the selected one filled; swiping the page moves the selection
        val libTabs = listOf("libtab_songs", "libtab_albums", "libtab_artists", "libtab_playlists")
        checkPills(libTabs, "Library sections")
        if (has("seg_check")) problem("Library section pills should have no ✓")
        compose.onNodeWithTag("library_pager", useUnmergedTree = true).performTouchInput { swipeLeft(startX = right * 0.9f, endX = right * 0.1f, durationMillis = 250) }
        settle()
        val sel = SemanticsMatcher.expectValue(androidx.compose.ui.semantics.SemanticsProperties.Selected, true)
        if (!has("albums_grid") || compose.onAllNodes(hasTestTag("libtab_albums") and sel, useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            problem("swiping the Library page did not move to Albums and its pill")
        shot("library_swiped_to_albums")
        compose.onNodeWithTag("library_pager", useUnmergedTree = true).performTouchInput { swipeRight(startX = right * 0.1f, endX = right * 0.9f, durationMillis = 250) }
        settle(); if (!has("songs_list")) problem("swiping back did not return to Songs")
        // Genres card in the top row → genres → a genre's songs
        if (!has("tile_genres")) problem("Genres card missing next to Liked and Shuffle all") else {
            run {
                val a = bounds("tile_liked"); val b = bounds("tile_genres"); val c = bounds("tile_shuffle")
                if (a == null || c == null || b == null || kotlin.math.abs(a.top - b.top) > 2f || kotlin.math.abs(b.top - c.top) > 2f) problem("Liked · Genres · Shuffle all not on one row")
            }
            if (compose.onAllNodes(hasText("genre", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("Genres card should say 'N genre(s)'")
            clickTo("tile_genres", "genres"); Thread.sleep(600); shot("genres")
            val g = app.repo.library.value.genres.firstOrNull()
            if (g == null) problem("no genres (songs without a genre should be under Unknown)")
            else { click("genre_${g.name}"); waitTag("list_header"); Thread.sleep(600); shot("genre_detail"); checkPill("genre")
                if (!has("header_mosaic")) problem("genre page header has no cover mosaic")
                val dur = com.sushant.tarang.data.formatListen(g.durationMs)
                val n = compose.onAllNodes(hasText(dur, substring = true) and hasAnyAncestor(hasTestTag("list_header")), useUnmergedTree = true).fetchSemanticsNodes().size
                if (n > 1) problem("genre page shows its duration $n times")
                if (compose.onAllNodesWithTag("song_rows", useUnmergedTree = true).fetchSemanticsNodes().isEmpty() && !has("song_list")) problem("genre page shows no songs")
                back() }
            back(); waitTag("library")
        }
        click("libtab_albums"); waitTag("albums_grid"); shot("library_albums")
        app.repo.library.value.albums.firstOrNull()?.let { a -> click("album_${a.id}"); waitTag("list_header"); shot("album_detail"); checkPill("album"); back() }
        click("libtab_artists"); waitTag("artists_list"); shot("library_artists")
        if (!has("artist_mosaic")) problem("artists show letter circles instead of their cover mosaics")
        // the artist of the song playing now is highlighted
        app.repo.library.value.byId[current()]?.artists?.firstOrNull()?.let { a ->
            runCatching { compose.onNodeWithTag("artists_list", useUnmergedTree = true).performScrollToNode(hasTestTag("artist_$a")) }
            compose.waitForIdle()
            if (compose.onAllNodes(hasTestTag("artist_$a") and playingNow, useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("artist playing now is not highlighted")
            else shot("library_artist_playing")
            runCatching { compose.onNodeWithTag("artists_list", useUnmergedTree = true).performScrollToIndex(0) }
        }
        app.repo.library.value.artists.firstOrNull()?.let { a -> click("artist_${a.name}"); waitTag("list_header"); Thread.sleep(600); shot("artist_detail"); checkPill("artist")
            if (!has("header_mosaic")) problem("artist page header has no cover mosaic"); back() }
        click("libtab_playlists"); waitTag("playlists"); shot("library_playlists_empty")
        if (!has("playlists_empty")) problem("Playlists: the empty page has no picture and title")
        if (!has("create_playlist")) problem("Create playlist card missing")
        if (com.sushant.tarang.data.formatListen(45_000) != "45 s") problem("45 seconds should read '45 s', not '${com.sushant.tarang.data.formatListen(45_000)}'")
        click("create_playlist"); type("dialog_input", "Road trip"); shot("playlist_create"); click("dialog_ok")
        runCatching { compose.waitUntil(5000) { app.repo.playlists.value.isNotEmpty() } }
        app.repo.playlists.value.firstOrNull()?.let { p ->
            song("Iktara.opus")?.let { s -> runCatching { kotlinx.coroutines.runBlocking { app.repo.addToPlaylist(p.id, listOf(s.id)) } } }
            song("Lag Jaa Gale.opus")?.let { s -> runCatching { kotlinx.coroutines.runBlocking { app.repo.addToPlaylist(p.id, listOf(s.id)) } } }
            click("playlist_${p.id}"); waitTag("list_header"); Thread.sleep(800); shot("playlist_detail")
            kotlinx.coroutines.runBlocking { app.repo.addToPlaylist(p.id, app.repo.library.value.songs.map { it.id }) }; settle(); checkPill("playlist")
            click("list_menu"); shot("playlist_menu")
            compose.onNodeWithText("Reorder songs", useUnmergedTree = true).performClick(); settle(); shot("playlist_reorder")
            if (!has("reorder_row_0")) problem("playlist: reorder rows missing"); back(); settle()
            // delete, then Undo: the playlist comes back with its songs
            val had = app.repo.playlists.value.firstOrNull { it.id == p.id }?.songIds.orEmpty(); if (had.size < 10) problem("playlist: songs missing before the delete ($had)")
            click("list_menu"); compose.onNodeWithText("Delete playlist", useUnmergedTree = true).performClick(); if (waitTag("confirm", 3000)) click("confirm"); Thread.sleep(1200)
            if (app.repo.playlists.value.any { it.id == p.id }) problem("playlist was not deleted")
            if (!has("snack_action")) problem("no Undo after deleting a playlist") else {
                shot("playlist_deleted_undo"); click("snack_action"); Thread.sleep(1200)
                if (app.repo.playlists.value.firstOrNull { it.id == p.id }?.songIds != had) problem("Undo did not bring the playlist and its songs back")
            }
            waitTag("playlists")
        }
        click("libtab_songs"); click("tile_liked"); waitTag("list_header"); shot("liked_songs")
        run { val more = app.repo.library.value.songs.map { it.id }.filter { it !in app.repo.likedIds.value }
            kotlinx.coroutines.runBlocking { more.forEach { app.repo.toggleLike(it) } }; settle(); checkPill("liked songs")
            kotlinx.coroutines.runBlocking { more.forEach { app.repo.toggleLike(it) } }; settle() }
        back()

        // ---- Customise Library: pills and cards, live preview, limits, order, reset
        run {
            go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); click("set_library")
            if (!waitTag("library_sheet", 4000, soft = true)) { problem("Settings: Customise Library did not open"); return@run }
            Thread.sleep(700); shot("customise_library")
            if (app.repo.playlists.value.isEmpty() && has("lc_playlist")) problem("Customise Library: the playlist row shows without any playlist")
            run {   // ticking glides: the row passes through places between its old and its new one
                val inst = InstrumentationRegistry.getInstrumentation().uiAutomation
                compose.onNodeWithTag("lc_shuffle", useUnmergedTree = true).performScrollTo(); compose.waitForIdle()
                // (with animations on, the moving background never rests, so the clock is stepped by hand the whole time)
                compose.mainClock.autoAdvance = false
                inst.executeShellCommand("settings put global animator_duration_scale 1.0").close(); Thread.sleep(1000)
                compose.onNodeWithTag("lc_liked", useUnmergedTree = true).performClick()       // untick: it glides down below the ticked ones
                val tops = (0 until 40).mapNotNull { compose.mainClock.advanceTimeBy(16); val a = bounds("lc_liked"); val b = bounds("lc_genres"); if (a == null || b == null) null else a.top - b.top }
                inst.executeShellCommand("settings put global animator_duration_scale 0").close(); Thread.sleep(1000)
                compose.mainClock.autoAdvance = true; compose.waitForIdle(); Thread.sleep(500)
                log("customise glide $tops")
                if (tops.map { it.toInt() }.distinct().size < 6) problem("Customise Library: the row jumped instead of gliding ($tops)")
                shot("customise_unticked"); click("lc_liked"); Thread.sleep(700)
                app.prefs.update { it.copy(libCards = com.sushant.tarang.data.LibraryLayout.DEFAULT_CARDS) }; settle()
            }
            click("lc_genres"); click("lc_never"); click("lt_albums"); click("lt_genres"); Thread.sleep(500)
            var st = app.prefs.now
            if (st.libTabs != listOf("songs", "artists", "playlists", "genres")) problem("Customise Library: pills are ${st.libTabs}")
            if (st.libCards != listOf("liked", "shuffle", "never")) problem("Customise Library: cards are ${st.libCards}")
            click("lt_albums"); if (app.prefs.now.libTabs.size > 4) problem("Customise Library: a fifth pill could be added")
            click("lc_recent"); if (app.prefs.now.libCards.size > 3) problem("Customise Library: a fourth card could be added")
            // drag the last pill up to the first place
            compose.onNodeWithTag("lt_drag_genres", useUnmergedTree = true).also { n -> runCatching { n.performScrollTo() } }.performTouchInput {
                down(center); repeat(24) { moveBy(Offset(0f, -59f * 3f * density / 24f), delayMillis = 16) }; up() }
            settle(); st = app.prefs.now; shot("customise_library_changed")
            if (st.libTabs.firstOrNull() != "genres") problem("Customise Library: dragging did not move Genres to the front (${st.libTabs})")
            back(); Thread.sleep(500); back(); tab("library", "library"); settle(); shot("library_customised")
            if (!has("genres_tab")) problem("Library does not open on the first pill (Genres)")
            if (!has("tile_never") || !has("tile_liked") || !has("tile_shuffle") || has("tile_genres")) problem("Library cards don't match the choice")
            checkPills(listOf("libtab_genres", "libtab_songs", "libtab_artists", "libtab_playlists"), "Library customised")
            clickTo("tile_never", "song_list"); shot("never_played"); checkPill("mix"); back(); settle()
            // no cards: the row goes away
            app.prefs.update { it.copy(libCards = emptyList()) }; settle(); if (has("library_cards")) problem("Library still shows a card row with no cards chosen")
            go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); click("set_library"); waitTag("library_sheet"); click("library_reset"); Thread.sleep(600)
            if (app.prefs.now.libTabs != com.sushant.tarang.data.LibraryLayout.DEFAULT_TABS || app.prefs.now.libCards != com.sushant.tarang.data.LibraryLayout.DEFAULT_CARDS) problem("Customise Library: Reset did not bring the usual layout back")
            back(); Thread.sleep(500); back(); tab("library", "library"); waitTag("songs_list"); settle()
        }

        // ---- the mini player and the bottom bar are two halves of one capsule; ⏮ ⏯ ⏭ are one connected group
        run {
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            val m = bounds("mini_player"); val nb = bounds("nav_bar")
            if (m != null && nb != null && kotlin.math.abs(m.height - nb.height) > 2f * dp) problem("mini player (${m.height / dp} dp) and bottom bar (${nb.height / dp} dp) are not the same height")
            val a = bounds("btn_prev"); val b = bounds("btn_play"); val c = bounds("btn_next")
            if (a != null && b != null && c != null) {
                if ((b.left - a.right) / dp > 5f || (c.left - b.right) / dp > 5f) problem("mini player ⏮ ⏯ ⏭ are not a connected group")
                if (kotlin.math.abs(a.height - b.height) > 2f || kotlin.math.abs(c.height - b.height) > 2f) problem("mini player buttons are not the same height")
            }
            // the progress fill passing behind ⏮ must not show through it: put the fill's edge in the middle of ⏮
            if (m != null && a != null) {
                if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(600) }
                val dur = vm().player.ui.value.durationMs
                if (dur > 0) {
                    val frac = (((a.left + a.right) / 2f) - m.left) / m.width
                    scenario.onActivity { it.vm.player.seekTo((dur * frac).toLong()) }; Thread.sleep(900); compose.waitForIdle()
                    shot("mini_fill_under_prev")
                    runCatching {
                        val img = compose.onNodeWithTag("btn_prev", useUnmergedTree = true).captureToImage().toPixelMap()
                        val y = img.height / 2
                        val l = img[(img.width * 0.15f).toInt(), y]; val r = img[(img.width * 0.85f).toInt(), y]
                        val diff = maxOf(kotlin.math.abs(l.red - r.red), kotlin.math.abs(l.green - r.green), kotlin.math.abs(l.blue - r.blue))
                        if (diff > 0.03f) problem("the progress fill shows through ⏮ (left and right halves differ by ${(diff * 255).toInt()}/255)")
                    }.onFailure { problem("could not check ⏮ colour: ${it.message}") }
                }
            }
            // every message can be swiped away sideways, and swiping does not press its button
            vm().snack.tryEmit("Swipe me away")
            if (waitTag("snackbar", 4000, soft = true)) {
                compose.onAllNodesWithTag("snackbar", useUnmergedTree = true).onFirst().performTouchInput { swipeLeft(startX = right * 0.8f, endX = left - 400f, durationMillis = 250) }
                Thread.sleep(1200)
                if (compose.onAllNodesWithText("Swipe me away", useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("a message could not be swiped away")
            } else problem("message not shown for the swipe check")
        }

        // ---- swipe the mini player down to stop, with Undo (Settings → Playback → Swipe down to stop)
        run {
            if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; settle() }
            val before = current(); val pos = vm().player.ui.value.positionMs
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            val mini0 = bounds("mini_player"); val nav0 = bounds("nav_bar")
            // a short pull (before the stop point) springs back: nothing stops
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput {
                down(Offset(width * 0.3f, top + 8f)); repeat(6) { moveBy(Offset(0f, 30f * dp / 6f), delayMillis = 20) }
            }
            Thread.sleep(150); shot("stop_pull_short")
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { up() }
            settle()
            if (!has("mini_player")) { problem("a short pull down stopped playback (it should spring back)"); runCatching { compose.onNodeWithText("Undo", useUnmergedTree = true).performClick() }; settle() }
            else {
                val m1 = bounds("mini_player")
                if (mini0 != null && m1 != null && kotlin.math.abs(m1.top - mini0.top) > 2f) problem("mini player did not spring back to its place (${mini0.top} → ${m1.top})")
            }
            // past the stop point it dims and slides behind the bottom bar; the bar's top corners start rounding
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput {
                down(Offset(width * 0.3f, top + 8f)); repeat(10) { moveBy(Offset(0f, 80f * dp / 10f), delayMillis = 20) }
            }
            Thread.sleep(200); shot("stop_pull_armed")
            val navMid = bounds("nav_bar")
            if (nav0 != null && navMid != null && kotlin.math.abs(navMid.top - nav0.top) > 2f) problem("the bottom bar moved while the mini player was pulled down")
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { up() }
            settle()
            if (has("mini_player")) problem("pulling past the stop point and letting go did not stop playback")
            else {
                shot("stop_armed_released")
                compose.mainClock.autoAdvance = false
                runCatching { compose.onNodeWithText("Undo", useUnmergedTree = true).performClick() }
                compose.mainClock.advanceTimeBy(500); Thread.sleep(300); compose.mainClock.advanceTimeBy(120)
                shot("undo_rising")
                compose.mainClock.autoAdvance = true
                settle(); Thread.sleep(800)
                if (!has("mini_player") || current() != before) problem("Undo after a pull did not bring back the same song")
                val m2 = bounds("mini_player")
                if (mini0 != null && m2 != null && kotlin.math.abs(m2.top - mini0.top) > 2f) problem("mini player did not rise back to its place after Undo")
            }
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { swipeDown(startY = top + 4f, endY = top + height * 3f, durationMillis = 250) }
            settle()
            if (has("mini_player")) problem("swiping the mini player down did not stop playback")
            else {
                shot("mini_swiped_away")
                if (compose.onAllNodesWithText("Queue cleared", useUnmergedTree = true).fetchSemanticsNodes().isEmpty()) problem("no 'Queue cleared' message after the swipe")
                runCatching { compose.onNodeWithText("Undo", useUnmergedTree = true).performClick() }.onFailure { problem("no Undo after stopping") }
                settle(); Thread.sleep(800)
                if (!has("mini_player") || current() != before) problem("Undo did not bring back the same song")
                val pos2 = vm().player.ui.value.positionMs
                if (kotlin.math.abs(pos2 - pos) > 4000) problem("Undo did not restore the position ($pos → $pos2)")
                shot("mini_after_undo")
            }
            // with the setting off, a downward swipe does nothing
            app.prefs.update { it.copy(swipeToStop = false) }; Thread.sleep(400)
            compose.onNodeWithTag("mini_player", useUnmergedTree = true).performTouchInput { swipeDown(startY = top + 4f, endY = top + height * 3f, durationMillis = 250) }
            settle()
            if (!has("mini_player")) { problem("swipe down stopped playback although the setting is off"); compose.onNodeWithText("Undo", useUnmergedTree = true).performClick(); settle() }
            app.prefs.update { it.copy(swipeToStop = true) }
        }

        // ---- Home (now playing), Search
        tab("home", "home"); shot("home_playing")
        // the greeting morphs into the small top-bar title: it follows the finger, the pill never moves
        val g0 = bounds("greet_word1"); val p0 = bounds("open_search")
        val homeNode = compose.onNodeWithTag("home")
        homeNode.performTouchInput { down(Offset(centerX, bottom * 0.7f)); repeat(6) { moveBy(Offset(0f, -12f), delayMillis = 16) } }
        compose.waitForIdle()
        val gHalf = bounds("greet_word1"); val pHalf = bounds("open_search")
        shot("home_greeting_mid_morph")
        homeNode.performTouchInput { repeat(6) { moveBy(Offset(0f, 12f), delayMillis = 16) }; up() }
        settle()
        val gBack = bounds("greet_word1")
        if (g0 != null && gHalf != null && !(gHalf.height < g0.height - 1f || gHalf.top < g0.top - 1f)) problem("greeting did not follow the finger while scrolling")
        if (g0 != null && gBack != null && (kotlin.math.abs(gBack.height - g0.height) > 2f || kotlin.math.abs(gBack.left - g0.left) > 2f)) problem("greeting did not come back when scrolled back")
        if (p0 != null && pHalf != null && (kotlin.math.abs(p0.top - pHalf.top) > 1f || kotlin.math.abs(p0.left - pHalf.left) > 1f)) problem("Search | Settings pill moved while scrolling")
        homeNode.performTouchInput { swipeUp(startY = bottom * 0.8f, endY = bottom * 0.2f, durationMillis = 400) }
        Thread.sleep(700); if (!has("collapsed_title")) problem("big title did not collapse into the top bar"); shot("home_scrolled")
        run {
            val w1 = bounds("greet_word1"); val w2 = bounds("greet_word2"); val pill = bounds("open_search")
            if (w1 != null && w2 != null && pill != null && g0 != null) {
                val sw = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.widthPixels
                val mid = (w1.left + w2.right) / 2f
                if (w2.right < pill.left - 20f && kotlin.math.abs(mid - sw / 2f) > 6f) problem("small greeting title is not centred ($mid vs ${sw / 2f})")
                if (w1.height > g0.height * 0.7f) problem("collapsed greeting is not small")
                val mid1 = (w1.top + w1.bottom) / 2f; val mid2 = (w2.top + w2.bottom) / 2f
                if (mid1 !in pill.top..pill.bottom || kotlin.math.abs(mid1 - mid2) > 3f) problem("collapsed greeting is not one line in the top bar")
                if (has("greeting_icon")) problem("the greeting icon should be gone when the greeting is in the top bar")
                if (p0 != null && kotlin.math.abs(p0.top - pill.top) > 1f) problem("Search | Settings pill moved when collapsed")
            }
        }
        // tapping Home while on Home: no reload (never two Home pages fading), it scrolls back to the top
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("tab_home", useUnmergedTree = true).performClick()
        var most = 0
        repeat(8) { compose.mainClock.advanceTimeBy(50); most = maxOf(most, compose.onAllNodesWithTag("home").fetchSemanticsNodes().size) }
        compose.mainClock.autoAdvance = true
        settle()
        if (most > 1) problem("tapping Home on Home reloaded the page (fade between two Home pages)")
        if (has("collapsed_title") || !has("greet_word1")) problem("tapping Home on Home did not scroll back to the top")
        shot("home_after_tab_reselect")
        click("tab_home"); settle()
        if (!has("greet_word1")) problem("tapping Home at the top changed the page")
        // same on Folders and Library
        tab("folders", "folders")
        compose.onNodeWithTag("folders").performTouchInput { swipeUp(startY = bottom * 0.55f, endY = bottom * 0.15f, durationMillis = 300) }; settle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("tab_folders", useUnmergedTree = true).performClick()
        most = 0; repeat(8) { compose.mainClock.advanceTimeBy(50); most = maxOf(most, compose.onAllNodesWithTag("folders").fetchSemanticsNodes().size) }
        compose.mainClock.autoAdvance = true; settle()
        if (most > 1) problem("tapping Folders on Folders reloaded the page")
        tab("library", "library"); waitTag("songs_list")
        compose.onNodeWithTag("songs_list").performTouchInput { swipeUp(startY = bottom * 0.55f, endY = bottom * 0.1f, durationMillis = 300) }; settle()
        compose.mainClock.autoAdvance = false
        compose.onNodeWithTag("tab_library", useUnmergedTree = true).performClick()
        most = 0; repeat(8) { compose.mainClock.advanceTimeBy(50); most = maxOf(most, compose.onAllNodesWithTag("library").fetchSemanticsNodes().size) }
        compose.mainClock.autoAdvance = true; settle()
        if (most > 1) problem("tapping Library on Library reloaded the page")
        if (!has("tile_liked")) problem("tapping Library on Library did not scroll back to the top")
        tab("home", "home")
        // going to a page without the bottom bar: the bar slides away and the mini player glides down (no jump)
        run {
            compose.mainClock.autoAdvance = false
            click("open_settings"); compose.mainClock.advanceTimeBy(160)
            val mid = bounds("mini_player"); shot("nav_to_settings_mid")
            compose.mainClock.advanceTimeBy(1200); val end = bounds("mini_player")
            compose.mainClock.autoAdvance = true; settle()
            val dp = InstrumentationRegistry.getInstrumentation().targetContext.resources.displayMetrics.density
            if (mid != null && end != null && end.top - mid.top < 4f * dp) problem("the mini player jumped instead of gliding down when leaving the tabs")
            back(); settle()
        }
        clickTo("open_search", "search"); shot("search_empty")
        // one rounded search pill: the back arrow is inside it
        run {
            val f = bounds("search_field"); val b = bounds("back")
            if (f == null || b == null || b.left < f.left - 1f || b.right > f.right + 1f) problem("Search: the back arrow is not inside the search pill")
        }
        type("search_field", "kes"); Thread.sleep(800); shot("search_results")
        // pause first (the test songs are under a minute, so the song could change mid-check); the mark must stay while paused
        if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; Thread.sleep(800) }
        app.repo.library.value.byId[current()]?.let { cs -> type("search_field", cs.title.take(6)); Thread.sleep(800); checkMarked("search_list", "search")
            if (!has("dancing_bars_paused")) problem("paused: the bars should stay (frozen) on the playing song in search") }
        shot("search_cards")
        compose.onAllNodes(hasTestTag("song_${current()}"), useUnmergedTree = true).onFirst().performTouchInput { longClick() }; settle()
        if (!has("selection_toolbar")) problem("Search: a long press did not start selecting") else { shot("search_selecting"); click("sel_close"); Thread.sleep(500) }
        scenario.onActivity { it.vm.player.togglePlay() }
        type("search_field", "zzzz"); Thread.sleep(500); shot("search_nothing"); back(); if (has("search")) back()

        // ---- Settings (Stats card on top), Stats, About (hidden Diagnostics)
        go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); shot("settings")
        if (has("set_diagnostics")) problem("Diagnostics should not be listed in Settings")
        clickTo("set_stats", "stats"); Thread.sleep(1200); shot("stats")
        checkPills(listOf("chip_Week", "chip_Month", "chip_Year", "chip_All time"), "Stats periods")
        click("chip_All time"); Thread.sleep(1000); shot("stats_all_time")
        checkPills(listOf("chip_Week", "chip_Month", "chip_Year", "chip_All time"), "Stats periods (All time)")
        // Your year in music: the card appears once the year has a few hours of listening
        if (has("year_card")) problem("year card shown before a few hours of listening")
        run {
            val ids = app.repo.library.value.songs.map { it.id }.take(6)
            val now = System.currentTimeMillis()
            kotlinx.coroutines.runBlocking {
                ids.forEachIndexed { i, id -> repeat(6 - i) { k ->
                    app.repo.dao.insertPlay(PlayEntity(songId = id, startedAt = now - (k + 1) * 3_600_000L * (i + 1), listenedMs = 12 * 60_000L, counted = true)) } }
            }
        }
        go(com.sushant.tarang.ui.R0.STATS, "stats"); Thread.sleep(1500)
        if (!waitTag("year_card", 4000, soft = true)) problem("year card missing after 4 hours of listening") else {
            shot("stats_year_card")
            click("chip_Week"); settle()          // (All time has no bars)
            // listening time is saved every few seconds: the bars must never start growing again from zero
            run {
                val auto = InstrumentationRegistry.getInstrumentation().uiAutomation
                auto.executeShellCommand("settings put global animator_duration_scale 1.0").close(); Thread.sleep(1200)
                compose.mainClock.autoAdvance = false; compose.mainClock.advanceTimeBy(3000)
                fun ink(): Int { val img = compose.onAllNodesWithTag("bars", useUnmergedTree = true).onFirst().captureToImage().toPixelMap()
                    val bg = img[0, 0]; var n = 0; for (x in 0 until img.width step 3) for (y in 0 until img.height step 3) if (img[x, y] != bg) n++; return n }
                runCatching {
                    val full = ink(); var least = full
                    kotlinx.coroutines.runBlocking { app.repo.dao.insertPlay(PlayEntity(songId = app.repo.library.value.songs[0].id, startedAt = System.currentTimeMillis() - 1000, listenedMs = 5_000L, counted = false)) }
                    repeat(25) { Thread.sleep(60); compose.mainClock.advanceTimeBy(32); least = minOf(least, ink()) }
                    log("stats bars full=$full least=$least")
                    if (least < full * 0.9f) problem("Stats: the bars start over when listening time is saved ($full → $least)")
                }.onFailure { problem("Stats bars check failed: ${it.message?.take(80)}") }
                compose.mainClock.autoAdvance = true
                auto.executeShellCommand("settings put global animator_duration_scale 0").close(); Thread.sleep(1200)
            }
            clickTo("year_card", "year_story"); Thread.sleep(800)
            var pages = 0
            while (!has("story_share") && pages++ < 8) {
                if (!has("story_page_${pages - 1}")) problem("year story page ${pages - 1} missing")
                shot("year_story_${pages - 1}")
                compose.onNodeWithTag("year_story").performTouchInput { click(Offset(right * 0.85f, centerY)) }; Thread.sleep(700)
            }
            if (!has("story_share")) problem("year story did not end on the trophy page with a share button") else shot("year_story_trophy")
            if (!has("story_hours") && pages == 0) problem("year story first page missing hours")
            compose.onNodeWithTag("year_story").performTouchInput { click(Offset(right * 0.1f, centerY)) }; Thread.sleep(600)
            if (has("story_share")) problem("tapping the left side did not go back a page")
            click("story_close"); waitTag("stats")
        }
        back()
        // Appearance sits at the top: Theme as three connected buttons; Pure black only in dark (it folds away in Light)
        run {
            val st = bounds("set_stats"); val th = bounds("set_theme"); val pb = bounds("set_gapless")
            if (st == null || th == null || (pb != null && th.top > pb.top)) problem("Settings: Appearance is not at the top under Your stats")
            checkPills(listOf("set_theme_system", "set_theme_light", "set_theme_dark"), "Settings theme")
            val before = app.prefs.now.themeMode
            click("set_theme_dark"); Thread.sleep(1200)
            if (!has("set_pure_black")) problem("Settings: Pure black did not appear in Dark")
            shot("settings_theme_dark")
            click("set_theme_light"); Thread.sleep(1200)
            if (has("set_pure_black")) problem("Settings: Pure black did not fold away in Light")
            shot("settings_theme_light")
            app.prefs.update { it.copy(themeMode = before) }; Thread.sleep(800)
            checkPills(listOf("set_carousel_no_peek", "set_carousel_one_peek"), "Settings cover swipe")
            if (!has("set_crossfade_slider")) problem("Settings: Crossfade is not a slider")
        }
        click("set_buttons"); if (!waitTag("buttons_sheet", 3000, soft = true)) problem("Settings: Extra buttons did not open its sheet") else { shot("settings_notif_buttons"); back() }
        listOf("set_levelling", "set_swipe_stop").forEach { t ->
            runCatching { compose.onNodeWithTag("settings", useUnmergedTree = true).performScrollToNode(hasTestTag(t)) }
            if (!has(t)) problem("Settings → Playback: $t missing")
        }
        if (app.prefs.now.volumeLevelling) problem("'Even out loud and quiet songs' should be off by default")
        if (!app.prefs.now.swipeToStop) problem("swipe down to clear queue should be on by default")
        runCatching { compose.onNodeWithTag("settings", useUnmergedTree = true).performScrollToNode(hasTestTag("set_bg_motion")) }
        if (!has("set_bg_motion_slider")) problem("Settings → Moving background slider missing")
        else {
            val v = runCatching { compose.onNodeWithTag("set_bg_motion_value", useUnmergedTree = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].joinToString { it.text } }.getOrDefault("")
            if (v != "Calm") problem("Moving background should start on Calm (shows '$v')")
            shot("settings_moving_background")
        }
        shot("settings_playback_new")
        compose.onNodeWithTag("set_about").performScrollTo(); shot("settings_bottom")
        if (compose.onAllNodesWithText("no internet access", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("the no-internet card should be gone from Settings")
        val settingsLeft = bounds("set_about")?.left; val settingsRight = bounds("set_about")?.right
        clickTo("set_folders", "scan_folders"); shot("scan_folders"); back()
        clickTo("set_about", "about"); shot("about")
        if (compose.onAllNodesWithText("offline music player", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("About: the tagline should be gone")
        if (compose.onAllNodesWithText("Built with", substring = true, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()) problem("About: the 'Built with' line should be gone")
        bounds("about_version")?.let { v -> if (settingsLeft != null && settingsRight != null && (kotlin.math.abs(v.left - settingsLeft) > 2f || kotlin.math.abs(v.right - settingsRight) > 2f))
            problem("About cards are not the same width as Settings cards (${v.left}..${v.right} vs $settingsLeft..$settingsRight)") }
        repeat(5) { compose.onNodeWithTag("about_version", useUnmergedTree = true).performClick(); Thread.sleep(120) }
        if (!waitTag("diagnostics", 4000, soft = true)) problem("5 taps on Version did not open Diagnostics") else { shot("diagnostics"); back() }
        back()
        song("Kesariya.mp3")?.let { s ->
            go(com.sushant.tarang.ui.R0.edit(s.id), "edit_details"); Thread.sleep(800); shot("edit_details")
            type("edit_title", "Kesariya (edit)"); back()   // first back closes the keyboard
            if (!has("confirm")) back()
            if (waitTag("confirm", 3000)) { shot("edit_discard_prompt"); click("confirm") }
            go(com.sushant.tarang.ui.R0.lyrics(s.id), "lyrics_edit"); Thread.sleep(800); shot("lyrics_edit"); back(); if (has("lyrics_edit")) back()
        }

        // ================= 1.5.5 checks: card contrast, Undo contrast, go-to-folder motion, landscape player, quick player
        fun lin(c: Float) = if (c <= 0.04045f) c / 12.92f else Math.pow(((c + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()
        fun lum(c: androidx.compose.ui.graphics.Color) = 0.2126f * lin(c.red) + 0.7152f * lin(c.green) + 0.0722f * lin(c.blue)
        fun lstar(c: androidx.compose.ui.graphics.Color): Float { val y = lum(c); val f = if (y > 0.008856f) Math.cbrt(y.toDouble()).toFloat() else 7.787f * y + 16f / 116f; return 116f * f - 16f }
        fun ratio(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Float { val la = lum(a); val lb = lum(b); return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f) }
        val songRow = SemanticsMatcher("song row") { n -> androidx.compose.ui.semantics.SemanticsProperties.TestTag in n.config && n.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag].startsWith("song_") }
        // cards vs page on the Library song list (one fixed level: Normal)
        fun checkCards(mode: String, min: Float, pureBlack: Boolean) {
            tab("library", "library"); waitTag("songs_list"); settle()
            // a plain card (not the song that's playing, which is drawn in the accent colour)
            val now = current()
            val row = runCatching { compose.onAllNodes(songRow, useUnmergedTree = true).fetchSemanticsNodes()
                .firstOrNull { it.config[androidx.compose.ui.semantics.SemanticsProperties.TestTag] != "song_$now" && it.boundsInRoot.height > 0f }?.boundsInRoot }.getOrNull()
            if (row == null) { problem("$mode: no song card on Library to measure"); return }
            val lib = bounds("library") ?: androidx.compose.ui.geometry.Rect(0f, 0f, 0f, 0f)
            val img = compose.onAllNodesWithTag("library", useUnmergedTree = true).onFirst().captureToImage().toPixelMap()
            val y = (row.center.y - lib.top).toInt().coerceIn(0, img.height - 1)
            val card = img[(row.right - 6f - lib.left).toInt().coerceIn(0, img.width - 1), y]
            val page = img[(row.left - 8f - lib.left).toInt().coerceIn(0, img.width - 1), y]
            val dl = kotlin.math.abs(lstar(card) - lstar(page))
            log("cards $mode card=$card page=$page dL=$dl")
            if (dl < min) problem("$mode: cards barely stand out (ΔL* ${"%.1f".format(dl)} < $min)")
            if (pureBlack && (page.red > 0.004f || page.green > 0.004f || page.blue > 0.004f)) problem("$mode: the page is not true black ($page)")
            shot("cards")
        }
        // the Undo text in a message must read clearly on the message box (4.5:1)
        fun checkUndo(mode: String) {
            val lib = app.repo.library.value.songs
            val curFolder = lib.firstOrNull { it.id == current() }?.folderPath
            val s = lib.firstOrNull { it.folderPath != curFolder } ?: return
            go(com.sushant.tarang.ui.R0.folder(s.folderPath), "song_list"); Thread.sleep(600)
            click("song_${s.id}")
            if (!waitTag("snack_action", 6000, soft = true)) { problem("$mode: no Undo message after replacing the queue"); return }
            Thread.sleep(500)
            val img = runCatching { compose.onAllNodesWithTag("snack_action", useUnmergedTree = true).onFirst().captureToImage().toPixelMap() }.getOrNull() ?: return
            val counts = HashMap<Int, Int>()
            for (x in 0 until img.width) for (y in 0 until img.height) { val c = img[x, y]; val k = (c.red * 255).toInt() shl 16 or ((c.green * 255).toInt() shl 8) or (c.blue * 255).toInt(); counts[k] = (counts[k] ?: 0) + 1 }
            val bgKey = counts.maxByOrNull { it.value }!!.key
            val bg = androidx.compose.ui.graphics.Color(bgKey or (0xFF shl 24))
            var best = 1f
            for (x in 0 until img.width) for (y in 0 until img.height) best = maxOf(best, ratio(img[x, y], bg))
            log("undo $mode bg=$bg contrast=$best"); shot("undo_message")
            if (best < 4.5f) problem("$mode: the Undo text is hard to read on the message (contrast ${"%.1f".format(best)}:1 < 4.5:1)")
            Thread.sleep(5000)
        }

        // Settings: the top bar stays while the page scrolls; card contrast is no longer a setting
        go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); Thread.sleep(500)
        if (compose.onAllNodes(hasText("Follow phone"), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty() || compose.onAllNodes(hasText("System"), useUnmergedTree = true).fetchSemanticsNodes().isEmpty())
            problem("Settings: the first Theme option should read System")
        if (has("set_card_contrast")) problem("Settings: Card contrast should be gone")
        if (!has("set_fade_pause")) problem("Settings → Playback: Fade on pause and resume missing")
        run { val t = bounds("back")?.top; compose.onNodeWithTag("set_about").performScrollTo(); settle(); shot("settings_fixed_top"); if (bounds("back")?.top != t) problem("Settings: the back button scrolls away") }
        click("set_short"); if (!waitTag("short_sheet", 3000, soft = true)) problem("Settings: Skip short audio did not open its pills") else { shot("settings_skip_short"); back() }
        // press shades stay inside each element's own shape on every kind of page
        run {
            listOf("back", "set_gapless", "set_theme_light", "set_about").forEach { t -> runCatching { compose.onNodeWithTag(t).performScrollTo() }; checkPress(t, "Settings") }
            tab("home", "home"); settle(); listOf("tab_library", "mix_liked").forEach { checkPress(it, "Home") }
            app.repo.library.value.folders.maxByOrNull { it.songs.size }?.let { f -> runCatching { compose.onNodeWithTag("home").performScrollToNode(hasTestTag("your_folders")) }; checkPress("home_folder_${f.name}", "Home") }
            tab("library", "library"); settle(); listOf("tile_liked", "libtab_albums").forEach { checkPress(it, "Library") }
            click("libtab_albums"); settle(); app.repo.library.value.albums.minByOrNull { it.name.lowercase() }?.let { checkPress("album_${it.id}", "Albums") }
            tab("folders", "folders"); settle(); checkPress("chip_Songs", "Folders"); checkPress("folder_Old Hindi", "Folders"); checkPress("fplay_Old Hindi", "Folders")
            if (has("mini_player")) { if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; settle() }
                listOf("btn_prev", "btn_play", "btn_next").forEach { checkPress(it, "mini player") } }
        }
        checkCards("light", 3.5f, false)
        checkUndo("light")

        // Go to folder from the full player's ⋮ menu: one motion. The folder opens at once behind the player, then the
        // player shrinks down into the mini player over it, never moving back up.
        run {
            if (!has("mini_player")) { song("Kesariya.mp3")?.let { s -> go(com.sushant.tarang.ui.R0.folder(s.folderPath), "song_list"); click("song_${s.id}"); Thread.sleep(1500) } }
            tab("home", "home"); settle()
            clickTo("mini_player", "full_player"); settle()
            click("player_menu"); if (!waitTag("menu_folder", 4000, soft = true)) { problem("player ⋮ menu has no Go to folder"); back() } else {
                val auto = InstrumentationRegistry.getInstrumentation().uiAutomation
                auto.executeShellCommand("settings put global animator_duration_scale 1.0").close(); Thread.sleep(1200)
                compose.mainClock.autoAdvance = false
                click("menu_folder")
                val tops = mutableListOf<Float>(); var pageAt = -1
                for (i in 0 until 40) {
                    compose.mainClock.advanceTimeBy(32)
                    val b = bounds("full_player") ?: bounds("mini_player")
                    b?.let { tops += it.top }
                    if (pageAt < 0 && has("song_list")) pageAt = i
                    if (i == 6) shot("go_to_folder_mid")
                }
                compose.mainClock.autoAdvance = true
                auto.executeShellCommand("settings put global animator_duration_scale 0").close(); Thread.sleep(1200); settle()
                log("go_to_folder pageAt=$pageAt tops=${tops.joinToString { it.toInt().toString() }}")
                if (pageAt < 0 || pageAt > 4) problem("Go to folder: the folder page did not open straight away behind the player (frame $pageAt)")
                val ups = tops.zipWithNext().count { (a, b) -> b < a - 2f }
                if (ups > 0) problem("Go to folder: the player moved back up during the close ($ups times) — not one smooth motion")
                if (tops.size >= 2 && tops.last() - tops.first() < 100f) problem("Go to folder: the player did not shrink down into the mini player")
                if (!has("song_list") || !has("mini_player")) problem("Go to folder: did not end on the folder with the mini player")
                shot("go_to_folder_end")
            }
        }

        // Landscape: the full player has the same pieces as portrait, all on screen above the gesture bar; Up next ends above it
        run {
            scenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            Thread.sleep(3000); compose.waitForIdle()
            tab("home", "home"); settle()
            if (!waitTag("mini_player", 5000, soft = true)) problem("landscape: no mini player") else {
                clickTo("mini_player", "full_player"); settle(); shot("landscape_player")
                var rootW = 0f; var rootH = 0f; var navB = 0f
                scenario.onActivity { a -> val v = a.window.decorView; rootW = v.width.toFloat(); rootH = v.height.toFloat()
                    navB = (v.rootWindowInsets?.getInsets(android.view.WindowInsets.Type.systemBars())?.bottom ?: 0).toFloat() }
                listOf("collapse", "player_menu", "player_cover", "player_title", "like", "seek", "shuffle", "btn_prev", "btn_play", "btn_next", "repeat", "extra_sleep", "extra_playlist").forEach { t ->
                    val b = bounds(t)
                    if (b == null) problem("landscape: $t missing from the full player")
                    else if (b.top < 0f || b.bottom > rootH - navB + 1f || b.left < 0f || b.right > rootW / 2f + 1f) problem("landscape: $t is cut off or off screen ($b, screen ${rootW}x$rootH, gesture bar $navB)")
                }
                val cv = bounds("player_cover"); val ti = bounds("player_title"); val sk = bounds("seek")
                if (cv != null && ti != null && cv.bottom > ti.top + 1f) problem("landscape: the cover overlaps the title")
                if (ti != null && sk != null && ti.bottom > sk.top + 1f) problem("landscape: the title overlaps the seek bar")
                // Lyrics only once on screen (the panel's tab), and choosing it keeps every control visible
                if (has("extra_lyrics")) problem("landscape: Lyrics appears twice (pill under the controls and the panel tab)")
                val lyricsCount = compose.onAllNodes(hasText("Lyrics"), useUnmergedTree = true).fetchSemanticsNodes().size
                if (lyricsCount != 1) problem("landscape: 'Lyrics' is shown $lyricsCount times")
                click("tab_lyrics"); settle(); shot("landscape_lyrics_tab")
                listOf("btn_play", "seek", "extra_sleep", "extra_playlist", "player_title").forEach { t ->
                    if (!has(t)) problem("landscape: $t disappeared after opening the Lyrics tab") }
                runCatching { val img = compose.onAllNodesWithTag("btn_play", useUnmergedTree = true).onFirst().captureToImage().toPixelMap()
                    val px = img[img.width / 2, img.height / 4]; if (px.alpha < 0.5f) problem("landscape: the controls faded out after opening the Lyrics tab") }
                click("tab_up_next"); settle()
                bounds("side_panel")?.let { if (it.bottom > rootH - navB + 1f) problem("landscape: Up next runs into the gesture bar (${it.bottom} > ${rootH - navB})") } ?: problem("landscape: Up next panel missing")
                click("collapse"); waitTag("mini_player")
            }
            scenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT }
            Thread.sleep(2500)
            scenario.onActivity { it.requestedOrientation = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            Thread.sleep(1500); compose.waitForIdle()
        }

        // Quick player: the card zooms in from the centre; behind it only a light shade (plus blur where available)
        run {
            val id = app.contentResolver.query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, arrayOf(MediaStore.Audio.Media._ID), null, null, null)?.use { c -> if (c.moveToFirst()) c.getLong(0) else null }
            if (id == null) problem("quick player: no song in MediaStore") else {
                val uri = android.content.ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
                val auto = InstrumentationRegistry.getInstrumentation().uiAutomation
                auto.executeShellCommand("settings put global animator_duration_scale 1.0").close(); Thread.sleep(1200)
                compose.mainClock.autoAdvance = false
                val qs = ActivityScenario.launch<QuickPlayerActivity>(Intent(app, QuickPlayerActivity::class.java).setData(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                var mid: androidx.compose.ui.geometry.Rect? = null
                for (i in 0 until 60) {
                    compose.mainClock.advanceTimeBy(16)
                    if (mid == null && has("quick_player")) { compose.mainClock.advanceTimeBy(64); mid = bounds("quick_player"); break }
                }
                compose.mainClock.advanceTimeBy(1000)
                val end = bounds("quick_player")
                log("quick mid=$mid end=$end")
                if (mid == null || end == null) problem("quick player: card not shown")
                else {
                    if (mid.width > end.width * 0.995f) problem("quick player: the card did not zoom in (mid width ${mid.width} vs ${end.width})")
                    if (kotlin.math.abs(mid.center.x - end.center.x) > end.width * 0.02f || kotlin.math.abs(mid.center.y - end.center.y) > end.height * 0.05f)
                        problem("quick player: the card did not grow from the centre (mid centre ${mid.center} vs ${end.center})")
                }
                // the backdrop: a light shade only (no heavy tint), sampled above the card
                runCatching {
                    val img = compose.onAllNodesWithTag("quick_backdrop", useUnmergedTree = true).onFirst().captureToImage().toPixelMap()
                    val px = img[img.width / 2, (img.height * 0.06f).toInt()]
                    // the quick player's own pixels above the card: only the light shade (10–20%), the rest see-through
                    log("quick backdrop pixel=$px alpha=${px.alpha}")
                    if (px.alpha > 0.3f) problem("quick player: the area behind the card is solid (alpha ${px.alpha}), the app behind doesn't show through")
                    if (px.alpha < 0.05f) problem("quick player: no shade behind the card at all (alpha ${px.alpha})")
                }.onFailure { log("quick backdrop capture failed: $it") }
                // screenshot without waiting for idle (the spinning cover never lets Compose go idle)
                InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()?.let { bmp ->
                    val cv = ContentValues().apply { put(MediaStore.Images.Media.DISPLAY_NAME, "%02d_quick_player_card%s.png".format(++shots, suffix)); put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                        if (Build.VERSION.SDK_INT >= 29) put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots") }
                    app.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, cv)?.let { u -> app.contentResolver.openOutputStream(u)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } }
                }
                qs.close(); Thread.sleep(1000)
                compose.mainClock.autoAdvance = true
                auto.executeShellCommand("settings put global animator_duration_scale 0").close(); Thread.sleep(1200)
            }
        }

        // ---- Dark theme, then pure black
        suffix = "_dark"
        app.prefs.update { it.copy(themeMode = ThemeMode.DARK) }
        go(com.sushant.tarang.ui.R0.HOME, "home"); Thread.sleep(800); shot("home")
        tab("folders", "folders"); shot("folders")
        tab("library", "library"); shot("library")
        clickTo("mini_player", "full_player"); Thread.sleep(800); shot("player_full")
        click("peek_line"); waitTag("queue_list"); shot("player_up_next"); back(); settle()
        app.prefs.update { it.copy(bgMotion = 0) }; if (vm().player.ui.value.isPlaying) { scenario.onActivity { it.vm.player.togglePlay() }; settle() }
        listOf("btn_prev", "btn_play", "btn_next").forEach { checkPress(it, "full player dark") }
        app.prefs.update { it.copy(bgMotion = 2) }
        click("collapse"); waitTag("mini_player")
        go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); shot("settings"); click("set_library"); waitTag("library_sheet"); Thread.sleep(600); shot("customise_library"); back()
        go(com.sushant.tarang.ui.R0.STATS, "stats"); Thread.sleep(1000); shot("stats")
        checkCards("dark", 3.5f, false)
        checkUndo("dark")
        go(com.sushant.tarang.ui.R0.SETTINGS, "settings")
        if (!has("set_pure_black")) problem("pure black switch missing in dark mode")
        click("set_pure_black"); suffix = "_pureblack"; shot("settings"); go(com.sushant.tarang.ui.R0.HOME, "home"); shot("home")
        checkCards("pure black", 8f, true)
        checkUndo("pure black")
        clickTo("mini_player", "full_player"); Thread.sleep(800); shot("player_full")
        app.prefs.update { it.copy(bgMotion = 0) }; settle(); listOf("btn_prev", "btn_play", "btn_next").forEach { checkPress(it, "full player pure black") }; app.prefs.update { it.copy(bgMotion = 2) }
        click("collapse")
        // pure black switch must disappear in light mode
        app.prefs.update { it.copy(themeMode = ThemeMode.LIGHT) }; suffix = ""
        go(com.sushant.tarang.ui.R0.SETTINGS, "settings"); Thread.sleep(600)
        if (has("set_pure_black")) problem("pure black switch shown in light mode")
        app.prefs.update { it.copy(pureBlack = false, eqEnabled = false) }
        // system font size: tight controls (mini player, bottom bar, pills, player buttons, small title) keep their size;
        // everything else follows the phone's font size. Checked at 100%, 150% and 200%.
        val ua = InstrumentationRegistry.getInstrumentation().uiAutomation
        fun textH(text: String) = runCatching { compose.onAllNodesWithText(text, useUnmergedTree = true).onFirst().fetchSemanticsNode().boundsInRoot.height }.getOrNull()
        fun measureFonts(): Map<String, Float?> = mapOf(
            "mini title" to bounds("player_title")?.height, "tab label" to textH("Folders"), "section" to textH("Most played"))
        go(com.sushant.tarang.ui.R0.HOME, "home"); Thread.sleep(800)
        val base = measureFonts()
        listOf("1.5" to "150", "2.0" to "200").forEach { (scale, pct) ->
            runCatching {
                ua.executeShellCommand("settings put system font_scale $scale").close(); Thread.sleep(2500)
                runCatching { scenario.close() }
                scenario = ActivityScenario.launch(MainActivity::class.java); waitTag("home"); Thread.sleep(1500)
                suffix = "_font$pct"; checkGreeting("Home at $pct% font"); shot("home")
                val m = measureFonts()
                listOf("mini title", "tab label").forEach { k ->
                    val a0 = base[k]; val a1 = m[k]
                    if (a0 != null && a1 != null && a1 > a0 * 1.1f) problem("$k grew with the $pct% system font ($a0 → $a1); it should stay fixed")
                }
                val s0 = base["section"]; val s1 = m["section"]
                if (s0 != null && s1 != null && s1 < s0 * 1.2f) problem("normal text did not follow the $pct% system font ($s0 → $s1)")
                go(com.sushant.tarang.ui.R0.FOLDERS, "folders"); Thread.sleep(800); shot("folders")
                checkPills(listOf("chip_Name", "chip_Songs", "chip_Recent"), "Folders sort at $pct%")
                val fp = bounds("chip_Name")
                go(com.sushant.tarang.ui.R0.LIBRARY, "library"); Thread.sleep(800); shot("library")
                checkPills(listOf("libtab_songs", "libtab_albums", "libtab_artists", "libtab_playlists"), "Library sections at $pct%")
                bounds("libtab_songs")?.let { b -> if (fp == null || kotlin.math.abs(fp.top - b.top) > 0.6f) problem("at $pct% font Folders' pills are not at the height of Library's ($fp vs $b)") }
                clickTo("mini_player", "full_player"); Thread.sleep(1000); shot("player_full")
                run {
                    val a = bounds("extra_sleep"); val c = bounds("extra_playlist"); val w = bounds("full_player")
                    if (a != null && c != null && w != null && (a.left < w.left || c.right > w.right)) problem("player toolbar spills off screen at $pct% font")
                    // title and artist stay clear of the seek bar at every font size
                    val ar = compose.onAllNodesWithTag("player_artist", useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }.maxByOrNull { it.bottom }
                    val sk = bounds("seek")
                    if (ar != null && sk != null && ar.bottom > sk.top + 6f) problem("artist line touches the seek bar at $pct% font (${ar.bottom} vs ${sk.top})")
                }
                click("collapse"); waitTag("mini_player")
                app.repo.library.value.folders.maxByOrNull { it.songs.size }?.let { f -> go(com.sushant.tarang.ui.R0.folder(f.path), "song_list"); Thread.sleep(800); shot("folder"); checkPill("folder at $pct%") }
                go(com.sushant.tarang.ui.R0.STATS, "stats"); Thread.sleep(800); shot("stats")
                checkPills(listOf("chip_Week", "chip_Month", "chip_Year", "chip_All time"), "Stats periods at $pct%")
                suffix = ""
            }.onFailure { problem("font $pct% run failed: ${it.message}") }
        }
        ua.executeShellCommand("settings put system font_scale 1.0").close()
        Thread.sleep(2500); runCatching { scenario.close() }
        scenario = ActivityScenario.launch(MainActivity::class.java); waitTag("home"); Thread.sleep(1500)
        checkNames()
        checkSaving()
        runCatching { scenario.close() }   // closing can time out while the player service keeps the app busy; the walk itself is done
    }
}
