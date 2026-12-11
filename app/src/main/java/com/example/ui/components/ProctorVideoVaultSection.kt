package com.example.ui.components

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ProctorRecordingRecord
import com.example.ui.theme.*
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * CEO Exam Proctoring Cloud Video Vault inside CEO Portal -> Exam Portal.
 * Lets CEO Shibajit Garai watch student camera recordings downloaded from Cloud Firestore,
 * check app-switch counts, write verification notes, mark VERIFIED CLEAN / FLAGGED, save MP4, or delete.
 */
@Composable
fun CeoProctorVideoVaultSection(
    recordings: List<ProctorRecordingRecord>,
    onDownloadVideoToCache: suspend (ProctorRecordingRecord, (Int, Int) -> Unit) -> Result<File>,
    onReviewRecording: (recordingId: String, status: String, note: String?) -> Unit,
    onDeleteRecording: (ProctorRecordingRecord) -> Unit,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var filterStatus by remember { mutableStateOf("ALL") }
    var loadingRecordingId by remember { mutableStateOf<String?>(null) }
    var loadingProgressText by remember { mutableStateOf("") }
    var activePlayback by remember { mutableStateOf<Pair<ProctorRecordingRecord, File>?>(null) }

    val filtered = remember(recordings, filterStatus) {
        if (filterStatus == "ALL") recordings else recordings.filter { it.verificationStatus == filterStatus }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SectionHeading(
            eyebrow = "Cloud Exam Video Verification",
            title = "Recorded Exam Videos (${recordings.size})",
            accent = RoyalBlue,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                "ALL" to "All (${recordings.size})",
                "PENDING_REVIEW" to "Pending (${recordings.count { it.verificationStatus == "PENDING_REVIEW" }})",
                "VERIFIED_CLEAN" to "Verified (${recordings.count { it.verificationStatus == "VERIFIED_CLEAN" }})",
                "FLAGGED_CHEATING" to "Flagged (${recordings.count { it.verificationStatus == "FLAGGED_CHEATING" }})",
            ).forEach { (key, label) ->
                FilterChip(
                    selected = filterStatus == key,
                    onClick = { filterStatus = key },
                    label = { Text(label) },
                    modifier = Modifier.testTag("ceo_video_filter_${key.lowercase()}"),
                )
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ceo_video_vault_empty"),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(RoyalBlueContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Default.VideoLibrary, contentDescription = "Cloud Exam Videos", tint = RoyalBlue)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            if (recordings.isEmpty()) "Cloud Proctoring Video Vault Ready" else "No recordings in this filter",
                            style = MaterialTheme.typography.titleSmall,
                            color = RoyalBlueDeep,
                        )
                        Text(
                            "Whenever a student finishes an online exam with camera proctoring enabled, their recorded MP4 video automatically uploads to Cloud Firestore so you can play and verify it right here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                }
            }
        } else {
            filtered.forEach { rec ->
                val thumb = remember(rec.thumbnailBase64) { decodeBase64ToImageBitmap(rec.thumbnailBase64) }
                val isDownloadingThis = loadingRecordingId == rec.id
                val dateLabel = rec.createdAt?.toDate()?.let {
                    SimpleDateFormat("dd MMM, hh:mm a", Locale.US).format(it)
                } ?: "Just now"

                val (statusLabel, statusBg, statusFg) = when (rec.verificationStatus) {
                    "VERIFIED_CLEAN" -> Triple("VERIFIED CLEAN", EmeraldSoft, EmeraldSuccess)
                    "FLAGGED_CHEATING" -> Triple("FLAGGED", CrimsonSoft, CrimsonAlert)
                    else -> Triple("PENDING REVIEW", GoldenAmberSoft, GoldenAmberDeep)
                }

                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ceo_proctor_video_card_${rec.id}"),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Video thumbnail preview box with Play overlay
                        Box(
                            modifier = Modifier
                                .size(width = 96.dp, height = 74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RoyalBlueDeep)
                                .clickable(enabled = loadingRecordingId == null) {
                                    scope.launch {
                                        loadingRecordingId = rec.id
                                        loadingProgressText = "Fetching video from Cloud..."
                                        onDownloadVideoToCache(rec) { done, total ->
                                            loadingProgressText = "Downloading video ($done / $total segments)..."
                                        }.onSuccess { file ->
                                            activePlayback = rec to file
                                        }.onFailure { err ->
                                            onShowMessage(err.localizedMessage ?: "Failed to load exam video.")
                                        }
                                        loadingRecordingId = null
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (thumb != null) {
                                Image(
                                    bitmap = thumb,
                                    contentDescription = "Preview frame of ${rec.studentName} exam video",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Default.PlayArrow, contentDescription = "Play video", tint = PureWhite, modifier = Modifier.size(22.dp))
                            }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = Color.Black.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp),
                            ) {
                                Text(
                                    formatDurationSeconds(rec.durationSeconds),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureWhite,
                                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(statusLabel, statusBg, statusFg)
                                if (rec.appSwitchCount > 0L) {
                                    StatusPill("${rec.appSwitchCount} Switch!", CrimsonAlert, PureWhite)
                                }
                            }
                            Text(
                                "${rec.studentName} (${rec.studentCode})",
                                style = MaterialTheme.typography.titleSmall,
                                color = RoyalBlueDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                "${rec.examTitle} • ${formatByteSize(rec.fileSizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(dateLabel, style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                        }

                        IconButton(
                            onClick = { onDeleteRecording(rec) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("ceo_delete_proctor_video_${rec.id}"),
                        ) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete exam video", tint = CrimsonAlert)
                        }
                    }

                    if (!rec.ceoReviewNote.isNullOrBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "CEO Note: ${rec.ceoReviewNote}",
                            style = MaterialTheme.typography.bodySmall,
                            color = RoyalBlue,
                            fontWeight = FontWeight.Medium,
                        )
                    }

                    if (isDownloadingThis) {
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SunriseOrange)
                        Spacer(Modifier.height(4.dp))
                        Text(loadingProgressText, style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                    }

                    Spacer(Modifier.height(10.dp))
                    SunriseGradientButton(
                        text = if (isDownloadingThis) "Loading Video..." else "Watch & Verify Exam Video",
                        icon = Icons.Default.PlayCircleOutline,
                        enabled = loadingRecordingId == null,
                        onClick = {
                            scope.launch {
                                loadingRecordingId = rec.id
                                loadingProgressText = "Fetching video from Cloud..."
                                onDownloadVideoToCache(rec) { done, total ->
                                    loadingProgressText = "Downloading video ($done / $total segments)..."
                                }.onSuccess { file ->
                                    activePlayback = rec to file
                                }.onFailure { err ->
                                    onShowMessage(err.localizedMessage ?: "Failed to load exam video.")
                                }
                                loadingRecordingId = null
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "ceo_watch_video_btn_${rec.id}",
                    )
                }
            }
        }
    }

    val playback = activePlayback
    if (playback != null) {
        ProctorVideoVerifyDialog(
            recording = playback.first,
            videoFile = playback.second,
            onDismiss = { activePlayback = null },
            onSubmitVerification = { status, note ->
                onReviewRecording(playback.first.id, status, note)
                activePlayback = null
            },
            onShowMessage = onShowMessage,
        )
    }
}

@Composable
private fun ProctorVideoVerifyDialog(
    recording: ProctorRecordingRecord,
    videoFile: File,
    onDismiss: () -> Unit,
    onSubmitVerification: (status: String, note: String?) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var ceoNote by remember(recording.id) { mutableStateOf(recording.ceoReviewNote.orEmpty()) }
    var saveFeedback by remember { mutableStateOf<String?>(null) }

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
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("CEO Exam Video Verification", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                        Text("${recording.studentName} (${recording.studentCode})", style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                        Text(
                            "${recording.examTitle} • ${formatDurationSeconds(recording.durationSeconds)} • Switches: ${recording.appSwitchCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(48.dp).testTag("ceo_video_player_close"),
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close video player")
                    }
                }

                // Embedded Android VideoView with MediaController (play/pause/seek)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    AndroidView(
                        factory = { ctx ->
                            VideoView(ctx).apply {
                                val controller = MediaController(ctx)
                                controller.setAnchorView(this)
                                setMediaController(controller)
                                setVideoURI(Uri.fromFile(videoFile))
                                setOnPreparedListener { mp ->
                                    mp.isLooping = false
                                    start()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                OutlinedTextField(
                    value = ceoNote,
                    onValueChange = { ceoNote = it },
                    label = { Text("CEO Verification Remark (Optional)") },
                    placeholder = { Text("e.g., Clean exam session verified / Unusual head movement noted") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth().testTag("ceo_video_verify_note_input"),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = { onSubmitVerification("VERIFIED_CLEAN", ceoNote.trim().takeIf { it.isNotEmpty() }) },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess, contentColor = PureWhite),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_video_mark_clean_btn"),
                    ) {
                        Icon(Icons.Default.Verified, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify Clean")
                    }
                    Button(
                        onClick = { onSubmitVerification("FLAGGED_CHEATING", ceoNote.trim().takeIf { it.isNotEmpty() }) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = PureWhite),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_video_flag_btn"),
                    ) {
                        Icon(Icons.Default.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Flag Violation")
                    }
                }

                if (saveFeedback != null) {
                    Text(saveFeedback!!, style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                saveProctorVideoToDevice(context, recording.fileName, videoFile)
                                    .onSuccess { msg ->
                                        saveFeedback = msg
                                        onShowMessage(msg)
                                    }
                                    .onFailure { err -> saveFeedback = err.localizedMessage }
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_video_save_mp4_btn"),
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save MP4")
                    }
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Close")
                    }
                }
            }
        }
    }
}
