package com.nexvora.aischolar.ui.screens

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.data.BuiltInTaskId
import com.google.ai.edge.gallery.data.Model
import com.google.ai.edge.gallery.data.ModelDownloadStatusType
import com.google.ai.edge.gallery.ui.common.ModelDownloadGatesHost
import com.google.ai.edge.gallery.ui.common.humanReadableSize
import com.google.ai.edge.gallery.ui.common.rememberModelDownloadGates
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.Compat
import com.nexvora.aischolar.ai.DeviceCheck
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import kotlinx.coroutines.launch

/** Model Center: real downloads through the original download manager (no simulation). */
@Composable
fun ModelCenterScreen(mvm: ModelManagerViewModel, vm: ScholarViewModel, onAdvanced: () -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val active by vm.prefs.activeModel.collectAsStateWithLifecycle("")
  val gates = rememberModelDownloadGates(mvm)
  val task = remember(ui.tasks) { mvm.getTaskById(BuiltInTaskId.LLM_CHAT) }
  var tab by remember { mutableIntStateOf(0) }
  var details by remember { mutableStateOf<Model?>(null) }
  var confirmDelete by remember { mutableStateOf<Model?>(null) }

  val all = task?.models?.filter { it.isLlm }.orEmpty()
  val installed = all.filter { ui.modelDownloadStatus[it.name]?.status == ModelDownloadStatusType.SUCCEEDED }
  val available = all - installed.toSet()
  val free = remember(ui.modelDownloadStatus) { DeviceCheck.freeStorage(ctx) }
  val used = installed.sumOf { it.downloadInfo.totalBytes }

  NexScaffold("Model Center") { pad ->
    Column(Modifier.padding(pad).padding(horizontal = 16.dp)) {
      GlassCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Storage, null, tint = Nex.Cyan); Spacer(Modifier.width(10.dp))
          Column {
            Text("Storage", color = Nex.Text, fontWeight = FontWeight.SemiBold)
            Subtle("Free: ${if (free >= 0) free.humanReadableSize() else "unknown"}  •  Installed models: ${used.humanReadableSize()}")
          }
        }
      }
      Spacer(Modifier.height(8.dp))
      TabRow(tab, containerColor = androidx.compose.ui.graphics.Color.Transparent, contentColor = Nex.Cyan) {
        Tab(tab == 0, { tab = 0 }, text = { Text("Available (${available.size})") })
        Tab(tab == 1, { tab = 1 }, text = { Text("Installed (${installed.size})") })
      }
      when {
        ui.loadingModelAllowlist && all.isEmpty() ->
          Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Nex.Cyan) }
        ui.loadingModelAllowlistError.isNotEmpty() && all.isEmpty() ->
          Column(Modifier.padding(top = 16.dp)) {
            ErrorBox(
              "The model list could not be loaded: ${ui.loadingModelAllowlistError}\nThe catalogue is fetched from the internet the first time; connect and retry.",
              onRetry = { mvm.clearLoadModelAllowlistError(); mvm.loadModelAllowlist() },
            )
          }
        else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(vertical = 12.dp)) {
          val list = if (tab == 0) available else installed
          if (list.isEmpty()) item {
            EmptyState(Icons.Filled.Memory, if (tab == 0) "No more models to download" else "No models installed yet",
              if (tab == 0) "You have installed every available model." else "Download a model from the Available tab.")
          }
          if (tab == 1 && installed.isNotEmpty()) item { Subtle("Tap \"Use\" to choose which installed model answers your questions. Only one model is loaded at a time to save memory.") }
          items(list, key = { it.name }) { m ->
            ModelCard(
              model = m, mvm = mvm,
              isActive = active == m.name || (active.isBlank() && installed.size == 1 && installed.first() == m),
              onDownload = {
                gates.runAll(memoryCheckModel = m, modelsToDownload = listOf(m), onPassed = { mvm.downloadModel(task, m) }, onAborted = {})
              },
              onCancel = { mvm.cancelDownloadModel(m) },
              onUse = { scope.launch { vm.engine.unload(mvm); vm.prefs.setActiveModel(m.name) } },
              onDelete = { confirmDelete = m },
              onDetails = { details = m },
            )
          }
          item {
            Spacer(Modifier.height(4.dp))
            OutlineButton("Advanced: import your own model", onAdvanced, Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
          }
        }
      }
    }
  }
  ModelDownloadGatesHost(gates)

  details?.let { m -> ModelDetails(m) { details = null } }
  confirmDelete?.let { m ->
    AlertDialog(
      onDismissRequest = { confirmDelete = null },
      title = { Text("Delete model?") },
      text = { Text("${m.displayName.ifEmpty { m.name }} will be removed from this device (${m.downloadInfo.totalBytes.humanReadableSize()}). You can download it again later.") },
      confirmButton = {
        TextButton({
          scope.launch {
            vm.engine.unload(mvm)
            if (active == m.name) vm.prefs.setActiveModel("")
            mvm.deleteModel(m)
          }
          confirmDelete = null
        }) { Text("Delete", color = Nex.Bad) }
      },
      dismissButton = { TextButton({ confirmDelete = null }) { Text("Cancel") } },
    )
  }
}

