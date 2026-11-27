package com.nexvora.aischolar.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexvora.aischolar.data.StudyTaskEntity
import com.nexvora.aischolar.ui.Days
import com.nexvora.aischolar.ui.ScholarViewModel
import com.nexvora.aischolar.ui.theme.*
import com.nexvora.aischolar.util.Reminders
import java.text.SimpleDateFormat
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(vm: ScholarViewModel, back: () -> Unit) {
  val ctx = LocalContext.current
  val tasks by vm.tasks.collectAsStateWithLifecycle()
  val subjects by vm.subjects.collectAsStateWithLifecycle()
  val exams by vm.exams.collectAsStateWithLifecycle()
  var view by remember { mutableIntStateOf(0) } // 0 daily 1 weekly 2 monthly
  var selected by remember { mutableLongStateOf(Days.start()) }
  var editing by remember { mutableStateOf<StudyTaskEntity?>(null) }
  var showSubjects by remember { mutableStateOf(false) }
  var showExam by remember { mutableStateOf(false) }
  val today = Days.start()
  val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

  val range: LongRange = when (view) {
    0 -> selected..selected
    1 -> { val c = Calendar.getInstance().apply { timeInMillis = selected; set(Calendar.DAY_OF_WEEK, firstDayOfWeek) }; Days.start(c.timeInMillis).let { it..(it + 6 * Days.DAY) } }
    else -> { val c = Calendar.getInstance().apply { timeInMillis = selected; set(Calendar.DAY_OF_MONTH, 1) }; val s = Days.start(c.timeInMillis); c.add(Calendar.MONTH, 1); s..(Days.start(c.timeInMillis) - Days.DAY) }
  }
  val shown = tasks.filter { it.dueDay in range }
  val done = shown.count { it.done }
  val pct = if (shown.isEmpty()) 0 else done * 100 / shown.size

  NexScaffold("Study Planner", back, actions = {
    IconButton({ showSubjects = true }) { Icon(Icons.Filled.Category, "Subjects") }
    IconButton({ showExam = true }) { Icon(Icons.Filled.EventNote, "Exams") }
  }) { pad ->
    LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      item { ChipRow(listOf(0, 1, 2), view, { listOf("Daily", "Weekly", "Monthly")[it] }) { view = it } }
      item {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton({ selected -= when (view) { 0 -> Days.DAY; 1 -> 7 * Days.DAY; else -> 30 * Days.DAY } }) { Icon(Icons.Filled.ChevronLeft, "Previous") }
          Text(
            when (view) { 0 -> SimpleDateFormat("EEE, MMM d, yyyy").format(selected); 1 -> SimpleDateFormat("MMM d").format(range.first) + " – " + SimpleDateFormat("MMM d").format(range.last); else -> SimpleDateFormat("MMMM yyyy").format(selected) },
            color = Nex.Text, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
          IconButton({ selected += when (view) { 0 -> Days.DAY; 1 -> 7 * Days.DAY; else -> 30 * Days.DAY } }) { Icon(Icons.Filled.ChevronRight, "Next") }
        }
      }
      if (view == 2) item { MonthGrid(selected, tasks, today) { selected = it; view = 0 } }
      item {
        GlassCard(Modifier.fillMaxWidth()) {
          Text("Progress: $done / ${shown.size} tasks ($pct%)", color = Nex.Text)
          LinearProgressIndicator({ pct / 100f }, Modifier.fillMaxWidth().padding(top = 6.dp), color = Nex.Good, trackColor = Nex.Card)
        }
      }
      if (exams.isNotEmpty()) item {
        GlassCard(Modifier.fillMaxWidth()) {
          Text("Exam countdown", color = Nex.Text, fontWeight = FontWeight.SemiBold)
          exams.forEach { e ->
            val d = ((e.examDay - today) / Days.DAY).toInt()
            Subtle("${e.title}: " + when { d > 0 -> "$d days left"; d == 0 -> "today!"; else -> "${-d} days ago" })
          }
        }
      }
      item {
        GradientButton("Add task", {
          editing = StudyTaskEntity(title = "", dueDay = selected)
          if (Build.VERSION.SDK_INT >= 33 && !Reminders.canNotify(ctx)) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }, Modifier.fillMaxWidth(), Icons.Filled.Add)
      }
      if (shown.isEmpty()) item { EmptyState(Icons.Filled.EventAvailable, "No tasks", "Add a study task for this period.") }
      items(shown, key = { it.id }) { t ->
        GlassCard(Modifier.fillMaxWidth(), onClick = { editing = t }) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(t.done, { vm.toggleTask(t) })
            Column(Modifier.weight(1f)) {
              Text(t.title, color = if (t.done) Nex.Text2 else Nex.Text, fontWeight = FontWeight.SemiBold)
              Subtle("${if (t.subject.isBlank()) "" else t.subject + " • "}${t.durationMin} min" + (if (view != 0) " • " + SimpleDateFormat("EEE d").format(t.dueDay) else "") +
                (if (t.remindAt > 0) " • ⏰ " + SimpleDateFormat("HH:mm").format(t.remindAt) else ""))
            }
            IconButton({ vm.deleteTask(t) }) { Icon(Icons.Filled.Delete, "Delete", tint = Nex.Text2) }
          }
        }
      }
    }
  }

  editing?.let { t -> TaskDialog(t, subjects.map { it.name }, onDismiss = { editing = null }) { vm.saveTask(it); editing = null } }
  if (showSubjects) {
    var name by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = { showSubjects = false }, title = { Text("Subjects") },
      text = { Column {
        subjects.forEach { s -> Row(verticalAlignment = Alignment.CenterVertically) { Text(s.name, Modifier.weight(1f)); IconButton({ vm.deleteSubject(s) }) { Icon(Icons.Filled.Delete, "Delete") } } }
        NexField(name, { name = it }, "New subject", singleLine = true)
      } },
      confirmButton = { TextButton({ vm.addSubject(name); name = "" }) { Text("Add") } },
      dismissButton = { TextButton({ showSubjects = false }) { Text("Close") } })
  }
  if (showExam) {
    var title by remember { mutableStateOf("") }
    val picker = rememberDatePickerState(initialSelectedDateMillis = System.currentTimeMillis())
    AlertDialog(onDismissRequest = { showExam = false }, title = { Text("Exams") },
      text = { Column(Modifier.heightIn(max = 480.dp)) {
        exams.forEach { e -> Row(verticalAlignment = Alignment.CenterVertically) { Text("${e.title} – ${SimpleDateFormat("MMM d").format(e.examDay)}", Modifier.weight(1f)); IconButton({ vm.deleteExam(e) }) { Icon(Icons.Filled.Delete, "Delete") } } }
        NexField(title, { title = it }, "Exam name", singleLine = true)
        DatePicker(picker, showModeToggle = false, title = null, headline = null)
      } },
      confirmButton = { TextButton({
        val ms = picker.selectedDateMillis
        if (title.isNotBlank() && ms != null) { vm.addExam(title, Days.start(ms + java.util.TimeZone.getDefault().getOffset(ms))); title = "" }
      }) { Text("Add exam") } },
      dismissButton = { TextButton({ showExam = false }) { Text("Close") } })
  }
}

