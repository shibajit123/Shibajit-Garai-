package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.AcademyConstants
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class PickedPdfFile(
    val fileName: String,
    val bytes: ByteArray,
)

data class VideoFileMetadata(
    val durationSeconds: Long,
    val thumbnailBase64: String?,
)

const val CLOUD_BINARY_CHUNK_BYTES = 400_000 // ~533 KB Base64 per Firestore chunk doc (< 620 KB limit)
const val MAX_CLOUD_PDF_BYTES = 5_200_000    // Up to ~5.2 MB PDF (13 chunks)
const val MAX_CLOUD_VIDEO_BYTES = 6_000_000  // Up to ~6.0 MB MP4 (15 chunks)

fun encodeBytesToBase64Chunks(bytes: ByteArray, chunkSizeBytes: Int = CLOUD_BINARY_CHUNK_BYTES): List<String> {
    if (bytes.isEmpty()) return emptyList()
    val chunks = mutableListOf<String>()
    var offset = 0
    while (offset < bytes.size) {
        val len = min(chunkSizeBytes, bytes.size - offset)
        val encoded = Base64.encodeToString(bytes, offset, len, Base64.NO_WRAP)
        chunks.add(encoded)
        offset += len
    }
    return chunks
}

fun decodeBase64ChunksToBytes(chunks: List<String>): ByteArray {
    val out = ByteArrayOutputStream()
    chunks.forEach { chunk ->
        val decoded = Base64.decode(chunk, Base64.DEFAULT)
        out.write(decoded)
    }
    return out.toByteArray()
}

fun formatByteSize(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes / 1024.0).roundToInt()} KB"
        else -> String.format(Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
    }
}

fun formatDurationSeconds(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60L
    val secs = safe % 60L
    return String.format(Locale.US, "%02d:%02d", mins, secs)
}

/**
 * Reads a user-selected PDF document via zero-permission Storage Access Framework URI.
 */
suspend fun readPdfUriBytes(
    context: Context,
    uri: Uri,
    maxBytes: Int = MAX_CLOUD_PDF_BYTES,
): Result<PickedPdfFile> = withContext(Dispatchers.IO) {
    runCatching {
        val resolver = context.contentResolver
        var resolvedName = "Sunsshine_Note_${System.currentTimeMillis()}.pdf"
        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    val name = cursor.getString(idx)
                    if (!name.isNullOrBlank()) resolvedName = name
                }
            }
        }
        if (!resolvedName.lowercase(Locale.US).endsWith(".pdf")) {
            resolvedName = "$resolvedName.pdf"
        }

        val out = ByteArrayOutputStream()
        resolver.openInputStream(uri)?.use { input ->
            val buf = ByteArray(16 * 1024)
            var total = 0
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    error("PDF exceeds the ${formatByteSize(maxBytes.toLong())} cloud upload limit. Please select a smaller PDF.")
                }
                out.write(buf, 0, read)
            }
        } ?: error("Unable to open selected PDF file.")

        val bytes = out.toByteArray()
        require(bytes.size >= 10) { "Selected PDF file is empty." }
        PickedPdfFile(fileName = resolvedName.take(140), bytes = bytes)
    }
}

/**
 * Generates a clean multi-page Sunsshine Academy branded PDF directly from typed notes,
 * allowing CEO/Teachers to share formatted PDF notes even without an external PDF editor.
 */
suspend fun generateBrandedNotePdf(
    title: String,
    subject: String,
    classLevel: String,
    batchName: String,
    uploadedBy: String,
    contentBody: String,
): ByteArray = withContext(Dispatchers.IO) {
    val pdf = PdfDocument()
    try {
        val pageWidth = 595   // A4 width at 72 dpi
        val pageHeight = 842  // A4 height at 72 dpi
        val margin = 42f
        val maxLineWidth = pageWidth - margin * 2

        val headerBgPaint = Paint().apply { color = Color.rgb(18, 44, 102) }
        val accentPaint = Paint().apply { color = Color.rgb(245, 130, 32) }
        val headerTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val headerSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(255, 212, 82)
            textSize = 10.5f
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(18, 44, 102)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(90, 102, 122)
            textSize = 10.5f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(24, 32, 48)
            textSize = 12f
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(110, 120, 138)
            textSize = 9.5f
        }

        // Word-wrap all paragraphs cleanly
        val wrappedLines = mutableListOf<String>()
        contentBody.replace("\r\n", "\n").split("\n").forEach { para ->
            if (para.isBlank()) {
                wrappedLines.add("")
            } else {
                var current = StringBuilder()
                para.split(" ").forEach { word ->
                    val candidate = if (current.isEmpty()) word else "$current $word"
                    if (bodyPaint.measureText(candidate) <= maxLineWidth) {
                        current = StringBuilder(candidate)
                    } else {
                        if (current.isNotEmpty()) wrappedLines.add(current.toString())
                        current = StringBuilder(word)
                    }
                }
                if (current.isNotEmpty()) wrappedLines.add(current.toString())
            }
        }

        val dateLabel = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
        var pageNumber = 1
        var lineIndex = 0

        while (lineIndex < wrappedLines.size || pageNumber == 1) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas
            var y: Float

            if (pageNumber == 1) {
                canvas.drawRect(0f, 0f, pageWidth.toFloat(), 86f, headerBgPaint)
                canvas.drawRect(0f, 82f, pageWidth.toFloat(), 86f, accentPaint)
                canvas.drawText(AcademyConstants.ACADEMY_NAME, margin, 38f, headerTitlePaint)
                canvas.drawText(
                    "${AcademyConstants.ACADEMY_TAGLINE} • Official Study Note PDF",
                    margin,
                    60f,
                    headerSubPaint,
                )
                y = 120f
                canvas.drawText(title.take(64), margin, y, titlePaint)
                y += 20f
                canvas.drawText("Subject: $subject  •  Class: $classLevel  •  Batch: $batchName", margin, y, metaPaint)
                y += 16f
                canvas.drawText("Shared by: $uploadedBy  •  Date: $dateLabel", margin, y, metaPaint)
                y += 14f
                canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
                y += 24f
            } else {
                canvas.drawText("${AcademyConstants.ACADEMY_NAME} — ${title.take(45)}", margin, 36f, metaPaint)
                canvas.drawLine(margin, 44f, pageWidth - margin, 44f, accentPaint)
                y = 70f
            }

            val bottomLimit = pageHeight - 54f
            while (lineIndex < wrappedLines.size && y <= bottomLimit) {
                val line = wrappedLines[lineIndex]
                if (line.isNotEmpty()) {
                    canvas.drawText(line, margin, y, bodyPaint)
                }
                y += 18f
                lineIndex++
            }

            canvas.drawText(
                "Sunsshine Academy • Founder & Director: ${AcademyConstants.FOUNDER_NAME} • Page $pageNumber",
                margin,
                pageHeight - 24f,
                footerPaint,
            )
            pdf.finishPage(page)
            pageNumber++
            if (lineIndex >= wrappedLines.size) break
        }

        val out = ByteArrayOutputStream()
        pdf.writeTo(out)
        out.toByteArray()
    } finally {
        pdf.close()
    }
}

