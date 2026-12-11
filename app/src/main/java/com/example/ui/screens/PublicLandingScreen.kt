package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AcademyConstants
import com.example.data.AcademyShowcasePost
import com.example.data.PortalRole
import com.example.ui.components.*
import com.example.ui.theme.*

@Composable
fun PublicLandingScreen(
    isSignedIn: Boolean,
    showcasePosts: List<AcademyShowcasePost> = emptyList(),
    onOpenPortal: (PortalRole) -> Unit,
    onSubmitPublicEnquiry: (
        name: String,
        phone: String,
        email: String,
        programme: String,
        classLevel: String,
        message: String,
    ) -> Unit,
) {
    val context = LocalContext.current
    var selectedCourseTab by remember { mutableIntStateOf(0) }
    var expandedFaqIndex by remember { mutableIntStateOf(0) }

    // Enquiry Form State
    var applicantName by remember { mutableStateOf("") }
    var applicantPhone by remember { mutableStateOf("") }
    var applicantEmail by remember { mutableStateOf("") }
    var selectedProgramme by remember { mutableStateOf("Classes 3–10 All Subjects") }
    var classLevel by remember { mutableStateOf("Class 10 (CBSE)") }
    var enquiryMsg by remember { mutableStateOf("") }
    var enquiryFeedback by remember { mutableStateOf<String?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    openWhatsApp(
                        context,
                        "Hello Sunsshine Academy! I would like admission details for ${AcademyConstants.ACADEMY_NAME}."
                    )
                },
                containerColor = EmeraldSuccess,
                contentColor = PureWhite,
                modifier = Modifier.testTag("whatsapp_fab"),
                icon = { Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = "WhatsApp Contact") },
                text = { Text("WhatsApp Us") },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. HOME / 3D HERO SECTION
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SunsshineHeroGradient)
                        .padding(horizontal = 18.dp, vertical = 22.dp)
                ) {
                    Floating3DOrbCanvas(modifier = Modifier.matchParentSize())

                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        // Top Brand Strip
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.sunsshine_icon_clean),
                                    contentDescription = "Sunsshine Academy Logo",
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Column {
                                    Text(
                                        AcademyConstants.ACADEMY_NAME,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = PureWhite,
                                    )
                                    Text(
                                        AcademyConstants.ACADEMY_SUBTAGLINE,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldenAmberSoft,
                                    )
                                }
                            }
                            FilledTonalButton(
                                onClick = { onOpenPortal(PortalRole.STUDENT) },
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = PureWhite.copy(alpha = 0.22f),
                                    contentColor = PureWhite,
                                ),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("hero_portal_login_button"),
                            ) {
                                Icon(Icons.Default.Login, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isSignedIn) "Dashboard" else "Portals")
                            }
                        }

                        // Tagline Badge
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PureWhite.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, GoldenYellow.copy(alpha = 0.7f)),
                        ) {
                            Text(
                                text = "★  ${AcademyConstants.ACADEMY_TAGLINE}  ★",
                                style = MaterialTheme.typography.labelSmall,
                                color = GoldenAmberSoft,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }

                        Text(
                            text = "Next-Gen 3D Smart Education for Future Leaders",
                            style = MaterialTheme.typography.displayMedium,
                            color = PureWhite,
                        )

                        Text(
                            text = "WBBSE, CBSE & ICSE Academic Excellence, Coding, Spoken English, Foreign Languages, Practical Science Labs, and Robotics & AI — guided by Founder & Director ${AcademyConstants.FOUNDER_NAME}.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = PureWhite.copy(alpha = 0.92f),
                        )

                        // 3D Hero Illustration Card
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.45f)),
                            shadowElevation = 12.dp,
                            modifier = Modifier.fillMaxWidth().height(195.dp),
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_hero_academy_3d_1796934721651),
                                contentDescription = "Sunsshine Academy 3D Smart Learning Illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }

                        // Animated Admission & Portal CTAs
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SunriseGradientButton(
                                text = "Apply for Admission",
                                icon = Icons.Default.School,
                                onClick = { onOpenPortal(PortalRole.STUDENT) },
                                modifier = Modifier.weight(1f),
                                testTagName = "hero_admission_cta",
                            )
                            OutlinedButton(
                                onClick = {
                                    openWhatsApp(context, "Hello Shibajit Sir, I want to enquire about Sunsshine Academy admissions.")
                                },
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                border = BorderStroke(1.5.dp, PureWhite.copy(alpha = 0.7f)),
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("WhatsApp")
                            }
                        }
                    }
                }
            }

            // FOUR PORTALS QUICK LAUNCHER
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading(
                        eyebrow = "Role-Based Smart Portals",
                        title = "Choose Your Sunsshine Portal",
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PortalLaunchCard(
                            role = PortalRole.CEO,
                            icon = Icons.Default.AdminPanelSettings,
                            accent = RoyalBlue,
                            onClick = { onOpenPortal(PortalRole.CEO) },
                            modifier = Modifier.weight(1f),
                        )
                        PortalLaunchCard(
                            role = PortalRole.TEACHER,
                            icon = Icons.Default.CastForEducation,
                            accent = SunriseOrange,
                            onClick = { onOpenPortal(PortalRole.TEACHER) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PortalLaunchCard(
                            role = PortalRole.STUDENT,
                            icon = Icons.Default.School,
                            accent = EmeraldSuccess,
                            onClick = { onOpenPortal(PortalRole.STUDENT) },
                            modifier = Modifier.weight(1f),
                        )
                        PortalLaunchCard(
                            role = PortalRole.PARENT,
                            icon = Icons.Default.FamilyRestroom,
                            accent = VioletAccent,
                            onClick = { onOpenPortal(PortalRole.PARENT) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // LIVE CEO FRONT-PAGE GALLERY (LAST YEAR RESULTS, FESTIVALS & ACADEMY OCCASIONS)
            item {
                PublicAcademyShowcaseSection(
                    posts = showcasePosts,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }

            // 2. ABOUT SUNSSHINE ACADEMY & 3. WHAT WE OFFER
            item {
                GlassCard(modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    SectionHeading(
                        eyebrow = "About Sunsshine Academy",
                        title = "Empowering Scholars Across Boards & Technology",
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Founded by ${AcademyConstants.FOUNDER_NAME}, ${AcademyConstants.ACADEMY_NAME} blends rigorous WBBSE, CBSE, and ICSE board mastery with practical Physics & Chemistry labs, global languages, Spoken English, Computer Coding, and Robotics & AI.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HighlightPill("80-Mark Exams", Icons.Default.Quiz, RoyalBlue, Modifier.weight(1f))
                        HighlightPill("AI + CEO Doubts", Icons.Default.AutoAwesome, SunriseOrange, Modifier.weight(1f))
                        HighlightPill("Gift Wallet", Icons.Default.CardGiftcard, GoldenAmberDeep, Modifier.weight(1f))
                    }
                }
            }

            // FOUNDER & DIRECTOR PROFILE SPOTLIGHT
            item {
                FounderProfileCard(modifier = Modifier.padding(horizontal = 16.dp))
            }

            // 4–9. ALL PROGRAMMES (Academic, Computer, Spoken English, Foreign Languages, Practical Science, Robotics & AI)
            item {
                val tabs = listOf(
                    "Academic",
                    "Computer",
                    "Spoken Eng",
                    "Languages",
                    "Science Lab",
                    "Robotics & AI",
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeading(
                        eyebrow = "Our Flagship Programmes",
                        title = "Complete 360° Curriculum",
                    )
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        tabs.forEachIndexed { idx, label ->
                            FilterChip(
                                selected = selectedCourseTab == idx,
                                onClick = { selectedCourseTab = idx },
                                label = { Text(label) },
                            )
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_courses_lab_3d_1796934723088),
                            contentDescription = "Sunsshine Programmes 3D Illustration",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(14.dp)),
                        )
                        Spacer(Modifier.height(12.dp))
                        val (heading, bullets) = when (selectedCourseTab) {
                            0 -> "Academic Education (WBBSE • CBSE • ICSE)" to listOf(
                                "Classes 3–10: All Subjects with concept mastery & weekly 80-mark mock tests",
                                "Classes 11–12: Pure Science Group (Physics, Chemistry, Mathematics, Biology)",
                                "Individual doubt resolution via AI Tutor & CEO Shibajit Garai",
                            )
                            1 -> "Computer Education & Coding" to listOf(
                                "Basic Computer, Advance Computer & Master Computer Diplomas",
                                "MS Word, Excel & PowerPoint office productivity mastery",
                                "HTML, Python, Java, C Programming, Coding & Computer Hardware",
                            )
                            2 -> "Spoken English & Grammar" to listOf(
                                "Spoken English fluency labs, pronunciation & interview readiness",
                                "Comprehensive English Grammar & creative writing mastery",
                                "Weekly debate circles, stage confidence & presentation skills",
                            )
                            3 -> "Foreign Languages" to listOf(
                                "Japanese (JLPT readiness), French (DELF), Chinese (HSK) & Italian",
                                "Conversational drills, cultural immersion & script writing",
                                "Verifiable completion certificates with QR validation",
                            )
                            4 -> "Practical Science & Lab Classes" to listOf(
                                "Hands-on Physics Practical: Optics, Electricity & Mechanics apparatus",
                                "Chemistry Practical: Volumetric Titration, Salt Analysis & Lab Safety",
                                "Full Board Practical viva coaching & lab manual guidance",
                            )
                            else -> "Robotics & Artificial Intelligence" to listOf(
                                "Build autonomous Arduino & sensor-driven smart robots",
                                "Applied Python AI fundamentals, logic & real-world STEM projects",
                                "Annual Sunsshine Robotics Showcase with scholarship Gift Wallet rewards",
                            )
                        }
                        Text(heading, style = MaterialTheme.typography.titleLarge, color = RoyalBlue)
                        Spacer(Modifier.height(8.dp))
                        bullets.forEach { b ->
                            Row(
                                modifier = Modifier.padding(vertical = 3.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SunriseOrange, modifier = Modifier.size(18.dp))
                                Text(b, style = MaterialTheme.typography.bodyMedium, color = InkPrimary)
                            }
                        }
                    }
                }
            }

            // 10. WHY CHOOSE US & 11. SMART LEARNING FACILITIES
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading(eyebrow = "Why Choose Sunsshine", title = "Smart Learning Facilities")
                    val features = listOf(
                        Triple("80-Mark Digital Exams", "MCQ auto-grading, SAQ/LAQ teacher feedback, timers & analytics.", Icons.Default.Timer),
                        Triple("Verifiable QR Certificates", "Tamper-proof QR certificates signed by Founder Shibajit Garai.", Icons.Default.WorkspacePremium),
                        Triple("Student Gift Wallet", "Earn reward points for attendance, topper ranks & academic milestones.", Icons.Default.CardGiftcard),
                        Triple("Smart Lab & AI Doubt Box", "Practical Physics/Chemistry labs, Robotics kits & 24x7 AI + CEO doubts.", Icons.Default.Biotech),
                    )
                    features.forEach { (title, desc, icon) ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(12.dp)).background(SunriseOrangeLight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(icon, contentDescription = null, tint = SunriseOrange)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(title, style = MaterialTheme.typography.titleMedium, color = RoyalBlueDeep)
                                    Text(desc, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 12. STUDENT ACHIEVEMENTS & 13. STUDENT REVIEWS
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeading(eyebrow = "Hall of Excellence", title = "Student Achievements & Reviews")
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.img_reward_trophy_3d_1796934722841),
                                contentDescription = "Student Achievements Trophy",
                                modifier = Modifier.size(86.dp).clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop,
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("98.6% Board Distinction Rate", style = MaterialTheme.typography.titleLarge, color = RoyalBlue)
                                Text(
                                    "1,200+ successful learners across WBBSE, CBSE, ICSE, Coding & Robotics Olympiads.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                )
                            }
                        }
                    }

                    val reviews = listOf(
                        "“The 80-mark online tests and Shibajit Sir's direct doubt replies boosted my Class 12 Physics score from 74% to 95%!” — Aarav Banerjee (CBSE)",
                        "“My daughter loves the Spoken English & Python Robotics batch. Parent Portal fee receipts & attendance alerts keep us 100% informed.” — Debasish Roy (Parent)",
                    )
                    reviews.forEach { review ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = GoldenAmberSoft,
                            border = BorderStroke(1.dp, GoldenYellow),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = review,
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkPrimary,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
            }

            // 14. FACULTY / OUR TEACHERS
            item {
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionHeading(eyebrow = "Mentors & Leadership", title = "Our Faculty")
                    val faculty = listOf(
                        Triple(AcademyConstants.FOUNDER_NAME, "Founder & Director (Est. 2023) • B.Tech CSE • Academic & Tech Innovation", RoyalBlue),
                        Triple("Dr. Ananya Chatterjee", "Head of Pure Science • Physics & Chemistry Practical Lab", SunriseOrange),
                        Triple("Arjun Sen", "Lead Mentor • Python, Java, C, Computer Hardware & Robotics AI", TealLab),
                        Triple("Priya Mukherjee", "Senior Faculty • Spoken English, Grammar & Foreign Languages", VioletAccent),
                    )
                    faculty.forEach { (name, role, color) ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (name == AcademyConstants.FOUNDER_NAME) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_ceo_founder_portrait_1796935693387),
                                        contentDescription = "Shibajit Garai — Founder & Director",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(48.dp).clip(CircleShape),
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier.size(48.dp).clip(CircleShape).background(color.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            name.first().toString(),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = color,
                                        )
                                    }
                                }
                                Column {
                                    Text(name, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                    Text(role, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }

            // 15. ADMISSION ENQUIRY FORM
            item {
                GlassCard(modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
                    SectionHeading(eyebrow = "Join Sunsshine Academy", title = "Admission Enquiry")
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = applicantName,
                        onValueChange = { applicantName = it },
                        label = { Text("Student / Applicant Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("enquiry_name_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = applicantPhone,
                        onValueChange = { applicantPhone = it },
                        label = { Text("Phone / WhatsApp Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("enquiry_phone_input"),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = applicantEmail,
                        onValueChange = { applicantEmail = it },
                        label = { Text("Email (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = selectedProgramme,
                        onValueChange = { selectedProgramme = it },
                        label = { Text("Interested Programme (e.g. Pure Science, Coding, Robotics)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = classLevel,
                        onValueChange = { classLevel = it },
                        label = { Text("Class & Board (WBBSE / CBSE / ICSE)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = enquiryMsg,
                        onValueChange = { enquiryMsg = it },
                        label = { Text("Message / Preferred Batch") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(12.dp))
                    SunriseGradientButton(
                        text = if (isSignedIn) "Submit Enquiry to Database" else "Sign In & Submit Enquiry",
                        icon = Icons.Default.CheckCircle,
                        enabled = applicantName.trim().length >= 2 && applicantPhone.trim().length >= 6,
                        onClick = {
                            onSubmitPublicEnquiry(
                                applicantName.trim(),
                                applicantPhone.trim(),
                                applicantEmail.trim(),
                                selectedProgramme.trim(),
                                classLevel.trim(),
                                enquiryMsg.trim(),
                            )
                            enquiryFeedback = if (isSignedIn) {
                                "Enquiry saved to Cloud Firestore! Our admission team will reach out shortly."
                            } else {
                                "Please complete Google Sign-In to submit your enquiry securely."
                            }
                            if (isSignedIn) {
                                applicantName = ""
                                applicantPhone = ""
                                enquiryMsg = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTagName = "submit_enquiry_button",
                    )
                    if (enquiryFeedback != null) {
                        Spacer(Modifier.height(8.dp))
                        Text(enquiryFeedback!!, style = MaterialTheme.typography.bodySmall, color = EmeraldSuccess)
                    }
                }
            }

            // 16. FREQUENTLY ASKED QUESTIONS
            item {
                val faqs = listOf(
                    "Which school boards are covered at Sunsshine Academy?" to "We provide dedicated batches for WBBSE, CBSE, and ICSE students from Classes 3–10 (All Subjects) and Classes 11–12 (Pure Science Group).",
                    "How does the 80-Mark Examination System work?" to "Every examination is strictly validated to total 80 marks (e.g., 30 MCQ + 20 SAQ + 30 LAQ). MCQs are auto-graded instantly while teachers evaluate SAQ/LAQ with personalized feedback.",
                    "How do Parents pay monthly fees?" to "Parents can pay online via Razorpay or Kotak811 UPI (9432868734@kotakbank) directly from the Parent/Student Portal and immediately receive verifiable digital receipts.",
                    "How does the AI + CEO Doubt Box work?" to "Students and Teachers can ask doubts anytime inside their portal. Our AI Tutor gives an instant step-by-step answer, and CEO Shibajit Garai can also post an official Director reply.",
                )
                Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeading(eyebrow = "FAQ", title = "Frequently Asked Questions")
                    faqs.forEachIndexed { idx, (q, a) ->
                        val expanded = expandedFaqIndex == idx
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, if (expanded) RoyalBlue else BorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { expandedFaqIndex = if (expanded) -1 else idx },
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(q, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                    Icon(
                                        if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = "Toggle answer",
                                        tint = RoyalBlue,
                                    )
                                }
                                AnimatedVisibility(visible = expanded) {
                                    Text(
                                        a,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                        modifier = Modifier.padding(top = 8.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 17. CONTACT & LOCATION FOOTER
            item {
                Surface(
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = RoyalBlueDeep,
                ) {
                    Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Contact & Location", style = MaterialTheme.typography.titleLarge, color = GoldenYellow)
                        Text(AcademyConstants.ACADEMY_NAME, style = MaterialTheme.typography.headlineSmall, color = PureWhite)
                        Text("${AcademyConstants.FOUNDER_TITLE}: ${AcademyConstants.FOUNDER_NAME}", style = MaterialTheme.typography.bodyMedium, color = PureWhite)
                        Text("Campus: ${AcademyConstants.OFFICIAL_LOCATION}", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.85f))
                        Text("Phone / WhatsApp: ${AcademyConstants.OFFICIAL_PHONE}", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.85f))
                        Text("Email: ${AcademyConstants.OFFICIAL_EMAIL}", style = MaterialTheme.typography.bodySmall, color = PureWhite.copy(alpha = 0.85f))
                        Text("Official Fee UPI (Kotak811): ${AcademyConstants.OFFICIAL_UPI_ID}", style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                    }
                }
            }
        }
    }
}

@Composable
private fun PortalLaunchCard(
    role: PortalRole,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("launch_portal_${role.name.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f)),
        shadowElevation = 4.dp,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = role.label, tint = accent)
            }
            Text(role.label, style = MaterialTheme.typography.titleMedium, color = InkPrimary)
            Text(role.subtitle, style = MaterialTheme.typography.bodySmall, color = InkSecondary, minLines = 2)
        }
    }
}

@Composable
private fun HighlightPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = color.copy(alpha = 0.12f),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = color, fontWeight = FontWeight.Bold)
        }
    }
}
