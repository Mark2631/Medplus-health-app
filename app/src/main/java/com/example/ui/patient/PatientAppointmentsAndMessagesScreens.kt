package com.example.ui.patient

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.BookedBy
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.NonEmergencyBanner
import com.example.ui.components.StatusPill
import com.example.ui.state.MedPlusWorkspaceData
import java.util.Calendar

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PatientVisitsAndRecordsScreen(
    data: MedPlusWorkspaceData,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onOpenBookAppointment: () -> Unit,
    onConfirmAppointment: (Appointment) -> Unit,
    isMutating: Boolean
) {
    val subTabs = listOf("Appointments", "Health Records")
    Column(modifier = Modifier.fillMaxSize()) {
        SecondaryTabRow(selectedTabIndex = selectedSubTab) {
            subTabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedSubTab == index,
                    onClick = { onSelectSubTab(index) },
                    text = { Text(title, maxLines = 1) }
                )
            }
        }

        if (selectedSubTab == 0) {
            PatientAppointmentsScreen(
                data = data,
                onOpenBookAppointment = onOpenBookAppointment,
                onConfirmAppointment = onConfirmAppointment,
                isMutating = isMutating
            )
        } else {
            PatientRecordsSectionList(data = data)
        }
    }
}

@Composable
fun PatientAppointmentsScreen(
    data: MedPlusWorkspaceData,
    onOpenBookAppointment: () -> Unit,
    onConfirmAppointment: (Appointment) -> Unit,
    isMutating: Boolean
) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No patient profile selected",
            subtitle = "Complete your profile setup before booking a clinic visit."
        )
        return
    }

    val myAppointments = data.appointments.filter { it.patientId == activePatient.id }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Visits (${myAppointments.size})",
                style = MaterialTheme.typography.titleLarge
            )
            Button(
                onClick = onOpenBookAppointment,
                enabled = !isMutating,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("patient_book_appointment_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Book Visit")
            }
        }

        if (myAppointments.isEmpty()) {
            EmptyQueueView(
                title = "No appointments scheduled",
                subtitle = "Tap Book Visit to request a checkup, refill review, or consultation with your clinic.",
                actionLabel = "Book Appointment",
                onAction = onOpenBookAppointment
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(myAppointments, key = { it.id }) { appt ->
                    val active = appt.status == AppointmentStatus.SCHEDULED.name || appt.status == AppointmentStatus.CONFIRMED.name
                    val bookedBy = BookedBy.fromRaw(appt.bookedBy)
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
                                Text(appt.reason, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                StatusPill(
                                    text = appt.status.replace("_", " "),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                            Text(
                                "${DateFormatters.formatEpochDateTime(appt.scheduledAtEpochMs)} • ${appt.clinicianName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                bookedBy.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                            if (active && !appt.patientConfirmed) {
                                Button(
                                    onClick = { onConfirmAppointment(appt) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Confirm Attendance")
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
fun BookAppointmentDialog(
    initialReason: String,
    defaultClinician: String,
    clinicName: String,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onConfirmBook: (clinicianName: String, reason: String, scheduledAtEpochMs: Long) -> Unit
) {
    var reason by remember(initialReason) {
        mutableStateOf(initialReason.ifBlank { "Chronic care checkup & vitals review" })
    }
    var clinicianName by remember { mutableStateOf(defaultClinician.ifBlank { "Dr. Wanjiku Mwangi" }) }
    var daysOffset by remember { mutableIntStateOf(2) }
    var selectedHour by remember { mutableIntStateOf(9) }

    val quickReasons = listOf(
        "Chronic care checkup",
        "Medication renewal review",
        "Lab results follow-up",
        "General consultation"
    )
    val dayChoices = listOf(1 to "Tomorrow", 2 to "In 2 days", 5 to "In 5 days", 7 to "Next week")
    val hourChoices = listOf(9 to "09:00 AM", 11 to "11:00 AM", 14 to "02:00 PM", 16 to "04:00 PM")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Book Clinic Visit")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Facility: $clinicName",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickReasons.forEach { option ->
                        FilterChip(
                            selected = reason == option,
                            onClick = { reason = option },
                            label = { Text(option) }
                        )
                    }
                }
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text("Visit Reason") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("book_appointment_reason_input")
                )
                OutlinedTextField(
                    value = clinicianName,
                    onValueChange = { clinicianName = it },
                    label = { Text("Preferred Clinician / Nurse") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Preferred Day", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dayChoices.forEach { (d, label) ->
                        FilterChip(
                            selected = daysOffset == d,
                            onClick = { daysOffset = d },
                            label = { Text(label) }
                        )
                    }
                }
                Text("Preferred Time Slot", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hourChoices.forEach { (hr, label) ->
                        FilterChip(
                            selected = selectedHour == hr,
                            onClick = { selectedHour = hr },
                            label = { Text(label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cal = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, daysOffset)
                        set(Calendar.HOUR_OF_DAY, selectedHour)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                    }
                    onConfirmBook(clinicianName, reason, cal.timeInMillis)
                },
                enabled = !isMutating && reason.trim().length >= 2,
                modifier = Modifier.testTag("confirm_book_appointment_button")
            ) {
                Text("Confirm Booking")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatientMessagesScreen(
    data: MedPlusWorkspaceData,
    onSendMessage: (String) -> Unit,
    isMutating: Boolean
) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No patient profile selected",
            subtitle = "Complete your profile setup before messaging your care team."
        )
        return
    }

    val thread = data.careMessages
        .filter { it.patientId == activePatient.id }
        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }

    var draftMessage by remember { mutableStateOf("") }
    val quickTopics = listOf(
        "Question about my medication timing",
        "Request prescription refill for upcoming week",
        "Share my home BP / glucose checkup log",
        "Confirm my next clinic appointment"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                NonEmergencyBanner(
                    text = "Direct non-urgent messaging with ${data.activeInstitution?.name ?: "your clinic"} Care Team. ${stringResource(R.string.non_emergency_notice)}"
                )
            }
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickTopics.forEach { topic ->
                        FilterChip(
                            selected = draftMessage == topic,
                            onClick = { draftMessage = topic },
                            label = { Text(topic, maxLines = 1) }
                        )
                    }
                }
            }
            if (thread.isEmpty()) {
                item {
                    EmptyQueueView(
                        title = "Message your doctor or care nurse",
                        subtitle = "Ask between-visit coordination questions, request refills, or confirm checkup preparations."
                    )
                }
            } else {
                items(thread, key = { it.id }) { msg ->
                    val fromPatient = msg.senderType == "PATIENT"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (fromPatient) Arrangement.End else Arrangement.Start
                    ) {
                        Surface(
                            color = if (fromPatient) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            tonalElevation = if (fromPatient) 0.dp else 1.dp,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(0.84f)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = if (fromPatient) "You" else "${msg.senderName} (${msg.senderRole})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    text = DateFormatters.formatTimestamp(msg.createdAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Message Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = draftMessage,
                    onValueChange = { draftMessage = it },
                    placeholder = { Text("Message your care team...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("patient_message_input")
                )
                Button(
                    onClick = {
                        onSendMessage(draftMessage)
                        draftMessage = ""
                    },
                    enabled = !isMutating && draftMessage.trim().isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("send_patient_message_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send message")
                }
            }
        }
    }
}

@Composable
fun PatientProfileDialog(
    data: MedPlusWorkspaceData,
    canSwitchToStaff: Boolean,
    isDemoMode: Boolean,
    onDismiss: () -> Unit,
    onSwitchToStaff: () -> Unit,
    onSignOutOrExitDemo: () -> Unit
) {
    val activePatient = data.activePatient
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isDemoMode) "Demo Patient Profile" else "Personal Care Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (activePatient != null) {
                    Text(activePatient.fullName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Care ID: ${activePatient.clinicFileNumber}", style = MaterialTheme.typography.labelSmall)
                    Text("Phone: ${activePatient.phone}", style = MaterialTheme.typography.bodySmall)
                    if (activePatient.chronicConditions.isNotEmpty()) {
                        Text(
                            "Care focus: ${activePatient.chronicConditions.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Text(
                    "Linked Clinic: ${data.activeInstitution?.name ?: "Unlinked"} (${data.activeInstitution?.county ?: ""})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (canSwitchToStaff) {
                    Button(
                        onClick = {
                            onDismiss()
                            onSwitchToStaff()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.LocalHospital, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Switch to Institution Staff Desk")
                    }
                }
                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onSignOutOrExitDemo()
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isDemoMode) "Exit Demo" else "Sign Out")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
