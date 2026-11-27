package com.nexvora.aischolar.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.ui.common.MarkdownText
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.AnswerLang
import com.nexvora.aischolar.ai.TeachMode
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, openModels: () -> Unit) {
  val ctx = LocalContext.current
  val speaker = rememberSpeaker()
  val msgs by vm.messages.collectAsStateWithLifecycle()
  val convs by vm.conversations.collectAsStateWithLifecycle()
  val cur by vm.currentConv.collectAsStateWithLifecycle()
  val mode by vm.chatMode.collectAsStateWithLifecycle()
  val gens by vm.gens.collectAsStateWithLifecycle()
  val gen = gens[ScholarViewModel.CHAT]
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val hasModel = remember(ui.modelDownloadStatus) { vm.engine.installedModels(mvm).isNotEmpty() }
  var input by remember { mutableStateOf("") }
  var showHistory by remember { mutableStateOf(false) }
  var menu by remember { mutableStateOf(false) }
  var renameTarget by remember { mutableStateOf<Pair<Long, String>?>(null) }
  val listState = rememberLazyListState()
  val title = convs.firstOrNull { it.id == cur }?.title ?: "AI Study Chat"

  StudyTimer { vm.addStudyTime(it) }
  LaunchedEffect(msgs.size, gen?.text) { if (msgs.isNotEmpty() || gen != null) listState.animateScrollToItem(maxOf(0, msgs.size + (if (gen != null) 1 else 0) - 1)) }

  NexScaffold(
    title,
    actions = {
      IconButton({ showHistory = true }) { Icon(Icons.Filled.History, "History") }
      IconButton({ vm.newConversation() }) { Icon(Icons.Filled.Add, "New conversation") }
      Box {
        IconButton({ menu = true }) { Icon(Icons.Filled.MoreVert, "More") }
        DropdownMenu(menu, { menu = false }) {
          DropdownMenuItem({ Text("Rename") }, enabled = cur != null, onClick = { menu = false; cur?.let { renameTarget = it to title } })
          DropdownMenuItem({ Text("Clear messages") }, enabled = cur != null, onClick = { menu = false; cur?.let { vm.clearConversation(it) } })
          DropdownMenuItem({ Text("Delete conversation") }, enabled = cur != null, onClick = { menu = false; cur?.let { vm.deleteConversation(it) } })
        }
      }
    },
  ) { pad ->
    Column(Modifier.padding(pad).imePadding()) {
      ChipRow(TeachMode.entries, mode, { it.label }) { vm.setChatMode(it) }
      Spacer(Modifier.height(4.dp))
      LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp), state = listState, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (msgs.isEmpty() && gen == null) item {
          if (!hasModel) NoModelBanner(openModels)
          else EmptyState(Icons.Filled.School, "Ask me anything", "Try: \"Explain photosynthesis in simple words\" or \"ফটোসিনথেসিস কী?\"")
        }
        items(msgs, key = { it.id }) { m ->
          val mine = m.role == "user"
          Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
            Column(
              Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp))
                .background(if (mine) Nex.Purple else Nex.Card).padding(12.dp),
            ) {
              if (mine) Text(m.text, color = Color.White) else MarkdownText(m.text, textColor = Nex.Text)
              if (!mine) Row {
                IconButton({ copyText(ctx, m.text) }, Modifier.size(32.dp)) { Icon(Icons.Filled.ContentCopy, "Copy", tint = Nex.Text2, modifier = Modifier.size(18.dp)) }
                IconButton({ shareText(ctx, m.text) }, Modifier.size(32.dp)) { Icon(Icons.Filled.Share, "Share", tint = Nex.Text2, modifier = Modifier.size(18.dp)) }
                IconButton({ if (speaker.speaking) speaker.stop() else speaker.speak(m.text) }, Modifier.size(32.dp)) {
                  Icon(if (speaker.speaking) Icons.Filled.Stop else Icons.Filled.VolumeUp, "Read aloud", tint = Nex.Text2, modifier = Modifier.size(18.dp))
                }
                if (m == msgs.last()) IconButton({ vm.regenerate() }, Modifier.size(32.dp)) { Icon(Icons.Filled.Refresh, "Regenerate", tint = Nex.Text2, modifier = Modifier.size(18.dp)) }
              }
            }
          }
        }
        if (gen != null) item {
          Row(Modifier.fillMaxWidth()) {
            Column(Modifier.widthIn(max = 320.dp).clip(RoundedCornerShape(18.dp)).background(Nex.Card).padding(12.dp)) {
              when {
                gen.error != null -> { Text(gen.error, color = Nex.Bad); TextButton({ vm.regenerate() }) { Text("Retry", color = Nex.Cyan) } }
                gen.text.isBlank() -> Row(verticalAlignment = Alignment.CenterVertically) {
                  CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Nex.Cyan); Spacer(Modifier.width(8.dp)); Subtle("Loading model / thinking…")
                }
                else -> MarkdownText(gen.text, textColor = Nex.Text)
              }
            }
          }
        }
      }
      speaker.lastError?.let { Subtle(it, Modifier.padding(horizontal = 16.dp)) }
      Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        NexField(input, { input = it }, "Ask anything… / যেকোনো প্রশ্ন করো", Modifier.weight(1f), minLines = 1)
        VoiceInputButton { input = (input + " " + it).trim() }
        if (gen?.running == true) IconButton({ vm.stop(ScholarViewModel.CHAT) }) { Icon(Icons.Filled.Stop, "Stop generating", tint = Nex.Bad) }
        else IconButton({ vm.sendChat(input); input = "" }, enabled = input.isNotBlank()) { Icon(Icons.Filled.Send, "Send", tint = if (input.isNotBlank()) Nex.Cyan else Nex.Text2) }
      }
    }
  }

  if (showHistory) ModalBottomSheet({ showHistory = false }, containerColor = Nex.Bg2) {
    Column(Modifier.padding(16.dp)) {
      Text("Conversations", color = Nex.Text, style = MaterialTheme.typography.titleMedium)
      if (convs.isEmpty()) Subtle("No saved conversations yet.")
      LazyColumn(Modifier.heightIn(max = 420.dp)) {
        items(convs, key = { it.id }) { c ->
          ListItem(
            headlineContent = { Text(c.title, maxLines = 1) },
            supportingContent = { Text(java.text.SimpleDateFormat("MMM d, HH:mm").format(c.updatedAt)) },
            trailingContent = {
              Row {
                IconButton({ renameTarget = c.id to c.title }) { Icon(Icons.Filled.Edit, "Rename") }
                IconButton({ vm.deleteConversation(c.id) }) { Icon(Icons.Filled.Delete, "Delete") }
              }
            },
            modifier = Modifier.clip(RoundedCornerShape(12.dp)).let { it },
            colors = ListItemDefaults.colors(containerColor = Color.Transparent, headlineColor = Nex.Text, supportingColor = Nex.Text2, trailingIconColor = Nex.Text2),
          )
          TextButton({ vm.openConversation(c.id); showHistory = false }) { Text("Open", color = Nex.Cyan) }
        }
      }
    }
  }
  renameTarget?.let { (id, old) ->
    var t by remember(id) { mutableStateOf(old) }
    AlertDialog(
      onDismissRequest = { renameTarget = null }, title = { Text("Rename conversation") },
      text = { NexField(t, { t = it }, "Title", singleLine = true) },
      confirmButton = { TextButton({ vm.renameConversation(id, t); renameTarget = null }) { Text("Save") } },
      dismissButton = { TextButton({ renameTarget = null }) { Text("Cancel") } },
    )
  }
}
