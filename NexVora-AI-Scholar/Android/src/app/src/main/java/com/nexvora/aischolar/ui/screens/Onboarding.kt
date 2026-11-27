package com.nexvora.aischolar.ui.screens

import androidx.compose.animation.core.*
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.ai.edge.gallery.R
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(vm: ScholarViewModel, onDone: (onboarded: Boolean) -> Unit) {
  val t = rememberInfiniteTransition(label = "splash")
  val pulse by t.animateFloat(0.92f, 1.08f, infiniteRepeatable(tween(1100, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
  val glow by t.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "glow")
  LaunchedEffect(Unit) { delay(1800); onDone(vm.prefs.onboarded.first()) }
  NexBackground {
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
      Box(contentAlignment = Alignment.Center) {
        Box(Modifier.size(190.dp).scale(pulse).alpha(glow * 0.5f).clip(CircleShape).background(Nex.gradientCyan))
        Image(painterResource(R.drawable.icon), "NexVora AI Scholar logo", Modifier.size(160.dp))
      }
      Spacer(Modifier.height(24.dp))
      Text("NexVora", color = Nex.Text, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold)
      Text("AI Scholar", color = Nex.Cyan, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
      Spacer(Modifier.height(8.dp))
      Text("Your Personal AI Tutor", color = Nex.Text2, fontSize = 16.sp)
      Spacer(Modifier.height(36.dp))
      LinearProgressIndicator(Modifier.width(160.dp), color = Nex.Cyan, trackColor = Nex.Card)
      Spacer(Modifier.height(40.dp))
      Text("© 2026 NexVora Lab's Ofc", color = Nex.Text2, fontSize = 11.sp)
    }
  }
}

private data class Page(val icon: ImageVector, val title: String, val body: String)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun OnboardingScreen(vm: ScholarViewModel, onDone: () -> Unit) {
  val pages = listOf(
    Page(Icons.Filled.School, "Learn with a personal AI tutor", "Ask questions, get explanations, notes, quizzes and study plans in Bangla or English."),
    Page(Icons.Filled.CloudDownload, "Download once, learn offline", "Download an AI model in Model Center. After that, the AI runs on your phone without internet."),
    Page(Icons.Filled.Lock, "Your study data stays with you", "Chats, notes and plans are stored only on this device. No account, no tracking."),
  )
  val pager = rememberPagerState { pages.size }
  val scope = rememberCoroutineScope()
  var name by remember { mutableStateOf("") }
  NexBackground {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
      HorizontalPager(pager, Modifier.weight(1f)) { i ->
        val p = pages[i]
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
          Box(Modifier.size(120.dp).clip(CircleShape).background(Nex.gradientCyan), contentAlignment = Alignment.Center) {
            Icon(p.icon, null, tint = Nex.Text, modifier = Modifier.size(56.dp))
          }
          Spacer(Modifier.height(32.dp))
          Text(p.title, color = Nex.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
          Spacer(Modifier.height(12.dp))
          Text(p.body, color = Nex.Text2, textAlign = TextAlign.Center)
        }
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(pages.size) { i -> Box(Modifier.size(if (i == pager.currentPage) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == pager.currentPage) Nex.Cyan else Nex.Card)) }
      }
      Spacer(Modifier.height(16.dp))
      if (pager.currentPage == pages.lastIndex) {
        NexField(name, { name = it }, "Your name (optional)", singleLine = true)
        Spacer(Modifier.height(12.dp))
        GradientButton("Get Started", {
          scope.launch { vm.prefs.setName(name); vm.prefs.setOnboarded(); onDone() }
        }, Modifier.fillMaxWidth(), Icons.Filled.ArrowForward)
      } else {
        GradientButton("Next", { scope.launch { pager.animateScrollToPage(pager.currentPage + 1) } }, Modifier.fillMaxWidth())
      }
    }
  }
}
