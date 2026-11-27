package com.nexvora.aischolar.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.ai.edge.gallery.ui.common.MarkdownText
import com.nexvora.aischolar.ui.Gen
import com.nexvora.aischolar.ui.theme.*
import java.util.Locale

fun copyText(ctx: Context, text: String) {
  val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
  cm.setPrimaryClip(ClipData.newPlainText("NexVora AI Scholar", text))
  Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

fun shareText(ctx: Context, text: String) {
  val i = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, text) }
  ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun isOnline(ctx: Context): Boolean {
  val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
  val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
  return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}

/** Text-to-speech using the device's installed engine. Android's TTS has no pause, only stop. */
class Speaker(ctx: Context) {
  private var ready = false
  private var tts: TextToSpeech? = null
  var speaking by mutableStateOf(false)
    private set
  var lastError by mutableStateOf<String?>(null)
    private set

  init {
    tts = TextToSpeech(ctx.applicationContext) { status -> ready = status == TextToSpeech.SUCCESS
      if (!ready) lastError = "No text-to-speech engine is available on this device." }
  }

  fun speak(text: String) {
    val t = tts ?: return
    if (!ready) { lastError = "Text-to-speech is not ready yet."; return }
    val bangla = text.any { it in '\u0980'..'\u09FF' }
    val locale = if (bangla) Locale("bn", "BD") else Locale.getDefault()
    val r = t.setLanguage(locale)
    if (r == TextToSpeech.LANG_MISSING_DATA || r == TextToSpeech.LANG_NOT_SUPPORTED) {
      lastError = if (bangla) "A Bangla voice is not installed. Install one in your device's text-to-speech settings." else "This language is not supported by the installed voice."
      return
    }
    lastError = null
    t.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
      override fun onStart(id: String?) { speaking = true }
      override fun onDone(id: String?) { speaking = false }
      @Deprecated("Deprecated in Java") override fun onError(id: String?) { speaking = false }
    })
    val clean = text.replace(Regex("[*#`_>]"), "")
    clean.chunked(3500).forEachIndexed { i, part -> t.speak(part, if (i == 0) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD, null, "u$i") }
  }

  fun stop() { tts?.stop(); speaking = false }
  fun shutdown() { tts?.stop(); tts?.shutdown() }
}

@Composable
fun rememberSpeaker(): Speaker {
  val ctx = LocalContext.current
  val s = remember { Speaker(ctx) }
  DisposableEffect(Unit) { onDispose { s.shutdown() } }
  return s
}

/**
 * Mic button using the system speech-recognition UI. Whether it works offline depends on the
 * recognizer/language pack installed on the device; it may use the network otherwise.
 */
@Composable
fun VoiceInputButton(langTag: String = "", onText: (String) -> Unit) {
  val ctx = LocalContext.current
  val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
    if (r.resultCode == Activity.RESULT_OK) {
      r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.let(onText)
    }
  }
  IconButton({
    val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
      if (langTag.isNotBlank()) putExtra(RecognizerIntent.EXTRA_LANGUAGE, langTag)
    }
    if (i.resolveActivity(ctx.packageManager) != null) launcher.launch(i)
    else Toast.makeText(ctx, "No speech recognition service found on this device.", Toast.LENGTH_LONG).show()
  }) { Icon(Icons.Filled.Mic, "Voice input", tint = Nex.Cyan) }
}

/** Shows the state of a generation slot: progress, streamed markdown, error, with actions. */
@Composable
fun AiOutput(
  gen: Gen?,
  onStop: () -> Unit,
  modifier: Modifier = Modifier,
  extraActions: @Composable RowScope.(String) -> Unit = {},
) {
  val ctx = LocalContext.current
  val speaker = rememberSpeaker()
  if (gen == null) return
  Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    if (gen.error != null) ErrorBox(gen.error)
    if (gen.running || gen.text.isNotBlank()) {
      GlassCard(Modifier.fillMaxWidth(), accent = true) {
        if (gen.running && gen.text.isBlank()) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Nex.Cyan)
            Spacer(Modifier.width(10.dp)); Subtle("Loading model / thinking…")
          }
        } else MarkdownText(gen.text, textColor = Nex.Text)
        if (gen.running) {
          Spacer(Modifier.height(8.dp)); OutlineButton("Stop generating", onStop)
        }
      }
      if (!gen.running && gen.text.isNotBlank()) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
          IconButton({ copyText(ctx, gen.text) }) { Icon(Icons.Filled.ContentCopy, "Copy", tint = Nex.Text2) }
          IconButton({ shareText(ctx, gen.text) }) { Icon(Icons.Filled.Share, "Share", tint = Nex.Text2) }
          IconButton({ if (speaker.speaking) speaker.stop() else speaker.speak(gen.text) }) {
            Icon(if (speaker.speaking) Icons.Filled.Stop else Icons.Filled.VolumeUp, "Read aloud", tint = Nex.Text2)
          }
          extraActions(gen.text)
        }
        speaker.lastError?.let { Subtle(it) }
      }
    }
  }
}

@Composable
fun NoModelBanner(onOpenModels: () -> Unit) {
  GlassCard(Modifier.fillMaxWidth(), onClick = onOpenModels, accent = true) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Filled.CloudDownload, null, tint = Nex.Cyan)
      Spacer(Modifier.width(12.dp))
      Column {
        Text("Download an AI model to start", color = Nex.Text, style = MaterialTheme.typography.titleSmall)
        Subtle("AI features run on-device and need one downloaded model. Tap to open Model Center.")
      }
    }
  }
}
