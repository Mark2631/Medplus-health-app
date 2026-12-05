package com.example.data.demo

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
import com.example.data.model.EncounterStatus
import com.example.data.model.FacilityTier
import com.example.data.model.FollowUpStatus
import com.example.data.model.FollowUpTask
import com.example.data.model.InboxState
import com.example.data.model.Institution
import com.example.data.model.MedReviewState
import com.example.data.model.MedicationLog
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
import com.example.data.model.ReminderCategory
import com.example.data.model.RenewalStatus
import com.example.data.model.StaffRole
import com.example.data.model.UserAccount
import com.example.data.model.VisitType
import com.example.ui.state.MedPlusWorkspaceActions
import com.example.ui.state.MedPlusWorkspaceData
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Date
import java.util.concurrent.atomic.AtomicInteger

class MedPlusDemoStore(
    initialSurface: AppSurface = AppSurface.PATIENT
) : MedPlusWorkspaceActions {

    private val idCounter = AtomicInteger(100)
    private fun nextId(prefix: String): String = "${prefix}_demo_${idCounter.incrementAndGet()}"

    private fun daysAgoTimestamp(daysAgo: Int, hourOffset: Int = 8): Timestamp {
        val millis = System.currentTimeMillis() - daysAgo * 86_400_000L - hourOffset * 3_600_000L
        return Timestamp(Date(millis))
    }

    private val _data = MutableStateFlow(seedDemoWorkspace(initialSurface))
    val data: StateFlow<MedPlusWorkspaceData> = _data.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    fun reset(surface: AppSurface = AppSurface.PATIENT) {
        _data.value = seedDemoWorkspace(surface)
    }

    override fun clearFeedback() {
        _feedbackMessage.value = null
    }

    private fun appendAudit(
        current: MedPlusWorkspaceData,
        patientId: String?,
        actorName: String,
        actorRole: String,
        actionType: String,
        entityType: String,
        entityId: String,
        summary: String
    ): List<AuditLogEntry> {
        val entry = AuditLogEntry(
            id = nextId("aud"),
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = current.activeInstitution?.id ?: DEMO_INST_ID,
            patientId = patientId,
            actorName = actorName,
            actorRole = actorRole,
            actionType = actionType,
            entityType = entityType,
            entityId = entityId,
            summary = summary,
            createdAt = Timestamp.now()
        )
        return listOf(entry) + current.auditLogs
    }

    override fun switchSurface(surface: AppSurface) {
        _data.update { current ->
            current.copy(
                userAccount = current.userAccount?.copy(
                    activeSurface = surface.name,
                    updatedAt = Timestamp.now()
                )
            )
        }
        _feedbackMessage.value = "Demo switched to ${surface.label}"
    }

    override fun switchStaffRole(role: StaffRole) {
        _data.update { current ->
            current.copy(
                userAccount = current.userAccount?.copy(
                    activeRole = role.name,
                    updatedAt = Timestamp.now()
                )
            )
        }
        _feedbackMessage.value = "Demo staff role: ${role.label}"
    }

    override fun selectActivePatient(patientId: String) {
        _data.update { current ->
            current.copy(
                userAccount = current.userAccount?.copy(
                    activePatientId = patientId,
                    updatedAt = Timestamp.now()
                )
            )
        }
    }

    override fun setAccountType(accountType: AccountType) {
        val surface = if (accountType == AccountType.INDIVIDUAL) AppSurface.PATIENT else AppSurface.INSTITUTION
        _data.update { current ->
            current.copy(
                userAccount = current.userAccount?.copy(
                    accountType = accountType.name,
                    activeSurface = surface.name,
                    updatedAt = Timestamp.now()
                )
            )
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
        _data.update { current ->
            val updated = Institution(
                id = existingId ?: DEMO_INST_ID,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                name = name.trim(),
                county = county.trim(),
                facilityTier = tier.name,
                bedCount = bedCount,
                registrationCode = registrationCode.trim(),
                phoneSupport = phoneSupport,
                createdAt = current.activeInstitution?.createdAt ?: Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                institutions = listOf(updated),
                auditLogs = appendAudit(
                    current, null, actorName, actorRole.name,
                    "INSTITUTION_UPDATED", "INSTITUTION", updated.id,
                    "Demo updated institution workspace: ${updated.name}"
                )
            )
        }
        _feedbackMessage.value = "Demo institution saved"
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
        // Not triggered inside demo, no-op safe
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
        _data.update { current ->
            val patId = nextId("pat")
            val newPatient = PatientRecord(
                id = patId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                clinicFileNumber = clinicFileNumber.trim(),
                fullName = fullName.trim(),
                phone = phone.trim(),
                yearOfBirth = yearOfBirth,
                sex = sex,
                chronicConditions = chronicConditions,
                consentToCoordinate = consentToCoordinate,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                patients = listOf(newPatient) + current.patients,
                userAccount = current.userAccount?.copy(activePatientId = patId),
                auditLogs = appendAudit(
                    current, patId, actorName, actorRole.name,
                    "PATIENT_REGISTERED", "PATIENT", patId,
                    "Registered patient ${newPatient.fullName} (${newPatient.clinicFileNumber})"
                )
            )
        }
        _feedbackMessage.value = "Demo patient registered"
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
        _data.update { current ->
            val encId = nextId("enc")
            val enc = Encounter(
                id = encId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patient.id,
                patientName = patient.fullName,
                clinicianName = clinicianName,
                clinicianRole = if (clinicianRole == StaffRole.NURSE) "NURSE" else "CLINICIAN",
                visitType = visitType.name,
                chiefComplaint = chiefComplaint.trim(),
                clinicianNote = clinicianNote.trim(),
                patientSummary = patientSummary.trim(),
                status = if (signImmediately) EncounterStatus.SIGNED.name else EncounterStatus.DRAFT.name,
                releaseState = ReleaseState.INTERNAL_ONLY.name,
                signedAt = if (signImmediately) Timestamp.now() else null,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                encounters = listOf(enc) + current.encounters,
                auditLogs = appendAudit(
                    current, patient.id, clinicianName, clinicianRole.name,
                    if (signImmediately) "ENCOUNTER_SIGNED" else "ENCOUNTER_CREATED",
                    "ENCOUNTER", encId,
                    "Created encounter for ${patient.fullName}: ${enc.chiefComplaint}"
                )
            )
        }
        _feedbackMessage.value = if (signImmediately) "Encounter signed (internal)" else "Draft encounter saved"
    }

    override fun signEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                encounters = current.encounters.map {
                    if (it.id == encounter.id) {
                        it.copy(
                            status = EncounterStatus.SIGNED.name,
                            patientSummary = patientSummary.trim(),
                            signedAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, encounter.patientId, actorName, actorRole.name,
                    "NOTE_SIGNED", "ENCOUNTER", encounter.id,
                    "Signed encounter note for ${encounter.patientName}"
                )
            )
        }
        _feedbackMessage.value = "Encounter signed"
    }

    override fun releaseEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                encounters = current.encounters.map {
                    if (it.id == encounter.id) {
                        it.copy(
                            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
                            patientSummary = patientSummary.trim(),
                            releasedByName = actorName,
                            releasedAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, encounter.patientId, actorName, actorRole.name,
                    "ITEM_RELEASED", "ENCOUNTER", encounter.id,
                    "Released encounter summary for ${encounter.patientName} to Patient App"
                )
            )
        }
        _feedbackMessage.value = "Released summary to Patient App"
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
        _data.update { current ->
            val rxId = nextId("rx")
            val rx = Prescription(
                id = rxId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = encounter.institutionId,
                patientId = encounter.patientId,
                encounterId = encounter.id,
                medicationName = medicationName.trim(),
                dosage = dosage.trim(),
                frequency = frequency.trim(),
                durationDays = durationDays,
                instructions = instructions.trim(),
                prescribedBy = prescribedBy,
                releaseState = ReleaseState.INTERNAL_ONLY.name,
                activeFlag = true,
                renewalStatus = RenewalStatus.NONE.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                prescriptions = listOf(rx) + current.prescriptions,
                auditLogs = appendAudit(
                    current, encounter.patientId, prescribedBy, actorRole.name,
                    "PRESCRIPTION_ISSUED", "PRESCRIPTION", rxId,
                    "Recorded prescription: ${rx.medicationName} ${rx.dosage}"
                )
            )
        }
        _feedbackMessage.value = "Prescription recorded (internal)"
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
        _data.update { current ->
            val rxId = nextId("rx")
            val rx = Prescription(
                id = rxId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patient.id,
                encounterId = existingEncounterId ?: current.encounters.firstOrNull()?.id.orEmpty(),
                medicationName = medicationName.trim(),
                dosage = dosage.trim(),
                frequency = frequency.trim(),
                durationDays = durationDays,
                instructions = instructions.trim(),
                prescribedBy = prescribedBy.ifBlank { "My Clinician" },
                releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
                releasedByName = patient.fullName,
                releasedAt = Timestamp.now(),
                activeFlag = true,
                renewalStatus = RenewalStatus.NONE.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                prescriptions = listOf(rx) + current.prescriptions,
                auditLogs = appendAudit(
                    current, patient.id, patient.fullName, "PATIENT",
                    "PRESCRIPTION_TRACKED", "PRESCRIPTION", rxId,
                    "Added clinician prescription to tracking: ${rx.medicationName}"
                )
            )
        }
        _feedbackMessage.value = "Added $medicationName to your program"
    }

    override fun releasePrescription(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                prescriptions = current.prescriptions.map {
                    if (it.id == prescription.id) {
                        it.copy(
                            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
                            releasedByName = actorName,
                            releasedAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, prescription.patientId, actorName, actorRole.name,
                    "ITEM_RELEASED", "PRESCRIPTION", prescription.id,
                    "Released ${prescription.medicationName} to Patient App"
                )
            )
        }
        _feedbackMessage.value = "Released ${prescription.medicationName} to Patient App"
    }

    override fun requestPrescriptionRenewal(
        prescription: Prescription,
        patientName: String
    ) {
        _data.update { current ->
            val msgId = nextId("msg")
            val renewalMsg = CareMessage(
                id = msgId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = prescription.institutionId,
                patientId = prescription.patientId,
                patientName = patientName,
                senderType = "PATIENT",
                senderName = patientName,
                senderRole = "PATIENT",
                body = "Medication renewal request: ${prescription.medicationName} ${prescription.dosage} (${prescription.frequency}). Please confirm refill instructions or review visit.",
                inboxState = InboxState.NEEDS_RESPONSE.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                prescriptions = current.prescriptions.map {
                    if (it.id == prescription.id) it.copy(renewalStatus = RenewalStatus.REQUESTED.name, updatedAt = Timestamp.now()) else it
                },
                careMessages = listOf(renewalMsg) + current.careMessages,
                auditLogs = appendAudit(
                    current, prescription.patientId, patientName, "PATIENT",
                    "RENEWAL_REQUESTED", "PRESCRIPTION", prescription.id,
                    "Requested medication renewal for ${prescription.medicationName}"
                )
            )
        }
        _feedbackMessage.value = "Renewal request sent to Care Inbox"
    }

    override fun approvePrescriptionRenewal(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                prescriptions = current.prescriptions.map {
                    if (it.id == prescription.id) it.copy(renewalStatus = RenewalStatus.APPROVED.name, updatedAt = Timestamp.now()) else it
                },
                auditLogs = appendAudit(
                    current, prescription.patientId, actorName, actorRole.name,
                    "RENEWAL_UPDATED", "PRESCRIPTION", prescription.id,
                    "Approved renewal for ${prescription.medicationName}"
                )
            )
        }
        _feedbackMessage.value = "Renewal approved for ${prescription.medicationName}"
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
        _data.update { current ->
            val fuId = nextId("fu")
            val task = FollowUpTask(
                id = fuId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patientId,
                patientName = patientName,
                encounterId = encounterId,
                title = title.trim(),
                instructions = instructions.trim(),
                assignedRole = assignedRole.name,
                dueDateEpochMs = dueDateEpochMs,
                status = FollowUpStatus.OPEN.name,
                releaseState = if (releaseToPatient) ReleaseState.RELEASED_TO_PATIENT.name else ReleaseState.INTERNAL_ONLY.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                followUps = listOf(task) + current.followUps,
                auditLogs = appendAudit(
                    current, patientId, actorName, actorRole.name,
                    "FOLLOWUP_CREATED", "FOLLOW_UP", fuId,
                    "Created follow-up '${task.title}'"
                )
            )
        }
        _feedbackMessage.value = "Follow-up task added"
    }

    override fun updateFollowUpStatus(
        task: FollowUpTask,
        newStatus: FollowUpStatus,
        completionNote: String?,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                followUps = current.followUps.map {
                    if (it.id == task.id) {
                        it.copy(
                            status = newStatus.name,
                            completionNote = if (newStatus == FollowUpStatus.COMPLETED) completionNote else it.completionNote,
                            completedByName = if (newStatus == FollowUpStatus.COMPLETED) actorName else it.completedByName,
                            completedAt = if (newStatus == FollowUpStatus.COMPLETED) Timestamp.now() else it.completedAt,
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, task.patientId, actorName, actorRole.name,
                    if (newStatus == FollowUpStatus.COMPLETED) "FOLLOWUP_COMPLETED" else "FOLLOWUP_UPDATED",
                    "FOLLOW_UP", task.id,
                    "Updated follow-up '${task.title}' to ${newStatus.label}"
                )
            )
        }
        _feedbackMessage.value = "Follow-up marked ${newStatus.label}"
    }

    override fun releaseFollowUp(task: FollowUpTask, actorName: String, actorRole: StaffRole) {
        _data.update { current ->
            current.copy(
                followUps = current.followUps.map {
                    if (it.id == task.id) it.copy(releaseState = ReleaseState.RELEASED_TO_PATIENT.name, updatedAt = Timestamp.now()) else it
                },
                auditLogs = appendAudit(
                    current, task.patientId, actorName, actorRole.name,
                    "ITEM_RELEASED", "FOLLOW_UP", task.id,
                    "Released follow-up '${task.title}' to Patient App"
                )
            )
        }
        _feedbackMessage.value = "Follow-up released to patient"
    }

    override fun logPatientMedication(
        prescription: Prescription,
        patientName: String,
        adherenceStatus: AdherenceStatus,
        patientNote: String
    ) {
        _data.update { current ->
            val logId = nextId("log")
            val newLog = MedicationLog(
                id = logId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = prescription.institutionId,
                patientId = prescription.patientId,
                patientName = patientName,
                prescriptionId = prescription.id,
                medicationName = prescription.medicationName,
                adherenceStatus = adherenceStatus.name,
                patientNote = patientNote.trim(),
                reportedSource = "PATIENT_REPORTED",
                reviewState = MedReviewState.PENDING_REVIEW.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                medicationLogs = listOf(newLog) + current.medicationLogs,
                auditLogs = appendAudit(
                    current, prescription.patientId, patientName, "PATIENT",
                    "MEDICATION_LOGGED", "MEDICATION_LOG", logId,
                    "Patient logged ${prescription.medicationName} as ${adherenceStatus.label}"
                )
            )
        }
        _feedbackMessage.value = if (adherenceStatus == AdherenceStatus.TAKEN) {
            "Dose logged — No-Skip streak updated!"
        } else {
            "Logged ${prescription.medicationName} (${adherenceStatus.label})"
        }
    }

    override fun reviewMedicationLog(
        log: MedicationLog,
        reviewNote: String,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                medicationLogs = current.medicationLogs.map {
                    if (it.id == log.id) {
                        it.copy(
                            reviewState = MedReviewState.REVIEWED.name,
                            reviewedByName = actorName,
                            reviewNote = reviewNote,
                            reviewedAt = Timestamp.now(),
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, log.patientId, actorName, actorRole.name,
                    "MEDICATION_REVIEWED", "MEDICATION_LOG", log.id,
                    "Reviewed patient-reported ${log.medicationName}"
                )
            )
        }
        _feedbackMessage.value = "Medication log reviewed"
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
        _data.update { current ->
            val msgId = nextId("msg")
            val newMsg = CareMessage(
                id = msgId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patientId,
                patientName = patientName,
                senderType = if (fromPatient) "PATIENT" else "STAFF",
                senderName = senderName,
                senderRole = if (fromPatient) "PATIENT" else senderRole,
                body = body.trim(),
                inboxState = if (fromPatient) InboxState.NEEDS_RESPONSE.name else InboxState.RESPONDED.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            val updatedMessages = current.careMessages.map {
                if (!fromPatient && it.id == replyToPatientMessageId) {
                    it.copy(inboxState = InboxState.RESPONDED.name, updatedAt = Timestamp.now())
                } else it
            }
            current.copy(
                careMessages = listOf(newMsg) + updatedMessages,
                auditLogs = appendAudit(
                    current, patientId, senderName, if (fromPatient) "PATIENT" else senderRole,
                    if (fromPatient) "MESSAGE_SENT" else "STAFF_REPLIED",
                    "CARE_MESSAGE", msgId,
                    if (fromPatient) "$patientName sent message to clinic Care Inbox" else "Staff replied to $patientName"
                )
            )
        }
        _feedbackMessage.value = if (fromPatient) "Sent to Care Team Inbox" else "Reply sent to patient"
    }

    override fun markMessageResolved(
        message: CareMessage,
        actorName: String,
        actorRole: StaffRole
    ) {
        _data.update { current ->
            current.copy(
                careMessages = current.careMessages.map {
                    if (it.id == message.id) it.copy(inboxState = InboxState.RESOLVED.name, updatedAt = Timestamp.now()) else it
                },
                auditLogs = appendAudit(
                    current, message.patientId, actorName, actorRole.name,
                    "MESSAGE_RESOLVED", "CARE_MESSAGE", message.id,
                    "Resolved message thread for ${message.patientName}"
                )
            )
        }
        _feedbackMessage.value = "Thread resolved"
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
        _data.update { current ->
            val apptId = nextId("appt")
            val newAppt = Appointment(
                id = apptId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patient.id,
                patientName = patient.fullName,
                clinicianName = clinicianName,
                reason = reason.trim(),
                scheduledAtEpochMs = scheduledAtEpochMs,
                status = AppointmentStatus.SCHEDULED.name,
                patientConfirmed = (bookedBy == BookedBy.PATIENT),
                bookedBy = bookedBy.name,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                appointments = (current.appointments + newAppt).sortedBy { it.scheduledAtEpochMs },
                auditLogs = appendAudit(
                    current, patient.id, actorName, actorRole,
                    "APPOINTMENT_SCHEDULED", "APPOINTMENT", apptId,
                    "${if (bookedBy == BookedBy.PATIENT) "Patient booked" else "Staff scheduled"} appointment: $reason"
                )
            )
        }
        _feedbackMessage.value = if (bookedBy == BookedBy.PATIENT) "Appointment booked" else "Appointment scheduled"
    }

    override fun updateAppointmentStatus(
        appointment: Appointment,
        newStatus: AppointmentStatus,
        patientConfirmed: Boolean,
        actorName: String,
        actorRole: String
    ) {
        _data.update { current ->
            current.copy(
                appointments = current.appointments.map {
                    if (it.id == appointment.id) {
                        it.copy(
                            status = newStatus.name,
                            patientConfirmed = patientConfirmed,
                            updatedAt = Timestamp.now()
                        )
                    } else it
                },
                auditLogs = appendAudit(
                    current, appointment.patientId, actorName, actorRole,
                    "APPOINTMENT_UPDATED", "APPOINTMENT", appointment.id,
                    "Updated appointment to ${newStatus.label}"
                )
            )
        }
        _feedbackMessage.value = "Appointment ${newStatus.label.lowercase()}"
    }

    override fun createCareReminder(
        institutionId: String,
        patientId: String,
        patientName: String,
        title: String,
        category: ReminderCategory,
        timeLabel: String
    ) {
        _data.update { current ->
            val remId = nextId("rem")
            val newRem = CareReminder(
                id = remId,
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = institutionId,
                patientId = patientId,
                title = title.trim(),
                category = category.name,
                timeLabel = timeLabel.trim(),
                enabledFlag = true,
                completedToday = false,
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            current.copy(
                careReminders = (current.careReminders + newRem).sortedBy { it.timeLabel },
                auditLogs = appendAudit(
                    current, patientId, patientName, "PATIENT",
                    "REMINDER_CREATED", "CARE_REMINDER", remId,
                    "Added ${category.label.lowercase()} reminder: ${newRem.title}"
                )
            )
        }
        _feedbackMessage.value = "Reminder added"
    }

    override fun toggleReminderCompletedToday(reminder: CareReminder) {
        _data.update { current ->
            current.copy(
                careReminders = current.careReminders.map {
                    if (it.id == reminder.id) it.copy(completedToday = !it.completedToday, updatedAt = Timestamp.now()) else it
                }
            )
        }
    }

    override fun toggleReminderEnabled(reminder: CareReminder) {
        _data.update { current ->
            current.copy(
                careReminders = current.careReminders.map {
                    if (it.id == reminder.id) it.copy(enabledFlag = !it.enabledFlag, updatedAt = Timestamp.now()) else it
                }
            )
        }
    }

    override fun deleteCareReminder(reminder: CareReminder) {
        _data.update { current ->
            current.copy(
                careReminders = current.careReminders.filterNot { it.id == reminder.id }
            )
        }
        _feedbackMessage.value = "Reminder removed"
    }

    private fun seedDemoWorkspace(initialSurface: AppSurface): MedPlusWorkspaceData {
        val account = UserAccount(
            id = DEMO_UID,
            userId = DEMO_UID,
            displayName = "Dr. Wanjiku Mwangi",
            email = "demo@medplus.co.ke",
            activeInstitutionId = DEMO_INST_ID,
            activeRole = StaffRole.CLINICIAN.name,
            activeSurface = initialSurface.name,
            accountType = AccountType.INDIVIDUAL.name,
            activePatientId = DEMO_PAT_AMINA,
            createdAt = daysAgoTimestamp(30),
            updatedAt = Timestamp.now()
        )

        val clinic = Institution(
            id = DEMO_INST_ID,
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            name = "Nairobi West Care Clinic",
            county = "Nairobi",
            facilityTier = FacilityTier.PRIVATE_CLINIC.name,
            bedCount = 32L,
            registrationCode = "KMPDC-0412",
            phoneSupport = "+254 712 345 678",
            createdAt = daysAgoTimestamp(30),
            updatedAt = Timestamp.now()
        )

        val amina = PatientRecord(
            id = DEMO_PAT_AMINA,
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            clinicFileNumber = "MRN-1042",
            fullName = "Amina Ochieng",
            phone = "+254 722 418 902",
            yearOfBirth = 1978L,
            sex = "FEMALE",
            chronicConditions = listOf("Hypertension", "Type 2 Diabetes"),
            consentToCoordinate = true,
            createdAt = daysAgoTimestamp(30),
            updatedAt = daysAgoTimestamp(2)
        )

        val david = PatientRecord(
            id = DEMO_PAT_DAVID,
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            clinicFileNumber = "MRN-1089",
            fullName = "David Kamau",
            phone = "+254 733 502 119",
            yearOfBirth = 1986L,
            sex = "MALE",
            chronicConditions = listOf("Asthma"),
            consentToCoordinate = true,
            createdAt = daysAgoTimestamp(18),
            updatedAt = daysAgoTimestamp(3)
        )

        val enc1 = Encounter(
            id = "enc_demo_1",
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            patientId = DEMO_PAT_AMINA,
            patientName = amina.fullName,
            clinicianName = "Dr. Wanjiku Mwangi",
            clinicianRole = StaffRole.CLINICIAN.name,
            visitType = VisitType.CHRONIC_FOLLOW_UP.name,
            chiefComplaint = "Routine BP & blood glucose chronic care review",
            clinicianNote = "BP 134/84 mmHg, fasting glucose 6.4 mmol/L. Tolerating current doses well. Continue regimen and schedule 30-day clinic review.",
            patientSummary = "Keep taking your morning blood pressure tablet and evening mealtime glucose tablet consistently. Pair with a 20-minute post-meal walk and low-salt home meals.",
            status = EncounterStatus.SIGNED.name,
            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
            releasedByName = "Nurse Grace Njeri",
            signedAt = daysAgoTimestamp(27),
            releasedAt = daysAgoTimestamp(27),
            createdAt = daysAgoTimestamp(27),
            updatedAt = daysAgoTimestamp(27)
        )

        val enc2 = Encounter(
            id = "enc_demo_2",
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            patientId = DEMO_PAT_AMINA,
            patientName = amina.fullName,
            clinicianName = "Dr. Wanjiku Mwangi",
            clinicianRole = StaffRole.CLINICIAN.name,
            visitType = VisitType.MEDICATION_REVIEW.name,
            chiefComplaint = "Lab lipid check & pharmacy refill readiness",
            clinicianNote = "Pending nurse release sign-off before pushing updated lipid targets to patient.",
            patientSummary = "Lab results reviewed by clinic team; nurse sign-off pending.",
            status = EncounterStatus.SIGNED.name,
            releaseState = ReleaseState.INTERNAL_ONLY.name,
            signedAt = daysAgoTimestamp(2),
            createdAt = daysAgoTimestamp(2),
            updatedAt = daysAgoTimestamp(2)
        )

        // Amlodipine is 27 days into a 30-day supply -> 3 days remaining (triggers Renewal Alert!)
        val rx1 = Prescription(
            id = "rx_demo_1",
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            patientId = DEMO_PAT_AMINA,
            encounterId = enc1.id,
            medicationName = "Amlodipine",
            dosage = "5 mg",
            frequency = "Once daily (Morning)",
            durationDays = 30L,
            instructions = "Take after breakfast with a glass of water.",
            prescribedBy = "Dr. Wanjiku Mwangi",
            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
            releasedByName = "Nurse Grace Njeri",
            releasedAt = daysAgoTimestamp(27),
            activeFlag = true,
            renewalStatus = RenewalStatus.NONE.name,
            createdAt = daysAgoTimestamp(27),
            updatedAt = daysAgoTimestamp(27)
        )

        val rx2 = Prescription(
            id = "rx_demo_2",
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            patientId = DEMO_PAT_AMINA,
            encounterId = enc1.id,
            medicationName = "Metformin",
            dosage = "500 mg",
            frequency = "Twice daily (With meals)",
            durationDays = 45L,
            instructions = "Take with breakfast and supper to minimise stomach upset.",
            prescribedBy = "Dr. Wanjiku Mwangi",
            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
            releasedByName = "Nurse Grace Njeri",
            releasedAt = daysAgoTimestamp(15),
            activeFlag = true,
            renewalStatus = RenewalStatus.NONE.name,
            createdAt = daysAgoTimestamp(15),
            updatedAt = daysAgoTimestamp(15)
        )

        val rxDavid = Prescription(
            id = "rx_demo_3",
            ownerId = DEMO_UID,
            memberUids = listOf(DEMO_UID),
            institutionId = DEMO_INST_ID,
            patientId = DEMO_PAT_DAVID,
            encounterId = enc2.id,
            medicationName = "Salbutamol Inhaler",
            dosage = "100 mcg",
            frequency = "As needed (2 puffs)",
            durationDays = 60L,
            instructions = "Rinse mouth or use spacer as demonstrated by clinic nurse.",
            prescribedBy = "Dr. Wanjiku Mwangi",
            releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
            releasedByName = "Nurse Grace Njeri",
            releasedAt = daysAgoTimestamp(10),
            activeFlag = true,
            renewalStatus = RenewalStatus.NONE.name,
            createdAt = daysAgoTimestamp(10),
            updatedAt = daysAgoTimestamp(10)
        )

        // 6 consecutive days of TAKEN logs (days 1..6 ago) so today is ready for Day 7 streak!
        val streakLogs = (1..6).map { dayAgo ->
            MedicationLog(
                id = "log_demo_streak_$dayAgo",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                patientName = amina.fullName,
                prescriptionId = rx1.id,
                medicationName = rx1.medicationName,
                adherenceStatus = AdherenceStatus.TAKEN.name,
                patientNote = "Morning dose taken on schedule",
                reportedSource = "PATIENT_REPORTED",
                reviewState = if (dayAgo >= 2) MedReviewState.REVIEWED.name else MedReviewState.PENDING_REVIEW.name,
                reviewedByName = if (dayAgo >= 2) "Pharm. Otieno" else null,
                reviewNote = if (dayAgo >= 2) "Steady morning adherence noted." else null,
                reviewedAt = if (dayAgo >= 2) daysAgoTimestamp(dayAgo - 1) else null,
                createdAt = daysAgoTimestamp(dayAgo),
                updatedAt = daysAgoTimestamp(dayAgo)
            )
        }

        val followUps = listOf(
            FollowUpTask(
                id = "fu_demo_1",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                patientName = amina.fullName,
                encounterId = enc1.id,
                title = "30-day BP & Amlodipine refill readiness call",
                instructions = "Confirm home BP cuff log and prepare Amlodipine 5mg refill prior to visit.",
                assignedRole = StaffRole.NURSE.name,
                dueDateEpochMs = System.currentTimeMillis() + 2 * 86_400_000L,
                status = FollowUpStatus.OPEN.name,
                releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
                createdAt = daysAgoTimestamp(5),
                updatedAt = daysAgoTimestamp(5)
            ),
            FollowUpTask(
                id = "fu_demo_2",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_DAVID,
                patientName = david.fullName,
                encounterId = null,
                title = "Asthma spacer check-in",
                instructions = "Verify peak flow diary before next specialist clinic.",
                assignedRole = StaffRole.PHARMACIST.name,
                dueDateEpochMs = System.currentTimeMillis() + 5 * 86_400_000L,
                status = FollowUpStatus.IN_PROGRESS.name,
                releaseState = ReleaseState.RELEASED_TO_PATIENT.name,
                createdAt = daysAgoTimestamp(4),
                updatedAt = daysAgoTimestamp(1)
            )
        )

        val messages = listOf(
            CareMessage(
                id = "msg_demo_1",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                patientName = amina.fullName,
                senderType = "PATIENT",
                senderName = amina.fullName,
                senderRole = "PATIENT",
                body = "Good morning Nurse Grace, my Amlodipine strip has 3 days left. Can I collect a refill during Tuesday's checkup?",
                inboxState = InboxState.RESPONDED.name,
                createdAt = daysAgoTimestamp(2, 3),
                updatedAt = daysAgoTimestamp(2, 1)
            ),
            CareMessage(
                id = "msg_demo_2",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                patientName = amina.fullName,
                senderType = "STAFF",
                senderName = "Nurse Grace Njeri",
                senderRole = StaffRole.NURSE.name,
                body = "Hello Amina, yes! Pharm. Otieno has flagged your refill readiness for Tuesday morning. Please bring your home BP book along.",
                inboxState = InboxState.RESPONDED.name,
                createdAt = daysAgoTimestamp(2, 1),
                updatedAt = daysAgoTimestamp(2, 1)
            )
        )

        val appointments = listOf(
            Appointment(
                id = "appt_demo_1",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                patientName = amina.fullName,
                clinicianName = "Dr. Wanjiku Mwangi",
                reason = "BP & HbA1c 30-day checkup",
                scheduledAtEpochMs = System.currentTimeMillis() + 3 * 86_400_000L,
                status = AppointmentStatus.CONFIRMED.name,
                patientConfirmed = true,
                bookedBy = BookedBy.STAFF.name,
                createdAt = daysAgoTimestamp(10),
                updatedAt = daysAgoTimestamp(3)
            ),
            Appointment(
                id = "appt_demo_2",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_DAVID,
                patientName = david.fullName,
                clinicianName = "Dr. Wanjiku Mwangi",
                reason = "Asthma quarterly review",
                scheduledAtEpochMs = System.currentTimeMillis() + 6 * 86_400_000L,
                status = AppointmentStatus.SCHEDULED.name,
                patientConfirmed = false,
                bookedBy = BookedBy.STAFF.name,
                createdAt = daysAgoTimestamp(4),
                updatedAt = daysAgoTimestamp(4)
            )
        )

        val reminders = listOf(
            CareReminder(
                id = "rem_demo_1",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                title = "Amlodipine 5mg + Metformin 500mg",
                category = ReminderCategory.MEDICATION.name,
                timeLabel = "08:00 AM",
                enabledFlag = true,
                completedToday = false,
                createdAt = daysAgoTimestamp(15),
                updatedAt = daysAgoTimestamp(1)
            ),
            CareReminder(
                id = "rem_demo_2",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                title = "Low-sodium plate + unsweetened chai",
                category = ReminderCategory.DIET_ROUTINE.name,
                timeLabel = "01:00 PM",
                enabledFlag = true,
                completedToday = true,
                createdAt = daysAgoTimestamp(14),
                updatedAt = daysAgoTimestamp(0, 2)
            ),
            CareReminder(
                id = "rem_demo_3",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                title = "20-minute post-supper brisk walk",
                category = ReminderCategory.EXERCISE.name,
                timeLabel = "06:30 PM",
                enabledFlag = true,
                completedToday = false,
                createdAt = daysAgoTimestamp(14),
                updatedAt = daysAgoTimestamp(1)
            ),
            CareReminder(
                id = "rem_demo_4",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                title = "90-day HbA1c & BP clinic checkup",
                category = ReminderCategory.CHECKUP.name,
                timeLabel = "In 3 days",
                enabledFlag = true,
                completedToday = false,
                createdAt = daysAgoTimestamp(10),
                updatedAt = daysAgoTimestamp(1)
            )
        )

        val audits = listOf(
            AuditLogEntry(
                id = "aud_demo_1",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                actorName = "Nurse Grace Njeri",
                actorRole = StaffRole.NURSE.name,
                actionType = "ITEM_RELEASED",
                entityType = "ENCOUNTER",
                entityId = enc1.id,
                summary = "Released BP & glucose review summary and 2 prescriptions to Amina Ochieng",
                createdAt = daysAgoTimestamp(27)
            ),
            AuditLogEntry(
                id = "aud_demo_2",
                ownerId = DEMO_UID,
                memberUids = listOf(DEMO_UID),
                institutionId = DEMO_INST_ID,
                patientId = DEMO_PAT_AMINA,
                actorName = "Pharm. Otieno",
                actorRole = StaffRole.PHARMACIST.name,
                actionType = "MEDICATION_REVIEWED",
                entityType = "MEDICATION_LOG",
                entityId = "log_demo_streak_2",
                summary = "Reviewed patient-reported Amlodipine adherence streak",
                createdAt = daysAgoTimestamp(1)
            )
        )

        return MedPlusWorkspaceData(
            userAccount = account,
            institutions = listOf(clinic),
            patients = listOf(amina, david),
            encounters = listOf(enc1, enc2),
            prescriptions = listOf(rx1, rx2, rxDavid),
            followUps = followUps,
            medicationLogs = streakLogs,
            careMessages = messages,
            appointments = appointments,
            careReminders = reminders,
            auditLogs = audits
        )
    }

    private companion object {
        const val DEMO_UID = "demo_coordinator_uid"
        const val DEMO_INST_ID = "inst_demo_nairobi_west"
        const val DEMO_PAT_AMINA = "pat_demo_amina"
        const val DEMO_PAT_DAVID = "pat_demo_david"
    }
}
