package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.AcademyViewModel

@Composable
fun CeoAdminPortalScreen(
    data: AcademyWorkspaceData,
    viewModel: AcademyViewModel,
    aiStreamingDoubtId: String?,
    aiStreamingText: String,
    aiError: String?,
) {
    val context = LocalContext.current
    val aiGeneratingPaper by viewModel.aiGeneratingPaper.collectAsStateWithLifecycle()
    val examAiError by viewModel.examAiError.collectAsStateWithLifecycle()
    val giftCoupons by viewModel.giftCoupons.collectAsStateWithLifecycle()
    val studentPublicProfiles by viewModel.studentPublicProfiles.collectAsStateWithLifecycle()
    val showcasePosts by viewModel.academyShowcasePosts.collectAsStateWithLifecycle()
    val pdfNotes by viewModel.pdfNotes.collectAsStateWithLifecycle()
    val proctorRecordings by viewModel.proctorRecordings.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val dpByPeerId = remember(studentPublicProfiles) {
        studentPublicProfiles.associate { it.peerId to it.dpBase64 }
    }

    var selectedSection by remember { mutableIntStateOf(0) }
    val unackedAlertsCount = remember(data.proctorAlerts) {
        data.proctorAlerts.count { !it.acknowledged && it.severity != "INFO" }
    }
    val pendingVideosCount = remember(proctorRecordings) {
        proctorRecordings.count { it.verificationStatus == "PENDING_REVIEW" }
    }
    val examBadgeCount = unackedAlertsCount + pendingVideosCount
    val sections = listOf(
        "Overview",
        "People & Courses",
        if (examBadgeCount > 0) "Exam Portal ($examBadgeCount!)" else "Exam Portal",
        "Doubt Box (AI+CEO)",
        if (pdfNotes.isNotEmpty()) "Ops & PDFs (${pdfNotes.size})" else "Ops & PDFs",
        if (showcasePosts.isNotEmpty()) "Front Page Gallery (${showcasePosts.size})" else "Front Page Gallery",
    )

    // Modal Triggers
    var showAddStudent by remember { mutableStateOf(false) }
    var showAddTeacher by remember { mutableStateOf(false) }
    var showAddCourse by remember { mutableStateOf(false) }
    var showCreateExam by remember { mutableStateOf(false) }
    var showIssueCert by remember { mutableStateOf(false) }
    var showAwardPoints by remember { mutableStateOf(false) }
    var showCreateGiftCoupon by remember { mutableStateOf(false) }
    var showPublishNotice by remember { mutableStateOf(false) }
    var showAddMaterial by remember { mutableStateOf(false) }
    var showCreateInvoice by remember { mutableStateOf(false) }
    var evaluatingSub by remember { mutableStateOf<ExamSubmissionRecord?>(null) }
    var payingFee by remember { mutableStateOf<FeeRecord?>(null) }
    var previewDpStudent by remember { mutableStateOf<Pair<StudentRecord, String?>?>(null) }

    val totalStudents = data.students.size
    val activeStudents = data.students.count { it.active }
    val collectedFees = data.fees.filter { it.status == "PAID" }.sumOf { it.amount }
    val pendingFees = data.fees.filter { it.status == "PENDING" }.sumOf { it.amount }
    val avgAttendance = if (data.students.isNotEmpty()) data.students.map { it.attendancePercent }.average().toInt() else 100

    Column(modifier = Modifier.fillMaxSize()) {
        // Instant Live App-Switch / Camera Proctoring Alert Banner for CEO Shibajit Garai
        UrgentProctorAlertBanner(
            alerts = data.proctorAlerts,
            actorName = "${AcademyConstants.FOUNDER_NAME} (CEO)",
            onAcknowledge = { alertId ->
                viewModel.acknowledgeProctorAlert(alertId, "${AcademyConstants.FOUNDER_NAME} (CEO)")
            },
            onViewAll = { selectedSection = 2 },
        )
        // Horizontal Section Switcher
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            sections.forEachIndexed { idx, label ->
                FilterChip(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    label = { Text(label) },
                    modifier = Modifier.testTag("ceo_tab_$idx"),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedSection) {
                // TAB 0: OVERVIEW & ANALYTICS
                0 -> {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = RoyalBlueDeep,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.background(SunsshineHeroGradient).padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text("CEO / DIRECTOR COMMAND CENTER", style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                                Text("Welcome, ${AcademyConstants.FOUNDER_NAME}", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                                Text(
                                    "${AcademyConstants.ACADEMY_NAME} • ${AcademyConstants.ACADEMY_TAGLINE}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite.copy(alpha = 0.9f),
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = { viewModel.reseedDemoData() },
                                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = PureWhite.copy(alpha = 0.22f), contentColor = PureWhite),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync Demo Data")
                                    }
                                    FilledTonalButton(
                                        onClick = {
                                            sharePlainText(
                                                context,
                                                "Sunsshine Academy Executive Report",
                                                "SUNSSHINE ACADEMY — CEO Report (${AcademyConstants.FOUNDER_NAME})\n" +
                                                    "Students: $totalStudents (Active: $activeStudents)\n" +
                                                    "Teachers: ${data.teachers.size} • Courses: ${data.courses.size}\n" +
                                                    "Fees Collected: ₹$collectedFees • Pending: ₹$pendingFees\n" +
                                                    "Exams (80-Mark): ${data.exams.size} • Submissions: ${data.submissions.size}\n" +
                                                    "Doubts Logged: ${data.doubts.size} • Avg Attendance: $avgAttendance%"
                                            )
                                        },
                                        colors = ButtonDefaults.filledTonalButtonColors(containerColor = GoldenYellow, contentColor = InkPrimary),
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Export Report")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        FounderProfileCard(allowPhotoUpdate = true)
                    }

                    // KPI Grid
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KpiMetricCard("Students", "$totalStudents", "$activeStudents active learners", Icons.Default.School, RoyalBlue, Modifier.weight(1f))
                                KpiMetricCard("Faculty", "${data.teachers.size}", "${data.courses.size} courses live", Icons.Default.Groups, SunriseOrange, Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                KpiMetricCard("Collected", "₹$collectedFees", "Pending ₹$pendingFees", Icons.Default.Payments, EmeraldSuccess, Modifier.weight(1f))
                                KpiMetricCard("Attendance", "$avgAttendance%", "${data.exams.size} exams • ${data.doubts.size} doubts", Icons.Default.Insights, VioletAccent, Modifier.weight(1f))
                            }
                        }
                    }

                    // Academic Performance Analytics Bar Chart
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeading(eyebrow = "Live Analytics", title = "Student Performance & Attendance")
                            Spacer(Modifier.height(10.dp))
                            val chartBars = data.students.take(5).map { s ->
                                val sub = data.submissions.firstOrNull { it.studentId == s.id && it.status == "PUBLISHED" }
                                val pct = if (sub != null) (sub.totalScore.toFloat() / 80f) * 100f else s.attendancePercent.toFloat()
                                s.fullName.substringBefore(" ") to pct
                            }.ifEmpty { listOf("Physics" to 92f, "Coding" to 88f, "English" to 94f) }
                            PerformanceBarChart(bars = chartBars)
                        }
                    }

                    // Quick Action Hub
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("CEO Quick Actions", style = MaterialTheme.typography.titleMedium, color = RoyalBlue)
                            Spacer(Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                SunriseGradientButton("+ Student", { showAddStudent = true }, Modifier.weight(1f), testTagName = "ceo_add_student_btn")
                                SunriseGradientButton("+ 80m Exam", { showCreateExam = true }, Modifier.weight(1f), testTagName = "ceo_create_exam_btn")
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { showCreateGiftCoupon = true },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_quick_create_gift_btn"),
                                ) {
                                    Text("+ Gift Coupon")
                                }
                                OutlinedButton(onClick = { showPublishNotice = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Text("Publish Notice")
                                }
                                OutlinedButton(onClick = { showIssueCert = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                    Text("Certificate")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { selectedSection = 2 },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_quick_exam_videos_btn"),
                                ) {
                                    Icon(Icons.Default.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(if (pendingVideosCount > 0) "Exam Videos ($pendingVideosCount)" else "Exam Videos")
                                }
                                OutlinedButton(
                                    onClick = { selectedSection = 4 },
                                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("ceo_quick_pdf_notes_btn"),
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Share PDF Notes")
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            SunriseGradientButton(
                                text = "Share Front Page Photos (Results / Festivals)",
                                icon = Icons.Default.AddPhotoAlternate,
                                onClick = { selectedSection = 5 },
                                modifier = Modifier.fillMaxWidth(),
                                testTagName = "ceo_quick_front_page_gallery_btn",
                            )
                        }
                    }

                    // Recent Audit Trail
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeading(eyebrow = "Security", title = "Admin Audit Logs (${data.auditLogs.size})")
                            Spacer(Modifier.height(8.dp))
                            if (data.auditLogs.isEmpty()) {
                                Text("Administrative actions will automatically log here.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            } else {
                                data.auditLogs.take(5).forEach { log ->
                                    Row(modifier = Modifier.padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill(log.actorRole, RoyalBlueContainer, RoyalBlue)
                                        Text("${log.action}: ${log.details}", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 1: PEOPLE & COURSES
                1 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SunriseGradientButton("+ Student", { showAddStudent = true }, Modifier.weight(1f))
                            SunriseGradientButton("+ Teacher", { showAddTeacher = true }, Modifier.weight(1f))
                            SunriseGradientButton("+ Course", { showAddCourse = true }, Modifier.weight(1f))
                        }
                    }

                    item { SectionHeading(eyebrow = "Directory & Student DPs", title = "Students (${data.students.size})") }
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
                                    size = 50.dp,
                                    borderColor = if (!liveDp.isNullOrBlank()) GoldenYellow else RoyalBlue,
                                    onClick = { previewDpStudent = student to liveDp },
                                    testTagName = "ceo_student_dp_${student.id}",
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text(student.fullName, style = MaterialTheme.typography.titleMedium)
                                        if (student.demoData) DemoDataBadge()
                                    }
                                    Text("${student.studentCode} • ${student.classLevel} (${student.board}) • ${student.batchName}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    if (!student.studentEmail.isNullOrBlank()) {
                                        Text("Gmail: ${student.studentEmail}", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                                    }
                                    Text(
                                        "Fee: ₹${student.monthlyFeeAmount}/mo • Wallet: ${student.walletPoints} pts • Att: ${student.attendancePercent}%" +
                                            if (!liveDp.isNullOrBlank()) " • DP Uploaded" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalBlue,
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            sharePlainText(
                                                context,
                                                "Sunsshine Academy Student Login ID — ${student.fullName}",
                                                "SUNSSHINE ACADEMY STUDENT PORTAL LOGIN\n" +
                                                    "Welcome ${student.fullName}!\n" +
                                                    "CEO-Provided Student ID: ${student.studentCode}\n" +
                                                    "Registered Name: ${student.fullName}\n" +
                                                    "Class & Batch: ${student.classLevel} (${student.board}) • ${student.batchName}\n\n" +
                                                    "How to Login:\n" +
                                                    "1. Open Sunsshine Academy app -> Tap Student Portal\n" +
                                                    "2. Choose 'CEO ID & Name' (or 'New Gmail')\n" +
                                                    "3. Enter Student ID: ${student.studentCode} and Name: ${student.fullName}\n" +
                                                    "4. Verify with Google to access exams, notes, ID card & rewards.\n" +
                                                    "— ${AcademyConstants.FOUNDER_NAME}, Founder & Director"
                                            )
                                        },
                                        modifier = Modifier.size(48.dp).testTag("share_student_id_${student.id}"),
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share CEO Student Login ID", tint = RoyalBlue)
                                    }
                                    IconButton(
                                        onClick = { viewModel.removeStudent(student.id, student.fullName) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_student_${student.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Remove student", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }

                    item { SectionHeading(eyebrow = "CEO Permission Control", title = "Faculty & Permissions (${data.teachers.size})") }
                    items(data.teachers.size) { idx ->
                        val t = data.teachers[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${t.fullName} (${t.teacherCode})", style = MaterialTheme.typography.titleMedium)
                                    Text(t.specialization, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (t.demoData) DemoDataBadge()
                                    IconButton(
                                        onClick = {
                                            sharePlainText(
                                                context,
                                                "Sunsshine Academy Teacher Login ID — ${t.fullName}",
                                                "SUNSSHINE ACADEMY TEACHER PORTAL LOGIN\n" +
                                                    "Faculty: ${t.fullName}\n" +
                                                    "CEO-Provided Teacher ID: ${t.teacherCode}\n" +
                                                    "Specialization: ${t.specialization}\n\n" +
                                                    "How to Login:\n" +
                                                    "1. Open Sunsshine Academy app -> Tap Teacher Portal\n" +
                                                    "2. Enter Teacher ID: ${t.teacherCode} and Name: ${t.fullName}\n" +
                                                    "3. Verify with Google to access your Teacher Portal.\n" +
                                                    "— ${AcademyConstants.FOUNDER_NAME}, Founder & Director"
                                            )
                                        },
                                        modifier = Modifier.size(48.dp).testTag("share_teacher_id_${t.id}"),
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = "Share Teacher Login ID", tint = RoyalBlue)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteTeacher(t.id, t.fullName) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_teacher_${t.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete teacher ${t.fullName}", tint = CrimsonAlert)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                                FilterChip(
                                    selected = t.canCreateExams,
                                    onClick = { viewModel.updateTeacherPermissions(t.id, !t.canCreateExams, t.canGradeExams, t.canPublishNotices, t.canUploadMaterials) },
                                    label = { Text("Create Exams") },
                                )
                                FilterChip(
                                    selected = t.canGradeExams,
                                    onClick = { viewModel.updateTeacherPermissions(t.id, t.canCreateExams, !t.canGradeExams, t.canPublishNotices, t.canUploadMaterials) },
                                    label = { Text("Grade Exams") },
                                )
                                FilterChip(
                                    selected = t.canPublishNotices,
                                    onClick = { viewModel.updateTeacherPermissions(t.id, t.canCreateExams, t.canGradeExams, !t.canPublishNotices, t.canUploadMaterials) },
                                    label = { Text("Notices") },
                                )
                                FilterChip(
                                    selected = t.canUploadMaterials,
                                    onClick = { viewModel.updateTeacherPermissions(t.id, t.canCreateExams, t.canGradeExams, t.canPublishNotices, !t.canUploadMaterials) },
                                    label = { Text("Upload Notes") },
                                )
                            }
                        }
                    }

                    item { SectionHeading(eyebrow = "Catalog", title = "Courses (${data.courses.size})") }
                    items(data.courses.size) { idx ->
                        val c = data.courses[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(c.title, style = MaterialTheme.typography.titleMedium)
                                    Text("${c.boardOrLevel} • ${c.duration} • ₹${c.monthlyFee}/mo • ${c.teacherName}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Switch(
                                        checked = c.active,
                                        onCheckedChange = { viewModel.toggleCourseActive(c.id, it) },
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteCourse(c.id, c.title) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_course_${c.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete course ${c.title}", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }

                // TAB 2: SMART EXAM PORTAL (AI + MANUAL, TARGETING & LIVE PROCTORING)
                2 -> {
                    item {
                        SunriseGradientButton(
                            text = "Create Exam (AI Assistant / Manual) & Publish",
                            icon = Icons.Default.AutoAwesome,
                            onClick = { showCreateExam = true },
                            modifier = Modifier.fillMaxWidth(),
                            testTagName = "ceo_exam_tab_create_btn",
                        )
                    }
                    item {
                        ProctorAlertsFeedSection(
                            alerts = data.proctorAlerts,
                            actorName = "${AcademyConstants.FOUNDER_NAME} (CEO)",
                            onAcknowledge = { alertId ->
                                viewModel.acknowledgeProctorAlert(alertId, "${AcademyConstants.FOUNDER_NAME} (CEO)")
                            },
                            onDeleteAlert = { alertId -> viewModel.deleteProctorAlert(alertId) },
                        )
                    }
                    item {
                        CeoProctorVideoVaultSection(
                            recordings = proctorRecordings,
                            onDownloadVideoToCache = { rec, onProg ->
                                viewModel.downloadProctorRecordingToCache(context, rec, onProg)
                            },
                            onReviewRecording = { recId, status, note ->
                                viewModel.reviewProctorRecording(recId, status, note)
                            },
                            onDeleteRecording = viewModel::deleteProctorRecording,
                            onShowMessage = viewModel::showStatusMessage,
                        )
                    }
                    item { SectionHeading(eyebrow = "Validated 80 Marks", title = "Active Examinations (${data.exams.size})") }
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
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_exam_${exam.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete exam", tint = CrimsonAlert)
                                    }
                                }
                            }
                            Text("${exam.examCode} • ${exam.subject} • ${exam.examDate} (${exam.durationMinutes}m)", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            Text("Published To: ${exam.targetSummary()}", style = MaterialTheme.typography.labelMedium, color = RoyalBlue)
                            Text("Objective ${exam.mcqMarks} + SAQ ${exam.saqMarks} + LAQ ${exam.laqMarks} = ${exam.totalMarks} • ${exam.questions.size} questions", style = MaterialTheme.typography.labelSmall, color = SunriseOrangeDark)
                        }
                    }

                    item { SectionHeading(eyebrow = "Evaluation Desk", title = "Student Submissions (${data.submissions.size})") }
                    items(data.submissions.size) { idx ->
                        val sub = data.submissions[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${sub.studentName} (${sub.studentCode})", style = MaterialTheme.typography.titleMedium)
                                    Text(sub.examTitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    Text("MCQ ${sub.mcqScore} + SAQ ${sub.saqScore} + LAQ ${sub.laqScore} = ${sub.totalScore}/80", style = MaterialTheme.typography.labelLarge, color = RoyalBlue)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        sub.status,
                                        if (sub.status == "PUBLISHED") EmeraldSoft else GoldenAmberSoft,
                                        if (sub.status == "PUBLISHED") EmeraldSuccess else GoldenAmberDeep,
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteSubmission(sub.id, sub.studentName) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_sub_${sub.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete submission", tint = CrimsonAlert)
                                    }
                                }
                            }
                            if (sub.status != "PUBLISHED") {
                                Spacer(Modifier.height(8.dp))
                                SunriseGradientButton(
                                    text = "Evaluate SAQ/LAQ & Publish",
                                    onClick = { evaluatingSub = sub },
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }
                }

                // TAB 3: CEO + AI DOUBT CLEARING DESK
                3 -> {
                    item {
                        DoubtClearingBoxSection(
                            doubts = data.doubts,
                            askerName = AcademyConstants.FOUNDER_NAME,
                            askerRole = "CEO",
                            isCeoMode = true,
                            aiStreamingDoubtId = aiStreamingDoubtId,
                            aiStreamingText = aiStreamingText,
                            aiError = aiError,
                            onClearAiError = { viewModel.clearAiError() },
                            onPostDoubt = { _, _, _ -> },
                            onAskAiForDoubt = { doubt ->
                                viewModel.generateAiAnswerForDoubt(
                                    doubtId = doubt.id,
                                    subject = doubt.subject,
                                    askedByRole = doubt.askedByRole,
                                    question = doubt.question,
                                    hasCeoAnswer = !doubt.ceoAnswer.isNullOrBlank(),
                                )
                            },
                            onSubmitCeoAnswer = { id, reply -> viewModel.answerDoubtAsCeo(id, reply) },
                            onDeleteDoubt = { doubt -> viewModel.deleteDoubt(doubt.id) },
                        )
                    }
                }

                // TAB 4: OPS, FEES, CERTIFICATES, GIFT WALLET, ENQUIRIES, NOTICES & MATERIALS
                4 -> {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SunriseGradientButton("+ Gift Number", { showCreateGiftCoupon = true }, Modifier.weight(1f), testTagName = "ceo_ops_create_gift_btn")
                            SunriseGradientButton("+ Fee Invoice", { showCreateInvoice = true }, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showIssueCert = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text("+ Cert")
                            }
                            OutlinedButton(onClick = { showAwardPoints = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text("+ Points")
                            }
                            OutlinedButton(onClick = { showAddMaterial = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text("+ Note")
                            }
                            OutlinedButton(onClick = { showPublishNotice = true }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) {
                                Text("+ Notice")
                            }
                        }
                    }

                    // CEO-Created Mystery Gift Coupons (Spin Wheel System — Students Cannot Request Gifts)
                    item { SectionHeading(eyebrow = "CEO-Only Mystery Spin Wheel", title = "Issued Gift Numbers (${giftCoupons.size})", SunriseOrange) }
                    if (giftCoupons.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    "No Gift Numbers issued yet. Tap '+ Gift Number' to assign a secret prize to any Student ID — the student spins the Mystery Wheel to reveal it!",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                    } else {
                        items(giftCoupons.size) { idx ->
                            val coupon = giftCoupons[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Gift #${coupon.giftNumber}", style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                                        Text("${coupon.studentName} (${coupon.studentCode})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        Text(
                                            "CEO Secret Prize: ${coupon.secretGiftName}" +
                                                if (coupon.bonusPoints > 0L) " (+${coupon.bonusPoints} pts)" else "",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SunriseOrangeDark,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            if (coupon.status == "UNSPUN") "Hidden on student's Spin Wheel until spun"
                                            else "Revealed ${coupon.revealedAtLabel.orEmpty()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary,
                                        )
                                    }
                                    StatusPill(
                                        text = coupon.status,
                                        containerColor = when (coupon.status) {
                                            "DELIVERED" -> EmeraldSoft
                                            "REVEALED" -> RoyalBlueContainer
                                            "REVOKED" -> CrimsonSoft
                                            else -> GoldenAmberSoft
                                        },
                                        contentColor = when (coupon.status) {
                                            "DELIVERED" -> EmeraldSuccess
                                            "REVEALED" -> RoyalBlue
                                            "REVOKED" -> CrimsonAlert
                                            else -> GoldenAmberDeep
                                        },
                                    )
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = {
                                            // NEVER include secretGiftName when sharing the Gift Number!
                                            sharePlainText(
                                                context,
                                                "Sunsshine Academy Mystery Gift #${coupon.giftNumber}",
                                                "SUNSSHINE ACADEMY MYSTERY GIFT COUPON!\n" +
                                                    "Dear ${coupon.studentName} (ID: ${coupon.studentCode}),\n" +
                                                    "CEO ${AcademyConstants.FOUNDER_NAME} has created a special Mystery Gift for you!\n" +
                                                    "Your Gift Number: ${coupon.giftNumber}\n\n" +
                                                    "Open Student Portal -> Gift Spin Wheel -> Spin your Mystery Wheel to reveal your surprise reward!"
                                            )
                                        },
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share Number")
                                    }
                                    if (coupon.status == "REVEALED") {
                                        SunriseGradientButton(
                                            text = "Mark Delivered",
                                            onClick = { viewModel.updateGiftCouponStatusAsCeo(coupon.giftNumber, "DELIVERED") },
                                            modifier = Modifier.weight(1f),
                                        )
                                    } else if (coupon.status == "UNSPUN") {
                                        OutlinedButton(
                                            onClick = { viewModel.updateGiftCouponStatusAsCeo(coupon.giftNumber, "REVOKED") },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                                        ) {
                                            Text("Revoke", color = CrimsonAlert)
                                        }
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteGiftCoupon(coupon.giftNumber) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_gift_${coupon.giftNumber}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete gift coupon", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }

                    // Fees & Receipts
                    item { SectionHeading(eyebrow = "Kotak811 UPI & Razorpay", title = "Fee Transactions (${data.fees.size})") }
                    items(data.fees.size) { idx ->
                        val fee = data.fees[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${fee.studentName} • ₹${fee.amount}", style = MaterialTheme.typography.titleMedium)
                                    Text("${fee.monthLabel} • ${fee.receiptNumber} • ${fee.paymentMethod}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(
                                        fee.status,
                                        if (fee.status == "PAID") EmeraldSoft else SunriseOrangeLight,
                                        if (fee.status == "PAID") EmeraldSuccess else SunriseOrangeDark,
                                    )
                                    IconButton(
                                        onClick = { viewModel.deleteFee(fee.id, fee.receiptNumber) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_fee_${fee.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete fee invoice", tint = CrimsonAlert)
                                    }
                                }
                            }
                            if (fee.status == "PENDING") {
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(onClick = { payingFee = fee }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                                    Text("Record Payment / Open UPI")
                                }
                            }
                        }
                    }

                    // Gift Wallet Points Ledger (CEO-awarded points only)
                    item { SectionHeading(eyebrow = "CEO Reward Points Ledger", title = "Wallet Credits (${data.walletLogs.size})") }
                    items(data.walletLogs.size) { idx ->
                        val tx = data.walletLogs[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${tx.studentName} (${tx.studentCode}) • ${tx.pointsDelta} pts", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(tx.status, GoldenAmberSoft, GoldenAmberDeep)
                                    IconButton(
                                        onClick = { viewModel.deleteWalletLog(tx.id, tx.title) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_wallet_${tx.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete wallet log", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }

                    // Certificates
                    item { SectionHeading(eyebrow = "QR Verified", title = "Issued Certificates (${data.certificates.size})") }
                    items(data.certificates.size) { idx ->
                        val cert = data.certificates[idx]
                        CertificateCardView(
                            cert = cert,
                            showRevokeButton = true,
                            onRevoke = { viewModel.revokeCertificate(cert) },
                            onDelete = { viewModel.deleteCertificate(cert.id, cert.certificateNumber) },
                        )
                    }

                    // Cloud Shared PDF Study Notes (CEO can pick PDF / auto-generate PDF & delete any PDF)
                    item {
                        SharedPdfNotesSection(
                            pdfNotes = pdfNotes,
                            canUpload = true,
                            canDeleteAll = true,
                            currentUserUid = viewModel.signedInUserId,
                            uploaderDisplayName = "${AcademyConstants.FOUNDER_NAME} (CEO)",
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
                                    uploadedBy = "${AcademyConstants.FOUNDER_NAME} (CEO)",
                                    onUploaded = onDone,
                                )
                            },
                            onFetchPdfBytes = { note, onProg -> viewModel.fetchPdfNoteBytes(note, onProg) },
                            onDeletePdfNote = viewModel::deletePdfNote,
                            onShowMessage = viewModel::showStatusMessage,
                        )
                    }

                    // Study Materials & Homework (CEO Delete Control)
                    item { SectionHeading(eyebrow = "Resources", title = "Study Materials & Notes (${data.materials.size})") }
                    items(data.materials.size) { idx ->
                        val mat = data.materials[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(mat.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${mat.materialType.replace("_", " ")} • ${mat.subject} • ${mat.batchName}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteMaterial(mat.id, mat.title) },
                                    modifier = Modifier.size(48.dp).testTag("ceo_delete_mat_${mat.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete study material", tint = CrimsonAlert)
                                }
                            }
                        }
                    }

                    // Academy Announcements (CEO Delete Control)
                    item { SectionHeading(eyebrow = "Notice Board", title = "Published Notices (${data.announcements.size})") }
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
                                    Text("${ann.category.replace("_", " ")} • Audience: ${ann.targetAudience}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteAnnouncement(ann.id, ann.title) },
                                    modifier = Modifier.size(48.dp).testTag("ceo_delete_ann_${ann.id}"),
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Delete announcement", tint = CrimsonAlert)
                                }
                            }
                        }
                    }

                    // Attendance Records (CEO Delete Control)
                    if (data.attendance.isNotEmpty()) {
                        item { SectionHeading(eyebrow = "Attendance Desk", title = "Attendance Logs (${data.attendance.size})") }
                        items(data.attendance.take(15).size) { idx ->
                            val att = data.attendance[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${att.studentName} (${att.studentCode})", style = MaterialTheme.typography.titleSmall)
                                        Text("${att.dateLabel} • ${att.batchName} • ${att.status}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteAttendance(att.id, att.studentName) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_att_${att.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete attendance record", tint = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }

                    // Admission Enquiries
                    item { SectionHeading(eyebrow = "Admissions Pipeline", title = "Enquiries (${data.enquiries.size})") }
                    items(data.enquiries.size) { idx ->
                        val enq = data.enquiries[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(enq.applicantName, style = MaterialTheme.typography.titleMedium)
                                    Text("${enq.phone} • ${enq.interestedProgramme} (${enq.classLevel})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(enq.status, RoyalBlueContainer, RoyalBlue)
                                    IconButton(
                                        onClick = { viewModel.deleteEnquiry(enq.id, enq.applicantName) },
                                        modifier = Modifier.size(48.dp).testTag("ceo_delete_enq_${enq.id}"),
                                    ) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = "Delete enquiry", tint = CrimsonAlert)
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("CONTACTED", "ADMITTED", "CLOSED").forEach { st ->
                                    FilterChip(
                                        selected = enq.status == st,
                                        onClick = { viewModel.updateEnquiryStatus(enq.id, st) },
                                        label = { Text(st) },
                                    )
                                }
                            }
                        }
                    }
                }

                // TAB 5: PUBLIC FRONT PAGE SHOWCASE GALLERY (MULTI-IMAGE RESULTS, FESTIVALS & OCCASIONS)
                5 -> {
                    item {
                        CeoShowcasePublisherSection(
                            posts = showcasePosts,
                            isBusy = isBusy,
                            onPublishPost = { title, comment, category, studentName, resultText, eventLabel, images, pinned, onDone ->
                                viewModel.publishShowcasePost(
                                    title = title,
                                    comment = comment,
                                    category = category,
                                    studentHighlightName = studentName,
                                    resultHighlight = resultText,
                                    eventDateLabel = eventLabel,
                                    imagesBase64 = images,
                                    pinned = pinned,
                                    onPublished = onDone,
                                )
                            },
                            onTogglePin = { postId, pinned ->
                                viewModel.toggleShowcasePostPinned(postId, pinned)
                            },
                            onDeletePost = { postId, title ->
                                viewModel.deleteShowcasePost(postId, title)
                            },
                            onShowMessage = { msg -> viewModel.showStatusMessage(msg) },
                        )
                    }
                }
            }
        }
    }

    // Full Student DP Preview Dialog for CEO
    val dpPreview = previewDpStudent
    if (dpPreview != null) {
        val (student, dpBase64) = dpPreview
        val bitmap = remember(dpBase64) { decodeBase64ToImageBitmap(dpBase64) }
        Dialog(onDismissRequest = { previewDpStudent = null }) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = PureWhite,
                border = BorderStroke(1.5.dp, GoldenYellow),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(student.fullName, style = MaterialTheme.typography.titleLarge, color = RoyalBlueDeep)
                    Text("${student.studentCode} • ${student.classLevel} (${student.batchName})", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                    if (bitmap != null) {
                        Image(
                            bitmap = bitmap,
                            contentDescription = "${student.fullName} profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(220.dp)
                                .clip(RoundedCornerShape(18.dp)),
                        )
                    } else {
                        StudentAvatarView(dpBase64 = null, name = student.fullName, size = 120.dp)
                        Text(
                            "Student has not uploaded a DP photo yet.",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                        )
                    }
                    SunriseGradientButton(
                        text = "Close",
                        onClick = { previewDpStudent = null },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "ceo_dp_preview_close",
                    )
                }
            }
        }
    }

    // --- DIALOGS ---
    if (showCreateExam) {
        Exam80BuilderDialog(
            createdBy = "${AcademyConstants.FOUNDER_NAME} (CEO)",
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
                    createdBy = AcademyConstants.FOUNDER_NAME,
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

    payingFee?.let { fee ->
        FeePaymentDialog(
            fee = fee,
            onDismiss = { payingFee = null },
            onConfirmPayment = { method, ref ->
                viewModel.settleFeePayment(fee, method, ref)
                payingFee = null
            },
        )
    }

    if (showAddStudent) {
        AddStudentDialog(
            onDismiss = { showAddStudent = false },
            onAdd = { name, cls, board, batch, gName, gPhone, feeAmt, studentEmail ->
                viewModel.addStudent(
                    fullName = name,
                    classLevel = cls,
                    board = board,
                    batchName = batch,
                    guardianName = gName,
                    guardianPhone = gPhone,
                    monthlyFeeAmount = feeAmt,
                    enrolledCourses = listOf("Classes 3–10 All Subjects Mastery"),
                    studentEmail = studentEmail.takeIf { it.isNotBlank() },
                )
                showAddStudent = false
            },
        )
    }

    if (showAddTeacher) {
        AddTeacherDialog(
            onDismiss = { showAddTeacher = false },
            onAdd = { name, spec, batch, phone ->
                viewModel.addTeacher(name, spec, listOf(batch), phone)
                showAddTeacher = false
            },
        )
    }

    if (showAddCourse) {
        AddCourseDialog(
            onDismiss = { showAddCourse = false },
            onAdd = { title, cat, level, dur, mFee, rFee, teacher, desc ->
                viewModel.addCourse(title, cat, level, dur, mFee, rFee, teacher, desc)
                showAddCourse = false
            },
        )
    }

    if (showIssueCert && data.students.isNotEmpty()) {
        IssueCertificateDialog(
            students = data.students,
            onDismiss = { showIssueCert = false },
            onIssue = { student, course, marks ->
                viewModel.issueCertificate(student, course, marks, 80L)
                showIssueCert = false
            },
        )
    }

    if (showAwardPoints && data.students.isNotEmpty()) {
        AwardWalletDialog(
            students = data.students,
            onDismiss = { showAwardPoints = false },
            onAward = { student, pts, cat, title ->
                viewModel.awardWalletPoints(student, pts, cat, title, "CEO Bonus by ${AcademyConstants.FOUNDER_NAME}")
                showAwardPoints = false
            },
        )
    }

    if (showCreateGiftCoupon) {
        CreateCeoGiftCouponDialog(
            students = data.students,
            onDismiss = { showCreateGiftCoupon = false },
            onCreate = { stuCode, stuName, giftNo, secretGift, bonusPts, note ->
                viewModel.createCeoGiftCoupon(
                    studentCode = stuCode,
                    studentName = stuName,
                    customGiftNumber = giftNo,
                    secretGiftName = secretGift,
                    bonusPoints = bonusPts,
                    ceoNote = note,
                    onCreated = { showCreateGiftCoupon = false },
                )
            },
        )
    }

    if (showPublishNotice) {
        PublishAnnouncementDialog(
            publishedBy = "${AcademyConstants.FOUNDER_NAME} (CEO)",
            onDismiss = { showPublishNotice = false },
            onPublish = { title, body, cat, aud, pinned ->
                viewModel.publishAnnouncement(title, body, cat, aud, "${AcademyConstants.FOUNDER_NAME} (CEO)", pinned)
                showPublishNotice = false
            },
        )
    }

    if (showAddMaterial) {
        AddMaterialDialog(
            uploadedBy = AcademyConstants.FOUNDER_NAME,
            onDismiss = { showAddMaterial = false },
            onAdd = { title, type, subj, batch, url, summary, due ->
                viewModel.addStudyMaterial(title, type, subj, batch, url, summary, AcademyConstants.FOUNDER_NAME, due)
                showAddMaterial = false
            },
        )
    }

    if (showCreateInvoice && data.students.isNotEmpty()) {
        CreateInvoiceDialog(
            students = data.students,
            onDismiss = { showCreateInvoice = false },
            onCreate = { student, month, amount ->
                viewModel.createFeeInvoice(student, "MONTHLY_TUITION", month, amount)
                showCreateInvoice = false
            },
        )
    }
}

@Composable
private fun AddStudentDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, String, String, Long, String) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }
    var batch by remember { mutableStateOf("Batch Alpha-10") }
    var gName by remember { mutableStateOf("") }
    var gPhone by remember { mutableStateOf("+91 98") }
    var studentEmail by remember { mutableStateOf("") }
    var fee by remember { mutableStateOf("1500") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Enroll New Student & Issue ID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Student Full Name") }, singleLine = true)
                OutlinedTextField(
                    value = studentEmail,
                    onValueChange = { studentEmail = it },
                    label = { Text("Student Gmail (Optional)") },
                    singleLine = true,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = cls, onValueChange = { cls = it }, label = { Text("Class") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = board, onValueChange = { board = it }, label = { Text("Board") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch Name") }, singleLine = true)
                OutlinedTextField(value = gName, onValueChange = { gName = it }, label = { Text("Guardian Name") }, singleLine = true)
                OutlinedTextField(value = gPhone, onValueChange = { gPhone = it }, label = { Text("Guardian Phone") }, singleLine = true)
                OutlinedTextField(value = fee, onValueChange = { fee = it.filter(Char::isDigit) }, label = { Text("Monthly Fee (INR)") }, singleLine = true)
            }
        },
        confirmButton = {
            SunriseGradientButton(
                "Generate ID & Enroll",
                enabled = name.trim().length >= 2 && gName.trim().length >= 2 && gPhone.trim().length >= 6,
                onClick = { onAdd(name, cls, board, batch, gName, gPhone, fee.toLongOrNull() ?: 1500L, studentEmail.trim()) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddTeacherDialog(onDismiss: () -> Unit, onAdd: (String, String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var spec by remember { mutableStateOf("Computer & Robotics") }
    var batch by remember { mutableStateOf("Coding Pro-A") }
    var phone by remember { mutableStateOf("+91 98") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Faculty Member") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Teacher Full Name") }, singleLine = true)
                OutlinedTextField(value = spec, onValueChange = { spec = it }, label = { Text("Specialization") }, singleLine = true)
                OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Primary Batch") }, singleLine = true)
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, singleLine = true)
            }
        },
        confirmButton = {
            SunriseGradientButton("Add Teacher", enabled = name.trim().length >= 2 && phone.trim().length >= 6, onClick = { onAdd(name, spec, batch, phone) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AddCourseDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, Long, Long, String, String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("COMPUTER") }
    var level by remember { mutableStateOf("All Levels") }
    var duration by remember { mutableStateOf("6 Months") }
    var monthlyFee by remember { mutableStateOf("1400") }
    var regFee by remember { mutableStateOf("500") }
    var teacher by remember { mutableStateOf(AcademyConstants.FOUNDER_NAME) }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Academy Course") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Course Title") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("ACADEMIC", "COMPUTER", "SPOKEN_ENGLISH", "FOREIGN_LANGUAGE", "PRACTICAL_SCIENCE", "ROBOTICS_AI").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.replace("_", " ")) })
                    }
                }
                OutlinedTextField(value = level, onValueChange = { level = it }, label = { Text("Board / Level") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = duration, onValueChange = { duration = it }, label = { Text("Duration") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = monthlyFee, onValueChange = { monthlyFee = it.filter(Char::isDigit) }, label = { Text("Monthly ₹") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = teacher, onValueChange = { teacher = it }, label = { Text("Lead Teacher") }, singleLine = true)
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Short Description") })
            }
        },
        confirmButton = {
            SunriseGradientButton(
                "Save Course",
                enabled = title.trim().length >= 2,
                onClick = { onAdd(title, category, level, duration, monthlyFee.toLongOrNull() ?: 1200L, regFee.toLongOrNull() ?: 500L, teacher, desc) },
            )
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun IssueCertificateDialog(
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onIssue: (StudentRecord, String, Long) -> Unit,
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var course by remember { mutableStateOf("Master Computer & Robotics AI") }
    var marks by remember { mutableStateOf("76") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Generate Verifiable QR Certificate") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Select Student", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    students.forEachIndexed { i, s ->
                        FilterChip(selected = selectedIdx == i, onClick = { selectedIdx = i }, label = { Text(s.fullName) })
                    }
                }
                OutlinedTextField(value = course, onValueChange = { course = it }, label = { Text("Course / Achievement") }, singleLine = true)
                OutlinedTextField(value = marks, onValueChange = { marks = it.filter(Char::isDigit) }, label = { Text("Marks Obtained (out of 80)") }, singleLine = true)
            }
        },
        confirmButton = {
            SunriseGradientButton("Issue Certificate", onClick = { onIssue(students[selectedIdx], course, (marks.toLongOrNull() ?: 75L).coerceIn(0L, 80L)) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun AwardWalletDialog(
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onAward: (StudentRecord, Long, String, String) -> Unit,
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var points by remember { mutableStateOf("250") }
    var category by remember { mutableStateOf("ACADEMIC") }
    var title by remember { mutableStateOf("Monthly Excellence Bonus") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Award Gift Wallet Points") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    students.forEachIndexed { i, s ->
                        FilterChip(selected = selectedIdx == i, onClick = { selectedIdx = i }, label = { Text(s.fullName) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("ACADEMIC", "EXAM_TOPPER", "ATTENDANCE", "SPECIAL_BONUS").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.replace("_", " ")) })
                    }
                }
                OutlinedTextField(value = points, onValueChange = { points = it.filter(Char::isDigit) }, label = { Text("Reward Points") }, singleLine = true)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Achievement Title") }, singleLine = true)
            }
        },
        confirmButton = {
            SunriseGradientButton("Award Points", onClick = { onAward(students[selectedIdx], (points.toLongOrNull() ?: 100L).coerceAtLeast(10L), category, title) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PublishAnnouncementDialog(
    publishedBy: String,
    onDismiss: () -> Unit,
    onPublish: (String, String, String, String, Boolean) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("EXAM_NOTICE") }
    var audience by remember { mutableStateOf("ALL") }
    var pinned by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Announcement") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("By $publishedBy", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Notice Heading") }, singleLine = true)
                OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Notice Message") }, minLines = 3)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("EXAM_NOTICE", "HOLIDAY", "FEE_REMINDER", "CLASS_CANCEL", "CERTIFICATE", "ACADEMIC_UPDATE").forEach { c ->
                        FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c.replace("_", " ")) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL", "STUDENTS", "PARENTS", "TEACHERS").forEach { a ->
                        FilterChip(selected = audience == a, onClick = { audience = a }, label = { Text(a) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = pinned, onCheckedChange = { pinned = it })
                    Text("Pin to top of dashboard")
                }
            }
        },
        confirmButton = {
            SunriseGradientButton("Publish Notice", enabled = title.trim().length >= 2 && body.trim().length >= 2, onClick = { onPublish(title, body, category, audience, pinned) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun AddMaterialDialog(
    uploadedBy: String,
    onDismiss: () -> Unit,
    onAdd: (String, String, String, String, String, String?, String?) -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var type by remember { mutableStateOf("PDF_NOTE") }
    var subject by remember { mutableStateOf("Physics & Coding") }
    var batch by remember { mutableStateOf("Pure Science-12") }
    var url by remember { mutableStateOf("https://sunsshineacademy.edu/notes/chapter-01.pdf") }
    var summary by remember { mutableStateOf("") }
    var due by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Upload Material / Assignment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Faculty: $uploadedBy", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf("PDF_NOTE", "VIDEO_LECTURE", "PHOTO_GALLERY", "STUDY_LINK", "HOMEWORK").forEach { t ->
                        FilterChip(selected = type == t, onClick = { type = t }, label = { Text(t.replace("_", " ")) })
                    }
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("PDF / Video / Resource Link") }, singleLine = true)
                OutlinedTextField(value = summary, onValueChange = { summary = it }, label = { Text("Notes / Instructions") })
                if (type == "HOMEWORK") {
                    OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date (e.g. 20 Dec 2026)") }, singleLine = true)
                }
            }
        },
        confirmButton = {
            SunriseGradientButton("Publish Material", enabled = title.trim().length >= 2, onClick = { onAdd(title, type, subject, batch, url, summary, due) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun CreateInvoiceDialog(
    students: List<StudentRecord>,
    onDismiss: () -> Unit,
    onCreate: (StudentRecord, String, Long) -> Unit,
) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    var month by remember { mutableStateOf("January 2027") }
    var amount by remember { mutableStateOf(students.firstOrNull()?.monthlyFeeAmount?.toString() ?: "1500") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Monthly Fee Invoice") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    students.forEachIndexed { i, s ->
                        FilterChip(
                            selected = selectedIdx == i,
                            onClick = {
                                selectedIdx = i
                                amount = s.monthlyFeeAmount.toString()
                            },
                            label = { Text(s.fullName) },
                        )
                    }
                }
                OutlinedTextField(value = month, onValueChange = { month = it }, label = { Text("Billing Month") }, singleLine = true)
                OutlinedTextField(value = amount, onValueChange = { amount = it.filter(Char::isDigit) }, label = { Text("Amount (INR)") }, singleLine = true)
            }
        },
        confirmButton = {
            SunriseGradientButton("Create Invoice", onClick = { onCreate(students[selectedIdx], month, amount.toLongOrNull() ?: 1500L) })
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