@Composable
private fun ModelCard(
  model: Model,
  mvm: ModelManagerViewModel,
  isActive: Boolean,
  onDownload: () -> Unit,
  onCancel: () -> Unit,
  onUse: () -> Unit,
  onDelete: () -> Unit,
  onDetails: () -> Unit,
) {
  val ctx = LocalContext.current
  val ui by mvm.uiState.collectAsStateWithLifecycle()
  val st = ui.modelDownloadStatus[model.name]
  val total = model.downloadInfo.totalBytes
  val compat = remember(model.name) { DeviceCheck.evaluate(ctx, total, model.minDeviceMemoryInGb) }
  val format = model.downloadInfo.downloadFileName.substringAfterLast('.', "").uppercase().ifBlank { "—" }

  GlassCard(Modifier.fillMaxWidth(), accent = isActive) {
    Row(verticalAlignment = Alignment.Top) {
      Column(Modifier.weight(1f)) {
        Text(model.displayName.ifEmpty { model.name }, color = Nex.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Spacer(Modifier.height(2.dp))
        Subtle(
          buildString {
            append(if (model.isAiCore) "Runtime: AICore (system)" else "Runtime: LiteRT-LM")
            append("  •  Format: $format")
          }
        )
      }
      if (isActive) AssistChip({}, label = { Text("Active") }, leadingIcon = { Icon(Icons.Filled.CheckCircle, null, tint = Nex.Good) })
    }
    if (model.info.isNotBlank()) {
      Spacer(Modifier.height(6.dp)); Text(model.info.lines().first().take(160), color = Nex.Text2, fontSize = 13.sp, maxLines = 3)
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Tag(if (total > 0) "Size ${total.humanReadableSize()}" else "Size unknown")
      Tag(model.minDeviceMemoryInGb?.let { "RAM ≥ $it GB" } ?: "RAM n/a")
      if (model.supportImage) Tag("Image")
    }
    Spacer(Modifier.height(6.dp))
    val color = when (compat.level) { Compat.OK -> Nex.Good; Compat.WARN -> Nex.Warn; Compat.BLOCKED -> Nex.Bad }
    Text(compat.messages.joinToString(" "), color = color, fontSize = 12.sp)
    Spacer(Modifier.height(10.dp))

    when (st?.status) {
      ModelDownloadStatusType.IN_PROGRESS, ModelDownloadStatusType.UNZIPPING -> {
        val frac = if (st.totalBytes > 0) st.receivedBytes.toFloat() / st.totalBytes else 0f
        if (st.status == ModelDownloadStatusType.UNZIPPING) {
          Subtle("Installing…"); LinearProgressIndicator(Modifier.fillMaxWidth(), color = Nex.Cyan)
        } else {
          LinearProgressIndicator({ frac }, Modifier.fillMaxWidth().height(8.dp), color = Nex.Cyan, trackColor = Nex.Card)
          Spacer(Modifier.height(4.dp))
          Subtle("${(frac * 100).toInt()}%  •  ${st.receivedBytes.humanReadableSize()} / ${st.totalBytes.humanReadableSize()}" +
            (if (st.bytesPerSecond > 0) "  •  ${st.bytesPerSecond.humanReadableSize()}/s" else ""))
        }
        Spacer(Modifier.height(8.dp))
        OutlineButton("Cancel download", onCancel)
        Subtle("Cancelling discards the partial file. Interrupted downloads (e.g. lost connection) can be resumed.")
      }
      ModelDownloadStatusType.PARTIALLY_DOWNLOADED -> {
        Subtle("Download interrupted: ${st.receivedBytes.humanReadableSize()} of ${st.totalBytes.humanReadableSize()}")
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GradientButton("Resume", onDownload, icon = Icons.Filled.PlayArrow)
          OutlineButton("Discard", onCancel)
        }
      }
      ModelDownloadStatusType.FAILED -> {
        Text(st.errorMessage.ifBlank { "Download failed." }, color = Nex.Bad, fontSize = 12.sp)
        Spacer(Modifier.height(6.dp))
        GradientButton("Retry download", onDownload, icon = Icons.Filled.Refresh)
      }
      ModelDownloadStatusType.UNAVAILABLE -> Subtle("Not available on this device.")
      ModelDownloadStatusType.SUCCEEDED -> {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          if (isActive) Subtle("In use") else GradientButton("Use", onUse, icon = Icons.Filled.Check)
          OutlineButton("Delete", onDelete)
        }
      }
      else -> GradientButton(
        "Download", onDownload, Modifier.fillMaxWidth(), icon = Icons.Filled.Download,
        enabled = compat.level != Compat.BLOCKED,
      )
    }
    TextButton(onDetails) { Text("Model info", color = Nex.Cyan) }
  }
}

@Composable
private fun Tag(text: String) {
  Surface(shape = RoundedCornerShape(50), color = Nex.Purple.copy(alpha = 0.25f)) {
    Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = Nex.Text, fontSize = 11.sp)
  }
}

@Composable
private fun ModelDetails(m: Model, onDismiss: () -> Unit) {
  val ctx = LocalContext.current
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(m.displayName.ifEmpty { m.name }) },
    text = {
      Column {
        if (m.info.isNotBlank()) Text(m.info, fontSize = 13.sp)
        Spacer(Modifier.height(8.dp))
        Text("File: ${m.downloadInfo.downloadFileName}", fontSize = 12.sp)
        Text("Source: ${m.downloadInfo.url.substringAfter("://").substringBefore('/')}", fontSize = 12.sp)
        Text("Capabilities: text${if (m.supportImage) ", image input" else ""}${if (m.supportAudio) ", audio input" else ""}", fontSize = 12.sp)
        Spacer(Modifier.height(8.dp))
        Text(
          "Language quality (including Bangla) has not been verified by NexVora and varies by model. " +
            "Try the model with your own questions. Respect each model's licence terms.",
          fontSize = 12.sp,
        )
      }
    },
    confirmButton = {
      if (m.learnMoreUrl.isNotBlank())
        TextButton({ ctx.startActivity(Intent(Intent.ACTION_VIEW, m.learnMoreUrl.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }) { Text("Model page & licence") }
    },
    dismissButton = { TextButton(onDismiss) { Text("Close") } },
  )
}
