package com.sushant.newsone.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/** One fetched news item before it is saved. [hint] = topic from the site's own section heading. */
data class RawItem(
    val url: String,
    val title: String,
    val body: String,
    val facts: List<String> = emptyList(),
    val day: Long,
    val publishedAt: Long = 0,
    val hint: String? = null,
    val imageUrls: List<String> = emptyList(),
    val oneLinerOnly: Boolean = false,
)

/** A question with its answer from a site's GA list (options are built from the other answers). */
data class RawQa(val question: String, val answer: String, val group: String, val day: Long)

data class SourceResult(val items: List<RawItem>, val qas: List<RawQa> = emptyList())

/**
 * Every source is its own reader, so one site changing its pages never stops the others. Each reader's selectors
 * live in its own object: a site redesign is a one-file fix.
 */
interface SourceReader {
    val id: String
    val name: String

    /** Items published on or after [sinceDay] (epoch day). */
    suspend fun fetch(sinceDay: Long): SourceResult

    /** One whole month (Download a month); readers that only have recent feeds return what they have. */
    suspend fun fetchMonth(year: Int, month: Int): SourceResult = fetch(LocalDate.of(year, month, 1).toEpochDay())
}

object Sources {
    val readers: List<SourceReader> = listOf(PibReader, RbiReader, AffairsCloudReader, Adda247Reader, DrishtiReader)
    fun byId(id: String) = readers.firstOrNull { it.id == id }
    fun name(id: String) = byId(id)?.name ?: id
}

/** Plain HTTP GET with a phone browser's user agent (some sites refuse unknown clients). */
object Http {
    private const val UA = "Mozilla/5.0 (Linux; Android 16; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0 Mobile Safari/537.36"
    private const val TIMEOUT = 20_000
    const val MAX_BYTES = 6 * 1024 * 1024

    fun get(url: String, accept: String = "*/*"): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT
            c.readTimeout = TIMEOUT
            c.instanceFollowRedirects = true
            c.setRequestProperty("User-Agent", UA)
            c.setRequestProperty("Accept", accept)
            c.setRequestProperty("Accept-Language", "en-IN,en;q=0.9")
            val code = c.responseCode
            if (code !in 200..299) throw IOException("HTTP $code")
            return c.inputStream.use { s ->
                val bytes = s.readNBytesCompat(MAX_BYTES)
                String(bytes, Charsets.UTF_8)
            }
        } finally {
            c.disconnect()
        }
    }

    /** Session cookies (PIB remembers the chosen language in one). Installed once, in memory only. */
    fun useCookies() {
        if (java.net.CookieHandler.getDefault() == null) java.net.CookieHandler.setDefault(java.net.CookieManager())
    }

    fun bytes(url: String, max: Int): ByteArray? = runCatching {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT
            c.readTimeout = TIMEOUT
            c.setRequestProperty("User-Agent", UA)
            if (c.responseCode !in 200..299) return null
            if (c.contentLengthLong > max) return null
            c.inputStream.use { it.readNBytesCompat(max + 1) }.takeIf { it.size <= max }
        } finally {
            c.disconnect()
        }
    }.getOrNull()

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        while (out.size() < max) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, minOf(n, max - out.size()))
        }
        return out.toByteArray()
    }
}

/** Shared parsing helpers. */
internal object Html {
    fun text(e: Element?): String = Text.clean(e?.text().orEmpty())

    /** The element holding most paragraph text (a generic article finder for pages without a known layout). */
    fun mainBlock(doc: Document): Element {
        doc.select("script, style, nav, header, footer, aside, form, noscript, iframe").remove()
        var best: Element = doc.body()
        var bestLen = 0
        for (e in doc.select("article, main, div, section")) {
            val len = e.select("> p, > div > p, > ul > li").sumOf { it.text().length }
            if (len > bestLen) { bestLen = len
                best = e }
        }
        return best
    }

    /** Paragraph text and bullet facts from a block. */
    fun bodyAndFacts(block: Element): Pair<String, List<String>> {
        val paras = block.select("p").map { text(it) }.filter { it.length > 30 }
        val bullets = block.select("li").map { text(it) }.filter { it.length > 8 }
        return (paras.take(12).joinToString("\n\n")) to Text.keyFacts(bullets)
    }

