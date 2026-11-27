package com.nexvora.aischolar.ui.screens

import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.QuizType
import com.nexvora.aischolar.data.NoteEntity
import com.nexvora.aischolar.data.PdfDocEntity
import com.nexvora.aischolar.ui.Route
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import com.nexvora.aischolar.util.PdfExporter

// ---------------------------------------------------------------- Premium
@Composable
fun PremiumScreen(vm: ScholarViewModel, back: () -> Unit, go: (String) -> Unit) {
  val configured = vm.entitlements.billingConfigured
  val premium = vm.entitlements.isPremium
  NexScaffold("Premium Packages", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      GlassCard(Modifier.fillMaxWidth(), accent = true) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.WorkspacePremium, null, tint = Nex.Warn, modifier = Modifier.size(44.dp)); Spacer(Modifier.width(12.dp))
          Column { Text("Go Premium", color = Nex.Warn, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold); Subtle("Unlock the full potential of NexVora AI Scholar") }
        }
      }
      GlassCard(Modifier.fillMaxWidth()) {
        Text("Subscription status", color = Nex.Text, fontWeight = FontWeight.SemiBold)
        Subtle(if (premium) "Premium active" else "Free plan")
        if (!configured) { Spacer(Modifier.height(6.dp)); Text("Purchases are not available in this build: no billing provider is configured, so plans below are a preview only. Nothing is charged and nothing is unlocked by tapping.", color = Nex.Warn, fontSize = 12.sp) }
      }
      SectionTitle("Free vs Premium")
      Compare("Basic AI study chat", true, true)
      Compare("Local model management", true, true)
      Compare("Basic notes & revision tools", true, true)
      Compare("Expanded study features*", false, true)
      Compare("Additional AI study tools*", false, true)
      Compare("Premium themes*", false, true)
      Compare("Advanced notes & quiz features*", false, true)
      Compare("Priority feature access*", false, true)
      Subtle("*Planned. These are not implemented in version 1.0.0.")
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        PlanCard("Monthly", "৳99", "per month (proposed)", Modifier.weight(1f))
        PlanCard("Yearly", "৳699", "per year (proposed)", Modifier.weight(1f))
      }
      OutlineButton("Restore purchase", {}, Modifier.fillMaxWidth(), enabled = false)
      Subtle("Restore is disabled until billing is configured.")
      Row { TextButton({ go(Route.PRIVACY) }) { Text("Privacy", color = Nex.Cyan) }; TextButton({ go(Route.LEGAL) }) { Text("Terms & legal notices", color = Nex.Cyan) } }
    }
  }
}

@Composable private fun Compare(label: String, free: Boolean, premium: Boolean) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Text(label, color = Nex.Text, modifier = Modifier.weight(1f), fontSize = 14.sp)
    Icon(if (free) Icons.Filled.Check else Icons.Filled.Close, "Free", tint = if (free) Nex.Good else Nex.Text2, modifier = Modifier.width(48.dp))
    Icon(if (premium) Icons.Filled.Check else Icons.Filled.Close, "Premium", tint = Nex.Good, modifier = Modifier.width(48.dp))
  }
}

@Composable private fun PlanCard(name: String, price: String, sub: String, modifier: Modifier) {
  GlassCard(modifier) {
    Text(name, color = Nex.Text2); Text(price, color = Nex.Text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold); Subtle(sub)
    Spacer(Modifier.height(8.dp)); OutlineButton("Unavailable", {}, Modifier.fillMaxWidth(), enabled = false)
  }
}

