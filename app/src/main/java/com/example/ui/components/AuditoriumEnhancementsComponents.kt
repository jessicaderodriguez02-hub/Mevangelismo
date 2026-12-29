package com.example.ui.components

import android.content.Intent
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
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumSearchResult
import com.example.model.AuditoriumServiceSnapshot
import com.example.model.AuditoriumSummary
import com.example.model.NamedFriendSeat
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val CardBg = Color(0xFF0E1B36)
private val CardBorder = Color(0xFF33538F)
private val FriendsFill = Color(0xFF0F3D24)
private val FriendsBack = Color(0xFF16A34A)
private val FriendsBorder = Color(0xFF4ADE80)
private val FriendsLight = Color(0xFF86EFAC)
private val VisitFill = Color(0xFF2D1657)
private val VisitBack = Color(0xFF7C3AED)
private val VisitBorder = Color(0xFFA78BFA)
private val VisitLight = Color(0xFFD8B4FE)

/**
 * Buscador rápido de personas (asignadas en sillas o esperando en puerta).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuditoriumSearchBar(
    query: String,
    searchResult: AuditoriumSearchResult,
    onQueryChange: (String) -> Unit,
    onAssignedClick: (NamedFriendSeat) -> Unit,
    onWaitingClick: (WaitingGuest) -> Unit,
    canEdit: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = {
                Text(
                    "Buscar amigo, visita o silla (ej. María, A3-2)...",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Buscar en el auditorio",
                    tint = Color(0xFF93C5FD)
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(
                        onClick = { onQueryChange("") },
                        modifier = Modifier.testTag("auditorium_search_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Limpiar búsqueda",
                            tint = Color(0xFFCBD5E1)
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedContainerColor = CardBg,
                unfocusedContainerColor = CardBg,
                focusedBorderColor = Color(0xFFFBBF24),
                unfocusedBorderColor = CardBorder.copy(alpha = 0.7f),
                focusedPlaceholderColor = Color(0xFF94A3B8),
                unfocusedPlaceholderColor = Color(0xFF94A3B8),
                cursorColor = Color(0xFFFBBF24)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("auditorium_search_input")
        )

        if (query.isNotBlank()) {
            Surface(
                color = CardBg,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(
                    1.dp,
                    if (searchResult.totalMatches > 0) Color(0xFFFBBF24).copy(alpha = 0.7f) else CardBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auditorium_search_results")
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = if (searchResult.totalMatches == 0) {
                            "No se encontraron personas con «${searchResult.query}»."
                        } else {
                            "${searchResult.totalMatches} coincidencia(s) — resaltadas en dorado en el mapa"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (searchResult.totalMatches > 0) Color(0xFFFDE68A) else Color(0xFFCBD5E1)
                    )
                    if (searchResult.totalMatches > 0) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            searchResult.matchingAssigned.forEach { entry ->
                                val isVisit = entry.status == SeatStatus.VISIT
                                Surface(
                                    color = if (isVisit) VisitFill else FriendsFill,
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFFBBF24)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onAssignedClick(entry) }
                                        .testTag("search_result_seat_${entry.seatId}")
                                ) {
                                    Text(
                                        text = "${entry.rowLabel}-${entry.seatNumber} · ${entry.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            searchResult.matchingWaiting.forEach { guest ->
                                Surface(
                                    color = Color(0xFF2B1F09),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.5.dp, Color(0xFFF59E0B)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable(enabled = canEdit) { onWaitingClick(guest) }
                                        .testTag("search_result_waiting_${guest.id}")
                                ) {
                                    Text(
                                        text = "Sin asiento · ${guest.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEF3C7),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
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
 * Vista simplificada «Solo recepción en puerta»: letra más grande, contador de llegadas,
 * captura individual o por familia/grupo y lista en espera sin riesgo de tocar sillas.
 */
