package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Urgent real-time Proctoring Alert Banner displayed at the top of CEO & Teacher Portals
 * whenever a student switches apps or triggers a camera warning during an active exam.
 */
@Composable
fun UrgentProctorAlertBanner(
    alerts: List<ProctorAlertRecord>,
    actorName: String,
    onAcknowledge: (alertId: String) -> Unit,
    onViewAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unackedCritical = remember(alerts) {
        alerts.filter { !it.acknowledged && (it.severity == "CRITICAL" || it.severity == "WARNING") }
    }
    AnimatedVisibility(visible = unackedCritical.isNotEmpty(), modifier = modifier) {
        val latest = unackedCritical.firstOrNull() ?: return@AnimatedVisibility
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CrimsonSoft,
            border = BorderStroke(1.5.dp, CrimsonAlert),
            shadowElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .testTag("urgent_proctor_alert_banner"),
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.WarningAmber, contentDescription = "Proctor Alert", tint = CrimsonAlert)
                        Text(
                            text = "LIVE EXAM ALERT (${unackedCritical.size} UNREAD)",
                            style = MaterialTheme.typography.labelLarge,
                            color = CrimsonAlert,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    StatusPill(latest.alertType.replace("_", " "), CrimsonAlert, PureWhite)
                }
                Text(
                    text = "${latest.studentName} (${latest.studentCode}) • ${latest.examTitle}",
                    style = MaterialTheme.typography.titleSmall,
                    color = InkPrimary,
                )
                Text(
                    text = latest.details,
                    style = MaterialTheme.typography.bodySmall,
                    color = CrimsonAlert,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAcknowledge(latest.id) },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert, contentColor = PureWhite),
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Text("Acknowledge ($actorName)")
                    }
                    OutlinedButton(
                        onClick = onViewAll,
                        border = BorderStroke(1.dp, CrimsonAlert),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                        modifier = Modifier.heightIn(min = 40.dp),
                    ) {
                        Text("Open Proctor Monitor")
                    }
                }
            }
        }
    }
}

/**
 * Live Proctoring & App-Switch Alerts Feed inside CEO & Teacher Exam Portals.
 */