    fun images(block: Element, base: String): List<String> =
        block.select("img[src]").map { it.absUrl("src").ifEmpty { it.attr("src") } }
            .filter { it.startsWith("http") && !it.contains("logo", true) && !it.contains("icon", true) && !it.endsWith(".svg") }
            .distinct().take(3)

    fun dayOf(epochMs: Long): Long = java.time.Instant.ofEpochMilli(epochMs).atZone(ZoneId.of("Asia/Kolkata")).toLocalDate().toEpochDay()
}

/** RSS 2.0 reader (PIB, RBI, Adda247 feed). */
internal object Rss {
    data class Entry(val title: String, val link: String, val description: String, val pubMs: Long, val content: String)

    private val rfc = DateTimeFormatter.RFC_1123_DATE_TIME

    fun parse(xml: String): List<Entry> {
        val doc = Jsoup.parse(xml, "", Parser.xmlParser())
        return doc.select("item").map { node ->
            val pub = node.selectFirst("pubDate")?.text().orEmpty()
            val ms = parseDate(pub)
            Entry(
                title = Text.clean(Jsoup.parse(node.selectFirst("title")?.text().orEmpty()).text()),
                link = Text.clean(node.selectFirst("link")?.text().orEmpty()),
                description = node.selectFirst("description")?.text().orEmpty(),
                pubMs = ms,
                content = node.getElementsByTag("content:encoded").firstOrNull()?.text().orEmpty(),
            )
        }
    }

    fun parseDate(s: String): Long {
        if (s.isBlank()) return System.currentTimeMillis()
        return runCatching { ZonedDateTime.parse(s.trim(), rfc).toInstant().toEpochMilli() }.getOrElse {
            runCatching { ZonedDateTime.parse(s.trim().replace(" GMT", " +0000"), rfc).toInstant().toEpochMilli() }.getOrDefault(System.currentTimeMillis())
        }
    }
}

/** Press Information Bureau: English press releases (RSS), full text from each release page. */
object PibReader : SourceReader {
    override val id = "pib"
    override val name = "PIB"

    // Lang=1 is English; PIB keeps the language in a session cookie, so the English page is visited first
    private val FEEDS = listOf(
        "https://www.pib.gov.in/RssMain.aspx?ModId=6&Lang=1&Regid=3&reg=3&lang=1",
        "https://pib.gov.in/RssMain.aspx?ModId=6&Lang=1&Regid=3",
        "https://pib.gov.in/RssMain.aspx?ModId=6&Lang=2&Regid=3",
    )
    private const val ENGLISH_HOME = "https://www.pib.gov.in/allRel.aspx?reg=3&lang=1"
    private const val MAX = 40

    override suspend fun fetch(sinceDay: Long): SourceResult {
        Http.useCookies()
        runCatching { Http.get(ENGLISH_HOME) }
        var entries = emptyList<Rss.Entry>()
        for (f in FEEDS) {
            entries = Rss.parse(Http.get(f, "application/rss+xml, application/xml, text/xml"))
            val hindi = entries.count { Lang.isMostlyHindi(it.title) }
            android.util.Log.i(Diagnostics.TAG, "pib feed entries=${entries.size} hindi=$hindi first=${entries.firstOrNull()?.title?.take(40)}")
            if (entries.isNotEmpty() && hindi * 2 < entries.size) break
        }
        entries = entries.filterNot { Lang.isMostlyHindi(it.title) }
        val items = entries.filter { Html.dayOf(it.pubMs) >= sinceDay }.take(MAX).map { e ->
            val (body, facts, imgs) = runCatching {
                val doc = Jsoup.parse(Http.get(english(e.link)), e.link)
                val block = doc.selectFirst("div.innner-page-main-about-us-content-right-part, div#PdfDiv, div.ReleaseContent") ?: Html.mainBlock(doc)
                val bf = Html.bodyAndFacts(block)
                Triple(bf.first, bf.second, Html.images(block, e.link))
            }.getOrElse { Triple(Text.clean(Jsoup.parse(e.description).text()), emptyList(), emptyList()) }
            RawItem(e.link, e.title, body, facts, Html.dayOf(e.pubMs), e.pubMs, imageUrls = imgs)
        }
        return SourceResult(items)
    }

