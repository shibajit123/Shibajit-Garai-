package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class AcademyRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid/$subcollection"
        emitAll(
            userDoc(uid).collection(subcollection)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeCourses(userId: String) = observeSubcollection(userId, "courses", CourseRecord::class.java)
    fun observeStudents(userId: String) = observeSubcollection(userId, "students", StudentRecord::class.java)
    fun observeTeachers(userId: String) = observeSubcollection(userId, "teachers", TeacherRecord::class.java)
    fun observeExams(userId: String) = observeSubcollection(userId, "exams", ExamRecord::class.java)
    fun observeSubmissions(userId: String) = observeSubcollection(userId, "submissions", ExamSubmissionRecord::class.java)
    fun observeAttendance(userId: String) = observeSubcollection(userId, "attendance", AttendanceRecord::class.java)
    fun observeFees(userId: String) = observeSubcollection(userId, "fees", FeeRecord::class.java)
    fun observeMaterials(userId: String) = observeSubcollection(userId, "materials", StudyMaterialRecord::class.java)
    fun observeCertificates(userId: String) = observeSubcollection(userId, "certificates", CertificateRecord::class.java)
    fun observeWalletLogs(userId: String) = observeSubcollection(userId, "wallet_logs", WalletTransactionRecord::class.java)
    fun observeAnnouncements(userId: String) = observeSubcollection(userId, "announcements", AnnouncementRecord::class.java)
    fun observeEnquiries(userId: String) = observeSubcollection(userId, "enquiries", AdmissionEnquiryRecord::class.java)
    fun observeDoubts(userId: String) = observeSubcollection(userId, "doubts", DoubtRecord::class.java)
    fun observeProctorAlerts(userId: String) = observeSubcollection(userId, "proctor_alerts", ProctorAlertRecord::class.java)
    fun observeAuditLogs(userId: String) = observeSubcollection(userId, "audit_logs", AuditLogRecord::class.java)

    fun observeAllGiftCoupons(): Flow<List<GiftCouponRecord>> = flow {
        val uid = requireUserId()
        val path = "gift_coupons"
        emitAll(
            db.collection("gift_coupons")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GiftCouponRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeGiftCouponsForStudent(studentCode: String): Flow<List<GiftCouponRecord>> = flow {
        val uid = requireUserId()
        val normalized = studentCode.trim().uppercase(Locale.US)
        if (normalized.length < 3) {
            emit(emptyList())
            return@flow
        }
        val path = "gift_coupons?studentCode=$normalized"
        emitAll(
            db.collection("gift_coupons")
                .whereEqualTo("studentCode", normalized)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(GiftCouponRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { it.status != "REVOKED" }
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Observes CEO-published front-page showcase posts (/academy_showcase).
     * Intentionally does NOT require sign-in so all front-page visitors can view results, festivals & occasions.
     */
    fun observeAcademyShowcasePosts(): Flow<List<AcademyShowcasePost>> = flow {
        val path = "academy_showcase"
        emitAll(
            db.collection("academy_showcase")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(AcademyShowcasePost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<AcademyShowcasePost> { it.pinned }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Observes cloud-shared PDF study notes (/academy_pdf_notes) uploaded by CEO or verified Teachers.
     */
    fun observeAcademyPdfNotes(): Flow<List<PdfNoteRecord>> = flow {
        val uid = requireUserId()
        val path = "academy_pdf_notes"
        emitAll(
            db.collection("academy_pdf_notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(PdfNoteRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    /**
     * Observes cloud-stored exam proctoring video recordings (/proctor_recordings).
     * CEO observes all students' recordings; non-CEO students observe only their own recordings.
     */
    fun observeProctorRecordings(isCeo: Boolean): Flow<List<ProctorRecordingRecord>> = flow {
        val uid = requireUserId()
        val path = if (isCeo) "proctor_recordings" else "proctor_recordings?studentUid=$uid"
        val query = if (isCeo) {
            db.collection("proctor_recordings")
        } else {
            db.collection("proctor_recordings").whereEqualTo("studentUid", uid)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(ProctorRecordingRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun isCurrentUserCeo(): Boolean {
        val user = auth.currentUser ?: return false
        return isVerifiedCeoUser(user)
    }

    suspend fun ensureWorkspaceInitialized(initialPortal: PortalRole): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val user = auth.currentUser ?: error("User must be signed in.")
            val uid = user.uid
            val isCeo = isCurrentUserCeo()
            // Strict least privilege: non-CEO accounts ALWAYS initialize as STUDENT
            // and can only transition to TEACHER/PARENT via CEO-directory verification.
            val safeRole = if (isCeo) initialPortal else PortalRole.STUDENT
            path = "users/$uid"
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Sunsshine Member").take(100),
                    "email" to user.email?.take(160),
                    "activePortalView" to safeRole.name,
                    "demoSeeded" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                docRef.set(payload).await()
                seedDemoWorkspace().getOrThrow()
            } else {
                // Security downgrade & linkedPeerId backfill
                val existingRole = snap.getString("activePortalView")
                val existingLinkedCode = snap.getString("linkedStudentCode")
                val existingPeerId = snap.getString("linkedPeerId")
                val profileFixes = mutableMapOf<String, Any>()
                if (!isCeo && existingRole == PortalRole.CEO.name) {
                    profileFixes["activePortalView"] = PortalRole.STUDENT.name
                }
                if (!existingLinkedCode.isNullOrBlank() && existingPeerId.isNullOrBlank()) {
                    profileFixes["linkedPeerId"] = peerIdForStudentCode(existingLinkedCode)
                }
                if (profileFixes.isNotEmpty()) {
                    profileFixes["updatedAt"] = FieldValue.serverTimestamp()
                    docRef.update(profileFixes).await()
                }
                val demoSeeded = snap.getBoolean("demoSeeded") ?: false
                if (!demoSeeded) {
                    seedDemoWorkspace()
                }
            }
            // Always ensure workspace students are published to /student_profiles (fixes empty chat list on existing accounts)
            syncWorkspaceStudentsToPublicProfiles(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePortalView(portal: PortalRole): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            // Strict RBAC: Only verified CEO/Admin may switch active portal views
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO / Admin can switch between role portals."))
            }
            path = "users/$uid"
            userDoc(uid).update(
                mapOf(
                    "activePortalView" to portal.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun logAudit(actorRole: String, action: String, targetEntity: String, details: String): Result<Unit> {
        var path = "users/unauthenticated/audit_logs"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("audit_logs").document()
            path = ref.path
            ref.set(
                mapOf(
                    "actorRole" to actorRole.take(40),
                    "action" to action.take(100),
                    "targetEntity" to targetEntity.take(80),
                    "details" to details.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- COURSES ---
    suspend fun addCourse(
        title: String,
        category: String,
        boardOrLevel: String,
        duration: String,
        monthlyFee: Long,
        registrationFee: Long,
        teacherName: String,
        description: String?,
        demoData: Boolean = false,
    ): Result<Unit> {
        var path = "users/unauthenticated/courses"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Course title must be at least 2 characters." }
            val ref = userDoc(uid).collection("courses").document()
            path = ref.path
            val payload = mapOf(
                "title" to title.trim().take(120),
                "category" to category,
                "boardOrLevel" to boardOrLevel.trim().take(100),
                "duration" to duration.trim().take(60),
                "monthlyFee" to monthlyFee.coerceIn(0L, 500000L),
                "registrationFee" to registrationFee.coerceIn(0L, 500000L),
                "teacherName" to teacherName.trim().take(100),
                "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                "active" to true,
                "demoData" to demoData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            logAudit("CEO", "CREATE_COURSE", "courses", "Created course: ${title.trim()}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleCourseActive(courseId: String, active: Boolean): Result<Unit> {
        var path = "users/unauthenticated/courses/$courseId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("courses").document(courseId)
            path = ref.path
            ref.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", if (active) "ACTIVATE_COURSE" else "DEACTIVATE_COURSE", "courses", "Course $courseId active=$active")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STUDENTS ---
    suspend fun addStudent(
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
        customStudentCode: String? = null,
        demoData: Boolean = false,
    ): Result<String> {
        var path = "users/unauthenticated/students"
        return try {
            val uid = requireUserId()
            require(fullName.trim().length >= 2) { "Student name is required." }
            require(guardianPhone.trim().length >= 6) { "Valid guardian phone is required." }
            val ref = userDoc(uid).collection("students").document()
            path = ref.path
            val studentCode = customStudentCode
                ?.trim()
                ?.uppercase(Locale.US)
                ?.replace(Regex("[^A-Z0-9_\\-]"), "")
                ?.takeIf { it.length in 3..40 }
                ?: "SSA-2026-${(100..999).random()}"
            val cleanEmail = studentEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(160)
            val payload = mapOf(
                "studentCode" to studentCode,
                "fullName" to fullName.trim().take(100),
                "classLevel" to classLevel.trim().take(60),
                "board" to board.trim().take(40),
                "batchName" to batchName.trim().take(80),
                "guardianName" to guardianName.trim().take(100),
                "guardianPhone" to guardianPhone.trim().take(24),
                "assignedTeacherId" to assignedTeacherId?.takeIf { it.isNotBlank() }?.take(128),
                "studentEmail" to cleanEmail,
                "enrolledCourses" to enrolledCourses.take(10),
                "active" to true,
                "monthlyFeeAmount" to monthlyFeeAmount.coerceIn(0L, 500000L),
                "walletPoints" to 100L,
                "attendancePercent" to 100L,
                "badges" to listOf("Rising Scholar"),
                "demoData" to demoData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            publishToStudentDirectoryBestEffort(
                ownerUid = uid,
                studentCode = studentCode,
                fullName = fullName.trim().take(100),
                classLevel = classLevel.trim().take(60),
                board = board.trim().take(40),
                batchName = batchName.trim().take(80),
                studentEmail = cleanEmail,
                enrolledCourses = enrolledCourses.take(10),
                monthlyFeeAmount = monthlyFeeAmount.coerceIn(0L, 500000L),
                demoData = demoData,
            )
            upsertStudentPublicProfileBestEffort(
                ownerUid = uid,
                studentCode = studentCode,
                displayName = fullName.trim().take(100),
                classLevel = classLevel.trim().take(60),
                batchName = batchName.trim().take(80),
                dpBase64 = null,
                demoData = demoData,
            )
            logAudit("CEO", "ADD_STUDENT", "students", "Enrolled ${fullName.trim()} ($studentCode)")
            Result.success(studentCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun publishToStudentDirectoryBestEffort(
        ownerUid: String,
        studentCode: String,
        fullName: String,
        classLevel: String,
        board: String,
        batchName: String,
        studentEmail: String?,
        enrolledCourses: List<String>,
        monthlyFeeAmount: Long,
        demoData: Boolean,
    ) {
        runCatching {
            val safeId = studentCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            if (safeId.length !in 3..40) return
            val dirRef = db.collection("student_directory").document(safeId)
            val existingSnap = dirRef.get().await()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "ownerUid" to ownerUid,
                    "studentCode" to safeId,
                    "fullName" to fullName.take(100),
                    "classLevel" to classLevel.take(60),
                    "board" to board.take(40),
                    "batchName" to batchName.take(80),
                    "studentEmail" to studentEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                    "enrolledCourses" to enrolledCourses.take(10),
                    "monthlyFeeAmount" to monthlyFeeAmount.coerceIn(0L, 500000L),
                    "active" to true,
                    "demoData" to demoData,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                dirRef.set(payload).await()
            }
        }
    }

    /**
     * Publishes or updates a student's name-only public profile (/student_profiles/{peerId})
     * used for Student-to-Student chat & CEO DP visibility. Never stores raw Student ID.
     */
    private suspend fun upsertStudentPublicProfileBestEffort(
        ownerUid: String,
        studentCode: String,
        displayName: String,
        classLevel: String,
        batchName: String,
        dpBase64: String? = null,
        demoData: Boolean = false,
    ) {
        runCatching {
            val normalizedCode = studentCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            if (normalizedCode.length !in 3..40) return
            val peerId = peerIdForStudentCode(normalizedCode)
            val codeHash = studentCodeHash(normalizedCode)
            val ref = db.collection("student_profiles").document(peerId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "peerId" to peerId,
                    "ownerUid" to ownerUid,
                    "displayName" to displayName.trim().ifBlank { "Sunsshine Student" }.take(100),
                    "classLevel" to classLevel.trim().ifBlank { "Class 10" }.take(60),
                    "batchName" to batchName.trim().ifBlank { "General Batch" }.take(80),
                    "codeHash" to codeHash,
                    "dpBase64" to dpBase64?.takeIf { it.isNotBlank() && it.length <= 140_000 },
                    "demoData" to demoData,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else if (!dpBase64.isNullOrBlank() && dpBase64.length <= 140_000) {
                ref.update(
                    mapOf(
                        "displayName" to displayName.trim().ifBlank { "Sunsshine Student" }.take(100),
                        "classLevel" to classLevel.trim().ifBlank { "Class 10" }.take(60),
                        "batchName" to batchName.trim().ifBlank { "General Batch" }.take(80),
                        "dpBase64" to dpBase64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
        }
    }

    private fun namesMatchLoosely(storedName: String, enteredName: String): Boolean {
        val a = storedName.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        val b = enteredName.trim().lowercase(Locale.US).replace(Regex("\\s+"), " ")
        if (a.isBlank() || b.isBlank()) return false
        if (a == b || a.contains(b) || b.contains(a)) return true
        val firstA = a.substringBefore(" ")
        val firstB = b.substringBefore(" ")
        return firstA.length >= 2 && firstA == firstB
    }

    /**
     * Activates Student Portal access via either:
     * 1) CEO-provided Student ID + Student Name (verifies against workspace or shared /student_directory/{studentCode})
     * 2) New Gmail sign-in (matches existing email or automatically enrolls & generates a unique SSA-2026-XXX Student ID)
     */
    suspend fun activateStudentPortalProfile(
        request: StudentLoginRequest,
        googleDisplayName: String?,
        googleEmail: String?,
    ): Result<Pair<StudentRecord, String>> {
        var path = "users/unauthenticated/students"
        return try {
            val uid = requireUserId()
            ensureWorkspaceInitialized(PortalRole.STUDENT).getOrThrow()
            path = "users/$uid/students"

            val existingSnap = userDoc(uid).collection("students").get().await()
            val existingStudents = existingSnap.toObjects(StudentRecord::class.java)
            val cleanGoogleEmail = googleEmail?.trim()?.takeIf { it.isNotEmpty() }?.take(160)

            when (request.mode) {
                StudentLoginMode.CEO_ID_NAME -> {
                    val normalizedCode = request.studentCode
                        .trim()
                        .uppercase(Locale.US)
                        .replace(Regex("[^A-Z0-9_\\-]"), "")
                    val enteredName = request.studentName.trim()
                    require(normalizedCode.length in 3..40) {
                        "Please enter a valid CEO-provided Student ID (e.g., SSA-2026-101)."
                    }
                    require(enteredName.length >= 2) {
                        "Please enter the Student Full Name provided by the CEO."
                    }

                    // 1. Check current signed-in workspace first
                    val localMatch = existingStudents.firstOrNull {
                        it.studentCode.equals(normalizedCode, ignoreCase = true)
                    }
                    if (localMatch != null) {
                        if (!namesMatchLoosely(localMatch.fullName, enteredName)) {
                            return Result.failure(
                                IllegalArgumentException(
                                    "Student ID $normalizedCode does not match name \"$enteredName\". Please check the ID & Name given by CEO."
                                )
                            )
                        }
                        if (localMatch.studentEmail.isNullOrBlank() && cleanGoogleEmail != null) {
                            userDoc(uid).collection("students").document(localMatch.id).update(
                                mapOf(
                                    "studentEmail" to cleanGoogleEmail,
                                    "updatedAt" to FieldValue.serverTimestamp(),
                                )
                            ).await()
                        }
                        userDoc(uid).update(
                            mapOf(
                                "linkedStudentId" to localMatch.id,
                                "linkedStudentCode" to localMatch.studentCode,
                                "linkedPeerId" to peerIdForStudentCode(localMatch.studentCode),
                                "activePortalView" to PortalRole.STUDENT.name,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        upsertStudentPublicProfileBestEffort(
                            ownerUid = uid,
                            studentCode = localMatch.studentCode,
                            displayName = localMatch.fullName,
                            classLevel = localMatch.classLevel,
                            batchName = localMatch.batchName,
                            dpBase64 = localMatch.dpBase64,
                            demoData = localMatch.demoData,
                        )
                        return Result.success(
                            localMatch.copy(studentEmail = localMatch.studentEmail ?: cleanGoogleEmail) to
                                "Welcome ${localMatch.fullName}! Logged in with CEO ID ${localMatch.studentCode}."
                        )
                    }

                    // 2. Check cross-account CEO Student ID directory (/student_directory/{studentCode})
                    val dirSnap = runCatching {
                        db.collection("student_directory").document(normalizedCode).get().await()
                    }.getOrNull()
                    val dirEntry = if (dirSnap != null && dirSnap.exists()) {
                        dirSnap.toObject(StudentDirectoryEntry::class.java)
                    } else null

                    if (dirEntry != null) {
                        if (!namesMatchLoosely(dirEntry.fullName, enteredName)) {
                            return Result.failure(
                                IllegalArgumentException(
                                    "Student ID $normalizedCode is registered to a different name. Please check the exact Name provided by CEO."
                                )
                            )
                        }
                        val ref = userDoc(uid).collection("students").document()
                        path = ref.path
                        val resolvedEmail = cleanGoogleEmail ?: dirEntry.studentEmail
                        val payload = mapOf(
                            "studentCode" to dirEntry.studentCode,
                            "fullName" to dirEntry.fullName.take(100),
                            "classLevel" to dirEntry.classLevel.ifBlank { "Class 10" }.take(60),
                            "board" to dirEntry.board.ifBlank { "CBSE" }.take(40),
                            "batchName" to dirEntry.batchName.ifBlank { "Batch Alpha-10" }.take(80),
                            "guardianName" to "Verified via CEO ID",
                            "guardianPhone" to AcademyConstants.OFFICIAL_PHONE,
                            "studentEmail" to resolvedEmail,
                            "enrolledCourses" to dirEntry.enrolledCourses.ifEmpty { listOf("Classes 3–10 All Subjects Mastery") }.take(10),
                            "active" to true,
                            "monthlyFeeAmount" to dirEntry.monthlyFeeAmount.coerceIn(0L, 500000L),
                            "walletPoints" to 150L,
                            "attendancePercent" to 100L,
                            "badges" to listOf("CEO Verified Student"),
                            "demoData" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ).filterValues { it != null }
                        ref.set(payload).await()
                        userDoc(uid).update(
                            mapOf(
                                "linkedStudentId" to ref.id,
                                "linkedStudentCode" to dirEntry.studentCode,
                                "linkedPeerId" to peerIdForStudentCode(dirEntry.studentCode),
                                "activePortalView" to PortalRole.STUDENT.name,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        upsertStudentPublicProfileBestEffort(
                            ownerUid = uid,
                            studentCode = dirEntry.studentCode,
                            displayName = dirEntry.fullName,
                            classLevel = dirEntry.classLevel.ifBlank { "Class 10" },
                            batchName = dirEntry.batchName.ifBlank { "Batch Alpha-10" },
                            dpBase64 = null,
                            demoData = false,
                        )
                        val linkedRecord = StudentRecord(
                            id = ref.id,
                            studentCode = dirEntry.studentCode,
                            fullName = dirEntry.fullName,
                            classLevel = dirEntry.classLevel.ifBlank { "Class 10" },
                            board = dirEntry.board.ifBlank { "CBSE" },
                            batchName = dirEntry.batchName.ifBlank { "Batch Alpha-10" },
                            guardianName = "Verified via CEO ID",
                            guardianPhone = AcademyConstants.OFFICIAL_PHONE,
                            studentEmail = resolvedEmail,
                            enrolledCourses = dirEntry.enrolledCourses.ifEmpty { listOf("Classes 3–10 All Subjects Mastery") },
                            monthlyFeeAmount = dirEntry.monthlyFeeAmount,
                            walletPoints = 150L,
                            attendancePercent = 100L,
                            badges = listOf("CEO Verified Student"),
                        )
                        return Result.success(
                            linkedRecord to "CEO Student ID ${dirEntry.studentCode} verified! Welcome ${dirEntry.fullName}."
                        )
                    }

                    // 3. CEO issued a verbal/offline ID not yet published to directory: activate immediately with that exact ID & Name
                    val ref = userDoc(uid).collection("students").document()
                    path = ref.path
                    val safeClass = request.classLevel.trim().ifBlank { "Class 10" }.take(60)
                    val safeBoard = request.board.trim().ifBlank { "CBSE" }.take(40)
                    val safeBatch = "Batch $safeClass".take(80)
                    val payload = mapOf(
                        "studentCode" to normalizedCode,
                        "fullName" to enteredName.take(100),
                        "classLevel" to safeClass,
                        "board" to safeBoard,
                        "batchName" to safeBatch,
                        "guardianName" to "CEO Enrolled",
                        "guardianPhone" to AcademyConstants.OFFICIAL_PHONE,
                        "studentEmail" to cleanGoogleEmail,
                        "enrolledCourses" to listOf("Classes 3–10 All Subjects Mastery"),
                        "active" to true,
                        "monthlyFeeAmount" to 1200L,
                        "walletPoints" to 100L,
                        "attendancePercent" to 100L,
                        "badges" to listOf("Sunsshine Scholar"),
                        "demoData" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    ref.set(payload).await()
                    publishToStudentDirectoryBestEffort(
                        ownerUid = uid,
                        studentCode = normalizedCode,
                        fullName = enteredName.take(100),
                        classLevel = safeClass,
                        board = safeBoard,
                        batchName = safeBatch,
                        studentEmail = cleanGoogleEmail,
                        enrolledCourses = listOf("Classes 3–10 All Subjects Mastery"),
                        monthlyFeeAmount = 1200L,
                        demoData = false,
                    )
                    userDoc(uid).update(
                        mapOf(
                            "linkedStudentId" to ref.id,
                            "linkedStudentCode" to normalizedCode,
                            "linkedPeerId" to peerIdForStudentCode(normalizedCode),
                            "activePortalView" to PortalRole.STUDENT.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    upsertStudentPublicProfileBestEffort(
                        ownerUid = uid,
                        studentCode = normalizedCode,
                        displayName = enteredName.take(100),
                        classLevel = safeClass,
                        batchName = safeBatch,
                        dpBase64 = null,
                        demoData = false,
                    )
                    val created = StudentRecord(
                        id = ref.id,
                        studentCode = normalizedCode,
                        fullName = enteredName.take(100),
                        classLevel = safeClass,
                        board = safeBoard,
                        batchName = safeBatch,
                        guardianName = "CEO Enrolled",
                        guardianPhone = AcademyConstants.OFFICIAL_PHONE,
                        studentEmail = cleanGoogleEmail,
                        enrolledCourses = listOf("Classes 3–10 All Subjects Mastery"),
                        monthlyFeeAmount = 1200L,
                        walletPoints = 100L,
                        attendancePercent = 100L,
                        badges = listOf("Sunsshine Scholar"),
                    )
                    Result.success(created to "Welcome $enteredName! Student Portal unlocked for ID $normalizedCode.")
                }

                StudentLoginMode.NEW_GMAIL -> {
                    val resolvedName = request.studentName
                        .trim()
                        .ifBlank { googleDisplayName?.trim().orEmpty() }
                        .ifBlank { cleanGoogleEmail?.substringBefore("@")?.replace(".", " ")?.replaceFirstChar { it.uppercase() }.orEmpty() }
                        .ifBlank { "Sunsshine Student" }
                        .take(100)

                    // 1. Check if this Gmail is already linked to a student profile in this workspace
                    val emailMatch = existingStudents.firstOrNull { s ->
                        (!cleanGoogleEmail.isNullOrBlank() && s.studentEmail.equals(cleanGoogleEmail, ignoreCase = true)) ||
                            (!s.demoData && namesMatchLoosely(s.fullName, resolvedName))
                    }
                    if (emailMatch != null) {
                        userDoc(uid).update(
                            mapOf(
                                "linkedStudentId" to emailMatch.id,
                                "linkedStudentCode" to emailMatch.studentCode,
                                "linkedPeerId" to peerIdForStudentCode(emailMatch.studentCode),
                                "activePortalView" to PortalRole.STUDENT.name,
                                "updatedAt" to FieldValue.serverTimestamp(),
                            )
                        ).await()
                        upsertStudentPublicProfileBestEffort(
                            ownerUid = uid,
                            studentCode = emailMatch.studentCode,
                            displayName = emailMatch.fullName,
                            classLevel = emailMatch.classLevel,
                            batchName = emailMatch.batchName,
                            dpBase64 = emailMatch.dpBase64,
                            demoData = emailMatch.demoData,
                        )
                        return Result.success(
                            emailMatch to "Welcome back ${emailMatch.fullName} (${emailMatch.studentCode})!"
                        )
                    }

                    // 2. Auto-enroll the new Gmail student with a fresh unique Student ID
                    val ref = userDoc(uid).collection("students").document()
                    path = ref.path
                    val newCode = "SSA-2026-${(200..999).random()}"
                    val safeClass = request.classLevel.trim().ifBlank { "Class 10" }.take(60)
                    val safeBoard = request.board.trim().ifBlank { "CBSE" }.take(40)
                    val safeBatch = "Batch $safeClass".take(80)
                    val payload = mapOf(
                        "studentCode" to newCode,
                        "fullName" to resolvedName,
                        "classLevel" to safeClass,
                        "board" to safeBoard,
                        "batchName" to safeBatch,
                        "guardianName" to "Parent / Guardian",
                        "guardianPhone" to AcademyConstants.OFFICIAL_PHONE,
                        "studentEmail" to cleanGoogleEmail,
                        "enrolledCourses" to listOf("Classes 3–10 All Subjects Mastery"),
                        "active" to true,
                        "monthlyFeeAmount" to 1200L,
                        "walletPoints" to 150L,
                        "attendancePercent" to 100L,
                        "badges" to listOf("New Gmail Scholar"),
                        "demoData" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ).filterValues { it != null }
                    ref.set(payload).await()
                    publishToStudentDirectoryBestEffort(
                        ownerUid = uid,
                        studentCode = newCode,
                        fullName = resolvedName,
                        classLevel = safeClass,
                        board = safeBoard,
                        batchName = safeBatch,
                        studentEmail = cleanGoogleEmail,
                        enrolledCourses = listOf("Classes 3–10 All Subjects Mastery"),
                        monthlyFeeAmount = 1200L,
                        demoData = false,
                    )
                    userDoc(uid).update(
                        mapOf(
                            "linkedStudentId" to ref.id,
                            "linkedStudentCode" to newCode,
                            "linkedPeerId" to peerIdForStudentCode(newCode),
                            "activePortalView" to PortalRole.STUDENT.name,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                    upsertStudentPublicProfileBestEffort(
                        ownerUid = uid,
                        studentCode = newCode,
                        displayName = resolvedName,
                        classLevel = safeClass,
                        batchName = safeBatch,
                        dpBase64 = null,
                        demoData = false,
                    )
                    val created = StudentRecord(
                        id = ref.id,
                        studentCode = newCode,
                        fullName = resolvedName,
                        classLevel = safeClass,
                        board = safeBoard,
                        batchName = safeBatch,
                        guardianName = "Parent / Guardian",
                        guardianPhone = AcademyConstants.OFFICIAL_PHONE,
                        studentEmail = cleanGoogleEmail,
                        enrolledCourses = listOf("Classes 3–10 All Subjects Mastery"),
                        monthlyFeeAmount = 1200L,
                        walletPoints = 150L,
                        attendancePercent = 100L,
                        badges = listOf("New Gmail Scholar"),
                    )
                    Result.success(created to "Welcome $resolvedName! New Student Portal ready (ID: $newCode).")
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeStudent(studentId: String, studentName: String): Result<Unit> {
        var path = "users/unauthenticated/students/$studentId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("students").document(studentId)
            path = ref.path
            ref.delete().await()
            logAudit("CEO", "REMOVE_STUDENT", "students", "Removed student $studentName")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TEACHERS ---
    suspend fun addTeacher(
        fullName: String,
        specialization: String,
        assignedBatches: List<String>,
        phone: String,
        demoData: Boolean = false,
    ): Result<String> {
        var path = "users/unauthenticated/teachers"
        return try {
            val uid = requireUserId()
            require(fullName.trim().length >= 2) { "Teacher name is required." }
            val ref = userDoc(uid).collection("teachers").document()
            path = ref.path
            val teacherCode = "TCH-${(101..999).random()}"
            val payload = mapOf(
                "teacherCode" to teacherCode,
                "fullName" to fullName.trim().take(100),
                "specialization" to specialization.trim().take(120),
                "assignedBatches" to assignedBatches.take(10),
                "phone" to phone.trim().take(24),
                "canCreateExams" to true,
                "canGradeExams" to true,
                "canPublishNotices" to true,
                "canUploadMaterials" to true,
                "active" to true,
                "demoData" to demoData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            publishToTeacherDirectoryBestEffort(
                ownerUid = uid,
                teacherCode = teacherCode,
                fullName = fullName.trim().take(100),
                specialization = specialization.trim().take(120),
                assignedBatches = assignedBatches.take(10),
                phone = phone.trim().take(24),
                demoData = demoData,
            )
            logAudit("CEO", "ADD_TEACHER", "teachers", "Added teacher ${fullName.trim()} ($teacherCode)")
            Result.success(teacherCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun publishToTeacherDirectoryBestEffort(
        ownerUid: String,
        teacherCode: String,
        fullName: String,
        specialization: String,
        assignedBatches: List<String>,
        phone: String,
        demoData: Boolean,
    ) {
        runCatching {
            if (!isCurrentUserCeo()) return
            val safeId = teacherCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            if (safeId.length !in 3..40) return
            val dirRef = db.collection("teacher_directory").document(safeId)
            val existingSnap = dirRef.get().await()
            if (!existingSnap.exists()) {
                val payload = mapOf(
                    "ownerUid" to ownerUid,
                    "teacherCode" to safeId,
                    "fullName" to fullName.take(100),
                    "specialization" to specialization.take(120),
                    "assignedBatches" to assignedBatches.take(10),
                    "phone" to phone.take(24),
                    "active" to true,
                    "demoData" to demoData,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                dirRef.set(payload).await()
            }
        }
    }

    /**
     * Verifies a Teacher STRICTLY against the CEO-controlled /teacher_directory/{teacherCode}.
     * Rejects unauthorized users who do not hold an active CEO-issued Teacher ID & matching Name.
     */
    suspend fun activateTeacherPortalProfile(
        teacherCode: String,
        teacherName: String,
    ): Result<Pair<TeacherRecord, String>> {
        var path = "teacher_directory"
        return try {
            val uid = requireUserId()
            ensureWorkspaceInitialized(PortalRole.STUDENT).getOrThrow()
            val normalizedCode = teacherCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            val enteredName = teacherName.trim()
            require(normalizedCode.length in 3..40) { "Please enter a valid CEO-provided Teacher ID (e.g. TCH-102)." }
            require(enteredName.length >= 2) { "Please enter your registered Teacher Full Name." }

            // Strictly verify against CEO-published /teacher_directory/{teacherCode} (no local demo fallback!)
            path = "teacher_directory/$normalizedCode"
            val dirSnap = runCatching {
                db.collection("teacher_directory").document(normalizedCode).get().await()
            }.getOrNull()
            val dirEntry = if (dirSnap != null && dirSnap.exists()) {
                dirSnap.toObject(TeacherDirectoryEntry::class.java)
            } else null

            if (dirEntry == null || !dirEntry.active || !namesMatchLoosely(dirEntry.fullName, enteredName)) {
                return Result.failure(
                    SecurityException(
                        "Access Denied: No active CEO-registered Teacher found with ID $normalizedCode and Name \"$enteredName\". Please ask CEO ${AcademyConstants.FOUNDER_NAME} to issue your Teacher ID."
                    )
                )
            }

            // Transition users/{uid} to TEACHER with server-verified linkedTeacherCode BEFORE writing teachers subcollection
            userDoc(uid).update(
                mapOf(
                    "activePortalView" to PortalRole.TEACHER.name,
                    "linkedTeacherCode" to dirEntry.teacherCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            val existingTeachers = userDoc(uid).collection("teachers").get().await().toObjects(TeacherRecord::class.java)
            val existing = existingTeachers.firstOrNull { it.teacherCode.equals(normalizedCode, ignoreCase = true) }
            val linkedTeacher = if (existing != null) {
                existing
            } else {
                val ref = userDoc(uid).collection("teachers").document()
                path = ref.path
                val payload = mapOf(
                    "teacherCode" to dirEntry.teacherCode,
                    "fullName" to dirEntry.fullName.take(100),
                    "specialization" to dirEntry.specialization.take(120),
                    "assignedBatches" to dirEntry.assignedBatches.take(10),
                    "phone" to dirEntry.phone.take(24),
                    "canCreateExams" to true,
                    "canGradeExams" to true,
                    "canPublishNotices" to true,
                    "canUploadMaterials" to true,
                    "active" to true,
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                ref.set(payload).await()
                TeacherRecord(
                    id = ref.id,
                    teacherCode = dirEntry.teacherCode,
                    fullName = dirEntry.fullName,
                    specialization = dirEntry.specialization,
                    assignedBatches = dirEntry.assignedBatches,
                    phone = dirEntry.phone,
                )
            }
            userDoc(uid).update(
                mapOf(
                    "linkedTeacherId" to linkedTeacher.id,
                    "linkedTeacherCode" to dirEntry.teacherCode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(linkedTeacher to "Teacher ID ${linkedTeacher.teacherCode} verified! Welcome ${linkedTeacher.fullName}.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    /**
     * Verifies a Parent STRICTLY against their child's registered Student ID & Child Name in /student_directory.
     */
    suspend fun activateParentPortalProfile(
        studentCode: String,
        childName: String,
        googleEmail: String?,
    ): Result<Pair<StudentRecord, String>> {
        var path = "student_directory"
        return try {
            val uid = requireUserId()
            ensureWorkspaceInitialized(PortalRole.STUDENT).getOrThrow()
            val normalizedCode = studentCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            val enteredName = childName.trim()
            require(normalizedCode.length in 3..40) { "Please enter your child's Student ID (e.g. SSA-2026-101)." }
            require(enteredName.length >= 2) { "Please enter your child's Full Name." }

            path = "student_directory/$normalizedCode"
            val dirSnap = runCatching {
                db.collection("student_directory").document(normalizedCode).get().await()
            }.getOrNull()
            val dirEntry = if (dirSnap != null && dirSnap.exists()) {
                dirSnap.toObject(StudentDirectoryEntry::class.java)
            } else null

            if (dirEntry == null || !dirEntry.active || !namesMatchLoosely(dirEntry.fullName, enteredName)) {
                return Result.failure(
                    SecurityException(
                        "Access Denied: No active student found matching ID $normalizedCode and Name \"$enteredName\". Please confirm with CEO ${AcademyConstants.FOUNDER_NAME}."
                    )
                )
            }

            val existingStudents = userDoc(uid).collection("students").get().await().toObjects(StudentRecord::class.java)
            val existingMatch = existingStudents.firstOrNull {
                it.studentCode.equals(normalizedCode, ignoreCase = true)
            }

            val linkedChild = if (existingMatch != null) {
                existingMatch
            } else {
                val ref = userDoc(uid).collection("students").document()
                path = ref.path
                val payload = mapOf(
                    "studentCode" to dirEntry.studentCode,
                    "fullName" to dirEntry.fullName.take(100),
                    "classLevel" to dirEntry.classLevel.ifBlank { "Class 10" }.take(60),
                    "board" to dirEntry.board.ifBlank { "CBSE" }.take(40),
                    "batchName" to dirEntry.batchName.ifBlank { "Batch Alpha-10" }.take(80),
                    "guardianName" to (auth.currentUser?.displayName?.takeIf { it.isNotBlank() } ?: "Verified Parent").take(100),
                    "guardianPhone" to AcademyConstants.OFFICIAL_PHONE,
                    "studentEmail" to (dirEntry.studentEmail ?: googleEmail?.take(160)),
                    "enrolledCourses" to dirEntry.enrolledCourses.ifEmpty { listOf("Classes 3–10 All Subjects Mastery") }.take(10),
                    "active" to true,
                    "monthlyFeeAmount" to dirEntry.monthlyFeeAmount.coerceIn(0L, 500000L),
                    "walletPoints" to 100L,
                    "attendancePercent" to 100L,
                    "badges" to listOf("Parent Verified"),
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
                StudentRecord(
                    id = ref.id,
                    studentCode = dirEntry.studentCode,
                    fullName = dirEntry.fullName,
                    classLevel = dirEntry.classLevel.ifBlank { "Class 10" },
                    board = dirEntry.board.ifBlank { "CBSE" },
                    batchName = dirEntry.batchName.ifBlank { "Batch Alpha-10" },
                    guardianName = auth.currentUser?.displayName ?: "Verified Parent",
                    guardianPhone = AcademyConstants.OFFICIAL_PHONE,
                    studentEmail = dirEntry.studentEmail ?: googleEmail,
                    enrolledCourses = dirEntry.enrolledCourses.ifEmpty { listOf("Classes 3–10 All Subjects Mastery") },
                    monthlyFeeAmount = dirEntry.monthlyFeeAmount,
                )
            }

            userDoc(uid).update(
                mapOf(
                    "activePortalView" to PortalRole.PARENT.name,
                    "linkedStudentId" to linkedChild.id,
                    "linkedStudentCode" to dirEntry.studentCode,
                    "linkedPeerId" to peerIdForStudentCode(dirEntry.studentCode),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            return Result.success(linkedChild to "Parent Portal linked to ${linkedChild.fullName} (${linkedChild.studentCode}).")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateTeacherPermissions(
        teacherId: String,
        canCreateExams: Boolean,
        canGradeExams: Boolean,
        canPublishNotices: Boolean,
        canUploadMaterials: Boolean,
    ): Result<Unit> {
        var path = "users/unauthenticated/teachers/$teacherId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("teachers").document(teacherId)
            path = ref.path
            ref.update(
                mapOf(
                    "canCreateExams" to canCreateExams,
                    "canGradeExams" to canGradeExams,
                    "canPublishNotices" to canPublishNotices,
                    "canUploadMaterials" to canUploadMaterials,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "UPDATE_TEACHER_PERMS", "teachers", "Updated permissions for $teacherId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 80-MARK EXAMINATION SYSTEM ---
    suspend fun createExam(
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
        demoData: Boolean = false,
    ): Result<String> {
        var path = "users/unauthenticated/exams"
        return try {
            val uid = requireUserId()
            require(mcqMarks + saqMarks + laqMarks == 80L) {
                "Examination marks must total exactly 80 (currently ${mcqMarks + saqMarks + laqMarks})."
            }
            require(title.trim().length >= 2) { "Exam title is required." }
            val safeTargetMode = if (targetMode in setOf("ALL", "CLASS", "BATCH", "STUDENT_IDS", "STUDENT_NAMES")) targetMode else "ALL"
            val ref = userDoc(uid).collection("exams").document()
            path = ref.path
            val examCode = "EXM-2026-${(10..99).random()}"
            val effectiveQuestions = if (questions.isEmpty()) AcademyConstants.DEFAULT_QUESTION_BANK else questions
            val payload = mapOf(
                "examCode" to examCode,
                "title" to title.trim().take(140),
                "subject" to subject.trim().take(80),
                "classLevel" to classLevel.trim().take(60),
                "batchName" to batchName.trim().take(80),
                "examDate" to examDate.trim().take(40),
                "durationMinutes" to durationMinutes.coerceIn(15L, 300L),
                "totalMarks" to 80L,
                "mcqMarks" to mcqMarks,
                "saqMarks" to saqMarks,
                "laqMarks" to laqMarks,
                "status" to "PUBLISHED",
                "pdfQuestionUrl" to pdfQuestionUrl?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                "targetMode" to safeTargetMode,
                "targetStudentIds" to targetStudentIds.map { it.trim() }.filter { it.isNotEmpty() }.take(60),
                "targetStudentNames" to targetStudentNames.map { it.trim() }.filter { it.isNotEmpty() }.take(60),
                "proctoringEnabled" to proctoringEnabled,
                "questions" to effectiveQuestions.take(40).map { it.toMap() },
                "createdBy" to createdBy.trim().take(100),
                "demoData" to demoData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            logAudit("EXAM_ADMIN", "CREATE_EXAM_80", "exams", "Published 80-mark exam ${title.trim()} ($examCode) • Target: $safeTargetMode")
            Result.success(examCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- LIVE EXAM PROCTORING & INSTANT APP-SWITCH ALERTS ---
    suspend fun reportProctorEvent(
        exam: ExamRecord,
        student: StudentRecord,
        alertType: String,
        severity: String,
        details: String,
        switchCount: Long = 0L,
        recordingFileRef: String? = null,
    ): Result<String> {
        var path = "users/unauthenticated/proctor_alerts"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("proctor_alerts").document()
            path = ref.path
            val safeType = if (alertType in setOf("APP_SWITCH", "BACKGROUND_EXIT", "CAMERA_DENIED", "CAMERA_INTERRUPTED", "RECORDING_STARTED", "RECORDING_SAVED")) {
                alertType
            } else "APP_SWITCH"
            val safeSeverity = if (severity in setOf("CRITICAL", "WARNING", "INFO")) severity else "CRITICAL"
            val payload = mapOf(
                "examId" to exam.id.ifBlank { exam.examCode },
                "examTitle" to exam.title.take(140),
                "studentId" to student.id.ifBlank { student.studentCode },
                "studentName" to student.fullName.take(100),
                "studentCode" to student.studentCode.take(40),
                "alertType" to safeType,
                "severity" to safeSeverity,
                "details" to details.trim().take(600),
                "switchCount" to switchCount.coerceIn(0L, 1000L),
                "recordingFileRef" to recordingFileRef?.trim()?.takeIf { it.isNotEmpty() }?.take(300),
                "acknowledged" to (safeSeverity == "INFO"),
                "demoData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun acknowledgeProctorAlert(alertId: String, acknowledgedBy: String): Result<Unit> {
        var path = "users/unauthenticated/proctor_alerts/$alertId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("proctor_alerts").document(alertId)
            path = ref.path
            ref.update(
                mapOf(
                    "acknowledged" to true,
                    "acknowledgedBy" to acknowledgedBy.trim().take(100),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitStudentExam(
        exam: ExamRecord,
        student: StudentRecord,
        responsesByQid: Map<String, String>,
    ): Result<Long> {
        var path = "users/unauthenticated/submissions"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("submissions").document()
            path = ref.path

            var autoMcqScore = 0L
            val answerItems = exam.questions.map { q ->
                val resp = responsesByQid[q.qid]?.trim().orEmpty()
                val isAutoGradable = q.type in setOf("MCQ", "TRUE_FALSE", "FILL_BLANK")
                val awarded = if (isAutoGradable && resp.equals(q.correctAnswer.trim(), ignoreCase = true)) {
                    autoMcqScore += q.marks
                    q.marks
                } else {
                    0L
                }
                QuestionAnswerItem(
                    qid = q.qid,
                    type = q.type,
                    prompt = q.prompt,
                    response = resp.ifBlank { "(No answer submitted)" },
                    awardedMarks = awarded,
                    maxMarks = q.marks,
                )
            }

            val payload = mapOf(
                "examId" to exam.id,
                "examTitle" to exam.title.take(140),
                "studentId" to student.id,
                "studentName" to student.fullName.take(100),
                "studentCode" to student.studentCode.take(40),
                "answers" to answerItems.take(40).map { it.toMap() },
                "mcqScore" to autoMcqScore.coerceIn(0L, 80L),
                "saqScore" to 0L,
                "laqScore" to 0L,
                "totalScore" to autoMcqScore.coerceIn(0L, 80L),
                "maxMarks" to 80L,
                "status" to "SUBMITTED",
                "teacherFeedback" to "Auto-graded MCQ section. Pending teacher SAQ/LAQ evaluation.",
                "demoData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            logAudit("STUDENT", "SUBMIT_EXAM", "submissions", "${student.fullName} submitted ${exam.title} (Auto MCQ: $autoMcqScore)")
            Result.success(autoMcqScore)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun evaluateAndPublishSubmission(
        submission: ExamSubmissionRecord,
        saqScore: Long,
        laqScore: Long,
        feedback: String,
        publishResult: Boolean,
    ): Result<Unit> {
        var path = "users/unauthenticated/submissions/${submission.id}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("submissions").document(submission.id)
            path = ref.path
            val clampedSaq = saqScore.coerceIn(0L, 80L)
            val clampedLaq = laqScore.coerceIn(0L, 80L)
            val total = (submission.mcqScore + clampedSaq + clampedLaq).coerceIn(0L, 80L)
            val newStatus = if (publishResult) "PUBLISHED" else "EVALUATED"
            ref.update(
                mapOf(
                    "saqScore" to clampedSaq,
                    "laqScore" to clampedLaq,
                    "totalScore" to total,
                    "status" to newStatus,
                    "teacherFeedback" to feedback.trim().take(600),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("TEACHER", "EVALUATE_SUBMISSION", "submissions", "Evaluated ${submission.studentName} (${total}/80) -> $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ATTENDANCE ---
    suspend fun markAttendance(
        student: StudentRecord,
        status: String,
        markedBy: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/attendance"
        return try {
            val uid = requireUserId()
            val today = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
            val ref = userDoc(uid).collection("attendance").document()
            path = ref.path
            ref.set(
                mapOf(
                    "dateLabel" to today,
                    "batchName" to student.batchName.take(80),
                    "studentId" to student.id,
                    "studentName" to student.fullName.take(100),
                    "studentCode" to student.studentCode.take(40),
                    "status" to status,
                    "markedBy" to markedBy.take(100),
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            // Adjust student attendance metric gently
            val delta = when (status) {
                "PRESENT" -> 1L
                "ABSENT" -> -2L
                else -> 0L
            }
            val nextPct = (student.attendancePercent + delta).coerceIn(50L, 100L)
            userDoc(uid).collection("students").document(student.id).update(
                mapOf("attendancePercent" to nextPct, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- FEES & RAZORPAY / KOTAK811 UPI RECEIPTS ---
    suspend fun createFeeInvoice(
        student: StudentRecord,
        feeType: String,
        monthLabel: String,
        amount: Long,
    ): Result<String> {
        var path = "users/unauthenticated/fees"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("fees").document()
            path = ref.path
            val receiptNo = "SSA-RCP-2026-${(1000..9999).random()}"
            ref.set(
                mapOf(
                    "receiptNumber" to receiptNo,
                    "studentId" to student.id,
                    "studentName" to student.fullName.take(100),
                    "studentCode" to student.studentCode.take(40),
                    "feeType" to feeType,
                    "monthLabel" to monthLabel.trim().take(50),
                    "amount" to amount.coerceIn(0L, 500000L),
                    "status" to "PENDING",
                    "paymentMethod" to "UNPAID",
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "CREATE_FEE_INVOICE", "fees", "Created invoice $receiptNo for ${student.fullName} (INR $amount)")
            Result.success(receiptNo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun settleFeePayment(
        fee: FeeRecord,
        paymentMethod: String,
        transactionRef: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/fees/${fee.id}"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("fees").document(fee.id)
            path = ref.path
            val paidAt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            ref.update(
                mapOf(
                    "status" to "PAID",
                    "paymentMethod" to paymentMethod,
                    "transactionRef" to transactionRef.trim().take(120),
                    "paidAtLabel" to paidAt,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("PAYMENT", "FEE_PAID", "fees", "Settled ${fee.receiptNumber} INR ${fee.amount} via $paymentMethod ($transactionRef)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- STUDY MATERIALS & HOMEWORK ---
    suspend fun addStudyMaterial(
        title: String,
        materialType: String,
        subject: String,
        batchName: String,
        urlOrRef: String,
        summary: String?,
        uploadedBy: String,
        dueDateLabel: String?,
    ): Result<Unit> {
        var path = "users/unauthenticated/materials"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Material title is required." }
            val ref = userDoc(uid).collection("materials").document()
            path = ref.path
            val payload = mapOf(
                "title" to title.trim().take(140),
                "materialType" to materialType,
                "subject" to subject.trim().take(80),
                "batchName" to batchName.trim().take(80),
                "urlOrRef" to urlOrRef.trim().take(500),
                "summary" to summary?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                "uploadedBy" to uploadedBy.trim().take(100),
                "dueDateLabel" to dueDateLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "demoData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            logAudit("FACULTY", "UPLOAD_MATERIAL", "materials", "Uploaded $materialType: ${title.trim()}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CERTIFICATES WITH VERIFICATION QR HASH ---
    suspend fun issueCertificate(
        student: StudentRecord,
        courseName: String,
        marksObtained: Long,
        maxMarks: Long,
    ): Result<String> {
        var path = "users/unauthenticated/certificates"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("certificates").document()
            path = ref.path
            val safeMax = maxMarks.coerceIn(1L, 1000L)
            val safeMarks = marksObtained.coerceIn(0L, safeMax)
            val pct = ((safeMarks.toDouble() / safeMax.toDouble()) * 1000.0).roundToInt() / 10.0
            val grade = when {
                pct >= 90.0 -> "O (Outstanding)"
                pct >= 80.0 -> "A+ (Distinction)"
                pct >= 70.0 -> "A (First Class)"
                pct >= 60.0 -> "B+ (Merit)"
                else -> "B (Pass)"
            }
            val certNo = "SSA-CERT-2026-${(1000..9999).random()}"
            val issueDate = SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date())
            val hash = sha256Hex("$certNo|${student.studentCode}|$courseName|$safeMarks/$safeMax|${AcademyConstants.FOUNDER_NAME}").take(32)
            ref.set(
                mapOf(
                    "certificateNumber" to certNo,
                    "studentId" to student.id,
                    "studentName" to student.fullName.take(100),
                    "studentCode" to student.studentCode.take(40),
                    "courseName" to courseName.trim().take(140),
                    "marksObtained" to safeMarks,
                    "maxMarks" to safeMax,
                    "percentage" to pct,
                    "grade" to grade,
                    "issueDateLabel" to issueDate,
                    "directorName" to AcademyConstants.FOUNDER_NAME,
                    "status" to "ACTIVE",
                    "verificationHash" to hash,
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "ISSUE_CERTIFICATE", "certificates", "Issued $certNo to ${student.fullName}")
            Result.success(certNo)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeCertificate(certId: String, certNumber: String): Result<Unit> {
        var path = "users/unauthenticated/certificates/$certId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("certificates").document(certId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to "REVOKED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "REVOKE_CERTIFICATE", "certificates", "Revoked certificate $certNumber")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- GIFT WALLET & REWARDS (CEO-CONTROLLED) ---
    suspend fun awardWalletPoints(
        student: StudentRecord,
        points: Long,
        category: String,
        title: String,
        note: String?,
    ): Result<Unit> {
        var path = "users/unauthenticated/wallet_logs"
        return try {
            val uid = requireUserId()
            require(points > 0L) { "Points must be positive." }
            val ref = userDoc(uid).collection("wallet_logs").document()
            path = ref.path
            val payload = mapOf(
                "studentId" to student.id,
                "studentName" to student.fullName.take(100),
                "studentCode" to student.studentCode.take(40),
                "category" to category,
                "pointsDelta" to points.coerceAtMost(100000L),
                "title" to title.trim().take(140),
                "status" to "APPROVED",
                "note" to note?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
                "demoData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            userDoc(uid).collection("students").document(student.id).update(
                mapOf(
                    "walletPoints" to (student.walletPoints + points).coerceIn(0L, 1000000L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "AWARD_WALLET_POINTS", "wallet_logs", "Awarded +$points pts to ${student.fullName} ($title)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CEO-ONLY MYSTERY GIFT COUPON & SPIN WHEEL SYSTEM ---
    // Students CANNOT send gift/redemption requests to CEO. Only CEO creates Gift Numbers per Student ID.
    suspend fun createCeoGiftCoupon(
        studentCode: String,
        studentName: String,
        customGiftNumber: String?,
        secretGiftName: String,
        bonusPoints: Long = 0L,
        ceoNote: String? = null,
        demoData: Boolean = false,
    ): Result<String> {
        var path = "gift_coupons"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO / Director can create Gift Numbers."))
            }
            val cleanStudentCode = studentCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            val cleanGiftName = secretGiftName.trim().take(120)
            require(cleanStudentCode.length in 3..40) { "Please select or enter a valid Student ID." }
            require(cleanGiftName.length >= 2) { "Please enter the secret gift name." }

            val giftNumber = customGiftNumber
                ?.trim()
                ?.uppercase(Locale.US)
                ?.replace(Regex("[^A-Z0-9_\\-]"), "")
                ?.takeIf { it.length in 4..40 }
                ?: "SSA-GIFT-${(1000..9999).random()}"

            // Blend CEO's secret prize seamlessly with 7 other exciting academy items at a randomized slice index
            val decoys = AcademyConstants.DEFAULT_WHEEL_MYSTERY_ITEMS
                .filterNot { it.equals(cleanGiftName, ignoreCase = true) }
                .shuffled()
                .take(7)
            val segments = (decoys + cleanGiftName).shuffled()
            val winningIndex = segments.indexOfFirst { it.equals(cleanGiftName, ignoreCase = true) }.coerceAtLeast(0)

            val ref = db.collection("gift_coupons").document(giftNumber)
            path = ref.path
            val payload = mapOf(
                "giftNumber" to giftNumber,
                "studentCode" to cleanStudentCode,
                "studentName" to studentName.trim().ifBlank { "Student $cleanStudentCode" }.take(100),
                "secretGiftName" to cleanGiftName,
                "wheelSegments" to segments,
                "winningSliceIndex" to winningIndex.toLong(),
                "bonusPoints" to bonusPoints.coerceIn(0L, 100000L),
                "status" to "UNSPUN",
                "issuedBy" to "${AcademyConstants.FOUNDER_NAME} (CEO)",
                "ceoNote" to ceoNote?.trim()?.takeIf { it.isNotEmpty() }?.take(400),
                "demoData" to demoData,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            logAudit("CEO", "CREATE_GIFT_COUPON", "gift_coupons", "Assigned Mystery Gift #$giftNumber to $cleanStudentCode")
            Result.success(giftNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun lookupGiftCouponByNumber(giftNumber: String, expectedStudentCode: String): Result<GiftCouponRecord> {
        var path = "gift_coupons"
        return try {
            requireUserId()
            val cleanCode = giftNumber.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            require(cleanCode.length in 4..40) { "Please enter a valid Gift Number (e.g. SSA-GIFT-2026)." }
            path = "gift_coupons/$cleanCode"
            val snap = db.collection("gift_coupons").document(cleanCode).get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalArgumentException("Gift Number $cleanCode was not found."))
            }
            val coupon = snap.toObject(GiftCouponRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: return Result.failure(IllegalStateException("Unable to read Gift Number $cleanCode."))
            if (coupon.status == "REVOKED") {
                return Result.failure(IllegalArgumentException("Gift Number $cleanCode has been revoked by CEO."))
            }
            if (!isCurrentUserCeo() && !coupon.studentCode.equals(expectedStudentCode.trim(), ignoreCase = true)) {
                return Result.failure(SecurityException("Gift Number $cleanCode is assigned to a different Student ID."))
            }
            Result.success(coupon)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun revealGiftCouponOnSpin(coupon: GiftCouponRecord, activeStudent: StudentRecord?): Result<Unit> {
        var path = "gift_coupons/${coupon.giftNumber}"
        return try {
            val uid = requireUserId()
            if (coupon.status != "UNSPUN") {
                return Result.success(Unit)
            }
            val revealTime = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date())
            db.collection("gift_coupons").document(coupon.giftNumber).update(
                mapOf(
                    "status" to "REVEALED",
                    "revealedAtLabel" to revealTime,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Credit optional bonus points to the student's local wallet balance if present
            if (coupon.bonusPoints > 0L && activeStudent != null) {
                runCatching {
                    userDoc(uid).collection("students").document(activeStudent.id).update(
                        mapOf(
                            "walletPoints" to (activeStudent.walletPoints + coupon.bonusPoints).coerceIn(0L, 1000000L),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateGiftCouponStatusAsCeo(giftNumber: String, newStatus: String): Result<Unit> {
        var path = "gift_coupons/$giftNumber"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO can update gift coupon delivery status."))
            }
            db.collection("gift_coupons").document(giftNumber).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "GIFT_COUPON_$newStatus", "gift_coupons", "Marked Gift #$giftNumber as $newStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- ANNOUNCEMENTS ---
    suspend fun publishAnnouncement(
        title: String,
        body: String,
        category: String,
        targetAudience: String,
        publishedBy: String,
        pinned: Boolean,
    ): Result<Unit> {
        var path = "users/unauthenticated/announcements"
        return try {
            val uid = requireUserId()
            require(title.trim().length >= 2 && body.trim().length >= 2) { "Title and message are required." }
            val ref = userDoc(uid).collection("announcements").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "body" to body.trim().take(1200),
                    "category" to category,
                    "targetAudience" to targetAudience,
                    "publishedBy" to publishedBy.trim().take(100),
                    "pinned" to pinned,
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("NOTICE", "PUBLISH_ANNOUNCEMENT", "announcements", "Published: ${title.trim()}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ADMISSION ENQUIRIES ---
    suspend fun submitEnquiry(
        applicantName: String,
        phone: String,
        email: String?,
        interestedProgramme: String,
        classLevel: String,
        message: String?,
    ): Result<Unit> {
        var path = "users/unauthenticated/enquiries"
        return try {
            val uid = requireUserId()
            require(applicantName.trim().length >= 2) { "Applicant name is required." }
            require(phone.trim().length >= 6) { "Phone number is required." }
            val ref = userDoc(uid).collection("enquiries").document()
            path = ref.path
            val payload = mapOf(
                "applicantName" to applicantName.trim().take(100),
                "phone" to phone.trim().take(24),
                "email" to email?.trim()?.takeIf { it.isNotEmpty() }?.take(160),
                "interestedProgramme" to interestedProgramme.trim().take(120),
                "classLevel" to classLevel.trim().take(60),
                "message" to message?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                "status" to "NEW",
                "demoData" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateEnquiryStatus(enquiryId: String, status: String): Result<Unit> {
        var path = "users/unauthenticated/enquiries/$enquiryId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("enquiries").document(enquiryId)
            path = ref.path
            ref.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "UPDATE_ENQUIRY", "enquiries", "Enquiry $enquiryId -> $status")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DOUBT CLEARING BOX (AI + CEO ANSWERS) ---
    suspend fun createDoubt(
        askedByName: String,
        askedByRole: String,
        subject: String,
        question: String,
    ): Result<String> {
        var path = "users/unauthenticated/doubts"
        return try {
            val uid = requireUserId()
            require(subject.trim().length >= 2) { "Subject is required." }
            require(question.trim().length >= 2) { "Please enter your doubt." }
            val ref = userDoc(uid).collection("doubts").document()
            path = ref.path
            ref.set(
                mapOf(
                    "askedByName" to askedByName.trim().take(100),
                    "askedByRole" to askedByRole,
                    "subject" to subject.trim().take(80),
                    "question" to question.trim().take(1000),
                    "status" to "OPEN",
                    "demoData" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveAiDoubtAnswer(doubtId: String, aiAnswer: String, hasCeoAnswer: Boolean): Result<Unit> {
        var path = "users/unauthenticated/doubts/$doubtId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("doubts").document(doubtId)
            path = ref.path
            val nextStatus = if (hasCeoAnswer) "RESOLVED" else "AI_ANSWERED"
            ref.update(
                mapOf(
                    "aiAnswer" to aiAnswer.trim().take(4000),
                    "status" to nextStatus,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveCeoDoubtAnswer(
        doubtId: String,
        ceoAnswer: String,
        ceoName: String = AcademyConstants.FOUNDER_NAME,
    ): Result<Unit> {
        var path = "users/unauthenticated/doubts/$doubtId"
        return try {
            val uid = requireUserId()
            require(ceoAnswer.trim().length >= 2) { "Please enter a reply." }
            val ref = userDoc(uid).collection("doubts").document(doubtId)
            path = ref.path
            ref.update(
                mapOf(
                    "ceoAnswer" to ceoAnswer.trim().take(2000),
                    "ceoAnsweredBy" to "$ceoName (Founder & Director)".take(100),
                    "status" to "CEO_ANSWERED",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", "ANSWER_DOUBT", "doubts", "CEO answered doubt $doubtId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- REALISTIC DEMO DATA SEEDER (CLEARLY MARKED demoData = true) ---
    suspend fun seedDemoWorkspace(): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val root = userDoc(uid)
            path = root.path
            val batch = db.batch()
            val now = FieldValue.serverTimestamp()

            // Courses covering every category in prompt
            val demoCourses = listOf(
                "demo_course_acad_1" to mapOf(
                    "title" to "Classes 3–10 All Subjects Mastery",
                    "category" to "ACADEMIC",
                    "boardOrLevel" to "WBBSE • CBSE • ICSE",
                    "duration" to "12 Months",
                    "monthlyFee" to 1200L,
                    "registrationFee" to 500L,
                    "teacherName" to "Shibajit Garai",
                    "description" to "Structured foundation coaching across Mathematics, Science, English, SST, and weekly 80-mark mock assessments.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_acad_2" to mapOf(
                    "title" to "Classes 11–12 Pure Science Group",
                    "category" to "ACADEMIC",
                    "boardOrLevel" to "WBBSE • CBSE • ICSE",
                    "duration" to "24 Months",
                    "monthlyFee" to 2200L,
                    "registrationFee" to 1000L,
                    "teacherName" to "Dr. Ananya Chatterjee",
                    "description" to "Physics, Chemistry, Mathematics & Biology board + competitive entrance mentorship with hands-on practical lab.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_comp_1" to mapOf(
                    "title" to "Master Computer & Coding (Python, Java, C, HTML)",
                    "category" to "COMPUTER",
                    "boardOrLevel" to "Basic • Advance • Master",
                    "duration" to "12 Months",
                    "monthlyFee" to 1500L,
                    "registrationFee" to 600L,
                    "teacherName" to "Arjun Sen",
                    "description" to "MS Office (Word, Excel, PowerPoint), Computer Hardware, Web HTML, Python, Java, and C programming.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_eng_1" to mapOf(
                    "title" to "Spoken English & Grammar Fluency",
                    "category" to "SPOKEN_ENGLISH",
                    "boardOrLevel" to "Beginner to Executive",
                    "duration" to "6 Months",
                    "monthlyFee" to 950L,
                    "registrationFee" to 400L,
                    "teacherName" to "Priya Mukherjee",
                    "description" to "Interactive public speaking, pronunciation drills, debate labs, and complete English Grammar mastery.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_lang_1" to mapOf(
                    "title" to "Foreign Languages (Japanese, French, Chinese, Italian)",
                    "category" to "FOREIGN_LANGUAGE",
                    "boardOrLevel" to "JLPT / DELF / HSK Prep",
                    "duration" to "9 Months",
                    "monthlyFee" to 1600L,
                    "registrationFee" to 500L,
                    "teacherName" to "Rohan Dasgupta",
                    "description" to "Conversational fluency, script mastery, and international certification readiness in 4 global languages.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_lab_1" to mapOf(
                    "title" to "Physics & Chemistry Practical Science Lab",
                    "category" to "PRACTICAL_SCIENCE",
                    "boardOrLevel" to "Classes 9–12 Hands-on Lab",
                    "duration" to "10 Months",
                    "monthlyFee" to 1100L,
                    "registrationFee" to 450L,
                    "teacherName" to "Dr. Ananya Chatterjee",
                    "description" to "Real laboratory titration, optics bench, electrical circuits, and board practical exam viva preparation.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_course_ai_1" to mapOf(
                    "title" to "Robotics & Artificial Intelligence Lab",
                    "category" to "ROBOTICS_AI",
                    "boardOrLevel" to "Arduino • Sensors • ML",
                    "duration" to "8 Months",
                    "monthlyFee" to 1800L,
                    "registrationFee" to 750L,
                    "teacherName" to "Arjun Sen",
                    "description" to "Build autonomous line-following robots, IoT smart sensors, and introductory Python AI projects.",
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            demoCourses.forEach { (docId, data) ->
                batch.set(root.collection("courses").document(docId), data)
            }

            // Teachers
            val demoTeachers = listOf(
                "demo_teacher_1" to mapOf(
                    "teacherCode" to "TCH-001",
                    "fullName" to "Shibajit Garai",
                    "specialization" to "Founder & Director • Science & Smart Education",
                    "assignedBatches" to listOf("Batch Alpha-10", "Pure Science-12"),
                    "phone" to "+91 94328 68734",
                    "canCreateExams" to true,
                    "canGradeExams" to true,
                    "canPublishNotices" to true,
                    "canUploadMaterials" to true,
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_teacher_2" to mapOf(
                    "teacherCode" to "TCH-102",
                    "fullName" to "Dr. Ananya Chatterjee",
                    "specialization" to "Pure Science (Physics & Chemistry Lab)",
                    "assignedBatches" to listOf("Pure Science-12", "Lab Scholars-11"),
                    "phone" to "+91 98301 11220",
                    "canCreateExams" to true,
                    "canGradeExams" to true,
                    "canPublishNotices" to true,
                    "canUploadMaterials" to true,
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_teacher_3" to mapOf(
                    "teacherCode" to "TCH-103",
                    "fullName" to "Arjun Sen",
                    "specialization" to "Computer Programming, Robotics & AI",
                    "assignedBatches" to listOf("Coding Pro-A", "Robotics AI-1"),
                    "phone" to "+91 98304 55671",
                    "canCreateExams" to true,
                    "canGradeExams" to true,
                    "canPublishNotices" to false,
                    "canUploadMaterials" to true,
                    "active" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            demoTeachers.forEach { (docId, data) ->
                batch.set(root.collection("teachers").document(docId), data)
            }

            // Students
            val demoStudents = listOf(
                "demo_student_1" to mapOf(
                    "studentCode" to "SSA-2026-101",
                    "fullName" to "Aarav Banerjee",
                    "classLevel" to "Class 12 Pure Science",
                    "board" to "CBSE",
                    "batchName" to "Pure Science-12",
                    "guardianName" to "Subhashish Banerjee",
                    "guardianPhone" to "+91 98310 44120",
                    "assignedTeacherId" to "demo_teacher_2",
                    "enrolledCourses" to listOf("Classes 11–12 Pure Science Group", "Robotics & Artificial Intelligence Lab"),
                    "active" to true,
                    "monthlyFeeAmount" to 2200L,
                    "walletPoints" to 850L,
                    "attendancePercent" to 96L,
                    "badges" to listOf("80-Mark Topper", "95%+ Attendance", "Robotics Star"),
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_student_2" to mapOf(
                    "studentCode" to "SSA-2026-102",
                    "fullName" to "Ishita Roy",
                    "classLevel" to "Class 10",
                    "board" to "ICSE",
                    "batchName" to "Batch Alpha-10",
                    "guardianName" to "Debasish Roy",
                    "guardianPhone" to "+91 98311 77892",
                    "assignedTeacherId" to "demo_teacher_1",
                    "enrolledCourses" to listOf("Classes 3–10 All Subjects Mastery", "Spoken English & Grammar Fluency"),
                    "active" to true,
                    "monthlyFeeAmount" to 1600L,
                    "walletPoints" to 620L,
                    "attendancePercent" to 94L,
                    "badges" to listOf("Orator Gold", "Consistent Learner"),
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
                "demo_student_3" to mapOf(
                    "studentCode" to "SSA-2026-103",
                    "fullName" to "Ritam Ghosh",
                    "classLevel" to "Class 9",
                    "board" to "WBBSE",
                    "batchName" to "Coding Pro-A",
                    "guardianName" to "Partha Ghosh",
                    "guardianPhone" to "+91 98312 88901",
                    "assignedTeacherId" to "demo_teacher_3",
                    "enrolledCourses" to listOf("Master Computer & Coding (Python, Java, C, HTML)", "Foreign Languages (Japanese, French, Chinese, Italian)"),
                    "active" to true,
                    "monthlyFeeAmount" to 1500L,
                    "walletPoints" to 490L,
                    "attendancePercent" to 91L,
                    "badges" to listOf("Python Ninja", "Rising Scholar"),
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                ),
            )
            demoStudents.forEach { (docId, data) ->
                batch.set(root.collection("students").document(docId), data)
            }

            // 80-Mark Demo Exam (30 MCQ + 20 SAQ + 30 LAQ = 80)
            batch.set(
                root.collection("exams").document("demo_exam_1"),
                mapOf(
                    "examCode" to "EXM-2026-80A",
                    "title" to "Sunsshine Half-Yearly STEM & Coding Assessment (Demo)",
                    "subject" to "Physics, Coding & Robotics",
                    "classLevel" to "Class 10–12",
                    "batchName" to "Pure Science-12",
                    "examDate" to "18 Dec 2026",
                    "durationMinutes" to 90L,
                    "totalMarks" to 80L,
                    "mcqMarks" to 30L,
                    "saqMarks" to 20L,
                    "laqMarks" to 30L,
                    "status" to "PUBLISHED",
                    "pdfQuestionUrl" to "https://sunsshineacademy.edu/papers/EXM-2026-80A.pdf",
                    "questions" to AcademyConstants.DEFAULT_QUESTION_BANK.map { it.toMap() },
                    "createdBy" to "Shibajit Garai",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Published Exam Submission
            batch.set(
                root.collection("submissions").document("demo_sub_1"),
                mapOf(
                    "examId" to "demo_exam_1",
                    "examTitle" to "Sunsshine Half-Yearly STEM & Coding Assessment (Demo)",
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "answers" to listOf(
                        QuestionAnswerItem("q_mcq_1", "MCQ", "Newton's Second Law", "Newton's Second Law", 10L, 10L).toMap(),
                        QuestionAnswerItem("q_saq_1", "SAQ", "Exothermic vs Endothermic", "Heat released vs heat absorbed with lab examples.", 18L, 20L).toMap(),
                        QuestionAnswerItem("q_laq_1", "LAQ", "Motion derivation & Robotics Case Study", "Complete graphical proof and Python alert loop.", 27L, 30L).toMap(),
                    ),
                    "mcqScore" to 30L,
                    "saqScore" to 18L,
                    "laqScore" to 27L,
                    "totalScore" to 75L,
                    "maxMarks" to 80L,
                    "status" to "PUBLISHED",
                    "teacherFeedback" to "Outstanding analytical clarity in Physics & Robotics case study! Keep aiming for 80/80.",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Pending Submission for Teacher Evaluation
            batch.set(
                root.collection("submissions").document("demo_sub_2"),
                mapOf(
                    "examId" to "demo_exam_1",
                    "examTitle" to "Sunsshine Half-Yearly STEM & Coding Assessment (Demo)",
                    "studentId" to "demo_student_2",
                    "studentName" to "Ishita Roy",
                    "studentCode" to "SSA-2026-102",
                    "answers" to listOf(
                        QuestionAnswerItem("q_mcq_1", "MCQ", "Newton's Law", "Newton's Second Law", 10L, 10L).toMap(),
                        QuestionAnswerItem("q_saq_1", "SAQ", "Exothermic vs Endothermic", "Exothermic releases energy to surroundings.", 0L, 20L).toMap(),
                        QuestionAnswerItem("q_laq_1", "LAQ", "Motion derivation & Case Study", "Derived v=u+at and drafted sensor flow.", 0L, 30L).toMap(),
                    ),
                    "mcqScore" to 20L,
                    "saqScore" to 0L,
                    "laqScore" to 0L,
                    "totalScore" to 20L,
                    "maxMarks" to 80L,
                    "status" to "SUBMITTED",
                    "teacherFeedback" to "Auto-graded MCQ (20/30). Awaiting Teacher SAQ & LAQ grading.",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Fees (one PAID, one PENDING for instant payment testing!)
            batch.set(
                root.collection("fees").document("demo_fee_1"),
                mapOf(
                    "receiptNumber" to "SSA-RCP-2026-8801",
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "feeType" to "MONTHLY_TUITION",
                    "monthLabel" to "November 2026",
                    "amount" to 2200L,
                    "status" to "PAID",
                    "paymentMethod" to "UPI",
                    "transactionRef" to "UPI-KOTAK-9432868734-NOV",
                    "paidAtLabel" to "05 Nov 2026, 06:15 PM",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("fees").document("demo_fee_2"),
                mapOf(
                    "receiptNumber" to "SSA-RCP-2026-8902",
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "feeType" to "MONTHLY_TUITION",
                    "monthLabel" to "December 2026",
                    "amount" to 2200L,
                    "status" to "PENDING",
                    "paymentMethod" to "UNPAID",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("fees").document("demo_fee_3"),
                mapOf(
                    "receiptNumber" to "SSA-RCP-2026-8903",
                    "studentId" to "demo_student_2",
                    "studentName" to "Ishita Roy",
                    "studentCode" to "SSA-2026-102",
                    "feeType" to "MONTHLY_TUITION",
                    "monthLabel" to "December 2026",
                    "amount" to 1600L,
                    "status" to "PENDING",
                    "paymentMethod" to "UNPAID",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Study Materials
            batch.set(
                root.collection("materials").document("demo_mat_1"),
                mapOf(
                    "title" to "Class 12 Physics Optics & Practical Lab Manual (PDF)",
                    "materialType" to "PDF_NOTE",
                    "subject" to "Physics Practical",
                    "batchName" to "Pure Science-12",
                    "urlOrRef" to "https://sunsshineacademy.edu/notes/optics-lab-2026.pdf",
                    "summary" to "Complete ray diagrams, focal length experiment tables, and viva questions.",
                    "uploadedBy" to "Dr. Ananya Chatterjee",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("materials").document("demo_mat_2"),
                mapOf(
                    "title" to "Python & Robotics Sensor Automation Workshop (Video)",
                    "materialType" to "VIDEO_LECTURE",
                    "subject" to "Robotics & AI",
                    "batchName" to "Coding Pro-A",
                    "urlOrRef" to "https://sunsshineacademy.edu/videos/robotics-python-01",
                    "summary" to "Step-by-step live build of an obstacle-avoiding smart bot.",
                    "uploadedBy" to "Arjun Sen",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("materials").document("demo_mat_3"),
                mapOf(
                    "title" to "Weekend Assignment: Quadratic Equations & Python Loops",
                    "materialType" to "HOMEWORK",
                    "subject" to "Mathematics & Coding",
                    "batchName" to "Batch Alpha-10",
                    "urlOrRef" to "Submit in class notebook or upload PDF link",
                    "summary" to "Solve Exercise 4.3 (Q1–Q10) and write a Python prime checker.",
                    "uploadedBy" to "Shibajit Garai",
                    "dueDateLabel" to "15 Dec 2026",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Certificate with QR Hash
            batch.set(
                root.collection("certificates").document("demo_cert_1"),
                mapOf(
                    "certificateNumber" to "SSA-CERT-2026-0001",
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "courseName" to "Robotics & Artificial Intelligence Lab",
                    "marksObtained" to 75L,
                    "maxMarks" to 80L,
                    "percentage" to 93.8,
                    "grade" to "O (Outstanding)",
                    "issueDateLabel" to "01 Dec 2026",
                    "directorName" to AcademyConstants.FOUNDER_NAME,
                    "status" to "ACTIVE",
                    "verificationHash" to sha256Hex("SSA-CERT-2026-0001|SSA-2026-101|75/80|Shibajit Garai").take(32),
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Gift Wallet Log (CEO-issued reward only — students cannot request gifts)
            batch.set(
                root.collection("wallet_logs").document("demo_wallet_1"),
                mapOf(
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "category" to "EXAM_TOPPER",
                    "pointsDelta" to 500L,
                    "title" to "80-Mark STEM Assessment Distinction Bonus",
                    "status" to "APPROVED",
                    "note" to "Awarded by Founder & Director Shibajit Garai (Demo Data)",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Announcements
            batch.set(
                root.collection("announcements").document("demo_notice_1"),
                mapOf(
                    "title" to "Winter 80-Mark Scholarship Examination Schedule Released",
                    "body" to "All WBBSE, CBSE, and ICSE batches (Classes 3–12) will appear for the 80-mark online + lab evaluation on 18 Dec 2026. Top performers earn Gift Wallet bonuses & merit certificates.",
                    "category" to "EXAM_NOTICE",
                    "targetAudience" to "ALL",
                    "publishedBy" to "Shibajit Garai (Founder & Director)",
                    "pinned" to true,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("announcements").document("demo_notice_2"),
                mapOf(
                    "title" to "December Tuition Fee Reminder & Instant Kotak811 UPI / Razorpay Receipts",
                    "body" to "Parents and students can clear December monthly fees online using UPI (9432868734@kotakbank) or Razorpay directly inside the portal to download verified receipts.",
                    "category" to "FEE_REMINDER",
                    "targetAudience" to "PARENTS",
                    "publishedBy" to "Sunsshine Accounts Desk",
                    "pinned" to false,
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Admission Enquiry
            batch.set(
                root.collection("enquiries").document("demo_enq_1"),
                mapOf(
                    "applicantName" to "Soham Chatterjee",
                    "phone" to "+91 98740 22319",
                    "email" to "soham.parent@example.com",
                    "interestedProgramme" to "Classes 11–12 Pure Science + Robotics & AI",
                    "classLevel" to "Class 11 (CBSE)",
                    "message" to "Looking for evening batch timings and Physics/Chemistry practical lab schedule.",
                    "status" to "NEW",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Attendance
            batch.set(
                root.collection("attendance").document("demo_att_1"),
                mapOf(
                    "dateLabel" to "10 Dec 2026",
                    "batchName" to "Pure Science-12",
                    "studentId" to "demo_student_1",
                    "studentName" to "Aarav Banerjee",
                    "studentCode" to "SSA-2026-101",
                    "status" to "PRESENT",
                    "markedBy" to "Dr. Ananya Chatterjee",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Demo Doubts (Student & Teacher) with AI + CEO answers
            batch.set(
                root.collection("doubts").document("demo_doubt_1"),
                mapOf(
                    "askedByName" to "Aarav Banerjee (SSA-2026-101)",
                    "askedByRole" to "STUDENT",
                    "subject" to "Physics & Coding",
                    "question" to "What is the easiest way to remember Fleming's Left-Hand Rule vs Right-Hand Rule for the 80-mark exam?",
                    "aiAnswer" to "Think 'Left = Motor (Force)', 'Right = Generator (Induced Current)'. Thumb = Motion/Force, Forefinger = Magnetic Field (N->S), Middle finger = Current. Practice 2 diagram questions before the exam!",
                    "ceoAnswer" to "Great question Aarav! Always draw the 3 mutually perpendicular axes in your SAQ answer sheet — that guarantees full marks in WBBSE, CBSE, and ICSE evaluation.",
                    "ceoAnsweredBy" to "Shibajit Garai (Founder & Director)",
                    "status" to "CEO_ANSWERED",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )
            batch.set(
                root.collection("doubts").document("demo_doubt_2"),
                mapOf(
                    "askedByName" to "Arjun Sen (TCH-103)",
                    "askedByRole" to "TEACHER",
                    "subject" to "Robotics & AI Lab",
                    "question" to "Can we add a hands-on Arduino Ultrasonic Sensor project question as the 15-mark Case Study in next week's exam?",
                    "aiAnswer" to "Yes! Frame the case study around an obstacle-avoiding campus rover: ask students to (1) calculate distance from pulse echo time, (2) write the threshold logic in Python/C++, and (3) sketch the HC-SR04 wiring pins.",
                    "status" to "AI_ANSWERED",
                    "demoData" to true,
                    "createdAt" to now,
                    "updatedAt" to now,
                )
            )

            // Mark demoSeeded = true on profile (and link default demo Student ID for student accounts if unset)
            val profileUpdate = mutableMapOf<String, Any>(
                "demoSeeded" to true,
                "updatedAt" to now,
            )
            val existingProfileSnap = runCatching { root.get().await() }.getOrNull()
            if (existingProfileSnap != null && existingProfileSnap.getString("linkedStudentCode").isNullOrBlank()) {
                profileUpdate["linkedStudentId"] = "demo_student_1"
                profileUpdate["linkedStudentCode"] = "SSA-2026-101"
                profileUpdate["linkedPeerId"] = peerIdForStudentCode("SSA-2026-101")
            }
            batch.update(root, profileUpdate)
            batch.commit().await()

            // Best-effort publish demo student public profiles for Student Chat & DP display (name-only, no raw Student ID)
            upsertStudentPublicProfileBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-101",
                displayName = "Aarav Banerjee",
                classLevel = "Class 12 Pure Science",
                batchName = "Pure Science-12",
                dpBase64 = null,
                demoData = true,
            )
            upsertStudentPublicProfileBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-102",
                displayName = "Ishita Roy",
                classLevel = "Class 10",
                batchName = "Batch Alpha-10",
                dpBase64 = null,
                demoData = true,
            )
            upsertStudentPublicProfileBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-103",
                displayName = "Ritam Ghosh",
                classLevel = "Class 9",
                batchName = "Coding Pro-A",
                dpBase64 = null,
                demoData = true,
            )

            // Best-effort publish demo student IDs to /student_directory so students testing CEO ID login can verify SSA-2026-101/102/103
            publishToStudentDirectoryBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-101",
                fullName = "Aarav Banerjee",
                classLevel = "Class 12 Pure Science",
                board = "CBSE",
                batchName = "Pure Science-12",
                studentEmail = null,
                enrolledCourses = listOf("Classes 11–12 Pure Science Group", "Robotics & Artificial Intelligence Lab"),
                monthlyFeeAmount = 2200L,
                demoData = true,
            )
            publishToStudentDirectoryBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-102",
                fullName = "Ishita Roy",
                classLevel = "Class 10",
                board = "ICSE",
                batchName = "Batch Alpha-10",
                studentEmail = null,
                enrolledCourses = listOf("Classes 3–10 All Subjects Mastery", "Spoken English & Grammar Fluency"),
                monthlyFeeAmount = 1600L,
                demoData = true,
            )
            publishToStudentDirectoryBestEffort(
                ownerUid = uid,
                studentCode = "SSA-2026-103",
                fullName = "Ritam Ghosh",
                classLevel = "Class 9",
                board = "WBBSE",
                batchName = "Coding Pro-A",
                studentEmail = null,
                enrolledCourses = listOf("Master Computer & Coding (Python, Java, C, HTML)", "Foreign Languages (Japanese, French, Chinese, Italian)"),
                monthlyFeeAmount = 1500L,
                demoData = true,
            )

            // Best-effort publish demo teachers to /teacher_directory when signed in as CEO
            publishToTeacherDirectoryBestEffort(
                ownerUid = uid,
                teacherCode = "TCH-001",
                fullName = "Shibajit Garai",
                specialization = "Founder & Director • Science & Smart Education",
                assignedBatches = listOf("Batch Alpha-10", "Pure Science-12"),
                phone = "+91 94328 68734",
                demoData = true,
            )
            publishToTeacherDirectoryBestEffort(
                ownerUid = uid,
                teacherCode = "TCH-102",
                fullName = "Dr. Ananya Chatterjee",
                specialization = "Pure Science (Physics & Chemistry Lab)",
                assignedBatches = listOf("Pure Science-12", "Lab Scholars-11"),
                phone = "+91 98301 11220",
                demoData = true,
            )
            publishToTeacherDirectoryBestEffort(
                ownerUid = uid,
                teacherCode = "TCH-103",
                fullName = "Arjun Sen",
                specialization = "Computer Programming, Robotics & AI",
                assignedBatches = listOf("Coding Pro-A", "Robotics AI-1"),
                phone = "+91 98304 55671",
                demoData = true,
            )

            // Best-effort seed 1 demo CEO mystery gift coupon for SSA-2026-101 when signed in as CEO
            if (isCurrentUserCeo()) {
                runCatching {
                    val demoCouponRef = db.collection("gift_coupons").document("SSA-GIFT-2026")
                    if (!demoCouponRef.get().await().exists()) {
                        createCeoGiftCoupon(
                            studentCode = "SSA-2026-101",
                            studentName = "Aarav Banerjee",
                            customGiftNumber = "SSA-GIFT-2026",
                            secretGiftName = "Robotics Starter Kit",
                            bonusPoints = 150L,
                            ceoNote = "Congratulations on your 80-Mark STEM Distinction! — Shibajit Garai",
                            demoData = true,
                        )
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- STUDENT PROFILE PHOTO (DP) & NAME-ONLY STUDENT-TO-STUDENT CHAT ---

    fun observeStudentPublicProfiles(): Flow<List<StudentPublicProfile>> = flow {
        val uid = requireUserId()
        val path = "student_profiles"
        emitAll(
            db.collection("student_profiles")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudentPublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase(Locale.US) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun updateStudentDp(student: StudentRecord, dpBase64: String): Result<Unit> {
        var path = "users/unauthenticated/students/${student.id}"
        return try {
            val uid = requireUserId()
            require(dpBase64.isNotBlank() && dpBase64.length <= 140_000) {
                "Selected image is too large. Please pick a smaller photo."
            }
            // Ensure callerPeerId is synced on users/{uid} before updating /student_profiles/{peerId}
            val peerId = peerIdForStudentCode(student.studentCode)
            runCatching {
                userDoc(uid).update(
                    mapOf(
                        "linkedPeerId" to peerId,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            if (student.id.isNotBlank()) {
                val studentRef = userDoc(uid).collection("students").document(student.id)
                path = studentRef.path
                studentRef.update(
                    mapOf(
                        "dpBase64" to dpBase64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            val publicRef = db.collection("student_profiles").document(peerId)
            path = publicRef.path
            val existing = publicRef.get().await()
            if (existing.exists()) {
                publicRef.update(
                    mapOf(
                        "displayName" to student.fullName.trim().take(100),
                        "classLevel" to student.classLevel.trim().take(60),
                        "batchName" to student.batchName.trim().take(80),
                        "dpBase64" to dpBase64,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                publicRef.set(
                    mapOf(
                        "peerId" to peerId,
                        "ownerUid" to uid,
                        "displayName" to student.fullName.trim().take(100),
                        "classLevel" to student.classLevel.trim().take(60),
                        "batchName" to student.batchName.trim().take(80),
                        "codeHash" to studentCodeHash(student.studentCode),
                        "dpBase64" to dpBase64,
                        "demoData" to student.demoData,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    /**
     * Publishes all students in the user's workspace to /student_profiles/{peerId} (best-effort)
     * so existing accounts immediately see classmates in Student Chat without re-seeding.
     */
    suspend fun syncWorkspaceStudentsToPublicProfiles(targetUid: String? = null): Result<Int> {
        return try {
            val uid = targetUid ?: requireUserId()
            val studentsSnap = userDoc(uid).collection("students").get().await()
            var syncedCount = 0
            for (doc in studentsSnap.documents) {
                val student = doc.toObject(StudentRecord::class.java) ?: continue
                if (student.studentCode.isBlank()) continue
                upsertStudentPublicProfileBestEffort(
                    ownerUid = uid,
                    studentCode = student.studentCode,
                    displayName = student.fullName,
                    classLevel = student.classLevel,
                    batchName = student.batchName,
                    dpBase64 = student.dpBase64,
                    demoData = student.demoData,
                )
                syncedCount++
            }
            Result.success(syncedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Ensures users/{uid}.linkedPeerId equals [peerId] BEFORE querying or writing /student_chats.
     * Prevents PERMISSION_DENIED on first-time chat open when linkedPeerId was not yet backfilled.
     */
    private suspend fun ensureCallerLinkedPeerId(uid: String, peerId: String) {
        val cleanPeer = peerId.trim()
        if (cleanPeer.length !in 6..40) return
        val docRef = userDoc(uid)
        val snap = runCatching { docRef.get().await() }.getOrNull()
        val currentPeer = snap?.getString("linkedPeerId")
        if (snap != null && snap.exists() && currentPeer == cleanPeer) {
            return
        }
        try {
            docRef.update(
                mapOf(
                    "linkedPeerId" to cleanPeer,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
        }
    }

    fun observeStudentChatMessages(
        myPeerId: String,
        partnerPeerId: String,
        onError: ((String) -> Unit)? = null,
    ): Flow<List<StudentChatMessage>> = flow {
        val uid = requireUserId()
        val cleanMe = myPeerId.trim()
        val cleanPartner = partnerPeerId.trim()
        if (cleanMe.length < 6 || cleanPartner.length < 6 || cleanMe == cleanPartner) {
            emit(emptyList())
            return@flow
        }
        val isCeo = isCurrentUserCeo()
        // CRITICAL: Sync users/{uid}.linkedPeerId BEFORE attaching the listener so Firestore
        // security rule callerPeerId() matches participants on the very first snapshot!
        if (!isCeo) {
            ensureCallerLinkedPeerId(uid, cleanMe)
        }
        val roomId = chatRoomId(cleanMe, cleanPartner)
        val path = "student_chats/$roomId/messages"
        val query = if (isCeo) {
            db.collection("student_chats").document(roomId).collection("messages")
        } else {
            db.collection("student_chats").document(roomId).collection("messages")
                .whereArrayContains("participants", cleanMe)
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(StudentChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareBy<StudentChatMessage> { it.createdAt?.seconds ?: Long.MAX_VALUE }
                                .thenBy { it.createdAt?.nanoseconds ?: Int.MAX_VALUE }
                                .thenBy { it.id }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    onError?.invoke(
                        firestoreError?.localizedMessage
                            ?: error.localizedMessage
                            ?: "Unable to load chat messages. Tap Retry."
                    )
                    emit(emptyList())
                }
        )
    }

    suspend fun sendStudentChatMessage(
        me: StudentRecord,
        myDpBase64: String?,
        partner: StudentPublicProfile,
        text: String?,
        imageBase64: String?,
    ): Result<Unit> {
        var path = "student_chats"
        return try {
            val uid = requireUserId()
            val cleanText = text?.trim()?.takeIf { it.isNotEmpty() }?.take(1200)
            val cleanImg = imageBase64?.takeIf { it.isNotBlank() && it.length <= 280_000 }
            require(cleanText != null || cleanImg != null) { "Please type a message or attach a photo." }

            val myPeerId = peerIdForStudentCode(me.studentCode)
            val partnerPeerId = partner.peerId.trim()
            require(partnerPeerId.length >= 6 && partnerPeerId != myPeerId) {
                "Please select a valid classmate to message."
            }

            // Ensure caller's users/{uid}.linkedPeerId matches myPeerId for Firestore rule check
            ensureCallerLinkedPeerId(uid, myPeerId)

            // Ensure sender also has a discoverable public profile so the classmate sees sender's Name & DP
            upsertStudentPublicProfileBestEffort(
                ownerUid = uid,
                studentCode = me.studentCode,
                displayName = me.fullName,
                classLevel = me.classLevel,
                batchName = me.batchName,
                dpBase64 = myDpBase64 ?: me.dpBase64,
                demoData = me.demoData,
            )

            val safeSenderName = me.fullName.trim().let { if (it.length >= 2) it else "Sunsshine Student" }.take(100)
            val safeRecipientName = partner.displayName.trim().let { if (it.length >= 2) it else "Classmate" }.take(100)

            val roomId = chatRoomId(myPeerId, partnerPeerId)
            val ref = db.collection("student_chats").document(roomId).collection("messages").document()
            path = ref.path
            val payload = mapOf(
                "roomId" to roomId,
                "senderUid" to uid,
                "senderPeerId" to myPeerId,
                "senderName" to safeSenderName,
                "senderDpBase64" to (myDpBase64 ?: me.dpBase64)?.takeIf { it.isNotBlank() && it.length <= 140_000 },
                "recipientPeerId" to partnerPeerId,
                "recipientName" to safeRecipientName,
                "participants" to listOf(myPeerId, partnerPeerId).sorted(),
                "text" to cleanText,
                "imageBase64" to cleanImg,
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudentChatMessage(roomId: String, messageId: String): Result<Unit> {
        var path = "student_chats/$roomId/messages/$messageId"
        return try {
            requireUserId()
            val ref = db.collection("student_chats").document(roomId).collection("messages").document(messageId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- UNIVERSAL DELETE OPERATIONS ACROSS ALL PORTALS & SECTIONS ---

    private suspend fun deleteSubcollectionDoc(
        subcollection: String,
        docId: String,
        auditRole: String,
        auditAction: String,
        auditDetails: String,
    ): Result<Unit> {
        var path = "users/unauthenticated/$subcollection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Record ID is required." }
            val ref = userDoc(uid).collection(subcollection).document(docId)
            path = ref.path
            ref.delete().await()
            logAudit(auditRole, auditAction, subcollection, auditDetails)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCourse(courseId: String, title: String) =
        deleteSubcollectionDoc("courses", courseId, "CEO", "DELETE_COURSE", "Deleted course: $title")

    suspend fun deleteTeacher(teacherId: String, fullName: String) =
        deleteSubcollectionDoc("teachers", teacherId, "CEO", "DELETE_TEACHER", "Deleted teacher: $fullName")

    suspend fun deleteExam(examId: String, title: String) =
        deleteSubcollectionDoc("exams", examId, "FACULTY", "DELETE_EXAM", "Deleted exam: $title")

    suspend fun deleteSubmission(submissionId: String, studentName: String) =
        deleteSubcollectionDoc("submissions", submissionId, "FACULTY", "DELETE_SUBMISSION", "Deleted submission of $studentName")

    suspend fun deleteAttendance(attendanceId: String, studentName: String) =
        deleteSubcollectionDoc("attendance", attendanceId, "FACULTY", "DELETE_ATTENDANCE", "Deleted attendance log for $studentName")

    suspend fun deleteFee(feeId: String, receiptNumber: String) =
        deleteSubcollectionDoc("fees", feeId, "CEO", "DELETE_FEE", "Deleted fee invoice: $receiptNumber")

    suspend fun deleteMaterial(materialId: String, title: String) =
        deleteSubcollectionDoc("materials", materialId, "USER", "DELETE_MATERIAL", "Deleted study material: $title")

    suspend fun deleteCertificate(certId: String, certNumber: String) =
        deleteSubcollectionDoc("certificates", certId, "CEO", "DELETE_CERTIFICATE", "Deleted certificate: $certNumber")

    suspend fun deleteWalletLog(logId: String, title: String) =
        deleteSubcollectionDoc("wallet_logs", logId, "CEO", "DELETE_WALLET_LOG", "Deleted wallet log: $title")

    suspend fun deleteAnnouncement(noticeId: String, title: String) =
        deleteSubcollectionDoc("announcements", noticeId, "USER", "DELETE_ANNOUNCEMENT", "Deleted notice: $title")

    suspend fun deleteEnquiry(enquiryId: String, applicantName: String) =
        deleteSubcollectionDoc("enquiries", enquiryId, "CEO", "DELETE_ENQUIRY", "Deleted enquiry from $applicantName")

    suspend fun deleteDoubt(doubtId: String) =
        deleteSubcollectionDoc("doubts", doubtId, "USER", "DELETE_DOUBT", "Deleted doubt: $doubtId")

    suspend fun deleteProctorAlert(alertId: String) =
        deleteSubcollectionDoc("proctor_alerts", alertId, "FACULTY", "DELETE_PROCTOR_ALERT", "Deleted proctor alert: $alertId")

    suspend fun deleteGiftCoupon(giftNumber: String): Result<Unit> {
        var path = "gift_coupons/$giftNumber"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO can delete gift coupons."))
            }
            val ref = db.collection("gift_coupons").document(giftNumber)
            path = ref.path
            ref.delete().await()
            logAudit("CEO", "DELETE_GIFT_COUPON", "gift_coupons", "Deleted Gift #$giftNumber")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CEO PUBLIC FRONT-PAGE SHOWCASE (MULTI-IMAGE RESULTS, FESTIVALS & OCCASIONS) ---

    suspend fun publishAcademyShowcasePost(
        title: String,
        comment: String,
        category: String,
        studentHighlightName: String?,
        resultHighlight: String?,
        eventDateLabel: String?,
        imagesBase64: List<String>,
        pinned: Boolean,
    ): Result<String> {
        var path = "academy_showcase"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO ${AcademyConstants.FOUNDER_NAME} can publish to the Academy Front Page."))
            }
            val cleanTitle = title.trim().take(140)
            val cleanComment = comment.trim().take(1500)
            val validCategories = setOf("LAST_YEAR_RESULT", "FESTIVAL", "OCCASION", "ACHIEVEMENT", "CAMPUS_EVENT")
            val safeCategory = if (category in validCategories) category else "OCCASION"
            val cleanImages = imagesBase64
                .map { it.trim() }
                .filter { it.length in 20..160_000 }
                .take(4)

            require(cleanTitle.length >= 2) { "Please enter a title (at least 2 characters)." }
            require(cleanComment.length >= 2) { "Please write a CEO comment or caption for this post." }
            require(cleanImages.isNotEmpty()) { "Please attach at least 1 photo (up to 4 photos per post)." }

            val ref = db.collection("academy_showcase").document()
            path = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "comment" to cleanComment,
                "category" to safeCategory,
                "studentHighlightName" to studentHighlightName?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "resultHighlight" to resultHighlight?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                "eventDateLabel" to eventDateLabel?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                "imagesBase64" to cleanImages,
                "pinned" to pinned,
                "publishedBy" to "${AcademyConstants.FOUNDER_NAME} (CEO)",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            logAudit("CEO", "PUBLISH_SHOWCASE_POST", "academy_showcase", "Published \"$cleanTitle\" (${cleanImages.size} photo(s), $safeCategory)")
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleShowcasePostPinned(postId: String, pinned: Boolean): Result<Unit> {
        var path = "academy_showcase/$postId"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO can pin or unpin front-page posts."))
            }
            val ref = db.collection("academy_showcase").document(postId)
            path = ref.path
            ref.update(
                mapOf(
                    "pinned" to pinned,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAudit("CEO", if (pinned) "PIN_SHOWCASE_POST" else "UNPIN_SHOWCASE_POST", "academy_showcase", "Updated pin state for $postId")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAcademyShowcasePost(postId: String, title: String): Result<Unit> {
        var path = "academy_showcase/$postId"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO can delete front-page posts."))
            }
            val ref = db.collection("academy_showcase").document(postId)
            path = ref.path
            ref.delete().await()
            logAudit("CEO", "DELETE_SHOWCASE_POST", "academy_showcase", "Deleted front-page post \"$title\"")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD SHARED PDF STUDY NOTES (CHUNKED FIRESTORE STORAGE UP TO 5.2 MB) ---

    suspend fun uploadAcademyPdfNote(
        title: String,
        subject: String,
        classLevel: String,
        batchName: String,
        fileName: String,
        fileSizeBytes: Long,
        chunksBase64: List<String>,
        summary: String?,
        uploadedBy: String,
    ): Result<String> {
        var path = "academy_pdf_notes"
        return try {
            val uid = requireUserId()
            val isCeo = isCurrentUserCeo()
            val cleanTitle = title.trim().take(140)
            val cleanSubject = subject.trim().take(80)
            val cleanClass = classLevel.trim().ifBlank { "All Classes" }.take(60)
            val cleanBatch = batchName.trim().ifBlank { "All Batches" }.take(80)
            val cleanFileName = fileName.trim().let { if (it.lowercase(Locale.US).endsWith(".pdf")) it else "$it.pdf" }.take(140)

            require(cleanTitle.length >= 2) { "PDF note title must be at least 2 characters." }
            require(cleanSubject.length >= 2) { "Subject is required." }
            require(chunksBase64.isNotEmpty() && chunksBase64.size <= 16) { "PDF file is empty or exceeds the 5.2 MB cloud limit." }
            require(fileSizeBytes in 10L..6_000_000L) { "PDF size must be between 10 bytes and 5.2 MB." }

            val noteRef = db.collection("academy_pdf_notes").document()
            path = noteRef.path

            // 1. Write all binary Base64 chunks first so students never observe an incomplete PDF
            chunksBase64.forEachIndexed { idx, chunkData ->
                val chunkRef = noteRef.collection("chunks").document("chunk_$idx")
                path = chunkRef.path
                chunkRef.set(
                    mapOf(
                        "chunkIndex" to idx,
                        "ownerUid" to uid,
                        "dataBase64" to chunkData,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // 2. Write metadata document
            path = noteRef.path
            val payload = mapOf(
                "title" to cleanTitle,
                "subject" to cleanSubject,
                "classLevel" to cleanClass,
                "batchName" to cleanBatch,
                "fileName" to cleanFileName,
                "fileSizeBytes" to fileSizeBytes,
                "chunkCount" to chunksBase64.size,
                "summary" to summary?.trim()?.takeIf { it.isNotEmpty() }?.take(600),
                "uploadedBy" to uploadedBy.trim().ifBlank { AcademyConstants.FOUNDER_NAME }.take(100),
                "uploaderUid" to uid,
                "uploaderRole" to if (isCeo) "CEO" else "TEACHER",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            noteRef.set(payload).await()
            logAudit(if (isCeo) "CEO" else "TEACHER", "UPLOAD_PDF_NOTE", "academy_pdf_notes", "Uploaded PDF \"$cleanTitle\" ($cleanFileName)")
            Result.success(noteRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun downloadAcademyPdfChunks(
        noteId: String,
        expectedChunks: Int,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Result<List<String>> {
        var path = "academy_pdf_notes/$noteId/chunks"
        return try {
            requireUserId()
            val total = expectedChunks.coerceIn(1, 16)
            val result = mutableListOf<String>()
            for (idx in 0 until total) {
                val chunkRef = db.collection("academy_pdf_notes").document(noteId)
                    .collection("chunks").document("chunk_$idx")
                path = chunkRef.path
                val snap = chunkRef.get().await()
                val b64 = snap.getString("dataBase64")
                    ?: error("Missing PDF chunk ${idx + 1} of $total.")
                result.add(b64)
                onProgress(idx + 1, total)
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAcademyPdfNote(note: PdfNoteRecord): Result<Unit> {
        var path = "academy_pdf_notes/${note.id}"
        return try {
            requireUserId()
            val noteRef = db.collection("academy_pdf_notes").document(note.id)
            for (idx in 0 until note.chunkCount.coerceIn(0, 16)) {
                runCatching {
                    noteRef.collection("chunks").document("chunk_$idx").delete().await()
                }
            }
            noteRef.delete().await()
            logAudit("FACULTY", "DELETE_PDF_NOTE", "academy_pdf_notes", "Deleted PDF \"${note.title}\"")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLOUD EXAM PROCTORING VIDEO RECORDINGS (UPLOAD BY STUDENT, VERIFICATION BY CEO) ---

    suspend fun uploadProctorRecording(
        exam: ExamRecord,
        student: StudentRecord,
        fileName: String,
        fileSizeBytes: Long,
        durationSeconds: Long,
        appSwitchCount: Long,
        thumbnailBase64: String?,
        chunksBase64: List<String>,
    ): Result<String> {
        var path = "proctor_recordings"
        return try {
            val uid = requireUserId()
            require(chunksBase64.isNotEmpty() && chunksBase64.size <= 16) { "Recorded video is empty or exceeds cloud limit." }
            val recRef = db.collection("proctor_recordings").document()
            path = recRef.path

            // 1. Upload video binary chunks first
            chunksBase64.forEachIndexed { idx, chunkData ->
                val chunkRef = recRef.collection("chunks").document("chunk_$idx")
                path = chunkRef.path
                chunkRef.set(
                    mapOf(
                        "chunkIndex" to idx,
                        "ownerUid" to uid,
                        "dataBase64" to chunkData,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            // 2. Write recording metadata document for CEO Vault
            path = recRef.path
            val payload = mapOf(
                "examId" to exam.id.ifBlank { exam.examCode }.take(128),
                "examCode" to exam.examCode.ifBlank { "EXM" }.take(40),
                "examTitle" to exam.title.ifBlank { "Sunsshine Exam" }.take(140),
                "studentId" to student.id.ifBlank { student.studentCode }.take(128),
                "studentName" to student.fullName.ifBlank { "Sunsshine Student" }.take(100),
                "studentCode" to student.studentCode.ifBlank { "SSA-STUDENT" }.take(40),
                "studentUid" to uid,
                "fileName" to fileName.trim().take(160),
                "mimeType" to "video/mp4",
                "fileSizeBytes" to fileSizeBytes.coerceIn(10L, 7_000_000L),
                "durationSeconds" to durationSeconds.coerceIn(0L, 18_000L),
                "chunkCount" to chunksBase64.size,
                "appSwitchCount" to appSwitchCount.coerceIn(0L, 1000L),
                "thumbnailBase64" to thumbnailBase64?.takeIf { it.isNotBlank() && it.length <= 90_000 },
                "verificationStatus" to "PENDING_REVIEW",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            recRef.set(payload).await()
            Result.success(recRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun downloadProctorRecordingChunks(
        recordingId: String,
        expectedChunks: Int,
        onProgress: (Int, Int) -> Unit = { _, _ -> },
    ): Result<List<String>> {
        var path = "proctor_recordings/$recordingId/chunks"
        return try {
            requireUserId()
            val total = expectedChunks.coerceIn(1, 16)
            val chunks = mutableListOf<String>()
            for (idx in 0 until total) {
                val chunkRef = db.collection("proctor_recordings").document(recordingId)
                    .collection("chunks").document("chunk_$idx")
                path = chunkRef.path
                val snap = chunkRef.get().await()
                val b64 = snap.getString("dataBase64")
                    ?: error("Missing video segment ${idx + 1} of $total.")
                chunks.add(b64)
                onProgress(idx + 1, total)
            }
            Result.success(chunks)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun reviewProctorRecordingAsCeo(
        recordingId: String,
        verificationStatus: String,
        ceoReviewNote: String?,
    ): Result<Unit> {
        var path = "proctor_recordings/$recordingId"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO ${AcademyConstants.FOUNDER_NAME} can verify exam videos."))
            }
            val safeStatus = if (verificationStatus in setOf("PENDING_REVIEW", "VERIFIED_CLEAN", "FLAGGED_CHEATING")) {
                verificationStatus
            } else {
                "VERIFIED_CLEAN"
            }
            val ref = db.collection("proctor_recordings").document(recordingId)
            path = ref.path
            val updateMap = mutableMapOf<String, Any>(
                "verificationStatus" to safeStatus,
                "reviewedBy" to "${AcademyConstants.FOUNDER_NAME} (CEO)",
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!ceoReviewNote.isNullOrBlank()) {
                updateMap["ceoReviewNote"] = ceoReviewNote.trim().take(600)
            }
            ref.update(updateMap).await()
            logAudit("CEO", "VERIFY_PROCTOR_VIDEO", "proctor_recordings", "Marked recording $recordingId as $safeStatus")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteProctorRecordingAsCeo(recording: ProctorRecordingRecord): Result<Unit> {
        var path = "proctor_recordings/${recording.id}"
        return try {
            requireUserId()
            if (!isCurrentUserCeo()) {
                return Result.failure(SecurityException("Only CEO can delete exam proctoring videos."))
            }
            val recRef = db.collection("proctor_recordings").document(recording.id)
            for (idx in 0 until recording.chunkCount.coerceIn(0, 16)) {
                runCatching {
                    recRef.collection("chunks").document("chunk_$idx").delete().await()
                }
            }
            recRef.delete().await()
            logAudit("CEO", "DELETE_PROCTOR_VIDEO", "proctor_recordings", "Deleted exam video for ${recording.studentName} (${recording.examCode})")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    companion object {
        fun sha256Hex(input: String): String {
            val bytes = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }.uppercase(Locale.US)
        }

        fun studentCodeHash(studentCode: String): String {
            val normalized = studentCode.trim().uppercase(Locale.US).replace(Regex("[^A-Z0-9_\\-]"), "")
            return sha256Hex(normalized)
        }

        fun peerIdForStudentCode(studentCode: String): String {
            val hash = studentCodeHash(studentCode).lowercase(Locale.US)
            return "peer_${hash.take(16)}"
        }

        fun chatRoomId(peerA: String, peerB: String): String {
            return listOf(peerA.trim(), peerB.trim()).sorted().joinToString("__")
        }
    }
}
