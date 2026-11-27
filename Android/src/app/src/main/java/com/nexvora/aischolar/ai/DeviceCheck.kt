package com.nexvora.aischolar.ai

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs

enum class Compat { OK, WARN, BLOCKED }

data class CompatResult(val level: Compat, val messages: List<String>)

/** Pure rules so they can be unit tested without a device. */
object CompatRules {
  fun evaluate(
    modelBytes: Long,
    minRamGb: Int?,
    deviceRamBytes: Long,
    freeStorageBytes: Long,
    sdk: Int,
    minSdk: Int = 31,
  ): CompatResult {
    val msgs = ArrayList<String>()
    var level = Compat.OK
    fun warn(m: String) { msgs.add(m); if (level == Compat.OK) level = Compat.WARN }
    fun block(m: String) { msgs.add(m); level = Compat.BLOCKED }

    if (sdk < minSdk) block("Needs Android $minSdk (API $minSdk) or newer.")
    if (modelBytes > 0 && freeStorageBytes in 0 until modelBytes + MARGIN)
      block("Not enough free storage: needs about ${gb(modelBytes + MARGIN)}, ${gb(freeStorageBytes)} free.")
    if (minRamGb != null && deviceRamBytes > 0) {
      val deviceGb = deviceRamBytes / GB.toDouble()
      // totalMem is reported a bit below the marketed RAM size, so allow ~15% slack before warning.
      if (deviceGb < minRamGb * 0.85) warn("Needs about $minRamGb GB RAM; this device has ${"%.1f".format(deviceGb)} GB. It may be slow or crash.")
    }
    if (msgs.isEmpty()) msgs.add("No issues detected. Actual speed still depends on your device.")
    return CompatResult(level, msgs)
  }

  private const val GB = 1024L * 1024 * 1024
  private const val MARGIN = 300L * 1024 * 1024
  private fun gb(b: Long) = "%.1f GB".format(b / GB.toDouble())
}

object DeviceCheck {
  fun totalRam(ctx: Context): Long {
    val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    return ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.totalMem
  }

  fun freeStorage(ctx: Context): Long =
    try { StatFs((ctx.getExternalFilesDir(null) ?: ctx.filesDir).path).availableBytes } catch (_: Exception) { -1L }

  fun evaluate(ctx: Context, modelBytes: Long, minRamGb: Int?): CompatResult =
    CompatRules.evaluate(modelBytes, minRamGb, totalRam(ctx), freeStorage(ctx), Build.VERSION.SDK_INT)
}
