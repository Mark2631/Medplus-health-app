package com.example.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AccountType
import com.example.data.model.FacilityTier
import com.example.ui.components.InstitutionOnboardingScreen

@Composable
fun AccountOnboardingFlow(
    initialAccountType: AccountType?,
    defaultDisplayName: String,
    isMutating: Boolean,
    onSelectAccountType: (AccountType) -> Unit,
    onSaveInstitution: (
        name: String,
        county: String,
        tier: FacilityTier,
        bedCount: Long,
        registrationCode: String,
        phoneSupport: String?
    ) -> Unit,
    onSetupIndividual: (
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
    ) -> Unit,
    onSignOut: () -> Unit
) {
    var chosenType by remember(initialAccountType) { mutableStateOf(initialAccountType) }

    when (chosenType) {
        null -> {
            AccountTypeSelectionScreen(
                displayName = defaultDisplayName,
                onChoose = { type ->
                    chosenType = type
                    onSelectAccountType(type)
                },
                onSignOut = onSignOut
            )
        }
        AccountType.INSTITUTION -> {
            BackHandler { chosenType = null }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { chosenType = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to account type")
                    }
                    Text(
                        text = "Change Account Type",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                InstitutionOnboardingScreen(
                    defaultActorName = defaultDisplayName,
                    isMutating = isMutating,
                    onSaveInstitution = onSaveInstitution
                )
            }
        }
        AccountType.INDIVIDUAL -> {
            BackHandler { chosenType = null }
            IndividualOnboardingScreen(
                defaultFullName = defaultDisplayName,
                isMutating = isMutating,
                onBackToChoice = { chosenType = null },
                onCompleteSetup = onSetupIndividual
            )
        }
    }
}

@Composable
private fun AccountTypeSelectionScreen(
    displayName: String,
    onChoose: (AccountType) -> Unit,
    onSignOut: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "Welcome to Med+",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Signed in as $displayName. Choose how you will use Med+:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AccountChoiceCard(
            icon = Icons.Default.Favorite,
            badge = "PERSONAL DAILY CARE",
            title = "Sign up as an Individual",
            description = "Book clinic appointments, follow your medication program with No-Skip Streaks, receive checkup & refill renewal alerts, follow condition-matched diet & movement routines, and message your clinic team.",
            ctaLabel = "Continue as Individual",
            accentPrimary = false,
            testTagName = "choose_individual_account_button",
            onClick = { onChoose(AccountType.INDIVIDUAL) }
        )

        AccountChoiceCard(
            icon = Icons.Default.Business,
            badge = "CLINIC OR HOSPITAL WORKSPACE",
            title = "Sign up as an Institution",
            description = "Set up a role-based coordination desk for clinicians, nurses, pharmacists, and receptionists — with append-only encounters, explicit patient release gates, Care Inbox, and audit logs.",
            ctaLabel = "Continue as Institution",
            accentPrimary = true,
            testTagName = "choose_institution_account_button",
            onClick = { onChoose(AccountType.INSTITUTION) }
        )

        Spacer(Modifier.height(4.dp))
        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Use a different Google account")
        }
    }
}

