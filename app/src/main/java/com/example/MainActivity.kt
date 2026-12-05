package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inbox
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.demo.MedPlusDemoStore
import com.example.data.model.AccountType
import com.example.data.model.AppSurface
import com.example.data.model.AppointmentStatus
import com.example.data.model.BookedBy
import com.example.data.model.PatientRecord
import com.example.data.repository.MedPlusRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOut
import com.example.ui.components.DemoModeBannerStrip
import com.example.ui.components.MedPlusTopBar
import com.example.ui.institution.InstitutionClinicScreen
import com.example.ui.institution.InstitutionInboxScreen
import com.example.ui.institution.InstitutionOverviewScreen
import com.example.ui.institution.InstitutionPatientsScreen
import com.example.ui.institution.InstitutionRecordsScreen
import com.example.ui.marketing.MarketingLandingScreen
import com.example.ui.onboarding.AccountOnboardingFlow
import com.example.ui.patient.BookAppointmentDialog
import com.example.ui.patient.PatientCareScreen
import com.example.ui.patient.PatientHomeScreen
import com.example.ui.patient.PatientMessagesScreen
import com.example.ui.patient.PatientProfileDialog
import com.example.ui.patient.PatientRoutinesScreen
import com.example.ui.patient.PatientVisitsAndRecordsScreen
import com.example.ui.state.MedPlusViewModel
import com.example.ui.state.MedPlusWorkspaceActions
import com.example.ui.state.MedPlusWorkspaceData
import com.example.ui.state.UiState
import com.example.ui.theme.MedPlusTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MedPlusTheme {
                AppContent()
            }
        }
    }
}

private data class NavTabItem(
    val label: String,
    val icon: ImageVector
)

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isDemoMode by remember { mutableStateOf(false) }
    var demoInitialSurface by remember { mutableStateOf(AppSurface.PATIENT) }
    var showAuthScreen by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isDemoMode = false
                showAuthScreen = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    when {
        isDemoMode -> {
            MedPlusDemoShell(
                initialSurface = demoInitialSurface,
                onSignInFromDemo = {
                    isDemoMode = false
                    showAuthScreen = true
                },
                onBackToMarketing = {
                    isDemoMode = false
                    showAuthScreen = false
                }
            )
        }
        currentUser != null -> {
            val user = checkNotNull(currentUser)
            val uid = user.uid
            key(uid) {
                val viewModel: MedPlusViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            MedPlusViewModel(
                                repository = MedPlusRepository(db),
                                currentUserId = uid,
                                currentUserName = user.displayName ?: "Care Coordinator",
                                currentUserEmail = user.email ?: "staff@medplus.local"
                            )
                        }
                    }
                )
                MedPlusLiveShell(
                    viewModel = viewModel,
                    fallbackDisplayName = user.displayName ?: "Care Coordinator"
                )
            }
        }
        showAuthScreen -> {
            AuthScreen(
                onAuthSuccess = {
                    currentUser = Firebase.auth.currentUser
                    showAuthScreen = false
                },
                onBackToMarketing = { showAuthScreen = false }
            )
        }
        else -> {
            MarketingLandingScreen(
                onTryDemo = { surface ->
                    demoInitialSurface = surface
                    isDemoMode = true
                },
                onCreateOrSignIn = { showAuthScreen = true }
            )
        }
    }
}

@Composable
private fun MedPlusDemoShell(
    initialSurface: AppSurface,
    onSignInFromDemo: () -> Unit,
    onBackToMarketing: () -> Unit
) {
    val demoStore = remember(initialSurface) { MedPlusDemoStore(initialSurface) }
    val data by demoStore.data.collectAsStateWithLifecycle()
    val feedbackMessage by demoStore.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            demoStore.clearFeedback()
        }
    }

    BackHandler {
        onBackToMarketing()
    }

    MedPlusWorkspaceScaffold(
        data = data,
        fallbackDisplayName = "Demo Coordinator",
        isDemoMode = true,
        canSwitchToStaff = true,
        isMutating = false,
        snackbarHostState = snackbarHostState,
        actions = demoStore,
        onSignOutOrExitDemo = onBackToMarketing,
        onExitDemoToSignIn = onSignInFromDemo
    )
}

