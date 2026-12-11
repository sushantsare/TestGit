package com.sushant.pageone.pdf

import android.graphics.RectF

/** One hidden answer in practice mode: the lines it covers (page points). [manualId] > 0 for areas you covered yourself. */
data class Cover(val key: String, val page: Int, val rects: List<RectF>, val manualId: Long = 0)

/**
 * Finds answers and explanations in previous-year papers so practice mode can hide them.
 * An answer starts at a line like "Ans: (B)", "Answer – C", "सही उत्तर", "Explanation" or "व्याख्या",
 * and runs until the next question, the next answer, or a big gap. A line "Answer key" / "उत्तर कुंजी"
 * hides everything below it on that page. Unit-tested.
 */
object Practice {
    private val answerStart = Regex(
        """^\s*[\[(]?\s*(""" +
            """ans(wer)?\s*[-:–—.)(=]|ans(wer)?\s+(is|key)\b|ans\.?\s+[(\[]?[A-Da-d1-4][)\]]?""" +
            """|correct\s+(answer|option)\b|sol(ution)?\s*[-:–—.]|explanation\s*[-:–—.]?|exp\s*[.:\-]""" +
            """|उत्तर\s*[-:–—=(]|सही\s*उत्तर|व्याख्या|हल\s*[-:–—]""" + """)""",
        RegexOption.IGNORE_CASE,
    )
    private val keyStart = Regex("""^\s*(answer\s*key|answers?\s*:?\s*$|उत्तर\s*(कुंजी|माला)|उत्तरमाला)""", RegexOption.IGNORE_CASE)
    private val questionStart = Regex("""^\s*(Q\s*\.?\s*\d{1,3}|\d{1,3}\s*[.)।:]|प्रश्न\s*\d*|\(\d{1,3}\))""", RegexOption.IGNORE_CASE)

    private val explainStart = Regex("""^\s*[\[(]?\s*(sol(ution)?\b|explanation|exp\s*[.:\-]|व्याख्या|हल\b)""", RegexOption.IGNORE_CASE)

    fun isAnswer(line: String) = answerStart.containsMatchIn(line)
    fun isQuestion(line: String) = questionStart.containsMatchIn(line) && !isAnswer(line)

    fun covers(page: Int, lines: List<OcrLine>): List<Cover> {
        val out = ArrayList<Cover>()
        var i = 0
        while (i < lines.size) {
            val l = lines[i]
            if (keyStart.containsMatchIn(l.text)) {
                out += Cover("p$page:$i", page, lines.subList(i, lines.size).map { RectF(it.box) })
                break
            }
            if (isAnswer(l.text)) {
                val rects = arrayListOf(RectF(l.box))
                var j = i + 1
                while (j < lines.size) {
                    val n = lines[j]; val prev = lines[j - 1]
                    val lineH = (prev.box.height()).coerceAtLeast(6f)
                    if (isQuestion(n.text) || (isAnswer(n.text) && !explainStart.containsMatchIn(n.text)) || keyStart.containsMatchIn(n.text)) break
                    if (n.box.top - prev.box.bottom > lineH * 1.6f) break
                    // options like "(A) …" right after an answer belong to the next question's layout, not the answer
                    if (Regex("""^\s*[(\[]?[A-Da-dअ-घ][)\].]\s""").containsMatchIn(n.text) && j == i + 1 && l.text.length > 40) break
                    rects += RectF(n.box); j++
                }
                out += Cover("p$page:$i", page, rects)
                i = j; continue
            }
            i++
        }
        return out
    }
}
