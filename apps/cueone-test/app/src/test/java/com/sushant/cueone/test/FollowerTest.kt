package com.sushant.cueone.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowerTest {
    private val script = "Phone mein message aata hai: \"Storage full.\" Aap 500 photos delete karte ho, do-chaar videos uda dete ho. " +
        "Phir storage check karte ho, aur number hila bhi nahi. To delete kiya hua data gaya kahan? " +
        "Pehla, Gallery ka Trash khali karo. Doosra, file manager ka Trash. Teesra, WhatsApp ki settings mein jao."

    private fun Follower.next() = words.getOrNull(pos)?.let { script.substring(it.start, it.end) }

    @Test fun latinAndDevanagariGiveTheSameKey() {
        listOf("phone" to "फोन", "mein" to "में", "message" to "मैसेज", "storage" to "स्टोरेज", "photo" to "फोटो", "delete" to "डिलीट",
            "kiya" to "किया", "nahi" to "नहीं", "gallery" to "गैलरी", "copy" to "कॉपी", "khali" to "खाली", "trash" to "ट्रैश",
            "manager" to "मैनेजर", "aap" to "आप", "karte" to "करते", "pehla" to "पहला", "check" to "चेक", "comment" to "कमेंट")
            .forEach { (a, b) -> assertTrue("$a=${Sound.key(a)} $b=${Sound.key(b)}", Sound.same(Sound.key(a), Sound.key(b)) >= 0.75) }
    }

    @Test fun followsHindiRecognitionOfARomanScript() {
        val f = Follower(script)
        f.heard("फोन"); f.heard("फोन में मैसेज"); f.heard("फोन में मैसेज आता है स्टोरेज फुल")
        assertEquals("Aap", f.next())
        f.heard("आप पांच सौ फोटोज डिलीट करते हो")
        assertEquals("do-chaar", f.next())
    }

    @Test fun offScriptWordsDoNotMoveIt() {
        val f = Follower(script)
        f.heard("फोन में मैसेज आता है"); val p = f.pos
        assertFalse(f.heard("अरे रुको भाई मौसम कितना अच्छा लग रहा")); assertEquals(p, f.pos)
        f.heard("आप पांच सौ फोटोज डिलीट करते हो"); assertEquals("do-chaar", f.next())
    }

    @Test fun repeatingALineStaysPut() {
        val f = Follower(script)
        f.heard("फोन में मैसेज आता है स्टोरेज फुल"); val p = f.pos
        f.heard("फोन में मैसेज"); f.heard("फोन में मैसेज आता है स्टोरेज फुल"); assertEquals(p, f.pos)
    }

    @Test fun repeatedWordsPickTheNearestPlace() {
        val f = Follower(script)
        f.moveTo(f.words.indexOfFirst { script.startsWith("Pehla", it.start) })
        f.heard("पहला गैलरी का ट्रैश"); assertEquals("khali", f.next())
        f.heard("पहला गैलरी का ट्रैश खाली करो"); assertEquals("Doosra,", f.next())
    }

    @Test fun skippingALineCatchesUp() {
        val f = Follower(script)
        f.heard("फिर स्टोरेज चेक करते हो"); assertEquals("aur", f.next())
    }

    @Test fun englishRecognitionWorksToo() {
        val f = Follower(script)
        f.heard("phone mein message aata hai storage full"); assertEquals("Aap", f.next())
    }

    @Test fun catchesUpAfterABadlyHeardStretch() {
        val f = Follower(script)
        f.heard("फोन में"); f.heard("फोन में मैं से जाता है"); f.heard("फूल था"); f.heard("सौ फोटो डिलीट हो")
        assertEquals("do-chaar", f.next())
    }

    @Test fun oneCommonWordFarAheadDoesNotJump() {
        val f = Follower(script); f.heard("फोन में")
        assertFalse(f.heard("अच्छा तो सुनो नंबर")); assertFalse(f.heard("हां ये है")); assertEquals(2, f.pos)
    }
}