    private fun english(link: String) = if ("lang=" in link) link else link + (if ('?' in link) "&" else "?") + "reg=3&lang=1"
}

/** Reserve Bank of India press releases (RSS). */
object RbiReader : SourceReader {
    override val id = "rbi"
    override val name = "RBI"
    private const val FEED = "https://rbi.org.in/pressreleases_rss.xml"

    override suspend fun fetch(sinceDay: Long): SourceResult {
        val entries = Rss.parse(Http.get(FEED, "application/rss+xml, application/xml, text/xml"))
        val items = entries.filter { Html.dayOf(it.pubMs) >= sinceDay }.take(25).map { e ->
            val desc = Text.clean(Jsoup.parse(e.description).text())
            val body = runCatching {
                val doc = Jsoup.parse(Http.get(e.link), e.link)
                Html.bodyAndFacts(doc.selectFirst("table.tablebg, div#example-min, td.tablecontent2") ?: Html.mainBlock(doc))
            }.getOrNull()
            RawItem(e.link, e.title, body?.first?.ifBlank { desc } ?: desc, body?.second.orEmpty(), Html.dayOf(e.pubMs), e.pubMs, hint = Topics.BANKING)
        }
        return SourceResult(items)
    }
}

/**
 * AffairsCloud (WordPress): daily "Current Affairs <date>" posts through /wp-json/. Inside a post: section headings
 * are centred red paragraphs; each item's headline is bold blue text at the start of a paragraph; bullets follow
 * as <ul>. "GA Questions" posts give question + bold answer lists (used for MCQs). Posts titled "One Liner" give
 * one-liner-only items.
 */
object AffairsCloudReader : SourceReader {
    override val id = "affairscloud"
    override val name = "AffairsCloud"
    private const val API = "https://affairscloud.com/wp-json/wp/v2/posts"
    private val json = Json { ignoreUnknownKeys = true }
    private val iso = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    override suspend fun fetch(sinceDay: Long): SourceResult {
        val after = LocalDate.ofEpochDay(sinceDay).atStartOfDay().format(iso)
        return read("$API?per_page=20&after=$after&_fields=id,date,title,link,content")
    }

    override suspend fun fetchMonth(year: Int, month: Int): SourceResult {
        val start = LocalDate.of(year, month, 1)
        val end = start.plusMonths(1)
        val all = mutableListOf<RawItem>()
        val qas = mutableListOf<RawQa>()
        for (page in 1..4) {
            val r = runCatching {
                read("$API?per_page=40&page=$page&after=${start.atStartOfDay().format(iso)}&before=${end.atStartOfDay().format(iso)}&_fields=id,date,title,link,content")
            }.getOrNull() ?: break
            if (r.items.isEmpty() && r.qas.isEmpty()) break
            all += r.items
            qas += r.qas
        }
        return SourceResult(all, qas)
    }

