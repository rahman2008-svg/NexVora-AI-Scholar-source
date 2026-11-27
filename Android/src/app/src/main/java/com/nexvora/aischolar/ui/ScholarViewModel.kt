package com.nexvora.aischolar.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.AnswerLang
import com.nexvora.aischolar.ai.Flashcard
import com.nexvora.aischolar.ai.NoModelException
import com.nexvora.aischolar.ai.NoteStyle
import com.nexvora.aischolar.ai.QuizParser
import com.nexvora.aischolar.ai.QuizQuestion
import com.nexvora.aischolar.ai.QuizType
import com.nexvora.aischolar.ai.StudyPrompts
import com.nexvora.aischolar.ai.TeachMode
import com.nexvora.aischolar.ai.TutorEngine
import com.nexvora.aischolar.data.*
import com.nexvora.aischolar.util.PdfTextExtractor
import com.nexvora.aischolar.util.Reminders
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/** State of one AI generation slot (a screen's current request). */
data class Gen(val running: Boolean = false, val text: String = "", val error: String? = null)

data class QuizSession(
  val topic: String,
  val type: QuizType,
  val questions: List<QuizQuestion>,
  val index: Int = 0,
  val picked: Map<Int, String> = emptyMap(),
  val finished: Boolean = false,
) {
  val correct: Int get() = questions.indices.count { picked[it]?.trim().equals(questions[it].answer.trim(), true) }
}

