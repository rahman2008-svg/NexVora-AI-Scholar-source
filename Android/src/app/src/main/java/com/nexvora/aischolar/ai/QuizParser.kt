package com.nexvora.aischolar.ai

data class QuizQuestion(
  val question: String,
  val options: List<String>,
  /** For MCQ: the correct option text. For true/false and short answers: the answer text. */
  val answer: String,
  val explanation: String,
)

data class Flashcard(val question: String, val answer: String)

/**
 * Parses the plain-text formats requested in [StudyPrompts]. Small on-device models rarely produce
 * valid JSON, so a forgiving line format is used. Anything that cannot be parsed is dropped, never
 * invented.
 */
object QuizParser {
  private val qStart = Regex("""^\s*(?:\d+[.)]\s*)?(?:\*\*)?Q(?:uestion)?\s*\d*\s*[:.)]\s*(?:\*\*)?\s*(.+)$""", RegexOption.IGNORE_CASE)
  private val option = Regex("""^\s*\(?([A-Da-d])[).:]\s*(.+)$""")
  private val answerLine = Regex("""^\s*(?:\*\*)?(?:correct\s+)?answer(?:\*\*)?\s*[:\-]\s*(?:\*\*)?\s*(.+)$""", RegexOption.IGNORE_CASE)
  private val expLine = Regex("""^\s*(?:\*\*)?explanation(?:\*\*)?\s*[:\-]\s*(.+)$""", RegexOption.IGNORE_CASE)
  private val aLine = Regex("""^\s*(?:\*\*)?A(?:nswer)?(?:\*\*)?\s*[:\-]\s*(.+)$""", RegexOption.IGNORE_CASE)

  fun parseQuiz(text: String, type: QuizType): List<QuizQuestion> {
    val out = ArrayList<QuizQuestion>()
    var q: String? = null
    var opts = ArrayList<String>()
    var ans: String? = null
    var exp = ""

    fun flush() {
      val question = q
      val raw = ans
      if (question != null && raw != null) {
        val built = build(question, opts, raw, exp, type)
        if (built != null) out.add(built)
      }
      q = null; opts = ArrayList(); ans = null; exp = ""
    }

    for (line in text.lines()) {
      val qm = qStart.find(line)
      when {
        qm != null -> { flush(); q = qm.groupValues[1].trim().trimEnd('*') }
        q == null -> {}
        answerLine.matches(line) -> ans = answerLine.find(line)!!.groupValues[1].trim().trimEnd('*')
        expLine.matches(line) -> exp = expLine.find(line)!!.groupValues[1].trim()
        type == QuizType.MCQ && ans == null && option.matches(line) ->
          opts.add(option.find(line)!!.groupValues[2].trim())
        exp.isNotEmpty() && line.isNotBlank() -> exp = "$exp ${line.trim()}"
      }
    }
    flush()
    return out
  }

  private fun build(q: String, opts: List<String>, raw: String, exp: String, type: QuizType): QuizQuestion? =
    when (type) {
      QuizType.MCQ -> {
        if (opts.size < 2) null
        else {
          val letter = raw.trim().firstOrNull { it.isLetter() }?.uppercaseChar()
          val idx = letter?.let { it - 'A' } ?: -1
          if (idx in opts.indices) QuizQuestion(q, opts, opts[idx], exp) else null
        }
      }
      QuizType.TRUE_FALSE -> {
        val t = raw.trim().lowercase()
        val v = when { t.startsWith("true") -> "True"; t.startsWith("false") -> "False"; else -> null }
        v?.let { QuizQuestion(q, listOf("True", "False"), it, exp) }
      }
      QuizType.SHORT -> QuizQuestion(q, emptyList(), raw.trim(), exp)
    }

  fun parseFlashcards(text: String): List<Flashcard> {
    val out = ArrayList<Flashcard>()
    var q: String? = null
    for (line in text.lines()) {
      val qm = qStart.find(line)
      if (qm != null) { q = qm.groupValues[1].trim().trimEnd('*'); continue }
      val am = aLine.find(line)
      if (am != null && q != null) {
        out.add(Flashcard(q!!, am.groupValues[1].trim().trimEnd('*')))
        q = null
      }
    }
    return out
  }
}
