package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.*
import com.example.ui.components.GlassCard
import com.example.ui.components.SunriseGradientButton
import com.example.ui.screens.*
import com.example.ui.theme.*
import com.example.viewmodel.AcademyViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private data class PendingPublicEnquiry(
    val name: String,
    val phone: String,
    val email: String,
    val programme: String,
    val classLevel: String,
    val message: String,
)

private enum class SignedInDestination(val label: String, val icon: ImageVector) {
    PUBLIC("Showcase", Icons.Default.Public),
    CEO("CEO", Icons.Default.AdminPanelSettings),
    TEACHER("Teacher", Icons.Default.CastForEducation),
    STUDENT("Student", Icons.Default.School),
    PARENT("Parent", Icons.Default.FamilyRestroom),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // CRITICAL: Configure Firebase App Check BEFORE enableEdgeToEdge / setContent / any Firebase call
        configureAppCheck(this, intent)
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SunsshineAcademyTheme {
                SunsshineRootApp()
            }
        }
    }
}

@Composable
private fun SunsshineRootApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authStateFlow = remember { Firebase.auth.authStateFlow() }
    val currentUser by authStateFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    val publicShowcaseFlow = remember(context) {
        val dbId = context.getString(R.string.firestore_database_id)
        AcademyRepository(FirebaseFirestore.getInstance(dbId), Firebase.auth).observeAcademyShowcasePosts()
    }
    val publicShowcasePosts by publicShowcaseFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var showAuthScreen by remember { mutableStateOf(false) }
    var requestedPortal by remember { mutableStateOf(PortalRole.STUDENT) }
    var explicitPortalLoginAttempt by remember { mutableStateOf(false) }
    var pendingEnquiry by remember { mutableStateOf<PendingPublicEnquiry?>(null) }
    var pendingAccess by remember { mutableStateOf<PortalAccessRequest?>(null) }
    var authRejectedMessage by remember { mutableStateOf<String?>(null) }

    // Attempt silent Google credential sign-in once on launch
    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { showAuthScreen = false },
                onUnauthenticated = {},
                scope = scope,
            )
        }
    }

    val user = currentUser
    if (user == null) {
        if (showAuthScreen) {
            BackHandler {
                showAuthScreen = false
                explicitPortalLoginAttempt = false
            }
            PortalAuthScreen(
                selectedPortal = requestedPortal,
                onSelectPortal = {
                    requestedPortal = it
                    pendingAccess = null
                },
                onBackToLanding = {
                    showAuthScreen = false
                    explicitPortalLoginAttempt = false
                },
                onAuthSuccess = { showAuthScreen = false },
                onPortalAccessReady = { req ->
                    explicitPortalLoginAttempt = true
                    pendingAccess = req
                    requestedPortal = when (req) {
                        is PortalAccessRequest.StudentAccess -> PortalRole.STUDENT
                        is PortalAccessRequest.TeacherAccess -> PortalRole.TEACHER
                        is PortalAccessRequest.ParentAccess -> PortalRole.PARENT
                    }
                },
                externalError = authRejectedMessage,
                onClearExternalError = { authRejectedMessage = null },
            )
        } else {
            PublicLandingScreen(
                isSignedIn = false,
                showcasePosts = publicShowcasePosts,
                onOpenPortal = { portal ->
                    requestedPortal = portal
                    explicitPortalLoginAttempt = true
                    pendingAccess = null
                    authRejectedMessage = null
                    showAuthScreen = true
                },
                onSubmitPublicEnquiry = { name, phone, email, programme, classLevel, message ->
                    pendingEnquiry = PendingPublicEnquiry(name, phone, email, programme, classLevel, message)
                    requestedPortal = PortalRole.STUDENT
                    explicitPortalLoginAttempt = true
                    showAuthScreen = true
                },
            )
        }
    } else {
        // STRICT SINGLE-GMAIL CEO GATE (RUNS BEFORE MOUNTING AUTHENTICATED SHELL OR VIEWMODEL)
        val isStrictlyCeo = isVerifiedCeoUser(user)
        if (explicitPortalLoginAttempt && requestedPortal == PortalRole.CEO && !isStrictlyCeo) {
            val deniedEmail = user.email ?: "This Google account"
            LaunchedEffect(user.uid, requestedPortal) {
                signOutFromAcademy(credentialManager, scope) {
                    pendingAccess = null
                    explicitPortalLoginAttempt = false
                    authRejectedMessage = "Access Denied: $deniedEmail is NOT authorized for the CEO Portal. Only Founder & Director ${AcademyConstants.FOUNDER_NAME}'s single verified Gmail (${AcademyConstants.OFFICIAL_EMAIL}) can unlock the CEO Portal."
                    showAuthScreen = true
                }
            }
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(color = CrimsonAlert)
                    Text(
                        "Verifying CEO Authorization...",
                        style = MaterialTheme.typography.titleSmall,
                        color = RoyalBlue,
                    )
                }
            }
        } else {
            key(user.uid) {
                AuthenticatedAcademyShell(
                    user = user,
                    initialPortal = requestedPortal,
                    explicitPortalLoginAttempt = explicitPortalLoginAttempt,
                    pendingEnquiry = pendingEnquiry,
                    onConsumePendingEnquiry = { pendingEnquiry = null },
                    pendingAccess = pendingAccess,
                    onConsumePendingAccess = {
                        pendingAccess = null
                        explicitPortalLoginAttempt = false
                    },
                    onAccessDenied = { reason ->
                        signOutFromAcademy(credentialManager, scope) {
                            pendingAccess = null
                            explicitPortalLoginAttempt = false
                            authRejectedMessage = reason
                            showAuthScreen = true
                        }
                    },
                    onSignOut = {
                        signOutFromAcademy(credentialManager, scope) {
                            showAuthScreen = false
                            pendingAccess = null
                            explicitPortalLoginAttempt = false
                            authRejectedMessage = null
                        }
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedAcademyShell(
    user: FirebaseUser,
    initialPortal: PortalRole,
    explicitPortalLoginAttempt: Boolean,
    pendingEnquiry: PendingPublicEnquiry?,
    onConsumePendingEnquiry: () -> Unit,
    pendingAccess: PortalAccessRequest?,
    onConsumePendingAccess: () -> Unit,
    onAccessDenied: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    val context = LocalContext.current
    val dbId = remember(context) { context.getString(R.string.firestore_database_id) }
    val isCeo = remember(user.uid, user.email, user.isEmailVerified) {
        isVerifiedCeoUser(user)
    }
    val safeInitialPortal = remember(initialPortal, isCeo) {
        if (isCeo) initialPortal else PortalRole.STUDENT
    }

    val viewModel: AcademyViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val firestore = FirebaseFirestore.getInstance(dbId)
                val repo = AcademyRepository(firestore, Firebase.auth)
                AcademyViewModel(
                    repository = repo,
                    currentUserId = user.uid,
                    initialPortal = safeInitialPortal,
                )
            }
        },
    )

    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val selectedStudentId by viewModel.selectedStudentId.collectAsStateWithLifecycle()
    val selectedTeacherId by viewModel.selectedTeacherId.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val aiStreamingDoubtId by viewModel.aiStreamingDoubtId.collectAsStateWithLifecycle()
    val aiStreamingText by viewModel.aiStreamingText.collectAsStateWithLifecycle()
    val aiError by viewModel.aiError.collectAsStateWithLifecycle()
    val showcasePosts by viewModel.academyShowcasePosts.collectAsStateWithLifecycle()

    var isVerifyingPortalAccess by remember { mutableStateOf(!isCeo && pendingAccess != null) }

    // Strictly derive the user's single authorized role ONLY from their verified cloud profile (never client claim)
    val loadedProfile = (workspaceState as? UiState.Success)?.data?.profile
    val profileRoleString = loadedProfile?.activePortalView
    val hasVerifiedTeacher = !loadedProfile?.linkedTeacherCode.isNullOrBlank()
    val hasVerifiedStudentLink = !loadedProfile?.linkedStudentCode.isNullOrBlank()
    val authorizedRole: PortalRole = remember(isCeo, profileRoleString, hasVerifiedTeacher, hasVerifiedStudentLink) {
        if (isCeo) {
            PortalRole.CEO
        } else {
            when {
                profileRoleString == PortalRole.TEACHER.name && hasVerifiedTeacher -> PortalRole.TEACHER
                profileRoleString == PortalRole.PARENT.name && hasVerifiedStudentLink -> PortalRole.PARENT
                else -> PortalRole.STUDENT
            }
        }
    }

    // Reject unverified explicit Teacher/Parent portal login attempts immediately
    LaunchedEffect(loadedProfile, explicitPortalLoginAttempt, initialPortal, isCeo, pendingAccess) {
        if (!isCeo && explicitPortalLoginAttempt && pendingAccess == null && loadedProfile != null) {
            if (initialPortal == PortalRole.TEACHER && !hasVerifiedTeacher) {
                onAccessDenied("Access Denied: A verified CEO-issued Teacher ID & Name is required to access the Teacher Portal.")
            } else if (initialPortal == PortalRole.PARENT && !hasVerifiedStudentLink) {
                onAccessDenied("Access Denied: Your child's verified Student ID & Name is required to access the Parent Portal.")
            }
        }
    }

    val homeDestination: SignedInDestination = remember(authorizedRole) {
        when (authorizedRole) {
            PortalRole.CEO -> SignedInDestination.CEO
            PortalRole.TEACHER -> SignedInDestination.TEACHER
            PortalRole.STUDENT -> SignedInDestination.STUDENT
            PortalRole.PARENT -> SignedInDestination.PARENT
        }
    }

    // RBAC Navigation Allowlist: Single CEO sees all 5 tabs; Students/Teachers/Parents see ONLY their own locked portal + Showcase
    val allowedDestinations: List<SignedInDestination> = remember(isCeo, homeDestination) {
        if (isCeo) {
            SignedInDestination.entries
        } else {
            listOf(homeDestination, SignedInDestination.PUBLIC)
        }
    }

    var currentDest by remember { mutableStateOf(homeDestination) }

    // Enforce destination lock whenever role or allowedDestinations changes
    LaunchedEffect(allowedDestinations, homeDestination) {
        if (currentDest !in allowedDestinations) {
            currentDest = homeDestination
        }
    }

    // Flush any enquiry filled on the public page right after sign-in
    LaunchedEffect(pendingEnquiry) {
        if (pendingEnquiry != null) {
            viewModel.submitEnquiry(
                applicantName = pendingEnquiry.name,
                phone = pendingEnquiry.phone,
                email = pendingEnquiry.email.takeIf { it.isNotBlank() },
                interestedProgramme = pendingEnquiry.programme,
                classLevel = pendingEnquiry.classLevel,
                message = pendingEnquiry.message.takeIf { it.isNotBlank() },
            )
            onConsumePendingEnquiry()
        }
    }

    // Complete role-verified Student / Teacher / Parent onboarding right after Google Sign-In
    LaunchedEffect(pendingAccess, isCeo) {
        val req = pendingAccess ?: return@LaunchedEffect
        if (isCeo) {
            onConsumePendingAccess()
            isVerifyingPortalAccess = false
            return@LaunchedEffect
        }
        isVerifyingPortalAccess = true
        when (req) {
            is PortalAccessRequest.StudentAccess -> {
                currentDest = SignedInDestination.STUDENT
                viewModel.completeStudentPortalLogin(
                    request = req.request,
                    googleDisplayName = user.displayName,
                    googleEmail = user.email,
                    onSuccess = {
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                    },
                    onError = { err ->
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                        if (req.request.mode == StudentLoginMode.CEO_ID_NAME) {
                            onAccessDenied(err)
                        }
                    },
                )
            }
            is PortalAccessRequest.TeacherAccess -> {
                viewModel.completeTeacherPortalLogin(
                    teacherCode = req.teacherCode,
                    teacherName = req.teacherName,
                    onSuccess = {
                        currentDest = SignedInDestination.TEACHER
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                    },
                    onError = { err ->
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                        onAccessDenied(err)
                    },
                )
            }
            is PortalAccessRequest.ParentAccess -> {
                viewModel.completeParentPortalLogin(
                    studentCode = req.studentCode,
                    childName = req.childName,
                    googleEmail = user.email,
                    onSuccess = {
                        currentDest = SignedInDestination.PARENT
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                    },
                    onError = { err ->
                        isVerifyingPortalAccess = false
                        onConsumePendingAccess()
                        onAccessDenied(err)
                    },
                )
            }
        }
    }

    // Auto-select previously linked student / teacher profile on returning sessions
    val linkedStudentIdFromProfile = (workspaceState as? UiState.Success)?.data?.profile?.linkedStudentId
    LaunchedEffect(linkedStudentIdFromProfile) {
        if (selectedStudentId == null && !linkedStudentIdFromProfile.isNullOrBlank()) {
            viewModel.selectStudent(linkedStudentIdFromProfile)
        }
    }
    val linkedTeacherIdFromProfile = (workspaceState as? UiState.Success)?.data?.profile?.linkedTeacherId
    LaunchedEffect(linkedTeacherIdFromProfile) {
        if (selectedTeacherId == null && !linkedTeacherIdFromProfile.isNullOrBlank()) {
            viewModel.selectTeacher(linkedTeacherIdFromProfile)
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            viewModel.clearBanner()
        }
    }

    // Hardware back from Showcase returns strictly to this user's authorized home portal
    BackHandler(enabled = currentDest != homeDestination) {
        currentDest = homeDestination
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (isWideScreen) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                ) {
                    Spacer(Modifier.height(12.dp))
                    allowedDestinations.forEach { dest ->
                        NavigationRailItem(
                            selected = currentDest == dest,
                            onClick = {
                                currentDest = dest
                                if (isCeo) {
                                    when (dest) {
                                        SignedInDestination.CEO -> viewModel.switchPortal(PortalRole.CEO)
                                        SignedInDestination.TEACHER -> viewModel.switchPortal(PortalRole.TEACHER)
                                        SignedInDestination.STUDENT -> viewModel.switchPortal(PortalRole.STUDENT)
                                        SignedInDestination.PARENT -> viewModel.switchPortal(PortalRole.PARENT)
                                        SignedInDestination.PUBLIC -> Unit
                                    }
                                }
                            },
                            icon = { Icon(dest.icon, contentDescription = dest.label) },
                            label = { Text(dest.label, maxLines = 1) },
                            modifier = Modifier.testTag("nav_rail_${dest.name.lowercase()}"),
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = RoyalBlueDeep,
                            titleContentColor = PureWhite,
                            actionIconContentColor = PureWhite,
                        ),
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.sunsshine_icon_clean),
                                    contentDescription = "Sunsshine Academy Logo",
                                    modifier = Modifier.size(34.dp).clip(RoundedCornerShape(8.dp)),
                                    contentScale = ContentScale.Crop,
                                )
                                Column {
                                    Text(
                                        text = "Sunsshine • ${currentDest.label}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${authorizedRole.name} • ${user.email ?: user.displayName ?: "Authenticated"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GoldenYellow,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("sign_out_button"),
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = "Sign Out",
                                )
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!isWideScreen) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            allowedDestinations.forEach { dest ->
                                NavigationBarItem(
                                    selected = currentDest == dest,
                                    onClick = {
                                        currentDest = dest
                                        if (isCeo) {
                                            when (dest) {
                                                SignedInDestination.CEO -> viewModel.switchPortal(PortalRole.CEO)
                                                SignedInDestination.TEACHER -> viewModel.switchPortal(PortalRole.TEACHER)
                                                SignedInDestination.STUDENT -> viewModel.switchPortal(PortalRole.STUDENT)
                                                SignedInDestination.PARENT -> viewModel.switchPortal(PortalRole.PARENT)
                                                SignedInDestination.PUBLIC -> Unit
                                            }
                                        }
                                    },
                                    icon = { Icon(dest.icon, contentDescription = dest.label) },
                                    label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    modifier = Modifier.testTag("nav_bar_${dest.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (currentDest == SignedInDestination.PUBLIC) {
                        PublicLandingScreen(
                            isSignedIn = true,
                            showcasePosts = showcasePosts,
                            onOpenPortal = { portal ->
                                if (isCeo) {
                                    viewModel.switchPortal(portal)
                                    currentDest = when (portal) {
                                        PortalRole.CEO -> SignedInDestination.CEO
                                        PortalRole.TEACHER -> SignedInDestination.TEACHER
                                        PortalRole.STUDENT -> SignedInDestination.STUDENT
                                        PortalRole.PARENT -> SignedInDestination.PARENT
                                    }
                                } else if (portal == authorizedRole) {
                                    currentDest = homeDestination
                                } else {
                                    viewModel.showStatusMessage(
                                        "Access Restricted: You are signed in as ${authorizedRole.label}. Sign out to switch portals."
                                    )
                                }
                            },
                            onSubmitPublicEnquiry = { name, phone, email, programme, classLevel, message ->
                                viewModel.submitEnquiry(
                                    applicantName = name,
                                    phone = phone,
                                    email = email.takeIf { it.isNotBlank() },
                                    interestedProgramme = programme,
                                    classLevel = classLevel,
                                    message = message.takeIf { it.isNotBlank() },
                                )
                            },
                        )
                    } else {
                        when (val state = workspaceState) {
                            is UiState.Loading -> {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        CircularProgressIndicator(color = SunriseOrange)
                                        Text(
                                            "Verifying ${authorizedRole.label} Access...",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = RoyalBlue,
                                        )
                                    }
                                }
                            }

                            is UiState.Error -> {
                                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                                        Text("Cloud Sync Error", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
                                        Spacer(Modifier.height(6.dp))
                                        Text(state.message, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                        Spacer(Modifier.height(12.dp))
                                        SunriseGradientButton(
                                            text = "Retry Sync",
                                            icon = Icons.Default.Refresh,
                                            onClick = { viewModel.reseedDemoData() },
                                            modifier = Modifier.fillMaxWidth(),
                                        )
                                    }
                                }
                            }

                            is UiState.Success -> {
                                if (isVerifyingPortalAccess) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(12.dp),
                                        ) {
                                            CircularProgressIndicator(color = SunriseOrange)
                                            Text(
                                                "Verifying Portal Credentials...",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = RoyalBlue,
                                            )
                                        }
                                    }
                                } else when (currentDest) {
                                    SignedInDestination.CEO -> {
                                        if (isCeo) {
                                            CeoAdminPortalScreen(
                                                data = state.data,
                                                viewModel = viewModel,
                                                aiStreamingDoubtId = aiStreamingDoubtId,
                                                aiStreamingText = aiStreamingText,
                                                aiError = aiError,
                                            )
                                        } else {
                                            RestrictedPortalGuardCard(
                                                authorizedRole = authorizedRole,
                                                onReturnToAuthorizedPortal = { currentDest = homeDestination },
                                            )
                                        }
                                    }
                                    SignedInDestination.TEACHER -> {
                                        if (isCeo || authorizedRole == PortalRole.TEACHER) {
                                            TeacherPortalScreen(
                                                data = state.data,
                                                selectedTeacherId = selectedTeacherId,
                                                viewModel = viewModel,
                                                aiStreamingDoubtId = aiStreamingDoubtId,
                                                aiStreamingText = aiStreamingText,
                                                aiError = aiError,
                                                isCeoMode = isCeo,
                                            )
                                        } else {
                                            RestrictedPortalGuardCard(
                                                authorizedRole = authorizedRole,
                                                onReturnToAuthorizedPortal = { currentDest = homeDestination },
                                            )
                                        }
                                    }
                                    SignedInDestination.STUDENT -> {
                                        if (isCeo || authorizedRole == PortalRole.STUDENT) {
                                            StudentPortalScreen(
                                                data = state.data,
                                                selectedStudentId = selectedStudentId,
                                                viewModel = viewModel,
                                                aiStreamingDoubtId = aiStreamingDoubtId,
                                                aiStreamingText = aiStreamingText,
                                                aiError = aiError,
                                                currentUserDisplayName = user.displayName,
                                                currentUserEmail = user.email,
                                                isCeoMode = isCeo,
                                            )
                                        } else {
                                            RestrictedPortalGuardCard(
                                                authorizedRole = authorizedRole,
                                                onReturnToAuthorizedPortal = { currentDest = homeDestination },
                                            )
                                        }
                                    }
                                    SignedInDestination.PARENT -> {
                                        if (isCeo || authorizedRole == PortalRole.PARENT) {
                                            ParentPortalScreen(
                                                data = state.data,
                                                selectedStudentId = selectedStudentId,
                                                viewModel = viewModel,
                                                isCeoMode = isCeo,
                                            )
                                        } else {
                                            RestrictedPortalGuardCard(
                                                authorizedRole = authorizedRole,
                                                onReturnToAuthorizedPortal = { currentDest = homeDestination },
                                            )
                                        }
                                    }
                                    SignedInDestination.PUBLIC -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RestrictedPortalGuardCard(
    authorizedRole: PortalRole,
    onReturnToAuthorizedPortal: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Default.Lock, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(36.dp))
            Spacer(Modifier.height(8.dp))
            Text("Access Restricted", style = MaterialTheme.typography.titleLarge, color = CrimsonAlert)
            Spacer(Modifier.height(6.dp))
            Text(
                "Your account is authorized exclusively for ${authorizedRole.label}. Other portals are protected.",
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
            )
            Spacer(Modifier.height(14.dp))
            SunriseGradientButton(
                text = "Return to ${authorizedRole.label}",
                icon = Icons.Default.ArrowForward,
                onClick = onReturnToAuthorizedPortal,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
