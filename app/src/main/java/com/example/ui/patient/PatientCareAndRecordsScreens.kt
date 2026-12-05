package com.example.ui.patient

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdherenceStatus
import com.example.data.model.CareReminder
import com.example.data.model.MedReviewState
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
import com.example.data.model.ReminderCategory
import com.example.data.model.RenewalStatus
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.NonEmergencyBanner
import com.example.ui.components.StatusPill
import com.example.ui.state.AdherenceAnalytics
import com.example.ui.state.DayAdherenceState
import com.example.ui.state.MedPlusWorkspaceData
import com.example.ui.theme.AmberAttention
import com.example.ui.theme.AmberAttentionBg

@Composable
fun PatientRecordsSectionList(data: MedPlusWorkspaceData) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No patient profile selected",
            subtitle = "Released health records will appear here."
        )
        return
    }

    // STRICT RELEASE GATE: Show ONLY records explicitly released to patient!
    val releasedEncounters = data.encounters.filter {
        it.patientId == activePatient.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name
    }
    val releasedFollowUps = data.followUps.filter {
        it.patientId == activePatient.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            NonEmergencyBanner(text = stringResource(R.string.patient_honesty_notice))
        }

        if (releasedFollowUps.isNotEmpty()) {
            item {
                Text("Care Team Follow-Up Checkpoints (${releasedFollowUps.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(releasedFollowUps, key = { "fu_${it.id}" }) { fu ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(fu.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(fu.instructions, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Target date: ${DateFormatters.formatEpochDate(fu.dueDateEpochMs)} • Status: ${fu.status.replace("_", " ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        item {
            Text("Released Visit Records (${releasedEncounters.size})", style = MaterialTheme.typography.titleMedium)
        }

        if (releasedEncounters.isEmpty()) {
            item {
                EmptyQueueView(
                    title = "No released records yet",
                    subtitle = "Your clinician or nurse will release your visit summary and prescriptions once reviewed."
                )
            }
        } else {
            items(releasedEncounters, key = { it.id }) { encounter ->
                val releasedRx = data.prescriptions.filter {
                    it.encounterId == encounter.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name
                }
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
                            Text(
                                text = DateFormatters.formatTimestamp(encounter.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.VerifiedUser,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    "Released",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                        }

                        Text(encounter.chiefComplaint, style = MaterialTheme.typography.titleMedium)
                        Text(
                            encounter.patientSummary.ifBlank { "Visit completed with ${encounter.clinicianName}." },
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            "Clinician: ${encounter.clinicianName} • Released by ${encounter.releasedByName ?: "Care Team"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (releasedRx.isNotEmpty()) {
                            HorizontalDivider()
                            Text("Released Prescriptions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            releasedRx.forEach { rx ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(10.dp)) {
                                        Text("${rx.medicationName} • ${rx.dosage}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text("${rx.frequency} for ${rx.durationDays} days — ${rx.instructions}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatientCareScreen(
    data: MedPlusWorkspaceData,
    onLogMedication: (Prescription, AdherenceStatus, String) -> Unit,
    onAddPrescribedMed: (name: String, dosage: String, frequency: String, days: Long, instructions: String, prescriber: String) -> Unit,
    onRequestRenewal: (Prescription) -> Unit,
    onCreateReminder: (title: String, category: ReminderCategory, timeLabel: String) -> Unit,
    onToggleReminderCompleted: (CareReminder) -> Unit,
    onToggleReminderEnabled: (CareReminder) -> Unit,
    onDeleteReminder: (CareReminder) -> Unit,
    isMutating: Boolean
) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No care plan linked",
            subtitle = "Your medication program and reminders will appear once your profile is active."
        )
        return
    }

    val releasedPrescriptions = data.prescriptions.filter {
        it.patientId == activePatient.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name
    }
    val myMedLogs = data.medicationLogs.filter { it.patientId == activePatient.id }
    val myReminders = data.careReminders.filter { it.patientId == activePatient.id }
    val streakDays = AdherenceAnalytics.computeNoSkipStreakDays(myMedLogs)
    val last7Days = AdherenceAnalytics.computeLast7Days(myMedLogs)
    val renewalAlerts = AdherenceAnalytics.computeRenewalAlerts(releasedPrescriptions)

    var loggingPrescription by remember { mutableStateOf<Prescription?>(null) }
    var showAddMedDialog by remember { mutableStateOf(false) }
    var showAddReminderDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Streak Summary Header Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Color.White)
                        }
                        Column {
                            Text(
                                text = "No-Skip Streak: $streakDays Days",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Zero missed doses across consecutive calendar days",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7Days.forEach { slot ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (slot.state) {
                                                DayAdherenceState.TAKEN -> MaterialTheme.colorScheme.tertiary
                                                DayAdherenceState.SKIPPED -> MaterialTheme.colorScheme.errorContainer
                                                DayAdherenceState.NONE -> MaterialTheme.colorScheme.surface
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (slot.state == DayAdherenceState.TAKEN) {
                                        Icon(Icons.Default.Check, contentDescription = "Taken", tint = Color.White, modifier = Modifier.size(16.dp))
                                    }
                                }
                                Text(slot.dayShort, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Medication Renewal Alerts
        if (renewalAlerts.isNotEmpty()) {
            item {
                Text("Renewal Alerts (${renewalAlerts.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(renewalAlerts, key = { "prog_alert_${it.prescription.id}" }) { alert ->
                Surface(
                    color = AmberAttentionBg,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = AmberAttention)
                            Column {
                                Text(
                                    "${alert.prescription.medicationName} ${alert.prescription.dosage}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    when (alert.status) {
                                        RenewalStatus.REQUESTED -> "Renewal requested — awaiting clinic reply"
                                        RenewalStatus.APPROVED -> "Refill approved by clinic"
                                        RenewalStatus.NONE -> "~${alert.daysRemaining} days left — request clinic refill"
                                    },
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                        if (alert.status == RenewalStatus.NONE) {
                            Button(
                                onClick = { onRequestRenewal(alert.prescription) },
                                enabled = !isMutating,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberAttention),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Renew", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Medication Taking Program
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Medication Program (${releasedPrescriptions.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(
                    onClick = { showAddMedDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_prescribed_med_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Rx")
                }
            }
        }

        if (releasedPrescriptions.isEmpty()) {
            item {
                EmptyQueueView(
                    title = "No medications in program",
                    subtitle = "Released prescriptions from your clinic or existing clinician scripts you add appear here."
                )
            }
        } else {
            items(releasedPrescriptions, key = { it.id }) { rx ->
                val renewalState = RenewalStatus.fromRaw(rx.renewalStatus)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(18.dp)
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Medication, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("${rx.medicationName} ${rx.dosage}", style = MaterialTheme.typography.titleMedium)
                            }
                            StatusPill(
                                text = when (renewalState) {
                                    RenewalStatus.REQUESTED -> "RENEWAL REQUESTED"
                                    RenewalStatus.APPROVED -> "REFILL APPROVED"
                                    RenewalStatus.NONE -> if (rx.activeFlag) "ACTIVE" else "COMPLETED"
                                },
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text("${rx.frequency} • ${rx.durationDays} days • Prescribed by ${rx.prescribedBy}", style = MaterialTheme.typography.bodySmall)
                        if (rx.instructions.isNotBlank()) {
                            Text(rx.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { loggingPrescription = rx },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("open_med_log_${rx.medicationName}")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log Dose")
                            }
                            if (renewalState == RenewalStatus.NONE && rx.activeFlag) {
                                OutlinedButton(
                                    onClick = { onRequestRenewal(rx) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Request Refill")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Reminders & Checkups Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Care Reminders (${myReminders.size})", style = MaterialTheme.typography.titleLarge)
                OutlinedButton(
                    onClick = { showAddReminderDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("add_care_reminder_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Reminder")
                }
            }
        }

        if (myReminders.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Add daily medication, checkup, diet, or movement reminders to stay consistent between visits.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(myReminders, key = { it.id }) { rem ->
                val cat = ReminderCategory.fromRaw(rem.category)
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(
                            checked = rem.completedToday,
                            onCheckedChange = { onToggleReminderCompleted(rem) },
                            modifier = Modifier.testTag("reminder_check_${rem.id}")
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rem.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${cat.label} • ${rem.timeLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = rem.enabledFlag,
                            onCheckedChange = { onToggleReminderEnabled(rem) }
                        )
                        IconButton(onClick = { onDeleteReminder(rem) }) {
                            Icon(
                                Icons.Default.DeleteOutline,
                                contentDescription = "Remove reminder",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Logged Doses History
        if (myMedLogs.isNotEmpty()) {
            item {
                Text("Logged Doses (${myMedLogs.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(myMedLogs.take(10), key = { it.id }) { log ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("${log.medicationName} — ${log.adherenceStatus}", style = MaterialTheme.typography.titleSmall)
                            StatusPill(
                                text = if (log.reviewState == MedReviewState.REVIEWED.name) "STAFF REVIEWED" else "PATIENT_REPORTED",
                                containerColor = if (log.reviewState == MedReviewState.REVIEWED.name) {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.secondaryContainer
                                },
                                contentColor = if (log.reviewState == MedReviewState.REVIEWED.name) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                }
                            )
                        }
                        if (log.patientNote.isNotBlank()) {
                            Text(log.patientNote, style = MaterialTheme.typography.bodySmall)
                        }
                        if (!log.reviewNote.isNullOrBlank()) {
                            Text(
                                "Care team note (${log.reviewedByName ?: "Staff"}): ${log.reviewNote}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        Text(
                            DateFormatters.formatTimestamp(log.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }

    // Log Dose Dialog
    loggingPrescription?.let { rx ->
        var status by remember { mutableStateOf(AdherenceStatus.TAKEN) }
        var note by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { loggingPrescription = null },
            title = { Text("Log ${rx.medicationName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Recorded as patient-reported adherence for your No-Skip Streak & clinic team.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AdherenceStatus.entries.forEach { option ->
                            FilterChip(
                                selected = status == option,
                                onClick = { status = option },
                                label = { Text(option.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text("Note for care team (Optional)") },
                        placeholder = { Text("e.g. Taken after breakfast") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLogMedication(rx, status, note)
                        loggingPrescription = null
                    },
                    enabled = !isMutating,
                    modifier = Modifier.testTag("confirm_log_medication_button")
                ) {
                    Text("Submit Log")
                }
            },
            dismissButton = { TextButton(onClick = { loggingPrescription = null }) { Text("Cancel") } }
        )
    }

    // Add Clinician-Prescribed Med Dialog
    if (showAddMedDialog) {
        var name by remember { mutableStateOf("") }
        var dosage by remember { mutableStateOf("500 mg") }
        var frequency by remember { mutableStateOf("Once daily (Morning)") }
        var daysText by remember { mutableStateOf("30") }
        var instructions by remember { mutableStateOf("Take after a meal.") }
        var prescriber by remember { mutableStateOf("Dr. Wanjiku Mwangi") }
        AlertDialog(
            onDismissRequest = { showAddMedDialog = false },
            title = { Text("Track Clinician Prescription") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Record an existing prescription issued by your clinician so you can track streaks and refill alerts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Medication Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = dosage, onValueChange = { dosage = it }, label = { Text("Dosage") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = daysText, onValueChange = { daysText = it.filter { c -> c.isDigit() }.take(3) }, label = { Text("Days") }, singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    OutlinedTextField(value = frequency, onValueChange = { frequency = it }, label = { Text("Frequency") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = instructions, onValueChange = { instructions = it }, label = { Text("Instructions") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = prescriber, onValueChange = { prescriber = it }, label = { Text("Prescribing Clinician") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddPrescribedMed(
                            name,
                            dosage,
                            frequency,
                            daysText.toLongOrNull()?.coerceIn(1L, 365L) ?: 30L,
                            instructions,
                            prescriber
                        )
                        showAddMedDialog = false
                    },
                    enabled = !isMutating && name.trim().length >= 2 && dosage.trim().isNotEmpty()
                ) {
                    Text("Save to Program")
                }
            },
            dismissButton = { TextButton(onClick = { showAddMedDialog = false }) { Text("Cancel") } }
        )
    }

    // Add Reminder Dialog
    if (showAddReminderDialog) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf(ReminderCategory.MEDICATION) }
        var timeLabel by remember { mutableStateOf("08:00 AM") }
        val timeChips = listOf("07:30 AM", "08:00 AM", "01:00 PM", "06:30 PM", "Weekly", "Monthly")

        AlertDialog(
            onDismissRequest = { showAddReminderDialog = false },
            title = { Text("New Care Reminder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ReminderCategory.entries.forEach { cat ->
                            FilterChip(
                                selected = category == cat,
                                onClick = { category = cat },
                                label = { Text(cat.label) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Reminder Title") },
                        placeholder = { Text("e.g. Evening Metformin 500mg or HbA1c Check") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reminder_title_input")
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        timeChips.forEach { chip ->
                            FilterChip(
                                selected = timeLabel == chip,
                                onClick = { timeLabel = chip },
                                label = { Text(chip) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateReminder(title, category, timeLabel)
                        showAddReminderDialog = false
                    },
                    enabled = !isMutating && title.trim().length >= 2,
                    modifier = Modifier.testTag("save_reminder_button")
                ) {
                    Text("Add Reminder")
                }
            },
            dismissButton = { TextButton(onClick = { showAddReminderDialog = false }) { Text("Cancel") } }
        )
    }
}
