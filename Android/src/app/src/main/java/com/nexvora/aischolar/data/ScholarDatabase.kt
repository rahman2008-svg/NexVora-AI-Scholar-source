package com.nexvora.aischolar.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Database(
  entities =
    [
      ConversationEntity::class, MessageEntity::class, NoteEntity::class, FlashcardSetEntity::class,
      FlashcardEntity::class, QuizResultEntity::class, SubjectEntity::class, StudyTaskEntity::class,
      ExamEntity::class, StudyProgressEntity::class, PdfDocEntity::class,
    ],
  version = 1,
  exportSchema = false,
)
abstract class ScholarDatabase : RoomDatabase() {
  abstract fun chatDao(): ChatDao
  abstract fun noteDao(): NoteDao
  abstract fun revisionDao(): RevisionDao
  abstract fun plannerDao(): PlannerDao
  abstract fun progressDao(): ProgressDao
  abstract fun pdfDao(): PdfDao
}

/**
 * Schema history. Version 1 is the first release, so there is nothing to migrate yet. Every future
 * schema bump MUST add a Migration here: the database is built without destructive fallback so
 * user data is never silently wiped.
 */
val SCHOLAR_MIGRATIONS: Array<Migration> = emptyArray()

@Module
@InstallIn(SingletonComponent::class)
object ScholarDataModule {
  @Provides
  @Singleton
  fun db(@ApplicationContext ctx: Context): ScholarDatabase =
    Room.databaseBuilder(ctx, ScholarDatabase::class.java, "nexvora_scholar.db")
      .addMigrations(*SCHOLAR_MIGRATIONS)
      .build()

  @Provides fun chat(d: ScholarDatabase): ChatDao = d.chatDao()
  @Provides fun notes(d: ScholarDatabase): NoteDao = d.noteDao()
  @Provides fun revision(d: ScholarDatabase): RevisionDao = d.revisionDao()
  @Provides fun planner(d: ScholarDatabase): PlannerDao = d.plannerDao()
  @Provides fun progress(d: ScholarDatabase): ProgressDao = d.progressDao()
  @Provides fun pdf(d: ScholarDatabase): PdfDao = d.pdfDao()
}
