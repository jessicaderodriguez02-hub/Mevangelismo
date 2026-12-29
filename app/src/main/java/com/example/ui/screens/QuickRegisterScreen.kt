package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.model.DecisionDraft
import com.example.model.DecisionType
import com.example.model.STANDARD_AGE_RANGES
import com.example.model.EVENT_SEMILLA_HOGAR
import com.example.model.STANDARD_EVENT_ACTIVITIES
import com.example.model.UserRole
import com.example.ui.components.DecisionTypeBadge
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.DawnAmberContent
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private data class RegisteredDecisionSuccess(
    val decisionId: String,
    val draft: DecisionDraft
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRegisterScreen(
    isSaving: Boolean,
    onSubmitDecision: (DecisionDraft, onSuccess: (decisionId: String) -> Unit) -> Unit,
    onViewDecision: (String) -> Unit,
    modifier: Modifier = Modifier,
    semillas: List<com.example.model.Semilla> = emptyList(),
    defaultSemillaId: String? = null,
    userRole: UserRole = UserRole.LEADER,
    hasAdminSemillaPermission: Boolean = false,
    prefilledName: String? = null,
    onConsumePrefilledName: () -> Unit = {}
) {
    var selectedType by remember { mutableStateOf(DecisionType.ACCEPTANCE) }
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var selectedAgeRange by remember { mutableStateOf<String?>(null) }
    var customEvents by remember { mutableStateOf<List<String>>(emptyList()) }
    val allEvents = remember(customEvents) {
        (STANDARD_EVENT_ACTIVITIES + customEvents).distinct()
    }
    var eventOrService by remember { mutableStateOf(STANDARD_EVENT_ACTIVITIES.first()) }
    var isCustomEventSelected by remember { mutableStateOf(false) }
    var selectedSemilla by remember { mutableStateOf<com.example.model.Semilla?>(null) }
    var userTouchedSemilla by remember(defaultSemillaId) { mutableStateOf(false) }
    var prayerRequest by remember { mutableStateOf("") }
    var selfAssign by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var successNotification by remember { mutableStateOf<RegisteredDecisionSuccess?>(null) }
    var currentTimestampMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val dateTimeFormatter = remember {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault())
    }
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(prefilledName) {
        val incoming = prefilledName?.trim()?.takeIf { it.isNotEmpty() } ?: return@LaunchedEffect
        fullName = incoming
        validationError = null
        onConsumePrefilledName()
    }

    LaunchedEffect(Unit) {
        while (true) {
            currentTimestampMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val isSemillaHogarEvent = eventOrService.trim().equals(EVENT_SEMILLA_HOGAR, ignoreCase = true)
    val canRegisterInSemillaEvent = userRole.isAdminOrAbove ||
        (userRole.isSemillaLeader && semillas.isNotEmpty()) ||
        (userRole == UserRole.MEMBER && hasAdminSemillaPermission)
    val isBlockedBySemillaPermission = isSemillaHogarEvent && !canRegisterInSemillaEvent

    LaunchedEffect(isSemillaHogarEvent) {
        if (!isSemillaHogarEvent) {
            selectedSemilla = null
            userTouchedSemilla = false
        } else if (!userTouchedSemilla) {
            selectedSemilla = defaultSemillaId?.let { id ->
                semillas.firstOrNull { it.id == id }
            }
        }
    }

    LaunchedEffect(semillas, defaultSemillaId) {
        val currentSelected = selectedSemilla
        if (isSemillaHogarEvent && !userTouchedSemilla) {
            selectedSemilla = defaultSemillaId?.let { id ->
                semillas.firstOrNull { it.id == id }
            }
        } else if (currentSelected != null) {
            selectedSemilla = semillas.firstOrNull { it.id == currentSelected.id }
        }
    }

    fun resetForm() {
        fullName = ""
        phone = ""
        email = ""
        address = ""
        selectedAgeRange = null
        prayerRequest = ""
        validationError = null
    }

    fun submitCurrentForm() {
        val cleanName = fullName.trim()
        val cleanPhone = phone.trim()
        val cleanEvent = eventOrService.trim()
        when {
            isBlockedBySemillaPermission ->
                validationError = if (userRole.isSemillaLeader) {
                    "Aún no tienes una semilla asignada. Selecciona otro culto o actividad distinto a Semilla / Hogar."
                } else {
                    "Solo tienes permitido registrar en otros cultos o actividades. Solicita permiso a un Administrador para registrar en Semilla / Hogar."
                }
            userRole.isSemillaLeader && isSemillaHogarEvent && selectedSemilla == null ->
                validationError = "Para registrar en Semilla / Hogar debes seleccionar tu propia semilla."
            cleanName.length < 2 ->
                validationError = "Ingresa el nombre completo (mínimo 2 caracteres)."
            cleanPhone.length < 5 ->
                validationError = "Ingresa un teléfono o WhatsApp válido (mínimo 5 caracteres)."
            cleanEvent.length < 2 ->
                validationError = "Indica el culto o actividad donde tomó la decisión."
            else -> {
                focusManager.clearFocus()
                keyboardController?.hide()
                val captureMillis = System.currentTimeMillis()
                currentTimestampMillis = captureMillis
                if (cleanEvent !in allEvents) {
                    customEvents = (customEvents + cleanEvent).distinct()
                    isCustomEventSelected = false
                }
                val draft = DecisionDraft(
                    fullName = cleanName,
                    phone = cleanPhone,
                    email = email,
                    address = address,
                    ageRange = selectedAgeRange,
                    decisionType = selectedType,
                    eventOrService = cleanEvent,
                    prayerRequest = prayerRequest,
                    selfAssign = selfAssign,
                    semillaId = selectedSemilla?.id,
                    semillaName = selectedSemilla?.name,
                    semillaLatitude = selectedSemilla?.latitude,
                    semillaLongitude = selectedSemilla?.longitude,
                    registeredAtMillis = captureMillis
                )
                onSubmitDecision(draft) { decisionId ->
                    resetForm()
                    successNotification = RegisteredDecisionSuccess(
                        decisionId = decisionId,
                        draft = draft
                    )
                }
            }
        }
    }

    successNotification?.let { notice ->
        DecisionSuccessNotificationDialog(
            notice = notice,
            formattedDateTime = dateTimeFormatter.format(Date(notice.draft.registeredAtMillis)),
            onDismiss = { successNotification = null },
            onViewCard = {
                val id = notice.decisionId
                successNotification = null
                if (id.isNotBlank()) {
                    onViewDecision(id)
                }
            }
        )
    }

    val density = LocalDensity.current
    var pinSubmitBar by remember { mutableStateOf(true) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .onSizeChanged { size ->
                val heightDp = with(density) { size.height.toDp() }
                val shouldPin = heightDp >= 260.dp
                if (pinSubmitBar != shouldPin) {
                    pinSubmitBar = shouldPin
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Box(
                contentAlignment = Alignment.TopCenter,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 600.dp)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
            Text(
                text = "Nueva decisión de fe",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Registro rápido diseñado para cultos, congresos o evangelismo en calle.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Fecha y hora de registro: ${dateTimeFormatter.format(Date(currentTimestampMillis))}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Selector destacado del tipo de decisión
            Text(
                text = "Tipo de decisión",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                DecisionTypeChoiceCard(
                    type = DecisionType.ACCEPTANCE,
                    selected = selectedType == DecisionType.ACCEPTANCE,
                    onClick = { selectedType = DecisionType.ACCEPTANCE },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("type_acceptance_card")
                )
                DecisionTypeChoiceCard(
                    type = DecisionType.RECONCILIATION,
                    selected = selectedType == DecisionType.RECONCILIATION,
                    onClick = { selectedType = DecisionType.RECONCILIATION },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("type_reconciliation_card")
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    OutlinedTextField(
                        value = fullName,
                        onValueChange = {
                            fullName = it
                            validationError = null
                        },
                        label = { Text("Nombre completo *") },
                        placeholder = { Text("Ej. María Fernanda López") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_name_input")
                    )

                    OutlinedTextField(
                        value = phone,
                        onValueChange = {
                            phone = it
                            validationError = null
                        },
                        label = { Text("Teléfono o WhatsApp *") },
                        placeholder = { Text("Ej. +52 55 1234 5678") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Phone, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_phone_input")
                    )

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("Correo electrónico (opcional)") },
                        placeholder = { Text("nombre@correo.com") },
                        leadingIcon = {
                            Icon(Icons.Rounded.Email, contentDescription = null)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Email,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_email_input")
                    )

                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Dirección (opcional)") },
                        placeholder = { Text("Ej. Col. Centro, Calle Hidalgo #45") },
                        leadingIcon = {
                            Icon(Icons.Rounded.LocationOn, contentDescription = null)
                        },
                        maxLines = 2,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Sentences,
                            imeAction = ImeAction.Next
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_address_input")
                    )

                    Column {
                        Text(
                            text = "Rango de edad (opcional)",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            STANDARD_AGE_RANGES.forEach { range ->
                                FilterChip(
                                    selected = selectedAgeRange == range,
                                    onClick = {
                                        selectedAgeRange =
                                            if (selectedAgeRange == range) null else range
                                    },
                                    label = { Text(range) }
                                )
                            }
                        }
                    }

                    Column {
                        Text(
                            text = "Culto o actividad *",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allEvents.forEach { preset ->
                                val isLockedPreset = preset == EVENT_SEMILLA_HOGAR && !canRegisterInSemillaEvent
                                FilterChip(
                                    selected = !isCustomEventSelected && eventOrService.trim() == preset,
                                    onClick = {
                                        eventOrService = preset
                                        isCustomEventSelected = false
                                        validationError = null
                                    },
                                    leadingIcon = if (isLockedPreset) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Lock,
                                                contentDescription = "Requiere permiso",
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(preset) }
                                )
                            }
                            FilterChip(
                                selected = isCustomEventSelected || eventOrService.trim() !in allEvents,
                                onClick = {
                                    isCustomEventSelected = true
                                    if (eventOrService.trim() in allEvents) {
                                        eventOrService = ""
                                    }
                                    validationError = null
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("Otro") },
                                modifier = Modifier.testTag("event_chip_other")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        val trimmedEvent = eventOrService.trim()
                        val canPinCustom = trimmedEvent.length >= 2 && trimmedEvent !in allEvents
                        OutlinedTextField(
                            value = eventOrService,
                            onValueChange = {
                                eventOrService = it
                                isCustomEventSelected = it.trim() !in allEvents
                                validationError = null
                            },
                            label = {
                                Text(
                                    if (isCustomEventSelected) "Escribe otro culto o actividad *"
                                    else "Nombre del servicio o evento"
                                )
                            },
                            placeholder = { Text("Ej. Vigilia, Campaña, Aniversario...") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Church, contentDescription = null)
                            },
                            trailingIcon = {
                                when {
                                    canPinCustom -> {
                                        TextButton(
                                            onClick = {
                                                customEvents = (customEvents + trimmedEvent).distinct()
                                                eventOrService = trimmedEvent
                                                isCustomEventSelected = false
                                            },
                                            modifier = Modifier.testTag("pin_custom_event_button")
                                        ) {
                                            Text("Agregar")
                                        }
                                    }
                                    eventOrService.isNotEmpty() -> {
                                        IconButton(
                                            onClick = {
                                                eventOrService = ""
                                                isCustomEventSelected = true
                                            }
                                        ) {
                                            Icon(
                                                Icons.Rounded.Clear,
                                                contentDescription = "Limpiar culto o actividad"
                                            )
                                        }
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("decision_event_input")
                        )
                        if (isBlockedBySemillaPermission) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                color = DawnAmberContainer.copy(alpha = 0.72f),
                                contentColor = DawnAmberContent,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, DawnAmber.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("semilla_permission_warning")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = DawnAmber,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = if (userRole.isSemillaLeader) {
                                                "Aún no tienes una semilla asignada"
                                            } else {
                                                "Solo puedes registrar en otros cultos"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (userRole.isSemillaLeader) {
                                                "Puedes registrar nuevos creyentes en cualquier otro culto o actividad distinto a Semilla / Hogar, o pedir al Administrador que te asigne tu semilla."
                                            } else {
                                                "Tienes permitido registrar nuevos creyentes en otros cultos o actividades, excepto en Semilla / Hogar, a no ser que un Administrador te otorgue permiso."
                                            },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (semillas.isNotEmpty()) {
                        Column {
                            Text(
                                text = if (userRole.isSemillaLeader) {
                                    "Semilla / Grupo en hogar (solo la tuya)"
                                } else {
                                    "Semilla / Grupo en hogar (opcional)"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = selectedSemilla == null,
                                    onClick = {
                                        userTouchedSemilla = true
                                        selectedSemilla = null
                                    },
                                    label = { Text("Ninguna") },
                                    modifier = Modifier.testTag("register_semilla_chip_none")
                                )
                                semillas.forEach { sem ->
                                    FilterChip(
                                        selected = selectedSemilla?.id == sem.id,
                                        onClick = {
                                            userTouchedSemilla = true
                                            selectedSemilla = if (selectedSemilla?.id == sem.id) null else sem
                                        },
                                        label = { Text("${sem.name} (${sem.zone})") },
                                        modifier = Modifier.testTag("register_semilla_chip_${sem.id}")
                                    )
                                }
                            }
                            if (userRole == UserRole.MEMBER && hasAdminSemillaPermission) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Permiso activo del Administrador para registrar en Semilla / Hogar.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OliveSage
                                )
                            }
                        }
                    } else if (userRole == UserRole.MEMBER && !hasAdminSemillaPermission) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Semilla / Grupo en hogar: Ninguna (requiere permiso del Administrador).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = prayerRequest,
                        onValueChange = { prayerRequest = it },
                        label = { Text("Petición de oración u observación (opcional)") },
                        placeholder = { Text("Ej. Orar por su familia, prefiere llamada en la tarde...") },
                        leadingIcon = {
                            Icon(Icons.Rounded.VolunteerActivism, contentDescription = null)
                        },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("decision_prayer_input")
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        onClick = { selfAssign = !selfAssign },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            Checkbox(
                                checked = selfAssign,
                                onCheckedChange = { selfAssign = it }
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Column {
                                Text(
                                    text = "Asignarme este seguimiento",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Aparecerá de inmediato en tu lista de \"Mis asignados\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (!pinSubmitBar) {
                        QuickRegisterSubmitSection(
                            validationError = validationError,
                            isSaving = isSaving,
                            enabled = !isBlockedBySemillaPermission,
                            onSubmit = ::submitCurrentForm
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
                }
            }

            if (pinSubmitBar) {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                        )
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            QuickRegisterSubmitSection(
                                validationError = validationError,
                                isSaving = isSaving,
                                enabled = !isBlockedBySemillaPermission,
                                onSubmit = ::submitCurrentForm,
                                modifier = Modifier
                                    .widthIn(max = 600.dp)
                                    .fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickRegisterSubmitSection(
    validationError: String?,
    isSaving: Boolean,
    enabled: Boolean = true,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier
    ) {
        if (validationError != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = validationError,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        Button(
            onClick = onSubmit,
            enabled = enabled && !isSaving,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("save_decision_button")
        ) {
            if (isSaving) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text("Guardando...")
            } else {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Guardar decisión",
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }
}

@Composable
private fun DecisionTypeChoiceCard(
    type: DecisionType,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAcceptance = type == DecisionType.ACCEPTANCE
    val accent = if (isAcceptance) DawnAmber else OliveSage
    val container = if (isAcceptance) DawnAmberContainer else OliveSageContainer
    val icon = if (isAcceptance) Icons.Rounded.Favorite else Icons.Rounded.Handshake

    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (selected) container else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) accent else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
        ),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = type.labelEs,
                tint = accent,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = type.labelEs,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = type.subtitleEs,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DecisionSuccessNotificationDialog(
    notice: RegisteredDecisionSuccess,
    formattedDateTime: String,
    onDismiss: () -> Unit,
    onViewCard: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.5.dp, OliveSage.copy(alpha = 0.7f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("decision_success_dialog")
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(68.dp)
                        .background(OliveSageContainer, CircleShape)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = OliveSage,
                        modifier = Modifier.size(40.dp)
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "¡Decisión tomada con éxito!",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurface
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = notice.draft.fullName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.primary
                )

                Spacer(modifier = Modifier.height(8.dp))

                DecisionTypeBadge(type = notice.draft.decisionType)

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = notice.draft.eventOrService,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formattedDateTime,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onViewCard,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("success_dialog_view_card_button")
                    ) {
                        Text("Ver ficha")
                    }
                    Button(
                        onClick = onDismiss,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("success_dialog_accept_button")
                    ) {
                        Text("Aceptar")
                    }
                }
            }
        }
    }
}
