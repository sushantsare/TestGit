package com.sushant.chatone

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.longClick
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.GrantPermissionRule
import com.sushant.chatone.data.ThemeMode
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Clicks through EVERY screen like a user (standing rule: every page is tested) and saves screenshots to
 * Pictures/AppShots: fresh install (intro + guide), sign-in, then sample chats (debug demo, no network): chat list
 * and filters, requests, a chat (send, reply), chat and group info, archive, new chat, QR, new group, starred,
 * Settings in light / dark / pure black, profile, About → 5 taps → Diagnostics, and font scale 1.4 / 2.0.
 * Soft checks: problems are collected with a screenshot and the test fails at the end, so one run shows them all.
 */
@RunWith(AndroidJUnit4::class)
class WalkthroughTest {
    @get:Rule val compose = createEmptyComposeRule()
    @get:Rule val notifications: GrantPermissionRule = GrantPermissionRule.grant(android.Manifest.permission.POST_NOTIFICATIONS)
    private val app get() = ApplicationProvider.getApplicationContext<App>()
    private val inst get() = InstrumentationRegistry.getInstrumentation()
    private lateinit var scenario: ActivityScenario<MainActivity>
    private val problems = mutableListOf<String>()

    private fun log(m: String) = Log.i("Walk", m)
    private fun has(tag: String) = compose.onAllNodesWithTag(tag, useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty()
    private fun problem(what: String) { problems += what; log("PROBLEM $what"); shot("PROBLEM_" + what.replace(Regex("[^A-Za-z0-9_]"), "_").take(40)) }
    private fun waitTag(tag: String, ms: Long = 8_000): Boolean =
        runCatching { compose.waitUntil(ms) { has(tag) } }.isSuccess.also { if (!it) problem("missing $tag") }
    private fun click(tag: String) {
        if (!waitTag(tag)) return
        runCatching { compose.onAllNodesWithTag(tag, useUnmergedTree = true).onFirst().also { n -> runCatching { n.performScrollTo() } }.performClick() }
            .onFailure { problem("click $tag: ${it.message?.take(60)}") }
        compose.waitForIdle()
    }
    private fun settle() { compose.waitForIdle(); Thread.sleep(900); compose.waitForIdle() }
    private fun back() { inst.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK); settle() }
    private fun shell(cmd: String) { inst.uiAutomation.executeShellCommand(cmd).close(); Thread.sleep(600) }

