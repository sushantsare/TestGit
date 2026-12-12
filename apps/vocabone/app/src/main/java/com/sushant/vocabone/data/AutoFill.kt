package com.sushant.vocabone.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

@Serializable
data class SuggestedMeaning(
    val pos: String = "",
    val definition: String = "",
    val example: String = "",
    val synonyms: List<String> = emptyList(),
    val antonyms: List<String> = emptyList(),
)

@Serializable
data class Suggestions(val word: String, val meanings: List<SuggestedMeaning>) {
    val isEmpty get() = meanings.isEmpty() || meanings.all { it.definition.isBlank() && it.synonyms.isEmpty() && it.antonyms.isEmpty() }
}

sealed interface FillResult {
    data class Found(val s: Suggestions) : FillResult
    data object NotFound : FillResult
    data object Offline : FillResult
    data object Error : FillResult
}

/**
 * Auto-fill sources (no keys, no account; only the typed word is sent):
 *  - Free Dictionary API (dictionaryapi.dev, Wiktionary data): meanings by part of speech, definitions, examples,
 *    synonyms/antonyms per meaning.
 *  - Datamuse (WordNet): extra synonyms (rel_syn) and antonyms (rel_ant), merged into the first meanings.
 */
object AutoFill {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }
    private const val TIMEOUT_MS = 8_000
    const val MAX_TERMS = 12
    const val MAX_MEANINGS = 4

    suspend fun fetch(word: String): FillResult = withContext(Dispatchers.IO) {
        val w = word.trim()
        if (w.isEmpty()) return@withContext FillResult.NotFound
        try {
            coroutineScope {
                val dict = async { runCatching { get("https://api.dictionaryapi.dev/api/v2/entries/en/" + enc(w)) }.getOrNull() }
                val syn = async { runCatching { get("https://api.datamuse.com/words?max=20&rel_syn=" + enc(w)) }.getOrNull() }
                val ant = async { runCatching { get("https://api.datamuse.com/words?max=12&rel_ant=" + enc(w)) }.getOrNull() }
                val d = dict.await()
                val s = syn.await()
                val a = ant.await()
                if (d == null && s == null && a == null) return@coroutineScope FillResult.Offline
                val merged = merge(w, parseDictionary(d?.takeIf { it.code == 200 }?.body), parseDatamuse(s?.body), parseDatamuse(a?.body))
                if (merged.isEmpty) FillResult.NotFound else FillResult.Found(merged)
            }
        } catch (e: IOException) {
            FillResult.Offline
        } catch (e: Exception) {
            FillResult.Error
        }
    }

    private data class Resp(val code: Int, val body: String)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")

    private fun get(url: String): Resp {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = TIMEOUT_MS
            c.readTimeout = TIMEOUT_MS
            c.setRequestProperty("Accept", "application/json")
            val code = c.responseCode
            val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.use { it.readText() }.orEmpty()
            return Resp(code, body)
        } finally {
            c.disconnect()
        }
    }

    private fun JsonElement.str(key: String): String = (this as? JsonObject)?.get(key)?.jsonPrimitive?.contentOrNull.orEmpty()
    private fun JsonElement.strings(key: String): List<String> =
        ((this as? JsonObject)?.get(key) as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty()

    /** dictionaryapi.dev → one meaning per (entry, partOfSpeech, first definition). */
    fun parseDictionary(body: String?): List<SuggestedMeaning> {
        if (body.isNullOrBlank()) return emptyList()
        val root = runCatching { json.parseToJsonElement(body) }.getOrNull() as? JsonArray ?: return emptyList()
        val out = mutableListOf<SuggestedMeaning>()
        for (entry in root) {
            val meanings = (entry as? JsonObject)?.get("meanings") as? JsonArray ?: continue
            for (m in meanings) {
                val pos = m.str("partOfSpeech")
                val defs = (m as? JsonObject)?.get("definitions") as? JsonArray ?: JsonArray(emptyList())
                val first = defs.firstOrNull()
                val example = defs.firstNotNullOfOrNull { d -> d.str("example").takeIf { it.isNotBlank() } }.orEmpty()
                val syn = m.strings("synonyms") + defs.flatMap { it.strings("synonyms") }
                val ant = m.strings("antonyms") + defs.flatMap { it.strings("antonyms") }
                val def = first?.str("definition").orEmpty()
                if (def.isBlank() && syn.isEmpty() && ant.isEmpty()) continue
                val existing = out.indexOfFirst { it.pos == pos }
                if (existing >= 0) {
                    val e = out[existing]
                    out[existing] = e.copy(synonyms = e.synonyms + syn, antonyms = e.antonyms + ant, example = e.example.ifBlank { example })
                } else {
                    out += SuggestedMeaning(pos, def, example, syn, ant)
                }
            }
        }
        return out
    }

    /** Datamuse → words ranked by score (best first). */
    fun parseDatamuse(body: String?): List<String> {
        if (body.isNullOrBlank()) return emptyList()
        val arr = runCatching { json.parseToJsonElement(body).jsonArray }.getOrNull() ?: return emptyList()
        return arr.mapNotNull { runCatching { it.jsonObject["word"]?.jsonPrimitive?.contentOrNull }.getOrNull() }
    }

    /** Merge both sources, drop duplicates and the word itself, keep the most common first, cap counts. */
    fun merge(word: String, dict: List<SuggestedMeaning>, datamuseSyn: List<String>, datamuseAnt: List<String>): Suggestions {
        val self = normalize(word)
        fun clean(list: List<String>, other: Set<String> = emptySet()) =
            list.map { it.trim() }.filter { it.isNotEmpty() && normalize(it) != self && normalize(it) !in other }.distinctBy { normalize(it) }.take(MAX_TERMS)
        val base = dict.take(MAX_MEANINGS).ifEmpty {
            if (datamuseSyn.isEmpty() && datamuseAnt.isEmpty()) emptyList() else listOf(SuggestedMeaning())
        }
        val out = base.mapIndexed { i, m ->
            val syn = if (i == 0) m.synonyms + datamuseSyn else m.synonyms
            val ant = if (i == 0) m.antonyms + datamuseAnt else m.antonyms
            val cleanSyn = clean(syn)
            m.copy(
                pos = posLabel(m.pos), definition = m.definition.trim(), example = m.example.trim(),
                synonyms = cleanSyn, antonyms = clean(ant, cleanSyn.map(::normalize).toSet()),
            )
        }
        return Suggestions(word.trim(), out)
    }

    /** dictionaryapi.dev parts of speech → the app's labels. */
    fun posLabel(p: String): String = when (p.lowercase().trim()) {
        "noun", "verb", "adjective", "adverb", "preposition", "conjunction", "pronoun", "interjection" -> p.lowercase().trim()
        "" -> ""
        else -> "phrase"
    }

    fun encode(s: Suggestions): String = json.encodeToString(Suggestions.serializer(), s)
    fun decode(s: String): Suggestions? = runCatching { json.decodeFromString(Suggestions.serializer(), s) }.getOrNull()
}
