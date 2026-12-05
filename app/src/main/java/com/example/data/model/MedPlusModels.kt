package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StaffRole(val label: String) {
    CLINICIAN("Clinician"),
    NURSE("Nurse"),
    RECEPTIONIST("Receptionist"),
    PHARMACIST("Pharmacist"),
    ADMIN("Admin");

    companion object {
        fun fromRaw(raw: String?): StaffRole =
            entries.firstOrNull { it.name == raw } ?: CLINICIAN
    }
}

enum class AppSurface(val label: String) {
    INSTITUTION("Institution Workspace"),
    PATIENT("Patient Application");

    companion object {
        fun fromRaw(raw: String?): AppSurface =
            entries.firstOrNull { it.name == raw } ?: INSTITUTION
    }
}

enum class FacilityTier(val label: String) {
    PRIVATE_CLINIC("Private Clinic"),
    MID_TIER_HOSPITAL("Mid-Tier Hospital (20–100 Beds)"),
    SPECIALIST_CENTRE("Specialist Outpatient Centre");

    companion object {
        fun fromRaw(raw: String?): FacilityTier =
            entries.firstOrNull { it.name == raw } ?: PRIVATE_CLINIC
    }
}

enum class ReleaseState(val label: String) {
    INTERNAL_ONLY("Internal Only"),
    RELEASED_TO_PATIENT("Released to Patient");

    companion object {
        fun fromRaw(raw: String?): ReleaseState =
            entries.firstOrNull { it.name == raw } ?: INTERNAL_ONLY
    }
}

enum class EncounterStatus(val label: String) {
    DRAFT("Draft"),
    SIGNED("Signed");