@Composable
private fun AccountChoiceCard(
    icon: ImageVector,
    badge: String,
    title: String,
    description: String,
    ctaLabel: String,
    accentPrimary: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val container = if (accentPrimary) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.tertiaryContainer
    val onContainer = if (accentPrimary) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onTertiaryContainer

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(22.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, container, RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(container),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = onContainer, modifier = Modifier.size(24.dp))
                }
                Column {
                    Surface(color = container, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            text = badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = onContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag(testTagName)
            ) {
                Text(ctaLabel)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IndividualOnboardingScreen(
    defaultFullName: String,
    isMutating: Boolean,
    onBackToChoice: () -> Unit,
    onCompleteSetup: (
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
    ) -> Unit
) {
    var fullName by remember { mutableStateOf(defaultFullName) }
    var phone by remember { mutableStateOf("+254712000000") }
    var birthYearText by remember { mutableStateOf("1984") }
    var sex by remember { mutableStateOf("FEMALE") }
    var selectedConditions by remember { mutableStateOf(setOf("Hypertension")) }
    var clinicName by remember { mutableStateOf("Nairobi West Care Clinic") }
    var county by remember { mutableStateOf("Nairobi") }

    // Optional initial clinician-prescribed medication so their Med Program starts populated if desired
    var includeMed by remember { mutableStateOf(true) }
    var medName by remember { mutableStateOf("Amlodipine") }
    var medDosage by remember { mutableStateOf("5 mg") }
    var medFrequency by remember { mutableStateOf("Once daily (Morning)") }
    var medDaysText by remember { mutableStateOf("30") }
    var prescriber by remember { mutableStateOf("Dr. Wanjiku Mwangi") }

    val conditionsCatalog = listOf("Hypertension", "Type 2 Diabetes", "Asthma", "Cardiac Care", "General Wellness")
    val counties = listOf("Nairobi", "Kiambu", "Mombasa", "Kisumu", "Nakuru")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(onClick = onBackToChoice) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to account choice")
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.tertiaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
            }
            Column {
                Text(
                    text = "Set up your Personal Care Space",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Tailored for daily medications, streaks, routines & clinic visits",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Personal Details", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("individual_name_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone Number") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                    OutlinedTextField(
                        value = birthYearText,
                        onValueChange = { birthYearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Birth Year") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("FEMALE" to "Female", "MALE" to "Male", "OTHER" to "Other").forEach { (key, label) ->
                        FilterChip(
                            selected = sex == key,
                            onClick = { sex = key },
                            label = { Text(label) }
                        )
                    }
                }

                Text(
                    text = "Care Focus / Conditions (for diet & exercise routines)",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    conditionsCatalog.forEach { cond ->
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
                    value = clinicName,
                    onValueChange = { clinicName = it },
                    label = { Text("Primary Clinic or Doctor's Facility") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    counties.forEach { c ->
                        FilterChip(
                            selected = county == c,
                            onClick = { county = c },
                            label = { Text(c) }
                        )
                    }
                }
            }
        }

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(20.dp)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        Text("Current Prescribed Medication", style = MaterialTheme.typography.titleMedium)
                    }
                    FilterChip(
                        selected = includeMed,
                        onClick = { includeMed = !includeMed },
                        label = { Text(if (includeMed) "Included" else "Skip") }
                    )
                }
                if (includeMed) {
                    Text(
                        "Add a medication already prescribed by your clinician to start tracking No-Skip Streaks & renewal alerts right away.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = medName,
                        onValueChange = { medName = it },
                        label = { Text("Medication Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = medDosage,
                            onValueChange = { medDosage = it },
                            label = { Text("Dosage") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = medDaysText,
                            onValueChange = { medDaysText = it.filter { ch -> ch.isDigit() }.take(3) },
                            label = { Text("Supply Days") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = medFrequency,
                        onValueChange = { medFrequency = it },
                        label = { Text("Schedule / Frequency") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = prescriber,
                        onValueChange = { prescriber = it },
                        label = { Text("Prescribing Clinician") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Button(
            onClick = {
                val yob = birthYearText.toLongOrNull()?.coerceIn(1900L, 2026L) ?: 1984L
                val days = medDaysText.toLongOrNull()?.coerceIn(1L, 365L) ?: 30L
                onCompleteSetup(
                    fullName,
                    phone,
                    yob,
                    sex,
                    selectedConditions.toList(),
                    clinicName,
                    county,
                    if (includeMed) medName else null,
                    if (includeMed) medDosage else null,
                    if (includeMed) medFrequency else null,
                    days,
                    if (includeMed) prescriber else null
                )
            },
            enabled = !isMutating && fullName.trim().length >= 2 && phone.trim().length >= 4,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("create_individual_workspace_button")
        ) {
            Text(if (isMutating) "Setting up your Care Space..." else "Start My Med+ Care Space")
        }
        Spacer(Modifier.height(16.dp))
    }
}
