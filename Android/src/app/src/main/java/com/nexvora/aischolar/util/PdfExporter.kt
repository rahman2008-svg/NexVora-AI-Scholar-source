package com.nexvora.aischolar.util

import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File

/** Writes a real, readable A4 PDF using the platform PdfDocument API (no external services). */
object PdfExporter {
  private const val W = 595
  private const val H = 842
  private const val M = 48

  fun export(ctx: Context, title: String, body: String): File {
    val dir = File(ctx.cacheDir, "exports").apply { mkdirs() }
    val file = File(dir, safeName(title) + ".pdf")
    val doc = PdfDocument()
    val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 20f; typeface = Typeface.DEFAULT_BOLD }
    val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 12f }
    val width = W - 2 * M
    val plain = stripMarkdown(body)
    val titleLayout = StaticLayout.Builder.obtain(title, 0, title.length, titlePaint, width).build()
    val bodyLayout = StaticLayout.Builder.obtain(plain, 0, plain.length, bodyPaint, width)
      .setLineSpacing(3f, 1f).setAlignment(Layout.Alignment.ALIGN_NORMAL).build()

    var page = 0
    var line = 0
    val total = bodyLayout.lineCount
    do {
      val info = PdfDocument.PageInfo.Builder(W, H, ++page).create()
      val p = doc.startPage(info)
      val c = p.canvas
      var y = M.toFloat()
      if (page == 1) {
        c.save(); c.translate(M.toFloat(), y); titleLayout.draw(c); c.restore()
        y += titleLayout.height + 14f
      }
      val limit = H - M
      val startTop = bodyLayout.getLineTop(line)
      var end = line
      while (end < total && y + (bodyLayout.getLineBottom(end) - startTop) <= limit) end++
      if (end == line) end = line + 1 // always make progress
      c.save()
      c.translate(M.toFloat(), y - startTop)
      c.clipRect(0f, startTop.toFloat(), width.toFloat(), bodyLayout.getLineBottom(end - 1).toFloat())
      bodyLayout.draw(c)
      c.restore()
      c.drawText("NexVora AI Scholar  -  page $page", M.toFloat(), (H - 20).toFloat(), TextPaint().apply { textSize = 9f; color = 0xFF888888.toInt() })
      doc.finishPage(p)
      line = end
    } while (line < total)
    file.outputStream().use { doc.writeTo(it) }
    doc.close()
    return file
  }

  fun share(ctx: Context, file: File) {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.provider", file)
    val i = Intent(Intent.ACTION_SEND).apply {
      type = "application/pdf"
      putExtra(Intent.EXTRA_STREAM, uri)
      addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Share PDF").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
  }

  fun safeName(s: String): String = s.replace(Regex("[^\\p{L}\\p{N}_-]+"), "_").trim('_').take(40).ifBlank { "notes" }

  /** Light Markdown cleanup so exported text reads naturally. */
  fun stripMarkdown(s: String): String =
    s.lines().joinToString("\n") { l ->
      l.replace(Regex("^\\s{0,3}#{1,6}\\s*"), "")
        .replace(Regex("^\\s*[-*]\\s+"), "\u2022 ")
        .replace("**", "").replace("__", "").replace("`", "")
    }
}
