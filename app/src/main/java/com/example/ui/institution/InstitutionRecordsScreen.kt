package com.example.ui.institution

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.Encounter
import com.example.data.model.EncounterStatus
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
import com.example.data.model.StaffRole
import com.example.data.model.VisitType
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.ReleaseStatePill
import com.example.ui.components.StatusPill
import com.example.ui.state.MedPlusWorkspaceData

@Composable
fun InstitutionRecordsScreen(
    data: MedPlusWorkspaceData,
    selectedEncounterId: String?,
    onSelectEncounter: (String?) -> Unit,
    showNewEncounterDialog: Boolean,
    initialPatientForEncounter: PatientRecord?,
    onShowNewEncounterDialog: (Boolean) -> Unit,
    onCreateEncounter: (
        patient: PatientRecord,
        visitType: VisitType,
        chiefComplaint: String,
        clinicianNote: String,
        patientSummary: String,
        signImmediately: Boolean
    ) -> Unit,
    onSignEncounter: (Encounter, String) -> Unit,
    onReleaseEncounter: (Encounter, String) -> Unit,
    onIssuePrescription: (
        encounter: Encounter,
        medicationName: String,
        dosage: String,
        frequency: String,
        durationDays: Long,
        instructions: String
    ) -> Unit,
    onReleasePrescription: (Prescription) -> Unit,
    onCreateFollowUpFromEncounter: (
        encounter: Encounter,
        title: String,
        instructions: String,
        assignedRole: StaffRole,
        dueInDays: Int,
        releaseToPatient: Boolean
    ) -> Unit,
    isMutating: Boolean
) {
    val selectedEncounter = data.encounters.firstOrNull { it.id == selectedEncounterId }

    if (selectedEncounter != null) {
        BackHandler { onSelectEncounter(null) }
        EncounterDetailScreen(
            encounter = selectedEncounter,
            prescriptions = data.prescriptions.filter { it.encounterId == selectedEncounter.id },
            followUps = data.followUps.filter { it.encounterId == selectedEncounter.id },
            isMutating = isMutating,
            onBack = { onSelectEncounter(null) },
            onSign = { summary -> onSignEncounter(selectedEncounter, summary) },
            onReleaseEncounter = { summary -> onReleaseEncounter(selectedEncounter, summary) },
            onIssuePrescription = { med, dose, freq, days, instr ->
                onIssuePrescription(selectedEncounter, med, dose, freq, days, instr)
            },
            onReleasePrescription = onReleasePrescription,
            onAddFollowUp = { title, instr, role, days, release ->
                onCreateFollowUpFromEncounter(selectedEncounter, title, instr, role, days, release)
            }
        )
    } else {
        Scaffold(
            floatingActionButton = {
                if (data.patients.isNotEmpty()) {
                    FloatingActionButton(
                        onClick = { onShowNewEncounterDialog(true) },
                        containerColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("new_encounter_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = "New encounter")
                    }
                }
            }
        ) { innerPadding ->
            if (data.encounters.isEmpty()) {
                EmptyQueueView(
                    title = "No medical encounters yet",
                    subtitle = if (data.patients.isEmpty()) {
                        "Register a patient first, then create an append-only consultation encounter."
                    } else {
                        "Create an encounter to record clinician notes, author prescriptions, and release summaries to the Patient App."
                    },
                    actionLabel = if (data.patients.isNotEmpty()) "Create Encounter" else null,
                    onAction = if (data.patients.isNotEmpty()) { { onShowNewEncounterDialog(true) } } else null,
                    modifier = Modifier.padding(innerPadding)
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text(
                            "Append-Only Encounters (${data.encounters.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                    items(data.encounters, key = { it.id }) { encounter ->
                        val rxCount = data.prescriptions.count { it.encounterId == encounter.id }
                        EncounterListCard(
                            encounter = encounter,
                            rxCount = rxCount,
                            onClick = { onSelectEncounter(encounter.id) }
                        )
                    }
                }
            }
        }
    }

    if (showNewEncounterDialog && data.patients.isNotEmpty()) {
        NewEncounterDialog(
            patients = data.patients,
            initialPatient = initialPatientForEncounter ?: data.patients.first(),
            isMutating = isMutating,
            onDismiss = { onShowNewEncounterDialog(false) },
            onCreate = { patient, visitType, complaint, note, summary, signNow ->
                onCreateEncounter(patient, visitType, complaint, note, summary, signNow)
                onShowNewEncounterDialog(false)
            }
        )
    }
}

@Composable
private fun EncounterListCard(
    encounter: Encounter,
    rxCount: Int,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(18.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = encounter.patientName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StatusPill(
                        text = encounter.status,
                        containerColor = if (encounter.status == EncounterStatus.SIGNED.name) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        contentColor = if (encounter.status == EncounterStatus.SIGNED.name) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                    ReleaseStatePill(encounter.releaseState)
                }
            }
            Text(
                text = encounter.chiefComplaint,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${VisitType.fromRaw(encounter.visitType).label} • ${encounter.clinicianName} • $rxCount Rx • ${DateFormatters.formatTimestamp(encounter.createdAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun EncounterDetailScreen(
    encounter: Encounter,
    prescriptions: List<Prescription>,
    followUps: List<com.example.data.model.FollowUpTask>,
    isMutating: Boolean,
    onBack: () -> Unit,
    onSign: (String) -> Unit,
    onReleaseEncounter: (String) -> Unit,
    onIssuePrescription: (String, String, String, Long, String) -> Unit,
    onReleasePrescription: (Prescription) -> Unit,
    onAddFollowUp: (String, String, StaffRole, Int, Boolean) -> Unit
) {
    var patientSummaryDraft by remember(encounter.id, encounter.patientSummary) {
        mutableStateOf(encounter.patientSummary)
    }
    var showAddRxDialog by remember { mutableStateOf(false) }
    var showAddFollowUpDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(encounter.patientName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${VisitType.fromRaw(encounter.visitType).label} • ${DateFormatters.formatTimestamp(encounter.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Immutable Clinical Note Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                            Text("Append-Only Clinical Record", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                        ReleaseStatePill(encounter.releaseState)
                    }
                    Text(encounter.chiefComplaint, style = MaterialTheme.typography.titleMedium)
                    Text(encounter.clinicianNote, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Authored by ${encounter.clinicianName} (${encounter.status})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Step 1/2/3 Gate: Clinician Sign-Off & Nurse Explicit Release
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (encounter.releaseState == ReleaseState.RELEASED_TO_PATIENT.name) {
                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f)
                    }
                ),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (encounter.status == EncounterStatus.DRAFT.name) {
                            "Step 1: Clinician Note Sign-Off"
                        } else if (encounter.releaseState == ReleaseState.INTERNAL_ONLY.name) {
                            "Step 2: Explicit Patient Release Gate"
                        } else {
                            "Released to Patient App"
                        },
                        style = MaterialTheme.typography.titleMedium
                    )

                    if (encounter.releaseState == ReleaseState.INTERNAL_ONLY.name) {
                        OutlinedTextField(
                            value = patientSummaryDraft,
                            onValueChange = { patientSummaryDraft = it },
                            label = { Text("Patient-Friendly Care Summary (Released only when approved)") },
                            minLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("patient_summary_input")
                        )
                    } else {
                        Text(
                            text = encounter.patientSummary.ifBlank { "Visit summary released." },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Released by ${encounter.releasedByName ?: "Staff"} • ${DateFormatters.formatTimestamp(encounter.releasedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }

                    if (encounter.status == EncounterStatus.DRAFT.name) {
                        Button(
                            onClick = { onSign(patientSummaryDraft) },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_encounter_button")
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Sign Clinical Note (Keep Internal)")
                        }
                    } else if (encounter.releaseState == ReleaseState.INTERNAL_ONLY.name) {
                        Button(
                            onClick = { onReleaseEncounter(patientSummaryDraft) },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("release_encounter_button")
                        ) {
                            Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Release Summary to Patient App")
                        }
                    }
                }
            }
        }

        // Prescriptions Section (Clinician-authored, individually releasable)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Prescriptions (${prescriptions.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showAddRxDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("issue_prescription_button")
                ) {
                    Icon(Icons.Default.Medication, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Issue Rx")
                }
            }
        }

        if (prescriptions.isEmpty()) {
            item {
                Text(
                    "No clinician prescriptions attached to this encounter.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(prescriptions, key = { it.id }) { rx ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${rx.medicationName} • ${rx.dosage}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            ReleaseStatePill(rx.releaseState)
                        }
                        Text("${rx.frequency} for ${rx.durationDays} days", style = MaterialTheme.typography.bodySmall)
                        if (rx.instructions.isNotBlank()) {
                            Text(rx.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (rx.releaseState == ReleaseState.INTERNAL_ONLY.name) {
                            HorizontalDivider()
                            Button(
                                onClick = { onReleasePrescription(rx) },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("release_rx_${rx.medicationName}")
                            ) {
                                Text("Release Prescription to Patient")
                            }
                        }
                    }
                }
            }
        }

        // Follow-Up Tasks Linked to Encounter
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Follow-up Tasks (${followUps.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { showAddFollowUpDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("add_followup_button")
                ) {
                    Icon(Icons.Default.TaskAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Follow-up")
                }
            }
        }
        items(followUps, key = { it.id }) { fu ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fu.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${StaffRole.fromRaw(fu.assignedRole).label} • Due ${DateFormatters.formatEpochDate(fu.dueDateEpochMs)} • ${fu.status}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    ReleaseStatePill(fu.releaseState)
                }
            }
        }
    }

    if (showAddRxDialog) {
        IssuePrescriptionDialog(
            isMutating = isMutating,
            onDismiss = { showAddRxDialog = false },
            onIssue = { med, dose, freq, days, instr ->
                onIssuePrescription(med, dose, freq, days, instr)
                showAddRxDialog = false
            }
        )
    }

    if (showAddFollowUpDialog) {
        CreateFollowUpDialog(
            isMutating = isMutating,
            onDismiss = { showAddFollowUpDialog = false },
            onCreate = { title, instr, role, days, release ->
                onAddFollowUp(title, instr, role, days, release)
                showAddFollowUpDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewEncounterDialog(
    patients: List<PatientRecord>,
    initialPatient: PatientRecord,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (PatientRecord, VisitType, String, String, String, Boolean) -> Unit
) {
    var selectedPatient by remember { mutableStateOf(initialPatient) }
    var visitType by remember { mutableStateOf(VisitType.CHRONIC_FOLLOW_UP) }
    var complaint by remember { mutableStateOf("") }
    var clinicianNote by remember { mutableStateOf("") }
    var patientSummary by remember { mutableStateOf("") }
    var signImmediately by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Encounter") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Patient", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    patients.forEach { pat ->
                        FilterChip(
                            selected = selectedPatient.id == pat.id,
                            onClick = { selectedPatient = pat },
                            label = { Text(pat.fullName) }
                        )
                    }
                }
                Text("Visit Type", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    VisitType.entries.forEach { type ->
                        FilterChip(
                            selected = visitType == type,
                            onClick = { visitType = type },
                            label = { Text(type.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = complaint,
                    onValueChange = { complaint = it },
                    label = { Text("Visit Reason / Chief Complaint") },
                    placeholder = { Text("e.g. Hypertension & glucose review") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encounter_complaint_input")
                )
                OutlinedTextField(
                    value = clinicianNote,
                    onValueChange = { clinicianNote = it },
                    label = { Text("Clinician Note (Append-only)") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("encounter_note_input")
                )
                OutlinedTextField(
                    value = patientSummary,
                    onValueChange = { patientSummary = it },
                    label = { Text("Patient Summary Draft (Released only after approval)") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { signImmediately = !signImmediately }
                ) {
                    Checkbox(checked = signImmediately, onCheckedChange = { signImmediately = it })
                    Text("Sign note immediately (remains internal until released)", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCreate(selectedPatient, visitType, complaint, clinicianNote, patientSummary, signImmediately)
                },
                enabled = !isMutating && complaint.trim().length >= 2 && clinicianNote.trim().length >= 2,
                modifier = Modifier.testTag("save_encounter_button")
            ) {
                Text(if (signImmediately) "Create & Sign" else "Save Draft")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun IssuePrescriptionDialog(
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onIssue: (String, String, String, Long, String) -> Unit
) {
    var medName by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var frequency by remember { mutableStateOf("Once daily") }
    var durationText by remember { mutableStateOf("30") }
    var instructions by remember { mutableStateOf("Take after breakfast with water.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Clinician Prescription") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "Med+ records prescriptions authored by an authorised clinician. It never generates prescriptions.",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                OutlinedTextField(
                    value = medName,
                    onValueChange = { medName = it },
                    label = { Text("Medication Name") },
                    placeholder = { Text("e.g. Amlodipine") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rx_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dosage,
                        onValueChange = { dosage = it },
                        label = { Text("Dosage") },
                        placeholder = { Text("5 mg") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rx_dosage_input")
                    )
                    OutlinedTextField(
                        value = durationText,
                        onValueChange = { durationText = it.filter { c -> c.isDigit() }.take(3) },
                        label = { Text("Days") },
                        singleLine = true,
                        modifier = Modifier.weight(0.7f)
                    )
                }
                OutlinedTextField(
                    value = frequency,
                    onValueChange = { frequency = it },
                    label = { Text("Frequency") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Care Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val days = durationText.toLongOrNull()?.coerceIn(1L, 365L) ?: 30L
                    onIssue(medName, dosage, frequency, days, instructions)
                },
                enabled = !isMutating && medName.trim().length >= 2 && dosage.isNotBlank() && frequency.isNotBlank(),
                modifier = Modifier.testTag("save_rx_button")
            ) {
                Text("Issue Prescription")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateFollowUpDialog(
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, StaffRole, Int, Boolean) -> Unit
) {
    var title by remember { mutableStateOf("7-day chronic care check-in call") }
    var instructions by remember { mutableStateOf("Check medication tolerance and home readings.") }
    var assignedRole by remember { mutableStateOf(StaffRole.NURSE) }
    var dueInDays by remember { mutableStateOf(7) }
    var releaseToPatient by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Follow-up Task") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Follow-up Task") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Coordination Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Assign to Role", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(StaffRole.NURSE, StaffRole.CLINICIAN, StaffRole.PHARMACIST, StaffRole.RECEPTIONIST).forEach { role ->
                        FilterChip(
                            selected = assignedRole == role,
                            onClick = { assignedRole = role },
                            label = { Text(role.label) }
                        )
                    }
                }
                Text("Due In", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = dueInDays == days,
                            onClick = { dueInDays = days },
                            label = { Text("${days}d") }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { releaseToPatient = !releaseToPatient }
                ) {
                    Checkbox(checked = releaseToPatient, onCheckedChange = { releaseToPatient = it })
                    Text("Show follow-up reminder in Patient App", style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, instructions, assignedRole, dueInDays, releaseToPatient) },
                enabled = !isMutating && title.trim().length >= 2,
                modifier = Modifier.testTag("save_followup_button")
            ) {
                Text("Create Task")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
