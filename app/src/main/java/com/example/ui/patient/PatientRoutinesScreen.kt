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
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.data.model.CareRoutineCatalog
import com.example.data.model.ReminderCategory
import com.example.ui.components.EmptyQueueView
import com.example.ui.components.NonEmergencyBanner
import com.example.ui.components.StatusPill
import com.example.ui.state.MedPlusWorkspaceData

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PatientRoutinesScreen(
    data: MedPlusWorkspaceData,
    onAddRoutineReminder: (title: String, category: ReminderCategory, timeLabel: String) -> Unit,
    onBookCheckupClick: (reason: String) -> Unit,
    isMutating: Boolean
) {
    val activePatient = data.activePatient
    if (activePatient == null) {
        EmptyQueueView(
            title = "No profile active",
            subtitle = "Complete your profile to see routines tailored to your care focus."
        )
        return
    }

    val matchedGuides = remember(activePatient.chronicConditions) {
        CareRoutineCatalog.guidesForConditions(activePatient.chronicConditions)
    }
    var selectedConditionFilter by remember(matchedGuides) {
        mutableStateOf(matchedGuides.first().condition)
    }

    val displayedGuides = remember(selectedConditionFilter) {
        val chosen = CareRoutineCatalog.allGuides.firstOrNull { it.condition == selectedConditionFilter }
        if (chosen != null) listOf(chosen) else matchedGuides
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Diet, Movement & Checkup Routines",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Aligned with your recorded focus: ${activePatient.chronicConditions.ifEmpty { listOf("General Wellness") }.joinToString(", ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        item {
            NonEmergencyBanner(text = stringResource(R.string.routine_coordination_notice))
        }

        item {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CareRoutineCatalog.allGuides.forEach { guide ->
                    val isMatched = activePatient.chronicConditions.any {
                        it.contains(guide.condition, ignoreCase = true)
                    }
                    FilterChip(
                        selected = selectedConditionFilter == guide.condition,
                        onClick = { selectedConditionFilter = guide.condition },
                        label = {
                            Text(if (isMatched) "${guide.condition} ★" else guide.condition)
                        },
                        modifier = Modifier.testTag("routine_chip_${guide.condition}")
                    )
                }
            }
        }

        items(displayedGuides, key = { it.condition }) { guide ->
            // Diet Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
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
                            Icon(Icons.Default.Restaurant, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Text("Recommended Diet Guide", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        }
                        StatusPill(
                            text = guide.condition.uppercase(),
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                    Text(guide.dietFocus, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    guide.dietIdeas.forEach { tip ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "• $tip",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onAddRoutineReminder(
                                "${guide.condition} meal plate check",
                                ReminderCategory.DIET_ROUTINE,
                                "01:00 PM"
                            )
                        },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Daily Meal Reminder")
                    }
                }
            }

            Spacer(Modifier.padding(vertical = 6.dp))

            // Exercise Routine Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DirectionsRun, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary)
                        Text("Exercise & Movement Routine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(guide.exerciseRoutine, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    guide.exerciseSteps.forEachIndexed { idx, step ->
                        Text(
                            text = "${idx + 1}. $step",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            onAddRoutineReminder(
                                "${guide.condition}: ${guide.exerciseRoutine.take(50)}",
                                ReminderCategory.EXERCISE,
                                "05:30 PM"
                            )
                        },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_exercise_reminder_button")
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Exercise Reminder")
                    }
                }
            }

            Spacer(Modifier.padding(vertical = 6.dp))

            // Routine Checkups Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Recommended Checkup Cadence", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    }
                    Text(guide.checkupCadence, style = MaterialTheme.typography.bodyMedium)
                    HorizontalDivider()
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                onAddRoutineReminder(
                                    "${guide.condition} scheduled checkup",
                                    ReminderCategory.CHECKUP,
                                    "Monthly"
                                )
                            },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Remind Me")
                        }
                        androidx.compose.material3.Button(
                            onClick = { onBookCheckupClick("${guide.condition} routine checkup") },
                            enabled = !isMutating,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("routine_book_checkup_button")
                        ) {
                            Text("Book Checkup")
                        }
                    }
                }
            }
        }
    }
}