    companion object {
        fun fromRaw(raw: String?): EncounterStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class VisitType(val label: String) {
    CHRONIC_FOLLOW_UP("Chronic Follow-up"),
    CONSULTATION("Consultation"),
    MEDICATION_REVIEW("Medication Review");

    companion object {
        fun fromRaw(raw: String?): VisitType =
            entries.firstOrNull { it.name == raw } ?: CHRONIC_FOLLOW_UP
    }
}

enum class FollowUpStatus(val label: String) {
    OPEN("Open"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    companion object {
        fun fromRaw(raw: String?): FollowUpStatus =
            entries.firstOrNull { it.name == raw } ?: OPEN
    }
}

enum class AdherenceStatus(val label: String) {
    TAKEN("Taken"),
    SKIPPED("Skipped"),
    PARTIAL("Partial");

    companion object {
        fun fromRaw(raw: String?): AdherenceStatus =
            entries.firstOrNull { it.name == raw } ?: TAKEN
    }
}

enum class MedReviewState(val label: String) {
    PENDING_REVIEW("Pending Review"),
    REVIEWED("Reviewed");

    companion object {
        fun fromRaw(raw: String?): MedReviewState =
            entries.firstOrNull { it.name == raw } ?: PENDING_REVIEW
    }
}

enum class InboxState(val label: String) {
    NEEDS_RESPONSE("Needs Response"),
    RESPONDED("Responded"),
    RESOLVED("Resolved");

    companion object {
        fun fromRaw(raw: String?): InboxState =
            entries.firstOrNull { it.name == raw } ?: NEEDS_RESPONSE
    }
}

enum class AppointmentStatus(val label: String) {
    SCHEDULED("Scheduled"),
    CONFIRMED("Confirmed"),
    CHECKED_IN("Checked In"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    companion object {
        fun fromRaw(raw: String?): AppointmentStatus =
            entries.firstOrNull { it.name == raw } ?: SCHEDULED
    }
}

enum class AccountType(val label: String) {
    INSTITUTION("Institution / Clinic"),
    INDIVIDUAL("Individual / Patient");

    companion object {
        fun fromRaw(raw: String?): AccountType? =
            entries.firstOrNull { it.name == raw }
    }
}

enum class RenewalStatus(val label: String) {
    NONE("No Renewal Pending"),
    REQUESTED("Renewal Requested"),
    APPROVED("Renewal Approved");

    companion object {
        fun fromRaw(raw: String?): RenewalStatus =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class BookedBy(val label: String) {
    STAFF("Booked by Clinic"),
    PATIENT("Booked by Patient");

    companion object {
        fun fromRaw(raw: String?): BookedBy =
            entries.firstOrNull { it.name == raw } ?: STAFF
    }
}

enum class ReminderCategory(val label: String) {
    MEDICATION("Medication"),
    CHECKUP("Checkup"),
    DIET_ROUTINE("Diet Routine"),
    EXERCISE("Exercise");

    companion object {
        fun fromRaw(raw: String?): ReminderCategory =
            entries.firstOrNull { it.name == raw } ?: MEDICATION
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val activeInstitutionId: String? = null,
    val activeRole: String = StaffRole.CLINICIAN.name,
    val activeSurface: String = AppSurface.INSTITUTION.name,
    val accountType: String? = null,
    val activePatientId: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Institution(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val name: String = "",
    val county: String = "",
    val facilityTier: String = FacilityTier.PRIVATE_CLINIC.name,
    val bedCount: Long = 20L,
    val registrationCode: String = "",
    val phoneSupport: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PatientRecord(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val clinicFileNumber: String = "",
    val fullName: String = "",
    val phone: String = "",
    val yearOfBirth: Long = 1980L,
    val sex: String = "FEMALE",
    val chronicConditions: List<String> = emptyList(),
    val consentToCoordinate: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Encounter(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val clinicianName: String = "",
    val clinicianRole: String = StaffRole.CLINICIAN.name,
    val visitType: String = VisitType.CHRONIC_FOLLOW_UP.name,
    val chiefComplaint: String = "",
    val clinicianNote: String = "",
    val patientSummary: String = "",
    val status: String = EncounterStatus.DRAFT.name,
    val releaseState: String = ReleaseState.INTERNAL_ONLY.name,
    val releasedByName: String? = null,
    val signedAt: Timestamp? = null,
    val releasedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Prescription(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val encounterId: String = "",
    val medicationName: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val durationDays: Long = 30L,
    val instructions: String = "",
    val prescribedBy: String = "",
    val releaseState: String = ReleaseState.INTERNAL_ONLY.name,
    val releasedByName: String? = null,
    val releasedAt: Timestamp? = null,
    val activeFlag: Boolean = true,
    val renewalStatus: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FollowUpTask(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val encounterId: String? = null,
    val title: String = "",
    val instructions: String = "",
    val assignedRole: String = StaffRole.NURSE.name,
    val dueDateEpochMs: Long = 0L,
    val status: String = FollowUpStatus.OPEN.name,
    val releaseState: String = ReleaseState.INTERNAL_ONLY.name,
    val completionNote: String? = null,
    val completedByName: String? = null,
    val completedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MedicationLog(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val prescriptionId: String = "",
    val medicationName: String = "",
    val adherenceStatus: String = AdherenceStatus.TAKEN.name,
    val patientNote: String = "",
    val reportedSource: String = "PATIENT_REPORTED",
    val reviewState: String = MedReviewState.PENDING_REVIEW.name,
    val reviewedByName: String? = null,
    val reviewNote: String? = null,
    val reviewedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareMessage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val senderType: String = "PATIENT",
    val senderName: String = "",
    val senderRole: String = "PATIENT",
    val body: String = "",
    val inboxState: String = InboxState.NEEDS_RESPONSE.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val patientName: String = "",
    val clinicianName: String = "",
    val reason: String = "",
    val scheduledAtEpochMs: Long = 0L,
    val status: String = AppointmentStatus.SCHEDULED.name,
    val patientConfirmed: Boolean = false,
    val bookedBy: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CareReminder(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String = "",
    val title: String = "",
    val category: String = ReminderCategory.MEDICATION.name,
    val timeLabel: String = "08:00 AM",
    val enabledFlag: Boolean = true,
    val completedToday: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLogEntry(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val institutionId: String = "",
    val patientId: String? = null,
    val actorName: String = "",
    val actorRole: String = "",
    val actionType: String = "",
    val entityType: String = "",
    val entityId: String = "",
    val summary: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class ConditionRoutineGuide(
    val condition: String,
    val dietFocus: String,
    val dietIdeas: List<String>,
    val exerciseRoutine: String,
    val exerciseSteps: List<String>,
    val checkupCadence: String
)

object CareRoutineCatalog {
    val allGuides: List<ConditionRoutineGuide> = listOf(
        ConditionRoutineGuide(
            condition = "Hypertension",
            dietFocus = "Low-sodium, potassium-rich everyday Kenyan meals",
            dietIdeas = listOf(
                "Cook sukuma wiki, managu, and terere with herbs/garlic instead of extra table salt or bouillon cubes.",
                "Choose whole ugali or brown chapati paired with beans, ndengu, or grilled tilapia.",
                "Keep a fresh fruit portion (pawpaw, avocado, banana) with breakfast."
            ),
            exerciseRoutine = "Steady brisk walking & light mobility (30 mins, 5 days/week)",
            exerciseSteps = listOf(
                "Start with a 5-minute gentle shoulder and ankle warm-up.",
                "Walk at a conversational pace for 20 minutes after breakfast or late afternoon.",
                "Cool down with 5 minutes of slow breathing; pause if dizzy and inform your nurse."
            ),
            checkupCadence = "Home BP log 2x weekly • Clinic BP & medication review every 30 days"
        ),
        ConditionRoutineGuide(
            condition = "Type 2 Diabetes",
            dietFocus = "Balanced glycemic plates with high-fibre staples",
            dietIdeas = listOf(
                "Use the plate guide: half non-starchy greens (cabbage, spinach, kunde), quarter protein (beans, eggs, chicken), quarter whole starch.",
                "Swap sweetened chai/sodas for unsweetened spiced tea or plain water with lemon.",
                "Keep consistent meal timing around your morning and evening doses."
            ),
            exerciseRoutine = "Post-meal 15–20 minute walk + gentle resistance",
            exerciseSteps = listOf(
                "Take a relaxed 15-minute walk 30 minutes after your largest meal.",
                "Twice weekly, add seated leg raises and wall push-ups (2 sets of 10).",
                "Wear cushioned shoes and inspect feet after exercise."
            ),
            checkupCadence = "HbA1c lab checkup every 90 days • Annual eye & foot screening"
        ),
        ConditionRoutineGuide(
            condition = "Asthma",
            dietFocus = "Anti-inflammatory hydration & trigger-aware nutrition",
            dietIdeas = listOf(
                "Stay hydrated with warm water or ginger-lemon infusions throughout the day.",
                "Include vitamin-rich greens, carrots, and omega-3 fish such as omena or Nile perch.",
                "Avoid known personal food triggers noted in your clinic file."
            ),
            exerciseRoutine = "Paced breathing & warm-up friendly cardio",
            exerciseSteps = listOf(
                "Warm up indoors for 8 minutes before stepping into cool morning air.",
                "Practice pursed-lip breathing between light cycling or walking intervals.",
                "Carry your clinician-released reliever inhaler when exercising outdoors."
            ),
            checkupCadence = "Inhaler technique & spacer review every 60–90 days"
        ),
        ConditionRoutineGuide(
            condition = "Cardiac Care",
            dietFocus = "Heart-protective fats & gentle fluid balance",
            dietIdeas = listOf(
                "Use small amounts of avocado or sunflower oil rather than deep-frying.",
                "Prioritise steamed vegetables, lentils, and skinless poultry or fish.",
                "Follow any fluid or salt limits specified on your released visit summary."
            ),
            exerciseRoutine = "Supervised-pace gentle walking (15–25 mins daily)",
            exerciseSteps = listOf(
                "Walk on flat ground at an easy pace where you can speak comfortably.",
                "Break activity into two 10-minute walks if fatigue appears.",
                "Stop and rest immediately if chest tightness or unusual shortness of breath occurs."
            ),
            checkupCadence = "Monthly clinic vitals review • Lipid panel every 6 months"
        ),
        ConditionRoutineGuide(
            condition = "General Wellness",
            dietFocus = "Whole foods, steady hydration & balanced portions",
            dietIdeas = listOf(
                "Aim for 6–8 glasses of safe drinking water spread through the day.",
                "Pair whole grains and legumes for sustained energy between clinic visits.",
                "Limit ultra-processed snacks and late-night heavy meals."
            ),
            exerciseRoutine = "Daily movement habit (25–30 mins active time)",
            exerciseSteps = listOf(
                "10-minute morning stretch for neck, back, and hips.",
                "20-minute outdoor walk or household movement block.",
                "Evening wind-down stretch to support restorative sleep."
            ),
            checkupCadence = "Annual preventive vitals & wellness review"
        )
    )

    fun guidesForConditions(conditions: List<String>): List<ConditionRoutineGuide> {
        if (conditions.isEmpty()) return listOf(allGuides.last())
        val matched = allGuides.filter { guide ->
            conditions.any { cond ->
                cond.contains(guide.condition, ignoreCase = true) ||
                    guide.condition.contains(cond, ignoreCase = true)
            }
        }
        return matched.ifEmpty { listOf(allGuides.last()) }
    }
}

