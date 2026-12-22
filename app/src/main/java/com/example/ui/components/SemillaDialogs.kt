package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DecisionDraft
import com.example.model.DecisionType
import com.example.model.STANDARD_AGE_RANGES
import com.example.model.Semilla
import com.example.model.SemillaDraft
import com.example.model.SemillaGeo
import com.example.model.SemillaLogoStyle
import com.example.model.UserProfile
import com.example.ui.theme.MidnightNavy

private val DAYS_OF_WEEK_ES = listOf(
    "Lunes",
    "Martes",
    "Miércoles",
    "Jueves",
    "Viernes",
    "Sábado",
    "Domingo"
)

private fun normalizeSpanish(raw: String): String {
    return raw.lowercase()
        .replace('á', 'a')
        .replace('é', 'e')
        .replace('í', 'i')
        .replace('ó', 'o')
        .replace('ú', 'u')
}

private fun parseScheduleDay(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    val norm = normalizeSpanish(raw)
    return DAYS_OF_WEEK_ES.firstOrNull { day -> norm.contains(normalizeSpanish(day)) }
}

private fun parseScheduleTime(raw: String?): Pair<Int, Int>? {
    if (raw.isNullOrBlank()) return null
    val match = Regex("""(\d{1,2}):(\d{2})\s*([aApP]\.?[mM]\.?)?""").find(raw) ?: return null
    var hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    if (minute !in 0..59) return null
    val meridiem = match.groupValues[3].replace(".", "").lowercase()
    when (meridiem) {
        "pm" -> if (hour in 1..11) hour += 12
        "am" -> if (hour == 12) hour = 0
    }
    if (hour !in 0..23) return null
    return hour to minute
}

private fun formatTime12h(hour24: Int, minute: Int): String {
    val isPm = hour24 >= 12
    val h12 = when {
        hour24 == 0 -> 12
        hour24 > 12 -> hour24 - 12
        else -> hour24
    }
    val minStr = minute.toString().padStart(2, '0')
    return "$h12:$minStr ${if (isPm) "PM" else "AM"}"
}