/**
 * Saves downloaded PDF bytes to the user's Downloads/SunsshineAcademy folder (zero storage permissions on API 29+).
 */
suspend fun savePdfBytesToDownloads(
    context: Context,
    fileName: String,
    pdfBytes: ByteArray,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val baseSafe = fileName
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .let { if (it.lowercase(Locale.US).endsWith(".pdf")) it else "$it.pdf" }
            .take(80)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, baseSafe)
                put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/SunsshineAcademy")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create PDF file in Downloads.")
            resolver.openOutputStream(uri)?.use { it.write(pdfBytes) }
                ?: error("Could not write PDF data.")
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Downloaded to Downloads/SunsshineAcademy/$baseSafe"
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, baseSafe)
            FileOutputStream(file).use { it.write(pdfBytes) }
            "Downloaded to ${file.name}"
        }
    }
}

/**
 * Shares or opens a PDF file via FileProvider without requiring storage permissions.
 */
fun sharePdfBytes(context: Context, fileName: String, pdfBytes: ByteArray) {
    runCatching {
        val safeName = fileName
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .let { if (it.lowercase(Locale.US).endsWith(".pdf")) it else "$it.pdf" }
            .take(80)
        val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
        val file = File(dir, safeName)
        FileOutputStream(file).use { it.write(pdfBytes) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Open or Share PDF Note"))
    }
}

/**
 * Extracts MP4 duration and a compact JPEG thumbnail Base64 from a recorded exam proctoring video.
 */
suspend fun extractVideoFileMetadata(file: File): VideoFileMetadata = withContext(Dispatchers.IO) {
    val retriever = MediaMetadataRetriever()
    try {
        retriever.setDataSource(file.absolutePath)
        val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        val frame = retriever.getFrameAtTime(500_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            ?: retriever.getFrameAtTime(0L)
        val thumbB64 = frame?.let { bmp ->
            try {
                val maxSide = 320
                val longest = max(bmp.width, bmp.height).coerceAtLeast(1)
                val scaled = if (longest > maxSide) {
                    val scale = maxSide.toFloat() / longest.toFloat()
                    Bitmap.createScaledBitmap(
                        bmp,
                        max(1, (bmp.width * scale).roundToInt()),
                        max(1, (bmp.height * scale).roundToInt()),
                        true,
                    )
                } else {
                    bmp
                }
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                if (scaled != bmp) scaled.recycle()
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP).takeIf { it.length <= 80_000 }
            } finally {
                if (!bmp.isRecycled) bmp.recycle()
            }
        }
        VideoFileMetadata(
            durationSeconds = (durationMs / 1000L).coerceAtLeast(1L),
            thumbnailBase64 = thumbB64,
        )
    } catch (_: Exception) {
        VideoFileMetadata(durationSeconds = 0L, thumbnailBase64 = null)
    } finally {
        runCatching { retriever.release() }
    }
}

/**
 * Saves an exam proctoring MP4 video to Movies/SunsshineProctoring (zero permissions on API 29+).
 */
suspend fun saveProctorVideoToDevice(
    context: Context,
    fileName: String,
    sourceFile: File,
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val safeName = fileName
            .replace(Regex("[^a-zA-Z0-9._\\-]"), "_")
            .let { if (it.lowercase(Locale.US).endsWith(".mp4")) it else "$it.mp4" }
            .take(80)
        val bytes = sourceFile.readBytes()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, safeName)
                put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SunsshineProctoring")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Could not create video file in Movies.")
            resolver.openOutputStream(uri)?.use { it.write(bytes) }
                ?: error("Could not write video bytes.")
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            "Saved to Movies/SunsshineProctoring/$safeName"
        } else {
            val dir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: context.filesDir
            if (!dir.exists()) dir.mkdirs()
            val out = File(dir, safeName)
            FileOutputStream(out).use { it.write(bytes) }
            "Saved to ${out.name}"
        }
    }
}
