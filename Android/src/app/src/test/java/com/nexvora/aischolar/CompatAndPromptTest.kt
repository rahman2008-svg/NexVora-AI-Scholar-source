package com.nexvora.aischolar

import com.nexvora.aischolar.ai.AnswerLang
import com.nexvora.aischolar.ai.Compat
import com.nexvora.aischolar.ai.CompatRules
import com.nexvora.aischolar.ai.StudyPrompts
import com.nexvora.aischolar.ai.TeachMode
import com.nexvora.aischolar.data.StudyProgressEntity
import com.nexvora.aischolar.ui.Days
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatAndPromptTest {
  private val gb = 1024L * 1024 * 1024

  @Test fun blocksWhenStorageTooSmall() {
    val r = CompatRules.evaluate(2 * gb, 4, 8 * gb, gb, 34)
    assertEquals(Compat.BLOCKED, r.level)
  }

  @Test fun warnsWhenRamLow() {
    val r = CompatRules.evaluate(gb, 8, 4 * gb, 20 * gb, 34)
    assertEquals(Compat.WARN, r.level)
  }

  @Test fun okOnCapableDevice() {
    assertEquals(Compat.OK, CompatRules.evaluate(gb, 4, 8 * gb, 20 * gb, 34).level)
  }

  @Test fun blocksOldAndroid() {
    assertEquals(Compat.BLOCKED, CompatRules.evaluate(gb, 4, 8 * gb, 20 * gb, 29).level)
  }

  @Test fun chatPromptKeepsRecentTurnsWithinBudget() {
    val hist = (1..50).map { (if (it % 2 == 0) "ai" else "user") to "message number $it ".repeat(10) }
    val p = StudyPrompts.chatPrompt(hist, "latest?", maxChars = 600)
    assertTrue(p.length < 900)
    assertTrue(p.contains("message number 50"))
    assertTrue(p.endsWith("Tutor:"))
  }

  @Test fun chatPromptWithoutHistoryIsJustQuestion() {
    assertEquals("hi", StudyPrompts.chatPrompt(emptyList(), "hi"))
  }

  @Test fun systemPromptContainsModeAndLanguage() {
    val s = StudyPrompts.system(TeachMode.SHORT, AnswerLang.BN)
    assertTrue(s.contains("3 short sentences"))
    assertTrue(s.contains("Bangla"))
  }

  @Test fun streakCountsConsecutiveDays() {
    val today = 10 * Days.DAY
    val rows = listOf(10L, 9L, 8L, 6L).map { StudyProgressEntity(it * Days.DAY, minutes = 5) }
    assertEquals(3, Days.streak(rows, today))
    assertEquals(0, Days.streak(emptyList(), today))
  }
}
