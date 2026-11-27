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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.NoteStyle
import com.nexvora.aischolar.data.NoteEntity
import com.nexvora.aischolar.ui.Route
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import com.nexvora.aischolar.util.PdfExporter

@Composable
private fun rememberHasModel(vm: ScholarViewModel, mvm: ModelManagerViewModel): Boolean {
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  return remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
}

private val topicOptions = listOf("Examples", "Important points", "Key concepts", "Summary", "Related questions")

@Composable
fun TopicScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.TOPIC]
  val hasModel = rememberHasModel(vm, mvm)
  var topic by remember { mutableStateOf("") }
  var detailed by remember { mutableStateOf(false) }
  val opts = remember { mutableStateListOf("Examples", "Important points", "Summary") }
  val lang by vm.answerLang.collectAsStateWithLifecycle()
  StudyTimer { vm.addStudyTime(it) }
  NexScaffold("Topic Explanation", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!hasModel) NoModelBanner(openModels)
      NexField(topic, { topic = it }, "Topic (e.g. Photosynthesis, নিউটনের সূত্র)", singleLine = true)
      Subtle("Answer language: ${lang.label} (change in Settings → Language)")
      ChipRow(listOf(false, true), detailed, { if (it) "Detailed" else "Simple" }) { detailed = it }
      Subtle("Include:")
      FlowChips(topicOptions, opts)
      GradientButton("Explain", { vm.generateTopic(topic.trim(), opts.toSet(), detailed) }, Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome,
        enabled = topic.isNotBlank() && hasModel && gen?.running != true)
      val ctx = LocalContext.current
      AiOutput(gen, { vm.stop(ScholarViewModel.TOPIC) }) { text ->
        IconButton({ vm.saveNote(NoteEntity(title = topic.trim().ifBlank { "Explanation" }, body = text, kind = "EXPLANATION")); android.widget.Toast.makeText(ctx, "Saved to Library", android.widget.Toast.LENGTH_SHORT).show() }) {
          Icon(Icons.Filled.BookmarkAdd, "Save to library", tint = Nex.Cyan)
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FlowChips(all: List<String>, selected: MutableList<String>) {
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    all.forEach { o ->
      FilterChip(o in selected, { if (o in selected) selected.remove(o) else selected.add(o) }, { Text(o) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Nex.Purple, selectedLabelColor = androidx.compose.ui.graphics.Color.White, labelColor = Nex.Text2))
    }
  }
}

@Composable
fun QaScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.QA]
  val hasModel = rememberHasModel(vm, mvm)
  var q by remember { mutableStateOf("") }
  var detailed by remember { mutableStateOf(false) }
  var subject by remember { mutableStateOf("") }
  var last by remember { mutableStateOf("") }
  val ctx = LocalContext.current
  StudyTimer { vm.addStudyTime(it) }
  NexScaffold("Question Answering", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!hasModel) NoModelBanner(openModels)
      Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { NexField(q, { q = it }, "Ask a question", minLines = 2) }
        VoiceInputButton { q = (q + " " + it).trim() }
      }
      ChipRow(listOf(false, true), detailed, { if (it) "Detailed answer" else "Short answer" }) { detailed = it }
      GradientButton("Get answer", { last = q.trim(); vm.generateAnswer(q.trim(), detailed) }, Modifier.fillMaxWidth(), Icons.Filled.QuestionAnswer,
        enabled = q.isNotBlank() && hasModel && gen?.running != true)
      HorizontalDivider(color = Nex.Card)
      SectionTitle("Important exam questions")
      NexField(subject, { subject = it }, "Subject or chapter", singleLine = true)
      OutlineButton("Generate 5 exam questions with answers", { last = subject; vm.generateExamQuestions(subject.trim(), 5) }, Modifier.fillMaxWidth(), enabled = subject.isNotBlank() && hasModel && gen?.running != true)
      Subtle("For MCQ practice use Revision Assistant → Quiz.")
      AiOutput(gen, { vm.stop(ScholarViewModel.QA) }) { text ->
        IconButton({ vm.saveNote(NoteEntity(title = last.take(50).ifBlank { "Q&A" }, body = text, kind = "QA")); android.widget.Toast.makeText(ctx, "Saved to Library", android.widget.Toast.LENGTH_SHORT).show() }) {
          Icon(Icons.Filled.BookmarkAdd, "Save to library", tint = Nex.Cyan)
        }
        IconButton({ q = "Follow-up: "; }) { Icon(Icons.Filled.Reply, "Ask a follow-up", tint = Nex.Cyan) }
      }
    }
  }
}