// ---------------------------------------------------------------- Library
@Composable
fun LibraryScreen(vm: ScholarViewModel, go: (String) -> Unit) {
  val convs by vm.conversations.collectAsStateWithLifecycle()
  val notes by vm.notes.collectAsStateWithLifecycle()
  val sets by vm.flashSets.collectAsStateWithLifecycle()
  val results by vm.results.collectAsStateWithLifecycle()
  val pdfs by vm.pdfs.collectAsStateWithLifecycle()
  val q by vm.noteQuery.collectAsStateWithLifecycle()
  var filter by remember { mutableStateOf("All") }
  val filters = listOf("All", "Chats", "Explanations", "Notes", "Flashcards", "Quizzes", "PDFs", "Favorites")
  fun show(f: String) = filter == "All" || filter == f
  fun match(s: String) = q.isBlank() || s.contains(q, true)

  NexScaffold("Library") { pad ->
    Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      NexField(q, { vm.noteQuery.value = it }, "Search library", singleLine = true)
      ChipRow(filters, filter, { it }) { filter = it }
      if (show("Chats")) { SectionTitle("Saved AI conversations"); convs.filter { match(it.title) }.forEach { c ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { vm.openConversation(c.id); go(Route.CHAT) }) { Text(c.title, color = Nex.Text, maxLines = 1) } }
        if (convs.isEmpty()) Subtle("None yet") }
      val noteList = notes.filter { n -> (filter == "Favorites" && n.favorite) || (filter != "Favorites" && (filter == "All" || (filter == "Explanations" && n.kind in listOf("EXPLANATION", "QA")) || (filter == "Notes" && n.kind in listOf("NOTE", "PDF_SUMMARY")))) }
      if (filter in listOf("All", "Explanations", "Notes", "Favorites")) { SectionTitle(if (filter == "Explanations") "Saved explanations & answers" else if (filter == "Favorites") "Favorite content" else "Notes & explanations")
        noteList.forEach { n -> GlassCard(Modifier.fillMaxWidth(), onClick = { go("${Route.NOTE}/${n.id}") }) { Text(n.title, color = Nex.Text, maxLines = 1); Subtle(n.kind.lowercase()) } }
        if (noteList.isEmpty()) Subtle("None yet") }
      if (show("Flashcards")) { SectionTitle("Flashcard sets"); sets.filter { match(it.topic) }.forEach { s ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { vm.openSet(s.id); go(Route.REVISION) }) { Text(s.topic, color = Nex.Text, maxLines = 1) } }
        if (sets.isEmpty()) Subtle("None yet") }
      if (show("Quizzes")) { SectionTitle("Quiz history"); results.filter { match(it.topic) }.forEach { r ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.REVISION) }) { Text("${r.topic} — ${r.correct}/${r.total}", color = Nex.Text, maxLines = 1) } }
        if (results.isEmpty()) Subtle("None yet") }
      if (show("PDFs")) { SectionTitle("Imported PDFs"); pdfs.filter { match(it.name) }.forEach { p ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.PDF) }) { Text(p.name, color = Nex.Text, maxLines = 1); Subtle("${p.pages} pages") } }
        if (pdfs.isEmpty()) Subtle("None yet") }
      Spacer(Modifier.height(16.dp))
    }
  }
}

// ---------------------------------------------------------------- PDF assistant
@Composable
fun PdfScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val ctx = LocalContext.current
  val pdfs by vm.pdfs.collectAsStateWithLifecycle()
  val imp by vm.pdfImport.collectAsStateWithLifecycle()
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.PDF]
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val hasModel = remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
  var selId by remember { mutableStateOf<Long?>(null) }
  var part by remember { mutableIntStateOf(0) }
  var question by remember { mutableStateOf("") }
  val doc: PdfDocEntity? = pdfs.firstOrNull { it.id == selId }
  val quiz by vm.quiz.collectAsStateWithLifecycle()
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
    uri ?: return@rememberLauncherForActivityResult
    val name = ctx.contentResolver.query(uri, null, null, null, null)?.use { c -> if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)) else null } ?: "document.pdf"
    vm.importPdf(uri, name)
  }
  if (quiz != null) { RevisionScreenQuizBridge(vm); return }
  StudyTimer { vm.addStudyTime(it) }
  NexScaffold("PDF Study Assistant", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!hasModel) NoModelBanner(openModels)
      GradientButton("Import PDF", { picker.launch(arrayOf("application/pdf")) }, Modifier.fillMaxWidth(), Icons.Filled.UploadFile)
      Subtle("Text is read on your device. Scanned/image-only PDFs are not supported (no OCR).")
      if (imp.running) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Nex.Cyan)
      imp.error?.let { ErrorBox(it) }
      pdfs.forEach { p ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { selId = p.id; part = 0; vm.clearGen(ScholarViewModel.PDF) }, accent = p.id == selId) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(p.name, color = Nex.Text, maxLines = 1); Subtle("${p.pages} pages • ${p.text.length / 1000}k characters") }
            IconButton({ vm.deletePdf(p.id); if (selId == p.id) selId = null }) { Icon(Icons.Filled.Delete, "Delete", tint = Nex.Text2) }
          }
        }
      }
      if (doc != null) {
        val parts = com.nexvora.aischolar.util.PdfTextExtractor.chunk(doc.text).size
        SectionTitle("Work with “${doc.name}”")
        if (parts > 1) { Subtle("Long document: summaries, notes and quizzes use one part (~5,000 characters) at a time."); ChipRow((0 until parts).toList(), part, { "Part ${it + 1}" }) { part = it } }
        val busy = gen?.running == true || !hasModel
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlineButton("Summarize", { vm.pdfSummarize(doc, part) }, enabled = !busy)
          OutlineButton("Notes", { vm.pdfNotes(doc, part) }, enabled = !busy)
          OutlineButton("Quiz", { vm.pdfQuiz(doc, part, QuizType.MCQ, 5) }, enabled = !busy)
        }
        NexField(question, { question = it }, "Ask about this document", singleLine = true)
        GradientButton("Ask", { vm.pdfAsk(doc, question.trim()) }, Modifier.fillMaxWidth(), enabled = !busy && question.isNotBlank())
        AiOutput(gen, { vm.stop(ScholarViewModel.PDF) }) { text ->
          IconButton({ vm.saveNote(NoteEntity(title = doc.name.removeSuffix(".pdf"), body = text, kind = "PDF_SUMMARY")); android.widget.Toast.makeText(ctx, "Saved", android.widget.Toast.LENGTH_SHORT).show() }) { Icon(Icons.Filled.Save, "Save", tint = Nex.Cyan) }
          IconButton({ PdfExporter.share(ctx, PdfExporter.export(ctx, doc.name, text)) }) { Icon(Icons.Filled.PictureAsPdf, "Export PDF", tint = Nex.Cyan) }
        }
      }
    }
  }
}

