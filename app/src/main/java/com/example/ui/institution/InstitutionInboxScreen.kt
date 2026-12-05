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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Publish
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
import com.example.data.model.AdherenceStatus
import com.example.data.model.CareMessage
import com.example.data.model.FollowUpStatus
import com.example.data.model.FollowUpTask
import com.example.data.model.InboxState
import com.example.data.model.MedReviewState
import com.example.data.model.MedicationLog
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
import com.example.data.model.RenewalStatus
import com.example.data.model.StaffRole
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.NonEmergencyBanner
import com.example.ui.components.ReleaseStatePill
import com.example.ui.components.StatusPill
import com.example.ui.components.UrgencyPill
import com.example.ui.state.MedPlusWorkspaceData

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun InstitutionInboxScreen(
    data: MedPlusWorkspaceData,
    selectedSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    onReplyToMessage: (CareMessage, String) -> Unit,
    onResolveMessage: (CareMessage) -> Unit,
    onUpdateFollowUp: (FollowUpTask, FollowUpStatus, String?) -> Unit,
    onReleaseFollowUp: (FollowUpTask) -> Unit,
    onCreateStandaloneFollowUp: (PatientRecord, String, String, StaffRole, Int, Boolean) -> Unit,
    onReviewMedicationLog: (MedicationLog, String) -> Unit,
    onApproveRenewal: ((Prescription) -> Unit)? = null,
    isMutating: Boolean
) {
    val subTabs = listOf(
        "Messages (${data.careMessages.count { it.senderType == "PATIENT" && it.inboxState == InboxState.NEEDS_RESPONSE.name }})",
        "Follow-ups (${data.followUps.count { it.status != FollowUpStatus.COMPLETED.name }})",
        "Med Reviews (${data.medicationLogs.count { it.reviewState == MedReviewState.PENDING_REVIEW.name } + data.prescriptions.count { it.renewalStatus == RenewalStatus.REQUESTED.name }})"
    )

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

        when (selectedSubTab) {
            0 -> CareInboxTab(
                messages = data.careMessages,
                isMutating = isMutating,
                onReply = onReplyToMessage,
                onResolve = onResolveMessage
            )
            1 -> FollowUpsTab(
                followUps = data.followUps,
                patients = data.patients,
                isMutating = isMutating,
                onUpdateFollowUp = onUpdateFollowUp,
                onReleaseFollowUp = onReleaseFollowUp,
                onCreateFollowUp = onCreateStandaloneFollowUp
            )
            else -> MedReviewsTab(
                logs = data.medicationLogs,
                renewalRequests = data.prescriptions.filter { it.renewalStatus == RenewalStatus.REQUESTED.name },
                isMutating = isMutating,
                onReview = onReviewMedicationLog,
                onApproveRenewal = onApproveRenewal
            )
        }
    }
}

