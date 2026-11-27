package com.nexvora.aischolar.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ui.Days
import com.nexvora.aischolar.ui.Route
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*

private data class Feature(val title: String, val icon: ImageVector, val route: String)

private val features = listOf(
  Feature("AI Study Chat", Icons.Filled.Chat, Route.CHAT),
  Feature("Topic Explanation", Icons.Filled.MenuBook, Route.TOPIC),
  Feature("Smart Notes", Icons.Filled.EditNote, Route.NOTES),
  Feature("Q&A Assistant", Icons.Filled.QuestionAnswer, Route.QA),
  Feature("Revision Assistant", Icons.Filled.Autorenew, Route.REVISION),
  Feature("Study Planner", Icons.Filled.CalendarMonth, Route.PLANNER),
  Feature("PDF Assistant", Icons.Filled.PictureAsPdf, Route.PDF),
  Feature("Ask Image", Icons.Filled.Image, Route.IMAGE),
  Feature("Voice Learning", Icons.Filled.Mic, Route.VOICE),
)

@Composable
fun HomeScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, go: (String) -> Unit) {
  val ctx = LocalContext.current
  val name by vm.studentName.collectAsStateWithLifecycle()
  val progress by vm.progress.collectAsStateWithLifecycle()
  val tasks by vm.tasks.collectAsStateWithLifecycle()
  val convs by vm.conversations.collectAsStateWithLifecycle()
  val notes by vm.notes.collectAsStateWithLifecycle()
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val hasModel = remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
  val online = remember { isOnline(ctx) }

  val today = Days.start()
  val todayRow = progress.firstOrNull { it.day == today }
  val todayTasks = tasks.filter { it.dueDay == today }
  val pct = if (todayTasks.isEmpty()) 0 else todayTasks.count { it.done } * 100 / todayTasks.size
  val upcoming = tasks.filter { !it.done && it.dueDay >= today }.take(3)

  NexBackground {
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(if (name.isBlank()) "Hello, Scholar!" else "Hello, $name!", color = Nex.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Subtle("Let's learn something new today.")
          }
          AssistChip({}, label = { Text(if (online) "Online" else "Offline") },
            leadingIcon = { Icon(if (online) Icons.Filled.Wifi else Icons.Filled.WifiOff, null, tint = if (online) Nex.Good else Nex.Warn) })
        }
      }
      if (!hasModel) item { NoModelBanner { go(Route.MODELS) } }
      item {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Stat("🔥", "${ScholarViewModel.streak(progress)}", "Day streak", Modifier.weight(1f))
          Stat("⏱", "${todayRow?.minutes ?: 0}", "Study min today", Modifier.weight(1f))
          Stat("✅", if (todayTasks.isEmpty()) "–" else "$pct%", "Today's tasks", Modifier.weight(1f))
        }
      }
      item { SectionTitle("Study tools") }
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          features.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
              row.forEach { f ->
                GlassCard(Modifier.weight(1f).height(96.dp), onClick = { go(f.route) }) {
                  Icon(f.icon, null, tint = Nex.Cyan, modifier = Modifier.size(28.dp))
                  Spacer(Modifier.height(6.dp))
                  Text(f.title, color = Nex.Text, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                }
              }
            }
          }
        }
      }
      item { SectionTitle("Upcoming study tasks") }
      if (upcoming.isEmpty()) item { Subtle("No upcoming tasks. Add some in Study Planner.") }
      else items(upcoming.size) { i ->
        val t = upcoming[i]
        GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.PLANNER) }) {
          Text(t.title, color = Nex.Text, fontWeight = FontWeight.SemiBold)
          Subtle("${if (t.subject.isBlank()) "" else t.subject + " • "}${t.durationMin} min • ${if (t.dueDay == today) "Today" else java.text.SimpleDateFormat("EEE, MMM d").format(t.dueDay)}")
        }
      }
      item { SectionTitle("Recent study activity") }
      val recent = convs.take(2)
      if (recent.isEmpty() && notes.isEmpty()) item { Subtle("Your chats, notes and quizzes will appear here.") }
      items(recent.size) { i ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { vm.openConversation(recent[i].id); go(Route.CHAT) }) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Chat, null, tint = Nex.Purple2); Spacer(Modifier.width(10.dp))
            Text(recent[i].title, color = Nex.Text, maxLines = 1)
          }
        }
      }
      item { SectionTitle("Saved notes") }
      val fav = notes.filter { it.favorite }.ifEmpty { notes }.take(3)
      if (fav.isEmpty()) item { Subtle("No notes yet. Generate some in Smart Notes.") }
      items(fav.size) { i ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { go("${Route.NOTE}/${fav[i].id}") }) {
          Text(fav[i].title, color = Nex.Text, fontWeight = FontWeight.SemiBold, maxLines = 1)
          Subtle(fav[i].body.replace("\n", " ").take(90))
        }
      }
      item {
        GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.PREMIUM) }, accent = true) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.WorkspacePremium, null, tint = Nex.Warn, modifier = Modifier.size(32.dp)); Spacer(Modifier.width(12.dp))
            Column { Text("NexVora Premium", color = Nex.Text, fontWeight = FontWeight.Bold); Subtle("See plans (purchases are not available in this build)") }
          }
        }
      }
      item { Spacer(Modifier.height(8.dp)) }
    }
  }
}

@Composable
private fun Stat(emoji: String, value: String, label: String, modifier: Modifier) {
  GlassCard(modifier) {
    Text(emoji, fontSize = 20.sp)
    Text(value, color = Nex.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
    Text(label, color = Nex.Text2, fontSize = 11.sp, maxLines = 1)
  }
}
