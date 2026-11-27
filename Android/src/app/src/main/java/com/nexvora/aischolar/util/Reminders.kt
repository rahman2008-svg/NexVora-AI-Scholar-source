package com.nexvora.aischolar.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Data
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.Worker
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Study reminders built on WorkManager + the standard notification APIs. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
  override fun doWork(): Result {
    val title = inputData.getString("title") ?: return Result.success()
    Reminders.notify(applicationContext, inputData.getInt("id", 0), title)
    return Result.success()
  }
}

object Reminders {
  const val CHANNEL = "nexvora_study_reminders"

  fun canNotify(ctx: Context): Boolean =
    ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED &&
      NotificationManagerCompat.from(ctx).areNotificationsEnabled()

  private fun ensureChannel(ctx: Context) {
    val nm = ctx.getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL) == null)
      nm.createNotificationChannel(NotificationChannel(CHANNEL, "Study reminders", NotificationManager.IMPORTANCE_DEFAULT))
  }

  fun notify(ctx: Context, id: Int, title: String) {
    if (!canNotify(ctx)) return
    ensureChannel(ctx)
    val launch = ctx.packageManager.getLaunchIntentForPackage(ctx.packageName)
    val pi = launch?.let { android.app.PendingIntent.getActivity(ctx, id, it, android.app.PendingIntent.FLAG_IMMUTABLE) }
    val n = NotificationCompat.Builder(ctx, CHANNEL)
      .setSmallIcon(android.R.drawable.ic_popup_reminder)
      .setContentTitle("Time to study")
      .setContentText(title)
      .setContentIntent(pi)
      .setAutoCancel(true)
      .build()
    try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
  }

  fun schedule(ctx: Context, taskId: Long, title: String, atMillis: Long) {
    val delay = atMillis - System.currentTimeMillis()
    if (delay <= 0) return
    val req = OneTimeWorkRequestBuilder<ReminderWorker>()
      .setInitialDelay(delay, TimeUnit.MILLISECONDS)
      .setInputData(Data.Builder().putString("title", title).putInt("id", taskId.toInt()).build())
      .build()
    WorkManager.getInstance(ctx).enqueueUniqueWork("reminder_$taskId", androidx.work.ExistingWorkPolicy.REPLACE, req)
  }

  fun cancel(ctx: Context, taskId: Long) {
    WorkManager.getInstance(ctx).cancelUniqueWork("reminder_$taskId")
  }
}
