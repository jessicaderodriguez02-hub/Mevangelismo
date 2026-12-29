package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Decision
import com.example.model.DecisionType
import com.example.model.FollowUpNote
import com.example.model.FollowUpStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.DecisionTypeBadge
import com.example.ui.components.EditDecisionDialog
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.FollowUpStatusBadge
import com.example.ui.components.WhatsAppComposerDialog
import com.example.ui.theme.OliveSage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DecisionDetailScreen(
    decisionState: UiState<Decision?>,
    role: UserRole,
    currentUserId: String,
    canRegisterInSemilla: Boolean = false,
    teamMembers: List<UserProfile>,
    isSaving: Boolean,
    onBack: () -> Unit,
    onStatusChange: (String, FollowUpStatus) -> Unit,
    onUpdateDetails: (
        decisionId: String,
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
        semillaLongitude: Double?,
        previousDecisionType: DecisionType?,
        previousSemillaId: String?,
        onDone: () -> Unit
    ) -> Unit,
    onAddNote: (Decision, String, onDone: () -> Unit) -> Unit,
    onDeleteNote: (Decision, String) -> Unit,
    onAssignMember: (String, UserProfile?) -> Unit,
    onDeleteDecision: (String, String?, DecisionType?, onDone: () -> Unit) -> Unit,
    semillas: List<com.example.model.Semilla> = emptyList()
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }

    var noteText by remember { mutableStateOf("") }
    var showAssigneeMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showWhatsAppDialog by remember { mutableStateOf(false) }
    var noteToDelete by remember { mutableStateOf<FollowUpNote?>(null) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                title = { Text("Ficha del nuevo convertido") },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("detail_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Volver"
                        )
                    }
                },
                actions = {
                    val decision = (decisionState as? UiState.Success)?.data
                    if (decision != null) {
                        val canEdit = role.isAdminOrAbove ||
                            (role.isSemillaLeader && decision.registeredByUid == currentUserId) ||
                            (role == UserRole.MEMBER && (decision.registeredByUid == currentUserId || decision.assignedToUid == currentUserId))
                        val canDelete = role.isAdminOrAbove ||
                            (role.isSemillaLeader && decision.registeredByUid == currentUserId)
                        if (canEdit) {
                            IconButton(
                                onClick = { showEditDialog = true },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("detail_edit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Modificar ficha",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        if (canDelete) {
                            IconButton(
                                onClick = { showDeleteDialog = true },
                                enabled = !isSaving,
                                modifier = Modifier.testTag("detail_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Eliminar registro",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        when (decisionState) {
            is UiState.Loading -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                EmptyMinistryState(
                    icon = Icons.Rounded.Person,
                    title = "No se pudo cargar el registro",
                    subtitle = decisionState.message,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }

            is UiState.Success -> {
                val decision = decisionState.data
                if (decision == null) {
                    EmptyMinistryState(
                        icon = Icons.Rounded.Person,
                        title = "Registro no encontrado",
                        subtitle = "Es posible que haya sido eliminado por el liderazgo.",
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    )
                } else {
                    val liveSemilla = remember(semillas, decision.semillaId) {
                        decision.semillaId?.let { id -> semillas.firstOrNull { it.id == id } }
                    }
                    if (showWhatsAppDialog) {
                        WhatsAppComposerDialog(
                            decision = decision,
                            semillaAddress = liveSemilla?.address,
                            onDismiss = { showWhatsAppDialog = false }
                        )
                    }

                    val canEditDecision = role.isAdminOrAbove ||
                        (role.isSemillaLeader && decision.registeredByUid == currentUserId) ||
                        (role == UserRole.MEMBER && (decision.registeredByUid == currentUserId || decision.assignedToUid == currentUserId))
                    val canDeleteDecision = role.isAdminOrAbove ||
                        (role.isSemillaLeader && decision.registeredByUid == currentUserId)
                    val editableSemillas = remember(semillas, role, currentUserId, canRegisterInSemilla) {
                        when {
                            role.isAdminOrAbove -> semillas
                            role.isSemillaLeader -> semillas.filter { it.leaderUid == currentUserId }
                            canRegisterInSemilla -> semillas
                            else -> emptyList()
                        }
                    }

                    if (showEditDialog && canEditDecision) {
                        EditDecisionDialog(
                            decision = decision,
                            isSaving = isSaving,
                            semillas = editableSemillas,
                            onDismiss = { showEditDialog = false },
                            onSave = { fullName, phone, email, address, ageRange, decisionType, eventOrService, prayerRequest, semillaId, semillaName, semillaLat, semillaLng ->
                                onUpdateDetails(
                                    decision.id,
                                    fullName,
                                    phone,
                                    email,
                                    address,
                                    ageRange,
                                    decisionType,
                                    eventOrService,
                                    prayerRequest,
                                    semillaId,
                                    semillaName,
                                    semillaLat,
                                    semillaLng,
                                    decision.parsedDecisionType,
                                    decision.semillaId
                                ) {
                                    showEditDialog = false
                                }
                            }
                        )
                    }

                    noteToDelete?.let { targetNote ->
                        AlertDialog(
                            onDismissRequest = { noteToDelete = null },
                            title = { Text("Eliminar nota") },
                            text = { Text("¿Deseas eliminar esta nota de seguimiento?") },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        onDeleteNote(decision, targetNote.id)
                                        noteToDelete = null
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("Eliminar")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { noteToDelete = null }) {
                                    Text("Cancelar")
                                }
                            }
                        )
                    }

                    if (showDeleteDialog) {
                        AlertDialog(
                            onDismissRequest = { showDeleteDialog = false },
                            title = { Text("Eliminar ficha") },
                            text = {
                                Text("¿Seguro que deseas eliminar toda la ficha de ${decision.fullName}? Esta acción no se puede deshacer.")
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        showDeleteDialog = false
                                        onDeleteDecision(
                                            decision.id,
                                            decision.semillaId,
                                            decision.parsedDecisionType,
                                            onBack
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    )
                                ) {
                                    Text("Eliminar")
                                }
                            },
                            dismissButton = {
                                TextButton(onClick = { showDeleteDialog = false }) {
                                    Text("Cancelar")
                                }
                            }
                        )
                    }

                    val statusLockedForMember =
                        !canEditDecision || (!role.isAdminOrAbove && decision.parsedStatus == FollowUpStatus.CONNECTED)

                    Box(
                        contentAlignment = Alignment.TopCenter,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .consumeWindowInsets(innerPadding)
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier
                                .widthIn(max = 640.dp)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            // Tarjeta principal de datos personales y contacto rápido
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.large,
                                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(18.dp)) {
                                    Row(
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        DecisionTypeBadge(type = decision.parsedDecisionType)
                                        FollowUpStatusBadge(status = decision.parsedStatus)
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = decision.fullName,
                                        style = MaterialTheme.typography.headlineSmall
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))

                                    InfoRow(
                                        icon = Icons.Rounded.Event,
                                        text = decision.eventOrService + (decision.ageRange?.let { " · $it" } ?: "")
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val registrationDateText = decision.registrationDate?.let {
                                        dateFormat.format(it)
                                    } ?: "Pendiente de sincronización"
                                    InfoRow(
                                        icon = Icons.Rounded.Schedule,
                                        text = "Fecha y hora de registro: $registrationDateText"
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    InfoRow(
                                        icon = Icons.Rounded.Person,
                                        text = "Registrado por ${decision.registeredByName}"
                                    )
                                    decision.email?.takeIf { it.isNotBlank() }?.let { mail ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        InfoRow(icon = Icons.Rounded.Email, text = mail)
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    InfoRow(
                                        icon = Icons.Rounded.LocationOn,
                                        text = "Dirección: ${decision.address?.takeIf { it.isNotBlank() } ?: "Sin especificar"}"
                                    )
                                    decision.semillaName?.takeIf { it.isNotBlank() }?.let { semName ->
                                        Spacer(modifier = Modifier.height(4.dp))
                                        val renamedNote = if (liveSemilla != null && liveSemilla.name != semName) {
                                            " (antes \"$semName\" · ahora \"${liveSemilla.name}\")"
                                        } else {
                                            ""
                                        }
                                        InfoRow(
                                            icon = Icons.Rounded.LocationOn,
                                            text = "Semilla: $semName$renamedNote"
                                        )
                                    }
                                    if (decision.semillaLatitude != null && decision.semillaLongitude != null) {
                                        val movedSemilla = liveSemilla != null && (
                                            kotlin.math.abs(liveSemilla.latitude - decision.semillaLatitude) > 0.00015 ||
                                                kotlin.math.abs(liveSemilla.longitude - decision.semillaLongitude) > 0.00015
                                            )
                                        val latFmt = com.example.model.SemillaGeo.formatCoord(decision.semillaLatitude)
                                        val lngFmt = com.example.model.SemillaGeo.formatCoord(decision.semillaLongitude)
                                        Spacer(modifier = Modifier.height(4.dp))
                                        InfoRow(
                                            icon = Icons.Rounded.LocationOn,
                                            text = if (movedSemilla) {
                                                "Ubicación histórica conservada: $latFmt, $lngFmt"
                                            } else {
                                                "Coordenadas guardadas: $latFmt, $lngFmt"
                                            }
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                val label = Uri.encode("${decision.semillaName ?: "Semilla"} (registro histórico)")
                                                val geoUri = Uri.parse("geo:${decision.semillaLatitude},${decision.semillaLongitude}?q=${decision.semillaLatitude},${decision.semillaLongitude}($label)")
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Ver punto histórico en mapa")
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Button(
                                            onClick = {
                                                val dialIntent = Intent(
                                                    Intent.ACTION_DIAL,
                                                    Uri.parse("tel:${decision.phone}")
                                                )
                                                runCatching { context.startActivity(dialIntent) }
                                            },
                                            shape = MaterialTheme.shapes.medium,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("call_person_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Call,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Llamar")
                                        }

                                        Button(
                                            onClick = { showWhatsAppDialog = true },
                                            shape = MaterialTheme.shapes.medium,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = OliveSage,
                                                contentColor = MaterialTheme.colorScheme.onTertiary
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("whatsapp_person_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Chat,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("WhatsApp")
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    if (canEditDecision || canDeleteDecision) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            if (canEditDecision) {
                                                OutlinedButton(
                                                    onClick = { showEditDialog = true },
                                                    enabled = !isSaving,
                                                    shape = MaterialTheme.shapes.medium,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("card_edit_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Edit,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Modificar datos")
                                                }
                                            }

                                            if (canDeleteDecision) {
                                                OutlinedButton(
                                                    onClick = { showDeleteDialog = true },
                                                    enabled = !isSaving,
                                                    shape = MaterialTheme.shapes.medium,
                                                    colors = ButtonDefaults.outlinedButtonColors(
                                                        contentColor = MaterialTheme.colorScheme.error
                                                    ),
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("card_delete_button")
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = null,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text("Eliminar ficha")
                                                }
                                            }
                                        }
                                    } else {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Solo quien agregó este registro o un Administrador puede modificarlo o eliminarlo.",
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }

                                    decision.prayerRequest?.takeIf { it.isNotBlank() }?.let { prayer ->
                                        Spacer(modifier = Modifier.height(14.dp))
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.Top,
                                                modifier = Modifier.padding(12.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.VolunteerActivism,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column {
                                                    Text(
                                                        text = "Petición / Observación",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = prayer,
                                                        style = MaterialTheme.typography.bodyMedium
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Sección de asignación de encargado (Líder asigna; Miembro solo visualiza)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AssignmentInd,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Encargado de seguimiento",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = decision.assignedToName ?: "Sin asignar",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    if (role.isAdminOrAbove) {
                                        Box {
                                            OutlinedButton(
                                                onClick = { showAssigneeMenu = true },
                                                enabled = !isSaving,
                                                modifier = Modifier.testTag("assign_member_button")
                                            ) {
                                                Text(
                                                    if (decision.assignedToUid == null) "Asignar" else "Reasignar"
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showAssigneeMenu,
                                                onDismissRequest = { showAssigneeMenu = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Sin asignar") },
                                                    onClick = {
                                                        showAssigneeMenu = false
                                                        onAssignMember(decision.id, null)
                                                    }
                                                )
                                                teamMembers.filter { it.active }.forEach { member ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text("${member.name} (${member.parsedRole.labelEs})")
                                                        },
                                                        onClick = {
                                                            showAssigneeMenu = false
                                                            onAssignMember(decision.id, member)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Selector de estado de seguimiento
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Estado de seguimiento",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))

                                    if (statusLockedForMember) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = MaterialTheme.shapes.small,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(10.dp)
                                            ) {
                                                Icon(
                                                    Icons.Rounded.Lock,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (!canEditDecision) {
                                                        "No tienes permiso para cambiar el estado de este registro."
                                                    } else {
                                                        "Ya está en estado Semilla. Solo un líder puede reabrir este estado."
                                                    },
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                        }
                                    }

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        FollowUpStatus.entries.forEach { status ->
                                            val isSelected = decision.parsedStatus == status
                                            FilterChip(
                                                selected = isSelected,
                                                enabled = !isSaving && !statusLockedForMember && !isSelected,
                                                onClick = { onStatusChange(decision.id, status) },
                                                label = { Text(status.labelEs) },
                                                modifier = Modifier.testTag("status_chip_${status.name.lowercase()}")
                                            )
                                        }
                                    }
                                }
                            }

                            // Bitácora de notas de discipulado
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.AutoMirrored.Rounded.Notes,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Notas de discipulado (${decision.followUpNotes.size}/30)",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(10.dp))

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        OutlinedTextField(
                                            value = noteText,
                                            onValueChange = { noteText = it },
                                            placeholder = { Text("Ej. Respondió llamada, invitada a la semilla...") },
                                            maxLines = 3,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("add_note_input")
                                        )
                                        IconButton(
                                            onClick = {
                                                val trimmed = noteText.trim()
                                                if (trimmed.length >= 2) {
                                                    onAddNote(decision, trimmed) { noteText = "" }
                                                }
                                            },
                                            enabled = !isSaving && canEditDecision && noteText.trim().length >= 2 && decision.followUpNotes.size < 30,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("send_note_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Guardar nota",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }

                                    if (decision.followUpNotes.isEmpty()) {
                                        Spacer(modifier = Modifier.height(12.dp))
                                        Text(
                                            text = "Aún no hay notas de seguimiento registradas.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.height(14.dp))
                                        decision.followUpNotes.sortedByDescending { it.createdAtMillis }
                                            .forEachIndexed { index, note ->
                                                if (index > 0) {
                                                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                                }
                                                NoteItem(
                                                    note = note,
                                                    formattedDate = dateFormat.format(Date(note.createdAtMillis)),
                                                    canDelete = role.isAdminOrAbove || note.authorUid == currentUserId,
                                                    onDelete = { noteToDelete = note }
                                                )
                                            }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InfoRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun NoteItem(
    note: FollowUpNote,
    formattedDate: String,
    canDelete: Boolean,
    onDelete: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = note.authorName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = formattedDate,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canDelete) {
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Eliminar nota",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = note.comment,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