@Composable private fun RevisionScreenQuizBridge(vm: ScholarViewModel) {
  val s by vm.quiz.collectAsStateWithLifecycle()
  s?.let { QuizPlayPublic(vm, it) }
}

// ---------------------------------------------------------------- Image assistant
@Composable
fun ImageScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val ctx = LocalContext.current
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.IMAGE]
  var bmp by remember { mutableStateOf<Bitmap?>(null) }
  var q by remember { mutableStateOf("") }
  var err by remember { mutableStateOf<String?>(null) }
  val vtask = vm.engine.visionTask(mvm)
  val visionModels = remember(ui.modelDownloadStatus) { vtask?.models?.filter { mvm.isModelDownloaded(it) && vtask.isVisionEnabled(it) }.orEmpty() }
  val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
    uri ?: return@rememberLauncherForActivityResult
    try {
      val src = android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)
      bmp = android.graphics.ImageDecoder.decodeBitmap(src) { d, info, _ ->
        d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        val max = 1024; val s = maxOf(info.size.width, info.size.height)
        if (s > max) d.setTargetSize(info.size.width * max / s, info.size.height * max / s)
      }
      err = null
    } catch (e: Exception) { err = "Could not open image: ${e.message}" }
  }
  StudyTimer { vm.addStudyTime(it) }
  NexScaffold("Ask Image", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (visionModels.isEmpty()) {
        GlassCard(Modifier.fillMaxWidth(), onClick = openModels, accent = true) {
          Text("Image understanding needs a vision-capable model", color = Nex.Text, fontWeight = FontWeight.SemiBold)
          Subtle("A text-only model cannot read images. Download a model tagged “Image” in Model Center (for example a Gemma 3n variant if listed), then select it. This feature stays disabled until then.")
        }
      }
      OutlineButton("Choose image", { picker.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, Modifier.fillMaxWidth())
      err?.let { ErrorBox(it) }
      bmp?.let { Image(it.asImageBitmap(), "Selected image", Modifier.fillMaxWidth().heightIn(max = 280.dp)) }
      NexField(q, { q = it }, "Ask about the image (or leave blank to explain it)")
      GradientButton("Ask", { bmp?.let { vm.askImage(it, q) } }, Modifier.fillMaxWidth(), Icons.Filled.AutoAwesome, enabled = bmp != null && visionModels.isNotEmpty() && gen?.running != true)
      AiOutput(gen, { vm.stop(ScholarViewModel.IMAGE) })
      Subtle("Image answers are untested on real devices in this release; accuracy depends on the model.")
    }
  }
}

// ---------------------------------------------------------------- Voice learning
@Composable
fun VoiceScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, back: () -> Unit, openModels: () -> Unit) {
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.QA]
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val hasModel = remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
  var heard by remember { mutableStateOf("") }
  var lang by remember { mutableStateOf("en-US") }
  val speaker = rememberSpeaker()
  NexScaffold("Voice Learning", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
      if (!hasModel) NoModelBanner(openModels)
      Subtle("Speak a question; the answer is read aloud. Speech recognition and voices come from your device's speech services (offline only if language packs are installed).")
      ChipRow(listOf("en-US", "bn-BD"), lang, { if (it == "en-US") "English" else "বাংলা" }) { lang = it }
      Row(verticalAlignment = Alignment.CenterVertically) {
        VoiceInputButton(lang) { heard = it; vm.generateAnswer(it, false) }
        Text("Tap the mic and ask", color = Nex.Text)
      }
      if (heard.isNotBlank()) GlassCard(Modifier.fillMaxWidth()) { Subtle("You asked"); Text(heard, color = Nex.Text) }
      AiOutput(gen, { vm.stop(ScholarViewModel.QA) })
      if (gen != null && !gen.running && gen.text.isNotBlank()) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GradientButton("Play answer", { speaker.speak(gen.text) }, icon = Icons.Filled.PlayArrow)
          OutlineButton("Stop audio", { speaker.stop() })
        }
      }
    }
  }
}
