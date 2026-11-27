package com.nexvora.aischolar.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.QuizType
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*

@Composable
fun RevisionScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, go: (String) -> Unit, openModels: () -> Unit) {
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val hasModel = remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
  val quiz by vm.quiz.collectAsStateWithLifecycle()
  var tab by remember { mutableIntStateOf(0) }
  StudyTimer { vm.addStudyTime(it) }

  if (quiz != null) { QuizPlay(vm, quiz!!, onClose = { vm.closeQuiz() }); return }

  NexScaffold("Revision Assistant", back) { pad ->
    Column(Modifier.padding(pad)) {
      TabRow(tab, containerColor = Color.Transparent, contentColor = Nex.Cyan) {
        listOf("Flashcards", "Quiz", "History").forEachIndexed { i, t -> Tab(tab == i, { tab = i }, text = { Text(t) }) }
      }
      Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!hasModel && tab != 2) NoModelBanner(openModels)
        when (tab) {
          0 -> FlashcardTab(vm, hasModel)
          1 -> QuizTab(vm, hasModel)
          else -> HistoryTab(vm)
        }
      }
    }
  }
}

@Composable
private fun FlashcardTab(vm: ScholarViewModel, hasModel: Boolean) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.FLASH]
  val sets by vm.flashSets.collectAsStateWithLifecycle()
  val cards by vm.cards.collectAsStateWithLifecycle()
  var topic by remember { mutableStateOf("") }
  var idx by remember { mutableIntStateOf(0) }
  var shown by remember { mutableStateOf(false) }
  NexField(topic, { topic = it }, "Topic or chapter", singleLine = true)
  GradientButton("Generate 8 flashcards", { vm.generateFlashcards(topic.trim(), 8); idx = 0; shown = false }, Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome,
    enabled = topic.isNotBlank() && hasModel && gen?.running != true)
  if (gen?.running == true) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Nex.Cyan); OutlineButton("Stop", { vm.stop(ScholarViewModel.FLASH) }) }
  gen?.error?.let { ErrorBox(it) }
  if (cards.isNotEmpty()) {
    val c = cards[idx.coerceIn(cards.indices)]
    GlassCard(Modifier.fillMaxWidth().heightIn(min = 160.dp), onClick = { shown = !shown }, accent = true) {
      Subtle("Card ${idx + 1} of ${cards.size} • tap to flip")
      Spacer(Modifier.height(10.dp))
      Text(if (shown) c.answer else c.question, color = if (shown) Nex.Cyan else Nex.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlineButton("Previous", { idx = (idx - 1).coerceAtLeast(0); shown = false }, enabled = idx > 0)
      GradientButton("Next", { idx = (idx + 1).coerceAtMost(cards.lastIndex); shown = false }, enabled = idx < cards.lastIndex)
    }
  }
  SectionTitle("Saved sets")
  if (sets.isEmpty()) Subtle("Generated flashcard sets are saved here.")
  sets.forEach { s ->
    GlassCard(Modifier.fillMaxWidth(), onClick = { vm.openSet(s.id); idx = 0; shown = false }) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Text(s.topic, color = Nex.Text, modifier = Modifier.weight(1f), maxLines = 1)
        IconButton({ vm.deleteSet(s.id) }) { Icon(Icons.Filled.Delete, "Delete set", tint = Nex.Text2) }
      }
    }
  }
}

@Composable
private fun QuizTab(vm: ScholarViewModel, hasModel: Boolean) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.QUIZ]
  var topic by remember { mutableStateOf("") }
  var type by remember { mutableStateOf(QuizType.MCQ) }
  var count by remember { mutableIntStateOf(5) }
  NexField(topic, { topic = it }, "Topic or chapter", singleLine = true)
  ChipRow(QuizType.entries, type, { it.label }) { type = it }
  ChipRow(listOf(3, 5, 10), count, { "$it questions" }) { count = it }
  GradientButton("Start quiz", { vm.startQuiz(topic.trim(), type, count) }, Modifier.fillMaxWidth(), Icons.Filled.PlayArrow,
    enabled = topic.isNotBlank() && hasModel && gen?.running != true)
  if (gen?.running == true) { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Nex.Cyan); Subtle("The AI is writing your questions…"); OutlineButton("Stop", { vm.stop(ScholarViewModel.QUIZ) }) }
  gen?.error?.let { ErrorBox(it) }
  Subtle("Questions are generated by the on-device model and can contain mistakes. Check important facts.")
}

