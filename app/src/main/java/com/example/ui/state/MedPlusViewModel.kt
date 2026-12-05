package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AccountType
import com.example.data.model.AdherenceStatus
import com.example.data.model.AppSurface
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.AuditLogEntry
import com.example.data.model.BookedBy
import com.example.data.model.CareMessage
import com.example.data.model.CareReminder
import com.example.data.model.Encounter
import com.example.data.model.FacilityTier
import com.example.data.model.FollowUpStatus
import com.example.data.model.FollowUpTask
import com.example.data.model.Institution
import com.example.data.model.MedicationLog
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReminderCategory
import com.example.data.model.RenewalStatus
import com.example.data.model.StaffRole
import com.example.data.model.UserAccount
import com.example.data.model.VisitType
import com.example.data.repository.MedPlusRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class MedPlusWorkspaceData(
    val userAccount: UserAccount? = null,
    val institutions: List<Institution> = emptyList(),
    val patients: List<PatientRecord> = emptyList(),
    val encounters: List<Encounter> = emptyList(),
    val prescriptions: List<Prescription> = emptyList(),
    val followUps: List<FollowUpTask> = emptyList(),
    val medicationLogs: List<MedicationLog> = emptyList(),
    val careMessages: List<CareMessage> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
    val careReminders: List<CareReminder> = emptyList(),
    val auditLogs: List<AuditLogEntry> = emptyList()
) {
    val activeInstitution: Institution?
        get() = institutions.firstOrNull { it.id == userAccount?.activeInstitutionId }
            ?: institutions.firstOrNull()

    val activePatient: PatientRecord?
        get() = patients.firstOrNull { it.id == userAccount?.activePatientId }
            ?: patients.firstOrNull()

    val activeRole: StaffRole
        get() = StaffRole.fromRaw(userAccount?.activeRole)

    val activeSurface: AppSurface
        get() = AppSurface.fromRaw(userAccount?.activeSurface)

    val accountType: AccountType?
        get() = AccountType.fromRaw(userAccount?.accountType)
}

private data class CoreRecordsBundle(
    val userAccount: UserAccount?,
    val institutions: List<Institution>,
    val patients: List<PatientRecord>,
    val encounters: List<Encounter>,
    val prescriptions: List<Prescription>
)

private data class CoordinationRecordsBundle(
    val followUps: List<FollowUpTask>,
    val medicationLogs: List<MedicationLog>,
    val careMessages: List<CareMessage>,
    val appointments: List<Appointment>,
    val careReminders: List<CareReminder>
)

