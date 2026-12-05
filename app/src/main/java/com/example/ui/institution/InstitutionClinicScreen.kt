package com.example.ui.institution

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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSurface
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.AuditLogEntry
import com.example.data.model.FacilityTier
import com.example.data.model.Institution
import com.example.data.model.PatientRecord
import com.example.data.model.StaffRole
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.StatusPill
import com.example.ui.state.MedPlusWorkspaceData

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InstitutionClinicScreen(
    data: MedPlusWorkspaceData,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onScheduleAppointment: (PatientRecord, String, String, Int) -> Unit,
    onUpdateAppointmentStatus: (Appointment, AppointmentStatus) -> Unit,
    onSaveInstitution: (String, String, FacilityTier, Long, String, String?) -> Unit,
    onSwitchRole: (StaffRole) -> Unit,
    onSwitchSurface: (AppSurface) -> Unit,
    onSignOut: () -> Unit,
    isMutating: Boolean
) {
    val subTabs = listOf("Appointments", "Audit Trail", "Institution", "Settings")

    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryScrollableTabRow(selectedTabIndex = selectedSubTab, edgePadding = 12.dp) {
            subTabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedSubTab == index,
                    onClick = { onSelectSubTab(index) },
                    text = { Text(title) }
                )
            }
        }

        when (selectedSubTab) {
            0 -> AppointmentsTab(
                appointments = data.appointments,
                patients = data.patients,
                defaultClinician = data.userAccount?.displayName ?: "Dr. Mwangi",
                isMutating = isMutating,
                onSchedule = onScheduleAppointment,
                onUpdateStatus = onUpdateAppointmentStatus
            )
            1 -> AuditTrailTab(auditLogs = data.auditLogs)
            2 -> InstitutionProfileTab(
                institution = data.activeInstitution,
                isMutating = isMutating,
                onSave = onSaveInstitution
            )
            else -> SettingsTab(
                data = data,
                onSwitchRole = onSwitchRole,
                onSwitchSurface = onSwitchSurface,
                onSignOut = onSignOut
            )
        }
    }
}

