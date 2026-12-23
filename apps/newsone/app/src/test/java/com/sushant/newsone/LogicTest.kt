package com.sushant.newsone

import com.sushant.newsone.data.AffairsCloudReader
import com.sushant.newsone.data.BugReport
import com.sushant.newsone.data.CardGen
import com.sushant.newsone.data.Dedupe
import com.sushant.newsone.data.DrishtiReader
import com.sushant.newsone.data.Extract
import com.sushant.newsone.data.FetchSchedule
import com.sushant.newsone.data.Leitner
import com.sushant.newsone.data.McqGen
import com.sushant.newsone.data.Mistakes
import com.sushant.newsone.data.Retention
import com.sushant.newsone.data.StaticGk
import com.sushant.newsone.data.Streak
import com.sushant.newsone.data.Text
import com.sushant.newsone.data.Topics
import com.sushant.newsone.data.WeeklyBackup
import com.sushant.newsone.data.delayMinutes
import com.sushant.newsone.ui.components.timeLabel
import java.time.DayOfWeek
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {
    @Test fun topicsFromKeywordsAndSections() {
        assertTrue(Topics.BANKING in Topics.tag("RBI keeps the repo rate unchanged at 5.25%"))
        assertTrue(Topics.BIHAR in Topics.tag("Patna gets a new metro line"))
        assertEquals(Topics.APPOINTMENTS, Topics.tag("Meera Iyer appointed as Chairperson of SEBI", Topics.APPOINTMENTS).first())
        assertEquals(Topics.NATIONAL, Topics.tag("Something with no keywords at all").first())
        assertEquals(Topics.INTERNATIONAL, Topics.fromSection("INTERNATIONAL AFFAIRS"))
        assertEquals(Topics.NATIONAL, Topics.fromSection("NATIONAL AFFAIRS"))
        assertEquals(Topics.APPOINTMENTS, Topics.fromSection("APPOINTMENTS & RESIGNATIONS"))
        assertEquals(Topics.DAYS, Topics.fromSection("IMPORTANT DAYS"))
        assertTrue(Topics.tag("x").size <= 3)
    }

    @Test fun duplicatesMatchSimilarTitlesWithinTwoDays() {
        assertTrue(Dedupe.isSame("RBI keeps repo rate unchanged at 5.25%", 100, "RBI keeps the repo rate unchanged at 5.25 per cent", 101))
        assertFalse(Dedupe.isSame("RBI keeps repo rate unchanged at 5.25%", 100, "RBI keeps repo rate unchanged at 5.25%", 104))
        assertFalse(Dedupe.isSame("Bihar cabinet approves health centres", 100, "India wins Junior Hockey World Cup", 100))
    }

    @Test fun oneLinerUsesHeadlineOrFirstSentence() {
        assertEquals("RBI keeps the repo rate unchanged at 5.25%", Text.oneLiner("RBI keeps the repo rate unchanged at 5.25%.", "body"))
        val short = Text.oneLiner("Repo rate", "The Monetary Policy Committee kept the repo rate at 5.25 per cent on Friday. More text follows here.")
        assertTrue(short.startsWith("The Monetary Policy Committee"))
    }

    @Test fun keyFactsKeepLabelledAndNumericLines() {
        val f = Text.keyFacts(listOf("Repo rate: 5.25%", "short", "Stance: neutral", "A sentence without a number or label"))
        assertEquals(listOf("Repo rate: 5.25%", "Stance: neutral"), f)
    }

    @Test fun extractionFindsAppointmentsRanksWinnersDays() {
        val who = Extract.all("Meera Iyer appointed as Chairperson of SEBI", listOf(Topics.APPOINTMENTS)).first { it.kind == Extract.WHO }
        assertEquals("Meera Iyer", who.value)
        assertTrue(who.key.startsWith("Chairperson"))
        val rank = Extract.all("India ranked 39th in the Global Innovation Index 2026", listOf(Topics.REPORTS)).first { it.kind == Extract.NUMBER }
        assertEquals("India · 39th", rank.value)
        val win = Extract.all("India win the Hockey Junior World Cup, beating Germany", listOf(Topics.SPORTS)).first { it.kind == Extract.SPORT }
        assertEquals("India", win.value)
        val day = Extract.all("World Soil Day is observed on 5 December every year", listOf(Topics.DAYS)).first { it.kind == Extract.DAY }
        assertEquals("5 December", day.value)
        assertTrue(Extract.all("RBI changes the repo rate", listOf(Topics.BANKING)).any { it.kind == Extract.THREAD && it.key == "repo rate" })
    }

    @Test fun mcqNeedsThreeRealDistractors() {
        val f = Extract.Found(Extract.WHO, "Chairperson of SEBI", "Meera Iyer")
        assertNull(McqGen.fromExtract(f, listOf("A", "B"), Topics.APPOINTMENTS, "", 1))
        val g = McqGen.fromExtract(f, listOf("A", "B", "C", "Meera Iyer"), Topics.APPOINTMENTS, "", 1)
        assertNotNull(g)
        g!!
        assertEquals(4, g.options.size)
        assertEquals("Meera Iyer", g.options[g.answer])
        assertEquals(4, g.options.toSet().size)
    }

    @Test fun rankQuestionHasNearbyOrdinals() {
        val g = McqGen.numberQuestion("India", "39th", "Global Innovation Index", Topics.REPORTS, "", 3)!!
        assertEquals("39th", g.options[g.answer])
        assertEquals(4, g.options.toSet().size)
        assertEquals("21st", McqGen.ordinal(21))
        assertEquals("12th", McqGen.ordinal(12))
        assertEquals("103rd", McqGen.ordinal(103))
    }

    @Test fun factLinesBecomeNumberMcqs() {
        val g = McqGen.fromFact("Cabinet approves rural health mission", "Outlay: Rs 2,000 crore", Topics.SCHEMES, 7)!!
        assertEquals("Outlay: Rs 2,000 crore".substringAfter(": "), g.options[g.answer])
        assertEquals(4, g.options.toSet().size)
        assertTrue(g.options.all { it.startsWith("Rs ") && it.endsWith(" crore") })
        assertTrue(g.question.endsWith("what is the outlay?"))
        val y = McqGen.fromFact("Scheme extended", "Valid till: March 2028", Topics.SCHEMES, 3)!!
        assertTrue(y.options.all { it.startsWith("March 20") })
        assertNull(McqGen.fromFact("x", "Stance: neutral", Topics.ECONOMY, 1))
        val f = McqGen.fromFact("Mission approved", "The mission will cover 1,200 villages in Bihar.", Topics.BIHAR, 5)!!
        assertTrue(f.question.startsWith("Fill in the blank: The mission will cover ____ villages"))
        assertEquals("1,200", f.options[f.answer])
        assertEquals("12,34,567", McqGen.indian(1234567))
        assertEquals("2,000", McqGen.indian(2000))
    }

    @Test fun qaListBecomesMcq() {
        val g = McqGen.fromQa("Who is the new chairperson of the board?", "A", listOf("A", "B", "C", "D"), Topics.APPOINTMENTS, 5)!!
        assertEquals("A", g.options[g.answer])
    }

    @Test fun flashcardsBlankNumbersOrAskWho() {
        assertTrue(CardGen.make("Bihar approves 1,200 new health sub-centres", emptyList()).front.contains("____"))
        val who = CardGen.make("Meera Iyer appointed as Chairperson of SEBI", listOf(Extract.Found(Extract.WHO, "Chairperson of SEBI", "Meera Iyer")))
        assertTrue(who.front.startsWith("Who"))
    }

    @Test fun flashcardsSkipYearsAndUseAcronyms() {
        val c = CardGen.make("RBI issues Secondary Market Directions, 2026", emptyList())
        assertTrue(c.front.startsWith("____ issues"))
        assertEquals("GDP grew ____ in Q2 of 2026", CardGen.make("GDP grew 8.2% in Q2 of 2026", emptyList()).front)
    }

    @Test fun whoPostStopsAtSentenceEnd() {
        val f = Extract.all("Nisha Verma appointed as Managing Director of NABARD. The bank's board approved the appointment.", listOf(Topics.APPOINTMENTS)).first { it.kind == Extract.WHO }
        assertEquals("Managing Director of NABARD", f.key)
    }

    @Test fun hindiItemsAreDetected() {
        assertTrue(com.sushant.newsone.data.Lang.isMostlyHindi("प्रधानमंत्री ने वाराणसी में नारी सम्मान कार्यक्रम में भाग लिया"))
        assertFalse(com.sushant.newsone.data.Lang.isMostlyHindi("PM attends Nari Samman programme in Varanasi"))
    }

    @Test fun leitnerBoxes() {
        assertEquals(1, Leitner.next(0, true))
        assertEquals(0, Leitner.next(3, false))
        assertEquals(4, Leitner.next(4, true))
        assertEquals(16, Leitner.dueIn(4))
    }

    @Test fun mistakesLeaveAfterTwoRightInARow() {
        var s = 0
        s = Mistakes.afterAnswer(s, true)
        assertFalse(Mistakes.cleared(s))
        s = Mistakes.afterAnswer(s, false)
        assertEquals(0, s)
        s = Mistakes.afterAnswer(Mistakes.afterAnswer(s, true), true)
        assertTrue(Mistakes.cleared(s))
    }

    @Test fun streakCountsReadOrQuizDays() {
        assertEquals(3, Streak.days(setOf(8L, 9L, 10L), 10))
        assertEquals(2, Streak.days(setOf(8L, 9L), 10)) // today not studied yet: streak not shown broken
        assertEquals(0, Streak.days(setOf(5L), 10))
    }

    @Test fun retentionCutoff() {
        assertNull(Retention.cutoffDay(1000, null))
        assertEquals(910L, Retention.cutoffDay(1000, 90))
    }

    @Test fun scheduleSlots() {
        val morning = LocalDateTime.of(2026, 12, 12, 6, 0)
        assertEquals(FetchSchedule.MORNING to 90L, FetchSchedule.nextSlot(morning))
        val noon = LocalDateTime.of(2026, 12, 12, 12, 0)
        assertEquals(FetchSchedule.NIGHT, FetchSchedule.nextSlot(noon).first)
        assertEquals(1L, delayMinutes(LocalDateTime.of(2026, 12, 12, 20, 59), 21 * 60))
        val sat = LocalDateTime.of(2026, 12, 12, 10, 0)
        assertEquals(DayOfWeek.SATURDAY, sat.dayOfWeek)
        assertEquals((24 + 12) * 60L, WeeklyBackup.delayToSunday(sat))
    }

    @Test fun staticGkMatchesKeywords() {
        assertTrue(StaticGk.forText("RBI policy").any { it.contains("1935") })
        assertTrue(StaticGk.forText("nothing relevant here").isEmpty())
    }

    @Test fun timeLabels() {
        assertEquals("8:00 PM", timeLabel(20 * 60))
        assertEquals("12:05 AM", timeLabel(5))
    }

    @Test fun affairsCloudDailyPostSplitsIntoItems() {
        val html = """
            <p style="text-align: center;"><span style="color: #ff0000;"><strong>NATIONAL AFFAIRS</strong></span></p>
            <p><span style="color: #0000ff;"><b>Cabinet Approves New Health Mission for Rural Districts</b></span><br />The Union Cabinet approved a new mission.</p>
            <ul><li style="font-weight: 400;"><span style="font-weight: 400;">Outlay: Rs 2,000 crore</span></li><li><span>Duration: 5 years</span></li></ul>
            <p style="text-align: center;"><span style="color: #ff0000;"><strong>SPORTS</strong></span></p>
            <p><span style="color: #0000ff;"><b>India Wins Junior Hockey World Cup in Chennai Final</b></span><br />India beat Germany 3-1.</p>
            <table width="681"><tr><td>summary</td></tr></table>
        """.trimIndent()
        val items = AffairsCloudReader.splitDaily(html, "https://example.org/ca", 100, 0)
        assertEquals(2, items.size)
        assertEquals(Topics.NATIONAL, items[0].hint)
        assertEquals(listOf("Outlay: Rs 2,000 crore", "Duration: 5 years"), items[0].facts)
        assertEquals(Topics.SPORTS, items[1].hint)
        assertTrue(items[1].body.contains("Germany"))
    }

    @Test fun affairsCloudSkipsTableBeforeFirstHeadline() {
        val html = """
            <table><tr><td><p>Index table</p></td></tr></table>
            <p style="text-align: center;"><span style="color: #ff0000;"><strong>BANKING &amp; FINANCE</strong></span></p>
            <p><span style="color: #0000ff;"><b>RBI Keeps Repo Rate Unchanged at 5.25 Percent in December Policy</b></span><br /><span style="font-weight: 400;">The MPC voted to hold.</span></p>
            <div class="amp-table"><table><tr><td>summary</td></tr></table></div>
        """.trimIndent()
        val items = AffairsCloudReader.splitDaily(html, "https://example.org/ca", 100, 0)
        assertEquals(1, items.size)
        assertEquals(Topics.BANKING, items[0].hint)
        assertTrue(items[0].body.contains("MPC"))
    }

    @Test fun rssTitlesLoseHtmlTags() {
        val xml = "<rss><channel><item><title>34&lt;sup&gt;th&lt;/sup&gt; Meeting of the FSDC Sub-Committee</title><link>https://example.org/1</link><pubDate>Tue, 22 Dec 2026 10:00:00 +0530</pubDate></item></channel></rss>"
        val e = com.sushant.newsone.data.Rss.parse(xml)
        assertEquals("34th Meeting of the FSDC Sub-Committee", e[0].title)
    }

    @Test fun affairsCloudQaList() {
        val html = "<ol><li>Who has been named the new head of the board? <strong>Meera Iyer</strong><br /><strong>Content- </strong>PDF</li><li>Short <strong>x</strong></li></ol>"
        val qa = AffairsCloudReader.qaList(html, "GA Questions", 100)
        assertEquals(1, qa.size)
        assertEquals("Meera Iyer", qa[0].answer)
    }

    @Test fun drishtiPageSplitsOnHeadlinesNotSubheads() {
        val html = """
            <html><body><div>
            <h2><a href="https://example.org/a">Bihar Plans Two Nuclear Power Plants</a></h2>
            <h2>Why in News?</h2><p>The state government announced plans for two plants in Banka and Siwan districts.</p>
            <h2>Key Points</h2><ul><li>Capacity: 2 x 700 MW</li><li>Districts: Banka, Siwan</li></ul>
            <h2>Barabar Caves Added to UNESCO Tentative List</h2><p>The ancient rock-cut caves in Jehanabad were added to the list this week.</p>
            </div></body></html>
        """.trimIndent()
        val items = DrishtiReader.splitPage(html, "https://example.org/day", 100, Topics.BIHAR)
        assertEquals(2, items.size)
        assertEquals("https://example.org/a", items[0].url)
        assertEquals(listOf("Capacity: 2 x 700 MW", "Districts: Banka, Siwan"), items[0].facts)
        assertEquals(Topics.BIHAR, items[1].hint)
    }

    @Test fun bugReportHasTheBasics() {
        val r = BugReport.build(BugReport.Facts("NewsOne", "1.0.0", 1, "16", 36, "Pixel", 1f, 360, 800, "LIGHT", false, emptyMap(), "", "", "now"))
        assertTrue(r.contains("NewsOne"))
        assertTrue(r.contains("1.0.0"))
    }
}
