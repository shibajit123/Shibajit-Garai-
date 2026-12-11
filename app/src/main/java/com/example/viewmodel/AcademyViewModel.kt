package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.*
import com.example.ui.components.MAX_CLOUD_VIDEO_BYTES
import com.example.ui.components.decodeBase64ChunksToBytes
import com.example.ui.components.encodeBytesToBase64Chunks
import com.example.ui.components.extractVideoFileMetadata
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class AcademyViewModel(
    private val repository: AcademyRepository,
    private val currentUserId: String,
    initialPortal: PortalRole = PortalRole.STUDENT,
    private val doubtAiService: DoubtAiService = DoubtAiService(),
    private val examAiService: ExamAiService = ExamAiService(),
) : ViewModel() {

    private val _selectedPortal = MutableStateFlow(initialPortal)
    val selectedPortal: StateFlow<PortalRole> = _selectedPortal.asStateFlow()

    private val _selectedStudentId = MutableStateFlow<String?>(null)
    val selectedStudentId: StateFlow<String?> = _selectedStudentId.asStateFlow()

    private val _selectedTeacherId = MutableStateFlow<String?>(null)
    val selectedTeacherId: StateFlow<String?> = _selectedTeacherId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiStreamingDoubtId = MutableStateFlow<String?>(null)
    val aiStreamingDoubtId: StateFlow<String?> = _aiStreamingDoubtId.asStateFlow()

    private val _aiStreamingText = MutableStateFlow("")
    val aiStreamingText: StateFlow<String> = _aiStreamingText.asStateFlow()

    private val _aiError = MutableStateFlow<String?>(null)
    val aiError: StateFlow<String?> = _aiError.asStateFlow()

    private val _aiGeneratingPaper = MutableStateFlow(false)
    val aiGeneratingPaper: StateFlow<Boolean> = _aiGeneratingPaper.asStateFlow()

    private val _examAiError = MutableStateFlow<String?>(null)
    val examAiError: StateFlow<String?> = _examAiError.asStateFlow()

    private val _isCeoUser = MutableStateFlow(false)
    val isCeoUser: StateFlow<Boolean> = _isCeoUser.asStateFlow()

    val signedInUserId: String
        get() = currentUserId

    private val _activeChatPartner = MutableStateFlow<StudentPublicProfile?>(null)
    val activeChatPartner: StateFlow<StudentPublicProfile?> = _activeChatPartner.asStateFlow()

    private val _activeChatMyPeerId = MutableStateFlow<String?>(null)

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _isSendingChatMessage = MutableStateFlow(false)
    val isSendingChatMessage: StateFlow<Boolean> = _isSendingChatMessage.asStateFlow()

    private val _chatRetryNonce = MutableStateFlow(0)

    init {
        viewModelScope.launch {
            _isBusy.value = true
            val ceo = repository.isCurrentUserCeo()
            _isCeoUser.value = ceo
            val safeInitial = if (initialPortal == PortalRole.CEO && !ceo) PortalRole.STUDENT else initialPortal
            _selectedPortal.value = safeInitial
            val res = repository.ensureWorkspaceInitialized(safeInitial)
            res.onFailure { err ->
                _statusBanner.value = "Sync note: ${err.localizedMessage ?: "Please check connection."}"
            }
            _isBusy.value = false
        }
    }

    private val coreGroupFlow = combine(
        repository.observeProfile(currentUserId),
        repository.observeCourses(currentUserId),
        repository.observeStudents(currentUserId),
        repository.observeTeachers(currentUserId),
        repository.observeExams(currentUserId),
    ) { profile, courses, students, teachers, exams ->
        CoreBundle(profile, courses, students, teachers, exams)
    }

    private val academicGroupFlow = combine(
        repository.observeSubmissions(currentUserId),
        repository.observeAttendance(currentUserId),
        repository.observeFees(currentUserId),
        repository.observeMaterials(currentUserId),
        repository.observeCertificates(currentUserId),
    ) { submissions, attendance, fees, materials, certificates ->
        AcademicBundle(submissions, attendance, fees, materials, certificates)
    }

    private val opsGroupFlow = combine(
        repository.observeWalletLogs(currentUserId),
        repository.observeAnnouncements(currentUserId),
        repository.observeEnquiries(currentUserId),
        repository.observeDoubts(currentUserId),
        repository.observeProctorAlerts(currentUserId),
    ) { walletLogs, announcements, enquiries, doubts, proctorAlerts ->
        OpsBundle(walletLogs, announcements, enquiries, doubts, proctorAlerts)
    }

    val workspaceState: StateFlow<UiState<AcademyWorkspaceData>> = combine(
        coreGroupFlow,
        academicGroupFlow,
        opsGroupFlow,
        repository.observeAuditLogs(currentUserId),
    ) { core, acad, ops, auditLogs ->
        UiState.Success(
            AcademyWorkspaceData(
                profile = core.profile,
                courses = core.courses.sortedBy { it.category },
                students = core.students.sortedBy { it.studentCode },
                teachers = core.teachers.sortedBy { it.teacherCode },
                exams = core.exams.sortedByDescending { it.createdAt?.seconds ?: 0L },
                submissions = acad.submissions.sortedByDescending { it.createdAt?.seconds ?: 0L },
                attendance = acad.attendance.sortedByDescending { it.createdAt?.seconds ?: 0L },
                fees = acad.fees.sortedByDescending { it.createdAt?.seconds ?: 0L },
                materials = acad.materials.sortedByDescending { it.createdAt?.seconds ?: 0L },
                certificates = acad.certificates.sortedByDescending { it.createdAt?.seconds ?: 0L },
                walletLogs = ops.walletLogs.sortedByDescending { it.createdAt?.seconds ?: 0L },
                announcements = ops.announcements.sortedWith(
                    compareByDescending<AnnouncementRecord> { it.pinned }
                        .thenByDescending { it.createdAt?.seconds ?: 0L }
                ),
                enquiries = ops.enquiries.sortedByDescending { it.createdAt?.seconds ?: 0L },
                doubts = ops.doubts.sortedByDescending { it.createdAt?.seconds ?: 0L },
                proctorAlerts = ops.proctorAlerts.sortedByDescending { it.createdAt?.seconds ?: 0L },
                auditLogs = auditLogs.sortedByDescending { it.createdAt?.seconds ?: 0L },
            )
        ) as UiState<AcademyWorkspaceData>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing Sunsshine workspace", rootError)
        emit(UiState.Error(rootError.message ?: "Unable to sync Sunsshine Academy data."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading,
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val giftCoupons: StateFlow<List<GiftCouponRecord>> = combine(
        _isCeoUser,
        workspaceState.map { state ->
            (state as? UiState.Success)?.data?.profile?.linkedStudentCode.orEmpty()
        }.distinctUntilChanged(),
    ) { isCeo, linkedStudentCode ->
        isCeo to linkedStudentCode
    }.flatMapLatest { (isCeo, linkedStudentCode) ->
        when {
            isCeo -> repository.observeAllGiftCoupons()
            linkedStudentCode.length >= 3 -> repository.observeGiftCouponsForStudent(linkedStudentCode)
            else -> flowOf(emptyList())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    val studentPublicProfiles: StateFlow<List<StudentPublicProfile>> =
        repository.observeStudentPublicProfiles().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val academyShowcasePosts: StateFlow<List<AcademyShowcasePost>> =
        repository.observeAcademyShowcasePosts().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    val pdfNotes: StateFlow<List<PdfNoteRecord>> =
        repository.observeAcademyPdfNotes().stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val proctorRecordings: StateFlow<List<ProctorRecordingRecord>> =
        _isCeoUser.flatMapLatest { isCeo ->
            repository.observeProctorRecordings(isCeo = isCeo)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList(),
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val chatMessages: StateFlow<List<StudentChatMessage>> = combine(
        _activeChatPartner,
        _activeChatMyPeerId,
        _chatRetryNonce,
        workspaceState.map { state ->
            val data = (state as? UiState.Success)?.data
            val profile = data?.profile
            val peerFromProfile = profile?.linkedPeerId?.takeIf { it.isNotBlank() }
            if (peerFromProfile != null) {
                peerFromProfile
            } else {
                val code = profile?.linkedStudentCode
                    ?: data?.students?.firstOrNull()?.studentCode
                if (!code.isNullOrBlank()) AcademyRepository.peerIdForStudentCode(code) else ""
            }
        }.distinctUntilChanged(),
    ) { partner, explicitMyPeer, retryNonce, fallbackMyPeer ->
        Triple(partner, explicitMyPeer?.takeIf { it.isNotBlank() } ?: fallbackMyPeer, retryNonce)
    }.flatMapLatest { (partner, myPeerId, _) ->
        _chatError.value = null
        if (partner != null && myPeerId.isNotBlank() && myPeerId != partner.peerId) {
            repository.observeStudentChatMessages(
                myPeerId = myPeerId,
                partnerPeerId = partner.peerId,
                onError = { err -> _chatError.value = err },
            )
        } else {
            flowOf(emptyList())
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = emptyList(),
    )

    fun openChatWith(myPeerId: String, partner: StudentPublicProfile) {
        if (myPeerId.isBlank() || myPeerId == partner.peerId) {
            _statusBanner.value = "Please pick another classmate to start chatting."
            return
        }
        _chatError.value = null
        _activeChatMyPeerId.value = myPeerId
        _activeChatPartner.value = partner
    }

    fun updateActiveChatMyPeerId(myPeerId: String) {
        if (myPeerId.isBlank()) return
        if (_activeChatPartner.value?.peerId == myPeerId) {
            _activeChatPartner.value = null
        }
        if (_activeChatMyPeerId.value != myPeerId) {
            _activeChatMyPeerId.value = myPeerId
        }
    }

    fun retryChatListener() {
        _chatError.value = null
        _chatRetryNonce.value += 1
    }

    fun syncStudentChatProfiles() {
        viewModelScope.launch {
            repository.syncWorkspaceStudentsToPublicProfiles()
                .onSuccess { count ->
                    _statusBanner.value = if (count > 0) {
                        "Classmate directory synced ($count profiles)."
                    } else {
                        "Classmate directory refreshed."
                    }
                }
                .onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Unable to sync classmates."
                }
        }
    }

    fun closeChat() {
        _chatError.value = null
        _activeChatPartner.value = null
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun switchPortal(portal: PortalRole) {
        if (!_isCeoUser.value && portal != _selectedPortal.value) {
            _statusBanner.value = "Access restricted: Only CEO can switch across role portals."
            return
        }
        _selectedPortal.value = portal
        viewModelScope.launch {
            repository.updatePortalView(portal)
        }
    }

    fun showStatusMessage(message: String) {
        _statusBanner.value = message
    }

    fun selectStudent(studentId: String) {
        _selectedStudentId.value = studentId
    }

    fun selectTeacher(teacherId: String) {
        _selectedTeacherId.value = teacherId
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = block()
            result.onSuccess {
                _statusBanner.value = successMessage
            }.onFailure { err ->
                _statusBanner.value = "Action failed: ${err.localizedMessage ?: "Please check inputs."}"
            }
            _isBusy.value = false
        }
    }

    fun reseedDemoData() = runMutation("Demo dataset refreshed in Cloud Firestore!") {
        repository.seedDemoWorkspace()
    }

    fun addCourse(
        title: String,
        category: String,
        boardOrLevel: String,
        duration: String,
        monthlyFee: Long,
        registrationFee: Long,
        teacherName: String,
        description: String?,
    ) = runMutation("Course \"$title\" added!") {
        repository.addCourse(title, category, boardOrLevel, duration, monthlyFee, registrationFee, teacherName, description)
    }

    fun toggleCourseActive(courseId: String, active: Boolean) =
        runMutation(if (active) "Course activated" else "Course deactivated") {
            repository.toggleCourseActive(courseId, active)
        }

    fun addStudent(
        fullName: String,
        classLevel: String,
        board: String,
        batchName: String,
        guardianName: String,
        guardianPhone: String,
        monthlyFeeAmount: Long,
        enrolledCourses: List<String>,
        assignedTeacherId: String? = null,
        studentEmail: String? = null,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addStudent(
                fullName = fullName,
                classLevel = classLevel,
                board = board,
                batchName = batchName,
                guardianName = guardianName,
                guardianPhone = guardianPhone,
                monthlyFeeAmount = monthlyFeeAmount,
                enrolledCourses = enrolledCourses,
                assignedTeacherId = assignedTeacherId,
                studentEmail = studentEmail,
            ).onSuccess { code ->
                _statusBanner.value = "Student $fullName enrolled! CEO Login ID: $code"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to enroll student."
            }
            _isBusy.value = false
        }
    }

    fun completeStudentPortalLogin(
        request: StudentLoginRequest,
        googleDisplayName: String?,
        googleEmail: String?,
        onSuccess: (StudentRecord) -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.activateStudentPortalProfile(
                request = request,
                googleDisplayName = googleDisplayName,
                googleEmail = googleEmail,
            ).onSuccess { (student, message) ->
                _selectedStudentId.value = student.id
                if (!_isCeoUser.value) {
                    _selectedPortal.value = PortalRole.STUDENT
                }
                _statusBanner.value = message
                onSuccess(student)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Unable to verify Student ID & Name."
                _statusBanner.value = msg
                onError(msg)
            }
            _isBusy.value = false
        }
    }

    fun completeTeacherPortalLogin(
        teacherCode: String,
        teacherName: String,
        onSuccess: (TeacherRecord) -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.activateTeacherPortalProfile(teacherCode, teacherName)
                .onSuccess { (teacher, message) ->
                    _selectedTeacherId.value = teacher.id
                    if (!_isCeoUser.value) {
                        _selectedPortal.value = PortalRole.TEACHER
                    }
                    _statusBanner.value = message
                    onSuccess(teacher)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to verify Teacher ID & Name."
                    _statusBanner.value = msg
                    onError(msg)
                }
            _isBusy.value = false
        }
    }

    fun completeParentPortalLogin(
        studentCode: String,
        childName: String,
        googleEmail: String?,
        onSuccess: (StudentRecord) -> Unit = {},
        onError: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.activateParentPortalProfile(studentCode, childName, googleEmail)
                .onSuccess { (child, message) ->
                    _selectedStudentId.value = child.id
                    if (!_isCeoUser.value) {
                        _selectedPortal.value = PortalRole.PARENT
                    }
                    _statusBanner.value = message
                    onSuccess(child)
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Unable to verify Child Student ID & Name."
                    _statusBanner.value = msg
                    onError(msg)
                }
            _isBusy.value = false
        }
    }

    fun removeStudent(studentId: String, studentName: String) =
        runMutation("Removed student $studentName") {
            repository.removeStudent(studentId, studentName)
        }

    fun addTeacher(
        fullName: String,
        specialization: String,
        assignedBatches: List<String>,
        phone: String,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.addTeacher(fullName, specialization, assignedBatches, phone)
                .onSuccess { code -> _statusBanner.value = "Faculty $fullName added ($code)" }
                .onFailure { err -> _statusBanner.value = err.localizedMessage ?: "Failed to add teacher." }
            _isBusy.value = false
        }
    }

    fun updateTeacherPermissions(
        teacherId: String,
        canCreateExams: Boolean,
        canGradeExams: Boolean,
        canPublishNotices: Boolean,
        canUploadMaterials: Boolean,
    ) = runMutation("Teacher permissions updated") {
        repository.updateTeacherPermissions(teacherId, canCreateExams, canGradeExams, canPublishNotices, canUploadMaterials)
    }

    fun clearExamAiError() {
        _examAiError.value = null
    }

    fun generateAiQuestionPaper(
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
    ) {
        viewModelScope.launch {
            _aiGeneratingPaper.value = true
            _examAiError.value = null
            try {
                val paper = examAiService.generateQuestionPaper(
                    subject = subject,
                    topic = topic,
                    classLevel = classLevel,
                    board = board,
                    difficulty = difficulty,
                    mcqMarks = mcqMarks,
                    trueFalseMarks = trueFalseMarks,
                    saqMarks = saqMarks,
                    laqMarks = laqMarks,
                    extraInstructions = extraInstructions,
                )
                onGenerated(paper)
                _statusBanner.value = "AI generated ${paper.questions.size} questions (${mcqMarks + trueFalseMarks + saqMarks + laqMarks} marks)!"
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Log.e(TAG, "AI exam paper generation timed out", e)
                _examAiError.value = "AI paper generator timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI exam paper generation failed", e)
                _examAiError.value = e.localizedMessage ?: "Failed to generate AI question paper."
            } finally {
                _aiGeneratingPaper.value = false
            }
        }
    }

    fun createExam(
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        examDate: String,
        durationMinutes: Long,
        mcqMarks: Long,
        saqMarks: Long,
        laqMarks: Long,
        pdfQuestionUrl: String?,
        questions: List<ExamQuestion>,
        createdBy: String,
        targetMode: String = "ALL",
        targetStudentIds: List<String> = emptyList(),
        targetStudentNames: List<String> = emptyList(),
        proctoringEnabled: Boolean = true,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createExam(
                title = title,
                subject = subject,
                classLevel = classLevel,
                batchName = batchName,
                examDate = examDate,
                durationMinutes = durationMinutes,
                mcqMarks = mcqMarks,
                saqMarks = saqMarks,
                laqMarks = laqMarks,
                pdfQuestionUrl = pdfQuestionUrl,
                questions = questions,
                createdBy = createdBy,
                targetMode = targetMode,
                targetStudentIds = targetStudentIds,
                targetStudentNames = targetStudentNames,
                proctoringEnabled = proctoringEnabled,
            ).onSuccess { code ->
                _statusBanner.value = "80-Mark Exam published ($code) • Target: $targetMode!"
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not publish exam."
            }
            _isBusy.value = false
        }
    }

    fun reportProctorEvent(
        exam: ExamRecord,
        student: StudentRecord,
        alertType: String,
        severity: String,
        details: String,
        switchCount: Long = 0L,
        recordingFileRef: String? = null,
    ) {
        viewModelScope.launch {
            repository.reportProctorEvent(
                exam = exam,
                student = student,
                alertType = alertType,
                severity = severity,
                details = details,
                switchCount = switchCount,
                recordingFileRef = recordingFileRef,
            )
        }
    }

    fun acknowledgeProctorAlert(alertId: String, actorName: String) =
        runMutation("Proctoring alert acknowledged") {
            repository.acknowledgeProctorAlert(alertId, actorName)
        }

    fun submitExamAttempt(
        exam: ExamRecord,
        student: StudentRecord,
        responsesByQid: Map<String, String>,
        onCompleted: (Long) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitStudentExam(exam, student, responsesByQid)
                .onSuccess { mcqScore ->
                    _statusBanner.value = "Exam submitted! Auto-graded MCQ: $mcqScore marks. Awaiting SAQ/LAQ evaluation."
                    onCompleted(mcqScore)
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to submit exam."
                }
            _isBusy.value = false
        }
    }

    fun evaluateSubmission(
        submission: ExamSubmissionRecord,
        saqScore: Long,
        laqScore: Long,
        feedback: String,
        publish: Boolean,
    ) = runMutation(if (publish) "Result published (${submission.mcqScore + saqScore + laqScore}/80)!" else "Evaluation saved!") {
        repository.evaluateAndPublishSubmission(submission, saqScore, laqScore, feedback, publish)
    }

    fun markAttendance(student: StudentRecord, status: String, markedBy: String) =
        runMutation("${student.fullName} marked $status") {
            repository.markAttendance(student, status, markedBy)
        }

    fun createFeeInvoice(student: StudentRecord, feeType: String, monthLabel: String, amount: Long) =
        runMutation("Fee invoice created for ${student.fullName}") {
            repository.createFeeInvoice(student, feeType, monthLabel, amount)
        }

    fun settleFeePayment(fee: FeeRecord, paymentMethod: String, transactionRef: String) =
        runMutation("Payment verified! Receipt ${fee.receiptNumber} generated.") {
            repository.settleFeePayment(fee, paymentMethod, transactionRef)
        }

    fun addStudyMaterial(
        title: String,
        materialType: String,
        subject: String,
        batchName: String,
        urlOrRef: String,
        summary: String?,
        uploadedBy: String,
        dueDateLabel: String?,
    ) = runMutation("Published study material: $title") {
        repository.addStudyMaterial(title, materialType, subject, batchName, urlOrRef, summary, uploadedBy, dueDateLabel)
    }

    fun issueCertificate(student: StudentRecord, courseName: String, marksObtained: Long, maxMarks: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.issueCertificate(student, courseName, marksObtained, maxMarks)
                .onSuccess { certNo ->
                    _statusBanner.value = "Verifiable Certificate $certNo issued to ${student.fullName}!"
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to issue certificate."
                }
            _isBusy.value = false
        }
    }

    fun revokeCertificate(cert: CertificateRecord) = runMutation("Certificate ${cert.certificateNumber} revoked") {
        repository.revokeCertificate(cert.id, cert.certificateNumber)
    }

    fun awardWalletPoints(student: StudentRecord, points: Long, category: String, title: String, note: String?) =
        runMutation("Awarded +$points Gift Wallet pts to ${student.fullName}!") {
            repository.awardWalletPoints(student, points, category, title, note)
        }

    fun createCeoGiftCoupon(
        studentCode: String,
        studentName: String,
        customGiftNumber: String?,
        secretGiftName: String,
        bonusPoints: Long,
        ceoNote: String?,
        onCreated: (String) -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.createCeoGiftCoupon(
                studentCode = studentCode,
                studentName = studentName,
                customGiftNumber = customGiftNumber,
                secretGiftName = secretGiftName,
                bonusPoints = bonusPoints,
                ceoNote = ceoNote,
            ).onSuccess { giftNumber ->
                _statusBanner.value = "Mystery Gift #$giftNumber created for $studentCode! Share the Gift Number — prize stays hidden until student spins."
                onCreated(giftNumber)
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to create Gift Number."
            }
            _isBusy.value = false
        }
    }

    fun lookupStudentGiftByNumber(
        giftNumber: String,
        expectedStudentCode: String,
        onFound: (GiftCouponRecord) -> Unit,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.lookupGiftCouponByNumber(giftNumber, expectedStudentCode)
                .onSuccess { coupon ->
                    onFound(coupon)
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Gift Number not found for your Student ID."
                }
            _isBusy.value = false
        }
    }

    fun revealGiftCouponOnSpin(coupon: GiftCouponRecord, activeStudent: StudentRecord?) {
        viewModelScope.launch {
            repository.revealGiftCouponOnSpin(coupon, activeStudent)
                .onSuccess {
                    _statusBanner.value = "Gift #${coupon.giftNumber} unlocked! Show this coupon at Sunsshine Academy desk."
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Could not save spin result."
                }
        }
    }

    fun updateGiftCouponStatusAsCeo(giftNumber: String, newStatus: String) =
        runMutation("Gift #$giftNumber marked $newStatus") {
            repository.updateGiftCouponStatusAsCeo(giftNumber, newStatus)
        }

    fun publishAnnouncement(
        title: String,
        body: String,
        category: String,
        targetAudience: String,
        publishedBy: String,
        pinned: Boolean,
    ) = runMutation("Announcement published to $targetAudience!") {
        repository.publishAnnouncement(title, body, category, targetAudience, publishedBy, pinned)
    }

    fun submitEnquiry(
        applicantName: String,
        phone: String,
        email: String?,
        interestedProgramme: String,
        classLevel: String,
        message: String?,
    ) = runMutation("Admission enquiry submitted! Sunsshine team will contact you shortly.") {
        repository.submitEnquiry(applicantName, phone, email, interestedProgramme, classLevel, message)
    }

    fun updateEnquiryStatus(enquiryId: String, status: String) =
        runMutation("Enquiry status updated to $status") {
            repository.updateEnquiryStatus(enquiryId, status)
        }

    // --- DOUBT CLEARING BOX (AI + CEO) ---
    fun clearAiError() {
        _aiError.value = null
    }

    fun postDoubt(
        askedByName: String,
        askedByRole: String,
        subject: String,
        question: String,
        requestInstantAi: Boolean,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _aiError.value = null
            val created = repository.createDoubt(askedByName, askedByRole, subject, question)
            created.onSuccess { doubtId ->
                _statusBanner.value = if (requestInstantAi) {
                    "Doubt posted! Generating AI explanation..."
                } else {
                    "Doubt posted for AI & CEO Shibajit Garai!"
                }
                if (requestInstantAi) {
                    generateAiAnswerForDoubt(
                        doubtId = doubtId,
                        subject = subject,
                        askedByRole = askedByRole,
                        question = question,
                        hasCeoAnswer = false,
                    )
                }
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Failed to post doubt."
            }
            _isBusy.value = false
        }
    }

    fun generateAiAnswerForDoubt(
        doubtId: String,
        subject: String,
        askedByRole: String,
        question: String,
        hasCeoAnswer: Boolean,
    ) {
        viewModelScope.launch {
            _aiStreamingDoubtId.value = doubtId
            _aiStreamingText.value = ""
            _aiError.value = null
            try {
                val answer = doubtAiService.streamDoubtAnswer(
                    subject = subject,
                    askerRole = askedByRole,
                    question = question,
                    onPartialText = { partial -> _aiStreamingText.value = partial },
                )
                if (answer.isNotBlank()) {
                    repository.saveAiDoubtAnswer(doubtId, answer, hasCeoAnswer)
                        .onSuccess { _statusBanner.value = "AI Tutor answered the doubt!" }
                        .onFailure { err -> _aiError.value = err.localizedMessage ?: "Failed to save AI answer." }
                } else {
                    _aiError.value = "AI Tutor returned an empty response. Please try again."
                }
            } catch (e: kotlinx.coroutines.TimeoutCancellationException) {
                Log.e(TAG, "AI doubt answer timed out", e)
                _aiError.value = "AI Tutor timed out. Please tap Ask AI again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI doubt answer failed", e)
                _aiError.value = e.localizedMessage ?: "AI Tutor failed to answer."
            } finally {
                _aiStreamingDoubtId.value = null
                _aiStreamingText.value = ""
            }
        }
    }

    fun answerDoubtAsCeo(doubtId: String, ceoReply: String) =
        runMutation("CEO reply published to the Doubt Box!") {
            repository.saveCeoDoubtAnswer(doubtId, ceoReply)
        }

    // --- STUDENT PROFILE PHOTO (DP) & NAME-ONLY STUDENT CHAT ---

    fun updateStudentDp(student: StudentRecord, dpBase64: String) =
        runMutation("Profile photo (DP) updated! Visible to CEO & classmates.") {
            repository.updateStudentDp(student, dpBase64)
        }

    fun sendStudentChatMessage(
        me: StudentRecord,
        myDpBase64: String?,
        partner: StudentPublicProfile,
        text: String?,
        imageBase64: String?,
        onSent: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isSendingChatMessage.value = true
            _chatError.value = null
            repository.sendStudentChatMessage(
                me = me,
                myDpBase64 = myDpBase64,
                partner = partner,
                text = text,
                imageBase64 = imageBase64,
            ).onSuccess {
                onSent()
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Could not send message."
                _chatError.value = msg
                _statusBanner.value = msg
            }
            _isSendingChatMessage.value = false
        }
    }

    fun deleteStudentChatMessage(roomId: String, messageId: String) =
        runMutation("Message deleted") {
            repository.deleteStudentChatMessage(roomId, messageId)
        }

    // --- UNIVERSAL DELETE ACTIONS ACROSS PORTALS & SECTIONS ---

    fun deleteCourse(courseId: String, title: String) =
        runMutation("Deleted course \"$title\"") {
            repository.deleteCourse(courseId, title)
        }

    fun deleteTeacher(teacherId: String, fullName: String) =
        runMutation("Removed teacher $fullName") {
            repository.deleteTeacher(teacherId, fullName)
        }

    fun deleteExam(examId: String, title: String) =
        runMutation("Deleted exam \"$title\"") {
            repository.deleteExam(examId, title)
        }

    fun deleteSubmission(submissionId: String, studentName: String) =
        runMutation("Deleted exam submission for $studentName") {
            repository.deleteSubmission(submissionId, studentName)
        }

    fun deleteAttendance(attendanceId: String, studentName: String) =
        runMutation("Deleted attendance entry for $studentName") {
            repository.deleteAttendance(attendanceId, studentName)
        }

    fun deleteFee(feeId: String, receiptNumber: String) =
        runMutation("Deleted fee invoice $receiptNumber") {
            repository.deleteFee(feeId, receiptNumber)
        }

    fun deleteMaterial(materialId: String, title: String) =
        runMutation("Deleted study material \"$title\"") {
            repository.deleteMaterial(materialId, title)
        }

    fun deleteCertificate(certId: String, certNumber: String) =
        runMutation("Deleted certificate $certNumber") {
            repository.deleteCertificate(certId, certNumber)
        }

    fun deleteWalletLog(logId: String, title: String) =
        runMutation("Deleted wallet log \"$title\"") {
            repository.deleteWalletLog(logId, title)
        }

    fun deleteGiftCoupon(giftNumber: String) =
        runMutation("Deleted Gift #$giftNumber") {
            repository.deleteGiftCoupon(giftNumber)
        }

    fun deleteAnnouncement(noticeId: String, title: String) =
        runMutation("Deleted announcement \"$title\"") {
            repository.deleteAnnouncement(noticeId, title)
        }

    fun deleteEnquiry(enquiryId: String, applicantName: String) =
        runMutation("Deleted enquiry from $applicantName") {
            repository.deleteEnquiry(enquiryId, applicantName)
        }

    fun deleteDoubt(doubtId: String) =
        runMutation("Doubt removed") {
            repository.deleteDoubt(doubtId)
        }

    fun deleteProctorAlert(alertId: String) =
        runMutation("Proctor alert deleted") {
            repository.deleteProctorAlert(alertId)
        }

    // --- CEO FRONT-PAGE SHOWCASE GALLERY ---

    fun publishShowcasePost(
        title: String,
        comment: String,
        category: String,
        studentHighlightName: String?,
        resultHighlight: String?,
        eventDateLabel: String?,
        imagesBase64: List<String>,
        pinned: Boolean,
        onPublished: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishAcademyShowcasePost(
                title = title,
                comment = comment,
                category = category,
                studentHighlightName = studentHighlightName,
                resultHighlight = resultHighlight,
                eventDateLabel = eventDateLabel,
                imagesBase64 = imagesBase64,
                pinned = pinned,
            ).onSuccess {
                _statusBanner.value = "Published \"$title\" (${imagesBase64.size} photo(s)) to the Academy Front Page!"
                onPublished()
            }.onFailure { err ->
                _statusBanner.value = err.localizedMessage ?: "Could not publish front-page post."
            }
            _isBusy.value = false
        }
    }

    fun toggleShowcasePostPinned(postId: String, pinned: Boolean) =
        runMutation(if (pinned) "Post pinned to top of Front Page" else "Post unpinned") {
            repository.toggleShowcasePostPinned(postId, pinned)
        }

    fun deleteShowcasePost(postId: String, title: String) =
        runMutation("Deleted Front Page post \"$title\"") {
            repository.deleteAcademyShowcasePost(postId, title)
        }

    // --- CLOUD SHARED PDF STUDY NOTES ---

    fun uploadPdfNote(
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        fileName: String,
        pdfBytes: ByteArray,
        summary: String?,
        uploadedBy: String,
        onUploaded: () -> Unit = {},
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val chunks = withContext(Dispatchers.Default) {
                    encodeBytesToBase64Chunks(pdfBytes)
                }
                repository.uploadAcademyPdfNote(
                    title = title,
                    subject = subject,
                    classLevel = classLevel,
                    batchName = batchName,
                    fileName = fileName,
                    fileSizeBytes = pdfBytes.size.toLong(),
                    chunksBase64 = chunks,
                    summary = summary,
                    uploadedBy = uploadedBy,
                ).onSuccess {
                    _statusBanner.value = "PDF \"$title\" shared to Cloud! Students can now view & download it."
                    onUploaded()
                }.onFailure { err ->
                    _statusBanner.value = err.localizedMessage ?: "Failed to upload PDF note."
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    suspend fun fetchPdfNoteBytes(
        note: PdfNoteRecord,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Result<ByteArray> {
        return repository.downloadAcademyPdfChunks(note.id, note.chunkCount, onProgress).mapCatching { chunks ->
            withContext(Dispatchers.Default) {
                decodeBase64ChunksToBytes(chunks)
            }
        }
    }

    fun deletePdfNote(note: PdfNoteRecord) =
        runMutation("Deleted PDF note \"${note.title}\"") {
            repository.deleteAcademyPdfNote(note)
        }

    // --- CLOUD EXAM PROCTORING VIDEO RECORDINGS ---

    fun uploadProctorRecordingFromFile(
        exam: ExamRecord,
        student: StudentRecord,
        videoFile: File,
        appSwitchCount: Long,
    ) {
        viewModelScope.launch {
            try {
                if (!videoFile.exists() || videoFile.length() < 100L) {
                    Log.w(TAG, "Skipping cloud upload: proctor video file missing or empty (${videoFile.name})")
                    return@launch
                }
                _statusBanner.value = "Uploading exam camera video to Cloud for CEO verification..."
                val metadata = extractVideoFileMetadata(videoFile)
                val rawBytes = withContext(Dispatchers.IO) {
                    val bytes = videoFile.readBytes()
                    if (bytes.size <= MAX_CLOUD_VIDEO_BYTES) bytes else bytes.copyOf(MAX_CLOUD_VIDEO_BYTES)
                }
                val chunks = withContext(Dispatchers.Default) {
                    encodeBytesToBase64Chunks(rawBytes)
                }
                repository.uploadProctorRecording(
                    exam = exam,
                    student = student,
                    fileName = videoFile.name,
                    fileSizeBytes = rawBytes.size.toLong(),
                    durationSeconds = metadata.durationSeconds,
                    appSwitchCount = appSwitchCount,
                    thumbnailBase64 = metadata.thumbnailBase64,
                    chunksBase64 = chunks,
                ).onSuccess {
                    _statusBanner.value = "Exam video saved to Cloud! CEO ${AcademyConstants.FOUNDER_NAME} can now verify it."
                }.onFailure { err ->
                    Log.e(TAG, "Cloud proctor video upload failed", err)
                    _statusBanner.value = "Proctor video cloud sync note: ${err.localizedMessage ?: "Please check connection."}"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error uploading proctor video", e)
            }
        }
    }

    suspend fun downloadProctorRecordingToCache(
        context: Context,
        recording: ProctorRecordingRecord,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Result<File> {
        val playbackDir = File(context.cacheDir, "proctor_playback").apply { mkdirs() }
        val cachedFile = File(playbackDir, "${recording.id}.mp4")
        if (cachedFile.exists() && cachedFile.length() == recording.fileSizeBytes && cachedFile.length() > 100L) {
            onProgress(recording.chunkCount.coerceAtLeast(1), recording.chunkCount.coerceAtLeast(1))
            return Result.success(cachedFile)
        }
        return repository.downloadProctorRecordingChunks(recording.id, recording.chunkCount, onProgress).mapCatching { chunks ->
            withContext(Dispatchers.IO) {
                val bytes = decodeBase64ChunksToBytes(chunks)
                FileOutputStream(cachedFile).use { it.write(bytes) }
                cachedFile
            }
        }
    }

    fun reviewProctorRecording(
        recordingId: String,
        verificationStatus: String,
        ceoReviewNote: String?,
    ) = runMutation(
        when (verificationStatus) {
            "VERIFIED_CLEAN" -> "Exam video verified clean!"
            "FLAGGED_CHEATING" -> "Exam video flagged for violation!"
            else -> "Exam video review status updated."
        }
    ) {
        repository.reviewProctorRecordingAsCeo(recordingId, verificationStatus, ceoReviewNote)
    }

    fun deleteProctorRecording(recording: ProctorRecordingRecord) =
        runMutation("Deleted exam recording for ${recording.studentName}") {
            repository.deleteProctorRecordingAsCeo(recording)
        }

    private data class CoreBundle(
        val profile: UserProfile?,
        val courses: List<CourseRecord>,
        val students: List<StudentRecord>,
        val teachers: List<TeacherRecord>,
        val exams: List<ExamRecord>,
    )

    private data class AcademicBundle(
        val submissions: List<ExamSubmissionRecord>,
        val attendance: List<AttendanceRecord>,
        val fees: List<FeeRecord>,
        val materials: List<StudyMaterialRecord>,
        val certificates: List<CertificateRecord>,
    )

    private data class OpsBundle(
        val walletLogs: List<WalletTransactionRecord>,
        val announcements: List<AnnouncementRecord>,
        val enquiries: List<AdmissionEnquiryRecord>,
        val doubts: List<DoubtRecord>,
        val proctorAlerts: List<ProctorAlertRecord>,
    )

    private companion object {
        const val TAG = "AcademyVM"
    }
}
