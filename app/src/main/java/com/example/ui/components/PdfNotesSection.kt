package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PdfNoteRecord
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Shared Cloud PDF Study Notes section used across CEO, Teacher, and Student Portals.
 * CEO & Teachers can pick a PDF file (zero permissions via OpenDocument) or create a branded PDF from typed notes.
 * Students can view every page directly in-app or download the real PDF to Downloads/SunsshineAcademy/.
 */
@Composable
fun SharedPdfNotesSection(
    pdfNotes: List<PdfNoteRecord>,
    canUpload: Boolean,
    canDeleteAll: Boolean,
    currentUserUid: String,
    uploaderDisplayName: String,
    isBusy: Boolean,
    onUploadPdfNote: (
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        fileName: String,
        pdfBytes: ByteArray,
        summary: String?,
        onDone: () -> Unit,
    ) -> Unit,
    onFetchPdfBytes: suspend (PdfNoteRecord, (Int, Int) -> Unit) -> Result<ByteArray>,
    onDeletePdfNote: (PdfNoteRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showUploadDialog by remember { mutableStateOf(false) }
    var activeProgressNoteId by remember { mutableStateOf<String?>(null) }
    var progressLabel by remember { mutableStateOf("") }
    var viewingPdf by remember { mutableStateOf<Pair<PdfNoteRecord, ByteArray>?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeading(
            eyebrow = "Cloud PDF Study Notes",
            title = "Shared PDF Notes (${pdfNotes.size})",
            accent = CrimsonAlert,
        )

        if (canUpload) {
            SunriseGradientButton(
                text = "Share PDF Note (Pick PDF / Create PDF)",
                icon = Icons.Default.PictureAsPdf,
                enabled = !isBusy,
                onClick = { showUploadDialog = true },
                modifier = Modifier.fillMaxWidth(),
                testTagName = "open_upload_pdf_note_btn",
            )
        }

        if (pdfNotes.isEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("pdf_notes_empty_card"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(CrimsonSoft),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = "PDF Notes", tint = CrimsonAlert)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("No PDF notes uploaded yet", style = MaterialTheme.typography.titleSmall, color = RoyalBlueDeep)
                        Text(
                            if (canUpload) {
                                "Tap 'Share PDF Note' above to pick any PDF from your phone or generate a formatted Sunsshine Academy PDF note for students."
                            } else {
                                "PDF notes shared by CEO & Teachers will appear here ready for instant viewing and one-tap download."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
            }
        } else {
            pdfNotes.forEach { note ->
                val isDownloadingThis = activeProgressNoteId == note.id
                val canDeleteThis = canDeleteAll || (canUpload && note.uploaderUid == currentUserUid)
                val dateText = note.createdAt?.toDate()?.let {
                    SimpleDateFormat("dd MMM yyyy", Locale.US).format(it)
                } ?: "Just now"

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pdf_note_card_${note.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(CrimsonSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Default.PictureAsPdf,
                                contentDescription = "PDF document",
                                tint = CrimsonAlert,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill("PDF • ${formatByteSize(note.fileSizeBytes)}", CrimsonSoft, CrimsonAlert)
                                StatusPill(note.uploaderRole, RoyalBlueContainer, RoyalBlue)
                            }
                            Text(note.title, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                            Text(
                                "${note.subject} • ${note.classLevel} (${note.batchName})",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            Text(
                                "File: ${note.fileName} • By ${note.uploadedBy} • $dateText",
                                style = MaterialTheme.typography.labelSmall,
                                color = SunriseOrangeDark,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (!note.summary.isNullOrBlank()) {
                                Text(note.summary, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                            }
                        }
                        if (canDeleteThis) {
                            IconButton(
                                onClick = { onDeletePdfNote(note) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("delete_pdf_note_${note.id}"),
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = "Delete PDF ${note.title}", tint = CrimsonAlert)
                            }
                        }
                    }

                    if (isDownloadingThis) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SunriseOrange)
                        Spacer(Modifier.height(4.dp))
                        Text(progressLabel, style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                    }

                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        SunriseGradientButton(
                            text = "Download PDF",
                            icon = Icons.Default.Download,
                            enabled = activeProgressNoteId == null,
                            onClick = {
                                scope.launch {
                                    activeProgressNoteId = note.id
                                    progressLabel = "Downloading PDF from Cloud..."
                                    onFetchPdfBytes(note) { done, total ->
                                        progressLabel = "Downloading PDF ($done / $total parts)..."
                                    }.onSuccess { bytes ->
                                        savePdfBytesToDownloads(context, note.fileName, bytes)
                                            .onSuccess { msg -> onShowMessage(msg) }
                                            .onFailure { err -> onShowMessage(err.localizedMessage ?: "Failed to save PDF.") }
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to download PDF from Cloud.")
                                    }
                                    activeProgressNoteId = null
                                }
                            },
                            modifier = Modifier.weight(1f),
                            testTagName = "download_pdf_btn_${note.id}",
                        )
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    activeProgressNoteId = note.id
                                    progressLabel = "Opening PDF Viewer..."
                                    onFetchPdfBytes(note) { done, total ->
                                        progressLabel = "Loading PDF ($done / $total parts)..."
                                    }.onSuccess { bytes ->
                                        viewingPdf = note to bytes
                                    }.onFailure { err ->
                                        onShowMessage(err.localizedMessage ?: "Unable to load PDF.")
                                    }
                                    activeProgressNoteId = null
                                }
                            },
                            enabled = activeProgressNoteId == null,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("view_pdf_btn_${note.id}"),
                        ) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("View PDF")
                        }
                    }
                }
            }
        }
    }

    if (showUploadDialog) {
        UploadPdfNoteDialog(
            uploadedBy = uploaderDisplayName,
            isBusy = isBusy,
            onDismiss = { showUploadDialog = false },
            onUpload = { title, subject, classLevel, batch, fileName, bytes, summary ->
                onUploadPdfNote(title, subject, classLevel, batch, fileName, bytes, summary) {
                    showUploadDialog = false
                }
            },
            onShowMessage = onShowMessage,
        )
    }

    val activeViewer = viewingPdf
    if (activeViewer != null) {
        PdfNoteReaderDialog(
            note = activeViewer.first,
            pdfBytes = activeViewer.second,
            onDismiss = { viewingPdf = null },
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun UploadPdfNoteDialog(
    uploadedBy: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onUpload: (
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        fileName: String,
        pdfBytes: ByteArray,
        summary: String?,
    ) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var modeIndex by remember { mutableIntStateOf(0) } // 0 = Pick PDF file, 1 = Type & Generate PDF
    var title by remember { mutableStateOf("") }
    var subject by remember { mutableStateOf("Physics") }
    var classLevel by remember { mutableStateOf("Class 10") }
    var batchName by remember { mutableStateOf("All Batches") }
    var summary by remember { mutableStateOf("") }
    var typedNoteContent by remember { mutableStateOf("") }
    var pickedPdf by remember { mutableStateOf<PickedPdfFile?>(null) }
    var isReadingFile by remember { mutableStateOf(false) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isReadingFile = true
            readPdfUriBytes(context, uri)
                .onSuccess { file ->
                    pickedPdf = file
                    if (title.isBlank()) {
                        title = file.fileName.removeSuffix(".pdf").replace("_", " ").take(100)
                    }
                }
                .onFailure { err ->
                    onShowMessage(err.localizedMessage ?: "Could not read selected PDF.")
                }
            isReadingFile = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Share PDF Study Note") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Shared by $uploadedBy • Visible to all students for instant download", style = MaterialTheme.typography.bodySmall, color = InkSecondary)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = modeIndex == 0,
                        onClick = { modeIndex = 0 },
                        label = { Text("Pick PDF File") },
                        leadingIcon = { Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("pdf_mode_pick_file"),
                    )
                    FilterChip(
                        selected = modeIndex == 1,
                        onClick = { modeIndex = 1 },
                        label = { Text("Write -> PDF") },
                        leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        modifier = Modifier.testTag("pdf_mode_write_pdf"),
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Note Title (e.g., Optics Chapter 1 Notes)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("pdf_title_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = classLevel,
                        onValueChange = { classLevel = it },
                        label = { Text("Class") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
                OutlinedTextField(
                    value = batchName,
                    onValueChange = { batchName = it },
                    label = { Text("Batch / Group") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (modeIndex == 0) {
                    FilledTonalButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                        enabled = !isReadingFile && !isBusy,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("pick_pdf_file_btn"),
                    ) {
                        if (isReadingFile) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Reading PDF...")
                        } else {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (pickedPdf == null) "Choose PDF File (Up to 5.2 MB)" else "Change PDF File")
                        }
                    }
                    pickedPdf?.let { pdf ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = EmeraldSoft,
                            border = BorderStroke(1.dp, EmeraldSuccess),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = EmeraldSuccess)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pdf.fileName, style = MaterialTheme.typography.labelLarge, color = RoyalBlueDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Ready to share • ${formatByteSize(pdf.bytes.size.toLong())}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                }
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = typedNoteContent,
                        onValueChange = { typedNoteContent = it },
                        label = { Text("Full Note Content (Auto-formatted into Sunsshine PDF)") },
                        minLines = 5,
                        modifier = Modifier.fillMaxWidth().testTag("pdf_body_content_input"),
                    )
                }

                OutlinedTextField(
                    value = summary,
                    onValueChange = { summary = it },
                    label = { Text("Short Description / Instructions (Optional)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            val ready = !isBusy && !isReadingFile && title.trim().length >= 2 && subject.trim().length >= 2 &&
                if (modeIndex == 0) pickedPdf != null else typedNoteContent.trim().length >= 10
            SunriseGradientButton(
                text = if (isBusy) "Uploading..." else "Publish PDF",
                enabled = ready,
                onClick = {
                    if (modeIndex == 0) {
                        val file = pickedPdf ?: return@SunriseGradientButton
                        onUpload(title.trim(), subject.trim(), classLevel.trim(), batchName.trim(), file.fileName, file.bytes, summary.trim().takeIf { it.isNotEmpty() })
                    } else {
                        scope.launch {
                            val generatedBytes = generateBrandedNotePdf(
                                title = title.trim(),
                                subject = subject.trim(),
                                classLevel = classLevel.trim().ifBlank { "All Classes" },
                                batchName = batchName.trim().ifBlank { "All Batches" },
                                uploadedBy = uploadedBy,
                                contentBody = typedNoteContent.trim(),
                            )
                            val safeFileName = title.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(45) + ".pdf"
                            onUpload(title.trim(), subject.trim(), classLevel.trim(), batchName.trim(), safeFileName, generatedBytes, summary.trim().takeIf { it.isNotEmpty() })
                        }
                    }
                },
                testTagName = "confirm_upload_pdf_btn",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PdfNoteReaderDialog(
    note: PdfNoteRecord,
    pdfBytes: ByteArray,
    onDismiss: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var pageIndex by remember { mutableIntStateOf(0) }
    var pageCount by remember { mutableIntStateOf(0) }
    var renderedPage by remember { mutableStateOf<ImageBitmap?>(null) }
    var renderError by remember { mutableStateOf<String?>(null) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

    // Write temp PDF once and render active page via Android's native PdfRenderer
    LaunchedEffect(note.id, pageIndex) {
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "shared_pdfs").apply { mkdirs() }
                val tmp = File(dir, "view_${note.id}.pdf")
                if (!tmp.exists() || tmp.length().toInt() != pdfBytes.size) {
                    FileOutputStream(tmp).use { it.write(pdfBytes) }
                }
                ParcelFileDescriptor.open(tmp, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val safeIdx = pageIndex.coerceIn(0, renderer.pageCount - 1)
                            renderer.openPage(safeIdx).use { page ->
                                val scale = 2
                                val bmp = Bitmap.createBitmap(
                                    (page.width * scale).coerceIn(300, 1600),
                                    (page.height * scale).coerceIn(400, 2200),
                                    Bitmap.Config.ARGB_8888,
                                )
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                renderedPage = bmp.asImageBitmap()
                            }
                        }
                    }
                }
            }.onFailure { err ->
                renderError = err.localizedMessage ?: "Unable to preview this PDF page."
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            shape = RoundedCornerShape(22.dp),
            color = PureWhite,
            border = BorderStroke(1.5.dp, RoyalBlue),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            "${note.fileName} • ${if (pageCount > 0) "Page ${pageIndex + 1} of $pageCount" else "Loading..."}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("pdf_viewer_close_btn"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close PDF viewer")
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SlateBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    when {
                        renderError != null -> Text(renderError!!, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert, modifier = Modifier.padding(16.dp))
                        renderedPage != null -> Image(
                            bitmap = renderedPage!!,
                            contentDescription = "PDF page ${pageIndex + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize().padding(6.dp),
                        )
                        else -> CircularProgressIndicator(color = SunriseOrange)
                    }
                }

                if (pageCount > 1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedButton(
                            onClick = { if (pageIndex > 0) pageIndex -= 1 },
                            enabled = pageIndex > 0,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous page")
                            Text("Prev")
                        }
                        Text("Page ${pageIndex + 1} / $pageCount", style = MaterialTheme.typography.labelLarge, color = RoyalBlueDeep)
                        OutlinedButton(
                            onClick = { if (pageIndex < pageCount - 1) pageIndex += 1 },
                            enabled = pageIndex < pageCount - 1,
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) {
                            Text("Next")
                            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next page")
                        }
                    }
                }

                if (saveFeedback != null) {
                    Text(saveFeedback!!, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SunriseGradientButton(
                        text = "Save to Downloads",
                        icon = Icons.Default.Download,
                        onClick = {
                            scope.launch {
                                savePdfBytesToDownloads(context, note.fileName, pdfBytes)
                                    .onSuccess { msg ->
                                        saveFeedback = msg
                                        onShowMessage(msg)
                                    }
                                    .onFailure { err -> saveFeedback = err.localizedMessage }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        testTagName = "pdf_viewer_download_btn",
                    )
                    OutlinedButton(
                        onClick = { sharePdfBytes(context, note.fileName, pdfBytes) },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("pdf_viewer_share_btn"),
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Share PDF", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Share")
                    }
                }
            }
        }
    }
}