@Composable
fun NotesScreen(vm: ScholarViewModel, back: () -> Unit, go: (String) -> Unit) {
  val notes by vm.notes.collectAsStateWithLifecycle()
  val q by vm.noteQuery.collectAsStateWithLifecycle()
  var favOnly by remember { mutableStateOf(false) }
  val list = if (favOnly) notes.filter { it.favorite } else notes
  NexScaffold("Smart Notes", back, actions = {
    IconButton({ favOnly = !favOnly }) { Icon(if (favOnly) Icons.Filled.Star else Icons.Filled.StarBorder, "Favorites only") }
  }) { pad ->
    Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
      NexField(q, { vm.noteQuery.value = it }, "Search notes", singleLine = true)
      Spacer(Modifier.height(8.dp))
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        GradientButton("Generate with AI", { go(Route.NOTEGEN) }, icon = Icons.Filled.AutoAwesome)
        OutlineButton("Write note", { go("${Route.NOTE}/0") })
      }
      Spacer(Modifier.height(8.dp))
      if (list.isEmpty()) EmptyState(Icons.Filled.EditNote, "No notes", "Generate notes with AI or write your own.")
      LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
        items(list, key = { it.id }) { n ->
          GlassCard(Modifier.fillMaxWidth(), onClick = { go("${Route.NOTE}/${n.id}") }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Column(Modifier.weight(1f)) {
                Text(n.title, color = Nex.Text, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                Subtle(n.body.replace("\n", " ").take(100))
                Subtle(n.kind.lowercase().replaceFirstChar { it.uppercase() } + " • " + java.text.SimpleDateFormat("MMM d, yyyy").format(n.updatedAt))
              }
              IconButton({ vm.toggleFavorite(n) }) { Icon(if (n.favorite) Icons.Filled.Star else Icons.Filled.StarBorder, "Favorite", tint = Nex.Warn) }
              IconButton({ vm.deleteNote(n) }) { Icon(Icons.Filled.Delete, "Delete", tint = Nex.Text2) }
            }
          }
        }
      }
    }
  }
}

@Composable
fun NoteGenerateScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.NOTES]
  val hasModel = rememberHasModel(vm, mvm)
  var topic by remember { mutableStateOf("") }
  var style by remember { mutableStateOf(NoteStyle.SHORT) }
  var defs by remember { mutableStateOf(true) }
  var formulas by remember { mutableStateOf(false) }
  val ctx = LocalContext.current
  StudyTimer { vm.addStudyTime(it) }
  NexScaffold("Generate Notes", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!hasModel) NoModelBanner(openModels)
      NexField(topic, { topic = it }, "Topic or chapter", singleLine = true)
      ChipRow(NoteStyle.entries, style, { it.label }) { style = it }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(defs, { defs = it }); Text("Important definitions", color = Nex.Text) }
      Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(formulas, { formulas = it }); Text("Formulas (if relevant)", color = Nex.Text) }
      GradientButton("Generate notes", { vm.generateNotes(topic.trim(), style, defs, formulas) }, Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome,
        enabled = topic.isNotBlank() && hasModel && gen?.running != true)
      AiOutput(gen, { vm.stop(ScholarViewModel.NOTES) }) { text ->
        IconButton({
          vm.saveNote(NoteEntity(title = topic.trim(), body = text)) { id -> vm.clearGen(ScholarViewModel.NOTES) }
          android.widget.Toast.makeText(ctx, "Note saved", android.widget.Toast.LENGTH_SHORT).show()
        }) { Icon(Icons.Filled.Save, "Save note", tint = Nex.Cyan) }
        IconButton({ val f = PdfExporter.export(ctx, topic.ifBlank { "Notes" }, text); PdfExporter.share(ctx, f) }) { Icon(Icons.Filled.PictureAsPdf, "Export PDF", tint = Nex.Cyan) }
      }
    }
  }
}

@Composable
fun NoteEditorScreen(vm: ScholarViewModel, id: Long, back: () -> Unit) {
  val ctx = LocalContext.current
  var note by remember { mutableStateOf<NoteEntity?>(null) }
  var title by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }
  var loaded by remember { mutableStateOf(id == 0L) }
  LaunchedEffect(id) { if (id != 0L) { vm.note(id)?.let { note = it; title = it.title; body = it.body }; loaded = true } }
  NexScaffold(if (id == 0L) "New note" else "Edit note", back, actions = {
    IconButton({ if (title.isNotBlank() || body.isNotBlank()) { val f = PdfExporter.export(ctx, title.ifBlank { "Note" }, body); PdfExporter.share(ctx, f) } }) { Icon(Icons.Filled.PictureAsPdf, "Export PDF") }
    IconButton({ shareText(ctx, "$title\n\n$body") }) { Icon(Icons.Filled.Share, "Share") }
  }) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!loaded) CircularProgressIndicator(color = Nex.Cyan)
      NexField(title, { title = it }, "Title", singleLine = true)
      NexField(body, { body = it }, "Note", minLines = 10)
      GradientButton("Save", {
        vm.saveNote((note ?: NoteEntity(title = "", body = "")).copy(title = title.ifBlank { "Untitled" }, body = body)) { back() }
      }, Modifier.fillMaxWidth(), Icons.Filled.Save, enabled = loaded && (title.isNotBlank() || body.isNotBlank()))
    }
  }
}
