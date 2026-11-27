package com.nexvora.aischolar.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.google.ai.edge.gallery.BuildConfig
import com.google.ai.edge.gallery.R
import com.google.ai.edge.gallery.ui.modelmanager.ModelManagerViewModel
import com.nexvora.aischolar.ai.AnswerLang
import com.nexvora.aischolar.ai.TeachMode
import com.nexvora.aischolar.ui.Route
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import com.nexvora.aischolar.util.Reminders
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(vm: ScholarViewModel, mvm: ModelManagerViewModel, go: (String) -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val name by vm.studentName.collectAsStateWithLifecycle()
  val lang by vm.answerLang.collectAsStateWithLifecycle()
  val mode by vm.defaultMode.collectAsStateWithLifecycle()
  val active by vm.prefs.activeModel.collectAsStateWithLifecycle("")
  var nameEdit by remember(name) { mutableStateOf(name) }
  var confirmClear by remember { mutableStateOf(false) }
  val dbSize = remember { ctx.getDatabasePath("nexvora_scholar.db").let { if (it.exists()) it.length() else 0L } }

  NexScaffold("Settings") { pad ->
    Column(Modifier.padding(pad).padding(horizontal = 16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      SectionTitle("Profile")
      NexField(nameEdit, { nameEdit = it }, "Your name", singleLine = true)
      OutlineButton("Save name", { scope.launch { vm.prefs.setName(nameEdit) } }, enabled = nameEdit != name)

      SectionTitle("Language of AI answers")
      ChipRow(AnswerLang.entries, lang, { it.label }) { scope.launch { vm.prefs.setAnswerLang(it.name) } }

      SectionTitle("AI response preference (default teaching style)")
      ChipRow(TeachMode.entries, mode, { it.label }) { scope.launch { vm.prefs.setDefaultMode(it.name) } }

      SectionTitle("Theme")
      GlassCard(Modifier.fillMaxWidth()) { Text("Dark Luxury (default)", color = Nex.Text); Subtle("Additional themes are planned and not available in this version.") }

      SectionTitle("AI model")
      GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.MODELS) }) {
        Text("Active model: ${active.ifBlank { "none selected" }}", color = Nex.Text); Subtle("Open Model Center to download, switch or delete models")
      }
      OutlineButton("Free model memory now", { vm.engine.unload(mvm); android.widget.Toast.makeText(ctx, "Model unloaded from memory", android.widget.Toast.LENGTH_SHORT).show() })

      SectionTitle("Voice")
      OutlineButton("Text-to-speech settings (device)", {
        runCatching { ctx.startActivity(Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
          .onFailure { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
      })

      SectionTitle("Notifications")
      Subtle(if (Reminders.canNotify(ctx)) "Study reminders are allowed." else "Study reminders are blocked or not yet allowed.")
      OutlineButton("Open notification settings", {
        ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      })

      SectionTitle("Storage")
      Subtle("Study database: ${"%.1f".format(dbSize / 1024.0)} KB (chats, notes, quizzes, plans, imported PDF text)")
      OutlineButton("Clear all chat history", { confirmClear = true })

      SectionTitle("About")
      GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.PRIVACY) }) { Text("Privacy", color = Nex.Text) }
      GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.PREMIUM) }) { Text("Premium packages", color = Nex.Text) }
      GlassCard(Modifier.fillMaxWidth(), onClick = { go(Route.ABOUT) }) { Text("About NexVora AI Scholar", color = Nex.Text); Subtle("Version ${BuildConfig.VERSION_NAME}") }
      Spacer(Modifier.height(16.dp))
    }
  }
  if (confirmClear) AlertDialog(
    onDismissRequest = { confirmClear = false }, title = { Text("Clear chat history?") },
    text = { Text("All saved AI conversations will be permanently deleted from this device.") },
    confirmButton = { TextButton({ vm.deleteAllChats(); confirmClear = false }) { Text("Delete", color = Nex.Bad) } },
    dismissButton = { TextButton({ confirmClear = false }) { Text("Cancel") } },
  )
}

@Composable
fun AboutScreen(back: () -> Unit, openLegal: () -> Unit) {
  NexScaffold("About", back) { pad ->
    Column(Modifier.padding(pad).padding(24.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
      androidx.compose.foundation.Image(painterResource(R.drawable.icon), "Logo", Modifier.size(120.dp))
      Text("NexVora AI Scholar", color = Nex.Text, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
      Text("Your Personal AI Tutor", color = Nex.Cyan)
      Text("Version ${BuildConfig.VERSION_NAME}", color = Nex.Text2)
      Spacer(Modifier.height(12.dp))
      Text("Developed by Prince AR Abdur Rahman", color = Nex.Text)
      Text("Published by NexVora Lab's Ofc", color = Nex.Text)
      Spacer(Modifier.height(12.dp))
      Text("© 2026 NexVora Lab's Ofc. All Rights Reserved.", color = Nex.Text2, fontSize = 12.sp)
      Spacer(Modifier.height(16.dp))
      OutlineButton("Legal notices & open-source licenses", openLegal)
    }
  }
}

@Composable
fun LegalScreen(back: () -> Unit) {
  val ctx = LocalContext.current
  NexScaffold("Legal Notices", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Text("NexVora AI Scholar is © 2026 NexVora Lab's Ofc.", color = Nex.Text)
      Text(
        "Portions of this application are derived from open-source software, Copyright 2025 Google LLC, " +
          "licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0). " +
          "The software is distributed on an \"AS IS\" BASIS, without warranties or conditions of any kind. " +
          "Modified by NexVora Lab's Ofc. Source files retain their original copyright headers.",
        color = Nex.Text2, fontSize = 13.sp)
      Text("Downloadable AI models are third-party works with their own licences (for example Gemma and Qwen terms). You are responsible for complying with the licence of each model you download; see the model page linked in Model Center.",
        color = Nex.Text2, fontSize = 13.sp)
      Text("Other third-party libraries (AndroidX, Jetpack Compose, LiteRT-LM, Room, Hilt, Apache PDFBox port, etc.) are used under their respective open-source licences.", color = Nex.Text2, fontSize = 13.sp)
      GradientButton("View open-source licenses", {
        ctx.startActivity(Intent(ctx, com.google.android.gms.oss.licenses.OssLicensesMenuActivity::class.java))
      }, Modifier.fillMaxWidth())
    }
  }
}

@Composable
fun PrivacyScreen(back: () -> Unit) {
  NexScaffold("Privacy", back) { pad ->
    Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      for (line in listOf(
        "Your chats, notes, quizzes, study plans and imported PDF text are stored only in this app's private storage on your device.",
        "AI answers are generated on your device by the model you downloaded. Your questions are not sent to any AI server.",
        "There is no account, no advertising and no analytics in this build (Firebase analytics is disabled).",
        "The app uses the internet only to fetch the model catalogue and to download models you choose, from their public hosting (Hugging Face / the catalogue host).",
        "Voice input and read-aloud use your device's speech services. Depending on your device and installed language packs, the system speech recogniser may send audio to its provider; this is outside the app's control.",
        "Premium purchases are not available in this build, and no payment data is collected or stored.",
        "You can delete chats in Settings, notes and PDFs in the Library, and models in Model Center. Uninstalling the app removes all app data.",
      )) Text("• $line", color = Nex.Text2, fontSize = 14.sp)
    }
  }
}