@Composable
private fun MedPlusLiveShell(
    viewModel: MedPlusViewModel,
    fallbackDisplayName: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val isMutating by viewModel.isMutating.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    when (val state = uiState) {
        is UiState.Loading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text("Syncing Med+ workspace...", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Workspace Connection Issue", style = MaterialTheme.typography.titleLarge)
                    Text(state.message, style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = { signOut(credentialManager, scope) }) {
                        Text("Sign Out & Retry")
                    }
                }
            }
        }
        is UiState.Success -> {
            val data = state.data
            val activeInstitution = data.activeInstitution
            if (activeInstitution == null) {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    contentWindowInsets = WindowInsets.safeDrawing
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        AccountOnboardingFlow(
                            initialAccountType = data.accountType,
                            defaultDisplayName = data.userAccount?.displayName ?: fallbackDisplayName,
                            isMutating = isMutating,
                            onSelectAccountType = { type -> viewModel.setAccountType(type) },
                            onSaveInstitution = { name, county, tier, beds, regCode, phone ->
                                viewModel.saveInstitution(
                                    existingId = null,
                                    name = name,
                                    county = county,
                                    tier = tier,
                                    bedCount = beds,
                                    registrationCode = regCode,
                                    phoneSupport = phone,
                                    actorName = data.userAccount?.displayName ?: fallbackDisplayName,
                                    actorRole = data.activeRole
                                )
                            },
                            onSetupIndividual = { fullName, phone, yob, sex, conditions, clinic, county, med, dose, freq, days, prescriber ->
                                viewModel.setupIndividualWorkspace(
                                    fullName = fullName,
                                    phone = phone,
                                    yearOfBirth = yob,
                                    sex = sex,
                                    chronicConditions = conditions,
                                    linkedClinicName = clinic,
                                    county = county,
                                    initialMedicationName = med,
                                    initialDosage = dose,
                                    initialFrequency = freq,
                                    initialDurationDays = days,
                                    initialPrescriber = prescriber
                                )
                            },
                            onSignOut = { signOut(credentialManager, scope) }
                        )
                    }
                }
            } else {
                val isIndividualAccount = data.accountType == AccountType.INDIVIDUAL
                MedPlusWorkspaceScaffold(
                    data = data,
                    fallbackDisplayName = fallbackDisplayName,
                    isDemoMode = false,
                    canSwitchToStaff = !isIndividualAccount,
                    isMutating = isMutating,
                    snackbarHostState = snackbarHostState,
                    actions = viewModel,
                    onSignOutOrExitDemo = { signOut(credentialManager, scope) },
                    onExitDemoToSignIn = {}
                )
            }
        }
    }
}