class MedPlusViewModel(
    private val repository: MedPlusRepository,
    private val currentUserId: String,
    private val currentUserName: String,
    private val currentUserEmail: String
) : ViewModel(), MedPlusWorkspaceActions {

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserAccount(
                displayName = currentUserName,
                email = currentUserEmail
            ).onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: "Failed to initialize account"
            }
        }
    }

    private val coreBundleFlow: Flow<CoreRecordsBundle> = combine(
        repository.observeUserAccount(currentUserId),
        repository.observeInstitutions(currentUserId),
        repository.observePatients(currentUserId),
        repository.observeEncounters(currentUserId),
        repository.observePrescriptions(currentUserId)
    ) { account, institutions, patients, encounters, prescriptions ->
        CoreRecordsBundle(
            userAccount = account,
            institutions = institutions,
            patients = patients,
            encounters = encounters,
            prescriptions = prescriptions
        )
    }

    private val coordinationBundleFlow: Flow<CoordinationRecordsBundle> = combine(
        repository.observeFollowUps(currentUserId),
        repository.observeMedicationLogs(currentUserId),
        repository.observeCareMessages(currentUserId),
        repository.observeAppointments(currentUserId),
        repository.observeCareReminders(currentUserId)
    ) { followUps, medicationLogs, careMessages, appointments, careReminders ->
        CoordinationRecordsBundle(
            followUps = followUps,
            medicationLogs = medicationLogs,
            careMessages = careMessages,
            appointments = appointments,
            careReminders = careReminders
        )
    }

    val workspaceState: StateFlow<UiState<MedPlusWorkspaceData>> = combine(
        coreBundleFlow,
        coordinationBundleFlow,
        repository.observeAuditLogs(currentUserId)
    ) { core, coord, auditLogs ->
        MedPlusWorkspaceData(
            userAccount = core.userAccount,
            institutions = core.institutions,
            patients = core.patients,
            encounters = core.encounters,
            prescriptions = core.prescriptions,
            followUps = coord.followUps,
            medicationLogs = coord.medicationLogs,
            careMessages = coord.careMessages,
            appointments = coord.appointments,
            careReminders = coord.careReminders,
            auditLogs = auditLogs
        )
    }
        .map<MedPlusWorkspaceData, UiState<MedPlusWorkspaceData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing Med+ workspace", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Unable to sync Med+ workspace."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    override fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun runMutation(successMessage: String, block: suspend () -> Result<*>) {
        viewModelScope.launch {
            _isMutating.value = true
            val result = block()
            _isMutating.value = false
            result.onSuccess {
                if (successMessage.isNotBlank()) {
                    _feedbackMessage.value = successMessage
                }
            }.onFailure { error ->
                _feedbackMessage.value = error.localizedMessage ?: "Action could not be completed."
            }
        }
    }

    override fun switchSurface(surface: AppSurface) {
        runMutation("Switched to ${surface.label}") {
            repository.updateUserPreferences(activeSurface = surface)
        }
    }

    override fun switchStaffRole(role: StaffRole) {
        runMutation("Active role: ${role.label}") {
            repository.updateUserPreferences(activeRole = role)
        }
    }

    override fun selectActivePatient(patientId: String) {
        runMutation("") {
            repository.updateUserPreferences(activePatientId = patientId)
        }
    }

    override fun setAccountType(accountType: AccountType) {
        val targetSurface = if (accountType == AccountType.INDIVIDUAL) AppSurface.PATIENT else AppSurface.INSTITUTION
        runMutation("") {
            repository.updateUserPreferences(accountType = accountType, activeSurface = targetSurface)
        }
    }

    override fun saveInstitution(
        existingId: String?,
        name: String,
        county: String,
        tier: FacilityTier,
        bedCount: Long,
        registrationCode: String,
        phoneSupport: String?,
        actorName: String,
        actorRole: StaffRole
    ) {
        val msg = if (existingId.isNullOrBlank()) "Institution workspace ready" else "Institution updated"
        runMutation(msg) {
            repository.createOrUpdateInstitution(
                existingId = existingId,
                name = name,
                county = county,
                facilityTier = tier,
                bedCount = bedCount,
                registrationCode = registrationCode,
                phoneSupport = phoneSupport,
                actorName = actorName,
                actorRole = actorRole
            )
        }
    }

    override fun setupIndividualWorkspace(
        fullName: String,
        phone: String,
        yearOfBirth: Long,
        sex: String,
        chronicConditions: List<String>,
        linkedClinicName: String,
        county: String,
        initialMedicationName: String?,
        initialDosage: String?,
        initialFrequency: String?,
        initialDurationDays: Long,
        initialPrescriber: String?
    ) {
        runMutation("Your personal Med+ care space is ready") {
            repository.setupIndividualWorkspace(
                fullName = fullName,
                phone = phone,
                yearOfBirth = yearOfBirth,
                sex = sex,
                chronicConditions = chronicConditions,
                linkedClinicName = linkedClinicName,
                county = county,
                initialMedicationName = initialMedicationName,
                initialDosage = initialDosage,
                initialFrequency = initialFrequency,
                initialDurationDays = initialDurationDays,
                initialPrescriber = initialPrescriber
            )
        }
    }

    override fun registerPatient(
        institutionId: String,
        fullName: String,
        clinicFileNumber: String,
        phone: String,
        yearOfBirth: Long,
        sex: String,
        chronicConditions: List<String>,
        consentToCoordinate: Boolean,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Patient $fullName registered") {
            repository.registerPatient(
                institutionId = institutionId,
                fullName = fullName,
                clinicFileNumber = clinicFileNumber,
                phone = phone,
                yearOfBirth = yearOfBirth,
                sex = sex,
                chronicConditions = chronicConditions,
                consentToCoordinate = consentToCoordinate,
                actorName = actorName,
                actorRole = actorRole
            )
        }
    }

    override fun createEncounter(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        clinicianRole: StaffRole,
        visitType: VisitType,
        chiefComplaint: String,
        clinicianNote: String,
        patientSummary: String,
        signImmediately: Boolean
    ) {
        val msg = if (signImmediately) "Encounter created & signed (internal)" else "Draft encounter saved"
        runMutation(msg) {
            repository.createEncounter(
                institutionId = institutionId,
                patient = patient,
                clinicianName = clinicianName,
                clinicianRole = clinicianRole,
                visitType = visitType,
                chiefComplaint = chiefComplaint,
                clinicianNote = clinicianNote,
                patientSummary = patientSummary,
                signImmediately = signImmediately
            )
        }
    }

    override fun signEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Note signed — ready for release review") {
            repository.signEncounter(encounter, patientSummary, actorName, actorRole)
        }
    }

    override fun releaseEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Released encounter summary to Patient App") {
            repository.releaseEncounterToPatient(encounter, patientSummary, actorName, actorRole)
        }
    }

    override fun issuePrescription(
        encounter: Encounter,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String,
        actorRole: StaffRole
    ) {
        runMutation("Prescription recorded (internal until released)") {
            repository.issuePrescription(
                encounter = encounter,
                medicationName = medicationName,
                dosage = dosage,
                frequency = frequency,
                durationDays = durationDays,
                instructions = instructions,
                prescribedBy = prescribedBy,
                actorRole = actorRole
            )
        }
    }

    override fun addPatientEnteredPrescription(
        institutionId: String,
        patient: PatientRecord,
        existingEncounterId: String?,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String
    ) {
        runMutation("Added $medicationName to your medication program") {
            repository.addPatientEnteredPrescription(
                institutionId = institutionId,
                patient = patient,
                existingEncounterId = existingEncounterId,
                medicationName = medicationName,
                dosage = dosage,
                frequency = frequency,
                durationDays = durationDays,
                instructions = instructions,
                prescribedBy = prescribedBy
            )
        }
    }

    override fun releasePrescription(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Released ${prescription.medicationName} to Patient App") {
            repository.releasePrescriptionToPatient(prescription, actorName, actorRole)
        }
    }

    override fun requestPrescriptionRenewal(
        prescription: Prescription,
        patientName: String
    ) {
        runMutation("Renewal alert sent to clinic Care Inbox") {
            repository.updatePrescriptionRenewal(
                prescription = prescription,
                newStatus = RenewalStatus.REQUESTED,
                actorName = patientName,
                actorRole = "PATIENT",
                notifyClinicInbox = true
            )
        }
    }

    override fun approvePrescriptionRenewal(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Marked ${prescription.medicationName} renewal approved") {
            repository.updatePrescriptionRenewal(
                prescription = prescription,
                newStatus = RenewalStatus.APPROVED,
                actorName = actorName,
                actorRole = actorRole.name,
                notifyClinicInbox = false
            )
        }
    }

    override fun createFollowUp(
        institutionId: String,
        patientId: String,
        patientName: String,
        encounterId: String?,
        title: String,
        instructions: String,
        assignedRole: StaffRole,
        dueDateEpochMs: Long,
        releaseToPatient: Boolean,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Follow-up task queued for ${assignedRole.label}") {
            repository.createFollowUpTask(
                institutionId = institutionId,
                patientId = patientId,
                patientName = patientName,
                encounterId = encounterId,
                title = title,
                instructions = instructions,
                assignedRole = assignedRole,
                dueDateEpochMs = dueDateEpochMs,
                releaseToPatient = releaseToPatient,
                actorName = actorName,
                actorRole = actorRole
            )
        }
    }

    override fun updateFollowUpStatus(
        task: FollowUpTask,
        newStatus: FollowUpStatus,
        completionNote: String?,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Follow-up marked ${newStatus.label}") {
            repository.updateFollowUpStatus(task, newStatus, completionNote, actorName, actorRole)
        }
    }

    override fun releaseFollowUp(task: FollowUpTask, actorName: String, actorRole: StaffRole) {
        runMutation("Follow-up instruction released to Patient App") {
            repository.releaseFollowUpToPatient(task, actorName, actorRole)
        }
    }

    override fun logPatientMedication(
        prescription: Prescription,
        patientName: String,
        adherenceStatus: AdherenceStatus,
        patientNote: String
    ) {
        runMutation("Logged ${prescription.medicationName} (${adherenceStatus.label})") {
            repository.logPatientMedication(prescription, patientName, adherenceStatus, patientNote)
        }
    }

    override fun reviewMedicationLog(
        log: MedicationLog,
        reviewNote: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Medication log marked reviewed") {
            repository.reviewMedicationLog(log, reviewNote, actorName, actorRole)
        }
    }

    override fun sendCareMessage(
        institutionId: String,
        patientId: String,
        patientName: String,
        fromPatient: Boolean,
        senderName: String,
        senderRole: String,
        body: String,
        replyToPatientMessageId: String?
    ) {
        val msg = if (fromPatient) "Message sent to clinic Care Inbox" else "Authorised reply sent to patient"
        runMutation(msg) {
            repository.sendCareMessage(
                institutionId = institutionId,
                patientId = patientId,
                patientName = patientName,
                fromPatient = fromPatient,
                senderName = senderName,
                senderRole = senderRole,
                body = body,
                replyToPatientMessageId = replyToPatientMessageId
            )
        }
    }

    override fun markMessageResolved(
        message: CareMessage,
        actorName: String,
        actorRole: StaffRole
    ) {
        runMutation("Message thread resolved") {
            repository.markMessageResolved(message, actorName, actorRole)
        }
    }

    override fun scheduleAppointment(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        reason: String,
        scheduledAtEpochMs: Long,
        actorName: String,
        actorRole: String,
        bookedBy: BookedBy
    ) {
        val msg = if (bookedBy == BookedBy.PATIENT) "Appointment booked with clinic" else "Appointment scheduled"
        runMutation(msg) {
            repository.scheduleAppointment(
                institutionId = institutionId,
                patient = patient,
                clinicianName = clinicianName,
                reason = reason,
                scheduledAtEpochMs = scheduledAtEpochMs,
                actorName = actorName,
                actorRole = actorRole,
                bookedBy = bookedBy
            )
        }
    }

    override fun updateAppointmentStatus(
        appointment: Appointment,
        newStatus: AppointmentStatus,
        patientConfirmed: Boolean,
        actorName: String,
        actorRole: String
    ) {
        runMutation("Appointment ${newStatus.label.lowercase()}") {
            repository.updateAppointmentStatus(
                appointment = appointment,
                newStatus = newStatus,
                patientConfirmed = patientConfirmed,
                actorName = actorName,
                actorRole = actorRole
            )
        }
    }

    override fun createCareReminder(
        institutionId: String,
        patientId: String,
        patientName: String,
        title: String,
        category: ReminderCategory,
        timeLabel: String
    ) {
        runMutation("Reminder added: $title") {
            repository.createCareReminder(
                institutionId = institutionId,
                patientId = patientId,
                patientName = patientName,
                title = title,
                category = category,
                timeLabel = timeLabel
            )
        }
    }

    override fun toggleReminderCompletedToday(reminder: CareReminder) {
        runMutation("") {
            repository.updateCareReminder(
                reminder = reminder,
                enabledFlag = reminder.enabledFlag,
                completedToday = !reminder.completedToday
            )
        }
    }

    override fun toggleReminderEnabled(reminder: CareReminder) {
        val next = !reminder.enabledFlag
        runMutation(if (next) "Reminder enabled" else "Reminder paused") {
            repository.updateCareReminder(
                reminder = reminder,
                enabledFlag = next,
                completedToday = reminder.completedToday
            )
        }
    }

    override fun deleteCareReminder(reminder: CareReminder) {
        runMutation("Reminder removed") {
            repository.deleteCareReminder(reminder)
        }
    }

    private companion object {
        const val TAG = "MedPlusVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

