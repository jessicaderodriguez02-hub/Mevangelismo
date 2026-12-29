package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AuditoriumConfig
import com.example.model.SeatStatus
import com.example.model.WaitingGuest

private val QueueCardBg = Color(0xFF0E1B36)
private val QueueCardBorder = Color(0xFF33538F)
private val QueueFriendsFill = Color(0xFF0F3D24)
private val QueueFriendsBack = Color(0xFF16A34A)
private val QueueFriendsBorder = Color(0xFF4ADE80)
private val QueueFriendsLight = Color(0xFF86EFAC)
private val QueueVisitFill = Color(0xFF2D1657)
private val QueueVisitBack = Color(0xFF7C3AED)
private val QueueVisitBorder = Color(0xFFA78BFA)
private val QueueVisitLight = Color(0xFFD8B4FE)

/**
 * Tarjeta compacta de Recepción / En Espera para que el servidor de puerta
 * registre nombres y los ujieres puedan tocar un nombre para asignarle silla.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DoorQueueSummaryBanner(
    waitingGuests: List<WaitingGuest>,
    canEdit: Boolean,
    assigningGuestId: String?,
    onOpenCheckIn: () -> Unit,
    onSelectGuestToAssign: (WaitingGuest) -> Unit,
    modifier: Modifier = Modifier,
    canRegister: Boolean = canEdit
) {
    val allowRegister = canRegister || canEdit
    val friendsCount = remember(waitingGuests) { waitingGuests.count { it.status == SeatStatus.FRIENDS } }
    val visitsCount = remember(waitingGuests) { waitingGuests.count { it.status == SeatStatus.VISIT } }

    Surface(
        color = QueueCardBg,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (waitingGuests.isNotEmpty()) Color(0xFFF59E0B).copy(alpha = 0.55f) else QueueCardBorder.copy(alpha = 0.65f)
        ),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auditorium_door_queue_banner")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoorFront,
                    contentDescription = null,
                    tint = if (waitingGuests.isNotEmpty()) Color(0xFFFBBF24) else Color(0xFF93C5FD),
                    modifier = Modifier.size(20.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (waitingGuests.isEmpty()) {
                            "Recepción en puerta"
                        } else {
                            "En espera de silla (${waitingGuests.size})"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            waitingGuests.isEmpty() && allowRegister -> "Toma nombres de amigos o visitas antes de ubicarlos."
                            waitingGuests.isEmpty() -> "No hay invitados esperando silla."
                            canEdit -> "$friendsCount amigos · $visitsCount visitas · Toca un nombre para asignar silla."
                            else -> "$friendsCount amigos · $visitsCount visitas esperando ubicación."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFCBD5E1)
                    )
                }
                if (allowRegister) {
                    Button(
                        onClick = onOpenCheckIn,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFD97706),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("door_open_checkin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Registrar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            if (waitingGuests.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    waitingGuests.forEach { guest ->
                        val isVisit = guest.status == SeatStatus.VISIT
                        val isSelected = guest.id == assigningGuestId
                        val fill = if (isVisit) QueueVisitFill else QueueFriendsFill
                        val border = when {
                            isSelected -> Color(0xFFFBBF24)
                            isVisit -> QueueVisitBorder
                            else -> QueueFriendsBorder
                        }
                        val badgeColor = if (isVisit) QueueVisitLight else QueueFriendsLight
                        val typeShort = if (isVisit) "Visita" else "Amigo"

                        Surface(
                            color = if (isSelected) fill.copy(alpha = 1f) else fill.copy(alpha = 0.85f),
                            shape = RoundedCornerShape(999.dp),
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, border),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(
                                    enabled = canEdit,
                                    onClick = { onSelectGuestToAssign(guest) }
                                )
                                .testTag("waiting_guest_chip_${guest.id}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "$typeShort · ${guest.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (canEdit) {
                                    Icon(
                                        imageVector = Icons.Rounded.EventSeat,
                                        contentDescription = "Asignar silla a ${guest.name}",
                                        tint = if (isSelected) Color(0xFFFBBF24) else badgeColor,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Aviso destacado que aparece encima del mapa mientras se selecciona una silla para un invitado en espera.
 */
