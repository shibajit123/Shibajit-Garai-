package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class PortalRole(val label: String, val subtitle: String) {
    CEO("CEO / Admin", "Complete academy control & analytics"),
    TEACHER("Teacher Portal", "Batches, 80-mark exams & grading"),
    STUDENT("Student Portal", "Online exams, ID card, notes & wallet"),
    PARENT("Parent Portal", "Child progress, attendance & fees"),
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val activePortalView: String = "STUDENT",
    val linkedStudentId: String? = null,
    val linkedStudentCode: String? = null,
    val linkedPeerId: String? = null,
    val linkedTeacherId: String? = null,
    val linkedTeacherCode: String? = null,
    val demoSeeded: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CourseRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "ACADEMIC",
    val boardOrLevel: String = "",
    val duration: String = "",
    val monthlyFee: Long = 0L,
    val registrationFee: Long = 0L,
    val teacherName: String = "",
    val description: String? = null,
    val active: Boolean = true,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

enum class StudentLoginMode {
    NEW_GMAIL,
    CEO_ID_NAME,
}

data class StudentLoginRequest(
    val mode: StudentLoginMode = StudentLoginMode.NEW_GMAIL,
    val studentCode: String = "",
    val studentName: String = "",
    val classLevel: String = "Class 10",
    val board: String = "CBSE",
)

@Keep
@IgnoreExtraProperties
data class StudentDirectoryEntry(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val studentCode: String = "",
    val fullName: String = "",
    val classLevel: String = "",
    val board: String = "",
    val batchName: String = "",
    val studentEmail: String? = null,
    val enrolledCourses: List<String> = emptyList(),
    val monthlyFeeAmount: Long = 0L,
    val active: Boolean = true,
    val demoData: Boolean = false,
)

@Keep
@IgnoreExtraProperties
data class TeacherDirectoryEntry(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val teacherCode: String = "",
    val fullName: String = "",
    val specialization: String = "",
    val assignedBatches: List<String> = emptyList(),
    val phone: String = "",
    val active: Boolean = true,
    val demoData: Boolean = false,
)

sealed interface PortalAccessRequest {
    data class StudentAccess(val request: StudentLoginRequest) : PortalAccessRequest
    data class TeacherAccess(val teacherCode: String, val teacherName: String) : PortalAccessRequest
    data class ParentAccess(val studentCode: String, val childName: String) : PortalAccessRequest
}

@Keep
@IgnoreExtraProperties
data class StudentRecord(
    @DocumentId val id: String = "",
    val studentCode: String = "",
    val fullName: String = "",
    val classLevel: String = "",
    val board: String = "",
    val batchName: String = "",
    val guardianName: String = "",
    val guardianPhone: String = "",
    val assignedTeacherId: String? = null,
    val studentEmail: String? = null,
    val enrolledCourses: List<String> = emptyList(),
    val active: Boolean = true,
    val monthlyFeeAmount: Long = 0L,
    val walletPoints: Long = 0L,
    val attendancePercent: Long = 100L,
    val badges: List<String> = emptyList(),
    val dpBase64: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TeacherRecord(
    @DocumentId val id: String = "",
    val teacherCode: String = "",
    val fullName: String = "",
    val specialization: String = "",
    val assignedBatches: List<String> = emptyList(),
    val phone: String = "",
    val canCreateExams: Boolean = true,
    val canGradeExams: Boolean = true,
    val canPublishNotices: Boolean = true,
    val canUploadMaterials: Boolean = true,
    val active: Boolean = true,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ExamQuestion(
    val qid: String = "",
    val type: String = "MCQ", // MCQ, SAQ, LAQ, TRUE_FALSE, FILL_BLANK, MATCHING, CASE_BASED
    val prompt: String = "",
    val marks: Long = 2L,
    val options: List<String> = emptyList(),
    val correctAnswer: String = "",
) {
    fun toMap(): Map<String, Any> = mapOf(
        "qid" to qid,
        "type" to type,
        "prompt" to prompt,
        "marks" to marks,
        "options" to options,
        "correctAnswer" to correctAnswer,
    )
}

@Keep
@IgnoreExtraProperties
data class ExamRecord(
    @DocumentId val id: String = "",
    val examCode: String = "",
    val title: String = "",
    val subject: String = "",
    val classLevel: String = "",
    val batchName: String = "",
    val examDate: String = "",
    val durationMinutes: Long = 90L,
    val totalMarks: Long = 80L,
    val mcqMarks: Long = 30L,
    val saqMarks: Long = 20L,
    val laqMarks: Long = 30L,
    val status: String = "PUBLISHED", // DRAFT, PUBLISHED, RESULTS_PUBLISHED
    val pdfQuestionUrl: String? = null,
    val targetMode: String = "ALL", // ALL, CLASS, BATCH, STUDENT_IDS, STUDENT_NAMES
    val targetStudentIds: List<String> = emptyList(),
    val targetStudentNames: List<String> = emptyList(),
    val proctoringEnabled: Boolean = true,
    val questions: List<ExamQuestion> = emptyList(),
    val createdBy: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isAssignedTo(student: StudentRecord): Boolean {
        if (status == "DRAFT") return false
        return when (targetMode) {
            "ALL" -> true
            "CLASS" -> classLevel.isBlank() ||
                student.classLevel.contains(classLevel, ignoreCase = true) ||
                classLevel.contains(student.classLevel, ignoreCase = true)
            "BATCH" -> batchName.isBlank() ||
                batchName.equals("All Batches", ignoreCase = true) ||
                student.batchName.equals(batchName, ignoreCase = true)
            "STUDENT_IDS" -> targetStudentIds.any {
                it.equals(student.studentCode, ignoreCase = true) || it == student.id
            }
            "STUDENT_NAMES" -> targetStudentNames.any {
                it.equals(student.fullName, ignoreCase = true) || student.fullName.contains(it, ignoreCase = true)
            }
            else -> true
        }
    }

    fun targetSummary(): String = when (targetMode) {
        "CLASS" -> "Class: $classLevel"
        "BATCH" -> "Group/Batch: $batchName"
        "STUDENT_IDS" -> "IDs: ${targetStudentIds.joinToString(", ").ifBlank { "Selected IDs" }}"
        "STUDENT_NAMES" -> "Students: ${targetStudentNames.joinToString(", ").ifBlank { "Selected Names" }}"
        else -> "All Students ($batchName)"
    }
}

@Keep
@IgnoreExtraProperties
data class QuestionAnswerItem(
    val qid: String = "",
    val type: String = "MCQ",
    val prompt: String = "",
    val response: String = "",
    val awardedMarks: Long = 0L,
    val maxMarks: Long = 0L,
) {
    fun toMap(): Map<String, Any> = mapOf(
        "qid" to qid,
        "type" to type,
        "prompt" to prompt,
        "response" to response,
        "awardedMarks" to awardedMarks,
        "maxMarks" to maxMarks,
    )
}

@Keep
@IgnoreExtraProperties
data class ExamSubmissionRecord(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val answers: List<QuestionAnswerItem> = emptyList(),
    val mcqScore: Long = 0L,
    val saqScore: Long = 0L,
    val laqScore: Long = 0L,
    val totalScore: Long = 0L,
    val maxMarks: Long = 80L,
    val status: String = "SUBMITTED", // SUBMITTED, EVALUATED, PUBLISHED
    val teacherFeedback: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val dateLabel: String = "",
    val batchName: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val status: String = "PRESENT", // PRESENT, ABSENT, LATE
    val markedBy: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FeeRecord(
    @DocumentId val id: String = "",
    val receiptNumber: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val feeType: String = "MONTHLY_TUITION", // MONTHLY_TUITION, COURSE_REGISTRATION, ANNUAL_FEE
    val monthLabel: String = "",
    val amount: Long = 0L,
    val status: String = "PENDING", // PENDING, PAID
    val paymentMethod: String = "UNPAID", // UPI, CARD_RAZORPAY, NET_BANKING, CASH, UNPAID
    val transactionRef: String? = null,
    val paidAtLabel: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyMaterialRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val materialType: String = "PDF_NOTE", // PDF_NOTE, VIDEO_LECTURE, PHOTO_GALLERY, STUDY_LINK, HOMEWORK
    val subject: String = "",
    val batchName: String = "",
    val urlOrRef: String = "",
    val summary: String? = null,
    val uploadedBy: String = "",
    val dueDateLabel: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CertificateRecord(
    @DocumentId val id: String = "",
    val certificateNumber: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val courseName: String = "",
    val marksObtained: Long = 0L,
    val maxMarks: Long = 80L,
    val percentage: Double = 0.0,
    val grade: String = "A+",
    val issueDateLabel: String = "",
    val directorName: String = "Shibajit Garai",
    val status: String = "ACTIVE", // ACTIVE, REVOKED
    val verificationHash: String = "",
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class WalletTransactionRecord(
    @DocumentId val id: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val category: String = "ACADEMIC", // ACADEMIC, EXAM_TOPPER, ATTENDANCE, SPECIAL_BONUS, REDEMPTION
    val pointsDelta: Long = 0L,
    val title: String = "",
    val status: String = "APPROVED", // APPROVED, PENDING_REDEMPTION, REDEEMED, REJECTED
    val note: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class GiftCouponRecord(
    @DocumentId val id: String = "",
    val giftNumber: String = "",
    val studentCode: String = "",
    val studentName: String = "",
    val secretGiftName: String = "",
    val wheelSegments: List<String> = emptyList(),
    val winningSliceIndex: Long = 0L,
    val bonusPoints: Long = 0L,
    val status: String = "UNSPUN", // UNSPUN, REVEALED, DELIVERED, REVOKED
    val issuedBy: String = "",
    val ceoNote: String? = null,
    val revealedAtLabel: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentPublicProfile(
    @DocumentId val id: String = "",
    val peerId: String = "",
    val ownerUid: String = "",
    val displayName: String = "",
    val classLevel: String = "",
    val batchName: String = "",
    val codeHash: String = "",
    val dpBase64: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudentChatMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderUid: String = "",
    val senderPeerId: String = "",
    val senderName: String = "",
    val senderDpBase64: String? = null,
    val recipientPeerId: String = "",
    val recipientName: String = "",
    val participants: List<String> = emptyList(),
    val text: String? = null,
    val imageBase64: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AnnouncementRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "ACADEMIC_UPDATE",
    val targetAudience: String = "ALL", // ALL, STUDENTS, PARENTS, TEACHERS
    val publishedBy: String = "",
    val pinned: Boolean = false,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AdmissionEnquiryRecord(
    @DocumentId val id: String = "",
    val applicantName: String = "",
    val phone: String = "",
    val email: String? = null,
    val interestedProgramme: String = "",
    val classLevel: String = "",
    val message: String? = null,
    val status: String = "NEW", // NEW, CONTACTED, ADMITTED, CLOSED
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DoubtRecord(
    @DocumentId val id: String = "",
    val askedByName: String = "",
    val askedByRole: String = "STUDENT", // STUDENT, TEACHER, PARENT
    val subject: String = "",
    val question: String = "",
    val aiAnswer: String? = null,
    val ceoAnswer: String? = null,
    val ceoAnsweredBy: String? = null,
    val status: String = "OPEN", // OPEN, AI_ANSWERED, CEO_ANSWERED, RESOLVED
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProctorAlertRecord(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val alertType: String = "APP_SWITCH", // APP_SWITCH, BACKGROUND_EXIT, CAMERA_DENIED, CAMERA_INTERRUPTED, RECORDING_STARTED, RECORDING_SAVED
    val severity: String = "CRITICAL", // CRITICAL, WARNING, INFO
    val details: String = "",
    val switchCount: Long = 0L,
    val recordingFileRef: String? = null,
    val acknowledged: Boolean = false,
    val acknowledgedBy: String? = null,
    val demoData: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AcademyShowcasePost(
    @DocumentId val id: String = "",
    val title: String = "",
    val comment: String = "",
    val category: String = "LAST_YEAR_RESULT", // LAST_YEAR_RESULT, FESTIVAL, OCCASION, ACHIEVEMENT, CAMPUS_EVENT
    val studentHighlightName: String? = null,
    val resultHighlight: String? = null,
    val eventDateLabel: String? = null,
    val imagesBase64: List<String> = emptyList(),
    val pinned: Boolean = false,
    val publishedBy: String = AcademyConstants.FOUNDER_NAME,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PdfNoteRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val classLevel: String = "",
    val batchName: String = "",
    val fileName: String = "",
    val fileSizeBytes: Long = 0L,
    val chunkCount: Int = 0,
    val summary: String? = null,
    val uploadedBy: String = "",
    val uploaderUid: String = "",
    val uploaderRole: String = "CEO", // CEO, TEACHER
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProctorRecordingRecord(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examCode: String = "",
    val examTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentCode: String = "",
    val studentUid: String = "",
    val fileName: String = "",
    val mimeType: String = "video/mp4",
    val fileSizeBytes: Long = 0L,
    val durationSeconds: Long = 0L,
    val chunkCount: Int = 0,
    val appSwitchCount: Long = 0L,
    val thumbnailBase64: String? = null,
    val verificationStatus: String = "PENDING_REVIEW", // PENDING_REVIEW, VERIFIED_CLEAN, FLAGGED_CHEATING
    val ceoReviewNote: String? = null,
    val reviewedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLogRecord(
    @DocumentId val id: String = "",
    val actorRole: String = "",
    val action: String = "",
    val targetEntity: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class AcademyWorkspaceData(
    val profile: UserProfile? = null,
    val courses: List<CourseRecord> = emptyList(),
    val students: List<StudentRecord> = emptyList(),
    val teachers: List<TeacherRecord> = emptyList(),
    val exams: List<ExamRecord> = emptyList(),
    val submissions: List<ExamSubmissionRecord> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList(),
    val fees: List<FeeRecord> = emptyList(),
    val materials: List<StudyMaterialRecord> = emptyList(),
    val certificates: List<CertificateRecord> = emptyList(),
    val walletLogs: List<WalletTransactionRecord> = emptyList(),
    val announcements: List<AnnouncementRecord> = emptyList(),
    val enquiries: List<AdmissionEnquiryRecord> = emptyList(),
    val doubts: List<DoubtRecord> = emptyList(),
    val proctorAlerts: List<ProctorAlertRecord> = emptyList(),
    val auditLogs: List<AuditLogRecord> = emptyList(),
)

object AcademyConstants {
    const val ACADEMY_NAME = "SUNSSHINE ACADEMY"
    const val ACADEMY_TAGLINE = "WHERE AMBITION MEETS ACHIEVEMENT"
    const val ACADEMY_SUBTAGLINE = "Shaping Minds, Building Futures"
    const val FOUNDER_NAME = "Shibajit Garai"
    const val FOUNDER_TITLE = "Founder & Director"
    const val FOUNDER_EST_YEAR = "Established 2023"
    const val FOUNDER_EDUCATION = "Pursuing B.Tech in Computer Science & Engineering"
    const val FOUNDER_BIO = "Founder of Sunsshine Academy (Established 2023), pursuing B.Tech in Computer Science & Engineering. Passionate about education, technology and innovation, he aims to combine academic excellence with practical learning and modern skill development."
    const val OFFICIAL_UPI_ID = "9432868734@kotakbank"
    const val OFFICIAL_UPI_NAME = "SHIBAJIT GARAI"
    const val OFFICIAL_PHONE = "+91 94328 68734"
    const val WHATSAPP_NUMBER = "919432868734"
    const val OFFICIAL_EMAIL = "shibajitgarai624@gmail.com"
    const val OFFICIAL_LOCATION = "Kolkata & West Bengal Smart Learning Campus (WBBSE • CBSE • ICSE)"

    val DEFAULT_WHEEL_MYSTERY_ITEMS: List<String> = listOf(
        "Robotics Starter Kit",
        "Smart LED Study Lamp",
        "₹500 Fee Discount",
        "Science Lab Experiment Box",
        "Mystery Book Hamper",
        "Free Coding Workshop",
        "Sunsshine Gold Trophy",
        "Scientific Calculator",
        "Art & Geometry Pro Set",
        "Wireless Study Earbuds",
        "1-Month Spoken English Pass",
        "Sunsshine Scholar Backpack",
    )

    val DEFAULT_QUESTION_BANK: List<ExamQuestion> = listOf(
        ExamQuestion(
            qid = "q_mcq_1",
            type = "MCQ",
            prompt = "Which law of motion states that Force equals Mass times Acceleration (F = ma)?",
            marks = 10L,
            options = listOf("Newton's First Law", "Newton's Second Law", "Newton's Third Law", "Law of Gravitation"),
            correctAnswer = "Newton's Second Law",
        ),
        ExamQuestion(
            qid = "q_mcq_2",
            type = "TRUE_FALSE",
            prompt = "True or False: In Python, tuples are immutable data structures while lists are mutable.",
            marks = 10L,
            options = listOf("True", "False"),
            correctAnswer = "True",
        ),
        ExamQuestion(
            qid = "q_mcq_3",
            type = "FILL_BLANK",
            prompt = "Fill in the blank: The SI unit of electrical resistance is ____.",
            marks = 10L,
            options = listOf("Ohm", "Watt", "Ampere", "Volt"),
            correctAnswer = "Ohm",
        ),
        ExamQuestion(
            qid = "q_saq_1",
            type = "SAQ",
            prompt = "Explain the difference between exothermic and endothermic chemical reactions with one lab example each.",
            marks = 10L,
            options = emptyList(),
            correctAnswer = "Exothermic releases heat (neutralization); endothermic absorbs heat (dissolving ammonium chloride).",
        ),
        ExamQuestion(
            qid = "q_saq_2",
            type = "MATCHING",
            prompt = "Match the sensor/component to its Robotics role: (A) Ultrasonic HC-SR04, (B) Servo Motor, (C) Arduino Uno.",
            marks = 10L,
            options = emptyList(),
            correctAnswer = "A-Distance measurement, B-Angular actuation, C-Microcontroller brain",
        ),
        ExamQuestion(
            qid = "q_laq_1",
            type = "LAQ",
            prompt = "Derive the equations of uniformly accelerated motion graphically and solve a numerical example for a train accelerating from rest.",
            marks = 15L,
            options = emptyList(),
            correctAnswer = "v = u + at; s = ut + 1/2at^2; v^2 = u^2 + 2as",
        ),
        ExamQuestion(
            qid = "q_laq_2",
            type = "CASE_BASED",
            prompt = "Case Study: Sunsshine Smart Lab wants an automated attendance + temperature alert bot using Python and sensors. Design the logic flow and pseudocode.",
            marks = 15L,
            options = emptyList(),
            correctAnswer = "Sensor input loop, threshold check, alert trigger, database log",
        ),
    )
}
