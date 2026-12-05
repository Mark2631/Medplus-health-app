package com.example.ui.institution

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import com.example.data.model.FollowUpStatus
import com.example.data.model.PatientRecord
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.ReleaseStatePill
import com.example.ui.components.StatusPill
import com.example.ui.state.MedPlusWorkspaceData

@Composable
fun InstitutionPatientsScreen(
    data: MedPlusWorkspaceData,
    showRegisterDialog: Boolean,
    onShowRegisterDialog: (Boolean) -> Unit,
    onRegisterPatient: (
        fullName: String,
        fileNo: String,
        phone: String,
        yearOfBirth: Long,
        sex: String,
        conditions: List<String>,
        consent: Boolean
    ) -> Unit,
    onNewEncounterForPatient: (PatientRecord) -> Unit,
    onOpenEncounter: (String) -> Unit,
    onOpenInPatientApp: (PatientRecord) -> Unit,
    isMutating: Boolean
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedPatientId by remember { mutableStateOf<String?>(null) }
    val selectedPatient = data.patients.firstOrNull { it.id == selectedPatientId }

    if (selectedPatient != null) {
        BackHandler { selectedPatientId = null }
        PatientDetailView(
            patient = selectedPatient,
            data = data,
            onBack = { selectedPatientId = null },
            onNewEncounter = { onNewEncounterForPatient(selectedPatient) },
            onOpenEncounter = onOpenEncounter,
            onOpenInPatientApp = { onOpenInPatientApp(selectedPatient) }
        )
    } else {
        val filtered = remember(data.patients, searchQuery) {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) data.patients
            else data.patients.filter {
                it.fullName.lowercase().contains(q) ||
                    it.clinicFileNumber.lowercase().contains(q) ||
                    it.chronicConditions.any { c -> c.lowercase().contains(q) }
            }
        }

        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = { onShowRegisterDialog(true) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("register_patient_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Register patient")
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search name, clinic file #, or condition") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                )

                if (filtered.isEmpty()) {
                    EmptyQueueView(
                        title = if (data.patients.isEmpty()) "No patients registered" else "No matching patients",
                        subtitle = "Register chronic care patients to track encounters, prescriptions, and follow-ups.",
                        actionLabel = "Register Patient",
                        onAction = { onShowRegisterDialog(true) }
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { patient ->
                            val encCount = data.encounters.count { it.patientId == patient.id }
                            val openFollowUps = data.followUps.count {
                                it.patientId == patient.id && it.status != FollowUpStatus.COMPLETED.name
                            }
                            PatientCard(
                                patient = patient,
                                encounterCount = encCount,
                                openFollowUpCount = openFollowUps,
                                onClick = { selectedPatientId = patient.id }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showRegisterDialog) {
        RegisterPatientDialog(
            suggestedFileNo = "MRN-${1001 + data.patients.size}",
            isMutating = isMutating,
            onDismiss = { onShowRegisterDialog(false) },
            onSave = { name, fileNo, phone, yob, sex, conditions, consent ->
                onRegisterPatient(name, fileNo, phone, yob, sex, conditions, consent)
                onShowRegisterDialog(false)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatientCard(
    patient: PatientRecord,
    encounterCount: Int,
    openFollowUpCount: Int,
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
            .testTag("patient_card_${patient.clinicFileNumber}")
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
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Column {
                        Text(
                            text = patient.fullName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${patient.clinicFileNumber} • Born ${patient.yearOfBirth} • ${patient.sex}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (openFollowUpCount > 0) {
                    StatusPill(
                        text = "$openFollowUpCount FOLLOW-UP",
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            if (patient.chronicConditions.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    patient.chronicConditions.forEach { cond ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = cond,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Default.Phone,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = patient.phone,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = "$encounterCount encounter(s)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PatientDetailView(
    patient: PatientRecord,
    data: MedPlusWorkspaceData,
    onBack: () -> Unit,
    onNewEncounter: () -> Unit,
    onOpenEncounter: (String) -> Unit,
    onOpenInPatientApp: () -> Unit
) {
    val encounters = data.encounters.filter { it.patientId == patient.id }
    val prescriptions = data.prescriptions.filter { it.patientId == patient.id }
    val followUps = data.followUps.filter { it.patientId == patient.id }
    val medLogs = data.medicationLogs.filter { it.patientId == patient.id }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to patients")
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(patient.fullName, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${patient.clinicFileNumber} • ${patient.phone}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Longitudinal Care Profile", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        patient.chronicConditions.forEach { cond ->
                            StatusPill(
                                text = cond,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onNewEncounter,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("New Encounter")
                        }
                        OutlinedButton(
                            onClick = onOpenInPatientApp,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_patient_app_for_patient")
                        ) {
                            Icon(Icons.Default.Smartphone, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Patient App")
                        }
                    }
                }
            }
        }

        item {
            Text("Encounters (${encounters.size})", style = MaterialTheme.typography.titleMedium)
        }
        if (encounters.isEmpty()) {
            item {
                Text(
                    "No encounters recorded yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(encounters, key = { it.id }) { enc ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenEncounter(enc.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(enc.chiefComplaint, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            ReleaseStatePill(enc.releaseState)
                        }
                        Text(
                            "${enc.clinicianName} • ${enc.status} • ${DateFormatters.formatTimestamp(enc.createdAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text("Prescriptions (${prescriptions.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(prescriptions, key = { it.id }) { rx ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${rx.medicationName} ${rx.dosage}", style = MaterialTheme.typography.titleSmall)
                        Text("${rx.frequency} • ${rx.durationDays} days", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ReleaseStatePill(rx.releaseState)
                }
            }
        }

        item {
            Text(
                "Follow-ups (${followUps.size}) • Medication Logs (${medLogs.size})",
                style = MaterialTheme.typography.titleMedium
            )
        }
        items(followUps, key = { it.id }) { fu ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(fu.title, style = MaterialTheme.typography.titleSmall)
                        Text("Due ${DateFormatters.formatEpochDate(fu.dueDateEpochMs)} • ${fu.status}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    ReleaseStatePill(fu.releaseState)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegisterPatientDialog(
    suggestedFileNo: String,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        fullName: String,
        fileNo: String,
        phone: String,
        yearOfBirth: Long,
        sex: String,
        conditions: List<String>,
        consent: Boolean
    ) -> Unit
) {
    var fullName by remember { mutableStateOf("") }
    var fileNo by remember { mutableStateOf(suggestedFileNo) }
    var phone by remember { mutableStateOf("+2547") }
    var yobText by remember { mutableStateOf("1978") }
    var sex by remember { mutableStateOf("FEMALE") }
    var selectedConditions by remember { mutableStateOf(setOf("Hypertension")) }
    var customCondition by remember { mutableStateOf("") }
    var consent by remember { mutableStateOf(true) }

    val commonConditions = listOf("Hypertension", "Type 2 Diabetes", "Asthma", "Cardiac Care", "Chronic Kidney")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Register Patient") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    placeholder = { Text("e.g. Amina Ochieng") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("patient_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = fileNo,
                        onValueChange = { fileNo = it },
                        label = { Text("Clinic File #") },
                        singleLine = true,
                        modifier = Modifier.weight(1.2f)
                    )
                    OutlinedTextField(
                        value = yobText,
                        onValueChange = { yobText = it.filter { c -> c.isDigit() }.take(4) },
                        label = { Text("Birth Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Sex", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("FEMALE", "MALE", "OTHER").forEach { option ->
                        FilterChip(
                            selected = sex == option,
                            onClick = { sex = option },
                            label = { Text(option) }
                        )
                    }
                }
                Text("Chronic Care Focus", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commonConditions.forEach { cond ->
                        val active = cond in selectedConditions
                        FilterChip(
                            selected = active,
                            onClick = {
                                selectedConditions = if (active) selectedConditions - cond else selectedConditions + cond
                            },
                            label = { Text(cond) }
                        )
                    }
                }
                OutlinedTextField(
                    value = customCondition,
                    onValueChange = { customCondition = it },
                    label = { Text("Other Condition (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { consent = !consent }
                ) {
                    Checkbox(checked = consent, onCheckedChange = { consent = it })
                    Text(
                        "Patient consented to between-visit coordination",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val list = selectedConditions.toMutableList()
                    if (customCondition.isNotBlank()) list.add(customCondition.trim())
                    val yob = yobText.toLongOrNull()?.coerceIn(1900L, 2026L) ?: 1980L
                    onSave(fullName, fileNo, phone, yob, sex, list, consent)
                },
                enabled = !isMutating && fullName.trim().length >= 2 && fileNo.trim().length >= 2 && phone.trim().length >= 4,
                modifier = Modifier.testTag("save_patient_button")
            ) {
                Text("Register")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