private fun buildMeetingSchedule(day: String?, hour24: Int?, minute: Int?): String {
    val cleanDay = day?.trim()?.takeIf { it.isNotEmpty() }
    val timeStr = if (hour24 != null && minute != null) formatTime12h(hour24, minute) else null
    return listOfNotNull(cleanDay, timeStr).joinToString(" ")
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SemillaFormDialog(
    existing: Semilla?,
    initialCoordinates: Pair<Double, Double>?,
    teamMembers: List<UserProfile>,
    isAdmin: Boolean,
    isSaving: Boolean,
    availableZones: List<String> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (SemillaDraft) -> Unit
) {
    val startLat = existing?.latitude ?: initialCoordinates?.first ?: SemillaGeo.DEFAULT_CENTER_LAT
    val startLng = existing?.longitude ?: initialCoordinates?.second ?: SemillaGeo.DEFAULT_CENTER_LNG

    val presetZoneNames = remember { SemillaGeo.ZONE_PRESETS.map { it.name } }
    val customZoneChoices = remember(availableZones, existing?.zone) {
        buildList {
            availableZones.forEach { add(it.trim()) }
            existing?.zone?.trim()?.takeIf { it.isNotEmpty() }?.let { add(it) }
        }
            .filter { candidate ->
                candidate.isNotBlank() && presetZoneNames.none { it.equals(candidate, ignoreCase = true) }
            }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    var name by remember(existing?.id) { mutableStateOf(existing?.name.orEmpty()) }
    var zone by remember(existing?.id) {
        mutableStateOf(
            existing?.zone?.takeIf { it.isNotBlank() }
                ?: SemillaGeo.nearestZoneName(startLat, startLng)
        )
    }
    var useCustomZone by remember(existing?.id) {
        mutableStateOf(
            existing != null &&
                existing.zone.isNotBlank() &&
                presetZoneNames.none { it.equals(existing.zone, ignoreCase = true) } &&
                customZoneChoices.none { it.equals(existing.zone, ignoreCase = true) }
        )
    }
    var address by remember(existing?.id) { mutableStateOf(existing?.address.orEmpty()) }
    val initialScheduleDay = remember(existing?.id) { parseScheduleDay(existing?.meetingSchedule) }
    val initialScheduleTime = remember(existing?.id) { parseScheduleTime(existing?.meetingSchedule) }
    var selectedDay by remember(existing?.id) { mutableStateOf(initialScheduleDay) }
    var selectedHour by remember(existing?.id) { mutableStateOf(initialScheduleTime?.first) }
    var selectedMinute by remember(existing?.id) { mutableStateOf(initialScheduleTime?.second) }
    var schedule by remember(existing?.id) { mutableStateOf(existing?.meetingSchedule.orEmpty()) }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var latText by remember(existing?.id) { mutableStateOf(SemillaGeo.formatCoord(startLat)) }
    var lngText by remember(existing?.id) { mutableStateOf(SemillaGeo.formatCoord(startLng)) }
    var selectedLeaderUid by remember(existing?.id) { mutableStateOf(existing?.leaderUid) }
    var selectedLeaderName by remember(existing?.id) { mutableStateOf(existing?.leaderName) }
    var leaderPhone by remember(existing?.id) { mutableStateOf(existing?.leaderPhone.orEmpty()) }
    var active by remember(existing?.id) { mutableStateOf(existing?.active ?: true) }
    var showLeaderMenu by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = selectedHour ?: 18,
            initialMinute = selectedMinute ?: 30,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = { Text("Hora de reunión") },
            text = {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        selectedHour = timePickerState.hour
                        selectedMinute = timePickerState.minute
                        schedule = buildMeetingSchedule(selectedDay, selectedHour, selectedMinute)
                        showTimePickerDialog = false
                    },
                    modifier = Modifier.testTag("confirm_semilla_time_button")
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                when {
                    existing == null -> "Nueva Semilla"
                    isAdmin -> "Editar Semilla"
                    else -> "Ubicación y horario"
                }
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (isAdmin) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorMessage = null
                        },
                        label = { Text("Nombre de la Semilla *") },
                        placeholder = { Text("Ej. Semilla Betel") },
                        leadingIcon = { Icon(Icons.Rounded.Home, contentDescription = null) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("semilla_name_input")
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Municipio / Zona *",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            SemillaGeo.ZONE_PRESETS.forEach { preset ->
                                FilterChip(
                                    selected = !useCustomZone && zone.equals(preset.name, ignoreCase = true),
                                    onClick = {
                                        useCustomZone = false
                                        zone = preset.name
                                        if (existing == null && initialCoordinates == null) {
                                            latText = SemillaGeo.formatCoord(preset.latitude)
                                            lngText = SemillaGeo.formatCoord(preset.longitude)
                                        }
                                        errorMessage = null
                                    },
                                    label = { Text(preset.name) }
                                )
                            }
                            customZoneChoices.forEach { customName ->
                                FilterChip(
                                    selected = !useCustomZone && zone.equals(customName, ignoreCase = true),
                                    onClick = {
                                        useCustomZone = false
                                        zone = customName
                                        errorMessage = null
                                    },
                                    label = { Text(customName) }
                                )
                            }
                            FilterChip(
                                selected = useCustomZone,
                                onClick = {
                                    if (!useCustomZone) {
                                        val isKnown = presetZoneNames.any { it.equals(zone.trim(), ignoreCase = true) } ||
                                            customZoneChoices.any { it.equals(zone.trim(), ignoreCase = true) }
                                        if (isKnown) zone = ""
                                    }
                                    useCustomZone = true
                                    errorMessage = null
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Otro") },
                                modifier = Modifier.testTag("semilla_zone_other_chip")
                            )
                        }
                        if (useCustomZone) {
                            OutlinedTextField(
                                value = zone,
                                onValueChange = {
                                    zone = it
                                    errorMessage = null
                                },
                                label = { Text("Otro municipio o zona *") },
                                placeholder = { Text("Ej. El Refugio, Tacuba, Santa Ana") },
                                leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("semilla_custom_zone_input")
                            )
                        }
                    }
                } else if (existing != null) {
                    Text(
                        text = "${existing.name} · ${existing.zone}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Coordenadas geográficas
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Coordenadas exactas *",
                            style = MaterialTheme.typography.labelLarge
                        )
                        if (initialCoordinates != null) {
                            TextButton(
                                onClick = {
                                    latText = SemillaGeo.formatCoord(initialCoordinates.first)
                                    lngText = SemillaGeo.formatCoord(initialCoordinates.second)
                                    if (isAdmin) {
                                        useCustomZone = false
                                        zone = SemillaGeo.nearestZoneName(
                                            initialCoordinates.first,
                                            initialCoordinates.second
                                        )
                                    }
                                    errorMessage = null
                                }
                            ) {
                                Icon(
                                    Icons.Rounded.MyLocation,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Usar pin")
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = {
                                latText = it
                                errorMessage = null
                            },
                            label = { Text("Latitud") },
                            placeholder = { Text("13.9769") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("semilla_lat_input")
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = {
                                lngText = it
                                errorMessage = null
                            },
                            label = { Text("Longitud") },
                            placeholder = { Text("-89.7525") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("semilla_lng_input")
                        )
                    }
                    Text(
                        text = "Tip: También puedes tocar un municipio arriba o activar \"Ubicar\" en el mapa para fijar el pin.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dirección / Referencia") },
                    placeholder = { Text("Ej. Barrio El Calvario, casa #12") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    maxLines = 2,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_address_input")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_schedule_picker")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Día y hora de reunión",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        if (schedule.isNotBlank()) {
                            TextButton(
                                onClick = {
                                    selectedDay = null
                                    selectedHour = null
                                    selectedMinute = null
                                    schedule = ""
                                }
                            ) {
                                Text("Limpiar")
                            }
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        DAYS_OF_WEEK_ES.forEach { day ->
                            FilterChip(
                                selected = selectedDay == day,
                                onClick = {
                                    selectedDay = if (selectedDay == day) null else day
                                    schedule = buildMeetingSchedule(selectedDay, selectedHour, selectedMinute)
                                },
                                label = { Text(day) },
                                modifier = Modifier.testTag("semilla_day_chip_${normalizeSpanish(day)}")
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showTimePickerDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("semilla_time_picker_button")
                    ) {
                        Icon(
                            Icons.Rounded.AccessTime,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        val hourVal = selectedHour
                        val minVal = selectedMinute
                        Text(
                            text = if (hourVal != null && minVal != null) {
                                "Hora: ${formatTime12h(hourVal, minVal)} (cambiar)"
                            } else {
                                "Elegir hora con reloj"
                            }
                        )
                    }

                    if (schedule.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Horario seleccionado: $schedule",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                if (isAdmin) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showLeaderMenu = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("semilla_leader_picker")
                        ) {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = selectedLeaderName?.let { "Líder: $it" }
                                    ?: "Asignar líder de semilla (opcional)",
                                modifier = Modifier.weight(1f)
                            )
                            Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showLeaderMenu,
                            onDismissRequest = { showLeaderMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Sin asignar") },
                                onClick = {
                                    selectedLeaderUid = null
                                    selectedLeaderName = null
                                    showLeaderMenu = false
                                }
                            )
                            teamMembers.filter { it.active }.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text("${member.name} (${member.parsedRole.labelEs})") },
                                    onClick = {
                                        selectedLeaderUid = member.id
                                        selectedLeaderName = member.name
                                        if (leaderPhone.isBlank() && !member.effectiveWhatsApp.isNullOrBlank()) {
                                            leaderPhone = member.effectiveWhatsApp.orEmpty()
                                        }
                                        showLeaderMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = leaderPhone,
                    onValueChange = { leaderPhone = it },
                    label = { Text("Teléfono / WhatsApp del líder") },
                    placeholder = { Text("Ej. +503 7000 0000") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_leader_phone_input")
                )

                if (isAdmin) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Semilla activa",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Desactiva si está en pausa temporal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = active,
                            onCheckedChange = { active = it }
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val lat = SemillaGeo.parseCoordinate(latText)
                    val lng = SemillaGeo.parseCoordinate(lngText)
                    val cleanZone = zone.trim()
                    when {
                        isAdmin && name.trim().length < 2 ->
                            errorMessage = "Ingresa el nombre de la semilla (mínimo 2 caracteres)."
                        isAdmin && cleanZone.length < 2 ->
                            errorMessage = "Ingresa un municipio o zona válido (mínimo 2 caracteres)."
                        isAdmin && cleanZone.length > 80 ->
                            errorMessage = "El municipio o zona no puede superar los 80 caracteres."
                        !SemillaGeo.isValidCoordinates(lat, lng) ->
                            errorMessage = "Ingresa latitud (-90 a 90) y longitud (-180 a 180) válidas."
                        else -> onSave(
                            SemillaDraft(
                                id = existing?.id,
                                name = if (isAdmin) name.trim() else existing?.name.orEmpty(),
                                zone = if (isAdmin) cleanZone else existing?.zone.orEmpty(),
                                address = address.trim(),
                                meetingSchedule = schedule.trim(),
                                latitude = lat!!,
                                longitude = lng!!,
                                leaderUid = if (isAdmin) selectedLeaderUid else existing?.leaderUid,
                                leaderName = if (isAdmin) selectedLeaderName else existing?.leaderName,
                                leaderPhone = leaderPhone.trim().ifEmpty { null },
                                active = if (isAdmin) active else (existing?.active ?: true)
                            )
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_semilla_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(if (existing == null) "Crear semilla" else "Guardar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Diálogo rápido para que un líder de semilla o administrador agregue un nuevo convertido
 * o reconciliación vinculado directamente a esta Semilla.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickSemillaDecisionDialog(
    semilla: Semilla,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (DecisionDraft) -> Unit
) {
    var decisionType by remember { mutableStateOf(DecisionType.ACCEPTANCE) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var selectedAgeRange by remember { mutableStateOf<String?>(null) }
    var prayerRequest by remember { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Column {
                Text("Nuevo registro en Semilla")
                Text(
                    text = "${semilla.name} · ${semilla.zone}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    FilterChip(
                        selected = decisionType == DecisionType.ACCEPTANCE,
                        onClick = { decisionType = DecisionType.ACCEPTANCE },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Convertido") },
                        modifier = Modifier.testTag("semilla_quick_type_acceptance")
                    )
                    FilterChip(
                        selected = decisionType == DecisionType.RECONCILIATION,
                        onClick = { decisionType = DecisionType.RECONCILIATION },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Handshake,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Reconcilio") },
                        modifier = Modifier.testTag("semilla_quick_type_reconciliation")
                    )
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
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_quick_name_input")
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = {
                        phone = it
                        errorMessage = null
                    },
                    label = { Text("Teléfono o WhatsApp *") },
                    placeholder = { Text("Ej. +503 7000 0000") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_quick_phone_input")
                )

                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Dirección / Colonia (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.LocationOn, contentDescription = null) },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )

                Column {
                    Text(
                        text = "Rango de edad (opcional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        STANDARD_AGE_RANGES.forEach { range ->
                            FilterChip(
                                selected = selectedAgeRange == range,
                                onClick = {
                                    selectedAgeRange = if (selectedAgeRange == range) null else range
                                },
                                label = { Text(range) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = prayerRequest,
                    onValueChange = { prayerRequest = it },
                    label = { Text("Petición de oración (opcional)") },
                    leadingIcon = { Icon(Icons.Rounded.VolunteerActivism, contentDescription = null) },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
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
                    when {
                        cleanName.length < 2 ->
                            errorMessage = "Ingresa el nombre completo (mínimo 2 caracteres)."
                        cleanPhone.length < 5 ->
                            errorMessage = "Ingresa un teléfono válido (mínimo 5 caracteres)."
                        else -> onSubmit(
                            DecisionDraft(
                                fullName = cleanName,
                                phone = cleanPhone,
                                email = null,
                                address = address.trim().ifEmpty { null },
                                ageRange = selectedAgeRange,
                                decisionType = decisionType,
                                eventOrService = "Semilla / Hogar",
                                prayerRequest = prayerRequest.trim().ifEmpty { null },
                                selfAssign = true,
                                semillaId = semilla.id,
                                semillaName = semilla.name,
                                semillaLatitude = semilla.latitude,
                                semillaLongitude = semilla.longitude,
                                registeredAtMillis = System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("semilla_quick_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text("Registrar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Selector exclusivo del Super Administrador para escoger el logo global de todas las Semillas
 * en el mapa (Logo de Semilla o Logo de la Iglesia).
 */
@Composable
fun SemillaLogoPickerDialog(
    currentStyle: SemillaLogoStyle,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSelect: (SemillaLogoStyle) -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = { Text("Logo en el mapa de Semillas") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "El logo elegido se mostrará en la ubicación de cada Semilla para todo el equipo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SemillaLogoOptionCard(
                        title = "Logo de Semilla",
                        drawableRes = R.drawable.ic_semilla_logo,
                        isChurch = false,
                        selected = currentStyle == SemillaLogoStyle.SEMILLA,
                        enabled = !isSaving,
                        onClick = { onSelect(SemillaLogoStyle.SEMILLA) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("logo_option_semilla")
                    )
                    SemillaLogoOptionCard(
                        title = "Logo de la Iglesia",
                        drawableRes = R.drawable.ic_church_logo,
                        isChurch = true,
                        selected = currentStyle == SemillaLogoStyle.CHURCH,
                        enabled = !isSaving,
                        onClick = { onSelect(SemillaLogoStyle.CHURCH) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("logo_option_church")
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text("Cerrar")
            }
        }
    )
}

@Composable
private fun SemillaLogoOptionCard(
    title: String,
    drawableRes: Int,
    isChurch: Boolean,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
    val bgColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        modifier = modifier
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(if (isChurch) MidnightNavy else Color.White)
                    .border(2.dp, borderColor, CircleShape)
                    .padding(if (isChurch) 2.dp else 8.dp)
            ) {
                Image(
                    painter = painterResource(drawableRes),
                    contentDescription = title,
                    contentScale = if (isChurch) ContentScale.Crop else ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                textAlign = TextAlign.Center
            )
            if (selected) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Activo",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
