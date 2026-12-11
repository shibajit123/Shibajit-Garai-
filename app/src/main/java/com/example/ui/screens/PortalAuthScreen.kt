package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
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
import androidx.credentials.CredentialManager
import com.example.R
import com.example.data.*
import com.example.ui.components.Floating3DOrbCanvas
import com.example.ui.components.GlassCard
import com.example.ui.theme.*

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun PortalAuthScreen(
    selectedPortal: PortalRole,
    onSelectPortal: (PortalRole) -> Unit,
    onBackToLanding: () -> Unit,
    onAuthSuccess: () -> Unit,
    onPortalAccessReady: (PortalAccessRequest) -> Unit = {},
    externalError: String? = null,
    onClearExternalError: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember(externalError) { mutableStateOf(externalError) }

    // Student Portal quick-access state (New Gmail OR CEO-provided ID & Name)
    var studentLoginMode by remember { mutableStateOf(StudentLoginMode.NEW_GMAIL) }
    var studentNameInput by remember { mutableStateOf("") }
    var studentClassInput by remember { mutableStateOf("Class 10") }
    var studentBoardInput by remember { mutableStateOf("CBSE") }
    var ceoStudentCodeInput by remember { mutableStateOf("") }
    var ceoStudentNameInput by remember { mutableStateOf("") }

    // Teacher Portal verification state (CEO-provided Teacher ID & Name)
    var teacherCodeInput by remember { mutableStateOf("") }
    var teacherNameInput by remember { mutableStateOf("") }

    // Parent Portal verification state (Child's CEO-provided Student ID & Name)
    var parentChildCodeInput by remember { mutableStateOf("") }
    var parentChildNameInput by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(SunsshineHeroGradient)
                .padding(innerPadding)
        ) {
            Floating3DOrbCanvas(modifier = Modifier.matchParentSize())

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TextButton(
                    onClick = onBackToLanding,
                    colors = ButtonDefaults.textButtonColors(contentColor = PureWhite),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("auth_back_to_landing"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    Spacer(Modifier.width(6.dp))
                    Text("Back to Public Showcase")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.sunsshine_icon_clean),
                        contentDescription = "Sunsshine Academy Crest",
                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)),
                        contentScale = ContentScale.Crop,
                    )
                    Column {
                        Text(AcademyConstants.ACADEMY_NAME, style = MaterialTheme.typography.headlineMedium, color = PureWhite)
                        Text(AcademyConstants.ACADEMY_TAGLINE, style = MaterialTheme.typography.labelSmall, color = GoldenYellow)
                    }
                }

                GlassCard(darkSurface = true, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Select Your Portal",
                        style = MaterialTheme.typography.titleLarge,
                        color = PureWhite,
                    )
                    Text(
                        "Role-locked access: each account can open only its authorized portal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = PureWhite.copy(alpha = 0.88f),
                    )
                    Spacer(Modifier.height(12.dp))

                    PortalRole.entries.forEach { role ->
                        val active = selectedPortal == role
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onSelectPortal(role)
                                    errorMessage = null
                                    onClearExternalError()
                                }
                                .testTag("select_role_${role.name.lowercase()}"),
                            shape = RoundedCornerShape(14.dp),
                            color = if (active) PureWhite else PureWhite.copy(alpha = 0.14f),
                            border = BorderStroke(1.5.dp, if (active) GoldenYellow else PureWhite.copy(alpha = 0.28f)),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    imageVector = when (role) {
                                        PortalRole.CEO -> Icons.Default.AdminPanelSettings
                                        PortalRole.TEACHER -> Icons.Default.CastForEducation
                                        PortalRole.STUDENT -> Icons.Default.School
                                        PortalRole.PARENT -> Icons.Default.FamilyRestroom
                                    },
                                    contentDescription = role.label,
                                    tint = if (active) RoyalBlue else GoldenYellow,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            role.label,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (active) RoyalBlueDeep else PureWhite,
                                        )
                                        if (role == PortalRole.CEO) {
                                            Icon(
                                                Icons.Default.Lock,
                                                contentDescription = "Restricted to Founder & CEO",
                                                tint = if (active) CrimsonAlert else GoldenYellow,
                                                modifier = Modifier.size(15.dp),
                                            )
                                        }
                                    }
                                    Text(
                                        if (role == PortalRole.CEO) "Restricted to Founder & Director only" else role.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (active) InkSecondary else PureWhite.copy(alpha = 0.82f),
                                    )
                                }
                                if (active) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = SunriseOrange)
                                }
                            }
                        }
                    }

                    // Role-specific Verification Panel
                    Spacer(Modifier.height(14.dp))
                    when (selectedPortal) {
                        PortalRole.CEO -> {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = PureWhite,
                                border = BorderStroke(1.5.dp, CrimsonAlert.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = CrimsonAlert)
                                    Column {
                                        Text(
                                            "Single-Gmail CEO Lock",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = RoyalBlueDeep,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            "Exclusively locked to Founder & Director ${AcademyConstants.FOUNDER_NAME}'s single verified Gmail (${AcademyConstants.OFFICIAL_EMAIL}). Any other Gmail account is immediately rejected and signed out.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
                                        )
                                    }
                                }
                            }
                        }

                        PortalRole.TEACHER -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureWhite,
                                border = BorderStroke(1.5.dp, GoldenYellow),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        "Teacher ID Verification",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RoyalBlueDeep,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Enter the Teacher ID & Name issued by CEO ${AcademyConstants.FOUNDER_NAME}, then sign in with Google.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                    )
                                    OutlinedTextField(
                                        value = teacherCodeInput,
                                        onValueChange = { teacherCodeInput = it.uppercase() },
                                        label = { Text("CEO-Provided Teacher ID (e.g. TCH-102)") },
                                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = RoyalBlue) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("teacher_login_code_input"),
                                    )
                                    OutlinedTextField(
                                        value = teacherNameInput,
                                        onValueChange = { teacherNameInput = it },
                                        label = { Text("Teacher Full Name (e.g. Dr. Ananya Chatterjee)") },
                                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = SunriseOrange) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("teacher_login_name_input"),
                                    )
                                    Text(
                                        "Teachers can access only the Teacher Portal (no access to CEO, Student, or Parent portals).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalBlue,
                                    )
                                }
                            }
                        }

                        PortalRole.PARENT -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureWhite,
                                border = BorderStroke(1.5.dp, GoldenYellow),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        "Parent / Guardian Verification",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RoyalBlueDeep,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Enter your child's CEO-provided Student ID & Full Name, then sign in with Google to track their attendance, results & fees.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                    )
                                    OutlinedTextField(
                                        value = parentChildCodeInput,
                                        onValueChange = { parentChildCodeInput = it.uppercase() },
                                        label = { Text("Child's Student ID (e.g. SSA-2026-101)") },
                                        leadingIcon = { Icon(Icons.Default.Badge, contentDescription = null, tint = SunriseOrange) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("parent_child_code_input"),
                                    )
                                    OutlinedTextField(
                                        value = parentChildNameInput,
                                        onValueChange = { parentChildNameInput = it },
                                        label = { Text("Child's Full Name (e.g. Aarav Banerjee)") },
                                        leadingIcon = { Icon(Icons.Default.ChildCare, contentDescription = null, tint = RoyalBlue) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth().testTag("parent_child_name_input"),
                                    )
                                    Text(
                                        "Parents can view only their verified child's Parent Portal.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = RoyalBlue,
                                    )
                                }
                            }
                        }

                        PortalRole.STUDENT -> {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = PureWhite,
                                border = BorderStroke(1.5.dp, GoldenYellow),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Text(
                                        "Student Easy Access",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = RoyalBlueDeep,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        "Choose your new Gmail or enter the Student ID & Name provided by CEO ${AcademyConstants.FOUNDER_NAME}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InkSecondary,
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        val newGmailSelected = studentLoginMode == StudentLoginMode.NEW_GMAIL
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    studentLoginMode = StudentLoginMode.NEW_GMAIL
                                                    errorMessage = null
                                                }
                                                .testTag("student_mode_new_gmail"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (newGmailSelected) RoyalBlue else RoyalBlueContainer,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Icon(
                                                    Icons.Default.MailOutline,
                                                    contentDescription = null,
                                                    tint = if (newGmailSelected) PureWhite else RoyalBlue,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "New Gmail",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (newGmailSelected) PureWhite else RoyalBlueDeep,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }

                                        val ceoIdSelected = studentLoginMode == StudentLoginMode.CEO_ID_NAME
                                        Surface(
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 48.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .clickable {
                                                    studentLoginMode = StudentLoginMode.CEO_ID_NAME
                                                    errorMessage = null
                                                }
                                                .testTag("student_mode_ceo_id"),
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (ceoIdSelected) SunriseOrange else SunriseOrangeLight,
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center,
                                            ) {
                                                Icon(
                                                    Icons.Default.Badge,
                                                    contentDescription = null,
                                                    tint = if (ceoIdSelected) PureWhite else SunriseOrangeDark,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text(
                                                    "CEO ID & Name",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (ceoIdSelected) PureWhite else SunriseOrangeDark,
                                                    fontWeight = FontWeight.Bold,
                                                )
                                            }
                                        }
                                    }

                                    if (studentLoginMode == StudentLoginMode.NEW_GMAIL) {
                                        OutlinedTextField(
                                            value = studentNameInput,
                                            onValueChange = { studentNameInput = it },
                                            label = { Text("Your Full Name (Optional — uses Gmail name)") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("student_gmail_name_input"),
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = studentClassInput,
                                                onValueChange = { studentClassInput = it },
                                                label = { Text("Class") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                            OutlinedTextField(
                                                value = studentBoardInput,
                                                onValueChange = { studentBoardInput = it },
                                                label = { Text("Board") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                            )
                                        }
                                        Text(
                                            "Students receive private access to the Student Portal only.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoyalBlue,
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = ceoStudentCodeInput,
                                            onValueChange = { ceoStudentCodeInput = it.uppercase() },
                                            label = { Text("CEO-Provided Student ID (e.g. SSA-2026-101)") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Badge, contentDescription = null, tint = SunriseOrange)
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("student_ceo_id_input"),
                                        )
                                        OutlinedTextField(
                                            value = ceoStudentNameInput,
                                            onValueChange = { ceoStudentNameInput = it },
                                            label = { Text("Student Full Name (e.g. Aarav Banerjee)") },
                                            leadingIcon = {
                                                Icon(Icons.Default.Person, contentDescription = null, tint = RoyalBlue)
                                            },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("student_ceo_name_input"),
                                        )
                                        Text(
                                            "Ask CEO ${AcademyConstants.FOUNDER_NAME} if you need your official Student ID & registered name.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RoyalBlue,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    if (errorMessage != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = CrimsonSoft,
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = CrimsonAlert,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    val buttonLabel = when {
                        selectedPortal == PortalRole.CEO -> "Verify CEO Account with Google"
                        selectedPortal == PortalRole.TEACHER -> "Verify Teacher ID with Google"
                        selectedPortal == PortalRole.PARENT -> "Verify Child ID with Google"
                        studentLoginMode == StudentLoginMode.NEW_GMAIL -> "Sign in with New Gmail → Student Portal"
                        else -> "Verify CEO ID & Name with Google"
                    }

                    Button(
                        onClick = {
                            onClearExternalError()
                            // Validate role-specific inputs before starting Google Sign-In
                            when (selectedPortal) {
                                PortalRole.STUDENT -> {
                                    if (studentLoginMode == StudentLoginMode.CEO_ID_NAME) {
                                        if (ceoStudentCodeInput.trim().length < 3) {
                                            errorMessage = "Please enter the Student ID number provided by the CEO (e.g. SSA-2026-101)."
                                            return@Button
                                        }
                                        if (ceoStudentNameInput.trim().length < 2) {
                                            errorMessage = "Please enter the Student Full Name matching your CEO-provided ID."
                                            return@Button
                                        }
                                    }
                                }
                                PortalRole.TEACHER -> {
                                    if (teacherCodeInput.trim().length < 3) {
                                        errorMessage = "Please enter the Teacher ID issued by CEO (e.g. TCH-102)."
                                        return@Button
                                    }
                                    if (teacherNameInput.trim().length < 2) {
                                        errorMessage = "Please enter your registered Teacher Full Name."
                                        return@Button
                                    }
                                }
                                PortalRole.PARENT -> {
                                    if (parentChildCodeInput.trim().length < 3) {
                                        errorMessage = "Please enter your child's Student ID (e.g. SSA-2026-101)."
                                        return@Button
                                    }
                                    if (parentChildNameInput.trim().length < 2) {
                                        errorMessage = "Please enter your child's Full Name."
                                        return@Button
                                    }
                                }
                                PortalRole.CEO -> Unit
                            }

                            // CRITICAL SECURITY FIX: Stage role verification request SYNCHRONOUSLY BEFORE
                            // launching Google Sign-In so MainActivity has it the instant authStateFlow emits
                            // (prevents coroutine cancellation race when PortalAuthScreen unmounts on sign-in).
                            when (selectedPortal) {
                                PortalRole.STUDENT -> {
                                    val req = if (studentLoginMode == StudentLoginMode.CEO_ID_NAME) {
                                        StudentLoginRequest(
                                            mode = StudentLoginMode.CEO_ID_NAME,
                                            studentCode = ceoStudentCodeInput.trim(),
                                            studentName = ceoStudentNameInput.trim(),
                                            classLevel = studentClassInput.trim(),
                                            board = studentBoardInput.trim(),
                                        )
                                    } else {
                                        StudentLoginRequest(
                                            mode = StudentLoginMode.NEW_GMAIL,
                                            studentName = studentNameInput.trim(),
                                            classLevel = studentClassInput.trim(),
                                            board = studentBoardInput.trim(),
                                        )
                                    }
                                    onPortalAccessReady(PortalAccessRequest.StudentAccess(req))
                                }
                                PortalRole.TEACHER -> {
                                    onPortalAccessReady(
                                        PortalAccessRequest.TeacherAccess(
                                            teacherCode = teacherCodeInput.trim(),
                                            teacherName = teacherNameInput.trim(),
                                        )
                                    )
                                }
                                PortalRole.PARENT -> {
                                    onPortalAccessReady(
                                        PortalAccessRequest.ParentAccess(
                                            studentCode = parentChildCodeInput.trim(),
                                            childName = parentChildNameInput.trim(),
                                        )
                                    )
                                }
                                PortalRole.CEO -> Unit
                            }

                            isLoading = true
                            errorMessage = null
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                },
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PureWhite,
                            contentColor = RoyalBlueDeep,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 54.dp)
                            .testTag("google_sign_in_button"),
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = RoyalBlue,
                                strokeWidth = 2.5.dp,
                            )
                        } else {
                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = SunriseOrange)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                buttonLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }
        }
    }
}
