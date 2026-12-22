package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.Decision
import com.example.model.DecisionType
import com.example.model.STANDARD_AGE_RANGES
import com.example.model.STANDARD_EVENT_ACTIVITIES

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditDecisionDialog(
    decision: Decision,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    semillas: List<com.example.model.Semilla> = emptyList(),
    onSave: (
        fullName: String,
        phone: String,
        email: String?,
        address: String?,
        ageRange: String?,
        decisionType: DecisionType,
        eventOrService: String,
        prayerRequest: String?,
        semillaId: String?,
        semillaName: String?,
        semillaLatitude: Double?,
        semillaLongitude: Double?
    ) -> Unit
) {
    var fullName by remember(decision.id) { mutableStateOf(decision.fullName) }
    var phone by remember(decision.id) { mutableStateOf(decision.phone) }
    var email by remember(decision.id) { mutableStateOf(decision.email.orEmpty()) }
    var address by remember(decision.id) { mutableStateOf(decision.address.orEmpty()) }
    var ageRange by remember(decision.id) { mutableStateOf(decision.ageRange) }
    var decisionType by remember(decision.id) { mutableStateOf(decision.parsedDecisionType) }
    var eventOrService by remember(decision.id) { mutableStateOf(decision.eventOrService) }
    var selectedSemillaId by remember(decision.id) { mutableStateOf(decision.semillaId) }
    var selectedSemillaName by remember(decision.id) { mutableStateOf(decision.semillaName) }
    var selectedSemillaLat by remember(decision.id) { mutableStateOf(decision.semillaLatitude) }
    var selectedSemillaLng by remember(decision.id) { mutableStateOf(decision.semillaLongitude) }
    var prayerRequest by remember(decision.id) { mutableStateOf(decision.prayerRequest.orEmpty()) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Modificar información de la ficha") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Tipo de decisión",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DecisionType.entries.forEach { type ->
                        FilterChip(
                            selected = decisionType == type,
                            onClick = { decisionType = type },
                            label = { Text(type.labelEs) }
                        )
                    }
                }

                OutlinedTextField(
                    value = fullName,
                    onValueChange = {
                        fullName = it
                        errorMessage = null
                    },
                    label = { Text("Nombre completo *") },
                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_decision_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMessage = null
                    },
                    label = { Text("Teléfono o WhatsApp *") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Phone,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_decision_phone_input")
                )

                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Correo electrónico (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
                    trailingIcon = {
                        if (email.isNotEmpty()) {
                            IconButton(onClick = { email = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Borrar correo")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_decision_email_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dirección (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    trailingIcon = {
                        if (address.isNotEmpty()) {
                            IconButton(onClick = { address = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Borrar dirección")
                            }
                        }
                    },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Next
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_decision_address_input")
                )

                Column {
                    Text(
                        text = "Rango de edad (opcional — toca para quitar)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        STANDARD_AGE_RANGES.forEach { range ->
                            FilterChip(
                                selected = ageRange == range,
                                onClick = {
                                    ageRange = if (ageRange == range) null else range
                                },
                                label = { Text(range) }
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    val editEventChoices = remember(decision.eventOrService) {
                        (STANDARD_EVENT_ACTIVITIES + listOfNotNull(
                            decision.eventOrService.trim().takeIf { it.isNotEmpty() }
                        )).distinct()
                    }
                    Text(
                        text = "Culto o actividad *",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        editEventChoices.forEach { preset ->
                            FilterChip(
                                selected = eventOrService.trim() == preset,
                                onClick = {
                                    eventOrService = preset
                                    errorMessage = null
                                },
                                label = { Text(preset) }
                            )
                        }
                        FilterChip(
                            selected = eventOrService.trim() !in editEventChoices,
                            onClick = {
                                eventOrService = ""
                                errorMessage = null
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text("Otro") }
                        )
                    }
                    OutlinedTextField(
                        value = eventOrService,
                        onValueChange = {
                            eventOrService = it
                            errorMessage = null
                        },
                        label = { Text("Nombre del servicio o evento *") },
                        leadingIcon = { Icon(Icons.Rounded.Church, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("edit_decision_event_input")
                    )
                }

                if (semillas.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Semilla / Grupo en hogar (opcional)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = selectedSemillaId == null,
                                onClick = {
                                    selectedSemillaId = null
                                    selectedSemillaName = null
                                    selectedSemillaLat = null
                                    selectedSemillaLng = null
                                },
                                label = { Text("Ninguna") }
                            )
                            semillas.forEach { sem ->
                                FilterChip(
                                    selected = selectedSemillaId == sem.id,
                                    onClick = {
                                        selectedSemillaId = sem.id
                                        if (sem.id == decision.semillaId) {
                                            // Preserva nombre y coordenadas históricas del registro original
                                            selectedSemillaName = decision.semillaName ?: sem.name
                                            selectedSemillaLat = decision.semillaLatitude
                                            selectedSemillaLng = decision.semillaLongitude
                                        } else {
                                            selectedSemillaName = sem.name
                                            selectedSemillaLat = sem.latitude
                                            selectedSemillaLng = sem.longitude
                                        }
                                    },
                                    label = {
                                        Text(
                                            if (sem.id == decision.semillaId &&
                                                !decision.semillaName.isNullOrBlank() &&
                                                decision.semillaName != sem.name
                                            ) {
                                                "${decision.semillaName} (actual: ${sem.name})"
                                            } else {
                                                sem.name
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = prayerRequest,
                    onValueChange = { prayerRequest = it },
                    label = { Text("Petición u observación (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.VolunteerActivism, contentDescription = null) },
                    trailingIcon = {
                        if (prayerRequest.isNotEmpty()) {
                            IconButton(onClick = { prayerRequest = "" }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Borrar petición")
                            }
                        }
                    },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_decision_prayer_input")
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanName = fullName.trim()
                    val cleanPhone = phone.trim()
                    val cleanEvent = eventOrService.trim()
                    when {
                        cleanName.length < 2 ->
                            errorMessage = "El nombre completo debe tener al menos 2 caracteres."
                        cleanPhone.length < 5 ->
                            errorMessage = "Ingresa un teléfono válido (mínimo 5 caracteres)."
                        cleanEvent.length < 2 ->
                            errorMessage = "Indica el culto o actividad."
                        else -> onSave(
                            cleanName,
                            cleanPhone,
                            email.trim().ifEmpty { null },
                            address.trim().ifEmpty { null },
                            ageRange,
                            decisionType,
                            cleanEvent,
                            prayerRequest.trim().ifEmpty { null },
                            selectedSemillaId,
                            selectedSemillaName,
                            selectedSemillaLat,
                            selectedSemillaLng
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("confirm_edit_decision_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Guardar cambios")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving
            ) {
                Text("Cancelar")
            }
        }
    )
}