object Days {
  fun start(ms: Long = System.currentTimeMillis()): Long =
    Calendar.getInstance().apply {
      timeInMillis = ms
      set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  const val DAY = 24L * 60 * 60 * 1000

  /** Consecutive active days ending today (or yesterday if today has no activity yet). */
  fun streak(days: List<StudyProgressEntity>, today: Long = start()): Int {
    val active = days.filter { it.minutes > 0 || it.generations > 0 }.map { it.day }.toSet()
    var d = if (today in active) today else today - DAY
    var n = 0
    while (d in active) { n++; d -= DAY }
    return n
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ScholarViewModel @Inject constructor(
  @ApplicationContext private val ctx: Context,
  private val chatDao: ChatDao,
  private val noteDao: NoteDao,
  private val revDao: RevisionDao,
  private val plannerDao: PlannerDao,
  private val progressDao: ProgressDao,
  private val pdfDao: PdfDao,
  val prefs: ScholarPrefs,
  val engine: TutorEngine,
  val entitlements: EntitlementRepository,
) : ViewModel() {

  private var mvm: ModelManagerViewModel? = null
  fun bind(m: ModelManagerViewModel) { mvm = m }

  // ---- preferences -------------------------------------------------------------------------
  val studentName = prefs.studentName.stateIn(viewModelScope, SharingStarted.Eagerly, "")
  val answerLang = prefs.answerLang.map { AnswerLang.from(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, AnswerLang.AUTO)
  val defaultMode = prefs.defaultMode.map { TeachMode.from(it) }.stateIn(viewModelScope, SharingStarted.Eagerly, TeachMode.SIMPLE)
  val enginePhase = engine.phase

  // ---- generic generation slots ------------------------------------------------------------
  private val _gens = MutableStateFlow<Map<String, Gen>>(emptyMap())
  val gens: StateFlow<Map<String, Gen>> = _gens.asStateFlow()
  private val jobs = HashMap<String, Job>()

  private fun setGen(key: String, g: Gen) = _gens.update { it + (key to g) }

  fun clearGen(key: String) = _gens.update { it - key }

  /** Starts a generation in slot [key]. [onResult] runs on success with the final text. */
  fun generate(
    key: String,
    system: String,
    prompt: String,
    images: List<Bitmap> = emptyList(),
    onResult: suspend (String) -> Unit = {},
  ) {
    val m = mvm ?: return setGen(key, Gen(error = "App is still starting. Try again."))
    jobs[key]?.cancel()
    setGen(key, Gen(running = true))
    jobs[key] = viewModelScope.launch {
      try {
        val out = engine.generate(m, system, prompt, images) { partial -> setGen(key, Gen(running = true, text = partial)) }
        setGen(key, Gen(text = out))
        bumpGenerations()
        onResult(out)
      } catch (e: CancellationException) {
        throw e
      } catch (e: NoModelException) {
        setGen(key, Gen(error = e.message))
      } catch (e: Exception) {
        setGen(key, Gen(error = e.message ?: "Generation failed."))
      }
    }
  }

  fun stop(key: String) {
    engine.stop()
    jobs[key]?.cancel()
    val cur = _gens.value[key]
    if (cur != null) setGen(key, cur.copy(running = false))
  }

  // ---- AI study chat -----------------------------------------------------------------------
  val conversations = chatDao.conversations().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  private val _currentConv = MutableStateFlow<Long?>(null)
  val currentConv: StateFlow<Long?> = _currentConv.asStateFlow()
  val messages = _currentConv.flatMapLatest { id -> if (id == null) flowOf(emptyList()) else chatDao.messages(id) }
    .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  private val _mode = MutableStateFlow<TeachMode?>(null)
  val chatMode: StateFlow<TeachMode> =
    combine(_mode, defaultMode) { m, d -> m ?: d }.stateIn(viewModelScope, SharingStarted.Eagerly, TeachMode.SIMPLE)

  fun setChatMode(m: TeachMode) { _mode.value = m }
  fun openConversation(id: Long?) { _currentConv.value = id; clearGen(CHAT) }

  fun newConversation() = openConversation(null)

  fun sendChat(text: String) {
    val q = text.trim()
    if (q.isEmpty() || _gens.value[CHAT]?.running == true) return
    viewModelScope.launch {
      var id = _currentConv.value
      if (id == null) {
        id = chatDao.insert(ConversationEntity(title = q.take(40), mode = chatMode.value.name))
        _currentConv.value = id
      }
      val history = chatDao.messagesOnce(id).map { it.role to it.text }
      chatDao.insert(MessageEntity(conversationId = id, role = "user", text = q))
      runChat(id, history, q)
    }
  }

  private fun runChat(id: Long, history: List<Pair<String, String>>, q: String) {
    generate(CHAT, StudyPrompts.system(chatMode.value, answerLang.value), StudyPrompts.chatPrompt(history, q)) { out ->
      chatDao.insert(MessageEntity(conversationId = id, role = "ai", text = out))
      chatDao.conversation(id)?.let { chatDao.update(it.copy(updatedAt = System.currentTimeMillis())) }
      clearGen(CHAT)
    }
  }

  fun regenerate() {
    val id = _currentConv.value ?: return
    if (_gens.value[CHAT]?.running == true) return
    viewModelScope.launch {
      val all = chatDao.messagesOnce(id).toMutableList()
      if (all.lastOrNull()?.role == "ai") { chatDao.deleteMessage(all.last().id); all.removeAt(all.lastIndex) }
      val lastUser = all.lastOrNull { it.role == "user" } ?: return@launch
      runChat(id, all.dropLast(1).map { it.role to it.text }, lastUser.text)
    }
  }

  fun deleteConversation(id: Long) = viewModelScope.launch {
    chatDao.delete(id); if (_currentConv.value == id) _currentConv.value = null
  }
  fun renameConversation(id: Long, title: String) = viewModelScope.launch {
    chatDao.conversation(id)?.let { chatDao.update(it.copy(title = title.trim().ifBlank { it.title })) }
  }
  fun clearConversation(id: Long) = viewModelScope.launch { chatDao.clearMessages(id) }
  fun deleteAllChats() = viewModelScope.launch { chatDao.deleteAll(); _currentConv.value = null }

  // ---- notes -------------------------------------------------------------------------------
  val noteQuery = MutableStateFlow("")
  val notes = noteQuery.flatMapLatest { noteDao.search(it.trim()) }.stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  suspend fun note(id: Long) = noteDao.get(id)
  fun saveNote(n: NoteEntity, after: (Long) -> Unit = {}) = viewModelScope.launch {
    after(noteDao.upsert(n.copy(updatedAt = System.currentTimeMillis())))
  }
  fun deleteNote(n: NoteEntity) = viewModelScope.launch { noteDao.delete(n) }
  fun toggleFavorite(n: NoteEntity) = saveNote(n.copy(favorite = !n.favorite))

  fun generateNotes(topic: String, style: NoteStyle, defs: Boolean, formulas: Boolean) =
    generate(NOTES, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.notes(topic, style, defs, formulas))

  fun generateTopic(topic: String, options: Set<String>, detailed: Boolean) =
    generate(TOPIC, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.topic(topic, options, detailed))

  fun generateAnswer(q: String, detailed: Boolean) =
    generate(QA, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.question(q, detailed))

  fun generateExamQuestions(subject: String, count: Int) =
    generate(QA, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.examQuestions(subject, count))

  // ---- revision ----------------------------------------------------------------------------
  val flashSets = revDao.sets().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  val results = revDao.results().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  private val _cards = MutableStateFlow<List<FlashcardEntity>>(emptyList())
  val cards: StateFlow<List<FlashcardEntity>> = _cards.asStateFlow()
  private val _quiz = MutableStateFlow<QuizSession?>(null)
  val quiz: StateFlow<QuizSession?> = _quiz.asStateFlow()

  fun generateFlashcards(topic: String, count: Int, source: String? = null) =
    generate(FLASH, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.flashcards(topic, count, source)) { out ->
      val parsed: List<Flashcard> = QuizParser.parseFlashcards(out)
      if (parsed.isEmpty()) {
        setGen(FLASH, Gen(error = "The model's answer could not be read as flashcards. Please try again."))
      } else {
        val sid = revDao.insertSet(FlashcardSetEntity(topic = topic))
        revDao.insertCards(parsed.map { FlashcardEntity(setId = sid, question = it.question, answer = it.answer) })
        _cards.value = revDao.cards(sid)
      }
    }

  fun openSet(id: Long) = viewModelScope.launch { _cards.value = revDao.cards(id) }
  fun deleteSet(id: Long) = viewModelScope.launch { revDao.deleteSet(id) }
  fun deleteResult(id: Long) = viewModelScope.launch { revDao.deleteResult(id) }

  fun startQuiz(topic: String, type: QuizType, count: Int, source: String? = null) {
    _quiz.value = null
    generate(QUIZ, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.quiz(topic, type, count, source)) { out ->
      val qs = QuizParser.parseQuiz(out, type)
      if (qs.isEmpty()) setGen(QUIZ, Gen(error = "The model's answer could not be read as a quiz. Please try again."))
      else { _quiz.value = QuizSession(topic, type, qs); clearGen(QUIZ) }
    }
  }

  fun pick(answer: String) {
    val s = _quiz.value ?: return
    if (s.picked.containsKey(s.index)) return
    _quiz.value = s.copy(picked = s.picked + (s.index to answer))
  }

  fun nextQuestion() {
    val s = _quiz.value ?: return
    if (s.index + 1 < s.questions.size) _quiz.value = s.copy(index = s.index + 1) else finishQuiz()
  }

  private fun finishQuiz() {
    val s = _quiz.value ?: return
    val wrong = s.questions.indices.filter { !s.picked[it]?.trim().equals(s.questions[it].answer.trim(), true) }
      .joinToString("\n") { "${s.questions[it].question} | ${s.questions[it].answer} | ${s.picked[it] ?: "-"}" }
    _quiz.value = s.copy(finished = true)
    viewModelScope.launch {
      revDao.insertResult(QuizResultEntity(topic = s.topic, type = s.type.name, total = s.questions.size, correct = s.correct, wrongText = wrong))
    }
  }

  fun closeQuiz() { _quiz.value = null; clearGen(QUIZ) }

  // ---- planner -----------------------------------------------------------------------------
  val tasks = plannerDao.tasks().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  val subjects = plannerDao.subjects().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  val exams = plannerDao.exams().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  fun saveTask(t: StudyTaskEntity) = viewModelScope.launch {
    val id = plannerDao.upsert(t)
    val realId = if (t.id == 0L) id else t.id
    if (t.remindAt > System.currentTimeMillis() && !t.done) Reminders.schedule(ctx, realId, t.title, t.remindAt)
    else Reminders.cancel(ctx, realId)
  }
  fun toggleTask(t: StudyTaskEntity) = saveTask(t.copy(done = !t.done))
  fun deleteTask(t: StudyTaskEntity) = viewModelScope.launch { Reminders.cancel(ctx, t.id); plannerDao.delete(t) }
  fun addSubject(name: String) = viewModelScope.launch { if (name.isNotBlank()) plannerDao.insertSubject(SubjectEntity(name = name.trim())) }
  fun deleteSubject(s: SubjectEntity) = viewModelScope.launch { plannerDao.deleteSubject(s) }
  fun addExam(title: String, day: Long) = viewModelScope.launch { plannerDao.insertExam(ExamEntity(title = title.trim(), examDay = day)) }
  fun deleteExam(e: ExamEntity) = viewModelScope.launch { plannerDao.deleteExam(e) }

  // ---- progress / streak -------------------------------------------------------------------
  val progress = progressDao.recent().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

  private fun bumpGenerations() = viewModelScope.launch {
    val d = Days.start()
    val cur = progressDao.get(d) ?: StudyProgressEntity(d)
    progressDao.upsert(cur.copy(generations = cur.generations + 1))
  }

  /** Called by study screens when the student leaves; counts time actively spent. */
  fun addStudyTime(startMs: Long) = viewModelScope.launch {
    val secs = (System.currentTimeMillis() - startMs) / 1000
    if (secs < 30) return@launch
    val d = Days.start()
    val cur = progressDao.get(d) ?: StudyProgressEntity(d)
    progressDao.upsert(cur.copy(minutes = cur.minutes + ((secs + 59) / 60).toInt()))
  }

  companion object {
    const val CHAT = "chat"; const val TOPIC = "topic"; const val NOTES = "notes"; const val QA = "qa"
    const val FLASH = "flash"; const val QUIZ = "quiz"; const val PDF = "pdf"; const val IMAGE = "image"

    fun streak(days: List<StudyProgressEntity>, today: Long = Days.start()): Int = Days.streak(days, today)
  }

  // ---- PDF assistant -----------------------------------------------------------------------
  val pdfs = pdfDao.all().stateIn(viewModelScope, SharingStarted.Lazily, emptyList())
  private val _pdfImport = MutableStateFlow<Gen>(Gen())
  val pdfImport: StateFlow<Gen> = _pdfImport.asStateFlow()

  fun importPdf(uri: Uri, displayName: String) = viewModelScope.launch {
    _pdfImport.value = Gen(running = true)
    try {
      val ex = PdfTextExtractor.extract(ctx, uri)
      if (ex.text.isBlank()) {
        _pdfImport.value = Gen(error = "This PDF has no selectable text (it looks scanned). Image-based PDFs are not supported because OCR is not implemented.")
      } else {
        pdfDao.insert(PdfDocEntity(name = displayName, text = ex.text, pages = ex.pages))
        _pdfImport.value = Gen(text = "Imported ${ex.pages} pages.")
      }
    } catch (e: Exception) {
      _pdfImport.value = Gen(error = "Could not read this PDF: ${e.message}")
    }
  }

  fun deletePdf(id: Long) = viewModelScope.launch { pdfDao.delete(id) }
  suspend fun pdf(id: Long) = pdfDao.get(id)

  fun pdfSummarize(doc: PdfDocEntity, part: Int) {
    val chunks = PdfTextExtractor.chunk(doc.text)
    generate(PDF, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.pdfSummary(chunks[part.coerceIn(chunks.indices)]))
  }
  fun pdfAsk(doc: PdfDocEntity, q: String) {
    val ctxText = PdfTextExtractor.relevant(PdfTextExtractor.chunk(doc.text), q)
    generate(PDF, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.pdfAsk(ctxText, q))
  }
  fun pdfNotes(doc: PdfDocEntity, part: Int) {
    val chunks = PdfTextExtractor.chunk(doc.text)
    generate(PDF, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.pdfNotes(chunks[part.coerceIn(chunks.indices)]))
  }
  fun pdfQuiz(doc: PdfDocEntity, part: Int, type: QuizType, count: Int) {
    val chunks = PdfTextExtractor.chunk(doc.text)
    startQuiz(doc.name, type, count, chunks[part.coerceIn(chunks.indices)])
  }

  // ---- image assistant ---------------------------------------------------------------------
  fun askImage(bitmap: Bitmap, question: String) =
    generate(IMAGE, StudyPrompts.toolSystem(answerLang.value), StudyPrompts.imageQuestion(question), images = listOf(bitmap))
}
