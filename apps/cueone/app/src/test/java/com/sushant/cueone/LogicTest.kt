package com.sushant.cueone

import com.sushant.cueone.camera.Mic
import com.sushant.cueone.camera.MicKind
import com.sushant.cueone.camera.Mics
import com.sushant.cueone.data.KeyAction
import com.sushant.cueone.data.Logic
import com.sushant.cueone.data.ScriptFile
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun wordsInEveryLanguage() {
        assertEquals(0, Logic.words("  \n "))
        assertEquals(4, Logic.words("Doston, ek  baat\nbatao."))
        assertEquals(5, Logic.words("आज का सवाल सीधा है"))
    }

    @Test fun titleFallsBackToTheFirstLine() {
        assertEquals("My title", Logic.titleOf(" My title ", "text"))
        assertEquals("First line", Logic.titleOf("", "\n\n  First line\nsecond"))
        assertEquals("", Logic.titleOf("", ""))
    }

    @Test fun clocks() {
        assertEquals("0:00", Logic.clock(-3))
        assertEquals("1:52", Logic.clock(112))
        assertEquals("1:02:05", Logic.clock(3_725))
    }

    @Test fun days() {
        val z = ZoneId.of("Asia/Kolkata")
        val now = 1_798_700_000_000L // 31 Dec 2026
        assertEquals(Logic.Day.TODAY, Logic.day(now - 1_000, now, z))
        assertEquals(Logic.Day.YESTERDAY, Logic.day(now - 86_400_000, now, z))
        assertEquals(Logic.Day.OTHER, Logic.day(now - 3 * 86_400_000L, now, z))
        assertEquals("28 Dec", Logic.shortDate(now - 3 * 86_400_000L, now, z))
        assertTrue(Logic.shortDate(now - 400 * 86_400_000L, now, z).endsWith("2025"))
    }

    /** The pace is words a minute, so bigger text moves faster in pixels but takes the same time to read. */
    @Test fun scrollPaceIsReadingPace() {
        val text = List(300) { "shabd" }.joinToString(" ")
        val width = 900f
        val char = 40f
        val line = 110f
        val px = Logic.scrollSpeed(120, text, char, width, line)
        val lines = 300 / (width / (char * 6) - 0.5f)
        val minutes = lines * line / px / 60
        assertEquals(2.5f, minutes, 0.05f)
        assertEquals(px * 2, Logic.scrollSpeed(240, text, char, width, line), 0.01f)
        val bigger = Logic.scrollSpeed(120, text, char * 1.5f, width, line * 1.5f)
        assertTrue(bigger > px)
        assertEquals(0f, Logic.scrollSpeed(120, "", char, width, line), 0f)
        assertTrue("one huge word per line still moves", Logic.scrollSpeed(120, "antarrashtriyakaran", 80f, 300f, line) > 0f)
    }

    @Test fun contrastRule() {
        assertEquals(21.0, Logic.contrast(-1, -0x1000000), 0.01)
        assertTrue(Logic.contrast(0xFF10233A.toInt(), 0xFF3A1420.toInt()) < Logic.EASY_TO_READ)
        assertTrue(Logic.contrast(0xFF000000.toInt(), 0xFFFFE45C.toInt()) > Logic.EASY_TO_READ)
    }

    @Test fun space() {
        assertEquals(0, Logic.minutesLeft(100_000_000, 1080, 30))
        val oneGb = Logic.minutesLeft(Logic.RESERVE_BYTES + 1_000_000_000, 1080, 30)
        assertEquals(6, oneGb)
        assertTrue(Logic.minutesLeft(Logic.RESERVE_BYTES + 1_000_000_000, 2160, 60) < oneGb)
    }

    @Test fun meterBars() {
        assertEquals(0, Logic.bars(0f, 7))
        assertEquals(7, Logic.bars(1f, 7))
        assertTrue(Logic.bars(0.1f, 7) in 3..5)
        assertTrue(Logic.bars(0.02f, 7) < Logic.bars(0.2f, 7))
    }

    @Test fun keysSurviveSaving() {
        val m = mapOf(24 to KeyAction.FASTER, 10_024 to KeyAction.RECORD)
        assertEquals(m, Logic.readKeys(Logic.writeKeys(m)))
        assertEquals(mapOf(24 to KeyAction.PAUSE), Logic.readKeys("24:PAUSE;x:RECORD;25:JUMP;;"))
        assertTrue(Logic.readKeys("").isEmpty())
    }

    @Test fun zoomSteps() {
        assertEquals(2f, Logic.nextZoom(1f, 1f, 8f))
        assertEquals(3f, Logic.nextZoom(2f, 1f, 8f))
        assertEquals(1f, Logic.nextZoom(3f, 1f, 8f))
        assertEquals(0.6f, Logic.nextZoom(3f, 0.6f, 8f))
        assertEquals(1f, Logic.nextZoom(0.6f, 0.6f, 8f))
        assertEquals("a camera without zoom", 1f, Logic.nextZoom(1f, 1f, 1f))
        assertEquals("1×", Logic.zoomLabel(1f))
        assertEquals("0.6×", Logic.zoomLabel(0.6f))
    }

    @Test fun microphoneChoice() {
        val phone = Mic(Mics.PHONE, MicKind.PHONE, "", 1)
        val usb = Mic("WIRED:IC100", MicKind.WIRED, "IC100", 2)
        val bt = Mic("BLUETOOTH:Buds", MicKind.BLUETOOTH, "Buds", 3)
        assertEquals("nothing chosen: plugged-in wins", usb, Mics.choose(listOf(phone, usb, bt), ""))
        assertEquals("Bluetooth is never taken by itself", phone, Mics.choose(listOf(phone, bt), ""))
        assertEquals(phone, Mics.choose(listOf(phone, usb), Mics.PHONE))
        assertEquals("chosen one unplugged", phone, Mics.choose(listOf(phone), usb.key))
    }

    @Test fun textFiles() {
        assertEquals("नमस्ते", ScriptFile.decode("नमस्ते".toByteArray()))
        assertEquals("abc", ScriptFile.decode(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "abc".toByteArray()))
        assertEquals("हिंदी", ScriptFile.decode(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + "हिंदी".toByteArray(Charsets.UTF_16LE)))
        assertEquals("café", ScriptFile.decode("café".toByteArray(charset("windows-1252"))))
        assertEquals("a\n\nb", ScriptFile.tidy("a \r\n\r\n\r\n\r\nb\n\n"))
        assertFalse(ScriptFile.tidy("x\u0000y").contains('\u0000'))
    }
}