@Composable
private fun MedPlusWorkspaceScaffold(
    data: MedPlusWorkspaceData,
    fallbackDisplayName: String,
    isDemoMode: Boolean,
    canSwitchToStaff: Boolean,
    isMutating: Boolean,
    snackbarHostState: SnackbarHostState,
    actions: MedPlusWorkspaceActions,
    onSignOutOrExitDemo: () -> Unit,
    onExitDemoToSignIn: () -> Unit
) {
    val activeInstitution = data.activeInstitution ?: return
    val activeSurface = if (!canSwitchToStaff) AppSurface.PATIENT else data.activeSurface
    val actorName = data.userAccount?.displayName ?: fallbackDisplayName

    var institutionTab by remember { mutableIntStateOf(0) }
    var inboxSubTab by remember { mutableIntStateOf(0) }
    var clinicSubTab by remember { mutableIntStateOf(0) }
    var patientTab by remember { mutableIntStateOf(0) }
    var visitsSubTab by remember { mutableIntStateOf(0) }

    var showRegisterPatientDialog by remember { mutableStateOf(false) }
    var showNewEncounterDialog by remember { mutableStateOf(false) }
    var encounterPreselectPatient by remember { mutableStateOf<PatientRecord?>(null) }
    var selectedEncounterId by remember { mutableStateOf<String?>(null) }
    var showPatientProfileDialog by remember { mutableStateOf(false) }
    var showBookAppointmentDialog by remember { mutableStateOf(false) }
    var bookingInitialReason by remember { mutableStateOf("") }

    if (activeSurface == AppSurface.INSTITUTION && institutionTab != 0) {
        BackHandler { institutionTab = 0 }
    } else if (activeSurface == AppSurface.PATIENT && patientTab != 0) {
        BackHandler { patientTab = 0 }
    }

    val institutionTabs = listOf(
        NavTabItem("Overview", Icons.Default.Dashboard),
        NavTabItem("Patients", Icons.Default.People),
        NavTabItem("Records", Icons.AutoMirrored.Filled.Assignment),
        NavTabItem("Inbox", Icons.Default.Inbox),
        NavTabItem("Clinic", Icons.Default.Business)
    )
    val patientTabs = listOf(
        NavTabItem("Home", Icons.Default.Home),
        NavTabItem("Program", Icons.Default.Medication),
        NavTabItem("Routines", Icons.Default.DirectionsRun),
        NavTabItem("Visits", Icons.Default.CalendarMonth),
        NavTabItem("Messages", Icons.AutoMirrored.Filled.Message)
    )

    val currentTabs = if (activeSurface == AppSurface.INSTITUTION) institutionTabs else patientTabs
    val selectedIndex = if (activeSurface == AppSurface.INSTITUTION) institutionTab else patientTab

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 640.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    if (isDemoMode) {
                        DemoModeBannerStrip(
                            activeSurface = activeSurface,
                            onSwitchSurface = { actions.switchSurface(it) },
                            onExitDemo = onExitDemoToSignIn
                        )
                    }
                    MedPlusTopBar(
                        title = if (activeSurface == AppSurface.INSTITUTION) {
                            activeInstitution.name
                        } else {
                            "My Med+ Care"
                        },
                        subtitle = if (activeSurface == AppSurface.INSTITUTION) {
                            "${data.activeRole.label} • ${activeInstitution.county}"
                        } else {
                            val patName = data.activePatient?.fullName ?: "Personal Care"
                            "$patName • ${activeInstitution.name}"
                        },
                        activeSurface = activeSurface,
                        showSurfaceToggle = canSwitchToStaff && !isDemoMode,
                        onSwitchSurface = {
                            val next = if (activeSurface == AppSurface.INSTITUTION) AppSurface.PATIENT else AppSurface.INSTITUTION
                            actions.switchSurface(next)
                        },
                        onProfileClick = {
                            if (activeSurface == AppSurface.PATIENT) {
                                showPatientProfileDialog = true
                            } else {
                                institutionTab = 4
                                clinicSubTab = 3
                            }
                        }
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        currentTabs.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedIndex == index,
                                onClick = {
                                    if (activeSurface == AppSurface.INSTITUTION) {
                                        institutionTab = index
                                    } else {
                                        patientTab = index
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(modifier = Modifier.fillMaxHeight()) {
                        currentTabs.forEachIndexed { index, item ->
                            NavigationRailItem(
                                selected = selectedIndex == index,
                                onClick = {
                                    if (activeSurface == AppSurface.INSTITUTION) {
                                        institutionTab = index
                                    } else {
                                        patientTab = index
                                    }
                                },
                                icon = { Icon(item.icon, contentDescription = item.label) },
                                label = { Text(item.label) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 840.dp)
                    ) {
                        if (activeSurface == AppSurface.INSTITUTION) {
                            when (institutionTab) {
                                0 -> InstitutionOverviewScreen(
                                    data = data,
                                    onSwitchRole = { actions.switchStaffRole(it) },
                                    onRegisterPatientClick = {
                                        institutionTab = 1
                                        showRegisterPatientDialog = true
                                    },
                                    onNewEncounterClick = {
                                        encounterPreselectPatient = data.patients.firstOrNull()
                                        institutionTab = 2
                                        showNewEncounterDialog = true
                                    },
                                    onOpenEncounter = { encId ->
                                        selectedEncounterId = encId
                                        institutionTab = 2
                                    },
                                    onOpenCareInbox = { subTab ->
                                        inboxSubTab = subTab
                                        institutionTab = 3
                                    },
                                    onOpenAppointments = {
                                        clinicSubTab = 0
                                        institutionTab = 4
                                    },
                                    onOpenAuditTrail = {
                                        clinicSubTab = 1
                                        institutionTab = 4
                                    }
                                )
                                1 -> InstitutionPatientsScreen(
                                    data = data,
                                    showRegisterDialog = showRegisterPatientDialog,
                                    onShowRegisterDialog = { showRegisterPatientDialog = it },
                                    onRegisterPatient = { fullName, fileNo, phone, yob, sex, conditions, consent ->
                                        actions.registerPatient(
                                            institutionId = activeInstitution.id,
                                            fullName = fullName,
                                            clinicFileNumber = fileNo,
                                            phone = phone,
                                            yearOfBirth = yob,
                                            sex = sex,
                                            chronicConditions = conditions,
                                            consentToCoordinate = consent,
                                            actorName = actorName,
                                            actorRole = data.activeRole
                                        )
                                    },
                                    onNewEncounterForPatient = { pat ->
                                        encounterPreselectPatient = pat
                                        institutionTab = 2
                                        showNewEncounterDialog = true
                                    },
                                    onOpenEncounter = { encId ->
                                        selectedEncounterId = encId
                                        institutionTab = 2
                                    },
                                    onOpenInPatientApp = { pat ->
                                        actions.selectActivePatient(pat.id)
                                        actions.switchSurface(AppSurface.PATIENT)
                                    },
                                    isMutating = isMutating
                                )
                                2 -> InstitutionRecordsScreen(
                                    data = data,
                                    selectedEncounterId = selectedEncounterId,
                                    onSelectEncounter = { selectedEncounterId = it },
                                    showNewEncounterDialog = showNewEncounterDialog,
                                    initialPatientForEncounter = encounterPreselectPatient,
                                    onShowNewEncounterDialog = { showNewEncounterDialog = it },
                                    onCreateEncounter = { pat, visitType, complaint, note, summary, signNow ->
                                        actions.createEncounter(
                                            institutionId = activeInstitution.id,
                                            patient = pat,
                                            clinicianName = actorName,
                                            clinicianRole = data.activeRole,
                                            visitType = visitType,
                                            chiefComplaint = complaint,
                                            clinicianNote = note,
                                            patientSummary = summary,
                                            signImmediately = signNow
                                        )
                                    },
                                    onSignEncounter = { enc, summary ->
                                        actions.signEncounter(enc, summary, actorName, data.activeRole)
                                    },
                                    onReleaseEncounter = { enc, summary ->
                                        actions.releaseEncounter(enc, summary, actorName, data.activeRole)
                                    },
                                    onIssuePrescription = { enc, med, dose, freq, days, instr ->
                                        actions.issuePrescription(
                                            encounter = enc,
                                            medicationName = med,
                                            dosage = dose,
                                            frequency = freq,
                                            durationDays = days,
                                            instructions = instr,
                                            prescribedBy = actorName,
                                            actorRole = data.activeRole
                                        )
                                    },
                                    onReleasePrescription = { rx ->
                                        actions.releasePrescription(rx, actorName, data.activeRole)
                                    },
                                    onCreateFollowUpFromEncounter = { enc, title, instr, role, days, release ->
                                        actions.createFollowUp(
                                            institutionId = activeInstitution.id,
                                            patientId = enc.patientId,
                                            patientName = enc.patientName,
                                            encounterId = enc.id,
                                            title = title,
                                            instructions = instr,
                                            assignedRole = role,
                                            dueDateEpochMs = System.currentTimeMillis() + days * 86_400_000L,
                                            releaseToPatient = release,
                                            actorName = actorName,
                                            actorRole = data.activeRole
                                        )
                                    },
                                    isMutating = isMutating
                                )
                                3 -> InstitutionInboxScreen(
                                    data = data,
                                    selectedSubTab = inboxSubTab,
                                    onSelectSubTab = { inboxSubTab = it },
                                    onReplyToMessage = { msg, reply ->
                                        actions.sendCareMessage(
                                            institutionId = msg.institutionId,
                                            patientId = msg.patientId,
                                            patientName = msg.patientName,
                                            fromPatient = false,
                                            senderName = actorName,
                                            senderRole = data.activeRole.name,
                                            body = reply,
                                            replyToPatientMessageId = msg.id
                                        )
                                    },
                                    onResolveMessage = { msg ->
                                        actions.markMessageResolved(msg, actorName, data.activeRole)
                                    },
                                    onUpdateFollowUp = { task, status, note ->
                                        actions.updateFollowUpStatus(task, status, note, actorName, data.activeRole)
                                    },
                                    onReleaseFollowUp = { task ->
                                        actions.releaseFollowUp(task, actorName, data.activeRole)
                                    },
                                    onCreateStandaloneFollowUp = { pat, title, instr, role, days, release ->
                                        actions.createFollowUp(
                                            institutionId = activeInstitution.id,
                                            patientId = pat.id,
                                            patientName = pat.fullName,
                                            encounterId = null,
                                            title = title,
                                            instructions = instr,
                                            assignedRole = role,
                                            dueDateEpochMs = System.currentTimeMillis() + days * 86_400_000L,
                                            releaseToPatient = release,
                                            actorName = actorName,
                                            actorRole = data.activeRole
                                        )
                                    },
                                    onReviewMedicationLog = { log, note ->
                                        actions.reviewMedicationLog(log, note, actorName, data.activeRole)
                                    },
                                    onApproveRenewal = { rx ->
                                        actions.approvePrescriptionRenewal(rx, actorName, data.activeRole)
                                    },
                                    isMutating = isMutating
                                )
                                else -> InstitutionClinicScreen(
                                    data = data,
                                    selectedSubTab = clinicSubTab,
                                    onSelectSubTab = { clinicSubTab = it },
                                    onScheduleAppointment = { pat, clinician, reason, days ->
                                        actions.scheduleAppointment(
                                            institutionId = activeInstitution.id,
                                            patient = pat,
                                            clinicianName = clinician,
                                            reason = reason,
                                            scheduledAtEpochMs = System.currentTimeMillis() + days * 86_400_000L,
                                            actorName = actorName,
                                            actorRole = data.activeRole.name,
                                            bookedBy = BookedBy.STAFF
                                        )
                                    },
                                    onUpdateAppointmentStatus = { appt, status ->
                                        actions.updateAppointmentStatus(
                                            appointment = appt,
                                            newStatus = status,
                                            patientConfirmed = appt.patientConfirmed,
                                            actorName = actorName,
                                            actorRole = data.activeRole.name
                                        )
                                    },
                                    onSaveInstitution = { name, county, tier, beds, reg, phone ->
                                        actions.saveInstitution(
                                            existingId = activeInstitution.id,
                                            name = name,
                                            county = county,
                                            tier = tier,
                                            bedCount = beds,
                                            registrationCode = reg,
                                            phoneSupport = phone,
                                            actorName = actorName,
                                            actorRole = data.activeRole
                                        )
                                    },
                                    onSwitchRole = { actions.switchStaffRole(it) },
                                    onSwitchSurface = { actions.switchSurface(it) },
                                    onSignOut = onSignOutOrExitDemo,
                                    isMutating = isMutating
                                )
                            }
                        } else {
                            // INDIVIDUAL / PATIENT EXPERIENCE
                            when (patientTab) {
                                0 -> PatientHomeScreen(
                                    data = data,
                                    canSwitchToStaff = canSwitchToStaff,
                                    onSelectPatient = { actions.selectActivePatient(it.id) },
                                    onLogMedication = { rx, status, note ->
                                        val patName = data.activePatient?.fullName ?: "Patient"
                                        actions.logPatientMedication(rx, patName, status, note)
                                    },
                                    onRequestRenewal = { rx ->
                                        val patName = data.activePatient?.fullName ?: "Patient"
                                        actions.requestPrescriptionRenewal(rx, patName)
                                    },
                                    onConfirmAppointment = { appt ->
                                        actions.updateAppointmentStatus(
                                            appointment = appt,
                                            newStatus = AppointmentStatus.CONFIRMED,
                                            patientConfirmed = true,
                                            actorName = data.activePatient?.fullName ?: "Patient",
                                            actorRole = "PATIENT"
                                        )
                                    },
                                    onOpenBookAppointment = {
                                        bookingInitialReason = ""
                                        showBookAppointmentDialog = true
                                    },
                                    onNavigateToTab = { tabIdx -> patientTab = tabIdx },
                                    onSwitchToStaff = { actions.switchSurface(AppSurface.INSTITUTION) },
                                    isMutating = isMutating
                                )
                                1 -> PatientCareScreen(
                                    data = data,
                                    onLogMedication = { rx, status, note ->
                                        val patName = data.activePatient?.fullName ?: "Patient"
                                        actions.logPatientMedication(rx, patName, status, note)
                                    },
                                    onAddPrescribedMed = { name, dosage, freq, days, instr, prescriber ->
                                        val pat = data.activePatient
                                        if (pat != null) {
                                            val existingEncId = data.encounters.firstOrNull { it.patientId == pat.id }?.id
                                            actions.addPatientEnteredPrescription(
                                                institutionId = pat.institutionId,
                                                patient = pat,
                                                existingEncounterId = existingEncId,
                                                medicationName = name,
                                                dosage = dosage,
                                                frequency = freq,
                                                durationDays = days,
                                                instructions = instr,
                                                prescribedBy = prescriber
                                            )
                                        }
                                    },
                                    onRequestRenewal = { rx ->
                                        val patName = data.activePatient?.fullName ?: "Patient"
                                        actions.requestPrescriptionRenewal(rx, patName)
                                    },
                                    onCreateReminder = { title, category, timeLabel ->
                                        val pat = data.activePatient
                                        if (pat != null) {
                                            actions.createCareReminder(
                                                institutionId = pat.institutionId,
                                                patientId = pat.id,
                                                patientName = pat.fullName,
                                                title = title,
                                                category = category,
                                                timeLabel = timeLabel
                                            )
                                        }
                                    },
                                    onToggleReminderCompleted = { actions.toggleReminderCompletedToday(it) },
                                    onToggleReminderEnabled = { actions.toggleReminderEnabled(it) },
                                    onDeleteReminder = { actions.deleteCareReminder(it) },
                                    isMutating = isMutating
                                )
                                2 -> PatientRoutinesScreen(
                                    data = data,
                                    onAddRoutineReminder = { title, category, timeLabel ->
                                        val pat = data.activePatient
                                        if (pat != null) {
                                            actions.createCareReminder(
                                                institutionId = pat.institutionId,
                                                patientId = pat.id,
                                                patientName = pat.fullName,
                                                title = title,
                                                category = category,
                                                timeLabel = timeLabel
                                            )
                                        }
                                    },
                                    onBookCheckupClick = { reason ->
                                        bookingInitialReason = reason
                                        showBookAppointmentDialog = true
                                    },
                                    isMutating = isMutating
                                )
                                3 -> PatientVisitsAndRecordsScreen(
                                    data = data,
                                    selectedSubTab = visitsSubTab,
                                    onSelectSubTab = { visitsSubTab = it },
                                    onOpenBookAppointment = {
                                        bookingInitialReason = ""
                                        showBookAppointmentDialog = true
                                    },
                                    onConfirmAppointment = { appt ->
                                        actions.updateAppointmentStatus(
                                            appointment = appt,
                                            newStatus = AppointmentStatus.CONFIRMED,
                                            patientConfirmed = true,
                                            actorName = data.activePatient?.fullName ?: "Patient",
                                            actorRole = "PATIENT"
                                        )
                                    },
                                    isMutating = isMutating
                                )
                                else -> PatientMessagesScreen(
                                    data = data,
                                    onSendMessage = { body ->
                                        val pat = data.activePatient
                                        if (pat != null) {
                                            actions.sendCareMessage(
                                                institutionId = pat.institutionId,
                                                patientId = pat.id,
                                                patientName = pat.fullName,
                                                fromPatient = true,
                                                senderName = pat.fullName,
                                                senderRole = "PATIENT",
                                                body = body
                                            )
                                        }
                                    },
                                    isMutating = isMutating
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBookAppointmentDialog) {
        val pat = data.activePatient
        if (pat != null) {
            BookAppointmentDialog(
                initialReason = bookingInitialReason,
                defaultClinician = data.encounters.firstOrNull { it.patientId == pat.id }?.clinicianName ?: "Dr. Wanjiku Mwangi",
                clinicName = activeInstitution.name,
                isMutating = isMutating,
                onDismiss = { showBookAppointmentDialog = false },
                onConfirmBook = { clinician, reason, epochMs ->
                    actions.scheduleAppointment(
                        institutionId = activeInstitution.id,
                        patient = pat,
                        clinicianName = clinician,
                        reason = reason,
                        scheduledAtEpochMs = epochMs,
                        actorName = pat.fullName,
                        actorRole = "PATIENT",
                        bookedBy = BookedBy.PATIENT
                    )
                    showBookAppointmentDialog = false
                    patientTab = 3
                    visitsSubTab = 0
                }
            )
        }
    }

    if (showPatientProfileDialog) {
        PatientProfileDialog(
            data = data,
            canSwitchToStaff = canSwitchToStaff,
            isDemoMode = isDemoMode,
            onDismiss = { showPatientProfileDialog = false },
            onSwitchToStaff = { actions.switchSurface(AppSurface.INSTITUTION) },
            onSignOutOrExitDemo = onSignOutOrExitDemo
        )
    }
}
