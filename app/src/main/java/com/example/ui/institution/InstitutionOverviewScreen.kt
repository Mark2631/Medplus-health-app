package com.example.ui.institution

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppointmentStatus
import com.example.data.model.Encounter
import com.example.data.model.EncounterStatus
import com.example.data.model.FollowUpStatus
import com.example.data.model.FollowUpTask
import com.example.data.model.InboxState
import com.example.data.model.MedReviewState
import com.example.data.model.ReleaseState
import com.example.data.model.StaffRole
import com.example.ui.components.DateFormatters
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.StatusPill
import com.example.ui.components.UrgencyPill
import com.example.ui.state.MedPlusWorkspaceData

private sealed interface WorkQueueItem {
    val id: String
    val priorityWeight: Int
    val patientName: String
    val title: String
    val subtitle: String
    val badgeText: String
    val urgent: Boolean
    val actionLabel: String
}

private data class SignEncounterQueueItem(val encounter: Encounter) : WorkQueueItem {
    override val id: String = "sign_${encounter.id}"
    override val priorityWeight: Int = 10
    override val patientName: String = encounter.patientName
    override val title: String = "Sign Encounter Note: ${encounter.chiefComplaint}"
    override val subtitle: String = "Draft by ${encounter.clinicianName} • ${DateFormatters.formatTimestamp(encounter.createdAt)}"
    override val badgeText: String = "DRAFT NOTE"
    override val urgent: Boolean = true
    override val actionLabel: String = "Review & Sign"
}

private data class ReleaseEncounterQueueItem(val encounter: Encounter) : WorkQueueItem {
    override val id: String = "rel_enc_${encounter.id}"
    override val priorityWeight: Int = 20
    override val patientName: String = encounter.patientName
    override val title: String = "Release Visit Summary to Patient"
    override val subtitle: String = "Signed by ${encounter.clinicianName} • Hidden from patient until released"
    override val badgeText: String = "AWAITING RELEASE"
    override val urgent: Boolean = true
    override val actionLabel: String = "Release Gate"
}

private data class FollowUpQueueItem(val task: FollowUpTask) : WorkQueueItem {
    override val id: String = "fu_${task.id}"
    override val priorityWeight: Int = if (DateFormatters.isOverdue(task.dueDateEpochMs)) 5 else 30
    override val patientName: String = task.patientName
    override val title: String = task.title
    override val subtitle: String = "Assigned: ${StaffRole.fromRaw(task.assignedRole).label} • Due ${DateFormatters.formatEpochDate(task.dueDateEpochMs)}"
    override val badgeText: String = if (DateFormatters.isOverdue(task.dueDateEpochMs)) "OVERDUE" else "FOLLOW-UP"
    override val urgent: Boolean = DateFormatters.isOverdue(task.dueDateEpochMs)
    override val actionLabel: String = "Open Task"
}

private data class InboxQueueItem(
    val messageId: String,
    override val patientName: String,
    val body: String,
    val timeText: String
) : WorkQueueItem {
    override val id: String = "msg_$messageId"
    override val priorityWeight: Int = 15
    override val title: String = "Patient Message Needs Response"
    override val subtitle: String = "$body • $timeText"
    override val badgeText: String = "CARE INBOX"
    override val urgent: Boolean = true
    override val actionLabel: String = "Reply"
}

private data class MedReviewQueueItem(
    val logId: String,
    override val patientName: String,
    val medicationName: String,
    val adherenceStatus: String,
    val note: String
) : WorkQueueItem {
    override val id: String = "med_$logId"
    override val priorityWeight: Int = 25
    override val title: String = "Review $medicationName ($adherenceStatus)"
    override val subtitle: String = if (note.isBlank()) "Patient-reported intake log" else "Patient note: $note"
    override val badgeText: String = "PATIENT REPORTED"
    override val urgent: Boolean = adherenceStatus == "SKIPPED"
    override val actionLabel: String = "Review Log"
}

