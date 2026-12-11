const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const DATABASE_ID = "ai-studio-android-sunsshin-69cd7b76-24c0-473e-aaa8-7686ebc74190";
const RULES = fs.readFileSync("firestore.rules", "utf8");

let testEnv;

const pastTime = () => new Date(Date.now() - 1500);

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      host: "127.0.0.1",
      port: 8085,
      rules: RULES,
    },
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

function dbFor(uid, tokenOptions = {}) {
  if (!uid) {
    return testEnv.unauthenticatedContext().firestore({ databaseId: DATABASE_ID });
  }
  return testEnv.authenticatedContext(uid, tokenOptions).firestore({ databaseId: DATABASE_ID });
}

describe("Sunsshine Academy Firestore Zero-Trust Security Rules", () => {
  it("denies unauthenticated reads and writes globally", async () => {
    const anonDb = dbFor(null);
    await assertFails(anonDb.doc("users/alice").get());
    await assertFails(anonDb.collection("users/alice/courses").get());
    await assertFails(
      anonDb.doc("users/alice/doubts/d1").set({
        askedByName: "Anon",
        askedByRole: "STUDENT",
        subject: "Physics",
        question: "What is F=ma?",
        status: "OPEN",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
  });

  it("enforces owner workspace isolation and rejects forged admin email_verified=false", async () => {
    const aliceDb = dbFor("alice");
    const bobDb = dbFor("bob");
    const spoofedAdminDb = dbFor("mallory", {
      email: "shibajitgarai624@gmail.com",
      email_verified: false,
    });
    const verifiedAdminDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });

    await assertSucceeds(
      aliceDb.doc("users/alice").set({
        userId: "alice",
        displayName: "Alice Student",
        email: "alice@example.com",
        activePortalView: "STUDENT",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Bob cannot read or write Alice's workspace
    await assertFails(bobDb.doc("users/alice").get());
    await assertFails(bobDb.collection("users/alice/students").get());

    // Spoofed unverified admin email is rejected
    await assertFails(spoofedAdminDb.doc("users/alice").get());

    // Verified CEO Shibajit Garai can read Alice's workspace
    await assertSucceeds(verifiedAdminDb.doc("users/alice").get());
  });

  it("rejects @DocumentId 'id' payload field on writes", async () => {
    const aliceDb = dbFor("alice");
    await assertFails(
      aliceDb.doc("users/alice/courses/c1").set({
        id: "c1",
        title: "Pure Science",
        category: "ACADEMIC",
        boardOrLevel: "CBSE Class 12",
        duration: "12 Months",
        monthlyFee: 1800,
        registrationFee: 500,
        teacherName: "Dr. Ananya",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
  });

  it("enforces strict 80-mark validation on examinations (accepts 80, rejects 70)", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const baseExam = {
      examCode: "EXM-2026-8001",
      title: "Physics Unit Assessment",
      subject: "Physics",
      classLevel: "Class 12",
      batchName: "Pure Science-12",
      examDate: "20 Dec 2026",
      durationMinutes: 90,
      status: "PUBLISHED",
      questions: [],
      createdBy: "Shibajit Garai",
      demoData: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    };

    // Valid 30 + 20 + 30 = 80
    await assertSucceeds(
      ceoDb.doc("users/ceo_uid/exams/e_valid").set({
        ...baseExam,
        totalMarks: 80,
        mcqMarks: 30,
        saqMarks: 20,
        laqMarks: 30,
      })
    );

    // Invalid total 70
    await assertFails(
      ceoDb.doc("users/ceo_uid/exams/e_invalid_total").set({
        ...baseExam,
        totalMarks: 70,
        mcqMarks: 30,
        saqMarks: 20,
        laqMarks: 20,
      })
    );

    // Invalid split (sum 75 != 80 even if totalMarks says 80)
    await assertFails(
      ceoDb.doc("users/ceo_uid/exams/e_invalid_split").set({
        ...baseExam,
        totalMarks: 80,
        mcqMarks: 25,
        saqMarks: 20,
        laqMarks: 30,
      })
    );
  });

  it("allows empty subcollection list queries for owner without permission error", async () => {
    const aliceDb = dbFor("alice");
    await assertSucceeds(aliceDb.collection("users/alice/courses").get());
    await assertSucceeds(aliceDb.collection("users/alice/doubts").get());
    await assertSucceeds(aliceDb.collection("users/alice/exams").get());
  });

  it("enforces terminal locks on PAID fees, PUBLISHED submissions, and REVOKED certificates", async () => {
    const aliceDb = dbFor("alice");
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });

    // Create PAID fee
    await assertSucceeds(
      aliceDb.doc("users/alice/fees/f1").set({
        receiptNumber: "RCP-2026-001",
        studentId: "stu1",
        studentName: "Aarav Chatterjee",
        studentCode: "SUN-2026-0101",
        feeType: "MONTHLY_TUITION",
        monthLabel: "December 2026",
        amount: 1800,
        status: "PAID",
        paymentMethod: "UPI",
        transactionRef: "UPI-KOTAK-123456",
        paidAtLabel: "10 Dec 2026",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-admin owner cannot tamper with a PAID fee
    await assertFails(
      aliceDb.doc("users/alice/fees/f1").update({
        amount: 0,
        updatedAt: pastTime(),
      })
    );

    // Create PUBLISHED submission
    await assertSucceeds(
      aliceDb.doc("users/alice/submissions/s1").set({
        examId: "e1",
        examTitle: "Physics 80-Mark Test",
        studentId: "stu1",
        studentName: "Aarav Chatterjee",
        studentCode: "SUN-2026-0101",
        answers: [],
        mcqScore: 28,
        saqScore: 18,
        laqScore: 26,
        totalScore: 72,
        maxMarks: 80,
        status: "PUBLISHED",
        teacherFeedback: "Excellent!",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-admin cannot modify PUBLISHED submission
    await assertFails(
      aliceDb.doc("users/alice/submissions/s1").update({
        totalScore: 80,
        updatedAt: pastTime(),
      })
    );

    // Only CEO can issue real certificates; non-admin cannot reactivate a REVOKED certificate
    await assertSucceeds(
      ceoDb.doc("users/alice/certificates/cert1").set({
        certificateNumber: "CERT-SUN-2026-01",
        studentId: "stu1",
        studentName: "Aarav Chatterjee",
        studentCode: "SUN-2026-0101",
        courseName: "Pure Science & Robotics",
        marksObtained: 74,
        maxMarks: 80,
        percentage: 92.5,
        grade: "A+",
        issueDateLabel: "10 Dec 2026",
        directorName: "Shibajit Garai",
        status: "REVOKED",
        verificationHash: "a1b2c3d4e5f60718",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-admin cannot reactivate a REVOKED certificate
    await assertFails(
      aliceDb.doc("users/alice/certificates/cert1").update({
        status: "ACTIVE",
        updatedAt: pastTime(),
      })
    );
  });

  it("supports Doubt Clearing Box (create, AI answer, CEO answer) and immutable audit_logs", async () => {
    const aliceDb = dbFor("alice");

    // Post doubt
    await assertSucceeds(
      aliceDb.doc("users/alice/doubts/d1").set({
        askedByName: "Aarav Chatterjee",
        askedByRole: "STUDENT",
        subject: "Physics",
        question: "Why does centripetal acceleration point toward the center?",
        status: "OPEN",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Save AI Tutor answer
    await assertSucceeds(
      aliceDb.doc("users/alice/doubts/d1").update({
        aiAnswer: "Because velocity direction continuously turns inward toward the center.",
        status: "AI_ANSWERED",
        updatedAt: pastTime(),
      })
    );

    // Save CEO Shibajit Garai answer
    await assertSucceeds(
      aliceDb.doc("users/alice/doubts/d1").update({
        ceoAnswer: "Draw velocity vectors at two nearby points — delta-v always points radially inward!",
        ceoAnsweredBy: "Shibajit Garai (CEO & Founder)",
        status: "RESOLVED",
        updatedAt: pastTime(),
      })
    );

    // Audit log is append-only (create succeeds, update & delete fail)
    await assertSucceeds(
      aliceDb.doc("users/alice/audit_logs/log1").set({
        actorRole: "CEO",
        action: "ANSWER_DOUBT",
        targetEntity: "DOUBT",
        details: "Published CEO answer to doubt d1",
        createdAt: pastTime(),
      })
    );
    await assertFails(
      aliceDb.doc("users/alice/audit_logs/log1").update({
        details: "Tampered log",
      })
    );
    await assertFails(aliceDb.doc("users/alice/audit_logs/log1").delete());
  });

  it("supports granular exam targeting (by Student ID/Name/Class/Batch) and live proctor_alerts", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const aliceDb = dbFor("alice");
    const bobDb = dbFor("bob");

    // CEO publishes targeted proctored exam by Student IDs
    await assertSucceeds(
      ceoDb.doc("users/alice/exams/e_targeted").set({
        examCode: "EXM-2026-9901",
        title: "AI Generated Robotics & Physics 80-Mark Test",
        subject: "Physics & Robotics",
        classLevel: "Class 12",
        batchName: "Pure Science-12",
        examDate: "24 Dec 2026",
        durationMinutes: 90,
        totalMarks: 80,
        mcqMarks: 30,
        saqMarks: 20,
        laqMarks: 30,
        status: "PUBLISHED",
        targetMode: "STUDENT_IDS",
        targetStudentIds: ["SSA-2026-101"],
        targetStudentNames: [],
        proctoringEnabled: true,
        questions: [],
        createdBy: "Shibajit Garai",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Log instant app-switch proctoring violation alert
    await assertSucceeds(
      aliceDb.doc("users/alice/proctor_alerts/pa1").set({
        examId: "e_targeted",
        examTitle: "AI Generated Robotics & Physics 80-Mark Test",
        studentId: "stu1",
        studentName: "Aarav Banerjee",
        studentCode: "SSA-2026-101",
        alertType: "APP_SWITCH",
        severity: "CRITICAL",
        details: "URGENT: Student switched apps during active exam (Violation #1).",
        switchCount: 1,
        recordingFileRef: "proctor_EXM-2026-9901_SSA-2026-101.mp4",
        acknowledged: false,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // CEO/Teacher acknowledges the alert
    await assertSucceeds(
      aliceDb.doc("users/alice/proctor_alerts/pa1").update({
        acknowledged: true,
        acknowledgedBy: "Shibajit Garai (CEO)",
        updatedAt: pastTime(),
      })
    );

    // Cross-user isolation: Bob cannot read or forge proctor alerts
    await assertFails(bobDb.doc("users/alice/proctor_alerts/pa1").get());
    await assertFails(
      bobDb.doc("users/alice/proctor_alerts/pa1").update({
        acknowledged: false,
        updatedAt: pastTime(),
      })
    );
  });

  it("supports studentEmail on students and zero-trust exact-ID lookup on student_directory", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const studentDb = dbFor("student_gmail_uid");
    const anonDb = dbFor(null);

    // CEO enrolls student with optional studentEmail
    await assertSucceeds(
      ceoDb.doc("users/ceo_uid/students/stu_new_1").set({
        studentCode: "SSA-2026-501",
        fullName: "Riya Sen",
        classLevel: "Class 11",
        board: "CBSE",
        batchName: "Pure Science-11",
        guardianName: "Amit Sen",
        guardianPhone: "+91 98300 12345",
        studentEmail: "riya.sen@gmail.com",
        enrolledCourses: ["Classes 11–12 Pure Science Group"],
        active: true,
        monthlyFeeAmount: 2200,
        walletPoints: 100,
        attendancePercent: 100,
        badges: ["Rising Scholar"],
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // CEO publishes student ID to /student_directory/{studentCode}
    await assertSucceeds(
      ceoDb.doc("student_directory/SSA-2026-501").set({
        ownerUid: "ceo_uid",
        studentCode: "SSA-2026-501",
        fullName: "Riya Sen",
        classLevel: "Class 11",
        board: "CBSE",
        batchName: "Pure Science-11",
        studentEmail: "riya.sen@gmail.com",
        enrolledCourses: ["Classes 11–12 Pure Science Group"],
        monthlyFeeAmount: 2200,
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Signed-in student with a new Gmail can verify exact CEO-provided Student ID via get()
    await assertSucceeds(studentDb.doc("student_directory/SSA-2026-501").get());

    // Unauthenticated users cannot read student_directory
    await assertFails(anonDb.doc("student_directory/SSA-2026-501").get());

    // Non-admin student cannot list/scrape the full student_directory
    await assertFails(studentDb.collection("student_directory").get());

    // Admin CEO can list student_directory
    await assertSucceeds(ceoDb.collection("student_directory").get());

    // Another student cannot overwrite or delete CEO's directory record
    await assertFails(
      studentDb.doc("student_directory/SSA-2026-501").update({
        fullName: "Hijacked Name",
        updatedAt: pastTime(),
      })
    );
    await assertFails(studentDb.doc("student_directory/SSA-2026-501").delete());
  });

  it("enforces strict single-Gmail CEO lock and server-verified Teacher/Parent role escalation", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const otherGmailDb = dbFor("other_gmail_uid", {
      email: "someone.else@gmail.com",
      email_verified: true,
    });
    const studentDb = dbFor("student_uid", {
      email: "student@gmail.com",
      email_verified: true,
    });

    // Any second Gmail (even verified) CANNOT read /admins, create CEO profile, or claim unverified TEACHER/PARENT
    await assertFails(otherGmailDb.doc("admins/other_gmail_uid").get());
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid").set({
        userId: "other_gmail_uid",
        displayName: "Unauthorized Second Gmail",
        email: "someone.else@gmail.com",
        activePortalView: "CEO",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid").set({
        userId: "other_gmail_uid",
        displayName: "Fake Teacher",
        email: "someone.else@gmail.com",
        activePortalView: "TEACHER",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid").set({
        userId: "other_gmail_uid",
        displayName: "Fake Parent",
        email: "someone.else@gmail.com",
        activePortalView: "PARENT",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Closed NONE-role bypass: user with NO /users/{uid} doc CANNOT create real courses or exams
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid/courses/c_none_bypass").set({
        title: "Bypass Course",
        category: "ACADEMIC",
        boardOrLevel: "CBSE",
        duration: "6 Months",
        monthlyFee: 1000,
        registrationFee: 200,
        teacherName: "Fake",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-CEO CAN create profile with least-privilege STUDENT role
    await assertSucceeds(
      studentDb.doc("users/student_uid").set({
        userId: "student_uid",
        displayName: "Regular Student",
        email: "student@gmail.com",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-101",
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-CEO CANNOT switch activePortalView to CEO or unverified TEACHER
    await assertFails(
      studentDb.doc("users/student_uid").update({
        activePortalView: "CEO",
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      studentDb.doc("users/student_uid").update({
        activePortalView: "TEACHER",
        linkedTeacherCode: "TCH-FAKE-999",
        updatedAt: pastTime(),
      })
    );

    // Non-CEO (STUDENT) CANNOT create real (demoData: false) courses or wallet_logs
    await assertFails(
      studentDb.doc("users/student_uid/courses/c_fake").set({
        title: "Unauthorized Course",
        category: "ACADEMIC",
        boardOrLevel: "CBSE",
        duration: "6 Months",
        monthlyFee: 1000,
        registrationFee: 200,
        teacherName: "Fake",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      studentDb.doc("users/student_uid/wallet_logs/w_req").set({
        studentId: "stu1",
        studentName: "Regular Student",
        studentCode: "SSA-2026-101",
        category: "REDEMPTION",
        pointsDelta: -100,
        title: "Unauthorized Student Request",
        status: "PENDING_REDEMPTION",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Non-CEO CANNOT write to /teacher_directory
    await assertFails(
      studentDb.doc("teacher_directory/TCH-999").set({
        ownerUid: "student_uid",
        teacherCode: "TCH-999",
        fullName: "Fake Teacher",
        specialization: "Physics",
        assignedBatches: ["Batch A"],
        phone: "+91 90000 00000",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Single verified CEO Gmail CAN create CEO profile, publish to /teacher_directory, and switch portal views
    await assertSucceeds(
      ceoDb.doc("users/ceo_uid").set({
        userId: "ceo_uid",
        displayName: "Shibajit Garai",
        email: "shibajitgarai624@gmail.com",
        activePortalView: "CEO",
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      ceoDb.doc("teacher_directory/TCH-999").set({
        ownerUid: "ceo_uid",
        teacherCode: "TCH-999",
        fullName: "Verified Faculty",
        specialization: "Physics",
        assignedBatches: ["Pure Science-12"],
        phone: "+91 98300 00001",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Once CEO publishes TCH-999, a verified Teacher account CAN transition STUDENT -> TEACHER with linkedTeacherCode
    await assertSucceeds(
      otherGmailDb.doc("users/other_gmail_uid").set({
        userId: "other_gmail_uid",
        displayName: "Verified Faculty",
        email: "someone.else@gmail.com",
        activePortalView: "STUDENT",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      otherGmailDb.doc("users/other_gmail_uid").update({
        activePortalView: "TEACHER",
        linkedTeacherCode: "TCH-999",
        updatedAt: pastTime(),
      })
    );
    // And once locked as TEACHER, they STILL cannot escalate to CEO or switch to STUDENT
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid").update({
        activePortalView: "CEO",
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      otherGmailDb.doc("users/other_gmail_uid").update({
        activePortalView: "STUDENT",
        updatedAt: pastTime(),
      })
    );

    // Signed-in user can verify exact Teacher ID via get(), but cannot list/scrape /teacher_directory
    await assertSucceeds(studentDb.doc("teacher_directory/TCH-999").get());
    await assertFails(studentDb.collection("teacher_directory").get());
  });

  it("enforces CEO-only Mystery Gift Coupon creation and single-use Spin Wheel reveal per linked Student ID", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const studentADb = dbFor("student_a");
    const studentBDb = dbFor("student_b");

    // Link Student A to SSA-2026-101 and Student B to SSA-2026-102
    await assertSucceeds(
      studentADb.doc("users/student_a").set({
        userId: "student_a",
        displayName: "Aarav Banerjee",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-101",
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentBDb.doc("users/student_b").set({
        userId: "student_b",
        displayName: "Ishita Roy",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-102",
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    const sampleCoupon = {
      giftNumber: "SSA-GIFT-7777",
      studentCode: "SSA-2026-101",
      studentName: "Aarav Banerjee",
      secretGiftName: "Robotics Starter Kit",
      wheelSegments: [
        "Smart LED Study Lamp",
        "₹500 Fee Discount",
        "Robotics Starter Kit",
        "Science Lab Experiment Box",
        "Mystery Book Hamper",
        "Free Coding Workshop",
        "Sunsshine Gold Trophy",
        "Scientific Calculator",
      ],
      winningSliceIndex: 2,
      bonusPoints: 150,
      status: "UNSPUN",
      issuedBy: "Shibajit Garai (CEO)",
      ceoNote: "Great job on your 80-mark test!",
      demoData: false,
      createdAt: pastTime(),
      updatedAt: pastTime(),
    };

    // Student CANNOT create a gift coupon or send a gift request
    await assertFails(studentADb.doc("gift_coupons/SSA-GIFT-7777").set(sampleCoupon));

    // CEO creates the Mystery Gift Number for SSA-2026-101
    await assertSucceeds(ceoDb.doc("gift_coupons/SSA-GIFT-7777").set(sampleCoupon));

    // Student A (linked to SSA-2026-101) CAN read and query their own gift coupons
    await assertSucceeds(studentADb.doc("gift_coupons/SSA-GIFT-7777").get());
    await assertSucceeds(
      studentADb.collection("gift_coupons").where("studentCode", "==", "SSA-2026-101").get()
    );

    // Student B (linked to SSA-2026-102) CANNOT peek at or query Student A's gift coupon
    await assertFails(studentBDb.doc("gift_coupons/SSA-GIFT-7777").get());
    await assertFails(
      studentBDb.collection("gift_coupons").where("studentCode", "==", "SSA-2026-101").get()
    );
    await assertFails(studentBDb.collection("gift_coupons").get());

    // Student A CANNOT tamper with secretGiftName or winningSliceIndex while spinning
    await assertFails(
      studentADb.doc("gift_coupons/SSA-GIFT-7777").update({
        status: "REVEALED",
        secretGiftName: "Free MacBook Pro",
        revealedAtLabel: "10 Dec 2026",
        updatedAt: pastTime(),
      })
    );

    // Student A CAN perform the one-way UNSPUN -> REVEALED spin transition
    await assertSucceeds(
      studentADb.doc("gift_coupons/SSA-GIFT-7777").update({
        status: "REVEALED",
        revealedAtLabel: "10 Dec 2026, 02:15 PM",
        updatedAt: pastTime(),
      })
    );

    // Once REVEALED, Student A CANNOT reset back to UNSPUN or spin again
    await assertFails(
      studentADb.doc("gift_coupons/SSA-GIFT-7777").update({
        status: "UNSPUN",
        updatedAt: pastTime(),
      })
    );

    // CEO CAN mark the revealed gift coupon as DELIVERED
    await assertSucceeds(
      ceoDb.doc("gift_coupons/SSA-GIFT-7777").update({
        status: "DELIVERED",
        updatedAt: pastTime(),
      })
    );
  });

  it("enforces name-only student_profiles (DP upload, no raw studentCode leakage) and participant-only student_chats with photo sharing & delete", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const studentADb = dbFor("student_a");
    const studentBDb = dbFor("student_b");
    const studentCDb = dbFor("student_c");

    const peerA = "peer_aaaaaaaaaaaaaaaa";
    const peerB = "peer_bbbbbbbbbbbbbbbb";
    const peerC = "peer_cccccccccccccccc";
    const roomAB = `${peerA}__${peerB}`;
    const validHash = "a".repeat(64);
    const validHashB = "b".repeat(64);

    // Seed user profiles with linkedPeerId
    await assertSucceeds(
      studentADb.doc("users/student_a").set({
        userId: "student_a",
        displayName: "Aarav Banerjee",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-101",
        linkedPeerId: peerA,
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentBDb.doc("users/student_b").set({
        userId: "student_b",
        displayName: "Ishita Roy",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-102",
        linkedPeerId: peerB,
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentCDb.doc("users/student_c").set({
        userId: "student_c",
        displayName: "Ritam Ghosh",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-103",
        linkedPeerId: peerC,
        demoSeeded: true,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Reject storing raw studentCode in /student_profiles (privacy guarantee)
    await assertFails(
      studentADb.doc(`student_profiles/${peerA}`).set({
        peerId: peerA,
        ownerUid: "student_a",
        displayName: "Aarav Banerjee",
        classLevel: "Class 12",
        batchName: "Pure Science-12",
        codeHash: validHash,
        studentCode: "SSA-2026-101",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Create valid name-only student public profiles (CEO can create and matching peer can update DP)
    await assertSucceeds(
      ceoDb.doc(`student_profiles/${peerA}`).set({
        peerId: peerA,
        ownerUid: "ceo_uid",
        displayName: "Aarav Banerjee",
        classLevel: "Class 12",
        batchName: "Pure Science-12",
        codeHash: validHash,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentBDb.doc(`student_profiles/${peerB}`).set({
        peerId: peerB,
        ownerUid: "student_b",
        displayName: "Ishita Roy",
        classLevel: "Class 10",
        batchName: "Batch Alpha-10",
        codeHash: validHashB,
        dpBase64: "iVBORw0KGgoAAAANSUhEUg==",
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Student A (matching linkedPeerId == peerA) CAN upload their DP even when CEO created the profile
    await assertSucceeds(
      studentADb.doc(`student_profiles/${peerA}`).update({
        dpBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/",
        updatedAt: pastTime(),
      })
    );

    // Student B CANNOT tamper with or delete Student A's DP profile
    await assertFails(
      studentBDb.doc(`student_profiles/${peerA}`).update({
        displayName: "Hacked Name",
        updatedAt: pastTime(),
      })
    );
    await assertFails(studentBDb.doc(`student_profiles/${peerA}`).delete());

    // Signed-in classmates & CEO can list/view name+DP public profiles
    await assertSucceeds(studentBDb.collection("student_profiles").get());
    await assertSucceeds(ceoDb.collection("student_profiles").get());

    // Student A sends a text + photo message to Student B
    await assertSucceeds(
      studentADb.doc(`student_chats/${roomAB}/messages/msg1`).set({
        roomId: roomAB,
        senderUid: "student_a",
        senderPeerId: peerA,
        senderName: "Aarav Banerjee",
        senderDpBase64: "/9j/4AAQSkZJRgABAQAAAQABAAD/",
        recipientPeerId: peerB,
        recipientName: "Ishita Roy",
        participants: [peerA, peerB],
        text: "Here are today's Physics lab notes!",
        imageBase64: "/9j/4AAQSkZJRgABAQEASABIAAD/2wBD",
        createdAt: pastTime(),
      })
    );

    // Student B (participant) CAN read the chat room and photo via array-contains query
    await assertSucceeds(
      studentBDb
        .collection(`student_chats/${roomAB}/messages`)
        .where("participants", "array-contains", peerB)
        .get()
    );

    // Student C (non-participant) CANNOT query roomAB for peerA/peerB or list unfiltered, and gets 0 docs for peerC
    await assertFails(
      studentCDb
        .collection(`student_chats/${roomAB}/messages`)
        .where("participants", "array-contains", peerA)
        .get()
    );
    await assertFails(studentCDb.collection(`student_chats/${roomAB}/messages`).get());
    const cEmptySnap = await assertSucceeds(
      studentCDb
        .collection(`student_chats/${roomAB}/messages`)
        .where("participants", "array-contains", peerC)
        .get()
    );
    if (!cEmptySnap.empty) {
      throw new Error("Expected Student C to see 0 messages in roomAB");
    }
    await assertFails(studentCDb.doc(`student_chats/${roomAB}/messages/msg1`).get());
    await assertFails(
      studentCDb.doc(`student_chats/${roomAB}/messages/msg_spoof`).set({
        roomId: roomAB,
        senderUid: "student_c",
        senderPeerId: peerA, // Spoofing peerA
        senderName: "Imposter",
        recipientPeerId: peerB,
        recipientName: "Ishita Roy",
        participants: [peerA, peerB],
        text: "Spoofed message",
        createdAt: pastTime(),
      })
    );

    // Recipient B CANNOT delete Sender A's message, but Sender A CAN delete their own message
    await assertFails(studentBDb.doc(`student_chats/${roomAB}/messages/msg1`).delete());
    await assertSucceeds(studentADb.doc(`student_chats/${roomAB}/messages/msg1`).delete());

    // Student B sends a message; CEO CAN moderate & delete any student chat message
    await assertSucceeds(
      studentBDb.doc(`student_chats/${roomAB}/messages/msg2`).set({
        roomId: roomAB,
        senderUid: "student_b",
        senderPeerId: peerB,
        senderName: "Ishita Roy",
        recipientPeerId: peerA,
        recipientName: "Aarav Banerjee",
        participants: [peerA, peerB],
        text: "Thanks Aarav!",
        createdAt: pastTime(),
      })
    );
    await assertSucceeds(ceoDb.doc(`student_chats/${roomAB}/messages/msg2`).delete());
  });

  it("allows public reads on academy_showcase while enforcing CEO-only multi-image publishing", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const studentDb = dbFor("student_uid", {
      email: "student@gmail.com",
      email_verified: true,
    });
    const otherGmailDb = dbFor("other_uid", {
      email: "imposter@gmail.com",
      email_verified: true,
    });
    const guestDb = dbFor(null);
    const sampleImg = "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAAgGBgcGBQgHBwcJCQgKDBQNDAsL";

    // CEO can publish a multi-image Last Year Result post (3 photos)
    await assertSucceeds(
      ceoDb.doc("academy_showcase/post_result_2025").set({
        title: "CBSE & WBBSE Board Toppers 2025",
        comment: "Proud of our Sunsshine scholars achieving 98.6% board distinction!",
        category: "LAST_YEAR_RESULT",
        studentHighlightName: "Aarav Banerjee",
        resultHighlight: "97.4% • CBSE Class 12 Topper",
        eventDateLabel: "Board Results 2025",
        imagesBase64: [sampleImg, sampleImg, sampleImg],
        pinned: true,
        publishedBy: "Shibajit Garai (CEO)",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Unauthenticated visitors AND signed-in students can view & list the public showcase
    await assertSucceeds(guestDb.collection("academy_showcase").get());
    await assertSucceeds(guestDb.doc("academy_showcase/post_result_2025").get());
    await assertSucceeds(studentDb.collection("academy_showcase").get());

    // Non-CEO users (student, other verified Gmail, or guest) CANNOT create, update, or delete posts
    await assertFails(
      studentDb.doc("academy_showcase/post_fake_1").set({
        title: "Unauthorized Post",
        comment: "Student trying to post to front page",
        category: "FESTIVAL",
        imagesBase64: [sampleImg],
        pinned: false,
        publishedBy: "Student",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      otherGmailDb.doc("academy_showcase/post_result_2025").update({
        pinned: false,
        updatedAt: pastTime(),
      })
    );
    await assertFails(guestDb.doc("academy_showcase/post_result_2025").delete());
    await assertFails(studentDb.doc("academy_showcase/post_result_2025").delete());

    // Validation bounds: 0 photos or 5 photos are rejected even for CEO
    await assertFails(
      ceoDb.doc("academy_showcase/post_empty_photos").set({
        title: "No Photos",
        comment: "Missing photos should fail",
        category: "OCCASION",
        imagesBase64: [],
        pinned: false,
        publishedBy: "Shibajit Garai (CEO)",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(
      ceoDb.doc("academy_showcase/post_too_many_photos").set({
        title: "Too Many Photos",
        comment: "5 photos exceed the 4-photo document safety cap",
        category: "FESTIVAL",
        imagesBase64: [sampleImg, sampleImg, sampleImg, sampleImg, sampleImg],
        pinned: false,
        publishedBy: "Shibajit Garai (CEO)",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // CEO can pin/unpin and delete published front-page posts
    await assertSucceeds(
      ceoDb.doc("academy_showcase/post_result_2025").update({
        pinned: false,
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(ceoDb.doc("academy_showcase/post_result_2025").delete());
  });

  it("enforces CEO/verified-Teacher upload on academy_pdf_notes while allowing all signed-in students to download", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const teacherDb = dbFor("teacher_uid", {
      email: "faculty@gmail.com",
      email_verified: true,
    });
    const studentDb = dbFor("student_uid", {
      email: "student@gmail.com",
      email_verified: true,
    });
    const guestDb = dbFor(null);
    const samplePdfB64 = "JVBERi0xLjQKMSAwIG9iago8PC9UeXBlL0NhdGFsb2c+PgplbmRvYmoK";

    // CEO registers a verified Teacher in teacher_directory & teacher links their profile
    await assertSucceeds(
      ceoDb.doc("teacher_directory/TCH-PDF-01").set({
        ownerUid: "ceo_uid",
        teacherCode: "TCH-PDF-01",
        fullName: "Dr. Ananya Sen",
        specialization: "Physics",
        assignedBatches: ["Pure Science-12"],
        phone: "+91 98300 00001",
        active: true,
        demoData: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      teacherDb.doc("users/teacher_uid").set({
        userId: "teacher_uid",
        displayName: "Dr. Ananya Sen",
        email: "faculty@gmail.com",
        activePortalView: "STUDENT",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      teacherDb.doc("users/teacher_uid").update({
        activePortalView: "TEACHER",
        linkedTeacherCode: "TCH-PDF-01",
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentDb.doc("users/student_uid").set({
        userId: "student_uid",
        displayName: "Aarav Banerjee",
        email: "student@gmail.com",
        activePortalView: "STUDENT",
        linkedStudentCode: "SSA-2026-101",
        demoSeeded: false,
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // CEO uploads a PDF chunk + metadata document
    await assertSucceeds(
      ceoDb.doc("academy_pdf_notes/note_ceo_1/chunks/chunk_0").set({
        chunkIndex: 0,
        ownerUid: "ceo_uid",
        dataBase64: samplePdfB64,
        createdAt: pastTime(),
      })
    );
    await assertSucceeds(
      ceoDb.doc("academy_pdf_notes/note_ceo_1").set({
        title: "Class 12 Electrostatics Formula Sheet",
        subject: "Physics",
        classLevel: "Class 12",
        batchName: "Pure Science-12",
        fileName: "electrostatics_notes.pdf",
        fileSizeBytes: 12450,
        chunkCount: 1,
        summary: "Important Gauss Law derivations and numericals.",
        uploadedBy: "Shibajit Garai (CEO)",
        uploaderUid: "ceo_uid",
        uploaderRole: "CEO",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Verified Teacher uploads a PDF chunk + metadata document
    await assertSucceeds(
      teacherDb.doc("academy_pdf_notes/note_tch_1/chunks/chunk_0").set({
        chunkIndex: 0,
        ownerUid: "teacher_uid",
        dataBase64: samplePdfB64,
        createdAt: pastTime(),
      })
    );
    await assertSucceeds(
      teacherDb.doc("academy_pdf_notes/note_tch_1").set({
        title: "Optics Ray Diagrams PDF",
        subject: "Physics",
        classLevel: "Class 12",
        batchName: "Pure Science-12",
        fileName: "optics_diagrams.pdf",
        fileSizeBytes: 8400,
        chunkCount: 1,
        uploadedBy: "Dr. Ananya Sen",
        uploaderUid: "teacher_uid",
        uploaderRole: "TEACHER",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Signed-in Student CAN list PDF notes and read/download chunks; Guest CANNOT
    await assertSucceeds(studentDb.collection("academy_pdf_notes").get());
    await assertSucceeds(studentDb.doc("academy_pdf_notes/note_ceo_1/chunks/chunk_0").get());
    await assertFails(guestDb.collection("academy_pdf_notes").get());

    // Student CANNOT upload PDF notes or delete CEO/Teacher notes
    await assertFails(
      studentDb.doc("academy_pdf_notes/note_stu_fake/chunks/chunk_0").set({
        chunkIndex: 0,
        ownerUid: "student_uid",
        dataBase64: samplePdfB64,
        createdAt: pastTime(),
      })
    );
    await assertFails(
      studentDb.doc("academy_pdf_notes/note_stu_fake").set({
        title: "Unauthorized Note",
        subject: "Math",
        classLevel: "Class 10",
        batchName: "All",
        fileName: "fake.pdf",
        fileSizeBytes: 1000,
        chunkCount: 1,
        uploadedBy: "Student",
        uploaderUid: "student_uid",
        uploaderRole: "TEACHER",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );
    await assertFails(studentDb.doc("academy_pdf_notes/note_ceo_1").delete());

    // Teacher CANNOT delete CEO's note, but CAN delete their own; CEO CAN delete any note
    await assertFails(teacherDb.doc("academy_pdf_notes/note_ceo_1").delete());
    await assertSucceeds(teacherDb.doc("academy_pdf_notes/note_tch_1/chunks/chunk_0").delete());
    await assertSucceeds(teacherDb.doc("academy_pdf_notes/note_tch_1").delete());
    await assertSucceeds(ceoDb.doc("academy_pdf_notes/note_ceo_1/chunks/chunk_0").delete());
    await assertSucceeds(ceoDb.doc("academy_pdf_notes/note_ceo_1").delete());
  });

  it("enforces privacy-locked student uploads and CEO-only post-exam video verification on proctor_recordings", async () => {
    const ceoDb = dbFor("ceo_uid", {
      email: "shibajitgarai624@gmail.com",
      email_verified: true,
    });
    const studentADb = dbFor("student_a", {
      email: "student.a@gmail.com",
      email_verified: true,
    });
    const studentBDb = dbFor("student_b", {
      email: "student.b@gmail.com",
      email_verified: true,
    });
    const sampleMp4Chunk = "AAAAIGZ0eXBpc29tAAACAGlzb21pc28yYXZjMW1wNDE=";

    // Student A uploads recorded MP4 chunk + PENDING_REVIEW metadata
    await assertSucceeds(
      studentADb.doc("proctor_recordings/rec_1/chunks/chunk_0").set({
        chunkIndex: 0,
        ownerUid: "student_a",
        dataBase64: sampleMp4Chunk,
        createdAt: pastTime(),
      })
    );
    await assertSucceeds(
      studentADb.doc("proctor_recordings/rec_1").set({
        examId: "exam_80_1",
        examCode: "EXM-2026-8001",
        examTitle: "Physics 80-Mark Unit Test",
        studentId: "stu_a",
        studentName: "Aarav Banerjee",
        studentCode: "SSA-2026-101",
        studentUid: "student_a",
        fileName: "proctor_EXM_2026_8001_SSA_2026_101.mp4",
        mimeType: "video/mp4",
        fileSizeBytes: 245000,
        durationSeconds: 42,
        chunkCount: 1,
        appSwitchCount: 1,
        verificationStatus: "PENDING_REVIEW",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Student A CANNOT pre-mark their recording as VERIFIED_CLEAN on create
    await assertFails(
      studentADb.doc("proctor_recordings/rec_cheat").set({
        examId: "exam_80_1",
        examCode: "EXM-2026-8001",
        examTitle: "Physics 80-Mark Unit Test",
        studentId: "stu_a",
        studentName: "Aarav Banerjee",
        studentCode: "SSA-2026-101",
        studentUid: "student_a",
        fileName: "cheat.mp4",
        mimeType: "video/mp4",
        fileSizeBytes: 120000,
        durationSeconds: 15,
        chunkCount: 1,
        appSwitchCount: 0,
        verificationStatus: "VERIFIED_CLEAN",
        createdAt: pastTime(),
        updatedAt: pastTime(),
      })
    );

    // Privacy lock: Student B CANNOT view, list, or download Student A's exam video
    await assertFails(studentBDb.doc("proctor_recordings/rec_1").get());
    await assertFails(studentBDb.doc("proctor_recordings/rec_1/chunks/chunk_0").get());
    await assertFails(studentBDb.collection("proctor_recordings").get());

    // Student A CANNOT self-verify or delete their own exam video evidence
    await assertFails(
      studentADb.doc("proctor_recordings/rec_1").update({
        verificationStatus: "VERIFIED_CLEAN",
        updatedAt: pastTime(),
      })
    );
    await assertFails(studentADb.doc("proctor_recordings/rec_1").delete());

    // CEO Shibajit Garai CAN list all exam videos, download chunks, verify/flag with remark, and delete
    await assertSucceeds(ceoDb.collection("proctor_recordings").get());
    await assertSucceeds(ceoDb.doc("proctor_recordings/rec_1/chunks/chunk_0").get());
    await assertSucceeds(
      ceoDb.doc("proctor_recordings/rec_1").update({
        verificationStatus: "VERIFIED_CLEAN",
        ceoReviewNote: "Reviewed full camera feed; accidental notification swipe only.",
        reviewedBy: "Shibajit Garai (CEO)",
        updatedAt: pastTime(),
      })
    );
    await assertSucceeds(ceoDb.doc("proctor_recordings/rec_1/chunks/chunk_0").delete());
    await assertSucceeds(ceoDb.doc("proctor_recordings/rec_1").delete());
  });
});




