package com.nexvora.aischolar.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
  @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
  fun conversations(): Flow<List<ConversationEntity>>

  @Query("SELECT * FROM conversations WHERE id = :id") suspend fun conversation(id: Long): ConversationEntity?

  @Insert suspend fun insert(c: ConversationEntity): Long

  @Update suspend fun update(c: ConversationEntity)

  @Query("DELETE FROM conversations WHERE id = :id") suspend fun delete(id: Long)

  @Query("DELETE FROM conversations") suspend fun deleteAll()

  @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id ASC")
  fun messages(id: Long): Flow<List<MessageEntity>>

  @Query("SELECT * FROM messages WHERE conversationId = :id ORDER BY id ASC")
  suspend fun messagesOnce(id: Long): List<MessageEntity>

  @Insert suspend fun insert(m: MessageEntity): Long

  @Update suspend fun update(m: MessageEntity)

  @Query("DELETE FROM messages WHERE id = :id") suspend fun deleteMessage(id: Long)

  @Query("DELETE FROM messages WHERE conversationId = :id") suspend fun clearMessages(id: Long)
}

@Dao
interface NoteDao {
  @Query(
    "SELECT * FROM notes WHERE (:q = '' OR title LIKE '%' || :q || '%' OR body LIKE '%' || :q || '%') " +
      "ORDER BY updatedAt DESC"
  )
  fun search(q: String): Flow<List<NoteEntity>>

  @Query("SELECT * FROM notes WHERE id = :id") suspend fun get(id: Long): NoteEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(n: NoteEntity): Long

  @Delete suspend fun delete(n: NoteEntity)
}

@Dao
interface RevisionDao {
  @Query("SELECT * FROM flashcard_sets ORDER BY createdAt DESC") fun sets(): Flow<List<FlashcardSetEntity>>

  @Query("SELECT * FROM flashcards WHERE setId = :id ORDER BY id") suspend fun cards(id: Long): List<FlashcardEntity>

  @Insert suspend fun insertSet(s: FlashcardSetEntity): Long

  @Insert suspend fun insertCards(c: List<FlashcardEntity>)

  @Query("DELETE FROM flashcard_sets WHERE id = :id") suspend fun deleteSet(id: Long)

  @Insert suspend fun insertResult(r: QuizResultEntity): Long

  @Query("SELECT * FROM quiz_results ORDER BY takenAt DESC") fun results(): Flow<List<QuizResultEntity>>

  @Query("DELETE FROM quiz_results WHERE id = :id") suspend fun deleteResult(id: Long)
}

@Dao
interface PlannerDao {
  @Query("SELECT * FROM study_tasks ORDER BY dueDay ASC, id ASC") fun tasks(): Flow<List<StudyTaskEntity>>

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(t: StudyTaskEntity): Long

  @Delete suspend fun delete(t: StudyTaskEntity)

  @Query("SELECT * FROM subjects ORDER BY name") fun subjects(): Flow<List<SubjectEntity>>

  @Insert suspend fun insertSubject(s: SubjectEntity): Long

  @Delete suspend fun deleteSubject(s: SubjectEntity)

  @Query("SELECT * FROM exams ORDER BY examDay ASC") fun exams(): Flow<List<ExamEntity>>

  @Insert suspend fun insertExam(e: ExamEntity): Long

  @Delete suspend fun deleteExam(e: ExamEntity)
}

@Dao
interface ProgressDao {
  @Query("SELECT * FROM study_progress ORDER BY day DESC LIMIT 60") fun recent(): Flow<List<StudyProgressEntity>>

  @Query("SELECT * FROM study_progress WHERE day = :day") suspend fun get(day: Long): StudyProgressEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(p: StudyProgressEntity)
}

@Dao
interface PdfDao {
  @Query("SELECT * FROM pdf_docs ORDER BY importedAt DESC") fun all(): Flow<List<PdfDocEntity>>

  @Query("SELECT * FROM pdf_docs WHERE id = :id") suspend fun get(id: Long): PdfDocEntity?

  @Insert suspend fun insert(d: PdfDocEntity): Long

  @Query("DELETE FROM pdf_docs WHERE id = :id") suspend fun delete(id: Long)
}