    private var shots = 0
    private fun shot(name: String) {
        runCatching {
            Thread.sleep(400)
            val bmp = inst.uiAutomation.takeScreenshot() ?: return
            val v = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "%03d_%s.png".format(++shots, name))
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/AppShots")
            }
            val r = app.contentResolver
            val uri = r.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, v) ?: return
            r.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            log("shot $name")
        }
    }

    private fun open(route: String) {
        scenario.onActivity { a -> a.startActivity(Intent(a, MainActivity::class.java).putExtra(MainActivity.EXTRA_ROUTE, route).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)) }
        settle()
    }

    @After fun restoreFont() { shell("settings put system font_scale 1.0") }

    @Test fun walkEveryScreen() {
        // fresh install state: setup not done, light theme, nothing stored
        runBlocking { app.repo.leaveDemo(); app.settings.setSetupDone(false); app.settings.setTheme(ThemeMode.LIGHT); app.settings.setPureBlack(false); app.db.clearAllTables() }
        scenario = ActivityScenario.launch(MainActivity::class.java)
        if (has("intro")) shot("intro") // CI disables animations, so the intro is skipped there
        waitTag("step_count", 10_000); shot("setup_1_welcome")
        click("setup_next"); settle(); shot("setup_2_notifications")
        if (!has("allow_notif_done")) problem("notifications not granted in the test")
        click("setup_next"); settle(); shot("setup_3_battery")
        click("setup_next"); settle(); shot("setup_4_done")
        click("setup_next"); settle()

        // signed out → sign-in screen; validation shows errors and sends nothing
        waitTag("submit", 15_000); shot("signin")
        click("submit"); settle(); shot("signin_errors")
        click("auth_mode_1"); settle(); shot("signup")
        click("auth_mode_0"); settle()

        // sample chats (no network): every signed-in screen
        runBlocking { app.repo.enterDemo() }
        waitTag("chat_$C1", 10_000); shot("chats")
        click("filter_unread"); settle(); shot("chats_unread")
        click("filter_groups"); settle(); shot("chats_groups")
        click("filter_all"); settle()
        click("row_requests"); settle(); shot("requests")
        click("chat_$R1"); settle(); waitTag("req_accept"); shot("request_chat")
        open("chats")

        click("chat_$C1"); settle(); waitTag("message_input"); shot("chat_direct")
        compose.onNodeWithTag("message_input").performTextInput("On my way 🚶"); settle(); shot("chat_typing")
        click("send"); settle(); shot("chat_sent_pending")
        compose.onAllNodesWithTag("msg_$M5", useUnmergedTree = true).onFirst().performTouchInput { longClick() }; settle(); shot("chat_menu")
        click("msg_reply"); settle(); shot("chat_reply")
        click("cancel_reply"); settle()
        click("chat_header"); settle(); waitTag("info_mute"); shot("info_direct")
        open("chats")

        click("chat_$G1"); settle(); shot("chat_group")
        click("chat_header"); settle(); waitTag("share_group_link"); shot("info_group")
        open("chats")

        // long-press a chat → archive → archived list → unarchive
        compose.onAllNodesWithTag("chat_$D3", useUnmergedTree = true).onFirst().performTouchInput { longClick() }; settle(); shot("chat_list_menu")
        click("menu_archive"); settle(); waitTag("row_archived"); shot("chats_with_archived")
        click("row_archived"); settle(); shot("archived")
        compose.onAllNodesWithTag("chat_$D3", useUnmergedTree = true).onFirst().performTouchInput { longClick() }; settle()
        click("menu_archive"); settle(); open("chats")

        click("fab_new_chat"); settle(); waitTag("find_input"); shot("find")
        click("find_myqr"); settle(); waitTag("my_qr_image"); shot("my_qr")
        back()
        click("find_new_group"); settle(); waitTag("group_name"); shot("new_group")
        click("create_group"); settle(); shot("new_group_errors")
        open("chats")

        click("tab_starred"); settle(); shot("starred")

        // settings in light, dark, pure black
        click("tab_settings"); settle(); shot("settings_light")
        click("theme_2"); settle(); shot("settings_dark")
        click("pure_black"); settle(); shot("settings_black")
        click("tab_chats"); settle(); shot("chats_black")
        click("chat_$C1"); settle(); shot("chat_black"); open("settings")
        click("pure_black"); click("theme_1"); settle()
        click("open_profile"); settle(); waitTag("edit_name"); shot("profile_edit")
        back()
        click("sign_out"); settle(); shot("sign_out_confirm")
        compose.onNodeWithText(app.getString(R.string.cancel)).performClick(); settle()

        // about → 5 taps on the version → hidden diagnostics
        click("open_about"); settle(); shot("about")
        repeat(5) { click("about_version") }
        settle()
        if (waitTag("diag_export")) shot("diagnostics")
        back(); back()

        // large fonts: main screens at 1.4 and 2.0 (opened by route: the font change recreates the activity),
        // and the VIS8 selected/unselected shots of the longest label
        listOf("1.4", "2.0").forEach { f ->
            shell("settings put system font_scale $f")
            scenario.recreate(); settle()
            listOf("chats", "chat/$C1", "find", "settings", "about").forEach { r -> open(r); shot("font${f}_${r.substringBefore('/')}") }
            open("settings"); click("theme_0"); settle(); shot("font${f}_segment_longest_selected")
            click("theme_1"); settle(); shot("font${f}_segment_longest_unselected")
        }
        shell("settings put system font_scale 1.0")
        open("about"); shot("about_deeplink")
        assertTrue("Walkthrough problems:\n" + problems.joinToString("\n"), problems.isEmpty())
    }

    private companion object {
        const val C1 = "00000000-0000-4000-8000-000000000001"
        const val G1 = "00000000-0000-4000-8000-000000000002"
        const val D3 = "00000000-0000-4000-8000-000000000003"
        const val R1 = "00000000-0000-4000-8000-000000000004"
        const val M5 = "10000000-0000-4000-8000-000000000005"
    }
}
