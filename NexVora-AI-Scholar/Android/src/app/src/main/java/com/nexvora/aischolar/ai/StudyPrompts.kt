package com.nexvora.aischolar.ai

/** Teaching styles offered by AI Study Chat. */
enum class TeachMode(val label: String, val instruction: String) {
  SIMPLE("Simple Explanation", "Explain in simple, plain words a school student can follow."),
  DETAILED("Detailed Explanation", "Give a thorough, well-structured explanation with reasoning."),
  STEP_BY_STEP("Step-by-Step Teaching", "Teach step by step, numbering each step and checking understanding."),
  BEGINNER("Beginner Friendly", "Assume no prior knowledge. Use everyday analogies and avoid jargon."),
  EXAM("Exam Preparation", "Focus on what is likely to be asked in exams: key facts, definitions, formulas and common mistakes."),
  SHORT("Short Answer", "Answer in at most 3 short sentences."),
  DETAILED_ANSWER("Detailed Answer", "Write a complete, detailed answer suitable for a long-answer exam question.");

  companion object {
    fun from(name: String?): TeachMode = entries.firstOrNull { it.name == name } ?: SIMPLE
  }
}

/** Answer language preference. AUTO answers in the language the student wrote in. */
enum class AnswerLang(val label: String, val instruction: String) {
  AUTO("Same as my question", "Reply in the same language as the student's message (Bangla or English)."),
  BN("বাংলা (Bangla)", "Reply in Bangla (Bengali script). Keep technical terms in English in brackets when helpful."),
  EN("English", "Reply in English.");

  companion object {
    fun from(name: String?): AnswerLang = entries.firstOrNull { it.name == name } ?: AUTO
  }
}

enum class NoteStyle(val label: String, val instruction: String) {
  SHORT("Short notes", "Write short revision notes: at most 8 bullet points."),
  DETAILED("Detailed notes", "Write detailed study notes with headings, explanations and examples."),
  CHAPTER("Chapter summary", "Write a chapter-style summary with sections and a closing recap."),
  REVISION("Revision notes", "Write last-minute revision notes: key points, definitions and formulas only."),
}

object StudyPrompts {
  private const val HONESTY =
    "Be accurate. If you are not sure about something, say so instead of guessing. " +
      "Never invent sources, quotes or statistics."

  fun system(mode: TeachMode, lang: AnswerLang): String =
    "You are NexVora AI Scholar, a patient and friendly AI tutor. ${mode.instruction} " +
      "${lang.instruction} Use Markdown (headings, bullet lists) where it helps. $HONESTY"

  fun toolSystem(lang: AnswerLang): String =
    "You are NexVora AI Scholar, an AI study assistant. ${lang.instruction} " +
      "Use Markdown where it helps. $HONESTY"

  /** Turns stored history into a prompt, keeping only the most recent turns within [maxChars]. */
  fun chatPrompt(history: List<Pair<String, String>>, question: String, maxChars: Int = 3500): String {
    val lines = ArrayList<String>()
    var used = question.length
    for ((role, text) in history.asReversed()) {
      val line = (if (role == "user") "Student: " else "Tutor: ") + text.trim()
      if (used + line.length > maxChars) break
      used += line.length
      lines.add(0, line)
    }
    if (lines.isEmpty()) return question
    return "Conversation so far:\n${lines.joinToString("\n")}\n\nStudent: $question\nTutor:"
  }

  fun topic(topic: String, options: Set<String>, detailed: Boolean): String {
    val parts = options.sorted().joinToString(", ")
    return "Explain the topic \"$topic\" for a student. Style: ${if (detailed) "detailed" else "simple"}. " +
      "Include these sections, each under its own heading: $parts."
  }

  fun notes(topic: String, style: NoteStyle, definitions: Boolean, formulas: Boolean): String {
    val extra = buildList {
      if (definitions) add("an 'Important Definitions' section")
      if (formulas) add("a 'Formulas' section (only if relevant to the topic)")
    }
    return "Create study notes on \"$topic\". ${style.instruction} " +
      (if (extra.isNotEmpty()) "Include ${extra.joinToString(" and ")}. " else "") +
      "Start with a one-line title."
  }

  fun question(q: String, detailed: Boolean): String =
    if (detailed) "Answer this question in detail, with explanation and an example if useful:\n$q"
    else "Answer this question briefly and clearly:\n$q"

  fun examQuestions(subject: String, count: Int): String =
    "List $count important exam questions about \"$subject\", then give a short model answer for each."

  /** Quiz formats parsed by [QuizParser]. */
  fun quiz(topic: String, type: QuizType, count: Int, source: String? = null): String {
    val base = if (source != null) "Using ONLY the text below, " else "About the topic \"$topic\", "
    val format =
      when (type) {
        QuizType.MCQ ->
          "write $count multiple-choice questions. Use EXACTLY this format for each, with a blank line between questions:\n" +
            "Q: <question>\nA) <option>\nB) <option>\nC) <option>\nD) <option>\nANSWER: <A, B, C or D>\nEXPLANATION: <one sentence>"
        QuizType.TRUE_FALSE ->
          "write $count true/false statements. Use EXACTLY this format for each, with a blank line between:\n" +
            "Q: <statement>\nANSWER: <True or False>\nEXPLANATION: <one sentence>"
        QuizType.SHORT ->
          "write $count short-answer questions. Use EXACTLY this format for each, with a blank line between:\n" +
            "Q: <question>\nANSWER: <short model answer>\nEXPLANATION: <one sentence>"
      }
    return base + format + (if (source != null) "\n\nTEXT:\n$source" else "")
  }

  fun flashcards(topic: String, count: Int, source: String? = null): String =
    (if (source != null) "Using ONLY the text below, " else "About \"$topic\", ") +
      "write $count flashcards. Use EXACTLY this format for each, with a blank line between cards:\n" +
      "Q: <question or term>\nA: <short answer>" + (if (source != null) "\n\nTEXT:\n$source" else "")

  fun pdfSummary(chunk: String): String =
    "Summarize the following document text for a student. Give a short overview then the key points as bullets.\n\nTEXT:\n$chunk"

  fun pdfAsk(chunk: String, question: String): String =
    "Answer the question using ONLY the document text below. If the text does not contain the answer, say so.\n\n" +
      "TEXT:\n$chunk\n\nQUESTION: $question"

  fun pdfNotes(chunk: String): String =
    "Create concise study notes (title, key points, definitions) from this text:\n\n$chunk"

  fun imageQuestion(question: String): String =
    question.ifBlank { "Describe this image and explain any educational content, diagram or text in it." }
}

enum class QuizType(val label: String) { MCQ("MCQ"), TRUE_FALSE("True/False"), SHORT("Short Answer") }