@Composable
private fun AppointmentsTab(
    appointments: List<Appointment>,
    patients: List<PatientRecord>,
    defaultClinician: String,
    isMutating: Boolean,
    onSchedule: (PatientRecord, String, String, Int) -> Unit,
    onUpdateStatus: (Appointment, AppointmentStatus) -> Unit
) {
    var showScheduleDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (patients.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Button(
                    onClick = { showScheduleDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("schedule_appointment_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Schedule Appointment")
                }
            }
        }

        if (appointments.isEmpty()) {
            EmptyQueueView(
                title = "No appointments scheduled",
                subtitle = if (patients.isEmpty()) "Register a patient first to schedule a follow-up visit." else "Schedule a chronic care follow-up appointment."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(appointments, key = { it.id }) { appt ->
                    val terminal = appt.status == AppointmentStatus.COMPLETED.name ||
                        appt.status == AppointmentStatus.CANCELLED.name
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
                                Text(appt.patientName, style = MaterialTheme.typography.titleMedium)
                                StatusPill(
                                    text = appt.status.replace("_", " "),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(appt.reason, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "${DateFormatters.formatEpochDateTime(appt.scheduledAtEpochMs)} • ${appt.clinicianName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (appt.patientConfirmed) {
                                Text(
                                    "Confirmed by patient",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            if (!terminal) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (appt.status == AppointmentStatus.SCHEDULED.name || appt.status == AppointmentStatus.CONFIRMED.name) {
                                        OutlinedButton(
                                            onClick = { onUpdateStatus(appt, AppointmentStatus.CHECKED_IN) },
                                            enabled = !isMutating,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Check In")
                                        }
                                    }
                                    Button(
                                        onClick = { onUpdateStatus(appt, AppointmentStatus.COMPLETED) },
                                        enabled = !isMutating,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("Complete")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showScheduleDialog && patients.isNotEmpty()) {
        ScheduleAppointmentDialog(
            patients = patients,
            defaultClinician = defaultClinician,
            isMutating = isMutating,
            onDismiss = { showScheduleDialog = false },
            onSchedule = { pat, clinician, reason, days ->
                onSchedule(pat, clinician, reason, days)
                showScheduleDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScheduleAppointmentDialog(
    patients: List<PatientRecord>,
    defaultClinician: String,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSchedule: (PatientRecord, String, String, Int) -> Unit
) {
    var selectedPatient by remember { mutableStateOf(patients.first()) }
    var clinician by remember { mutableStateOf(defaultClinician) }
    var reason by remember { mutableStateOf("Chronic care follow-up review") }
    var daysAhead by remember { mutableStateOf(14) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Schedule Appointment") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    patients.forEach { pat ->
                        FilterChip(
                            selected = selectedPatient.id == pat.id,
                            onClick = { selectedPatient = pat },
                            label = { Text(pat.fullName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = clinician,
                    onValueChange = { clinician = it },
                    label = { Text("Clinician / Nurse") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Visit Reason") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Schedule in", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(3, 7, 14, 30).forEach { days ->
                        FilterChip(
                            selected = daysAhead == days,
                            onClick = { daysAhead = days },
                            label = { Text("${days}d") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSchedule(selectedPatient, clinician, reason, daysAhead) },
                enabled = !isMutating && reason.trim().length >= 2 && clinician.trim().length >= 2
            ) {
                Text("Schedule")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun AuditTrailTab(auditLogs: List<AuditLogEntry>) {
    if (auditLogs.isEmpty()) {
        EmptyQueueView(
            title = "Append-Only Audit Trail",
            subtitle = "Every coordination action across encounters, releases, prescriptions, messages, and follow-ups is permanently logged here."
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            "Immutable append-only audit log (${auditLogs.size} events). Updates and deletions are blocked at database rules.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
            items(auditLogs, key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = entry.actionType,
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = DateFormatters.formatAuditTimestamp(entry.createdAt),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(entry.summary, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Actor: ${entry.actorName} (${entry.actorRole}) • ${entry.entityType}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InstitutionProfileTab(
    institution: Institution?,
    isMutating: Boolean,
    onSave: (String, String, FacilityTier, Long, String, String?) -> Unit
) {
    var name by remember(institution?.id) { mutableStateOf(institution?.name ?: "") }
    var county by remember(institution?.id) { mutableStateOf(institution?.county ?: "Nairobi") }
    var tier by remember(institution?.id) { mutableStateOf(FacilityTier.fromRaw(institution?.facilityTier)) }
    var bedsText by remember(institution?.id) { mutableStateOf((institution?.bedCount ?: 20L).toString()) }
    var regCode by remember(institution?.id) { mutableStateOf(institution?.registrationCode ?: "") }
    var phone by remember(institution?.id) { mutableStateOf(institution?.phoneSupport ?: "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Institution Profile", style = MaterialTheme.typography.titleLarge)
        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Institution Name") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = county, onValueChange = { county = it }, label = { Text("County") }, modifier = Modifier.fillMaxWidth())
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FacilityTier.entries.forEach { option ->
                FilterChip(selected = tier == option, onClick = { tier = option }, label = { Text(option.label) })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = bedsText,
                onValueChange = { bedsText = it.filter { c -> c.isDigit() } },
                label = { Text("Beds") },
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = regCode,
                onValueChange = { regCode = it },
                label = { Text("License / Reg Code") },
                modifier = Modifier.weight(1.6f)
            )
        }
        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Coordination Phone") }, modifier = Modifier.fillMaxWidth())
        Button(
            onClick = {
                onSave(name, county, tier, bedsText.toLongOrNull()?.coerceIn(0L, 500L) ?: 20L, regCode, phone.ifBlank { null })
            },
            enabled = !isMutating && name.trim().length >= 2 && regCode.trim().length >= 2,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Institution Settings")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTab(
    data: MedPlusWorkspaceData,
    onSwitchRole: (StaffRole) -> Unit,
    onSwitchSurface: (AppSurface) -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Signed-in Account", style = MaterialTheme.typography.titleMedium)
                Text(data.userAccount?.displayName ?: "Care Coordinator", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold)
                Text(data.userAccount?.email ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Staff Role & Surface", style = MaterialTheme.typography.titleMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StaffRole.entries.forEach { role ->
                        FilterChip(
                            selected = data.activeRole == role,
                            onClick = { onSwitchRole(role) },
                            label = { Text(role.label) }
                        )
                    }
                }
                Button(
                    onClick = { onSwitchSurface(AppSurface.PATIENT) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Smartphone, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch to Patient App Surface")
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Med+ Clinical Boundaries", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    "• Never makes clinical diagnoses or AI symptom triage\n• Never generates prescriptions (clinician-authored only)\n• Not an emergency response service\n• Explicit release gate controls patient record visibility",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
            Spacer(Modifier.width(8.dp))
            Text("Sign Out")
        }
    }
}