@Composable
fun AuditoriumDoorOnlyModeView(
    summary: AuditoriumSummary,
    waitingGuests: List<WaitingGuest>,
    onAddGuest: (name: String, status: SeatStatus) -> Boolean,
    onAddGroup: (names: List<String>, status: SeatStatus, groupLabel: String?) -> Int,
    onRemoveGuest: (String) -> Unit,
    onStartAssignGuest: (WaitingGuest) -> Unit,
    onStartAssignGroup: (List<WaitingGuest>) -> Unit,
    onSendToFollowUp: (String) -> Unit,
    onExitDoorMode: () -> Unit,
    modifier: Modifier = Modifier,
    canSendToFollowUp: Boolean = true,
    canAssignSeats: Boolean = true
) {
    var selectedStatus by remember { mutableStateOf(SeatStatus.FRIENDS) }
    var isGroupMode by remember { mutableStateOf(false) }
    var singleName by remember { mutableStateOf("") }
    var groupNamesInput by remember { mutableStateOf("") }
    var groupLabelInput by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val assignedFriendsAndVisits = summary.reservedFriends + summary.visits
    val totalArrivals = assignedFriendsAndVisits + waitingGuests.size
    val isVisit = selectedStatus == SeatStatus.VISIT
    val accentBorder = if (isVisit) VisitBorder else FriendsBorder
    val accentLight = if (isVisit) VisitLight else FriendsLight
    val accentButton = if (isVisit) VisitBack else FriendsBack

    val submitSingle: () -> Unit = {
        val clean = AuditoriumConfig.sanitizeFriendName(singleName)
        when {
            clean == null -> {
                feedback = "Escribe el nombre del amigo o visita."
                isError = true
            }
            onAddGuest(clean, selectedStatus) -> {
                singleName = ""
                feedback = "Agregado: $clean"
                isError = false
            }
            else -> {
                feedback = "No se pudo agregar (lista llena)."
                isError = true
            }
        }
    }

    val submitGroup: () -> Unit = {
        val parsed = AuditoriumConfig.parseGroupNames(groupNamesInput)
        if (parsed.isEmpty()) {
            feedback = "Escribe al menos un nombre separado por comas o saltos de línea."
            isError = true
        } else {
            val count = onAddGroup(parsed, selectedStatus, groupLabelInput.ifBlank { null })
            if (count > 0) {
                groupNamesInput = ""
                groupLabelInput = ""
                feedback = "Grupo agregado ($count personas)."
                isError = false
            } else {
                feedback = "No se pudo agregar el grupo (lista llena)."
                isError = true
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("door_only_mode_view")
    ) {
        Surface(
            color = Color(0xFF172554),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.5.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DoorFront,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(28.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Modo Recepción en Puerta",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = if (canAssignSeats) {
                                "Las sillas están bloqueadas para evitar toques por error."
                            } else {
                                "Registra amigos y visitas al llegar. Solo usuarios autorizados pueden modificar sillas."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFCBD5E1)
                        )
                    }
                    OutlinedButton(
                        onClick = onExitDoorMode,
                        border = BorderStroke(1.dp, Color(0xFF93C5FD)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("exit_door_mode_button")
                    ) {
                        Text("Ver mapa")
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DoorStatPill("Llegadas", totalArrivals, Color(0xFFFBBF24), Modifier.weight(1f))
                    DoorStatPill("Sin silla", waitingGuests.size, Color(0xFFF97316), Modifier.weight(1f))
                    DoorStatPill("Ubicados", assignedFriendsAndVisits, Color(0xFF4ADE80), Modifier.weight(1f))
                }
            }
        }

        Surface(
            color = CardBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isVisit) {
                        Button(
                            onClick = { selectedStatus = SeatStatus.FRIENDS },
                            colors = ButtonDefaults.buttonColors(containerColor = FriendsBack, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("door_mode_type_friends")
                        ) { Text("Amigos", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(
                            onClick = { selectedStatus = SeatStatus.FRIENDS },
                            border = BorderStroke(1.dp, FriendsBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = FriendsLight),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("door_mode_type_friends")
                        ) { Text("Amigos", fontSize = 15.sp) }
                    }
                    if (isVisit) {
                        Button(
                            onClick = { selectedStatus = SeatStatus.VISIT },
                            colors = ButtonDefaults.buttonColors(containerColor = VisitBack, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("door_mode_type_visit")
                        ) { Text("Visita", fontSize = 15.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(
                            onClick = { selectedStatus = SeatStatus.VISIT },
                            border = BorderStroke(1.dp, VisitBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = VisitLight),
                            modifier = Modifier.weight(1f).heightIn(min = 52.dp).testTag("door_mode_type_visit")
                        ) { Text("Visita", fontSize = 15.sp) }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (!isGroupMode) {
                        Button(
                            onClick = { isGroupMode = false },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1D4ED8)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Individual", maxLines = 1)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isGroupMode = false },
                            border = BorderStroke(1.dp, CardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Individual", maxLines = 1)
                        }
                    }
                    if (isGroupMode) {
                        Button(
                            onClick = { isGroupMode = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Familia / Grupo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        OutlinedButton(
                            onClick = { isGroupMode = true },
                            border = BorderStroke(1.dp, CardBorder),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFCBD5E1)),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.Groups, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Familia / Grupo", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                if (!isGroupMode) {
                    OutlinedTextField(
                        value = singleName,
                        onValueChange = {
                            if (it.length <= AuditoriumConfig.MAX_FRIEND_NAME_LENGTH) {
                                singleName = it
                                feedback = null
                            }
                        },
                        label = { Text(if (isVisit) "Nombre de la visita" else "Nombre del amigo") },
                        textStyle = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { submitSingle() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentBorder,
                            unfocusedBorderColor = accentBorder.copy(alpha = 0.6f),
                            focusedLabelColor = accentLight,
                            unfocusedLabelColor = accentLight.copy(alpha = 0.85f),
                            cursorColor = accentBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("door_mode_name_input")
                    )
                    Button(
                        onClick = submitSingle,
                        colors = ButtonDefaults.buttonColors(containerColor = accentButton, contentColor = Color.White),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .testTag("door_mode_add_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            if (isVisit) "Registrar visita" else "Registrar amigo",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = groupLabelInput,
                        onValueChange = { if (it.length <= 30) groupLabelInput = it },
                        label = { Text("Etiqueta (opcional, ej. Familia Gómez)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFFFBBF24),
                            unfocusedBorderColor = CardBorder,
                            focusedLabelColor = Color(0xFFFDE68A),
                            unfocusedLabelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = groupNamesInput,
                        onValueChange = {
                            groupNamesInput = it
                            feedback = null
                        },
                        label = { Text("Nombres (separados por coma o línea)") },
                        placeholder = { Text("Ej. Juan, Ana, Luis") },
                        minLines = 2,
                        maxLines = 4,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = accentBorder,
                            unfocusedBorderColor = accentBorder.copy(alpha = 0.6f),
                            focusedLabelColor = accentLight,
                            unfocusedLabelColor = accentLight.copy(alpha = 0.85f),
                            cursorColor = accentBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = submitGroup,
                        colors = ButtonDefaults.buttonColors(containerColor = accentButton, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Rounded.Groups, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Registrar grupo en espera", fontSize = 15.sp, fontWeight = FontWeight.Bold)
                    }
                }

                if (feedback != null) {
                    Text(
                        text = feedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isError) Color(0xFFFCA5A5) else Color(0xFF86EFAC)
                    )
                }
            }
        }

        Surface(
            color = CardBg,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, CardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text(
                    text = "En espera sin asiento (${waitingGuests.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (waitingGuests.isEmpty()) {
                    Text(
                        text = "Nadie está esperando silla en este momento.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF94A3B8)
                    )
                } else {
                    val groupedByGroupId = waitingGuests.filter { !it.groupId.isNullOrBlank() }.groupBy { it.groupId }
                    if (canAssignSeats) {
                        groupedByGroupId.forEach { (_, members) ->
                            if (members.size >= 2) {
                                OutlinedButton(
                                    onClick = { onStartAssignGroup(members) },
                                    border = BorderStroke(1.dp, Color(0xFFFBBF24)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFDE68A)),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Icon(Icons.Rounded.EventSeat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        "Ubicar ${members.first().groupLabel ?: "grupo"} juntos (${members.size} sillas)",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    waitingGuests.forEach { guest ->
                        val guestIsVisit = guest.status == SeatStatus.VISIT
                        Surface(
                            color = if (guestIsVisit) VisitFill else FriendsFill,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (guestIsVisit) VisitBorder else FriendsBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = guest.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val grpSuffix = guest.groupLabel?.let { " · $it" }.orEmpty()
                                        Text(
                                            text = "${if (guestIsVisit) "Visita" else "Amigos"} · Sin asiento asignado$grpSuffix",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (guestIsVisit) VisitLight else FriendsLight
                                        )
                                    }
                                    IconButton(onClick = { onRemoveGuest(guest.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Quitar a ${guest.name}",
                                            tint = Color(0xFFFCA5A5)
                                        )
                                    }
                                }
                                if (canAssignSeats || canSendToFollowUp) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (canAssignSeats) {
                                            TextButton(
                                                onClick = { onStartAssignGuest(guest) },
                                                modifier = Modifier
                                                    .heightIn(min = 48.dp)
                                                    .testTag("door_only_assign_guest_${guest.id}")
                                            ) {
                                                Text("Asignar silla", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                                            }
                                        }
                                        if (canSendToFollowUp) {
                                            TextButton(
                                                onClick = { onSendToFollowUp(guest.name) },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text("A Seguimiento", color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold)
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
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
private fun DoorStatPill(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF0B142C),
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp)
        ) {
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1
            )
        }
    }
}

/**
 * Diálogo de historial de cultos/eventos guardados antes de reiniciar el mapa.
 */
@Composable
fun AuditoriumServiceHistoryDialog(
    snapshots: List<AuditoriumServiceSnapshot>,
    canEdit: Boolean,
    onSaveCurrentSnapshot: (title: String) -> Unit,
    onDeleteSnapshot: (snapshotId: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val dateFormat = remember { SimpleDateFormat("d MMM yyyy · h:mm a", Locale.forLanguageTag("es")) }
    var newTitle by remember {
        val today = SimpleDateFormat("d MMM", Locale.forLanguageTag("es")).format(Date())
        mutableStateOf("Culto $today")
    }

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
                Icon(Icons.Rounded.History, contentDescription = null, tint = Color(0xFF93C5FD))
                Text("Historial de cultos (${snapshots.size})")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                if (canEdit) {
                    OutlinedTextField(
                        value = newTitle,
                        onValueChange = { if (it.length <= 60) newTitle = it },
                        label = { Text("Nombre del culto o evento") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = CardBorder,
                            focusedLabelColor = Color(0xFF93C5FD),
                            unfocusedLabelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("history_snapshot_title_input")
                    )
                    Button(
                        onClick = { onSaveCurrentSnapshot(newTitle) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("history_save_snapshot_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar estado actual")
                    }
                    HorizontalDivider(color = Color(0xFF1F3868))
                }

                if (snapshots.isEmpty()) {
                    Text(
                        text = if (canEdit) {
                            "Aún no hay registros guardados. Guarda una foto del auditorio antes de reiniciar el mapa para comparar asistencia."
                        } else {
                            "Aún no hay registros guardados. Solo los administradores pueden guardar copias en el historial."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF94A3B8)
                    )
                } else {
                    snapshots.forEach { snap ->
                        Surface(
                            color = Color(0xFF102042),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CardBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_snapshot_${snap.id}")
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = snap.title,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = dateFormat.format(Date(snap.savedAtMillis)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color(0xFF93C5FD)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val shareBody = buildString {
                                                append("CAPES JUDA · ${snap.title}\n")
                                                append("Fecha: ${dateFormat.format(Date(snap.savedAtMillis))}\n")
                                                append("Ocupadas: ${snap.summary.occupied} · Amigos: ${snap.summary.reservedFriends} · Visitas: ${snap.summary.visits} · Disponibles: ${snap.summary.available}")
                                                if (snap.namedGuests.isNotEmpty()) {
                                                    append("\n\nIdentificados (${snap.namedGuests.size}):")
                                                    snap.namedGuests.take(40).forEach { g ->
                                                        append("\n• ${g.rowLabel}-${g.seatNumber} [${if (g.status == SeatStatus.VISIT) "Visita" else "Amigo"}]: ${g.name}")
                                                    }
                                                }
                                                if (snap.unassignedGuests.isNotEmpty()) {
                                                    append("\n\nSin asiento asignado (${snap.unassignedGuests.size}):")
                                                    snap.unassignedGuests.take(30).forEach { w ->
                                                        append("\n• [${if (w.status == SeatStatus.VISIT) "Visita" else "Amigo"}] ${w.name}")
                                                    }
                                                }
                                            }
                                            val intent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_SUBJECT, "Resumen ${snap.title}")
                                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                            }
                                            context.startActivity(Intent.createChooser(intent, "Compartir resumen del culto"))
                                        }
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = "Compartir resumen", tint = Color(0xFF86EFAC))
                                    }
                                    if (canEdit) {
                                        IconButton(onClick = { onDeleteSnapshot(snap.id) }) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Eliminar", tint = Color(0xFFFCA5A5))
                                        }
                                    }
                                }
                                Text(
                                    text = "Ocupadas: ${snap.summary.occupied} · Amigos: ${snap.summary.reservedFriends} · Visitas: ${snap.summary.visits} · Libres: ${snap.summary.available}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFFE2E8F0)
                                )
                                if (snap.namedGuests.isNotEmpty() || snap.unassignedGuests.isNotEmpty()) {
                                    Text(
                                        text = "${snap.namedGuests.size} con nombre en silla · ${snap.unassignedGuests.size} sin asiento asignado",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cerrar", color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold)
            }
        },
        modifier = Modifier.testTag("auditorium_history_dialog")
    )
}

/**
 * Diálogo de reinicio con opción directa de guardar el culto actual en el historial antes de limpiar.
 */
@Composable
fun AuditoriumSaveAndResetDialog(
    waitingCount: Int,
    onSaveAndReset: (title: String) -> Unit,
    onResetWithoutSaving: () -> Unit,
    onDismiss: () -> Unit,
    canSaveHistory: Boolean = true
) {
    var titleDraft by remember {
        val today = SimpleDateFormat("d MMM", Locale.forLanguageTag("es")).format(Date())
        mutableStateOf("Culto $today")
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1A35),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFCBD5E1),
        modifier = Modifier.testTag("auditorium_reset_confirm_dialog"),
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = Color(0xFFFBBF24))
                Text("¿Reiniciar todo el mapa?")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = buildString {
                        append("Se limpiarán las 270 sillas (Disponible) y los nombres asignados")
                        if (waitingCount > 0) {
                            append(", además de los $waitingCount nombres en espera")
                        }
                        if (canSaveHistory) {
                            append(". Puedes guardar una copia en el historial antes de limpiar.")
                        } else {
                            append(".")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall
                )
                if (canSaveHistory) {
                    OutlinedTextField(
                        value = titleDraft,
                        onValueChange = { if (it.length <= 60) titleDraft = it },
                        label = { Text("Guardar en historial como:") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color(0xFF60A5FA),
                            unfocusedBorderColor = CardBorder,
                            focusedLabelColor = Color(0xFF93C5FD),
                            unfocusedLabelColor = Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auditorium_reset_history_title_input")
                    )
                    Button(
                        onClick = { onSaveAndReset(titleDraft) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB)),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("auditorium_save_and_reset_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar en historial y reiniciar")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = onResetWithoutSaving,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("auditorium_confirm_reset_button")
            ) {
                Text(
                    text = if (canSaveHistory) "Solo reiniciar" else "Sí, reiniciar",
                    color = Color(0xFFFCA5A5),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Cancelar", color = Color(0xFF93C5FD))
            }
        }
    )
}

/**
 * Notificación centrada que informa al usuario cuando su permiso para modificar el auditorio fue retirado.
 */
@Composable
fun AuditoriumPermissionRevokedDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1A35),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        modifier = Modifier.testTag("auditorium_permission_revoked_dialog"),
        icon = {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = Color(0xFFFBBF24),
                modifier = Modifier.size(36.dp)
            )
        },
        title = {
            Text(
                text = "Permisos de Auditorio",
                textAlign = TextAlign.Center,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.fillMaxWidth()
            )
        },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "No cuentas con los permisos para modificar el auditorio.",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = "El administrador ha desactivado la edición de sillas para tu cuenta. Puedes seguir consultando el mapa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFCBD5E1),
                    textAlign = TextAlign.Center
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFD97706),
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("auditorium_permission_revoked_ok_button")
            ) {
                Text("Entendido", fontWeight = FontWeight.Bold)
            }
        }
    )
}
