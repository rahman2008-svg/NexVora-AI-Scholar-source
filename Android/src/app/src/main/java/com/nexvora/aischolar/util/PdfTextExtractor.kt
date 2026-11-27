package com.nexvora.aischolar.util

import android.content.Context
import android.net.Uri
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ExtractedPdf(val text: String, val pages: Int)

/**
 * Extracts embedded text from a PDF on-device. Scanned/image-only PDFs contain no text layer and
 * are NOT OCR'd: they yield empty text and the caller must tell the user so.
 */
object PdfTextExtractor {
  private const val MAX_CHARS = 400_000

  suspend fun extract(ctx: Context, uri: Uri): ExtractedPdf = withContext(Dispatchers.IO) {
    PDFBoxResourceLoader.init(ctx.applicationContext)
    val input = ctx.contentResolver.openInputStream(uri) ?: error("Cannot open the selected file.")
    input.use { stream ->
      PDDocument.load(stream).use { doc ->
        val pages = doc.numberOfPages
        val text = PDFTextStripper().getText(doc).trim()
        ExtractedPdf(text.take(MAX_CHARS), pages)
      }
    }
  }

  /** Splits long text into model-sized chunks on paragraph boundaries. */
  fun chunk(text: String, size: Int = 5000): List<String> {
    if (text.length <= size) return listOf(text)
    val out = ArrayList<String>()
    val cur = StringBuilder()
    for (para in text.split("\n\n")) {
      if (cur.length + para.length > size && cur.isNotEmpty()) { out.add(cur.toString()); cur.clear() }
      if (para.length > size) para.chunked(size).forEach { out.add(it) } else cur.append(para).append("\n\n")
    }
    if (cur.isNotBlank()) out.add(cur.toString())
    return out
  }

  /** Picks the chunk(s) most relevant to [question] by simple keyword overlap (no embeddings). */
  fun relevant(chunks: List<String>, question: String, maxChars: Int = 5000): String {
    val words = question.lowercase().split(Regex("\\W+")).filter { it.length > 2 }.toSet()
    val ranked = chunks.sortedByDescending { c -> val l = c.lowercase(); words.count { it in l } }
    val sb = StringBuilder()
    for (c in ranked) { if (sb.length + c.length > maxChars && sb.isNotEmpty()) break; sb.append(c.take(maxChars)).append("\n") }
    return sb.toString()
  }
}