@Composable
private fun CareInboxTab(
    messages: List<CareMessage>,
    isMutating: Boolean,
    onReply: (CareMessage, String) -> Unit,
    onResolve: (CareMessage) -> Unit
) {
    var replyingTo by remember { mutableStateOf<CareMessage?>(null) }

    if (messages.isEmpty()) {
        EmptyQueueView(
            title = "Care Inbox is clear",
            subtitle = "Patient questions sent from the Med+ Patient App appear here for authorised non-diagnostic staff replies."
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                NonEmergencyBanner(text = stringResource(R.string.non_emergency_notice))
            }
            items(messages, key = { it.id }) { msg ->
                val needsReply = msg.senderType == "PATIENT" && msg.inboxState == InboxState.NEEDS_RESPONSE.name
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
                            Text(
                                text = "${msg.patientName} • ${if (msg.senderType == "PATIENT") "From Patient" else "Staff (${msg.senderRole})"}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            UrgencyPill(
                                text = msg.inboxState.replace("_", " "),
                                urgent = needsReply
                            )
                        }
                        Text(msg.body, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            DateFormatters.formatTimestamp(msg.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (msg.inboxState != InboxState.RESOLVED.name) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (msg.senderType == "PATIENT") {
                                    Button(
                                        onClick = { replyingTo = msg },
                                        enabled = !isMutating,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("reply_message_${msg.id}")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Authorised Reply")
                                    }
                                }
                                OutlinedButton(
                                    onClick = { onResolve(msg) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Resolve")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    replyingTo?.let { target ->
        StaffReplyDialog(
            patientName = target.patientName,
            patientMessage = target.body,
            isMutating = isMutating,
            onDismiss = { replyingTo = null },
            onSendReply = { replyBody ->
                onReply(target, replyBody)
                replyingTo = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffReplyDialog(
    patientName: String,
    patientMessage: String,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onSendReply: (String) -> Unit
) {
    var replyBody by remember { mutableStateOf("") }
    val safeTemplates = listOf(
        "Thank you for checking in. Please follow the released instructions from your care team and attend your scheduled review.",
        "Our clinic nurse has noted your update in your care record. Please call the clinic line if you need to reschedule.",
        "This inbox is for between-visit coordination. If you feel acutely unwell, please visit the nearest clinic or call emergency services."
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Reply to $patientName") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "Patient wrote: \"$patientMessage\"",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text("Authorised Coordination Templates", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    safeTemplates.forEachIndexed { idx, tpl ->
                        FilterChip(
                            selected = replyBody == tpl,
                            onClick = { replyBody = tpl },
                            label = { Text("Template ${idx + 1}") }
                        )
                    }
                }
                OutlinedTextField(
                    value = replyBody,
                    onValueChange = { replyBody = it },
                    label = { Text("Non-diagnostic coordination reply") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_reply_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSendReply(replyBody) },
                enabled = !isMutating && replyBody.trim().isNotEmpty(),
                modifier = Modifier.testTag("send_staff_reply_button")
            ) {
                Text("Send Reply")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FollowUpsTab(
    followUps: List<FollowUpTask>,
    patients: List<PatientRecord>,
    isMutating: Boolean,
    onUpdateFollowUp: (FollowUpTask, FollowUpStatus, String?) -> Unit,
    onReleaseFollowUp: (FollowUpTask) -> Unit,
    onCreateFollowUp: (PatientRecord, String, String, StaffRole, Int, Boolean) -> Unit
) {
    var completingTask by remember { mutableStateOf<FollowUpTask?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (patients.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End
            ) {
                OutlinedButton(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Follow-up Task")
                }
            }
        }

        if (followUps.isEmpty()) {
            EmptyQueueView(
                title = "No follow-up tasks yet",
                subtitle = "Create follow-up tasks from encounters or here to ensure no chronic care patient slips through the cracks."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(followUps, key = { it.id }) { task ->
                    val completed = task.status == FollowUpStatus.COMPLETED.name
                    val overdue = !completed && DateFormatters.isOverdue(task.dueDateEpochMs)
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
                                Text(
                                    text = task.patientName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    UrgencyPill(
                                        text = if (overdue) "OVERDUE" else task.status.replace("_", " "),
                                        urgent = overdue || !completed
                                    )
                                    ReleaseStatePill(task.releaseState)
                                }
                            }
                            Text(task.title, style = MaterialTheme.typography.titleMedium)
                            if (task.instructions.isNotBlank()) {
                                Text(task.instructions, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(
                                text = "Assigned: ${StaffRole.fromRaw(task.assignedRole).label} • Due ${DateFormatters.formatEpochDate(task.dueDateEpochMs)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (completed && !task.completionNote.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        "Completed by ${task.completedByName ?: "Staff"}: ${task.completionNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                            if (!completed) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (task.status == FollowUpStatus.OPEN.name) {
                                        OutlinedButton(
                                            onClick = { onUpdateFollowUp(task, FollowUpStatus.IN_PROGRESS, null) },
                                            enabled = !isMutating,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Start")
                                        }
                                    }
                                    Button(
                                        onClick = { completingTask = task },
                                        enabled = !isMutating,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("complete_followup_${task.id}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Complete")
                                    }
                                    if (task.releaseState == ReleaseState.INTERNAL_ONLY.name) {
                                        OutlinedButton(
                                            onClick = { onReleaseFollowUp(task) },
                                            enabled = !isMutating,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Icon(Icons.Default.Publish, contentDescription = "Release to patient", modifier = Modifier.size(16.dp))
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

    completingTask?.let { target ->
        var note by remember { mutableStateOf("Contacted patient; follow-up plan confirmed.") }
        AlertDialog(
            onDismissRequest = { completingTask = null },
            title = { Text("Complete Follow-up") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Coordination Outcome Note") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateFollowUp(target, FollowUpStatus.COMPLETED, note)
                        completingTask = null
                    },
                    enabled = !isMutating,
                    modifier = Modifier.testTag("confirm_complete_followup_button")
                ) {
                    Text("Mark Completed")
                }
            },
            dismissButton = { TextButton(onClick = { completingTask = null }) { Text("Cancel") } }
        )
    }

    if (showCreateDialog && patients.isNotEmpty()) {
        StandaloneFollowUpDialog(
            patients = patients,
            isMutating = isMutating,
            onDismiss = { showCreateDialog = false },
            onCreate = { pat, title, instr, role, days, release ->
                onCreateFollowUp(pat, title, instr, role, days, release)
                showCreateDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StandaloneFollowUpDialog(
    patients: List<PatientRecord>,
    isMutating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (PatientRecord, String, String, StaffRole, Int, Boolean) -> Unit
) {
    var selectedPatient by remember { mutableStateOf(patients.first()) }
    var title by remember { mutableStateOf("Weekly BP & adherence check") }
    var instructions by remember { mutableStateOf("Confirm patient is tolerating prescribed medication.") }
    var assignedRole by remember { mutableStateOf(StaffRole.NURSE) }
    var dueInDays by remember { mutableStateOf(7) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Follow-up Task") },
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
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Task Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = instructions,
                    onValueChange = { instructions = it },
                    label = { Text("Instructions") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(StaffRole.NURSE, StaffRole.CLINICIAN, StaffRole.PHARMACIST, StaffRole.RECEPTIONIST).forEach { r ->
                        FilterChip(
                            selected = assignedRole == r,
                            onClick = { assignedRole = r },
                            label = { Text(r.label) }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1, 3, 7, 14).forEach { d ->
                        FilterChip(
                            selected = dueInDays == d,
                            onClick = { dueInDays = d },
                            label = { Text("${d}d") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(selectedPatient, title, instructions, assignedRole, dueInDays, true) },
                enabled = !isMutating && title.trim().length >= 2
            ) {
                Text("Create")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MedReviewsTab(
    logs: List<MedicationLog>,
    renewalRequests: List<Prescription>,
    isMutating: Boolean,
    onReview: (MedicationLog, String) -> Unit,
    onApproveRenewal: ((Prescription) -> Unit)?
) {
    var reviewingLog by remember { mutableStateOf<MedicationLog?>(null) }

    if (logs.isEmpty() && renewalRequests.isEmpty()) {
        EmptyQueueView(
            title = "No medication logs to review",
            subtitle = "When patients log medication intake or request refills in the Patient App, they appear here for review."
        )
    } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (renewalRequests.isNotEmpty()) {
                item {
                    Text(
                        "Pending Refill / Renewal Alerts (${renewalRequests.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                items(renewalRequests, key = { "ren_${it.id}" }) { rx ->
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
                                Text("${rx.medicationName} ${rx.dosage}", style = MaterialTheme.typography.titleMedium)
                                UrgencyPill(text = "RENEWAL REQUESTED", urgent = true)
                            }
                            Text(
                                "${rx.frequency} • ${rx.durationDays}d supply • Prescribed by ${rx.prescribedBy}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (onApproveRenewal != null) {
                                Button(
                                    onClick = { onApproveRenewal(rx) },
                                    enabled = !isMutating,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Approve Refill / Renewal")
                                }
                            }
                        }
                    }
                }
            }

            items(logs, key = { it.id }) { log ->
                val pending = log.reviewState == MedReviewState.PENDING_REVIEW.name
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
                            Text(log.patientName, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusPill(
                                    text = "PATIENT_REPORTED",
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                UrgencyPill(
                                    text = log.adherenceStatus,
                                    urgent = log.adherenceStatus != AdherenceStatus.TAKEN.name
                                )
                            }
                        }
                        Text(
                            "${log.medicationName} — ${AdherenceStatus.fromRaw(log.adherenceStatus).label}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (log.patientNote.isNotBlank()) {
                            Text("Patient note: ${log.patientNote}", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            DateFormatters.formatTimestamp(log.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (pending) {
                            Button(
                                onClick = { reviewingLog = log },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("review_med_log_${log.id}")
                            ) {
                                Text("Mark Reviewed")
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    "Reviewed by ${log.reviewedByName ?: "Staff"}: ${log.reviewNote ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    reviewingLog?.let { target ->
        var note by remember { mutableStateOf("Patient-reported adherence logged and acknowledged.") }
        AlertDialog(
            onDismissRequest = { reviewingLog = null },
            title = { Text("Review ${target.medicationName} Log") },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Staff Coordination Note") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReview(target, note)
                        reviewingLog = null
                    },
                    enabled = !isMutating
                ) {
                    Text("Confirm Review")
                }
            },
            dismissButton = { TextButton(onClick = { reviewingLog = null }) { Text("Cancel") } }
        )
    }
}
