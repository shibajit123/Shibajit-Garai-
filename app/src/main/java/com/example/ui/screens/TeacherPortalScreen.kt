package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.AcademyViewModel

@Composable
fun TeacherPortalScreen(
    data: AcademyWorkspaceData,
    selectedTeacherId: String?,
    viewModel: AcademyViewModel,
    aiStreamingDoubtId: String?,
    aiStreamingText: String,
    aiError: String?,
    isCeoMode: Boolean = false,
) {
    val activeTeacher = remember(data.teachers, selectedTeacherId) {
        data.teachers.firstOrNull { it.id == selectedTeacherId } ?: data.teachers.firstOrNull()
    }
    val aiGeneratingPaper by viewModel.aiGeneratingPaper.collectAsStateWithLifecycle()
    val examAiError by viewModel.examAiError.collectAsStateWithLifecycle()
    val studentPublicProfiles by viewModel.studentPublicProfiles.collectAsStateWithLifecycle()
    val pdfNotes by viewModel.pdfNotes.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val dpByPeerId = remember(studentPublicProfiles) {
        studentPublicProfiles.associate { it.peerId to it.dpBase64 }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val unackedCount = remember(data.proctorAlerts) {
        data.proctorAlerts.count { !it.acknowledged && it.severity != "INFO" }
    }
    val tabs = listOf(
        "Classes & Attendance",
        if (unackedCount > 0) "Exam Portal ($unackedCount!)" else "Exam Portal",
        "Doubt Box (AI+CEO)",
        "Materials & Notices",
    )

    var showCreateExam by remember { mutableStateOf(false) }
    var showAddMaterial by remember { mutableStateOf(false) }
    var showPublishNotice by remember { mutableStateOf(false) }
    var evaluatingSub by remember { mutableStateOf<ExamSubmissionRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Instant Live App-Switch / Camera Proctoring Alert Banner for Teacher
        UrgentProctorAlertBanner(
            alerts = data.proctorAlerts,
            actorName = activeTeacher?.fullName ?: "Teacher",
            onAcknowledge = { alertId ->
                viewModel.acknowledgeProctorAlert(alertId, activeTeacher?.fullName ?: "Teacher")
            },
            onViewAll = { selectedTab = 1 },
        )
        // Teacher Switcher Strip (CEO preview only)
        if (isCeoMode && data.teachers.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                data.teachers.forEach { t ->
                    FilterChip(
                        selected = t.id == activeTeacher?.id,
                        onClick = { viewModel.selectTeacher(t.id) },
                        label = { Text("${t.fullName} (${t.teacherCode})") },
                    )
                }
            }
        }

        // Section Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tabs.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("teacher_tab_$idx"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Teacher Profile Header Card
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = RoyalBlueDeep,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.background(RoyalBlueCardGradient).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text("FACULTY PORTAL", style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                        Text(activeTeacher?.fullName ?: "Sunsshine Faculty", style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                        Text(activeTeacher?.specialization ?: "Smart Education Mentor", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.85f))
                        if (activeTeacher != null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                StatusPill(if (activeTeacher.canCreateExams) "✓ Create Exams" else "✗ Exams Locked", PureWhite.copy(alpha = 0.2f), PureWhite)
                                StatusPill(if (activeTeacher.canGradeExams) "✓ Grade Papers" else "✗ Grading Locked", PureWhite.copy(alpha = 0.2f), PureWhite)
                                StatusPill(if (activeTeacher.canPublishNotices) "✓ Notices" else "✗ Notices Locked", PureWhite.copy(alpha = 0.2f), PureWhite)
                            }
                        }
                    }
                }
            }

            when (selectedTab) {
                // TAB 0: ASSIGNED STUDENTS & ATTENDANCE
                0 -> {
                    item { SectionHeading(eyebrow = "Daily Roll Call", title = "Assigned Students & Attendance") }
                    items(data.students.size) { idx ->
                        val student = data.students[idx]
                        val liveDp = dpByPeerId[AcademyRepository.peerIdForStudentCode(student.studentCode)] ?: student.dpBase64
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StudentAvatarView(
                                    dpBase64 = liveDp,
                                    name = student.fullName,
                                    size = 44.dp,
                                    borderColor = RoyalBlue,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(student.fullName, style = MaterialTheme.typography.titleMedium)
                                    Text("${student.studentCode} • ${student.batchName} • Attendance ${student.attendancePercent}%", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                if (student.demoData) DemoDataBadge()
                            }
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = { viewModel.markAttendance(student, "PRESENT", activeTeacher?.fullName ?: "Faculty") },
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldSuccess),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("Present") }
                                OutlinedButton(
                                    onClick = { viewModel.markAttendance(student, "LATE", activeTeacher?.fullName ?: "Faculty") },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("Late") }
                                OutlinedButton(
                                    onClick = { viewModel.markAttendance(student, "ABSENT", activeTeacher?.fullName ?: "Faculty") },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CrimsonAlert),
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                ) { Text("Absent") }
                            }
                        }
                    }

                    if (data.attendance.isNotEmpty()) {
                        item { SectionHeading(eyebrow = "Attendance History", title = "Recent Roll Call Logs (${data.attendance.size})") }
                        items(data.attendance.take(12).size) { idx ->
                            val att = data.attendance[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${att.studentName} • ${att.dateLabel}", style = MaterialTheme.typography.titleSmall)
                                        Text("${att.batchName} • ${att.status} • By ${att.markedBy}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteAttendance(att.id, att.studentName) },
                                        modifier = Modifier.size(48.dp).testTag("teacher_delete_att_${att.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete attendance entry", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 1: SMART EXAM PORTAL (AI + MANUAL BUILDER, TARGETING, LIVE PROCTORING & GRADING)
                1 -> {
                    item {
                        SunriseGradientButton(
                            text = if (activeTeacher?.canCreateExams != false) {
                                "Create Exam (AI Assistant / Manual) & Publish"
                            } else {
                                "Exam Creation Restricted by CEO"
                            },
                            icon = Icons.Default.AutoAwesome,
                            enabled = activeTeacher?.canCreateExams != false,
                            onClick = { showCreateExam = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "teacher_create_exam_btn",
                        )
                    }

                    item {
                        ProctorAlertsFeedSection(
                            alerts = data.proctorAlerts,
                            actorName = activeTeacher?.fullName ?: "Teacher",
                            onAcknowledge = { alertId ->
                                viewModel.acknowledgeProctorAlert(alertId, activeTeacher?.fullName ?: "Teacher")
                            },
                            onDeleteAlert = { alertId -> viewModel.deleteProctorAlert(alertId) },
                        )
                    }

                    item { SectionHeading(eyebrow = "Published Papers", title = "Active 80-Mark Exams (${data.exams.size})") }
                    items(data.exams.size) { idx ->
                        val exam = data.exams[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(exam.title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        if (exam.proctoringEnabled) "CAM PROCTORED" else "80 MARKS",
                                        if (exam.proctoringEnabled) CrimsonSoft else EmeraldSoft,
                                        if (exam.proctoringEnabled) CrimsonAlert else EmeraldSuccess,
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteExam(exam.id, exam.title) },
                                        modifier = Modifier.size(48.dp).testTag("teacher_delete_exam_${exam.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete exam", tint = CrimsonAlert)
                                    }
                                }
                            }
                            Text("${exam.examCode} • ${exam.subject} • ${exam.examDate} (${exam.durationMinutes}m)", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            Text("Published To: ${exam.targetSummary()}", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                            Text("Objective ${exam.mcqMarks} • SAQ ${exam.saqMarks} • LAQ ${exam.laqMarks} • ${exam.questions.size} questions", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                        }
                    }

                    item { SectionHeading(eyebrow = "Evaluation Queue", title = "Student Answers (${data.submissions.size})") }
                    items(data.submissions.size) { idx ->
                        val sub = data.submissions[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sub.studentName} (${sub.studentCode})", style = MaterialTheme.typography.titleMedium)
                                    Text(sub.examTitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Text("Score: ${sub.totalScore}/80 (MCQ ${sub.mcqScore} • SAQ ${sub.saqScore} • LAQ ${sub.laqScore})", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(sub.status, RoyalBlueContainer, RoyalBlue)
                                    IconButton(
                                        onClick = { viewModel.deleteSubmission(sub.id, sub.studentName) },
                                        modifier = Modifier.size(48.dp).testTag("teacher_delete_sub_${sub.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete submission", tint = CrimsonAlert)
                                    }
                                }
                            }
                            if (sub.status != "PUBLISHED" && activeTeacher?.canGradeExams != false) {
                                Spacer(Modifier.height(8.dp))
                                SunriseGradientButton(
                                    text = "Grade SAQ/LAQ & Publish Feedback",
                                    onClick = { evaluatingSub = sub },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // TAB 2: TEACHER DOUBT CLEARING BOX (AI + CEO ANSWERS)
                2 -> {
                    item {
                        DoubtClearingBoxSection(
                            doubts = data.doubts,
                            askerName = "${activeTeacher?.fullName ?: "Teacher"} (${activeTeacher?.teacherCode ?: "TCH"})",
                            askerRole = "TEACHER",
                            isCeoMode = false,
                            aiStreamingDoubtId = aiStreamingDoubtId,
                            aiStreamingText = aiStreamingText,
                            aiError = aiError,
                            onClearAiError = { viewModel.clearAiError() },
                            onPostDoubt = { subject, question, askAi ->
                                viewModel.postDoubt(
                                    askedByName = "${activeTeacher?.fullName ?: "Teacher"} (${activeTeacher?.teacherCode ?: "TCH"})",
                                    askedByRole = "TEACHER",
                                    subject = subject,
                                    question = question,
                                    requestInstantAi = askAi,
                                )
                            },
                            onAskAiForDoubt = { doubt ->
                                viewModel.generateAiAnswerForDoubt(
                                    doubtId = doubt.id,
                                    subject = doubt.subject,
                                    askedByRole = doubt.askedByRole,
                                    question = doubt.question,
                                    hasCeoAnswer = !doubt.ceoAnswer.isNullOrBlank(),
                                )
                            },
                            onSubmitCeoAnswer = { _, _ -> },
                            onDeleteDoubt = { doubt -> viewModel.deleteDoubt(doubt.id) },
                        )
                    }
                }

                // TAB 3: STUDY MATERIALS, HOMEWORK & ANNOUNCEMENTS
                3 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SunriseGradientButton(
                                text = "Upload Note / HW",
                                enabled = activeTeacher?.canUploadMaterials != false,
                                onClick = { showAddMaterial = true },
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedButton(
                                onClick = { showPublishNotice = true },
                                enabled = activeTeacher?.canPublishNotices != false,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Text(if (activeTeacher?.canPublishNotices != false) "Send Notice" else "Notice Locked")
                            }
                        }
                    }

                    // Cloud Shared PDF Study Notes (Teachers can share real PDFs for all students to download)
                    item {
                        SharedPdfNotesSection(
                            pdfNotes = pdfNotes,
                            canUpload = activeTeacher?.canUploadMaterials != false,
                            canDeleteAll = isCeoMode,
                            currentUserUid = viewModel.signedInUserId,
                            uploaderDisplayName = activeTeacher?.fullName ?: "Sunsshine Faculty",
                            isBusy = isBusy,
                            onUploadPdfNote = { title, subj, cls, batch, fileName, bytes, summary, onDone ->
                                viewModel.uploadPdfNote(
                                    title = title,
                                    subject = subj,
                                    classLevel = cls,
                                    batchName = batch,
                                    fileName = fileName,
                                    pdfBytes = bytes,
                                    summary = summary,
                                    uploadedBy = activeTeacher?.fullName ?: "Sunsshine Faculty",
                                    onUploaded = onDone,
                                )
                            },
                            onFetchPdfBytes = { note, onProg -> viewModel.fetchPdfNoteBytes(note, onProg) },
                            onDeletePdfNote = viewModel::deletePdfNote,
                            onShowMessage = viewModel::showStatusMessage,
                        )
                    }

                    item { SectionHeading(eyebrow = "Resources", title = "Uploaded Notes & Homework (${data.materials.size})") }
                    items(data.materials.size) { idx ->
                        val mat = data.materials[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                StatusPill(mat.materialType.replace("_", " "), SunriseOrangeLight, SunriseOrangeDark)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(mat.batchName, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                    IconButton(
                                        onClick = { viewModel.deleteMaterial(mat.id, mat.title) },
                                        modifier = Modifier.size(48.dp).testTag("teacher_delete_mat_${mat.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete material", tint = CrimsonAlert)
                                    }
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(mat.title, style = MaterialTheme.typography.titleMedium)
                            Text("${mat.subject} • ${mat.urlOrRef}", style = MaterialTheme.typography.bodySmall, color = RoyalBlue)
                            if (!mat.summary.isNullOrBlank()) {
                                Text(mat.summary, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    }

                    item { SectionHeading(eyebrow = "Notice Board", title = "Published Announcements (${data.announcements.size})") }
                    items(data.announcements.size) { idx ->
                        val ann = data.announcements[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ann.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${ann.category.replace("_", " ")} • ${ann.targetAudience}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteAnnouncement(ann.id, ann.title) },
                                    modifier = Modifier.size(48.dp).testTag("teacher_delete_ann_${ann.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete announcement", tint = CrimsonAlert)
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(ann.body, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        }
                    }
                }
            }
        }
    }

    if (showCreateExam) {
        Exam80BuilderDialog(
            createdBy = activeTeacher?.fullName ?: "Faculty",
            students = data.students,
            aiGenerating = aiGeneratingPaper,
            aiError = examAiError,
            onClearAiError = viewModel::clearExamAiError,
            onGenerateWithAi = { subj, topic, cls, board, diff, mcq, tf, saq, laq, extra, onGen ->
                viewModel.generateAiQuestionPaper(subj, topic, cls, board, diff, mcq, tf, saq, laq, extra, onGen)
            },
            onDismiss = { showCreateExam = false },
            onCreateExam = { title, subj, cls, batch, date, dur, mcq, saq, laq, pdf, qs, targetMode, targetIds, targetNames, proctorOn ->
                viewModel.createExam(
                    title = title,
                    subject = subj,
                    classLevel = cls,
                    batchName = batch,
                    examDate = date,
                    durationMinutes = dur,
                    mcqMarks = mcq,
                    saqMarks = saq,
                    laqMarks = laq,
                    pdfQuestionUrl = pdf,
                    questions = qs,
                    createdBy = activeTeacher?.fullName ?: "Faculty",
                    targetMode = targetMode,
                    targetStudentIds = targetIds,
                    targetStudentNames = targetNames,
                    proctoringEnabled = proctorOn,
                )
                showCreateExam = false
            },
        )
    }

    evaluatingSub?.let { sub ->
        SubmissionEvaluationDialog(
            submission = sub,
            onDismiss = { evaluatingSub = null },
            onSaveEvaluation = { saq, laq, fb, pub ->
                viewModel.evaluateSubmission(sub, saq, laq, fb, pub)
                evaluatingSub = null
            },
        )
    }

    if (showAddMaterial) {
        AddMaterialDialog(
            uploadedBy = activeTeacher?.fullName ?: "Faculty",
            onDismiss = { showAddMaterial = false },
            onAdd = { title, type, subj, batch, url, summary, due ->
                viewModel.addStudyMaterial(title, type, subj, batch, url, summary, activeTeacher?.fullName ?: "Faculty", due)
                showAddMaterial = false
            },
        )
    }

    if (showPublishNotice) {
        PublishAnnouncementDialog(
            publishedBy = activeTeacher?.fullName ?: "Faculty",
            onDismiss = { showPublishNotice = false },
            onPublish = { title, body, cat, aud, pinned ->
                viewModel.publishAnnouncement(title, body, cat, aud, activeTeacher?.fullName ?: "Faculty", pinned)
                showPublishNotice = false
            },
        )
    }
}