@Composable
fun DoorAssignmentActiveBanner(
    guest: WaitingGuest,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isVisit = guest.status == SeatStatus.VISIT
    val bgColor = if (isVisit) Color(0xFF31165E) else Color(0xFF0E3B22)
    val accent = if (isVisit) QueueVisitBorder else QueueFriendsBorder
    val typeLabel = if (isVisit) "Visita (Morado)" else "Amigos (Verde)"

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.5.dp, Color(0xFFFBBF24)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("auditorium_assignment_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.EventSeat,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Asignando silla: ${guest.name}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "$typeLabel · Toca cualquier silla del mapa para ubicarlo.",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
            TextButton(
                onClick = onCancel,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("auditorium_cancel_assignment_button")
            ) {
                Text("Cancelar", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
            }
        }
    }
}

/**
 * Modal rápido de Recepción en Puerta para anotar múltiples amigos o visitas en segundos,
 * ver la cola en tiempo real y pasar a asignar silla con un toque.
 */
@Composable
fun DoorCheckInDialog(
    waitingGuests: List<WaitingGuest>,
    onAddGuest: (name: String, status: SeatStatus) -> Boolean,
    onRemoveGuest: (guestId: String) -> Unit,
    onStartAssignGuest: (WaitingGuest) -> Unit,
    onDismiss: () -> Unit,
    onAddGroup: (names: List<String>, status: SeatStatus, groupLabel: String?) -> Int = { _, _, _ -> 0 },
    onStartAssignGroup: (List<WaitingGuest>) -> Unit = {},
    onSendToFollowUp: (String) -> Unit = {},
    canSendToFollowUp: Boolean = true,
    canAssignSeats: Boolean = true
) {
    var selectedStatus by remember { mutableStateOf(SeatStatus.FRIENDS) }
    var isGroupMode by remember { mutableStateOf(false) }
    var nameDraft by remember { mutableStateOf("") }
    var groupLabelDraft by remember { mutableStateOf("") }
    var localError by remember { mutableStateOf<String?>(null) }

    val submitGuest: () -> Unit = {
        val clean = AuditoriumConfig.sanitizeFriendName(nameDraft)
        when {
            clean == null -> {
                localError = "Escribe el nombre del amigo o visita."
            }
            waitingGuests.size >= AuditoriumConfig.MAX_WAITING_GUESTS -> {
                localError = "La lista de espera está llena (máx. ${AuditoriumConfig.MAX_WAITING_GUESTS})."
            }
            onAddGuest(clean, selectedStatus) -> {
                nameDraft = ""
                localError = null
            }
            else -> {
                localError = "No se pudo agregar el nombre."
            }
        }
    }

    val isVisitSelected = selectedStatus == SeatStatus.VISIT
    val activeAccent = if (isVisitSelected) QueueVisitBorder else QueueFriendsBorder
    val activeLight = if (isVisitSelected) QueueVisitLight else QueueFriendsLight
    val activeButton = if (isVisitSelected) QueueVisitBack else QueueFriendsBack

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1A35),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoorFront,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24)
                )
                Text("Recepción en puerta")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Anota los nombres al llegar para que luego se les pueda asignar silla.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1)
                )

                // Type selector: Amigos (Verde) vs Visita (Morado)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val friendsSelected = selectedStatus == SeatStatus.FRIENDS
                    if (friendsSelected) {
                        Button(
                            onClick = { selectedStatus = SeatStatus.FRIENDS },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = QueueFriendsBack,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("door_type_friends")
                        ) {
                            Text("Amigos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { selectedStatus = SeatStatus.FRIENDS },
                            border = BorderStroke(1.dp, QueueFriendsBorder.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = QueueFriendsLight),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("door_type_friends")
                        ) {
                            Text("Amigos", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    if (isVisitSelected) {
                        Button(
                            onClick = { selectedStatus = SeatStatus.VISIT },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = QueueVisitBack,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("door_type_visit")
                        ) {
                            Text("Visita", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { selectedStatus = SeatStatus.VISIT },
                            border = BorderStroke(1.dp, QueueVisitBorder.copy(alpha = 0.65f)),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = QueueVisitLight),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("door_type_visit")
                        ) {
                            Text("Visita", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isGroupMode) {
                        Button(
                            onClick = { isGroupMode = false; localError = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("door_mode_single_tab")
                        ) {
                            Text("1 persona", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isGroupMode = false; localError = null },
                            border = BorderStroke(1.dp, QueueCardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("door_mode_single_tab")
                        ) {
                            Text("1 persona", maxLines = 1)
                        }
                    }
                    if (isGroupMode) {
                        Button(
                            onClick = { isGroupMode = true; localError = null },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("door_mode_group_tab")
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Grupo", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isGroupMode = true; localError = null },
                            border = BorderStroke(1.dp, QueueCardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("door_mode_group_tab")
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Grupo", maxLines = 1)
                        }
                    }
                }

                if (isGroupMode) {
                    OutlinedTextField(
                        value = groupLabelDraft,
                        onValueChange = { if (it.length <= 30) groupLabelDraft = it },
                        label = { Text("Familia / grupo (opcional)") },
                        placeholder = { Text("Ej. Familia Gómez") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFFBBF24),
                            unfocusedBorderColor = QueueCardBorder,
                            focusedLabelColor = Color(0xFFFDE68A),
                            unfocusedLabelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("door_group_label_input")
                    )
                }

                OutlinedTextField(
                    value = nameDraft,
                    onValueChange = { value ->
                        if (isGroupMode || value.length <= AuditoriumConfig.MAX_FRIEND_NAME_LENGTH) {
                            nameDraft = value
                            localError = null
                        }
                    },
                    label = {
                        Text(
                            when {
                                isGroupMode -> "Nombres (separados por coma o línea)"
                                isVisitSelected -> "Nombre de la visita"
                                else -> "Nombre del amigo"
                            }
                        )
                    },
                    placeholder = {
                        Text(
                            when {
                                isGroupMode -> "Ej. Juan, Ana, Luis"
                                isVisitSelected -> "Ej. Carlos Mendoza"
                                else -> "Ej. María López"
                            }
                        )
                    },
                    singleLine = !isGroupMode,
                    minLines = if (isGroupMode) 2 else 1,
                    maxLines = if (isGroupMode) 4 else 1,
                    isError = localError != null,
                    supportingText = localError?.let { msg -> { Text(msg, color = Color(0xFFFCA5A5)) } },
                    trailingIcon = {
                        if (nameDraft.isNotEmpty()) {
                            IconButton(onClick = { nameDraft = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpiar nombre",
                                    tint = activeLight
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = if (isGroupMode) ImeAction.Default else ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { if (!isGroupMode) submitGuest() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = activeAccent,
                        unfocusedBorderColor = activeAccent.copy(alpha = 0.55f),
                        focusedLabelColor = activeLight,
                        unfocusedLabelColor = activeLight.copy(alpha = 0.85f),
                        focusedPlaceholderColor = activeLight.copy(alpha = 0.6f),
                        unfocusedPlaceholderColor = activeLight.copy(alpha = 0.45f),
                        cursorColor = activeAccent
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("door_name_input")
                )

                Button(
                    onClick = {
                        if (isGroupMode) {
                            val parsed = AuditoriumConfig.parseGroupNames(nameDraft)
                            if (parsed.isEmpty()) {
                                localError = "Escribe nombres separados por comas o saltos de línea."
                            } else {
                                val addedCount = onAddGroup(parsed, selectedStatus, groupLabelDraft.ifBlank { null })
                                if (addedCount > 0) {
                                    nameDraft = ""
                                    groupLabelDraft = ""
                                    localError = null
                                } else {
                                    localError = "No se pudo agregar el grupo (lista llena)."
                                }
                            }
                        } else {
                            submitGuest()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeButton,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("door_add_guest_button")
                ) {
                    Icon(
                        imageVector = if (isGroupMode) Icons.Rounded.Groups else Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        when {
                            isGroupMode -> "Agregar grupo a la lista"
                            isVisitSelected -> "Agregar visita a la lista"
                            else -> "Agregar amigo a la lista"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                HorizontalDivider(color = Color(0xFF1F3868))

                val grouped = waitingGuests.filter { !it.groupId.isNullOrBlank() }.groupBy { it.groupId }
                if (canAssignSeats) {
                    grouped.forEach { (gid, members) ->
                        if (members.size >= 2 && gid != null) {
                            OutlinedButton(
                                onClick = { onStartAssignGroup(members) },
                                border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDE68A)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("door_assign_group_$gid")
                            ) {
                                Icon(Icons.Rounded.EventSeat, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Asignar ${members.first().groupLabel ?: "grupo"} (${members.size} sillas juntas)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "En espera (${waitingGuests.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                if (waitingGuests.isEmpty()) {
                    Text(
                        text = "Aún no hay personas en espera.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        waitingGuests.forEach { guest ->
                            val isVisit = guest.status == SeatStatus.VISIT
                            Surface(
                                color = if (isVisit) QueueVisitFill else QueueFriendsFill,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(
                                    1.dp,
                                    (if (isVisit) QueueVisitBorder else QueueFriendsBorder).copy(alpha = 0.55f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = guest.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val grpSuffix = guest.groupLabel?.let { " · $it" }.orEmpty()
                                        Text(
                                            text = "${if (isVisit) "Visita (Morado)" else "Amigos (Verde)"}$grpSuffix",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isVisit) QueueVisitLight else QueueFriendsLight
                                        )
                                    }
                                    if (canAssignSeats) {
                                        TextButton(
                                            onClick = { onStartAssignGuest(guest) },
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("door_assign_guest_${guest.id}")
                                        ) {
                                            Text(
                                                text = "Asignar",
                                                color = Color(0xFFFDE68A),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                    if (canSendToFollowUp) {
                                        IconButton(
                                            onClick = { onSendToFollowUp(guest.name) },
                                            modifier = Modifier.testTag("door_followup_guest_${guest.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.PersonSearch,
                                                contentDescription = "Enviar a ${guest.name} a Seguimiento",
                                                tint = Color(0xFF93C5FD),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveGuest(guest.id) },
                                        modifier = Modifier.testTag("door_remove_guest_${guest.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Quitar a ${guest.name} de la lista",
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Listo", color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold)
            }
        },
        modifier = Modifier.testTag("door_checkin_dialog")
    )
}

/**
 * Tira compacta dentro del selector de una silla para asignar con un toque
 * a alguien que ya fue registrado en puerta.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WaitingGuestPickerStrip(
    waitingGuests: List<WaitingGuest>,
    onPickGuest: (WaitingGuest) -> Unit
) {
    if (waitingGuests.isEmpty()) return
    Spacer(modifier = Modifier.height(4.dp))
    HorizontalDivider(color = Color(0xFF1F3868))
    Text(
        text = "En espera en puerta (${waitingGuests.size}):",
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = Color(0xFFFDE68A)
    )
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        waitingGuests.forEach { guest ->
            val isVisit = guest.status == SeatStatus.VISIT
            Surface(
                color = if (isVisit) QueueVisitFill else QueueFriendsFill,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (isVisit) QueueVisitBorder else QueueFriendsBorder),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = { onPickGuest(guest) })
                    .testTag("seat_picker_waiting_${guest.id}")
            ) {
                Text(
                    text = "${if (isVisit) "Visita" else "Amigo"} · ${guest.name}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
    }
}