    private fun read(url: String): SourceResult {
        val arr: JsonArray = json.parseToJsonElement(Http.get(url, "application/json")).jsonArray
        val items = mutableListOf<RawItem>()
        val qas = mutableListOf<RawQa>()
        for (p in arr) {
            val o = p.jsonObject
            val title = Text.clean(Jsoup.parse(o["title"]?.jsonObject?.get("rendered")?.jsonPrimitive?.contentOrNull.orEmpty()).text())
            val link = o["link"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val html = o["content"]?.jsonObject?.get("rendered")?.jsonPrimitive?.contentOrNull.orEmpty()
            val date = o["date"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val day = runCatching { java.time.LocalDateTime.parse(date, iso).toLocalDate().toEpochDay() }.getOrDefault(today())
            val pub = runCatching { java.time.LocalDateTime.parse(date, iso).atZone(ZoneId.of("Asia/Kolkata")).toInstant().toEpochMilli() }.getOrDefault(0L)
            val low = title.lowercase(Locale.ROOT)
            when {
                low.startsWith("current affairs") && "quiz" !in low && "pdf" !in low -> {
                    val got = splitDaily(html, link, day, pub)
                    android.util.Log.i(Diagnostics.TAG, "affairscloud '$title' html=${html.length} items=${got.size}")
                    items += got
                }

                "ga questions" in low || "gk questions" in low -> qas += qaList(html, title, day)

                "one liner" in low -> items += oneLiners(html, link, day, pub)
            }
        }
        return SourceResult(items, qas)
    }

    /** Pure: one daily post → items. Public for unit tests. */
    fun splitDaily(html: String, link: String, day: Long, pub: Long): List<RawItem> {
        val doc = Jsoup.parseBodyFragment(html, link)
        val out = mutableListOf<RawItem>()
        var section: String? = null
        var title: String? = null
        val body = StringBuilder()
        val facts = mutableListOf<String>()
        val imgs = mutableListOf<String>()
        var n = 0
        fun flush() {
            val t = title ?: return
            n++
            out += RawItem("$link#$n", t, body.toString().trim(), Text.keyFacts(facts), day, pub, section, imgs.toList())
            title = null
            body.setLength(0)
            facts.clear()
            imgs.clear()
        }
        for (el in doc.select("p, ul, table")) {
            if (el.tagName() == "table") {
                // the closing summary table repeats the headlines; a table before the first headline is skipped
                if (out.isNotEmpty() || title != null) break else continue
            }
            if (el.parents().any { it.tagName() == "table" }) continue
            if (el.tagName() == "ul") {
                if (title != null && el.parents().none { it.tagName() == "ul" }) facts += el.select("li").map { Html.text(it) }
                continue
            }
            val style = el.attr("style")
            val red = el.selectFirst("span[style*=ff0000] strong, span[style*=ff0000] b, span[style*=FF0000] strong")
            if (style.contains("center") && red != null) {
                flush()
                section = Topics.fromSection(Html.text(red))
                continue
            }
            val head = el.selectFirst("span[style*=0000ff] b, span[style*=0000ff] strong, span[style*=0000FF] b")
            if (head != null && el.text().startsWith(head.text().take(12))) {
                flush()
                title = Html.text(head).trimEnd(':', ' ')
                val rest = Text.clean(el.text().removePrefix(head.text()))
                if (rest.isNotEmpty()) body.append(rest).append("\n\n")
                el.select("img[src]").forEach { imgs += it.absUrl("src") }
                continue
            }
            if (title != null) {
                val t = Html.text(el)
                if (t.isNotEmpty()) body.append(t).append("\n\n")
                el.select("img[src]").forEach { imgs += it.absUrl("src") }
            }
        }
        flush()
        return out.filter { it.title.length > 12 }
    }

    /** Pure: "GA Questions" list → question + answer pairs. */
    fun qaList(html: String, group: String, day: Long): List<RawQa> {
        val doc = Jsoup.parseBodyFragment(html)
        return doc.select("ol > li").mapNotNull { li ->
            val ans = li.selectFirst("strong, b") ?: return@mapNotNull null
            val answer = Html.text(ans)
            if (answer.startsWith("Content") || answer.length > 60) return@mapNotNull null
            val q = Text.clean(li.text().substringBefore(ans.text()).ifBlank { li.ownText() })
            if (q.length < 10) null else RawQa(q.trimEnd(' ', '–', '-', ':'), answer, group, day)
        }
    }

    private fun oneLiners(html: String, link: String, day: Long, pub: Long): List<RawItem> {
        val doc = Jsoup.parseBodyFragment(html, link)
        return doc.select("li, p").map { Html.text(it) }.filter { it.length in 30..260 }.distinct().mapIndexed { i, t ->
            RawItem("$link#ol$i", t, "", emptyList(), day, pub, oneLinerOnly = true)
        }
    }
}

/** Adda247 current affairs (WordPress RSS feed); best effort, one article = one item. */
object Adda247Reader : SourceReader {
    override val id = "adda247"
    override val name = "Adda247"
    private const val FEED = "https://currentaffairs.adda247.com/feed/"

    override suspend fun fetch(sinceDay: Long): SourceResult {
        val xml = runCatching { Http.get(FEED, "application/rss+xml, application/xml, text/xml") }.getOrElse { e ->
            // the feed sits behind a bot check; the category page's own feed is tried once before giving up
            android.util.Log.i(Diagnostics.TAG, "adda247 feed blocked: ${e.message}")
            Http.get("https://currentaffairs.adda247.com/category/current-affairs/feed/", "application/rss+xml, application/xml, text/xml")
        }
        val entries = Rss.parse(xml)
        android.util.Log.i(Diagnostics.TAG, "adda247 feed bytes=${xml.length} entries=${entries.size} first=${entries.firstOrNull()?.title?.take(40)}")
        if (entries.isEmpty()) throw java.io.IOException("Page layout changed")
        val items = entries.filter { Html.dayOf(it.pubMs) >= sinceDay }.take(30).map { e ->
            val html = e.content.ifBlank { e.description }
            val doc = Jsoup.parseBodyFragment(html, e.link)
            val (body, facts) = Html.bodyAndFacts(doc.body())
            RawItem(e.link, e.title, body.ifBlank { Text.clean(doc.text()) }, facts, Html.dayOf(e.pubMs), e.pubMs, imageUrls = Html.images(doc.body(), e.link))
        }
        return SourceResult(items)
    }
}

/**
 * Drishti IAS: national news analysis (…/news-analysis/DD-MM-YYYY) and the Bihar State PCS page
 * (…/statepcs/DD-MM-YYYY/bihar). Each news item starts with an H2 headline; "Why in News?" / "Key Points" H2s
 * are parts of the item above, not new items.
 */
object DrishtiReader : SourceReader {
    override val id = "drishti"
    override val name = "Drishti IAS"
    private val fmt = DateTimeFormatter.ofPattern("dd-MM-yyyy")
    private const val NEWS = "https://www.drishtiias.com/current-affairs-news-analysis-editorials/news-analysis/"
    private const val BIHAR = "https://www.drishtiias.com/statepcs/%s/bihar"
    private val parts = setOf("why in news", "key points", "key point", "source", "read more", "conclusion")

    override suspend fun fetch(sinceDay: Long): SourceResult {
        val end = today()
        val days = (maxOf(sinceDay, end - 7)..end)
        return readDays(days)
    }

    override suspend fun fetchMonth(year: Int, month: Int): SourceResult {
        val start = LocalDate.of(year, month, 1)
        val last = minOf(start.plusMonths(1).minusDays(1).toEpochDay(), today())
        return readDays(start.toEpochDay()..last)
    }

    private fun readDays(days: LongRange): SourceResult {
        val out = mutableListOf<RawItem>()
        var anyOk = false
        var lastError: Exception? = null
        for (d in days) {
            val ds = LocalDate.ofEpochDay(d).format(fmt)
            for ((url, hint) in listOf(NEWS + ds to null, BIHAR.format(ds) to Topics.BIHAR)) {
                try {
                    out += splitPage(Http.get(url, "text/html"), url, d, hint)
                    anyOk = true
                } catch (e: Exception) {
                    lastError = e
                }
            }
        }
        if (!anyOk && lastError != null) throw lastError
        return SourceResult(out)
    }

    /** Pure: one day page → items. Public for unit tests. */
    fun splitPage(html: String, url: String, day: Long, hint: String?): List<RawItem> {
        val doc = Jsoup.parse(html, url)
        val heads = doc.select("h1, h2").filter {
            val t = Html.text(it).lowercase(Locale.ROOT).trimEnd('?', ':')
            t.length > 12 && parts.none { p -> t.startsWith(p) }
        }
        val out = mutableListOf<RawItem>()
        heads.forEachIndexed { i, h ->
            val title = Html.text(h)
            val body = StringBuilder()
            val facts = mutableListOf<String>()
            val imgs = mutableListOf<String>()
            var el = h.nextElementSibling() ?: h.parent()?.nextElementSibling()
            var guard = 0
            while (el != null && el !in heads && guard < 80) {
                if (el.select("h1, h2").any { it in heads }) break
                when (el.tagName()) {
                    "ul", "ol" -> facts += el.select("li").map { Html.text(it) }
                    else -> Html.text(el).takeIf { it.length > 20 }?.let { body.append(it).append("\n\n") }
                }
                el.select("img[src]").forEach { imgs += it.absUrl("src") }
                el = el.nextElementSibling()
                guard++
            }
            if (body.isNotEmpty() || facts.isNotEmpty()) {
                val link = h.selectFirst("a[href]")?.absUrl("href")?.ifEmpty { null } ?: "$url#$i"
                out += RawItem(link, title, body.toString().trim().ifEmpty { facts.take(3).joinToString(" ") }, Text.keyFacts(facts), day, 0, hint, imgs.filter { it.startsWith("http") }.take(2))
            }
        }
        return out
    }
}