@Composable
fun ProctorAlertsFeedSection(
    alerts: List<ProctorAlertRecord>,
    actorName: String,
    onAcknowledge: (String) -> Unit,
    onDeleteAlert: ((String) -> Unit)? = null,
) {
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeading(
            eyebrow = "Live Anti-Cheat Monitoring",
            title = "Camera & App-Switch Alerts (${alerts.size})",
            accent = CrimsonAlert,
        )
        if (alerts.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = EmeraldSuccess)
                    Text(
                        "No proctoring violations detected. All live exam camera recordings & app-switch alerts appear here instantly.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            }
        } else {
            alerts.take(20).forEach { alert ->
                val isCritical = alert.severity == "CRITICAL"
                val isWarning = alert.severity == "WARNING"
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = when {
                        isCritical && !alert.acknowledged -> CrimsonSoft
                        isWarning && !alert.acknowledged -> GoldenAmberSoft
                        else -> PureWhite
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            isCritical -> CrimsonAlert
                            isWarning -> GoldenYellow
                            else -> BorderSubtle
                        }
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StatusPill(
                                text = alert.alertType.replace("_", " "),
                                containerColor = when {
                                    isCritical -> CrimsonAlert
                                    isWarning -> SunriseOrange
                                    else -> RoyalBlueContainer
                                },
                                contentColor = if (isCritical || isWarning) PureWhite else RoyalBlue,
                            )
                            StatusPill(
                                text = if (alert.acknowledged) "REVIEWED" else "LIVE • NEW",
                                containerColor = if (alert.acknowledged) EmeraldSoft else CrimsonSoft,
                                contentColor = if (alert.acknowledged) EmeraldSuccess else CrimsonAlert,
                            )
                        }
                        Text(
                            "${alert.studentName} (${alert.studentCode}) • ${alert.examTitle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary,
                        )
                        Text(alert.details, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        if (alert.switchCount > 0L) {
                            Text(
                                "Total App Switches: ${alert.switchCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        if (!alert.recordingFileRef.isNullOrBlank()) {
                            Text(
                                "Camera Recording Ref: ${alert.recordingFileRef}",
                                style = MaterialTheme.typography.labelSmall,
                                color = RoyalBlue,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (!alert.acknowledged) {
                                Button(
                                    onClick = { onAcknowledge(alert.id) },
                                    colors = ButtonDefaults.buttonColors(containerColor = RoyalBlue, contentColor = PureWhite),
                                    modifier = Modifier.heightIn(min = 42.dp),
                                ) {
                                    Text("Acknowledge")
                                }
                            }
                            OutlinedButton(
                                onClick = {
                                    openWhatsApp(
                                        context,
                                        "Sunsshine Academy Proctoring Notice (${alert.examTitle}): " +
                                            "${alert.alertType.replace("_", " ")} detected for ${alert.studentName} (${alert.studentCode}). " +
                                            "${alert.details}"
                                    )
                                },
                                modifier = Modifier.heightIn(min = 42.dp),
                            ) {
                                Icon(Icons.Default.Message, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Message Alert")
                            }
                            if (onDeleteAlert != null) {
                                IconButton(
                                    onClick = { onDeleteAlert(alert.id) },
                                    modifier = Modifier.size(48.dp).testTag("delete_proctor_alert_${alert.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete proctor alert",
                                        tint = CrimsonAlert,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Full-Featured 80-Mark Exam Portal Builder Dialog:
 * - Tab 0: AI Question Paper Assistant (Topic, Subject, Class, Board -> generates MCQ, True/False, SAQ, LAQ)
 * - Tab 1: Manual Question Builder & Paper Review (Add/remove MCQ, True/False, SAQ, LAQ, Fill Blank, Case-Based)
 * - Tab 2: Target & Publish (All / By Class / By Group-Batch / By Student ID Number / By Student Name + Proctoring toggle)
 */
@Composable
fun Exam80BuilderDialog(
    createdBy: String,
    students: List<StudentRecord>,
    aiGenerating: Boolean,
    aiError: String?,
    onClearAiError: () -> Unit,
    onGenerateWithAi: (
        subject: String,
        topic: String,
        classLevel: String,
        board: String,
        difficulty: String,
        mcqMarks: Long,
        trueFalseMarks: Long,
        saqMarks: Long,
        laqMarks: Long,
        extraInstructions: String,
        onGenerated: (GeneratedExamPaper) -> Unit,
    ) -> Unit,
    onDismiss: () -> Unit,
    onCreateExam: (
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        examDate: String,
        durationMinutes: Long,
        mcqMarks: Long,
        saqMarks: Long,
        laqMarks: Long,
        pdfUrl: String?,
        questions: List<ExamQuestion>,
        targetMode: String,
        targetStudentIds: List<String>,
        targetStudentNames: List<String>,
        proctoringEnabled: Boolean,
    ) -> Unit,
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=AI Assistant, 1=Manual Paper, 2=Publish Target

    // Core Exam Metadata
    var title by remember { mutableStateOf("Unit Assessment – 80 Marks") }
    var subject by remember { mutableStateOf("Physics & Computer Science") }
    var topic by remember { mutableStateOf("Laws of Motion, Electricity & Python Basics") }
    var classLevel by remember { mutableStateOf("Class 10–12") }
    var board by remember { mutableStateOf("CBSE / WBBSE / ICSE") }
    var batchName by remember { mutableStateOf(students.firstOrNull()?.batchName ?: "Pure Science-12") }
    var difficulty by remember { mutableStateOf("Standard Board") }
    var extraInstructions by remember { mutableStateOf("") }
    var examDate by remember { mutableStateOf(SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())) }
    var durationText by remember { mutableStateOf("90") }
    var pdfUrl by remember { mutableStateOf("") }

    // 80-Mark Split (Objective = MCQ + True/False)
    var mcqOnlyText by remember { mutableStateOf("20") }
    var tfText by remember { mutableStateOf("10") }
    var saqText by remember { mutableStateOf("20") }
    var laqText by remember { mutableStateOf("30") }

    // Questions List
    var questions by remember { mutableStateOf(AcademyConstants.DEFAULT_QUESTION_BANK) }

    // Manual Question Composer State
    var newQType by remember { mutableStateOf("MCQ") }
    var newQPrompt by remember { mutableStateOf("") }
    var newQMarks by remember { mutableStateOf("5") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var newQAnswer by remember { mutableStateOf("") }

    // Targeting & Proctoring State
    var targetMode by remember { mutableStateOf("ALL") } // ALL, CLASS, BATCH, STUDENT_IDS, STUDENT_NAMES
    val selectedStudentIds = remember { mutableStateListOf<String>() }
    val selectedStudentNames = remember { mutableStateListOf<String>() }
    var customIdsInput by remember { mutableStateOf("") }
    var customNamesInput by remember { mutableStateOf("") }
    var proctoringEnabled by remember { mutableStateOf(true) }

    val mcqOnly = mcqOnlyText.toLongOrNull() ?: 0L
    val tfMarks = tfText.toLongOrNull() ?: 0L
    val objectiveMarks = mcqOnly + tfMarks
    val saqMarks = saqText.toLongOrNull() ?: 0L
    val laqMarks = laqText.toLongOrNull() ?: 0L
    val total = objectiveMarks + saqMarks + laqMarks
    val valid80 = total == 80L && objectiveMarks >= 0L && saqMarks >= 0L && laqMarks >= 0L

    val uniqueClasses = remember(students) { students.map { it.classLevel }.distinct().filter { it.isNotBlank() } }
    val uniqueBatches = remember(students) { students.map { it.batchName }.distinct().filter { it.isNotBlank() } }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Smart Exam Portal — 80 Marks", style = MaterialTheme.typography.titleLarge, color = RoyalBlueDeep)
                Text("By $createdBy • AI + Manual • Target by ID / Class / Group / Name", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                // 3-Step Tab Bar
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    FilterChip(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("AI Assistant") },
                        modifier = Modifier.testTag("exam_builder_tab_ai"),
                    )
                    FilterChip(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        leadingIcon = { Icon(Icons.Default.EditNote, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Manual (${questions.size})") },
                        modifier = Modifier.testTag("exam_builder_tab_manual"),
                    )
                    FilterChip(
                        selected = activeTab == 2,
                        onClick = { activeTab = 2 },
                        leadingIcon = { Icon(Icons.Default.Group, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Publish Target") },
                        modifier = Modifier.testTag("exam_builder_tab_target"),
                    )
                }

                // 80-Mark Live Status Bar
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (valid80) EmeraldSoft else CrimsonSoft,
                    border = BorderStroke(1.dp, if (valid80) EmeraldSuccess else CrimsonAlert),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (valid80) {
                            "✓ 80/80 Validated • MCQ $mcqOnly + T/F $tfMarks + SAQ $saqMarks + LAQ $laqMarks"
                        } else {
                            "✗ Total is $total/80 — Adjust MCQ/T-F/SAQ/LAQ to sum to 80!"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (valid80) EmeraldSuccess else CrimsonAlert,
                        modifier = Modifier.padding(10.dp),
                    )
                }

                when (activeTab) {
                    // TAB 0: AI QUESTION PAPER ASSISTANT
                    0 -> {
                        if (!aiError.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = CrimsonSoft,
                                border = BorderStroke(1.dp, CrimsonAlert),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(aiError, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert, modifier = Modifier.weight(1f))
                                    IconButton(onClick = onClearAiError) {
                                        Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }

                        OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic / Chapters Syllabus") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = classLevel, onValueChange = { classLevel = it }, label = { Text("Class") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = board, onValueChange = { board = it }, label = { Text("Board") }, singleLine = true, modifier = Modifier.weight(1f))
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                            listOf("Easy Foundation", "Standard Board", "Challenging Olympiad").forEach { level ->
                                FilterChip(
                                    selected = difficulty == level,
                                    onClick = { difficulty = level },
                                    label = { Text(level, style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        Text("80-Mark Paper Split (MCQ + True/False + SAQ + LAQ = 80)", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedTextField(value = mcqOnlyText, onValueChange = { mcqOnlyText = it.filter(Char::isDigit) }, label = { Text("MCQ") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = tfText, onValueChange = { tfText = it.filter(Char::isDigit) }, label = { Text("T/F") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = saqText, onValueChange = { saqText = it.filter(Char::isDigit) }, label = { Text("SAQ") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = laqText, onValueChange = { laqText = it.filter(Char::isDigit) }, label = { Text("LAQ") }, singleLine = true, modifier = Modifier.weight(1f))
                        }

                        OutlinedTextField(
                            value = extraInstructions,
                            onValueChange = { extraInstructions = it },
                            label = { Text("Extra AI Instructions (e.g., numericals, diagrams, coding)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        SunriseGradientButton(
                            text = if (aiGenerating) "AI Generating 80-Mark Paper..." else "Generate Question Paper with AI",
                            icon = Icons.Default.AutoAwesome,
                            enabled = !aiGenerating && valid80 && subject.trim().length >= 2 && topic.trim().length >= 2,
                            onClick = {
                                onGenerateWithAi(
                                    subject.trim(),
                                    topic.trim(),
                                    classLevel.trim(),
                                    board.trim(),
                                    difficulty,
                                    mcqOnly,
                                    tfMarks,
                                    saqMarks,
                                    laqMarks,
                                    extraInstructions.trim(),
                                ) { paper ->
                                    title = paper.suggestedTitle
                                    questions = paper.questions
                                    activeTab = 1 // Jump straight to review/edit the generated paper!
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "generate_ai_exam_paper_button",
                        )
                        if (aiGenerating) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = SunriseOrange)
                        }
                    }

                    // TAB 1: MANUAL QUESTION BUILDER & QUESTION LIST REVIEW
                    1 -> {
                        OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Exam Paper Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = examDate, onValueChange = { examDate = it }, label = { Text("Exam Date") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = durationText, onValueChange = { durationText = it.filter(Char::isDigit) }, label = { Text("Duration (Mins)") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = pdfUrl, onValueChange = { pdfUrl = it }, label = { Text("Optional PDF Paper Link") }, singleLine = true, modifier = Modifier.fillMaxWidth())

                        HorizontalDivider()
                        Text("Add Question Manually", style = MaterialTheme.typography.titleSmall, color = RoyalBlue)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("MCQ", "TRUE_FALSE", "SAQ", "LAQ", "FILL_BLANK", "CASE_BASED").forEach { t ->
                                FilterChip(
                                    selected = newQType == t,
                                    onClick = {
                                        newQType = t
                                        if (t == "TRUE_FALSE") newQAnswer = "True"
                                    },
                                    label = { Text(t.replace("_", " "), style = MaterialTheme.typography.labelSmall) },
                                )
                            }
                        }

                        OutlinedTextField(
                            value = newQPrompt,
                            onValueChange = { newQPrompt = it },
                            label = { Text("Question Text") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        if (newQType == "MCQ") {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newQMarks,
                                onValueChange = { newQMarks = it.filter(Char::isDigit) },
                                label = { Text("Marks") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = newQAnswer,
                                onValueChange = { newQAnswer = it },
                                label = { Text(if (newQType == "TRUE_FALSE") "True or False" else "Correct Answer / Key") },
                                singleLine = true,
                                modifier = Modifier.weight(2f),
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                if (newQPrompt.trim().length >= 3) {
                                    val opts = when (newQType) {
                                        "MCQ" -> listOf(
                                            optA.ifBlank { newQAnswer.ifBlank { "Option A" } },
                                            optB.ifBlank { "Option B" },
                                            optC.ifBlank { "Option C" },
                                            optD.ifBlank { "Option D" },
                                        )
                                        "TRUE_FALSE" -> listOf("True", "False")
                                        else -> emptyList()
                                    }
                                    questions = questions + ExamQuestion(
                                        qid = "manual_q_${System.currentTimeMillis()}_${questions.size + 1}",
                                        type = newQType,
                                        prompt = newQPrompt.trim(),
                                        marks = (newQMarks.toLongOrNull() ?: 5L).coerceIn(1L, 30L),
                                        options = opts,
                                        correctAnswer = when (newQType) {
                                            "TRUE_FALSE" -> if (newQAnswer.equals("False", ignoreCase = true)) "False" else "True"
                                            else -> newQAnswer.ifBlank { opts.firstOrNull().orEmpty() }
                                        },
                                    )
                                    newQPrompt = ""
                                    optA = ""; optB = ""; optC = ""; optD = ""
                                    newQAnswer = ""
                                }
                            },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Default.AddCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Question to Paper")
                        }

                        HorizontalDivider()
                        val paperMarksSum = questions.sumOf { it.marks }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Paper Questions (${questions.size}) • Sum: $paperMarksSum m", style = MaterialTheme.typography.labelLarge, color = RoyalBlue)
                            if (questions.isNotEmpty()) {
                                TextButton(onClick = { questions = emptyList() }) {
                                    Text("Clear All", color = CrimsonAlert)
                                }
                            }
                        }

                        questions.forEachIndexed { idx, q ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SlateBackground,
                                border = BorderStroke(1.dp, BorderSubtle),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Q${idx + 1} [${q.type} • ${q.marks}m]", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark, fontWeight = FontWeight.Bold)
                                        Text(q.prompt, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                                        if (q.options.isNotEmpty()) {
                                            Text("Options: ${q.options.joinToString(" | ")}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        Text("Ans: ${q.correctAnswer}", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                    }
                                    IconButton(onClick = { questions = questions.filterNot { it.qid == q.qid } }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove Question", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }

                    // TAB 2: TARGETING (BY ID / GROUP / CLASS / NAME) & PROCTORING SETTINGS
                    2 -> {
                        Text("Publish Exam To:", style = MaterialTheme.typography.titleSmall, color = RoyalBlue)
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf(
                                "ALL" to "All Students",
                                "CLASS" to "By Class",
                                "BATCH" to "By Group/Batch",
                                "STUDENT_IDS" to "By Student ID",
                                "STUDENT_NAMES" to "By Student Name",
                            ).forEach { (code, label) ->
                                FilterChip(
                                    selected = targetMode == code,
                                    onClick = { targetMode = code },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("target_mode_$code"),
                                )
                            }
                        }

                        when (targetMode) {
                            "CLASS" -> {
                                if (uniqueClasses.isNotEmpty()) {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        uniqueClasses.forEach { cls ->
                                            FilterChip(selected = classLevel == cls, onClick = { classLevel = cls }, label = { Text(cls) })
                                        }
                                    }
                                }
                                OutlinedTextField(value = classLevel, onValueChange = { classLevel = it }, label = { Text("Target Class") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                            "BATCH" -> {
                                if (uniqueBatches.isNotEmpty()) {
                                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        uniqueBatches.forEach { b ->
                                            FilterChip(selected = batchName == b, onClick = { batchName = b }, label = { Text(b) })
                                        }
                                    }
                                }
                                OutlinedTextField(value = batchName, onValueChange = { batchName = it }, label = { Text("Target Group / Batch") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            }
                            "STUDENT_IDS" -> {
                                Text("Select Student IDs (Tap to toggle):", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                students.forEach { st ->
                                    val checked = selectedStudentIds.contains(st.studentCode)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (checked) RoyalBlueContainer else SlateBackground)
                                            .clickable {
                                                if (checked) selectedStudentIds.remove(st.studentCode) else selectedStudentIds.add(st.studentCode)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = checked, onCheckedChange = {
                                            if (it) selectedStudentIds.add(st.studentCode) else selectedStudentIds.remove(st.studentCode)
                                        })
                                        Column {
                                            Text(st.studentCode, style = MaterialTheme.typography.labelLarge, fontFamily = JetBrainsMonoFontFamily, color = RoyalBlueDeep)
                                            Text("${st.fullName} • ${st.classLevel} (${st.batchName})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = customIdsInput,
                                    onValueChange = { customIdsInput = it },
                                    label = { Text("Or enter extra Student IDs (comma separated)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            "STUDENT_NAMES" -> {
                                Text("Select Students by Name (Tap to toggle):", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                students.forEach { st ->
                                    val checked = selectedStudentNames.contains(st.fullName)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (checked) SunriseOrangeLight else SlateBackground)
                                            .clickable {
                                                if (checked) selectedStudentNames.remove(st.fullName) else selectedStudentNames.add(st.fullName)
                                            }
                                            .padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Checkbox(checked = checked, onCheckedChange = {
                                            if (it) selectedStudentNames.add(st.fullName) else selectedStudentNames.remove(st.fullName)
                                        })
                                        Column {
                                            Text(st.fullName, style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                                            Text("${st.studentCode} • ${st.classLevel} (${st.batchName})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = customNamesInput,
                                    onValueChange = { customNamesInput = it },
                                    label = { Text("Or enter extra Student Names (comma separated)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            else -> {
                                Surface(shape = RoundedCornerShape(12.dp), color = RoyalBlueContainer, modifier = Modifier.fillMaxWidth()) {
                                    Text(
                                        "This exam will be published to all active Sunsshine Academy students immediately.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = RoyalBlueDeep,
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }
                        }

                        HorizontalDivider()
                        // Proctoring Enforcement Switch
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (proctoringEnabled) CrimsonSoft.copy(alpha = 0.6f) else SlateBackground,
                            border = BorderStroke(1.dp, if (proctoringEnabled) CrimsonAlert else BorderSubtle),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(Icons.Default.Videocam, contentDescription = null, tint = if (proctoringEnabled) CrimsonAlert else InkSecondary)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Camera Recording & App-Switch Guard", style = MaterialTheme.typography.labelLarge, color = InkPrimary)
                                    Text(
                                        "Records front camera continuously when student opens exam & alerts CEO/Teacher instantly if student switches apps.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                    )
                                }
                                Switch(checked = proctoringEnabled, onCheckedChange = { proctoringEnabled = it })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            SunriseGradientButton(
                text = "Publish 80-Mark Exam",
                enabled = valid80 && title.trim().length >= 2 && !aiGenerating,
                onClick = {
                    val finalIds = (selectedStudentIds.toList() + customIdsInput.split(",").map { it.trim() })
                        .filter { it.isNotBlank() }
                        .distinct()
                    val finalNames = (selectedStudentNames.toList() + customNamesInput.split(",").map { it.trim() })
                        .filter { it.isNotBlank() }
                        .distinct()
                    onCreateExam(
                        title.trim(),
                        subject.trim(),
                        classLevel.trim(),
                        batchName.trim(),
                        examDate.trim(),
                        (durationText.toLongOrNull() ?: 90L).coerceIn(15L, 300L),
                        objectiveMarks,
                        saqMarks,
                        laqMarks,
                        pdfUrl.trim().takeIf { it.isNotEmpty() },
                        questions,
                        targetMode,
                        finalIds,
                        finalNames,
                        proctoringEnabled,
                    )
                },
                testTagName = "confirm_create_exam_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

/**
 * Student Online 80-Mark Examination Interface with:
 * - Runtime CAMERA permission & transparent Proctoring Consent Gate
 * - Continuous Front-Camera Video Recording via CameraProctorPipBox
 * - Instant App-Switch & Window-Focus Loss Detection reporting straight to CEO & Teacher
 */
@Composable
fun OnlineExamTakerDialog(
    exam: ExamRecord,
    student: StudentRecord,
    onProctorEvent: (
        alertType: String,
        severity: String,
        details: String,
        switchCount: Long,
        recordingFileRef: String?,
    ) -> Unit,
    onProctorVideoRecorded: (videoFile: File, switchCount: Long) -> Unit = { _, _ -> },
    onDismiss: () -> Unit,
    onSubmit: (Map<String, String>) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val windowInfo = LocalWindowInfo.current

    var cameraGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    var proctorGateAccepted by remember { mutableStateOf(!exam.proctoringEnabled || cameraGranted) }
    var appSwitchCount by remember(exam.id) { mutableLongStateOf(0L) }
    var lastSwitchWarning by remember(exam.id) { mutableStateOf<String?>(null) }
    var currentRecordingRef by remember(exam.id) { mutableStateOf<String?>(null) }
    var lastAlertTimestamp by remember(exam.id) { mutableLongStateOf(0L) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        cameraGranted = granted
        proctorGateAccepted = true
        if (!granted) {
            onProctorEvent(
                "CAMERA_DENIED",
                "CRITICAL",
                "${student.fullName} (${student.studentCode}) denied proctoring camera access while opening ${exam.title}.",
                appSwitchCount,
                null,
            )
        }
    }

    // Helper to avoid double-firing both ON_PAUSE and window-focus loss within 1.5s
    fun triggerAppSwitchAlert(sourceLabel: String) {
        if (!exam.proctoringEnabled || !proctorGateAccepted) return
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastAlertTimestamp < 1500L) return
        lastAlertTimestamp = nowMs
        appSwitchCount += 1L
        val timeLabel = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val msg = "URGENT: ${student.fullName} (${student.studentCode}) $sourceLabel during '${exam.title}' at $timeLabel (Violation #$appSwitchCount)."
        lastSwitchWarning = "App switch detected (#$appSwitchCount)! CEO & Teacher have been alerted instantly."
        onProctorEvent(
            "APP_SWITCH",
            "CRITICAL",
            msg,
            appSwitchCount,
            currentRecordingRef,
        )
    }

    // 1. Detect App Switch / Home / Recents via Android Lifecycle Observer
    DisposableEffect(lifecycleOwner, exam.id, proctorGateAccepted) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                triggerAppSwitchAlert("switched apps or minimized the exam window")
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // 2. Detect Split-Screen / Notification Shade / Overlay Window Focus Loss
    var wasFocused by remember { mutableStateOf(true) }
    LaunchedEffect(windowInfo.isWindowFocused, proctorGateAccepted) {
        if (proctorGateAccepted && wasFocused && !windowInfo.isWindowFocused) {
            triggerAppSwitchAlert("lost exam screen focus (notification shade / split-screen)")
        }
        wasFocused = windowInfo.isWindowFocused
    }

    // Pre-Exam Proctoring Consent & Camera Gate
    if (exam.proctoringEnabled && !proctorGateAccepted) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = CrimsonAlert)
                    Text("Live Exam Proctoring Required", style = MaterialTheme.typography.titleLarge)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "You are opening '${exam.title}' (80 Marks) as ${student.fullName} (${student.studentCode}).",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Surface(shape = RoundedCornerShape(14.dp), color = CrimsonSoft, border = BorderStroke(1.dp, CrimsonAlert)) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("• Front camera records continuously while the paper is open and uploads the video securely to Cloud for CEO ${AcademyConstants.FOUNDER_NAME}'s verification.", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                            Text("• Switching apps, minimizing, or opening split-screen immediately sends a CRITICAL alert to CEO ${AcademyConstants.FOUNDER_NAME} and your Teacher.", style = MaterialTheme.typography.bodySmall, color = CrimsonAlert, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            confirmButton = {
                SunriseGradientButton(
                    text = "Allow Camera & Start Exam",
                    icon = Icons.Default.Videocam,
                    onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    testTagName = "allow_proctor_camera_button",
                )
            },
            dismissButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(
                        onClick = {
                            proctorGateAccepted = true
                            onProctorEvent(
                                "CAMERA_DENIED",
                                "WARNING",
                                "${student.fullName} (${student.studentCode}) started '${exam.title}' without enabling camera.",
                                0L,
                                null,
                            )
                        }
                    ) { Text("Proceed Without Camera (Notifies CEO)") }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
            },
        )
        return
    }

    var secondsLeft by remember(exam.id) { mutableIntStateOf((exam.durationMinutes * 60L).toInt().coerceAtLeast(300)) }
    val responses = remember(exam.id) { mutableStateMapOf<String, String>() }

    LaunchedEffect(exam.id, proctorGateAccepted) {
        if (!proctorGateAccepted) return@LaunchedEffect
        while (secondsLeft > 0) {
            delay(1000L)
            secondsLeft -= 1
        }
        onSubmit(responses.toMap())
    }

    val mins = secondsLeft / 60
    val secs = secondsLeft % 60
    val timerText = "%02d:%02d".format(mins, secs)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(exam.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                    Text("${student.fullName} (${student.studentCode})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (secondsLeft < 300) CrimsonSoft else RoyalBlueContainer,
                        ) {
                            Text(
                                text = "⏱ $timerText",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = if (secondsLeft < 300) CrimsonAlert else RoyalBlueDeep,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                        if (appSwitchCount > 0L) {
                            StatusPill("Switches: $appSwitchCount", CrimsonAlert, PureWhite)
                        }
                    }
                }
                if (exam.proctoringEnabled) {
                    Spacer(Modifier.width(8.dp))
                    CameraProctorPipBox(
                        examCode = exam.examCode,
                        studentCode = student.studentCode,
                        cameraPermissionGranted = cameraGranted,
                        onRecordingStarted = { fileName ->
                            currentRecordingRef = fileName
                            onProctorEvent(
                                "RECORDING_STARTED",
                                "INFO",
                                "Front camera proctoring recording started for ${student.fullName} (${student.studentCode}) on '${exam.title}'.",
                                appSwitchCount,
                                fileName,
                            )
                        },
                        onRecordingSaved = { fileName ->
                            onProctorEvent(
                                "RECORDING_SAVED",
                                "INFO",
                                "Camera recording saved ($fileName) & uploading to Cloud for CEO verification.",
                                appSwitchCount,
                                fileName,
                            )
                        },
                        onRecordingFileSaved = { videoFile ->
                            onProctorVideoRecorded(videoFile, appSwitchCount)
                        },
                        onCameraError = { err ->
                            onProctorEvent(
                                "CAMERA_INTERRUPTED",
                                "WARNING",
                                "Camera interruption for ${student.fullName} (${student.studentCode}): $err",
                                appSwitchCount,
                                currentRecordingRef,
                            )
                        },
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (!lastSwitchWarning.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = CrimsonSoft,
                        border = BorderStroke(1.5.dp, CrimsonAlert),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(Icons.Default.GppBad, contentDescription = null, tint = CrimsonAlert)
                            Text(
                                text = lastSwitchWarning!!,
                                style = MaterialTheme.typography.labelMedium,
                                color = CrimsonAlert,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Text(
                    "Structure: Objective ${exam.mcqMarks} • SAQ ${exam.saqMarks} • LAQ ${exam.laqMarks} = 80 Marks",
                    style = MaterialTheme.typography.labelSmall,
                    color = SunriseOrangeDark,
                )

                exam.questions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SlateBackground,
                        border = BorderStroke(1.dp, BorderSubtle),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                StatusPill(q.type.replace("_", " "), RoyalBlueContainer, RoyalBlue)
                                Text("${q.marks} Marks", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark, fontWeight = FontWeight.Bold)
                            }
                            Text("Q${idx + 1}. ${q.prompt}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)

                            if (q.options.isNotEmpty()) {
                                q.options.forEach { opt ->
                                    val selected = responses[q.qid] == opt
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) RoyalBlueContainer else PureWhite)
                                            .clickable { responses[q.qid] = opt }
                                            .padding(horizontal = 10.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(selected = selected, onClick = { responses[q.qid] = opt })
                                        Spacer(Modifier.width(6.dp))
                                        Text(opt, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else {
                                OutlinedTextField(
                                    value = responses[q.qid].orEmpty(),
                                    onValueChange = { responses[q.qid] = it },
                                    label = { Text("Write your ${q.type} answer") },
                                    minLines = if (q.type in setOf("LAQ", "CASE_BASED")) 4 else 2,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            SunriseGradientButton(
                text = "Submit 80-Mark Exam",
                icon = Icons.Default.CheckCircle,
                onClick = { onSubmit(responses.toMap()) },
                testTagName = "submit_online_exam_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Exit") }
        },
    )
}

@Composable
fun SubmissionEvaluationDialog(
    submission: ExamSubmissionRecord,
    onDismiss: () -> Unit,
    onSaveEvaluation: (saqScore: Long, laqScore: Long, feedback: String, publish: Boolean) -> Unit,
) {
    var saqText by remember { mutableStateOf(submission.saqScore.toString()) }
    var laqText by remember { mutableStateOf(submission.laqScore.toString()) }
    var feedback by remember { mutableStateOf(submission.teacherFeedback.orEmpty()) }

    val saq = (saqText.toLongOrNull() ?: 0L).coerceIn(0L, 40L)
    val laq = (laqText.toLongOrNull() ?: 0L).coerceIn(0L, 50L)
    val total = (submission.mcqScore + saq + laq).coerceIn(0L, 80L)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Evaluate Submission", style = MaterialTheme.typography.titleLarge)
                Text("${submission.studentName} • ${submission.examTitle}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(shape = RoundedCornerShape(12.dp), color = EmeraldSoft, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Auto-Graded MCQ: ${submission.mcqScore}  •  Computed Total: $total / 80",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldSuccess,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                submission.answers.forEachIndexed { idx, ans ->
                    Surface(shape = RoundedCornerShape(10.dp), color = SlateBackground, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text("Q${idx + 1} (${ans.type} • ${ans.maxMarks}m): ${ans.prompt}", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                            Text("Answer: ${ans.response}", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = saqText,
                        onValueChange = { saqText = it.filter(Char::isDigit) },
                        label = { Text("SAQ Marks") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = laqText,
                        onValueChange = { laqText = it.filter(Char::isDigit) },
                        label = { Text("LAQ Marks") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }

                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Teacher Feedback & Improvement Tips") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            SunriseGradientButton(
                text = "Publish Result ($total/80)",
                onClick = { onSaveEvaluation(saq, laq, feedback.ifBlank { "Evaluated and verified." }, true) },
                testTagName = "publish_evaluation_button",
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
