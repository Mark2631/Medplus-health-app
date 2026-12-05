package com.example.ui.state

import com.example.data.model.AccountType
import com.example.data.model.AdherenceStatus
import com.example.data.model.AppSurface
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.BookedBy
import com.example.data.model.CareMessage
import com.example.data.model.CareReminder
import com.example.data.model.Encounter
import com.example.data.model.FacilityTier
import com.example.data.model.FollowUpStatus
import com.example.data.model.FollowUpTask
import com.example.data.model.MedicationLog
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
import com.example.data.model.ReminderCategory
import com.example.data.model.RenewalStatus
import com.example.data.model.StaffRole
import com.example.data.model.VisitType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class DayAdherenceState {
    TAKEN,
    SKIPPED,
    NONE
}

data class DayAdherenceSlot(
    val dayShort: String,
    val isToday: Boolean,
    val state: DayAdherenceState
)

data class RenewalAlertInfo(
    val prescription: Prescription,
    val daysRemaining: Int,
    val status: RenewalStatus
)

object AdherenceAnalytics {
    private fun dayKey(millis: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Date(millis))
    }

    private fun weekdayLetter(millis: Long): String {
        val fmt = SimpleDateFormat("EEEEE", Locale.getDefault())
        return fmt.format(Date(millis))
    }

    fun computeNoSkipStreakDays(logs: List<MedicationLog>, nowMillis: Long = System.currentTimeMillis()): Int {
        if (logs.isEmpty()) return 0
        val byDay = logs.groupBy { log ->
            val millis = log.createdAt?.toDate()?.time ?: nowMillis
            dayKey(millis)
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val todayKey = dayKey(cal.timeInMillis)
        val todayLogs = byDay[todayKey].orEmpty()
        val todaySkipped = todayLogs.any { it.adherenceStatus == AdherenceStatus.SKIPPED.name }
        if (todaySkipped) return 0

        val todayTaken = todayLogs.any { it.adherenceStatus == AdherenceStatus.TAKEN.name }
        var streak = 0
        if (!todayTaken) {
            // Check from yesterday backwards so an existing streak persists until missed
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }

        for (i in 0 until 90) {
            val key = dayKey(cal.timeInMillis)
            val dayLogs = byDay[key].orEmpty()
            val hasTaken = dayLogs.any { it.adherenceStatus == AdherenceStatus.TAKEN.name }
            val hasSkipped = dayLogs.any { it.adherenceStatus == AdherenceStatus.SKIPPED.name }
            if (hasTaken && !hasSkipped) {
                streak++
                cal.add(Calendar.DAY_OF_YEAR, -1)
            } else {
                break
            }
        }
        return streak
    }

    fun computeLast7Days(logs: List<MedicationLog>, nowMillis: Long = System.currentTimeMillis()): List<DayAdherenceSlot> {
        val byDay = logs.groupBy { log ->
            val millis = log.createdAt?.toDate()?.time ?: nowMillis
            dayKey(millis)
        }
        val todayKey = dayKey(nowMillis)
        val slots = mutableListOf<DayAdherenceSlot>()
        for (offset in -6..0) {
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val key = dayKey(cal.timeInMillis)
            val dayLogs = byDay[key].orEmpty()
            val state = when {
                dayLogs.any { it.adherenceStatus == AdherenceStatus.SKIPPED.name } -> DayAdherenceState.SKIPPED
                dayLogs.any { it.adherenceStatus == AdherenceStatus.TAKEN.name } -> DayAdherenceState.TAKEN
                else -> DayAdherenceState.NONE
            }
            slots.add(
                DayAdherenceSlot(
                    dayShort = weekdayLetter(cal.timeInMillis),
                    isToday = key == todayKey,
                    state = state
                )
            )
        }
        return slots
    }

    fun computeRenewalAlerts(
        prescriptions: List<Prescription>,
        nowMillis: Long = System.currentTimeMillis()
    ): List<RenewalAlertInfo> {
        return prescriptions
            .filter { it.activeFlag && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name }
            .mapNotNull { rx ->
                val createdMs = rx.createdAt?.toDate()?.time ?: nowMillis
                val elapsedDays = ((nowMillis - createdMs) / 86_400_000L).toInt().coerceAtLeast(0)
                val remaining = max(0, rx.durationDays.toInt() - elapsedDays)
                val status = RenewalStatus.fromRaw(rx.renewalStatus)
                if (remaining <= 5 || status != RenewalStatus.NONE) {
                    RenewalAlertInfo(
                        prescription = rx,
                        daysRemaining = remaining,
                        status = status
                    )
                } else {
                    null
                }
            }
            .sortedBy { it.daysRemaining }
    }
}

interface MedPlusWorkspaceActions {
    fun clearFeedback()
    fun switchSurface(surface: AppSurface)
    fun switchStaffRole(role: StaffRole)
    fun selectActivePatient(patientId: String)
    fun setAccountType(accountType: AccountType)

    fun saveInstitution(
        existingId: String?,
        name: String,
        county: String,
        tier: FacilityTier,
        bedCount: Long,
        registrationCode: String,
        phoneSupport: String?,
        actorName: String,
        actorRole: StaffRole
    )

    fun setupIndividualWorkspace(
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
    )

    fun registerPatient(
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
    )

    fun createEncounter(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        clinicianRole: StaffRole,
        visitType: VisitType,
        chiefComplaint: String,
        clinicianNote: String,
        patientSummary: String,
        signImmediately: Boolean
    )

    fun signEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    )

    fun releaseEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    )

    fun issuePrescription(
        encounter: Encounter,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String,
        actorRole: StaffRole
    )

    fun addPatientEnteredPrescription(
        institutionId: String,
        patient: PatientRecord,
        existingEncounterId: String?,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String
    )

    fun releasePrescription(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    )

    fun requestPrescriptionRenewal(
        prescription: Prescription,
        patientName: String
    )

    fun approvePrescriptionRenewal(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    )

    fun createFollowUp(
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
    )

    fun updateFollowUpStatus(
        task: FollowUpTask,
        newStatus: FollowUpStatus,
        completionNote: String?,
        actorName: String,
        actorRole: StaffRole
    )

    fun releaseFollowUp(task: FollowUpTask, actorName: String, actorRole: StaffRole)

    fun logPatientMedication(
        prescription: Prescription,
        patientName: String,
        adherenceStatus: AdherenceStatus,
        patientNote: String
    )

    fun reviewMedicationLog(
        log: MedicationLog,
        reviewNote: String,
        actorName: String,
        actorRole: StaffRole
    )

    fun sendCareMessage(
        institutionId: String,
        patientId: String,
        patientName: String,
        fromPatient: Boolean,
        senderName: String,
        senderRole: String,
        body: String,
        replyToPatientMessageId: String? = null
    )

    fun markMessageResolved(
        message: CareMessage,
        actorName: String,
        actorRole: StaffRole
    )

    fun scheduleAppointment(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        reason: String,
        scheduledAtEpochMs: Long,
        actorName: String,
        actorRole: String,
        bookedBy: BookedBy = BookedBy.STAFF
    )

    fun updateAppointmentStatus(
        appointment: Appointment,
        newStatus: AppointmentStatus,
        patientConfirmed: Boolean,
        actorName: String,
        actorRole: String
    )

    fun createCareReminder(
        institutionId: String,
        patientId: String,
        patientName: String,
        title: String,
        category: ReminderCategory,
        timeLabel: String
    )

    fun toggleReminderCompletedToday(reminder: CareReminder)
    fun toggleReminderEnabled(reminder: CareReminder)
    fun deleteCareReminder(reminder: CareReminder)
}
