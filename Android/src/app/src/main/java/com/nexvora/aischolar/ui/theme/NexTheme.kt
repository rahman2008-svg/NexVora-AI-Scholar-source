package com.nexvora.aischolar.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object Nex {
  val Bg = Color(0xFF080B18)
  val Bg2 = Color(0xFF12152A)
  val Card = Color(0xFF17152D)
  val Purple = Color(0xFF702CFF)
  val Cyan = Color(0xFF00D5FF)
  val Purple2 = Color(0xFFA855F7)
  val Text = Color(0xFFFFFFFF)
  val Text2 = Color(0xFFAAB4CC)
  val Good = Color(0xFF3DDC84)
  val Bad = Color(0xFFFF5C7A)
  val Warn = Color(0xFFFFC857)
  val gradient = Brush.horizontalGradient(listOf(Purple, Purple2))
  val gradientCyan = Brush.horizontalGradient(listOf(Purple, Cyan))
}

private val NexColorScheme = darkColorScheme(
  primary = Nex.Purple, onPrimary = Color.White,
  secondary = Nex.Cyan, onSecondary = Color.Black,
  tertiary = Nex.Purple2,
  background = Nex.Bg, onBackground = Nex.Text,
  surface = Nex.Bg2, onSurface = Nex.Text,
  surfaceVariant = Nex.Card, onSurfaceVariant = Nex.Text2,
  outline = Color(0x33FFFFFF), error = Nex.Bad,
)

/** Applied inside the host app theme so the shared markdown renderer keeps its extra colours. */
@Composable
fun NexTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = NexColorScheme, typography = MaterialTheme.typography, content = content)
}

@Composable
fun NexBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
  Box(
    modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Nex.Bg, Nex.Bg2, Nex.Bg))),
    content = content,
  )
}

@Composable
fun GlassCard(
  modifier: Modifier = Modifier,
  onClick: (() -> Unit)? = null,
  accent: Boolean = false,
  content: @Composable ColumnScope.() -> Unit,
) {
  val shape = RoundedCornerShape(20.dp)
  val base =
    modifier
      .clip(shape)
      .background(Brush.linearGradient(listOf(Color(0x1FFFFFFF), Color(0x0DFFFFFF))))
      .border(BorderStroke(1.dp, if (accent) Brush.linearGradient(listOf(Nex.Purple, Nex.Cyan)) else Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x14FFFFFF)))), shape)
  Column(
    (if (onClick != null) base.clickable(onClick = onClick) else base).padding(16.dp),
    content = content,
  )
}

@Composable
fun GradientButton(
  text: String,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  icon: ImageVector? = null,
  enabled: Boolean = true,
) {
  val shape = RoundedCornerShape(16.dp)
  Row(
    modifier
      .clip(shape)
      .background(if (enabled) Nex.gradient else Brush.horizontalGradient(listOf(Color(0xFF3A3A55), Color(0xFF3A3A55))))
      .clickable(enabled = enabled, onClick = onClick)
      .padding(horizontal = 20.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.Center,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
    Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
  }
}

@Composable
fun OutlineButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
  OutlinedButton(
    onClick, modifier, enabled = enabled, shape = RoundedCornerShape(14.dp),
    border = BorderStroke(1.dp, Nex.Cyan.copy(alpha = if (enabled) 0.7f else 0.25f)),
  ) { Text(text, color = if (enabled) Nex.Cyan else Nex.Text2) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexScaffold(
  title: String,
  onBack: (() -> Unit)? = null,
  actions: @Composable RowScope.() -> Unit = {},
  bottomBar: @Composable () -> Unit = {},
  content: @Composable (PaddingValues) -> Unit,
) {
  NexBackground {
    Scaffold(
      containerColor = Color.Transparent,
      topBar = {
        TopAppBar(
          title = { Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1) },
          navigationIcon = {
            if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
          },
          actions = actions,
          colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent, titleContentColor = Nex.Text, navigationIconContentColor = Nex.Text, actionIconContentColor = Nex.Text),
        )
      },
      bottomBar = bottomBar,
      content = content,
    )
  }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier.padding(top = 8.dp, bottom = 4.dp), color = Nex.Text, fontWeight = FontWeight.Bold, fontSize = 17.sp)
}

@Composable
fun Subtle(text: String, modifier: Modifier = Modifier) {
  Text(text, modifier, color = Nex.Text2, fontSize = 13.sp)
}

@Composable
fun EmptyState(icon: ImageVector, title: String, subtitle: String, modifier: Modifier = Modifier) {
  Column(modifier.fillMaxWidth().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Icon(icon, null, tint = Nex.Purple2, modifier = Modifier.size(48.dp))
    Spacer(Modifier.height(12.dp))
    Text(title, color = Nex.Text, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
    Spacer(Modifier.height(4.dp))
    Text(subtitle, color = Nex.Text2, fontSize = 13.sp)
  }
}

@Composable
fun ErrorBox(message: String, modifier: Modifier = Modifier, onRetry: (() -> Unit)? = null) {
  GlassCard(modifier.fillMaxWidth()) {
    Text("Something went wrong", color = Nex.Bad, fontWeight = FontWeight.SemiBold)
    Spacer(Modifier.height(4.dp))
    Text(message, color = Nex.Text2, fontSize = 13.sp)
    if (onRetry != null) { Spacer(Modifier.height(8.dp)); OutlineButton("Retry", onRetry) }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NexField(
  value: String,
  onValueChange: (String) -> Unit,
  label: String,
  modifier: Modifier = Modifier,
  singleLine: Boolean = false,
  minLines: Int = 1,
) {
  OutlinedTextField(
    value, onValueChange, modifier.fillMaxWidth(), label = { Text(label) }, singleLine = singleLine, minLines = minLines,
    shape = RoundedCornerShape(14.dp),
    colors = OutlinedTextFieldDefaults.colors(
      focusedBorderColor = Nex.Cyan, unfocusedBorderColor = Color(0x44FFFFFF),
      focusedLabelColor = Nex.Cyan, unfocusedLabelColor = Nex.Text2,
      focusedTextColor = Nex.Text, unfocusedTextColor = Nex.Text, cursorColor = Nex.Cyan,
    ),
  )
}

@Composable
fun <T> ChipRow(items: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit) {
  androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(items.size) { i ->
      val it = items[i]
      FilterChip(
        selected = it == selected, onClick = { onSelect(it) }, label = { Text(label(it)) },
        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Nex.Purple, selectedLabelColor = Color.White, labelColor = Nex.Text2),
      )
    }
  }
}

/** Counts time the student actively spends on a screen towards the study-time statistic. */
@Composable
fun StudyTimer(onSpent: (startMs: Long) -> Unit) {
  DisposableEffect(Unit) {
    val start = System.currentTimeMillis()
    onDispose { onSpent(start) }
  }
}
