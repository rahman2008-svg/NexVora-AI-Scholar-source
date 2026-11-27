package com.nexvora.aischolar.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "conversations")
data class ConversationEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val mode: String = "SIMPLE",
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "messages",
  foreignKeys =
    [ForeignKey(ConversationEntity::class, ["id"], ["conversationId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("conversationId")],
)
data class MessageEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val conversationId: Long,
  /** "user" or "ai". */
  val role: String,
  val text: String,
  val createdAt: Long = System.currentTimeMillis(),
)

/** kind: NOTE | EXPLANATION | QA | PDF_SUMMARY */
@Entity(tableName = "notes")
data class NoteEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val body: String,
  val kind: String = "NOTE",
  val subject: String = "",
  val favorite: Boolean = false,
  val createdAt: Long = System.currentTimeMillis(),
  val updatedAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "flashcard_sets")
data class FlashcardSetEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val topic: String,
  val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
  tableName = "flashcards",
  foreignKeys =
    [ForeignKey(FlashcardSetEntity::class, ["id"], ["setId"], onDelete = ForeignKey.CASCADE)],
  indices = [Index("setId")],
)
data class FlashcardEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val setId: Long,
  val question: String,
  val answer: String,
)

/** type: MCQ | TRUE_FALSE | SHORT. */
@Entity(tableName = "quiz_results")
data class QuizResultEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val topic: String,
  val type: String,
  val total: Int,
  val correct: Int,
  /** Wrong answers, one per line: "question | correct answer | your answer". */
  val wrongText: String = "",
  val takenAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "subjects")
data class SubjectEntity(@PrimaryKey(autoGenerate = true) val id: Long = 0, val name: String)

@Entity(tableName = "study_tasks")
data class StudyTaskEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val subject: String = "",
  /** Day the task is planned for, epoch millis at local midnight. */
  val dueDay: Long,
  val durationMin: Int = 30,
  val done: Boolean = false,
  /** Optional reminder time in epoch millis; 0 = none. */
  val remindAt: Long = 0,
)

@Entity(tableName = "exams")
data class ExamEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val title: String,
  val examDay: Long,
)

/** One row per local day: minutes spent in study tools and number of AI generations. */
@Entity(tableName = "study_progress")
data class StudyProgressEntity(
  @PrimaryKey val day: Long,
  val minutes: Int = 0,
  val generations: Int = 0,
)

@Entity(tableName = "pdf_docs")
data class PdfDocEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0,
  val name: String,
  /** Extracted text, stored only inside the app's private database. */
  val text: String,
  val pages: Int,
  val importedAt: Long = System.currentTimeMillis(),
)