@Composable
private fun MonthGrid(anyDay: Long, tasks: List<StudyTaskEntity>, today: Long, onPick: (Long) -> Unit) {
  val c = Calendar.getInstance().apply { timeInMillis = anyDay; set(Calendar.DAY_OF_MONTH, 1) }
  val offset = (c.get(Calendar.DAY_OF_WEEK) - c.firstDayOfWeek + 7) % 7
  val len = c.getActualMaximum(Calendar.DAY_OF_MONTH)
  val first = Days.start(c.timeInMillis)
  val cells = List(offset) { null } + (0 until len).map { first + it * Days.DAY }
  GlassCard(Modifier.fillMaxWidth()) {
    cells.chunked(7).forEach { week ->
      Row(Modifier.fillMaxWidth()) {
        for (i in 0 until 7) {
          val d = week.getOrNull(i)
          Box(Modifier.weight(1f).aspectRatio(1f), contentAlignment = Alignment.Center) {
            if (d != null) {
              val has = tasks.any { it.dueDay == d }
              TextButton({ onPick(d) }, contentPadding = PaddingValues(0.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Text(SimpleDateFormat("d").format(d), color = if (d == today) Nex.Cyan else Nex.Text, fontWeight = if (d == today) FontWeight.Bold else FontWeight.Normal)
                  if (has) Box(Modifier.size(5.dp).background(Nex.Purple2, androidx.compose.foundation.shape.CircleShape))
                }
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TaskDialog(t: StudyTaskEntity, subjects: List<String>, onDismiss: () -> Unit, onSave: (StudyTaskEntity) -> Unit) {
  var title by remember { mutableStateOf(t.title) }
  var subject by remember { mutableStateOf(t.subject) }
  var minutes by remember { mutableStateOf(t.durationMin.toString()) }
  var remind by remember { mutableStateOf(t.remindAt > 0) }
  var showTime by remember { mutableStateOf(false) }
  val cal = Calendar.getInstance().apply { timeInMillis = if (t.remindAt > 0) t.remindAt else t.dueDay + 18 * 3600_000L }
  val timeState = rememberTimePickerState(cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true)
  AlertDialog(
    onDismissRequest = onDismiss, title = { Text(if (t.id == 0L) "New task" else "Edit task") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        NexField(title, { title = it }, "Task", singleLine = true)
        NexField(subject, { subject = it }, "Subject", singleLine = true)
        if (subjects.isNotEmpty()) ChipRow(subjects, subject, { it }) { subject = it }
        NexField(minutes, { minutes = it.filter(Char::isDigit).take(3) }, "Minutes", singleLine = true)
        Row(verticalAlignment = Alignment.CenterVertically) { Switch(remind, { remind = it }); Spacer(Modifier.width(8.dp)); Text("Remind me") }
        if (remind) {
          TextButton({ showTime = !showTime }) { Text("Time: %02d:%02d".format(timeState.hour, timeState.minute)) }
          if (showTime) TimePicker(timeState)
        }
      }
    },
    confirmButton = {
      TextButton({
        val at = if (remind) t.dueDay + timeState.hour * 3600_000L + timeState.minute * 60_000L else 0L
        onSave(t.copy(title = title.trim(), subject = subject.trim(), durationMin = minutes.toIntOrNull() ?: 30, remindAt = at))
      }, enabled = title.isNotBlank()) { Text("Save") }
    },
    dismissButton = { TextButton(onDismiss) { Text("Cancel") } },
  )
}
