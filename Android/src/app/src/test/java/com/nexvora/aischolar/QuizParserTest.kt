package com.nexvora.aischolar

import com.nexvora.aischolar.ai.QuizParser
import com.nexvora.aischolar.ai.QuizType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizParserTest {
  @Test fun parsesMcq() {
    val text = """
      Q: What gas do plants absorb?
      A) Oxygen
      B) Carbon dioxide
      C) Nitrogen
      D) Helium
      ANSWER: B
      EXPLANATION: Plants take in CO2.

      Q: Which organelle performs photosynthesis?
      A) Nucleus
      B) Chloroplast
      ANSWER: B
    """.trimIndent()
    val qs = QuizParser.parseQuiz(text, QuizType.MCQ)
    assertEquals(2, qs.size)
    assertEquals("Carbon dioxide", qs[0].answer)
    assertEquals(4, qs[0].options.size)
    assertEquals("Plants take in CO2.", qs[0].explanation)
  }

  @Test fun dropsUnparseableMcq() {
    val qs = QuizParser.parseQuiz("Q: No options here\nANSWER: B", QuizType.MCQ)
    assertTrue(qs.isEmpty())
  }

  @Test fun parsesTrueFalse() {
    val qs = QuizParser.parseQuiz("Q: The sun is a star.\nANSWER: True\nEXPLANATION: It is.", QuizType.TRUE_FALSE)
    assertEquals(1, qs.size)
    assertEquals("True", qs[0].answer)
  }

  @Test fun parsesFlashcards() {
    val cards = QuizParser.parseFlashcards("Q: Define mitosis\nA: Cell division into two identical cells\n\nQ: Unit of force\nA: Newton")
    assertEquals(2, cards.size)
    assertEquals("Newton", cards[1].answer)
  }

  @Test fun emptyInputGivesNothing() {
    assertTrue(QuizParser.parseFlashcards("random text").isEmpty())
    assertTrue(QuizParser.parseQuiz("", QuizType.SHORT).isEmpty())
  }
}
