package com.example.ui.components

import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.camera.core.CameraSelector
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.theme.*
import java.io.File

private const val PROCTOR_TAG = "CameraProctor"

/**
 * Live CameraX Front-Camera Preview & Continuous Video Recorder for Online Exam Proctoring.
 * Waits for PreviewView STREAMING state before starting MPEG4 recording, uses device-validated
 * quality profiles with a 5.5 MB file-size cap for reliable Cloud upload, and defers camera
 * unbinding until VideoRecordEvent.Finalize completes so MPEG4Writer flushes cleanly.
 */
@Composable
fun CameraProctorPipBox(
    examCode: String,
    studentCode: String,
    cameraPermissionGranted: Boolean,
    onRecordingStarted: (fileName: String) -> Unit,
    onRecordingSaved: (fileName: String) -> Unit,
    onRecordingFileSaved: (file: File) -> Unit = {},
    onCameraError: (reason: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnRecordingStarted by rememberUpdatedState(onRecordingStarted)
    val latestOnRecordingSaved by rememberUpdatedState(onRecordingSaved)
    val latestOnRecordingFileSaved by rememberUpdatedState(onRecordingFileSaved)
    val latestOnCameraError by rememberUpdatedState(onCameraError)

    var isRecording by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }

    val pulse = rememberInfiniteTransition(label = "rec_pulse")
    val dotAlpha by pulse.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "rec_alpha",
    )

    DisposableEffect(cameraPermissionGranted, previewViewRef, lifecycleOwner) {
        if (!cameraPermissionGranted) {
            onDispose { }
        } else {
            val previewView = previewViewRef
            var disposed = false
            var recordingInitiated = false
            var recordingFinalized = false
            var recordingStopped = false
            var boundProvider: ProcessCameraProvider? = null
            var activeRecording: Recording? = null
            var streamObserver: Observer<PreviewView.StreamState>? = null
            val mainHandler = Handler(Looper.getMainLooper())
            var deferredUnbindRunnable: Runnable? = null

            if (previewView != null) {
                val providerFuture = ProcessCameraProvider.getInstance(context)
                val mainExecutor = ContextCompat.getMainExecutor(context)
                providerFuture.addListener({
                    if (disposed) return@addListener
                    try {
                        val provider = providerFuture.get()
                        if (disposed) return@addListener
                        boundProvider = provider

                        val preview = Preview.Builder().build().also {
                            it.surfaceProvider = previewView.surfaceProvider
                        }
                        val qualitySelector = QualitySelector.fromOrderedList(
                            listOf(Quality.LOWEST, Quality.SD),
                            FallbackStrategy.lowerQualityOrHigherThan(Quality.LOWEST),
                        )
                        val recorder = Recorder.Builder()
                            .setQualitySelector(qualitySelector)
                            .build()
                        val videoCapture = VideoCapture.withOutput(recorder)

                        val selector = when {
                            provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                            provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                            else -> null
                        }

                        if (selector == null) {
                            val msg = "No camera hardware available on this device."
                            cameraError = msg
                            latestOnCameraError(msg)
                            return@addListener
                        }

                        provider.unbindAll()
                        provider.bindToLifecycle(lifecycleOwner, selector, preview, videoCapture)

                        fun startRecordingOnceStreaming() {
                            if (disposed || recordingInitiated) return
                            recordingInitiated = true
                            try {
                                val proctorDir = File(context.filesDir, "proctoring").apply { mkdirs() }
                                val safeExam = examCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                val safeStudent = studentCode.replace(Regex("[^a-zA-Z0-9_-]"), "_")
                                val outFile = File(proctorDir, "proctor_${safeExam}_${safeStudent}_${System.currentTimeMillis()}.mp4")

                                val outputOptions = FileOutputOptions.Builder(outFile)
                                    .setFileSizeLimit(5_500_000L)
                                    .build()

                                activeRecording = videoCapture.output
                                    .prepareRecording(context, outputOptions)
                                    .start(mainExecutor) { event ->
                                        when (event) {
                                            is VideoRecordEvent.Start -> {
                                                isRecording = true
                                                cameraError = null
                                                latestOnRecordingStarted(outFile.name)
                                            }
                                            is VideoRecordEvent.Finalize -> {
                                                recordingFinalized = true
                                                isRecording = false
                                                deferredUnbindRunnable?.let { mainHandler.removeCallbacks(it) }
                                                deferredUnbindRunnable = null
                                                if (disposed) {
                                                    runCatching { boundProvider?.unbindAll() }
                                                    boundProvider = null
                                                }
                                                val isUsable = (!event.hasError() ||
                                                    event.error == VideoRecordEvent.Finalize.ERROR_FILE_SIZE_LIMIT_REACHED) &&
                                                    outFile.exists() && outFile.length() > 100L
                                                if (isUsable) {
                                                    latestOnRecordingSaved(outFile.name)
                                                    latestOnRecordingFileSaved(outFile)
                                                } else {
                                                    runCatching { if (outFile.exists()) outFile.delete() }
                                                    Log.w(PROCTOR_TAG, "Video recording finalized without usable clip (code=${event.error})")
                                                }
                                            }
                                        }
                                    }
                            } catch (e: Exception) {
                                Log.e(PROCTOR_TAG, "Failed to start exam video recording", e)
                                val msg = e.localizedMessage ?: "Unable to start exam video recording."
                                cameraError = msg
                                latestOnCameraError(msg)
                            }
                        }

                        if (previewView.previewStreamState.value == PreviewView.StreamState.STREAMING) {
                            startRecordingOnceStreaming()
                        } else {
                            val obs = Observer<PreviewView.StreamState> { state ->
                                if (state == PreviewView.StreamState.STREAMING && !disposed && !recordingInitiated) {
                                    streamObserver?.let { previewView.previewStreamState.removeObserver(it) }
                                    streamObserver = null
                                    startRecordingOnceStreaming()
                                }
                            }
                            streamObserver = obs
                            previewView.previewStreamState.observe(lifecycleOwner, obs)
                        }
                    } catch (e: Exception) {
                        Log.e(PROCTOR_TAG, "Failed to bind proctoring camera", e)
                        val msg = e.localizedMessage ?: "Unable to start proctoring camera."
                        cameraError = msg
                        latestOnCameraError(msg)
                    }
                }, mainExecutor)
            }

            onDispose {
                disposed = true
                streamObserver?.let { obs ->
                    runCatching { previewView?.previewStreamState?.removeObserver(obs) }
                }
                streamObserver = null

                val rec = activeRecording
                activeRecording = null
                if (rec != null && !recordingFinalized && !recordingStopped) {
                    recordingStopped = true
                    runCatching { rec.stop() }
                    // Defer unbindAll until VideoRecordEvent.Finalize finishes flushing MPEG4Writer,
                    // with a safety timeout fallback so camera hardware is always released.
                    val fallback = Runnable {
                        if (!recordingFinalized) {
                            runCatching { boundProvider?.unbindAll() }
                            boundProvider = null
                        }
                    }
                    deferredUnbindRunnable = fallback
                    mainHandler.postDelayed(fallback, 1500L)
                } else {
                    deferredUnbindRunnable?.let { mainHandler.removeCallbacks(it) }
                    deferredUnbindRunnable = null
                    runCatching { boundProvider?.unbindAll() }
                    boundProvider = null
                }
            }
        }
    }

    Surface(
        modifier = modifier
            .size(width = 104.dp, height = 124.dp)
            .testTag("exam_proctor_camera_box"),
        shape = RoundedCornerShape(14.dp),
        color = RoyalBlueDeep,
        border = BorderStroke(
            width = 2.dp,
            color = if (isRecording) CrimsonAlert else GoldenYellow,
        ),
        shadowElevation = 6.dp,
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (cameraPermissionGranted && cameraError == null) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            previewViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = if (cameraPermissionGranted) Icons.Default.Videocam else Icons.Default.VideocamOff,
                        contentDescription = "Proctor Camera Status",
                        tint = GoldenYellow,
                        modifier = Modifier.size(24.dp),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = if (!cameraPermissionGranted) "Cam Off" else "Active",
                        style = MaterialTheme.typography.labelSmall,
                        color = PureWhite,
                        fontSize = 10.sp,
                    )
                }
            }

            // Live REC pill overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(
                            if (isRecording) CrimsonAlert.copy(alpha = dotAlpha)
                            else GoldenYellow
                        )
                )
                Text(
                    text = if (isRecording) "REC" else "CAM",
                    color = PureWhite,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}
