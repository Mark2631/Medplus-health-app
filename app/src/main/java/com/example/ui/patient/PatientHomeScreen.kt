package com.example.ui.patient

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdherenceStatus
import com.example.data.model.Appointment
import com.example.data.model.AppointmentStatus
import com.example.data.model.CareRoutineCatalog
import com.example.data.model.PatientRecord
import com.example.data.model.Prescription
import com.example.data.model.ReleaseState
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatientHomeScreen(
    data: MedPlusWorkspaceData,
    canSwitchToStaff: Boolean,
    onSelectPatient: (PatientRecord) -> Unit,
    onLogMedication: (Prescription, AdherenceStatus, String) -> Unit,
    onRequestRenewal: (Prescription) -> Unit,
    onConfirmAppointment: (Appointment) -> Unit,
    onOpenBookAppointment: () -> Unit,
    onNavigateToTab: (Int) -> Unit,
    onSwitchToStaff: () -> Unit,
    isMutating: Boolean
) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No personal care profile yet",
            subtitle = if (canSwitchToStaff) {
                "Switch to Staff Desk to register a patient and release their visit summary."
            } else {
                "Complete your care profile setup to start tracking your daily program."
            },
            actionLabel = if (canSwitchToStaff) "Open Staff Desk" else null,
            onAction = if (canSwitchToStaff) onSwitchToStaff else null
        )
        return
    }

    val releasedEncounters = data.encounters.filter {
        it.patientId == activePatient.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name
    }
    val releasedPrescriptions = data.prescriptions.filter {
        it.patientId == activePatient.id && it.releaseState == ReleaseState.RELEASED_TO_PATIENT.name && it.activeFlag
    }
    val patientLogs = data.medicationLogs.filter { it.patientId == activePatient.id }
    val streakDays = AdherenceAnalytics.computeNoSkipStreakDays(patientLogs)
    val last7Days = AdherenceAnalytics.computeLast7Days(patientLogs)
    val renewalAlerts = AdherenceAnalytics.computeRenewalAlerts(releasedPrescriptions)

    val myReminders = data.careReminders.filter { it.patientId == activePatient.id && it.enabledFlag }
    val completedRemindersCount = myReminders.count { it.completedToday }

    val nextAppointment = data.appointments.firstOrNull {
        it.patientId == activePatient.id &&
            it.status != AppointmentStatus.COMPLETED.name &&
            it.status != AppointmentStatus.CANCELLED.name
    }

    val primaryGuide = CareRoutineCatalog.guidesForConditions(activePatient.chronicConditions).first()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (data.patients.size > 1) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    data.patients.forEach { pat ->
                        FilterChip(
                            selected = pat.id == activePatient.id,
                            onClick = { onSelectPatient(pat) },
                            label = { Text(pat.fullName) }
                        )
                    }
                }
            }
        }

        // Calm Botanical Personal Care Hero Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_patient_banner),
                    contentDescription = "Personal daily care banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color(0x220E5A5A), Color(0xD80A3B37))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Hello, ${activePatient.fullName}",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "Coordinated with ${data.activeInstitution?.name ?: "your clinic"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                    if (activePatient.chronicConditions.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            activePatient.chronicConditions.take(3).forEach { cond ->
                                Surface(
                                    color = Color.White.copy(alpha = 0.2f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = cond,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // No-Skip Days Streak Card (Hero Individual Feature)
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocalFireDepartment,
                                    contentDescription = "No skip days streak",
                                    tint = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            Column {
                                Text(
                                    text = "$streakDays-Day No-Skip Streak",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag("home_streak_text")
                                )
                                Text(
                                    text = if (streakDays > 0) "Keep going — log today's doses on schedule" else "Log today's medication to start your streak",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onNavigateToTab(1) },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Program")
                        }
                    }

                    // 7-Day Visual Dots
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7Days.forEach { slot ->
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(
                                            when (slot.state) {
                                                DayAdherenceState.TAKEN -> MaterialTheme.colorScheme.tertiary
                                                DayAdherenceState.SKIPPED -> MaterialTheme.colorScheme.errorContainer
                                                DayAdherenceState.NONE -> MaterialTheme.colorScheme.surfaceVariant
                                            }
                                        )
                                        .then(
                                            if (slot.isToday) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CircleShape)
                                            } else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when (slot.state) {
                                        DayAdherenceState.TAKEN -> Icon(
                                            Icons.Default.Check,
                                            contentDescription = "Taken",
                                            tint = Color.White,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        DayAdherenceState.SKIPPED -> Icon(
                                            Icons.Default.Close,
                                            contentDescription = "Skipped",
                                            tint = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        DayAdherenceState.NONE -> Unit
                                    }
                                }
                                Text(
                                    text = if (slot.isToday) "Today" else slot.dayShort,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (slot.isToday) FontWeight.Bold else FontWeight.Normal,
                                    color = if (slot.isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (myReminders.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Today's Care Reminders",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$completedRemindersCount / ${myReminders.size} done",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            LinearProgressIndicator(
                                progress = {
                                    if (myReminders.isEmpty()) 0f else completedRemindersCount.toFloat() / myReminders.size.toFloat()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }
        }

        // Medication Renewal Alerts (when supply <= 5 days or renewal requested/approved)
        if (renewalAlerts.isNotEmpty()) {
            items(renewalAlerts, key = { "alert_${it.prescription.id}" }) { alert ->
                Surface(
                    color = if (alert.status == RenewalStatus.APPROVED) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        AmberAttentionBg
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.NotificationsActive,
                                contentDescription = null,
                                tint = if (alert.status == RenewalStatus.APPROVED) MaterialTheme.colorScheme.tertiary else AmberAttention
                            )
                            Text(
                                text = when (alert.status) {
                                    RenewalStatus.REQUESTED -> "Renewal Requested: ${alert.prescription.medicationName}"
                                    RenewalStatus.APPROVED -> "Renewal Approved: ${alert.prescription.medicationName}"
                                    RenewalStatus.NONE -> "Medication Renewal Alert: ${alert.prescription.medicationName}"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = when (alert.status) {
                                RenewalStatus.REQUESTED -> "Your renewal request is in ${data.activeInstitution?.name ?: "your clinic"}'s Care Inbox."
                                RenewalStatus.APPROVED -> "Your clinic approved this refill. Collect or confirm pickup on your next visit."
                                RenewalStatus.NONE -> "~${alert.daysRemaining} days left in your ${alert.prescription.durationDays}-day supply (${alert.prescription.dosage})."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (alert.status == RenewalStatus.NONE) {
                            Button(
                                onClick = { onRequestRenewal(alert.prescription) },
                                enabled = !isMutating,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberAttention),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_renewal_${alert.prescription.medicationName}")
                            ) {
                                Text("Request Refill / Renewal", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Next Appointment + Book Visit Action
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
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Appointments & Checkups", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = onOpenBookAppointment,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("home_book_appointment_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Book")
                        }
                    }

                    if (nextAppointment == null) {
                        Text(
                            "No upcoming appointments scheduled. Book a checkup anytime.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(nextAppointment.reason, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(
                            "${DateFormatters.formatEpochDateTime(nextAppointment.scheduledAtEpochMs)} • ${nextAppointment.clinicianName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!nextAppointment.patientConfirmed) {
                            Button(
                                onClick = { onConfirmAppointment(nextAppointment) },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Confirm Attendance")
                            }
                        } else {
                            StatusPill(
                                text = "ATTENDANCE CONFIRMED",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Daily Medications Quick Log
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Today's Medications (${releasedPrescriptions.size})", style = MaterialTheme.typography.titleMedium)
                OutlinedButton(
                    onClick = { onNavigateToTab(1) },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text("All & Reminders")
                }
            }
        }

        if (releasedPrescriptions.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "No active prescriptions in your program yet. Released clinic scripts or clinician-prescribed meds you add appear here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(onClick = { onNavigateToTab(1) }, shape = RoundedCornerShape(12.dp)) {
                            Text("Open Medication Program")
                        }
                    }
                }
            }
        } else {
            items(releasedPrescriptions, key = { it.id }) { rx ->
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
                                Icon(Icons.Default.Medication, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                                Text("${rx.medicationName} ${rx.dosage}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            }
                            StatusPill(
                                text = "RELEASED",
                                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Text("${rx.frequency} • ${rx.instructions}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onLogMedication(rx, AdherenceStatus.TAKEN, "Taken on schedule") },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("patient_log_taken_${rx.medicationName}")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Log Taken")
                            }
                            OutlinedButton(
                                onClick = { onLogMedication(rx, AdherenceStatus.SKIPPED, "Reported skipped from Home") },
                                enabled = !isMutating,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Log Skipped")
                            }
                        }
                    }
                }
            }
        }

        // Daily Diet & Exercise Routine Preview Card
        item {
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
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Condition Routine: ${primaryGuide.condition}", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = { onNavigateToTab(2) }, shape = RoundedCornerShape(10.dp)) {
                            Text("Explore")
                        }
                    }
                    Text(primaryGuide.dietFocus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Text("Movement: ${primaryGuide.exerciseRoutine}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Checkup cadence: ${primaryGuide.checkupCadence}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
            }
        }

        // Latest Released Health Record
        item {
            val latest = releasedEncounters.firstOrNull()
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
                            Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Latest Visit Summary", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(onClick = { onNavigateToTab(3) }, shape = RoundedCornerShape(10.dp)) {
                            Text("Records")
                        }
                    }
                    if (latest == null) {
                        Text(
                            "No visit summaries released yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(latest.chiefComplaint, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Text(latest.patientSummary.ifBlank { latest.clinicianNote }, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Released by ${latest.releasedByName ?: "Care Team"} • ${DateFormatters.formatTimestamp(latest.releasedAt)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }

        item {
            NonEmergencyBanner(text = stringResource(R.string.non_emergency_notice))
        }
    }
}