@Composable
private fun QuizPlay(vm: ScholarViewModel, s: com.nexvora.aischolar.ui.QuizSession, onClose: () -> Unit) {
  NexScaffold("Quiz: ${s.topic}", onClose) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (s.finished) {
        GlassCard(Modifier.fillMaxWidth(), accent = true) {
          Text("Score: ${s.correct} / ${s.questions.size}", color = Nex.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
          Subtle("Saved to Revision → History")
        }
        s.questions.forEachIndexed { i, q ->
          val ok = s.picked[i]?.trim().equals(q.answer.trim(), true)
          GlassCard(Modifier.fillMaxWidth()) {
            Text("${i + 1}. ${q.question}", color = Nex.Text)
            Text("Answer: ${q.answer}", color = if (ok) Nex.Good else Nex.Bad)
            if (!ok) Subtle("Your answer: ${s.picked[i] ?: "—"}")
            if (q.explanation.isNotBlank()) Subtle(q.explanation)
          }
        }
        GradientButton("Done", onClose, Modifier.fillMaxWidth())
        return@Column
      }
      val q = s.questions[s.index]
      val chosen = s.picked[s.index]
      Subtle("Question ${s.index + 1} of ${s.questions.size}")
      LinearProgressIndicator({ (s.index + 1f) / s.questions.size }, Modifier.fillMaxWidth(), color = Nex.Cyan)
      Text(q.question, color = Nex.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
      if (s.type == QuizType.SHORT) {
        if (chosen == null) GradientButton("Show model answer", { vm.pick("(revealed)") }, Modifier.fillMaxWidth())
        else {
          GlassCard(Modifier.fillMaxWidth(), accent = true) { Text(q.answer, color = Nex.Cyan); if (q.explanation.isNotBlank()) Subtle(q.explanation) }
          Subtle("Did you know it?")
        }
      } else q.options.forEach { opt ->
        val right = opt.trim().equals(q.answer.trim(), true)
        val color = when { chosen == null -> Nex.Text; right -> Nex.Good; opt == chosen -> Nex.Bad; else -> Nex.Text2 }
        GlassCard(Modifier.fillMaxWidth(), onClick = { vm.pick(opt) }) { Text(opt, color = color) }
      }
      if (chosen != null && s.type != QuizType.SHORT && q.explanation.isNotBlank()) Subtle(q.explanation)
      if (chosen != null) GradientButton(if (s.index + 1 < s.questions.size) "Next" else "Finish", { vm.nextQuestion() }, Modifier.fillMaxWidth())
    }
  }
}

@Composable
private fun HistoryTab(vm: ScholarViewModel) {
  val results by vm.results.collectAsStateWithLifecycle()
  if (results.isEmpty()) { EmptyState(Icons.Filled.History, "No quizzes yet", "Finish a quiz to see your history and review wrong answers."); return }
  val avg = results.sumOf { it.correct } * 100 / maxOf(1, results.sumOf { it.total })
  GlassCard(Modifier.fillMaxWidth(), accent = true) {
    Text("Overall accuracy: $avg%", color = Nex.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
    Subtle("${results.size} quizzes taken")
  }
  results.forEach { r ->
    var open by remember(r.id) { mutableStateOf(false) }
    GlassCard(Modifier.fillMaxWidth(), onClick = { open = !open }) {
      Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
          Text(r.topic, color = Nex.Text, maxLines = 1)
          Subtle("${r.type} • ${r.correct}/${r.total} • ${java.text.SimpleDateFormat("MMM d, HH:mm").format(r.takenAt)}")
        }
        IconButton({ vm.deleteResult(r.id) }) { Icon(Icons.Filled.Delete, "Delete", tint = Nex.Text2) }
      }
      if (open) {
        if (r.wrongText.isBlank()) Text("No wrong answers 🎉", color = Nex.Good)
        else r.wrongText.lines().forEach { l ->
          val p = l.split(" | ")
          Text("✗ ${p.getOrNull(0)}", color = Nex.Text)
          Subtle("Correct: ${p.getOrNull(1)}   You: ${p.getOrNull(2)}")
          Spacer(Modifier.height(4.dp))
        }
      }
    }
  }
}

@Composable
fun QuizPlayPublic(vm: ScholarViewModel, s: com.nexvora.aischolar.ui.QuizSession) = QuizPlay(vm, s) { vm.closeQuiz() }
