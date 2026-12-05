package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MedPlusRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private inline fun <reified T : Any> observeMemberCollection(
        collectionName: String,
        userId: String,
        crossinline sortBy: (List<T>) -> List<T>
    ): Flow<List<T>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val query: Query = db.collection(collectionName)
            .whereArrayContains("memberUids", userId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                    sortBy(items)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, collectionName)
                    }
                    throw error
                }
        )
    }

    fun observeUserAccount(userId: String): Flow<UserAccount?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeInstitutions(userId: String): Flow<List<Institution>> =
        observeMemberCollection("institutions", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observePatients(userId: String): Flow<List<PatientRecord>> =
        observeMemberCollection("patients", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeEncounters(userId: String): Flow<List<Encounter>> =
        observeMemberCollection("encounters", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observePrescriptions(userId: String): Flow<List<Prescription>> =
        observeMemberCollection("prescriptions", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeFollowUps(userId: String): Flow<List<FollowUpTask>> =
        observeMemberCollection("follow_ups", userId) { list ->
            list.sortedBy { it.dueDateEpochMs }
        }

    fun observeMedicationLogs(userId: String): Flow<List<MedicationLog>> =
        observeMemberCollection("medication_logs", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeCareMessages(userId: String): Flow<List<CareMessage>> =
        observeMemberCollection("care_messages", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    fun observeAppointments(userId: String): Flow<List<Appointment>> =
        observeMemberCollection("appointments", userId) { list ->
            list.sortedBy { it.scheduledAtEpochMs }
        }

    fun observeCareReminders(userId: String): Flow<List<CareReminder>> =
        observeMemberCollection("care_reminders", userId) { list ->
            list.sortedBy { it.timeLabel }
        }

    fun observeAuditLogs(userId: String): Flow<List<AuditLogEntry>> =
        observeMemberCollection("audit_logs", userId) { list ->
            list.sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
        }

    // --- USER PROFILE & WORKSPACE PREFERENCES ---

    suspend fun ensureUserAccount(displayName: String, email: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Care Coordinator" }.take(100)
                val safeEmail = email.trim().ifBlank { "staff@medplus.local" }.take(160)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "activeRole" to StaffRole.CLINICIAN.name,
                    "activeSurface" to AppSurface.INSTITUTION.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        activeRole: StaffRole? = null,
        activeSurface: AppSurface? = null,
        activeInstitutionId: String? = null,
        activePatientId: String? = null,
        accountType: AccountType? = null
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            activeRole?.let { updates["activeRole"] = it.name }
            activeSurface?.let { updates["activeSurface"] = it.name }
            accountType?.let { updates["accountType"] = it.name }
            activeInstitutionId?.takeIf { it.isNotBlank() }?.let {
                updates["activeInstitutionId"] = it.take(128)
            }
            activePatientId?.takeIf { it.isNotBlank() }?.let {
                updates["activePatientId"] = it.take(128)
            }
            db.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setupIndividualWorkspace(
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
    ): Result<String> {
        var path = "institutions"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanPhone = phone.trim().take(24)
            val cleanClinic = linkedClinicName.trim().ifBlank { "Personal Care Clinic" }.take(80)
            val cleanCounty = county.trim().ifBlank { "Nairobi" }.take(60)
            val cleanSex = if (sex in listOf("FEMALE", "MALE", "OTHER")) sex else "FEMALE"
            val cleanConditions = chronicConditions
                .map { it.trim().take(60) }
                .filter { it.isNotEmpty() }
                .take(10)

            require(cleanName.length >= 2) { "Your name must be at least 2 characters." }
            require(cleanPhone.length >= 4) { "Phone number must be at least 4 characters." }
            require(yearOfBirth in 1900..2026) { "Year of birth must be between 1900 and 2026." }

            // 1. Create coordination clinic link document
            val instRef = db.collection("institutions").document()
            path = instRef.path
            instRef.set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "name" to cleanClinic,
                    "county" to cleanCounty,
                    "facilityTier" to FacilityTier.PRIVATE_CLINIC.name,
                    "bedCount" to 0L,
                    "registrationCode" to "IND-CARE-${uid.take(6).uppercase()}",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Create patient record
            val patRef = db.collection("patients").document()
            path = patRef.path
            patRef.set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to instRef.id,
                    "clinicFileNumber" to "IND-${(1000..9999).random()}",
                    "fullName" to cleanName,
                    "phone" to cleanPhone,
                    "yearOfBirth" to yearOfBirth,
                    "sex" to cleanSex,
                    "chronicConditions" to cleanConditions,
                    "consentToCoordinate" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 3. Create initial baseline released encounter so prescriptions & records work cleanly
            val encRef = db.collection("encounters").document()
            path = encRef.path
            encRef.set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to instRef.id,
                    "patientId" to patRef.id,
                    "patientName" to cleanName,
                    "clinicianName" to (initialPrescriber?.trim()?.ifBlank { "Clinic Care Team" }?.take(80) ?: "Clinic Care Team"),
                    "clinicianRole" to StaffRole.CLINICIAN.name,
                    "visitType" to VisitType.CHRONIC_FOLLOW_UP.name,
                    "chiefComplaint" to "Baseline between-visit care coordination setup",
                    "clinicianNote" to "Individual care coordination profile created alongside $cleanClinic.",
                    "patientSummary" to "Welcome to your personal Med+ care plan. Track daily medication adherence, routines, checkups, and clinic messages here.",
                    "status" to EncounterStatus.SIGNED.name,
                    "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                    "releasedByName" to cleanClinic,
                    "signedAt" to FieldValue.serverTimestamp(),
                    "releasedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 4. Optional initial clinician-prescribed medication
            val cleanMed = initialMedicationName?.trim()?.take(100).orEmpty()
            if (cleanMed.length >= 2) {
                val rxRef = db.collection("prescriptions").document()
                rxRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "institutionId" to instRef.id,
                        "patientId" to patRef.id,
                        "encounterId" to encRef.id,
                        "medicationName" to cleanMed,
                        "dosage" to (initialDosage?.trim()?.ifBlank { "As directed" }?.take(60) ?: "As directed"),
                        "frequency" to (initialFrequency?.trim()?.ifBlank { "Once daily" }?.take(60) ?: "Once daily"),
                        "durationDays" to initialDurationDays.coerceIn(1L, 365L),
                        "instructions" to "Clinician-prescribed regimen entered during personal care setup.",
                        "prescribedBy" to (initialPrescriber?.trim()?.ifBlank { "My Clinician" }?.take(80) ?: "My Clinician"),
                        "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                        "releasedByName" to cleanClinic,
                        "releasedAt" to FieldValue.serverTimestamp(),
                        "activeFlag" to true,
                        "renewalStatus" to RenewalStatus.NONE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                db.collection("care_reminders").document().set(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "institutionId" to instRef.id,
                        "patientId" to patRef.id,
                        "title" to "Take $cleanMed",
                        "category" to ReminderCategory.MEDICATION.name,
                        "timeLabel" to "08:00 AM",
                        "enabledFlag" to true,
                        "completedToday" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 5. Starter routine & checkup reminders
            db.collection("care_reminders").document().set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to instRef.id,
                    "patientId" to patRef.id,
                    "title" to "20-minute daily movement walk",
                    "category" to ReminderCategory.EXERCISE.name,
                    "timeLabel" to "05:30 PM",
                    "enabledFlag" to true,
                    "completedToday" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            db.collection("care_reminders").document().set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to instRef.id,
                    "patientId" to patRef.id,
                    "title" to "Monthly clinic checkup & supply check",
                    "category" to ReminderCategory.CHECKUP.name,
                    "timeLabel" to "Monthly",
                    "enabledFlag" to true,
                    "completedToday" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 6. Update UserAccount as INDIVIDUAL on PATIENT surface
            db.collection("users").document(uid).update(
                mapOf(
                    "accountType" to AccountType.INDIVIDUAL.name,
                    "activeSurface" to AppSurface.PATIENT.name,
                    "activeInstitutionId" to instRef.id,
                    "activePatientId" to patRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = instRef.id,
                patientId = patRef.id,
                actorName = cleanName,
                actorRole = "PATIENT",
                actionType = "INDIVIDUAL_SETUP",
                entityType = "PATIENT",
                entityId = patRef.id,
                summary = "Created Individual Care account linked with $cleanClinic"
            )
            Result.success(patRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- INSTITUTION ---

    suspend fun createOrUpdateInstitution(
        existingId: String?,
        name: String,
        county: String,
        facilityTier: FacilityTier,
        bedCount: Long,
        registrationCode: String,
        phoneSupport: String?,
        actorName: String,
        actorRole: StaffRole
    ): Result<String> {
        var path = "institutions"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(80)
            val cleanCounty = county.trim().take(60)
            val cleanCode = registrationCode.trim().take(40)
            val cleanPhone = phoneSupport?.trim()?.take(30)?.takeIf { it.isNotEmpty() }
            require(cleanName.length >= 2) { "Institution name must be at least 2 characters." }
            require(cleanCounty.length >= 2) { "County must be at least 2 characters." }
            require(cleanCode.length >= 2) { "Registration code must be at least 2 characters." }
            require(bedCount in 0..500) { "Bed count must be between 0 and 500." }

            val docRef = if (existingId.isNullOrBlank()) {
                db.collection("institutions").document()
            } else {
                db.collection("institutions").document(existingId)
            }
            path = docRef.path

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "name" to cleanName,
                    "county" to cleanCounty,
                    "facilityTier" to facilityTier.name,
                    "bedCount" to bedCount,
                    "registrationCode" to cleanCode,
                    "phoneSupport" to cleanPhone,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()

                // Link to user profile and mark as INSTITUTION account
                db.collection("users").document(uid).update(
                    mapOf(
                        "accountType" to AccountType.INSTITUTION.name,
                        "activeSurface" to AppSurface.INSTITUTION.name,
                        "activeInstitutionId" to docRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                appendAuditLog(
                    uid = uid,
                    institutionId = docRef.id,
                    patientId = null,
                    actorName = actorName,
                    actorRole = actorRole.name,
                    actionType = "INSTITUTION_CREATED",
                    entityType = "INSTITUTION",
                    entityId = docRef.id,
                    summary = "Configured institution workspace: $cleanName ($cleanCounty)"
                )
            } else {
                val updates = mapOf(
                    "name" to cleanName,
                    "county" to cleanCounty,
                    "facilityTier" to facilityTier.name,
                    "bedCount" to bedCount,
                    "registrationCode" to cleanCode,
                    "phoneSupport" to cleanPhone,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.update(updates).await()

                appendAuditLog(
                    uid = uid,
                    institutionId = docRef.id,
                    patientId = null,
                    actorName = actorName,
                    actorRole = actorRole.name,
                    actionType = "INSTITUTION_UPDATED",
                    entityType = "INSTITUTION",
                    entityId = docRef.id,
                    summary = "Updated institution settings for $cleanName"
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- PATIENTS ---

    suspend fun registerPatient(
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
    ): Result<String> {
        var path = "patients"
        return try {
            val uid = requireUserId()
            val cleanName = fullName.trim().take(80)
            val cleanFileNo = clinicFileNumber.trim().take(30)
            val cleanPhone = phone.trim().take(24)
            val cleanConditions = chronicConditions
                .map { it.trim().take(60) }
                .filter { it.isNotEmpty() }
                .take(10)
            val cleanSex = if (sex in listOf("FEMALE", "MALE", "OTHER")) sex else "FEMALE"

            require(institutionId.isNotBlank()) { "Institution required" }
            require(cleanName.length >= 2) { "Patient name must be at least 2 characters." }
            require(cleanFileNo.length >= 2) { "Clinic file number must be at least 2 characters." }
            require(cleanPhone.length >= 4) { "Phone number must be at least 4 characters." }
            require(yearOfBirth in 1900..2026) { "Year of birth must be between 1900 and 2026." }

            val docRef = db.collection("patients").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to institutionId,
                "clinicFileNumber" to cleanFileNo,
                "fullName" to cleanName,
                "phone" to cleanPhone,
                "yearOfBirth" to yearOfBirth,
                "sex" to cleanSex,
                "chronicConditions" to cleanConditions,
                "consentToCoordinate" to consentToCoordinate,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            // Set activePatientId if user didn't have one yet
            db.collection("users").document(uid).update(
                mapOf(
                    "activePatientId" to docRef.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = docRef.id,
                actorName = actorName,
                actorRole = actorRole.name,
                actionType = "PATIENT_REGISTERED",
                entityType = "PATIENT",
                entityId = docRef.id,
                summary = "Registered patient $cleanName ($cleanFileNo)"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ENCOUNTERS (APPEND-ONLY) & EXPLICIT RELEASE STATES ---

    suspend fun createEncounter(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        clinicianRole: StaffRole,
        visitType: VisitType,
        chiefComplaint: String,
        clinicianNote: String,
        patientSummary: String,
        signImmediately: Boolean
    ): Result<String> {
        var path = "encounters"
        return try {
            val uid = requireUserId()
            val cleanComplaint = chiefComplaint.trim().take(200)
            val cleanNote = clinicianNote.trim().take(1500)
            val cleanSummary = patientSummary.trim().take(1000)
            val cleanClinician = clinicianName.trim().ifBlank { "Clinician" }.take(80)
            val safeRole = if (clinicianRole == StaffRole.NURSE) "NURSE" else "CLINICIAN"

            require(cleanComplaint.length >= 2) { "Visit reason must be at least 2 characters." }
            require(cleanNote.length >= 2) { "Clinician note must be at least 2 characters." }

            val docRef = db.collection("encounters").document()
            path = docRef.path
            val status = if (signImmediately) EncounterStatus.SIGNED.name else EncounterStatus.DRAFT.name
            val payload = mutableMapOf<String, Any>(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to institutionId,
                "patientId" to patient.id,
                "patientName" to patient.fullName.take(80),
                "clinicianName" to cleanClinician,
                "clinicianRole" to safeRole,
                "visitType" to visitType.name,
                "chiefComplaint" to cleanComplaint,
                "clinicianNote" to cleanNote,
                "patientSummary" to cleanSummary,
                "status" to status,
                "releaseState" to ReleaseState.INTERNAL_ONLY.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (signImmediately) {
                payload["signedAt"] = FieldValue.serverTimestamp()
            }
            docRef.set(payload).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patient.id,
                actorName = cleanClinician,
                actorRole = safeRole,
                actionType = if (signImmediately) "ENCOUNTER_SIGNED" else "ENCOUNTER_CREATED",
                entityType = "ENCOUNTER",
                entityId = docRef.id,
                summary = "${if (signImmediately) "Created & signed" else "Created draft"} encounter for ${patient.fullName}: $cleanComplaint"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun signEncounter(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "encounters/${encounter.id}"
        return try {
            val uid = requireUserId()
            require(encounter.id.isNotBlank())
            val cleanSummary = patientSummary.trim().take(1000)
            db.collection("encounters").document(encounter.id).update(
                mapOf(
                    "status" to EncounterStatus.SIGNED.name,
                    "patientSummary" to cleanSummary,
                    "signedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = encounter.institutionId,
                patientId = encounter.patientId,
                actorName = actorName,
                actorRole = actorRole.name,
                actionType = "NOTE_SIGNED",
                entityType = "ENCOUNTER",
                entityId = encounter.id,
                summary = "Signed encounter note for ${encounter.patientName} (still internal until released)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun releaseEncounterToPatient(
        encounter: Encounter,
        patientSummary: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "encounters/${encounter.id}"
        return try {
            val uid = requireUserId()
            val cleanActor = actorName.trim().ifBlank { "Nurse" }.take(80)
            val cleanSummary = patientSummary.trim().take(1000)
            db.collection("encounters").document(encounter.id).update(
                mapOf(
                    "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                    "patientSummary" to cleanSummary,
                    "releasedByName" to cleanActor,
                    "releasedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = encounter.institutionId,
                patientId = encounter.patientId,
                actorName = cleanActor,
                actorRole = actorRole.name,
                actionType = "ITEM_RELEASED",
                entityType = "ENCOUNTER",
                entityId = encounter.id,
                summary = "Released encounter summary for ${encounter.patientName} to Patient App"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PRESCRIPTIONS ---

    suspend fun issuePrescription(
        encounter: Encounter,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String,
        actorRole: StaffRole
    ): Result<String> {
        var path = "prescriptions"
        return try {
            val uid = requireUserId()
            val cleanMed = medicationName.trim().take(100)
            val cleanDosage = dosage.trim().take(60)
            val cleanFreq = frequency.trim().take(60)
            val cleanInstr = instructions.trim().take(400)
            val cleanPrescriber = prescribedBy.trim().ifBlank { "Clinician" }.take(80)

            require(cleanMed.length >= 2) { "Medication name must be at least 2 characters." }
            require(cleanDosage.isNotEmpty()) { "Dosage is required." }
            require(cleanFreq.isNotEmpty()) { "Frequency is required." }
            require(durationDays in 1..365) { "Duration must be between 1 and 365 days." }

            val docRef = db.collection("prescriptions").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to encounter.institutionId,
                "patientId" to encounter.patientId,
                "encounterId" to encounter.id,
                "medicationName" to cleanMed,
                "dosage" to cleanDosage,
                "frequency" to cleanFreq,
                "durationDays" to durationDays,
                "instructions" to cleanInstr,
                "prescribedBy" to cleanPrescriber,
                "releaseState" to ReleaseState.INTERNAL_ONLY.name,
                "activeFlag" to true,
                "renewalStatus" to RenewalStatus.NONE.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            appendAuditLog(
                uid = uid,
                institutionId = encounter.institutionId,
                patientId = encounter.patientId,
                actorName = cleanPrescriber,
                actorRole = actorRole.name,
                actionType = "PRESCRIPTION_ISSUED",
                entityType = "PRESCRIPTION",
                entityId = docRef.id,
                summary = "Recorded clinician prescription: $cleanMed $cleanDosage ($cleanFreq) for ${encounter.patientName}"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun releasePrescriptionToPatient(
        prescription: Prescription,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "prescriptions/${prescription.id}"
        return try {
            val uid = requireUserId()
            val cleanActor = actorName.trim().ifBlank { "Nurse" }.take(80)
            db.collection("prescriptions").document(prescription.id).update(
                mapOf(
                    "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                    "releasedByName" to cleanActor,
                    "releasedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = prescription.institutionId,
                patientId = prescription.patientId,
                actorName = cleanActor,
                actorRole = actorRole.name,
                actionType = "ITEM_RELEASED",
                entityType = "PRESCRIPTION",
                entityId = prescription.id,
                summary = "Released ${prescription.medicationName} ${prescription.dosage} to Patient App"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addPatientEnteredPrescription(
        institutionId: String,
        patient: PatientRecord,
        existingEncounterId: String?,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String,
        prescribedBy: String
    ): Result<String> {
        var path = "prescriptions"
        return try {
            val uid = requireUserId()
            val cleanMed = medicationName.trim().take(100)
            val cleanDosage = dosage.trim().take(60)
            val cleanFreq = frequency.trim().take(60)
            val cleanInstr = instructions.trim().take(400)
            val cleanPrescriber = prescribedBy.trim().ifBlank { "My Clinician" }.take(80)
            require(cleanMed.length >= 2) { "Medication name must be at least 2 characters." }
            require(cleanDosage.isNotEmpty()) { "Dosage is required." }
            require(cleanFreq.isNotEmpty()) { "Frequency is required." }
            require(durationDays in 1..365) { "Duration must be between 1 and 365 days." }

            val encounterId = if (!existingEncounterId.isNullOrBlank()) {
                existingEncounterId
            } else {
                val encRef = db.collection("encounters").document()
                encRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "institutionId" to institutionId,
                        "patientId" to patient.id,
                        "patientName" to patient.fullName.take(80),
                        "clinicianName" to cleanPrescriber,
                        "clinicianRole" to StaffRole.CLINICIAN.name,
                        "visitType" to VisitType.MEDICATION_REVIEW.name,
                        "chiefComplaint" to "Patient-recorded clinician prescription",
                        "clinicianNote" to "Recorded by individual patient for daily adherence coordination.",
                        "patientSummary" to "Active prescription tracked in personal care program.",
                        "status" to EncounterStatus.SIGNED.name,
                        "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                        "releasedByName" to patient.fullName.take(80),
                        "signedAt" to FieldValue.serverTimestamp(),
                        "releasedAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                encRef.id
            }

            val rxRef = db.collection("prescriptions").document()
            path = rxRef.path
            rxRef.set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to institutionId,
                    "patientId" to patient.id,
                    "encounterId" to encounterId,
                    "medicationName" to cleanMed,
                    "dosage" to cleanDosage,
                    "frequency" to cleanFreq,
                    "durationDays" to durationDays,
                    "instructions" to cleanInstr,
                    "prescribedBy" to cleanPrescriber,
                    "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                    "releasedByName" to patient.fullName.take(80),
                    "releasedAt" to FieldValue.serverTimestamp(),
                    "activeFlag" to true,
                    "renewalStatus" to RenewalStatus.NONE.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patient.id,
                actorName = patient.fullName.take(80),
                actorRole = "PATIENT",
                actionType = "PRESCRIPTION_TRACKED",
                entityType = "PRESCRIPTION",
                entityId = rxRef.id,
                summary = "${patient.fullName} added existing clinician prescription: $cleanMed $cleanDosage"
            )
            Result.success(rxRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePrescriptionRenewal(
        prescription: Prescription,
        newStatus: RenewalStatus,
        actorName: String,
        actorRole: String,
        notifyClinicInbox: Boolean
    ): Result<Unit> {
        val path = "prescriptions/${prescription.id}"
        return try {
            val uid = requireUserId()
            db.collection("prescriptions").document(prescription.id).update(
                mapOf(
                    "renewalStatus" to newStatus.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            if (notifyClinicInbox && newStatus == RenewalStatus.REQUESTED) {
                val msgRef = db.collection("care_messages").document()
                msgRef.set(
                    mapOf(
                        "ownerId" to uid,
                        "memberUids" to listOf(uid),
                        "institutionId" to prescription.institutionId,
                        "patientId" to prescription.patientId,
                        "patientName" to actorName.take(80),
                        "senderType" to "PATIENT",
                        "senderName" to actorName.take(80),
                        "senderRole" to "PATIENT",
                        "body" to "Medication renewal request: ${prescription.medicationName} ${prescription.dosage} (${prescription.frequency}). Please confirm refill instructions or review visit.",
                        "inboxState" to InboxState.NEEDS_RESPONSE.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            appendAuditLog(
                uid = uid,
                institutionId = prescription.institutionId,
                patientId = prescription.patientId,
                actorName = actorName.take(80),
                actorRole = actorRole,
                actionType = if (newStatus == RenewalStatus.REQUESTED) "RENEWAL_REQUESTED" else "RENEWAL_UPDATED",
                entityType = "PRESCRIPTION",
                entityId = prescription.id,
                summary = "${prescription.medicationName} renewal status updated to ${newStatus.label}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- FOLLOW-UP TASKS ---

    suspend fun createFollowUpTask(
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
    ): Result<String> {
        var path = "follow_ups"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanInstr = instructions.trim().take(500)
            val safeAssigned = if (assignedRole == StaffRole.ADMIN) StaffRole.NURSE.name else assignedRole.name
            require(cleanTitle.length >= 2) { "Follow-up title must be at least 2 characters." }
            require(dueDateEpochMs > 0L) { "Due date must be valid." }

            val docRef = db.collection("follow_ups").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to institutionId,
                "patientId" to patientId,
                "patientName" to patientName.take(80),
                "encounterId" to encounterId?.takeIf { it.isNotBlank() },
                "title" to cleanTitle,
                "instructions" to cleanInstr,
                "assignedRole" to safeAssigned,
                "dueDateEpochMs" to dueDateEpochMs,
                "status" to FollowUpStatus.OPEN.name,
                "releaseState" to if (releaseToPatient) ReleaseState.RELEASED_TO_PATIENT.name else ReleaseState.INTERNAL_ONLY.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patientId,
                actorName = actorName,
                actorRole = actorRole.name,
                actionType = "FOLLOWUP_CREATED",
                entityType = "FOLLOW_UP",
                entityId = docRef.id,
                summary = "Created follow-up '$cleanTitle' for $patientName (assigned to $safeAssigned)"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFollowUpStatus(
        task: FollowUpTask,
        newStatus: FollowUpStatus,
        completionNote: String?,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "follow_ups/${task.id}"
        return try {
            val uid = requireUserId()
            val cleanActor = actorName.trim().ifBlank { "Staff" }.take(80)
            val updates = mutableMapOf<String, Any>(
                "status" to newStatus.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (newStatus == FollowUpStatus.COMPLETED) {
                updates["completionNote"] = (completionNote?.trim()?.take(500) ?: "Completed coordination follow-up")
                updates["completedByName"] = cleanActor
                updates["completedAt"] = FieldValue.serverTimestamp()
            }
            db.collection("follow_ups").document(task.id).update(updates).await()

            appendAuditLog(
                uid = uid,
                institutionId = task.institutionId,
                patientId = task.patientId,
                actorName = cleanActor,
                actorRole = actorRole.name,
                actionType = if (newStatus == FollowUpStatus.COMPLETED) "FOLLOWUP_COMPLETED" else "FOLLOWUP_UPDATED",
                entityType = "FOLLOW_UP",
                entityId = task.id,
                summary = "Updated follow-up '${task.title}' to ${newStatus.label}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun releaseFollowUpToPatient(
        task: FollowUpTask,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "follow_ups/${task.id}"
        return try {
            val uid = requireUserId()
            db.collection("follow_ups").document(task.id).update(
                mapOf(
                    "releaseState" to ReleaseState.RELEASED_TO_PATIENT.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = task.institutionId,
                patientId = task.patientId,
                actorName = actorName,
                actorRole = actorRole.name,
                actionType = "ITEM_RELEASED",
                entityType = "FOLLOW_UP",
                entityId = task.id,
                summary = "Released follow-up instruction '${task.title}' to Patient App"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- PATIENT MEDICATION LOGS & STAFF REVIEWS ---

    suspend fun logPatientMedication(
        prescription: Prescription,
        patientName: String,
        adherenceStatus: AdherenceStatus,
        patientNote: String
    ): Result<String> {
        var path = "medication_logs"
        return try {
            val uid = requireUserId()
            val cleanNote = patientNote.trim().take(300)
            val docRef = db.collection("medication_logs").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to prescription.institutionId,
                "patientId" to prescription.patientId,
                "patientName" to patientName.take(80),
                "prescriptionId" to prescription.id,
                "medicationName" to prescription.medicationName.take(100),
                "adherenceStatus" to adherenceStatus.name,
                "patientNote" to cleanNote,
                "reportedSource" to "PATIENT_REPORTED",
                "reviewState" to MedReviewState.PENDING_REVIEW.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            appendAuditLog(
                uid = uid,
                institutionId = prescription.institutionId,
                patientId = prescription.patientId,
                actorName = patientName.take(80),
                actorRole = "PATIENT",
                actionType = "MEDICATION_LOGGED",
                entityType = "MEDICATION_LOG",
                entityId = docRef.id,
                summary = "Patient logged ${prescription.medicationName} as ${adherenceStatus.label} (PATIENT_REPORTED)"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun reviewMedicationLog(
        log: MedicationLog,
        reviewNote: String,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "medication_logs/${log.id}"
        return try {
            val uid = requireUserId()
            val cleanActor = actorName.trim().ifBlank { "Staff" }.take(80)
            val cleanNote = reviewNote.trim().ifBlank { "Reviewed patient-reported intake." }.take(300)
            db.collection("medication_logs").document(log.id).update(
                mapOf(
                    "reviewState" to MedReviewState.REVIEWED.name,
                    "reviewedByName" to cleanActor,
                    "reviewNote" to cleanNote,
                    "reviewedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = log.institutionId,
                patientId = log.patientId,
                actorName = cleanActor,
                actorRole = actorRole.name,
                actionType = "MEDICATION_REVIEWED",
                entityType = "MEDICATION_LOG",
                entityId = log.id,
                summary = "Reviewed patient-reported ${log.medicationName} (${log.adherenceStatus}) for ${log.patientName}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CARE MESSAGES (PATIENT <-> CARE INBOX) ---

    suspend fun sendCareMessage(
        institutionId: String,
        patientId: String,
        patientName: String,
        fromPatient: Boolean,
        senderName: String,
        senderRole: String,
        body: String,
        replyToPatientMessageId: String? = null
    ): Result<String> {
        var path = "care_messages"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim().take(1000)
            require(cleanBody.isNotEmpty()) { "Message cannot be empty." }
            val safeRole = if (fromPatient) "PATIENT" else {
                if (senderRole in listOf("NURSE", "CLINICIAN", "PHARMACIST", "RECEPTIONIST")) senderRole else "NURSE"
            }

            val docRef = db.collection("care_messages").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to institutionId,
                "patientId" to patientId,
                "patientName" to patientName.take(80),
                "senderType" to if (fromPatient) "PATIENT" else "STAFF",
                "senderName" to senderName.trim().ifBlank { "Care Team" }.take(80),
                "senderRole" to safeRole,
                "body" to cleanBody,
                "inboxState" to if (fromPatient) InboxState.NEEDS_RESPONSE.name else InboxState.RESPONDED.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            if (!fromPatient && !replyToPatientMessageId.isNullOrBlank()) {
                db.collection("care_messages").document(replyToPatientMessageId).update(
                    mapOf(
                        "inboxState" to InboxState.RESPONDED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patientId,
                actorName = senderName.take(80),
                actorRole = if (fromPatient) "PATIENT" else senderRole,
                actionType = if (fromPatient) "MESSAGE_SENT" else "STAFF_REPLIED",
                entityType = "CARE_MESSAGE",
                entityId = docRef.id,
                summary = if (fromPatient) {
                    "$patientName sent coordination message to Care Inbox"
                } else {
                    "Staff sent authorised coordination reply to $patientName"
                }
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageResolved(
        message: CareMessage,
        actorName: String,
        actorRole: StaffRole
    ): Result<Unit> {
        val path = "care_messages/${message.id}"
        return try {
            val uid = requireUserId()
            db.collection("care_messages").document(message.id).update(
                mapOf(
                    "inboxState" to InboxState.RESOLVED.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = message.institutionId,
                patientId = message.patientId,
                actorName = actorName,
                actorRole = actorRole.name,
                actionType = "MESSAGE_RESOLVED",
                entityType = "CARE_MESSAGE",
                entityId = message.id,
                summary = "Marked care message for ${message.patientName} as resolved"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- APPOINTMENTS ---

    suspend fun scheduleAppointment(
        institutionId: String,
        patient: PatientRecord,
        clinicianName: String,
        reason: String,
        scheduledAtEpochMs: Long,
        actorName: String,
        actorRole: String,
        bookedBy: BookedBy = BookedBy.STAFF
    ): Result<String> {
        var path = "appointments"
        return try {
            val uid = requireUserId()
            val cleanReason = reason.trim().take(150)
            val cleanClinician = clinicianName.trim().ifBlank { "Clinician" }.take(80)
            require(cleanReason.length >= 2) { "Appointment reason must be at least 2 characters." }
            require(scheduledAtEpochMs > 0L) { "Appointment time must be valid." }

            val docRef = db.collection("appointments").document()
            path = docRef.path
            val payload = mapOf(
                "ownerId" to uid,
                "memberUids" to listOf(uid),
                "institutionId" to institutionId,
                "patientId" to patient.id,
                "patientName" to patient.fullName.take(80),
                "clinicianName" to cleanClinician,
                "reason" to cleanReason,
                "scheduledAtEpochMs" to scheduledAtEpochMs,
                "status" to AppointmentStatus.SCHEDULED.name,
                "patientConfirmed" to (bookedBy == BookedBy.PATIENT),
                "bookedBy" to bookedBy.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patient.id,
                actorName = actorName,
                actorRole = actorRole,
                actionType = "APPOINTMENT_SCHEDULED",
                entityType = "APPOINTMENT",
                entityId = docRef.id,
                summary = "${if (bookedBy == BookedBy.PATIENT) "Patient booked" else "Staff scheduled"} appointment for ${patient.fullName}: $cleanReason"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- CARE REMINDERS ---

    suspend fun createCareReminder(
        institutionId: String,
        patientId: String,
        patientName: String,
        title: String,
        category: ReminderCategory,
        timeLabel: String
    ): Result<String> {
        var path = "care_reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanTime = timeLabel.trim().ifBlank { "08:00 AM" }.take(40)
            require(cleanTitle.length >= 2) { "Reminder title must be at least 2 characters." }

            val docRef = db.collection("care_reminders").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "ownerId" to uid,
                    "memberUids" to listOf(uid),
                    "institutionId" to institutionId,
                    "patientId" to patientId,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "timeLabel" to cleanTime,
                    "enabledFlag" to true,
                    "completedToday" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = institutionId,
                patientId = patientId,
                actorName = patientName.take(80),
                actorRole = "PATIENT",
                actionType = "REMINDER_CREATED",
                entityType = "CARE_REMINDER",
                entityId = docRef.id,
                summary = "Added ${category.label.lowercase()} reminder: $cleanTitle ($cleanTime)"
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCareReminder(
        reminder: CareReminder,
        enabledFlag: Boolean,
        completedToday: Boolean
    ): Result<Unit> {
        val path = "care_reminders/${reminder.id}"
        return try {
            requireUserId()
            db.collection("care_reminders").document(reminder.id).update(
                mapOf(
                    "enabledFlag" to enabledFlag,
                    "completedToday" to completedToday,
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun deleteCareReminder(reminder: CareReminder): Result<Unit> {
        val path = "care_reminders/${reminder.id}"
        return try {
            requireUserId()
            db.collection("care_reminders").document(reminder.id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAppointmentStatus(
        appointment: Appointment,
        newStatus: AppointmentStatus,
        patientConfirmed: Boolean,
        actorName: String,
        actorRole: String
    ): Result<Unit> {
        val path = "appointments/${appointment.id}"
        return try {
            val uid = requireUserId()
            db.collection("appointments").document(appointment.id).update(
                mapOf(
                    "status" to newStatus.name,
                    "patientConfirmed" to patientConfirmed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            appendAuditLog(
                uid = uid,
                institutionId = appointment.institutionId,
                patientId = appointment.patientId,
                actorName = actorName.take(80),
                actorRole = actorRole,
                actionType = "APPOINTMENT_UPDATED",
                entityType = "APPOINTMENT",
                entityId = appointment.id,
                summary = "Appointment for ${appointment.patientName} updated to ${newStatus.label}"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- APPEND-ONLY AUDIT LOG HELPER ---

    private suspend fun appendAuditLog(
        uid: String,
        institutionId: String,
        patientId: String?,
        actorName: String,
        actorRole: String,
        actionType: String,
        entityType: String,
        entityId: String,
        summary: String
    ) {
        val docRef = db.collection("audit_logs").document()
        val payload = mapOf(
            "ownerId" to uid,
            "memberUids" to listOf(uid),
            "institutionId" to institutionId,
            "patientId" to patientId?.takeIf { it.isNotBlank() },
            "actorName" to actorName.trim().ifBlank { "Staff" }.take(80),
            "actorRole" to actorRole,
            "actionType" to actionType.take(60),
            "entityType" to entityType.take(40),
            "entityId" to entityId.take(128),
            "summary" to summary.trim().take(300),
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        docRef.set(payload).await()
    }
}