@Composable
fun InstitutionOverviewScreen(
    data: MedPlusWorkspaceData,
    onSwitchRole: (StaffRole) -> Unit,
    onRegisterPatientClick: () -> Unit,
    onNewEncounterClick: () -> Unit,
    onOpenEncounter: (String) -> Unit,
    onOpenCareInbox: (Int) -> Unit,
    onOpenAppointments: () -> Unit,
    onOpenAuditTrail: () -> Unit
) {
    val activeRole = data.activeRole
    val unsignedDrafts = data.encounters.filter { it.status == EncounterStatus.DRAFT.name }
    val awaitingReleaseEncounters = data.encounters.filter {
        it.status == EncounterStatus.SIGNED.name && it.releaseState == ReleaseState.INTERNAL_ONLY.name
    }
    val unreleasedRxCount = data.prescriptions.count { it.releaseState == ReleaseState.INTERNAL_ONLY.name }
    val openFollowUps = data.followUps.filter { it.status != FollowUpStatus.COMPLETED.name }
    val needsResponseMessages = data.careMessages.filter {
        it.senderType == "PATIENT" && it.inboxState == InboxState.NEEDS_RESPONSE.name
    }
    val pendingMedReviews = data.medicationLogs.filter { it.reviewState == MedReviewState.PENDING_REVIEW.name }
    val activeAppointments = data.appointments.filter {
        it.status == AppointmentStatus.SCHEDULED.name || it.status == AppointmentStatus.CONFIRMED.name
    }

    // Build prioritized work queue tailored to activeRole
    val queueItems = buildList {
        when (activeRole) {
            StaffRole.CLINICIAN -> {
                unsignedDrafts.forEach { add(SignEncounterQueueItem(it)) }
                needsResponseMessages.forEach {
                    add(InboxQueueItem(it.id, it.patientName, it.body, DateFormatters.formatTimestamp(it.createdAt)))
                }
                openFollowUps.filter { it.assignedRole == StaffRole.CLINICIAN.name }.forEach { add(FollowUpQueueItem(it)) }
                awaitingReleaseEncounters.forEach { add(ReleaseEncounterQueueItem(it)) }
            }
            StaffRole.NURSE -> {
                awaitingReleaseEncounters.forEach { add(ReleaseEncounterQueueItem(it)) }
                openFollowUps.filter { it.assignedRole == StaffRole.NURSE.name }.forEach { add(FollowUpQueueItem(it)) }
                needsResponseMessages.forEach {
                    add(InboxQueueItem(it.id, it.patientName, it.body, DateFormatters.formatTimestamp(it.createdAt)))
                }
                pendingMedReviews.forEach {
                    add(MedReviewQueueItem(it.id, it.patientName, it.medicationName, it.adherenceStatus, it.patientNote))
                }
            }
            StaffRole.PHARMACIST -> {
                pendingMedReviews.forEach {
                    add(MedReviewQueueItem(it.id, it.patientName, it.medicationName, it.adherenceStatus, it.patientNote))
                }
                openFollowUps.filter { it.assignedRole == StaffRole.PHARMACIST.name }.forEach { add(FollowUpQueueItem(it)) }
                awaitingReleaseEncounters.forEach { add(ReleaseEncounterQueueItem(it)) }
            }
            StaffRole.RECEPTIONIST -> {
                needsResponseMessages.forEach {
                    add(InboxQueueItem(it.id, it.patientName, it.body, DateFormatters.formatTimestamp(it.createdAt)))
                }
                openFollowUps.filter { it.assignedRole == StaffRole.RECEPTIONIST.name }.forEach { add(FollowUpQueueItem(it)) }
            }
            StaffRole.ADMIN -> {
                unsignedDrafts.forEach { add(SignEncounterQueueItem(it)) }
                awaitingReleaseEncounters.forEach { add(ReleaseEncounterQueueItem(it)) }
                needsResponseMessages.forEach {
                    add(InboxQueueItem(it.id, it.patientName, it.body, DateFormatters.formatTimestamp(it.createdAt)))
                }
                openFollowUps.forEach { add(FollowUpQueueItem(it)) }
                pendingMedReviews.forEach {
                    add(MedReviewQueueItem(it.id, it.patientName, it.medicationName, it.adherenceStatus, it.patientNote))
                }
            }
        }
    }.sortedBy { it.priorityWeight }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Role Selector Header
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Work Queue • ${activeRole.label}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "What needs your attention right now in ${data.activeInstitution?.name ?: "your clinic"}.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StaffRole.entries.forEach { role ->
                        FilterChip(
                            selected = role == activeRole,
                            onClick = { onSwitchRole(role) },
                            label = { Text(role.label) },
                            modifier = Modifier.testTag("overview_role_${role.name.lowercase()}")
                        )
                    }
                }
            }
        }

        // Quick Operational Action Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onRegisterPatientClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_register_patient_button")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Patient", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onNewEncounterClick,
                    enabled = data.patients.isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("quick_new_encounter_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Encounter", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Operational Queue Strip (4 actionable counters)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QueueCounterCard(
                    count = unsignedDrafts.size + awaitingReleaseEncounters.size + unreleasedRxCount,
                    label = "Pending Release",
                    icon = Icons.Default.Publish,
                    onClick = {
                        val first = awaitingReleaseEncounters.firstOrNull() ?: unsignedDrafts.firstOrNull()
                        if (first != null) onOpenEncounter(first.id)
                    },
                    modifier = Modifier.weight(1f)
                )
                QueueCounterCard(
                    count = needsResponseMessages.size,
                    label = "Care Inbox",
                    icon = Icons.AutoMirrored.Filled.Message,
                    onClick = { onOpenCareInbox(0) },
                    modifier = Modifier.weight(1f)
                )
                QueueCounterCard(
                    count = openFollowUps.size,
                    label = "Follow-ups",
                    icon = Icons.Default.TaskAlt,
                    onClick = { onOpenCareInbox(1) },
                    modifier = Modifier.weight(1f)
                )
                QueueCounterCard(
                    count = pendingMedReviews.size,
                    label = "Med Logs",
                    icon = Icons.Default.Medication,
                    onClick = { onOpenCareInbox(2) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Receptionist / General Appointments + Audit quick links
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenAppointments)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text("${activeAppointments.size} Upcoming", style = MaterialTheme.typography.titleSmall)
                            Text("Appointments", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(14.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenAuditTrail)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.Assignment,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Column {
                            Text("${data.auditLogs.size} Events", style = MaterialTheme.typography.titleSmall)
                            Text("Audit Trail", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }

        // Priority Action Queue List
        item {
            Text(
                text = "Priority Actions (${queueItems.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        if (data.patients.isEmpty()) {
            item {
                EmptyQueueView(
                    title = "No patients in ${data.activeInstitution?.name ?: "clinic"} yet",
                    subtitle = "Register your first chronic care patient to start the consultation-to-follow-up loop.",
                    actionLabel = "Register First Patient",
                    onAction = onRegisterPatientClick
                )
            }
        } else if (queueItems.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)),
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(28.dp)
                        )
                        Column {
                            Text(
                                text = "Queue clear for ${activeRole.label}",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "All assigned tasks, releases, and messages for this role are handled. Switch roles or create a new encounter to continue.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(queueItems, key = { it.id }) { item ->
                WorkQueueCard(
                    item = item,
                    onClick = {
                        when (item) {
                            is SignEncounterQueueItem -> onOpenEncounter(item.encounter.id)
                            is ReleaseEncounterQueueItem -> onOpenEncounter(item.encounter.id)
                            is InboxQueueItem -> onOpenCareInbox(0)
                            is FollowUpQueueItem -> onOpenCareInbox(1)
                            is MedReviewQueueItem -> onOpenCareInbox(2)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun QueueCounterCard(
    count: Int,
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (count > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WorkQueueCard(
    item: WorkQueueItem,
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
                    text = item.patientName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                UrgencyPill(text = item.badgeText, urgent = item.urgent)
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = item.actionLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }
}
