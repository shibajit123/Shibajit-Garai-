package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.*
import com.example.ui.components.*
import com.example.ui.theme.*
import com.example.viewmodel.AcademyViewModel
import kotlinx.coroutines.launch

@Composable
fun StudentPortalScreen(
    data: AcademyWorkspaceData,
    selectedStudentId: String?,
    viewModel: AcademyViewModel,
    aiStreamingDoubtId: String?,
    aiStreamingText: String,
    aiError: String?,
    currentUserDisplayName: String? = null,
    currentUserEmail: String? = null,
    isCeoMode: Boolean = false,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val allGiftCoupons by viewModel.giftCoupons.collectAsStateWithLifecycle()
    val studentPublicProfiles by viewModel.studentPublicProfiles.collectAsStateWithLifecycle()
    val activeChatPartner by viewModel.activeChatPartner.collectAsStateWithLifecycle()
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val isSendingChatMessage by viewModel.isSendingChatMessage.collectAsStateWithLifecycle()
    val pdfNotes by viewModel.pdfNotes.collectAsStateWithLifecycle()

    // Merge live /student_profiles with workspace students as instant fallback (IDs stay hashed & hidden)
    val mergedChatProfiles = remember(studentPublicProfiles, data.students) {
        val byPeer = linkedMapOf<String, StudentPublicProfile>()
        studentPublicProfiles.forEach { profile ->
            if (profile.peerId.isNotBlank()) byPeer[profile.peerId] = profile
        }
        data.students.forEach { s ->
            if (s.studentCode.isNotBlank()) {
                val peerId = AcademyRepository.peerIdForStudentCode(s.studentCode)
                if (peerId !in byPeer) {
                    byPeer[peerId] = StudentPublicProfile(
                        id = peerId,
                        peerId = peerId,
                        ownerUid = viewModel.signedInUserId,
                        displayName = s.fullName.ifBlank { "Sunsshine Student" },
                        classLevel = s.classLevel.ifBlank { "Class 10" },
                        batchName = s.batchName.ifBlank { "General Batch" },
                        codeHash = AcademyRepository.studentCodeHash(s.studentCode),
                        dpBase64 = s.dpBase64,
                        demoData = s.demoData,
                    )
                }
            }
        }
        byPeer.values.sortedBy { it.displayName.lowercase() }
    }

    val activeStudent = remember(data.students, selectedStudentId) {
        data.students.firstOrNull { it.id == selectedStudentId } ?: data.students.firstOrNull()
    }
    val myLiveDp = remember(activeStudent, mergedChatProfiles) {
        if (activeStudent == null) null
        else {
            val myPeerId = AcademyRepository.peerIdForStudentCode(activeStudent.studentCode)
            mergedChatProfiles.firstOrNull { it.peerId == myPeerId }?.dpBase64 ?: activeStudent.dpBase64
        }
    }

    val dpPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val student = activeStudent
        if (uri != null && student != null) {
            scope.launch {
                val base64 = compressImageUriToBase64(
                    context = context,
                    uri = uri,
                    maxDimensionPx = 256,
                    jpegQuality = 78,
                    maxBase64Chars = 120_000,
                )
                if (base64 != null) {
                    viewModel.updateStudentDp(student, base64)
                } else {
                    viewModel.showStatusMessage("Could not process selected photo. Please try another image.")
                }
            }
        }
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        "Home & ID Card",
        "Student Chat",
        "80-Mark Exams",
        "Doubt Box (AI+CEO)",
        "Gift Wheel, Certs & Fees",
    )

    var takingExam by remember { mutableStateOf<ExamRecord?>(null) }
    var payingFee by remember { mutableStateOf<FeeRecord?>(null) }
    var showLinkStudentDialog by remember { mutableStateOf(false) }
    var giftNumberQuery by remember { mutableStateOf("") }
    var manuallyUnlockedCoupon by remember { mutableStateOf<GiftCouponRecord?>(null) }
    var justRevealedCoupon by remember { mutableStateOf<GiftCouponRecord?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // CEO sees multi-student switcher; regular Student sees only their own profile + Link CEO ID action
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AssistChip(
                onClick = { showLinkStudentDialog = true },
                label = { Text("Link CEO ID / Gmail") },
                leadingIcon = {
                    Icon(
                        Icons.Default.Badge,
                        contentDescription = "Link CEO Student ID",
                        tint = SunriseOrange,
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier.testTag("student_link_ceo_id_btn"),
            )
            if (isCeoMode) {
                data.students.forEach { s ->
                    FilterChip(
                        selected = s.id == activeStudent?.id,
                        onClick = { viewModel.selectStudent(s.id) },
                        label = { Text("${s.fullName} (${s.studentCode})") },
                    )
                }
            }
        }

        // Portal Sub-Tabs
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
                    modifier = Modifier.testTag("student_tab_$idx"),
                )
            }
        }

        if (activeStudent == null) {
            Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text("Activate Your Student Portal", style = MaterialTheme.typography.titleLarge, color = RoyalBlue)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Enter the Student ID & Name provided by CEO ${AcademyConstants.FOUNDER_NAME}, or instantly create your student profile using your Gmail.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    SunriseGradientButton(
                        text = "Enter CEO ID & Name / Join with Gmail",
                        icon = Icons.Default.Badge,
                        onClick = { showLinkStudentDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "empty_student_activate_btn",
                    )
                }
            }
            if (showLinkStudentDialog) {
                LinkStudentAccessDialog(
                    currentUserDisplayName = currentUserDisplayName,
                    currentUserEmail = currentUserEmail,
                    onDismiss = { showLinkStudentDialog = false },
                    onConfirm = { req ->
                        viewModel.completeStudentPortalLogin(
                            request = req,
                            googleDisplayName = currentUserDisplayName,
                            googleEmail = currentUserEmail,
                            onSuccess = { showLinkStudentDialog = false },
                        )
                    },
                )
            }
            return@Column
        }

        val studentSubmissions = remember(data.submissions, activeStudent.id) {
            data.submissions.filter { it.studentId == activeStudent.id }
        }
        val studentFees = remember(data.fees, activeStudent.id) {
            data.fees.filter { it.studentId == activeStudent.id }
        }
        val studentCerts = remember(data.certificates, activeStudent.id) {
            data.certificates.filter { it.studentId == activeStudent.id }
        }
        val studentWallet = remember(data.walletLogs, activeStudent.id) {
            data.walletLogs.filter { it.studentId == activeStudent.id }
        }
        val assignedExams = remember(data.exams, activeStudent) {
            data.exams.filter { it.isAssignedTo(activeStudent) }
        }
        val studentCoupons = remember(allGiftCoupons, manuallyUnlockedCoupon, activeStudent.studentCode) {
            val base = allGiftCoupons.filter {
                it.studentCode.equals(activeStudent.studentCode, ignoreCase = true) && it.status != "REVOKED"
            }
            val extra = manuallyUnlockedCoupon?.takeIf { unlocked ->
                unlocked.studentCode.equals(activeStudent.studentCode, ignoreCase = true) &&
                    base.none { it.giftNumber == unlocked.giftNumber }
            }
            if (extra != null) listOf(extra) + base else base
        }
        val unspunCoupons = remember(studentCoupons) { studentCoupons.filter { it.status == "UNSPUN" } }
        val revealedCoupons = remember(studentCoupons) { studentCoupons.filter { it.status != "UNSPUN" } }

        if (selectedTab == 1) {
            // TAB 1: DEDICATED FULL-HEIGHT STUDENT-TO-STUDENT CHAT (OUTSIDE LAZYCOLUMN FOR KEYBOARD & SCROLL)
            StudentChatSection(
                activeStudent = activeStudent,
                myLiveDpBase64 = myLiveDp,
                currentUserUid = viewModel.signedInUserId,
                isCeoMode = isCeoMode,
                allProfiles = mergedChatProfiles,
                activePartner = activeChatPartner,
                messages = chatMessages,
                chatError = chatError,
                isSendingMessage = isSendingChatMessage,
                onOpenChat = { myPeerId, partner -> viewModel.openChatWith(myPeerId, partner) },
                onSyncMyPeerId = viewModel::updateActiveChatMyPeerId,
                onRetryChat = viewModel::retryChatListener,
                onRefreshProfiles = viewModel::syncStudentChatProfiles,
                onCloseChat = viewModel::closeChat,
                onSendMessage = { partner, text, img, onSent ->
                    viewModel.sendStudentChatMessage(
                        me = activeStudent,
                        myDpBase64 = myLiveDp,
                        partner = partner,
                        text = text,
                        imageBase64 = img,
                        onSent = onSent,
                    )
                },
                onDeleteMessage = viewModel::deleteStudentChatMessage,
                onUpdateMyDp = { base64 -> viewModel.updateStudentDp(activeStudent, base64) },
                onShowMessage = viewModel::showStatusMessage,
                modifier = Modifier.weight(1f).fillMaxWidth(),
            )
        } else {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (selectedTab) {
                // TAB 0: HOME, DIGITAL ID CARD, DP UPLOAD, STUDENT CHAT KEY, COURSES, STUDY MATERIALS & NOTICES
                0 -> {
                    item {
                        StudentIdCardView(
                            student = activeStudent,
                            liveDpBase64 = myLiveDp,
                            onChangeDpClick = {
                                dpPhotoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        )
                    }

                    // Quick Action Keys: Upload DP & Student-to-Student Name-Only Chat
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SunriseGradientButton(
                                text = "Student Chat",
                                icon = Icons.Default.Forum,
                                onClick = { selectedTab = 1 },
                                modifier = Modifier.weight(1f),
                                testTagName = "student_home_open_chat_btn",
                            )
                            OutlinedButton(
                                onClick = {
                                    dpPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 50.dp)
                                    .testTag("student_home_upload_dp_btn"),
                            ) {
                                Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (myLiveDp.isNullOrBlank()) "Add DP Photo" else "Change DP")
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            KpiMetricCard(
                                title = "Attendance",
                                value = "${activeStudent.attendancePercent}%",
                                subtitle = activeStudent.batchName,
                                icon = Icons.Default.EventAvailable,
                                accentColor = EmeraldSuccess,
                                modifier = Modifier.weight(1f),
                            )
                            KpiMetricCard(
                                title = "Gift Wallet",
                                value = "${activeStudent.walletPoints} pts",
                                subtitle = "${activeStudent.badges.size} badges earned",
                                icon = Icons.Default.CardGiftcard,
                                accentColor = SunriseOrange,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    // Enrolled Courses
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeading("My Learning", "Enrolled Courses", RoyalBlue)
                            Spacer(Modifier.height(8.dp))
                            if (activeStudent.enrolledCourses.isEmpty()) {
                                Text("No courses assigned yet.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            } else {
                                activeStudent.enrolledCourses.forEach { course ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Default.School, contentDescription = null, tint = SunriseOrange, modifier = Modifier.size(18.dp))
                                        Text(course, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }

                    // Cloud Shared PDF Study Notes (CEO & Teachers share PDFs; Students view & download)
                    item {
                        SharedPdfNotesSection(
                            pdfNotes = pdfNotes,
                            canUpload = false,
                            canDeleteAll = isCeoMode,
                            currentUserUid = viewModel.signedInUserId,
                            uploaderDisplayName = activeStudent.fullName,
                            isBusy = false,
                            onUploadPdfNote = { _, _, _, _, _, _, _, _ -> },
                            onFetchPdfBytes = { note, onProg -> viewModel.fetchPdfNoteBytes(note, onProg) },
                            onDeletePdfNote = viewModel::deletePdfNote,
                            onShowMessage = viewModel::showStatusMessage,
                        )
                    }

                    // Study Materials, PDF Notes, Videos & Homework
                    item { SectionHeading("Digital Classroom", "Notes, Homework & Study Links", SunriseOrange) }
                    if (data.materials.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("No study materials published yet.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    } else {
                        items(data.materials.size) { idx ->
                            val mat = data.materials[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(
                                        text = mat.materialType.replace("_", " "),
                                        containerColor = RoyalBlueContainer,
                                        contentColor = RoyalBlue,
                                    )
                                    if (!mat.dueDateLabel.isNullOrBlank()) {
                                        Text("Due: ${mat.dueDateLabel}", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(mat.title, style = MaterialTheme.typography.titleMedium)
                                Text("${mat.subject} • ${mat.batchName} • By ${mat.uploadedBy}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                if (!mat.summary.isNullOrBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(mat.summary, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                                }
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            sharePlainText(
                                                context,
                                                "Sunsshine Study Resource: ${mat.title}",
                                                "${mat.title} (${mat.subject})\nLink/Ref: ${mat.urlOrRef}\n${mat.summary.orEmpty()}"
                                            )
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Open / Share")
                                    }
                                    IconButton(
                                        onClick = { viewModel.deleteMaterial(mat.id, mat.title) },
                                        modifier = Modifier.size(48.dp).testTag("student_delete_mat_${mat.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Delete study material",
                                            tint = CrimsonAlert,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Announcements
                    item { SectionHeading("Notice Board", "Academy Announcements", RoyalBlue) }
                    items(data.announcements.size) { idx ->
                        val ann = data.announcements[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(ann.category.replace("_", " "), SunriseOrangeLight, SunriseOrangeDark)
                                    if (ann.pinned) StatusPill("PINNED", GoldenAmberSoft, GoldenAmberDeep)
                                }
                                IconButton(
                                    onClick = { viewModel.deleteAnnouncement(ann.id, ann.title) },
                                    modifier = Modifier.size(48.dp).testTag("student_delete_ann_${ann.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete announcement",
                                        tint = CrimsonAlert,
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(ann.title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(4.dp))
                            Text(ann.body, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                        }
                    }
                }

                // TAB 1 is rendered in its dedicated full-height chat container above
                1 -> Unit

                // TAB 2: 80-MARK ONLINE EXAMS & PUBLISHED RESULTS
                2 -> {
                    item { SectionHeading("80-Mark Examinations", "Assigned Online Assessments", RoyalBlue) }

                    if (assignedExams.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("No published examinations assigned to your batch yet.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    } else {
                        items(assignedExams.size) { idx ->
                            val exam = assignedExams[idx]
                            val existingSub = studentSubmissions.firstOrNull { it.examId == exam.id }
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    StatusPill(exam.examCode, RoyalBlueContainer, RoyalBlue)
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (exam.proctoringEnabled) {
                                            StatusPill("CAM PROCTORED", CrimsonSoft, CrimsonAlert)
                                        }
                                        StatusPill("${exam.totalMarks} MARKS", GoldenAmberSoft, GoldenAmberDeep)
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(exam.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${exam.subject} • ${exam.examDate} • ${exam.durationMinutes} mins",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                                Text(
                                    "Assigned: ${exam.targetSummary()} • Objective ${exam.mcqMarks} • SAQ ${exam.saqMarks} • LAQ ${exam.laqMarks}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SunriseOrangeDark,
                                )
                                Spacer(Modifier.height(10.dp))
                                if (existingSub != null) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (existingSub.status == "PUBLISHED") EmeraldSoft else RoyalBlueContainer,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = if (existingSub.status == "PUBLISHED") {
                                                "Result Published: ${existingSub.totalScore} / 80 (MCQ ${existingSub.mcqScore} + SAQ ${existingSub.saqScore} + LAQ ${existingSub.laqScore})"
                                            } else {
                                                "Submitted • Auto-MCQ: ${existingSub.mcqScore} • Awaiting Teacher SAQ/LAQ Evaluation"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (existingSub.status == "PUBLISHED") EmeraldSuccess else RoyalBlueDeep,
                                            modifier = Modifier.padding(10.dp),
                                        )
                                    }
                                } else {
                                    SunriseGradientButton(
                                        text = "Start 80-Mark Online Exam",
                                        icon = Icons.Default.PlayArrow,
                                        onClick = { takingExam = exam },
                                        modifier = Modifier.fillMaxWidth(),
                                        testTagName = "start_exam_${exam.id}",
                                    )
                                }
                            }
                        }
                    }

                    // Published Marksheets
                    val published = studentSubmissions.filter { it.status == "PUBLISHED" }
                    item { SectionHeading("Academic Transcript", "Published Results & Feedback", EmeraldSuccess) }
                    if (published.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Published exam results and teacher feedback will appear here.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    } else {
                        items(published.size) { idx ->
                            val sub = published[idx]
                            val pct = ((sub.totalScore.toDouble() / sub.maxMarks.coerceAtLeast(1L)) * 100.0).toInt()
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(sub.examTitle, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    StatusPill("${sub.totalScore}/${sub.maxMarks} ($pct%)", EmeraldSoft, EmeraldSuccess)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Breakdown: MCQ ${sub.mcqScore} • SAQ ${sub.saqScore} • LAQ ${sub.laqScore}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RoyalBlue,
                                )
                                if (!sub.teacherFeedback.isNullOrBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text("Teacher Feedback: ${sub.teacherFeedback}", style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                                }
                                Spacer(Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = {
                                        sharePlainText(
                                            context,
                                            "Sunsshine Marksheet - ${sub.examTitle}",
                                            "SUNSSHINE ACADEMY MARKSHEET\nStudent: ${sub.studentName} (${sub.studentCode})\n" +
                                                "Exam: ${sub.examTitle}\nScore: ${sub.totalScore}/${sub.maxMarks} ($pct%)\n" +
                                                "MCQ: ${sub.mcqScore} | SAQ: ${sub.saqScore} | LAQ: ${sub.laqScore}\n" +
                                                "Teacher Feedback: ${sub.teacherFeedback.orEmpty()}"
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Export Result Sheet")
                                }
                            }
                        }
                    }
                }

                // TAB 3: AI + CEO DOUBT CLEARING BOX
                3 -> {
                    item {
                        DoubtClearingBoxSection(
                            doubts = data.doubts,
                            askerName = "${activeStudent.fullName} (${activeStudent.studentCode})",
                            askerRole = "STUDENT",
                            isCeoMode = false,
                            aiStreamingDoubtId = aiStreamingDoubtId,
                            aiStreamingText = aiStreamingText,
                            aiError = aiError,
                            onClearAiError = viewModel::clearAiError,
                            onPostDoubt = { subject, question, requestInstantAi ->
                                viewModel.postDoubt(
                                    askedByName = "${activeStudent.fullName} (${activeStudent.studentCode})",
                                    askedByRole = "STUDENT",
                                    subject = subject,
                                    question = question,
                                    requestInstantAi = requestInstantAi,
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

                // TAB 4: CEO MYSTERY GIFT SPIN WHEEL, WALLET, VERIFIABLE CERTIFICATES & FEES
                4 -> {
                    // Gift Wallet Summary Card (CEO-Issued Only — Students Cannot Request Gifts)
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(22.dp),
                            color = RoyalBlueDeep,
                            border = BorderStroke(1.5.dp, GoldenYellow),
                        ) {
                            Column(
                                modifier = Modifier.background(RoyalBlueCardGradient).padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("STUDENT GIFT WALLET", style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                                        Text("${activeStudent.walletPoints} Reward Points", style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                                        Text(
                                            "Gifts & Gift Numbers are created exclusively by CEO ${AcademyConstants.FOUNDER_NAME} for ID ${activeStudent.studentCode}.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PureWhite.copy(alpha = 0.85f),
                                        )
                                    }
                                    Image(
                                        painter = painterResource(id = R.drawable.img_reward_trophy_3d_1796934722841),
                                        contentDescription = "Sunsshine Reward Trophy",
                                        modifier = Modifier.size(64.dp).clip(RoundedCornerShape(14.dp)),
                                        contentScale = ContentScale.Crop,
                                    )
                                }

                                if (activeStudent.badges.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        activeStudent.badges.forEach { badge ->
                                            StatusPill("★ $badge", GoldenAmberSoft, GoldenAmberDeep)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Enter CEO-Provided Gift Number to Unlock Spin Wheel
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            SectionHeading("CEO Mystery Coupons", "Unlock With Gift Number", SunriseOrange)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Got a Gift Number from CEO ${AcademyConstants.FOUNDER_NAME}? Enter it below to load your Mystery Spin Wheel. (Students cannot send gift requests.)",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                OutlinedTextField(
                                    value = giftNumberQuery,
                                    onValueChange = { giftNumberQuery = it.uppercase() },
                                    label = { Text("Gift Number (e.g. SSA-GIFT-2026)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("student_gift_number_input"),
                                )
                                SunriseGradientButton(
                                    text = "Unlock",
                                    enabled = giftNumberQuery.trim().length >= 4,
                                    onClick = {
                                        viewModel.lookupStudentGiftByNumber(
                                            giftNumber = giftNumberQuery.trim(),
                                            expectedStudentCode = activeStudent.studentCode,
                                        ) { found ->
                                            manuallyUnlockedCoupon = found
                                            giftNumberQuery = ""
                                        }
                                    },
                                    testTagName = "student_unlock_gift_btn",
                                )
                            }
                        }
                    }

                    // Active UNSPUN Mystery Spin Wheels assigned to this Student ID
                    if (unspunCoupons.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(Icons.Default.CardGiftcard, contentDescription = null, tint = SunriseOrange, modifier = Modifier.size(28.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("No Unspun Mystery Coupons Yet", style = MaterialTheme.typography.titleSmall, color = RoyalBlueDeep)
                                        Text(
                                            "When CEO ${AcademyConstants.FOUNDER_NAME} issues a Gift Number for ${activeStudent.studentCode}, your Mystery Spin Wheel will appear right here automatically.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        items(unspunCoupons.size, key = { "wheel_${unspunCoupons[it].giftNumber}" }) { idx ->
                            val coupon = unspunCoupons[idx]
                            StudentMysterySpinWheelCard(
                                coupon = coupon,
                                onRevealed = { revealed ->
                                    justRevealedCoupon = revealed
                                    viewModel.revealGiftCouponOnSpin(revealed, activeStudent)
                                    if (manuallyUnlockedCoupon?.giftNumber == revealed.giftNumber) {
                                        manuallyUnlockedCoupon = revealed.copy(status = "REVEALED")
                                    }
                                },
                            )
                        }
                    }

                    // Already Revealed Gift Coupons History
                    if (revealedCoupons.isNotEmpty()) {
                        item { SectionHeading("Unlocked Rewards", "My Revealed Gift Coupons (${revealedCoupons.size})", EmeraldSuccess) }
                        items(revealedCoupons.size, key = { "rev_${revealedCoupons[it].giftNumber}" }) { idx ->
                            val coupon = revealedCoupons[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(coupon.secretGiftName, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                                        Text("Gift #${coupon.giftNumber} • Revealed ${coupon.revealedAtLabel.orEmpty()}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        if (coupon.bonusPoints > 0L) {
                                            Text("+${coupon.bonusPoints} Bonus Points Credited", style = MaterialTheme.typography.labelSmall, color = EmeraldSuccess)
                                        }
                                    }
                                    StatusPill(
                                        text = if (coupon.status == "DELIVERED") "COLLECTED" else "READY TO CLAIM",
                                        containerColor = EmeraldSoft,
                                        contentColor = EmeraldSuccess,
                                    )
                                }
                            }
                        }
                    }

                    // Wallet Transaction History
                    if (studentWallet.isNotEmpty()) {
                        item { SectionHeading("Wallet Ledger", "Reward History", SunriseOrange) }
                        items(studentWallet.size) { idx ->
                            val tx = studentWallet[idx]
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(tx.title, style = MaterialTheme.typography.titleSmall)
                                        Text("${tx.category} • ${tx.status}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                    }
                                    Text(
                                        text = if (tx.pointsDelta >= 0) "+${tx.pointsDelta} pts" else "${tx.pointsDelta} pts",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (tx.pointsDelta >= 0) EmeraldSuccess else SunriseOrangeDark,
                                    )
                                }
                            }
                        }
                    }

                    // Verifiable Certificates
                    item { SectionHeading("Achievements", "Verifiable Certificates (${studentCerts.size})", RoyalBlue) }
                    if (studentCerts.isEmpty()) {
                        item {
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("Certificates issued by Director ${AcademyConstants.FOUNDER_NAME} will appear here.", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                            }
                        }
                    } else {
                        items(studentCerts.size) { idx ->
                            CertificateCardView(cert = studentCerts[idx], showRevokeButton = false)
                        }
                    }

                    // Student Fee Invoices
                    item { SectionHeading("Fee Payments", "Monthly & Course Fees (${studentFees.size})", EmeraldSuccess) }
                    items(studentFees.size) { idx ->
                        val fee = studentFees[idx]
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${fee.monthLabel} — ₹${fee.amount}", style = MaterialTheme.typography.titleMedium)
                                    Text("${fee.feeType.replace("_", " ")} • Receipt ${fee.receiptNumber}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                                StatusPill(
                                    text = fee.status,
                                    containerColor = if (fee.status == "PAID") EmeraldSoft else SunriseOrangeLight,
                                    contentColor = if (fee.status == "PAID") EmeraldSuccess else SunriseOrangeDark,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            if (fee.status == "PENDING") {
                                SunriseGradientButton(
                                    text = "Pay ₹${fee.amount} via Kotak811 UPI / Razorpay",
                                    icon = Icons.Default.Payment,
                                    onClick = { payingFee = fee },
                                    modifier = Modifier.fillMaxWidth(),
                                    testTagName = "student_pay_fee_${fee.id}",
                                )
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        sharePlainText(
                                            context,
                                            "Sunsshine Fee Receipt ${fee.receiptNumber}",
                                            "SUNSSHINE ACADEMY FEE RECEIPT\nReceipt No: ${fee.receiptNumber}\n" +
                                                "Student: ${fee.studentName} (${fee.studentCode})\n" +
                                                "Month: ${fee.monthLabel}\nAmount Paid: ₹${fee.amount}\n" +
                                                "Method: ${fee.paymentMethod} • Ref: ${fee.transactionRef.orEmpty()}"
                                        )
                                    },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Share Digital Receipt")
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }

    // Active Online 80-Mark Exam Dialog with Live Camera Proctoring & Instant App-Switch Alerts
    val examToTake = takingExam
    if (examToTake != null && activeStudent != null) {
        OnlineExamTakerDialog(
            exam = examToTake,
            student = activeStudent,
            onProctorEvent = { alertType, severity, details, switchCount, recordingRef ->
                viewModel.reportProctorEvent(
                    exam = examToTake,
                    student = activeStudent,
                    alertType = alertType,
                    severity = severity,
                    details = details,
                    switchCount = switchCount,
                    recordingFileRef = recordingRef,
                )
            },
            onProctorVideoRecorded = { videoFile, switches ->
                viewModel.uploadProctorRecordingFromFile(
                    exam = examToTake,
                    student = activeStudent,
                    videoFile = videoFile,
                    appSwitchCount = switches,
                )
            },
            onDismiss = { takingExam = null },
            onSubmit = { responses ->
                viewModel.submitExamAttempt(examToTake, activeStudent, responses) {
                    takingExam = null
                }
            },
        )
    }

    // Fee Payment Dialog
    val feeToPay = payingFee
    if (feeToPay != null) {
        FeePaymentDialog(
            fee = feeToPay,
            onDismiss = { payingFee = null },
            onConfirmPayment = { method, ref ->
                viewModel.settleFeePayment(feeToPay, method, ref)
                payingFee = null
            },
        )
    }

    // Celebratory Gift Unlocked Dialog shown immediately after the Mystery Wheel stops
    val unlockedGift = justRevealedCoupon
    if (unlockedGift != null) {
        AlertDialog(
            onDismissRequest = { justRevealedCoupon = null },
            icon = {
                Icon(
                    Icons.Default.CardGiftcard,
                    contentDescription = null,
                    tint = SunriseOrange,
                    modifier = Modifier.size(36.dp),
                )
            },
            title = { Text("Congratulations! Gift Unlocked") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill("GIFT #${unlockedGift.giftNumber}", GoldenAmberSoft, GoldenAmberDeep)
                    Text(
                        text = unlockedGift.secretGiftName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = RoyalBlueDeep,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (unlockedGift.bonusPoints > 0L) {
                        StatusPill("+${unlockedGift.bonusPoints} Bonus Wallet Points Credited!", EmeraldSoft, EmeraldSuccess)
                    }
                    if (!unlockedGift.ceoNote.isNullOrBlank()) {
                        Text(
                            text = "\"${unlockedGift.ceoNote}\"",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkPrimary,
                        )
                    }
                    Text(
                        text = "Assigned to ID ${unlockedGift.studentCode} by ${unlockedGift.issuedBy}. Show this Gift Number at Sunsshine Academy desk to collect your reward.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                }
            },
            confirmButton = {
                SunriseGradientButton(
                    text = "Awesome!",
                    onClick = { justRevealedCoupon = null },
                    testTagName = "gift_unlocked_ok_btn",
                )
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        sharePlainText(
                            context,
                            "Sunsshine Academy Gift Coupon — ${unlockedGift.giftNumber}",
                            "SUNSSHINE ACADEMY VERIFIED GIFT COUPON\n" +
                                "Gift Number: ${unlockedGift.giftNumber}\n" +
                                "Student: ${unlockedGift.studentName} (${unlockedGift.studentCode})\n" +
                                "Unlocked Gift: ${unlockedGift.secretGiftName}\n" +
                                (if (unlockedGift.bonusPoints > 0L) "Bonus Points: +${unlockedGift.bonusPoints} pts\n" else "") +
                                "Issued By: ${unlockedGift.issuedBy}"
                        )
                    },
                ) {
                    Text("Share Slip")
                }
            },
        )
    }

    if (showLinkStudentDialog) {
        LinkStudentAccessDialog(
            currentUserDisplayName = currentUserDisplayName,
            currentUserEmail = currentUserEmail,
            onDismiss = { showLinkStudentDialog = false },
            onConfirm = { req ->
                viewModel.completeStudentPortalLogin(
                    request = req,
                    googleDisplayName = currentUserDisplayName,
                    googleEmail = currentUserEmail,
                    onSuccess = { showLinkStudentDialog = false },
                )
            },
        )
    }
}

@Composable
private fun LinkStudentAccessDialog(
    currentUserDisplayName: String?,
    currentUserEmail: String?,
    onDismiss: () -> Unit,
    onConfirm: (StudentLoginRequest) -> Unit,
) {
    var mode by remember { mutableStateOf(StudentLoginMode.CEO_ID_NAME) }
    var ceoCode by remember { mutableStateOf("") }
    var ceoName by remember { mutableStateOf("") }
    var gmailName by remember { mutableStateOf(currentUserDisplayName.orEmpty()) }
    var classLevel by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Student Portal Login / Link ID") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == StudentLoginMode.CEO_ID_NAME,
                        onClick = { mode = StudentLoginMode.CEO_ID_NAME },
                        label = { Text("CEO ID & Name") },
                    )
                    FilterChip(
                        selected = mode == StudentLoginMode.NEW_GMAIL,
                        onClick = { mode = StudentLoginMode.NEW_GMAIL },
                        label = { Text("My Gmail") },
                    )
                }

                if (mode == StudentLoginMode.CEO_ID_NAME) {
                    Text(
                        "Enter the Student ID number and Full Name provided by CEO ${AcademyConstants.FOUNDER_NAME}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary,
                    )
                    OutlinedTextField(
                        value = ceoCode,
                        onValueChange = { ceoCode = it.uppercase() },
                        label = { Text("CEO Student ID (e.g. SSA-2026-101)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_ceo_id_input"),
                    )
                    OutlinedTextField(
                        value = ceoName,
                        onValueChange = { ceoName = it },
                        label = { Text("Student Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("dialog_ceo_name_input"),
                    )
                } else {
                    Text(
                        "Signed-in Gmail: ${currentUserEmail ?: "Active Google Account"}. We will auto-generate your Student ID.",
                        style = MaterialTheme.typography.bodySmall,
                        color = RoyalBlue,
                    )
                    OutlinedTextField(
                        value = gmailName,
                        onValueChange = { gmailName = it },
                        label = { Text("Your Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = classLevel,
                            onValueChange = { classLevel = it },
                            label = { Text("Class") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = board,
                            onValueChange = { board = it },
                            label = { Text("Board") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = {
            val canSubmit = if (mode == StudentLoginMode.CEO_ID_NAME) {
                ceoCode.trim().length >= 3 && ceoName.trim().length >= 2
            } else {
                gmailName.trim().length >= 2 || !currentUserEmail.isNullOrBlank()
            }
            SunriseGradientButton(
                text = if (mode == StudentLoginMode.CEO_ID_NAME) "Verify & Open" else "Activate Profile",
                enabled = canSubmit,
                onClick = {
                    onConfirm(
                        if (mode == StudentLoginMode.CEO_ID_NAME) {
                            StudentLoginRequest(
                                mode = StudentLoginMode.CEO_ID_NAME,
                                studentCode = ceoCode.trim(),
                                studentName = ceoName.trim(),
                                classLevel = classLevel.trim(),
                                board = board.trim(),
                            )
                        } else {
                            StudentLoginRequest(
                                mode = StudentLoginMode.NEW_GMAIL,
                                studentName = gmailName.trim(),
                                classLevel = classLevel.trim(),
                                board = board.trim(),
                            )
                        }
                    )
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
