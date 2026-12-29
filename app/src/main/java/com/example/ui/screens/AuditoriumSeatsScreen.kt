package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import android.widget.Toast
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoorFront
import androidx.compose.material.icons.rounded.EventSeat
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumRow
import com.example.model.AuditoriumSeat
import com.example.model.AuditoriumServiceSnapshot
import com.example.model.AuditoriumSide
import com.example.model.NamedFriendSeat
import com.example.model.SeatGroupInfo
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import com.example.ui.components.AuditoriumDoorOnlyModeView
import com.example.ui.components.AuditoriumPermissionRevokedDialog
import com.example.ui.components.AuditoriumPrintPreviewDialog
import com.example.ui.components.AuditoriumSaveAndResetDialog
import com.example.ui.components.AuditoriumSearchBar
import com.example.ui.components.AuditoriumServiceHistoryDialog
import com.example.ui.components.DoorAssignmentActiveBanner
import com.example.ui.components.DoorCheckInDialog
import com.example.ui.components.DoorQueueSummaryBanner
import com.example.ui.components.WaitingGuestPickerStrip
import com.example.util.AuditoriumPdfPrinter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Paleta dedicada de auditorio oscuro con iluminación ambiental azul, magenta y morado
private val AuditoriumBgTop = Color(0xFF050814)
private val AuditoriumBgBottom = Color(0xFF0B1226)
private val StageBlueGlow = Color(0xFF2563EB)
private val StageMagentaGlow = Color(0xFFEC4899)
private val StagePurpleGlow = Color(0xFF9333EA)

private val SeatAvailableBody = Color(0xFF153263)
private val SeatAvailableBack = Color(0xFF1E4484)
private val SeatAvailableBorder = Color(0xFF3B82F6)
private val SeatAvailableText = Color(0xFFCDE2FF)

private val SeatOccupiedBody = Color(0xFFB91C1C)
private val SeatOccupiedBack = Color(0xFFDC2626)
private val SeatOccupiedBorder = Color(0xFFFCA5A5)

private val SeatFriendsBody = Color(0xFF15803D)
private val SeatFriendsBack = Color(0xFF16A34A)
private val SeatFriendsBorder = Color(0xFF86EFAC)

private val SeatVisitBody = Color(0xFF6D28D9)
private val SeatVisitBack = Color(0xFF9333EA)
private val SeatVisitBorder = Color(0xFFE879F9)

private val AisleSurface = Color(0xFF0F1933)
private val RowPillBg = Color(0xFF122347)
private val RowPillBorder = Color(0xFF335691)

private const val AUDITORIUM_MIN_ZOOM = 1f
private const val AUDITORIUM_MAX_ZOOM = 3f

internal fun applyAuditoriumPinchZoom(currentZoom: Float, zoomChange: Float): Float =
    (currentZoom * zoomChange).coerceIn(AUDITORIUM_MIN_ZOOM, AUDITORIUM_MAX_ZOOM)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AuditoriumSeatsScreen(
    seatStatuses: Map<String, SeatStatus>,
    onCycleSeat: (String) -> Unit,
    onSetRowStatus: (String, SeatStatus) -> Unit,
    onCycleRow: (String) -> Unit,
    onResetAll: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    canEdit: Boolean = true,
    updatedByName: String? = null,
    seatNames: Map<String, String> = emptyMap(),
    waitingGuests: List<WaitingGuest> = emptyList(),
    seatGroups: Map<String, SeatGroupInfo> = emptyMap(),
    onSetSeatStatus: (String, SeatStatus, String?) -> Unit = { _, _, _ -> },
    onSetSeatWithGroup: ((seatId: String, status: SeatStatus, guestName: String?, groupInfo: SeatGroupInfo?) -> Unit)? = null,
    onAddWaitingGuest: (String, SeatStatus) -> Boolean = { _, _ -> false },
    onRemoveWaitingGuest: (String) -> Unit = {},
    onAssignWaitingGuest: (guestId: String, seatId: String) -> Unit = { _, _ -> },
    serviceSnapshots: List<AuditoriumServiceSnapshot> = emptyList(),
    onAddWaitingGroup: (names: List<String>, status: SeatStatus, groupLabel: String?) -> Int = { _, _, _ -> 0 },
    onAssignWaitingGroup: (guestIds: List<String>, seatIds: List<String>) -> Int = { _, _ -> 0 },
    onSaveServiceSnapshot: (title: String) -> Unit = {},
    onDeleteServiceSnapshot: (snapshotId: String) -> Unit = {},
    onSendGuestToFollowUp: (name: String) -> Unit = {},
    startInDoorMode: Boolean = false,
    canUseDoorMode: Boolean = canEdit,
    canRegisterQueue: Boolean = canEdit || canUseDoorMode,
    canSendToFollowUp: Boolean = true,
    isDoorServerRole: Boolean = false,
    showBackButton: Boolean = true,
    onSignOut: (() -> Unit)? = null,
    isAdmin: Boolean = canEdit
) {
    val effectiveCanRegisterQueue = canRegisterQueue || canEdit
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val summary = remember(seatStatuses) { AuditoriumConfig.calculateSummary(seatStatuses) }
    val sideARows = remember(seatStatuses, seatNames) { AuditoriumConfig.buildRows(AuditoriumSide.A, seatStatuses, seatNames) }
    val sideBRows = remember(seatStatuses, seatNames) { AuditoriumConfig.buildRows(AuditoriumSide.B, seatStatuses, seatNames) }
    val namedFriends = remember(seatStatuses, seatNames, seatGroups) {
        AuditoriumConfig.namedFriendsList(seatStatuses, seatNames, seatGroups)
    }
    val namedVisits = remember(seatStatuses, seatNames, seatGroups) {
        AuditoriumConfig.namedVisitsList(seatStatuses, seatNames, seatGroups)
    }
    val waitingFriends = remember(waitingGuests) { waitingGuests.filter { it.status == SeatStatus.FRIENDS } }
    val waitingVisits = remember(waitingGuests) { waitingGuests.filter { it.status == SeatStatus.VISIT } }

    var zoomFactor by remember { mutableFloatStateOf(1f) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSeatForAction by remember { mutableStateOf<AuditoriumSeat?>(null) }
    var selectedSeatForInfo by remember { mutableStateOf<AuditoriumSeat?>(null) }
    var seatPendingStatusChange by remember { mutableStateOf<AuditoriumSeat?>(null) }
    var selectedRowForAction by remember { mutableStateOf<AuditoriumRow?>(null) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showPrintPreview by remember { mutableStateOf(false) }
    var showDoorCheckInDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var isDoorOnlyMode by remember(startInDoorMode, canUseDoorMode) {
        mutableStateOf(startInDoorMode && canUseDoorMode)
    }
    BackHandler(enabled = isDoorServerRole && !isDoorOnlyMode && canUseDoorMode) {
        isDoorOnlyMode = true
    }
    var assigningGuest by remember { mutableStateOf<WaitingGuest?>(null) }
    var assigningGroup by remember { mutableStateOf<List<WaitingGuest>?>(null) }
    var seatOverwriteCandidate by remember { mutableStateOf<Pair<AuditoriumSeat, WaitingGuest>?>(null) }
    var isSharingPdf by remember { mutableStateOf(false) }
    var previousCanEdit by remember { mutableStateOf(canEdit) }
    var showPermissionRevokedDialog by remember { mutableStateOf(false) }

    LaunchedEffect(canEdit) {
        if (previousCanEdit && !canEdit) {
            selectedSeatForAction = null
            seatPendingStatusChange = null
            selectedRowForAction = null
            showResetDialog = false
            assigningGuest = null
            assigningGroup = null
            seatOverwriteCandidate = null
            showPermissionRevokedDialog = true
        }
        previousCanEdit = canEdit
    }

    val searchResult = remember(searchQuery, seatStatuses, seatNames, waitingGuests) {
        AuditoriumConfig.searchAuditorium(searchQuery, seatStatuses, seatNames, waitingGuests)
    }

    LaunchedEffect(waitingGuests, assigningGuest?.id) {
        val activeId = assigningGuest?.id ?: return@LaunchedEffect
        if (waitingGuests.none { it.id == activeId }) {
            assigningGuest = null
        }
    }

    LaunchedEffect(waitingGuests, assigningGroup) {
        val activeGroup = assigningGroup ?: return@LaunchedEffect
        val liveIds = waitingGuests.map { it.id }.toSet()
        val remaining = activeGroup.filter { it.id in liveIds }
        if (remaining.size < 2) {
            assigningGroup = null
        }
    }

    val handleSeatShortTap: (AuditoriumSeat) -> Unit = { seat ->
        val pendingGroup = assigningGroup
        val pendingGuest = assigningGuest
        if (canEdit && pendingGroup != null && pendingGroup.isNotEmpty()) {
            val contiguousSeatIds = AuditoriumConfig.findContiguousSeatsForGroup(
                statuses = seatStatuses,
                anchorSeatId = seat.id,
                count = pendingGroup.size
            )
            if (contiguousSeatIds != null) {
                val count = onAssignWaitingGroup(pendingGroup.map { it.id }, contiguousSeatIds)
                assigningGroup = null
                Toast.makeText(
                    context,
                    "Grupo de $count ubicado en fila ${seat.rowLabel}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                Toast.makeText(
                    context,
                    "No hay ${pendingGroup.size} sillas libres juntas en la fila ${seat.rowLabel}.",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else if (canEdit && pendingGuest != null) {
            if (seat.status == SeatStatus.AVAILABLE) {
                onAssignWaitingGuest(pendingGuest.id, seat.id)
                assigningGuest = null
                Toast.makeText(
                    context,
                    "Silla ${seat.rowLabel}-${seat.seatNumber} asignada a ${pendingGuest.name}",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                seatOverwriteCandidate = seat to pendingGuest
            }
        } else if (canEdit) {
            val hasAssignedGuestName = seat.status.supportsGuestName && !seat.friendName.isNullOrBlank()
            if (hasAssignedGuestName) {
                seatPendingStatusChange = seat
            } else {
                onCycleSeat(seat.id)
            }
        } else if (seat.status.supportsGuestName && !seat.friendName.isNullOrBlank()) {
            selectedSeatForInfo = seat
        }
    }

    val handleSharePdf: () -> Unit = {
        if (!isSharingPdf) {
            isSharingPdf = true
            val snapshot = seatStatuses.toMap()
            val namesSnapshot = seatNames.toMap()
            val queueSnapshot = waitingGuests.toList()
            scope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        AuditoriumPdfPrinter.generatePdfFile(
                            context,
                            snapshot,
                            "CAPES JUDA",
                            namesSnapshot,
                            queueSnapshot
                        )
                    }
                }
                isSharingPdf = false
                result.onSuccess { file ->
                    runCatching {
                        AuditoriumPdfPrinter.sharePdfFile(context, file, snapshot, "CAPES JUDA", namesSnapshot, queueSnapshot)
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "No se encontró una aplicación para compartir el PDF.",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }.onFailure {
                    Toast.makeText(
                        context,
                        "No se pudo generar el archivo PDF para compartir.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    val ambientTransition = rememberInfiniteTransition(label = "stage_ambient")
    val glowPulse by ambientTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(AuditoriumBgTop, AuditoriumBgBottom, AuditoriumBgTop)
                )
            )
            .navigationBarsPadding()
    ) {
        TopAppBar(
            windowInsets = WindowInsets(0, 0, 0, 0),
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = AuditoriumBgTop.copy(alpha = 0.94f),
                titleContentColor = Color.White
            ),
            navigationIcon = {
                if (showBackButton || (isDoorServerRole && !isDoorOnlyMode && canUseDoorMode)) {
                    IconButton(
                        onClick = {
                            if (isDoorServerRole && !isDoorOnlyMode && canUseDoorMode) {
                                isDoorOnlyMode = true
                            } else {
                                onBack()
                            }
                        },
                        modifier = Modifier.testTag("auditorium_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isDoorServerRole && !isDoorOnlyMode) {
                                "Volver a recepción"
                            } else {
                                "Volver"
                            }
                        )
                    }
                }
            },
            title = {
                Column {
                    Text(
                        text = "Mapa de Sillas - Auditorio",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "CAPES JUDA · Lado A (${AuditoriumConfig.SIDE_A_SEATS}) · Lado B (${AuditoriumConfig.SIDE_B_SEATS})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF93C5FD),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                if (canUseDoorMode) {
                    IconButton(
                        onClick = { isDoorOnlyMode = !isDoorOnlyMode },
                        modifier = Modifier.testTag("auditorium_door_mode_toggle_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoorFront,
                            contentDescription = if (isDoorOnlyMode) "Ver mapa completo" else "Modo recepción en puerta",
                            tint = if (isDoorOnlyMode) Color(0xFFFBBF24) else Color.White
                        )
                    }
                }
                IconButton(
                    onClick = { showHistoryDialog = true },
                    modifier = Modifier.testTag("auditorium_history_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = "Historial de cultos"
                    )
                }
                IconButton(
                    onClick = handleSharePdf,
                    enabled = !isSharingPdf,
                    modifier = Modifier.testTag("auditorium_topbar_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = "Compartir archivo PDF del mapa de sillas"
                    )
                }
                IconButton(
                    onClick = { showPrintPreview = true },
                    modifier = Modifier.testTag("auditorium_topbar_print_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = "Imprimir o guardar PDF"
                    )
                }
                if (onSignOut != null) {
                    IconButton(
                        onClick = onSignOut,
                        modifier = Modifier.testTag("auditorium_sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Cerrar sesión"
                        )
                    }
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (isDoorOnlyMode && canUseDoorMode) {
                AuditoriumDoorOnlyModeView(
                    summary = summary,
                    waitingGuests = waitingGuests,
                    onAddGuest = onAddWaitingGuest,
                    onAddGroup = onAddWaitingGroup,
                    onRemoveGuest = onRemoveWaitingGuest,
                    onStartAssignGuest = { guest ->
                        assigningGroup = null
                        assigningGuest = guest
                        isDoorOnlyMode = false
                    },
                    onStartAssignGroup = { members ->
                        assigningGuest = null
                        assigningGroup = members
                        isDoorOnlyMode = false
                    },
                    onSendToFollowUp = onSendGuestToFollowUp,
                    onExitDoorMode = { isDoorOnlyMode = false },
                    canSendToFollowUp = canSendToFollowUp,
                    canAssignSeats = canEdit,
                    modifier = Modifier.widthIn(max = 720.dp)
                )
            } else Column(
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
            // Real-time summary header + 4 spacious state counter cards
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = Color(0xFF101B33),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF334155)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auditorium_count_total")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Total del Auditorio: ",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFCBD5E1)
                        )
                        Text(
                            text = summary.total.toString(),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = " butacas",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF94A3B8)
                        )
                    }
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    SummaryCounterCard(
                        label = "Disponibles",
                        sublabel = "Libres",
                        count = summary.available,
                        accent = Color(0xFF60A5FA),
                        container = Color(0xFF0E2144),
                        tag = "auditorium_count_available",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCounterCard(
                        label = "Ocupadas",
                        sublabel = "En uso",
                        count = summary.occupied,
                        accent = Color(0xFFF87171),
                        container = Color(0xFF2D1119),
                        tag = "auditorium_count_occupied",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCounterCard(
                        label = "Amigos",
                        sublabel = "Verde",
                        count = summary.reservedFriends,
                        accent = Color(0xFF4ADE80),
                        container = Color(0xFF0A2E1C),
                        tag = "auditorium_count_reserved",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryCounterCard(
                        label = "Visitas",
                        sublabel = "Morado",
                        count = summary.visits,
                        accent = Color(0xFFE879F9),
                        container = Color(0xFF24103B),
                        tag = "auditorium_count_visits",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Legend + hint
            Surface(
                color = Color(0xFF0B142B),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0xFF1E3A6D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        LegendSwatch("Disponible", SeatAvailableBack, SeatAvailableBorder)
                        LegendSwatch("Ocupada", SeatOccupiedBack, SeatOccupiedBorder)
                        LegendSwatch("Amigos", SeatFriendsBack, SeatFriendsBorder)
                        LegendSwatch("Visita", SeatVisitBack, SeatVisitBorder)
                    }
                    Text(
                        text = if (canEdit) {
                            "Toca para cambiar · Mantén presionada una silla para elegir color · Toca una fila · Pellizca para zoom"
                        } else {
                            "Modo consulta · Pellizca con dos dedos para zoom · Usa Imprimir o Compartir para el PDF"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFF94A3B8),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!canEdit) {
                Surface(
                    color = Color(0xFF1A2238),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF64748B).copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auditorium_readonly_banner")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (effectiveCanRegisterQueue) {
                                "Modo recepción y consulta · Puedes registrar amigos y visitas en puerta, pero solo Administradores o usuarios autorizados pueden modificar las sillas del mapa."
                            } else {
                                "Modo solo lectura · Puedes ver, descargar, imprimir y compartir este mapa. Solo Administradores o usuarios autorizados pueden modificarlo."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFE2E8F0)
                        )
                    }
                }
            } else if (!updatedByName.isNullOrBlank()) {
                Text(
                    text = "Última actualización por $updatedByName",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF64748B),
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Controls bar: Zoom + Reset + Print/PDF (wraps cleanly on narrow phones or large font scales)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = Color(0xFF0F1B38),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFF284378))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { zoomFactor = (zoomFactor - 0.25f).coerceAtLeast(1f) },
                            enabled = zoomFactor > 1f,
                            modifier = Modifier.testTag("auditorium_zoom_out")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Alejar",
                                tint = if (zoomFactor > 1f) Color.White else Color(0xFF475569),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = if (zoomFactor <= 1.01f) "Ajust." else "${(zoomFactor * 100).toInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBFDBFE)
                        )
                        IconButton(
                            onClick = { zoomFactor = (zoomFactor + 0.35f).coerceAtMost(AUDITORIUM_MAX_ZOOM) },
                            enabled = zoomFactor < AUDITORIUM_MAX_ZOOM,
                            modifier = Modifier.testTag("auditorium_zoom_in")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Acercar para tocar con comodidad",
                                tint = if (zoomFactor < AUDITORIUM_MAX_ZOOM) Color.White else Color(0xFF475569),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        if (zoomFactor > 1.01f) {
                            IconButton(
                                onClick = { zoomFactor = 1f },
                                modifier = Modifier.testTag("auditorium_zoom_fit")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FitScreen,
                                    contentDescription = "Ajustar todo el auditorio",
                                    tint = Color(0xFF93C5FD),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                if (canEdit) {
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("auditorium_reset_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reiniciar", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }

                Button(
                    onClick = { showPrintPreview = true },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFF2563EB),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auditorium_print_pdf_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("PDF", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }

            AuditoriumSearchBar(
                query = searchQuery,
                searchResult = searchResult,
                onQueryChange = { searchQuery = it },
                onAssignedClick = { entry ->
                    val seat = AuditoriumSeat(
                        id = entry.seatId,
                        side = entry.side,
                        rowLabel = entry.rowLabel,
                        seatNumber = entry.seatNumber,
                        status = entry.status,
                        friendName = entry.name
                    )
                    if (canEdit) selectedSeatForAction = seat else selectedSeatForInfo = seat
                },
                onWaitingClick = { guest ->
                    if (canEdit) {
                        assigningGroup = null
                        assigningGuest = guest
                    }
                },
                canEdit = canEdit
            )

            if (effectiveCanRegisterQueue || waitingGuests.isNotEmpty()) {
                DoorQueueSummaryBanner(
                    waitingGuests = waitingGuests,
                    canEdit = canEdit,
                    canRegister = effectiveCanRegisterQueue,
                    assigningGuestId = assigningGuest?.id,
                    onOpenCheckIn = { showDoorCheckInDialog = true },
                    onSelectGuestToAssign = { guest ->
                        assigningGroup = null
                        assigningGuest = if (assigningGuest?.id == guest.id) null else guest
                    }
                )
            }

            assigningGroup?.let { groupMembers ->
                Surface(
                    color = Color(0xFF2B1F09),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.5.dp, Color(0xFFFBBF24)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("auditorium_group_assignment_banner")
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
                                text = "Ubicando ${groupMembers.firstOrNull()?.groupLabel ?: "grupo"} (${groupMembers.size})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Toca una silla libre para asignar ${groupMembers.size} sillas juntas en esa fila.",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFDE68A)
                            )
                        }
                        TextButton(
                            onClick = { assigningGroup = null },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Cancelar", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            assigningGuest?.let { pending ->
                DoorAssignmentActiveBanner(
                    guest = pending,
                    onCancel = { assigningGuest = null }
                )
            }

            // Auditorium interactive map container with ambient stage lighting & pinch-to-zoom
            val horizontalScrollState = rememberScrollState()
            Surface(
                color = Color(0xFF070D1D),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, Color(0xFF1F3868)),
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            var didPinch = false
                            while (true) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val pressedCount = event.changes.count { it.pressed }
                                if (pressedCount >= 2) {
                                    didPinch = true
                                    val zoomChange = event.calculateZoom()
                                    if (zoomChange != 1f) {
                                        zoomFactor = applyAuditoriumPinchZoom(zoomFactor, zoomChange)
                                    }
                                    event.changes.forEach { it.consume() }
                                } else if (didPinch) {
                                    // Consume trailing lift events so pinch release never clicks a seat
                                    event.changes.forEach { it.consume() }
                                }
                                if (pressedCount == 0) break
                            }
                        }
                    }
                    .testTag("auditorium_map_container")
            ) {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val baseWidth = maxWidth
                    val effectiveWidth = (baseWidth * zoomFactor).coerceAtLeast(baseWidth)
                    val isZoomed = zoomFactor > 1.01f

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(horizontalScrollState, enabled = isZoomed)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(effectiveWidth)
                                .padding(horizontal = 8.dp, vertical = 12.dp)
                        ) {
                            // Stage / Altar with subtle blue, magenta & purple ambient lighting
                            AuditoriumStageHeader(glowPulse = glowPulse)

                            Spacer(modifier = Modifier.height(10.dp))

                            // Compute responsive dimensions from effectiveWidth
                            val rowLabelWidth = if (effectiveWidth < 460.dp) 34.dp else 44.dp
                            val aisleWidth = if (effectiveWidth < 460.dp) 22.dp else 42.dp
                            val seatGap = if (effectiveWidth < 460.dp) 2.dp else 4.dp
                            val usableGridWidth = (effectiveWidth - 16.dp - rowLabelWidth * 2 - aisleWidth).coerceAtLeast(220.dp)
                            val blockWidth = usableGridWidth / 2f
                            val seatWidth = ((blockWidth - seatGap * 9f) / 10f).coerceAtLeast(10.dp)
                            val seatHeight = (seatWidth * 1.18f).coerceIn(18.dp, 40.dp)

                            // Block headings
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Spacer(modifier = Modifier.width(rowLabelWidth))
                                Text(
                                    text = "LADO A · ${AuditoriumConfig.SIDE_A_SEATS}",
                                    fontSize = if (effectiveWidth < 460.dp) 9.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF93C5FD),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "PASILLO",
                                    fontSize = if (effectiveWidth < 460.dp) 6.sp else 8.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF64748B),
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    modifier = Modifier.width(aisleWidth)
                                )
                                Text(
                                    text = "LADO B · ${AuditoriumConfig.SIDE_B_SEATS}",
                                    fontSize = if (effectiveWidth < 460.dp) 9.sp else 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFE879F9),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(rowLabelWidth))
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            // Side A (A1..A15) | Central Aisle | Side B (B1..B12)
                            val maxRows = maxOf(sideARows.size, sideBRows.size)
                            for (i in 0 until maxRows) {
                                val rowA = sideARows.getOrNull(i)
                                val rowB = sideBRows.getOrNull(i)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = if (effectiveWidth < 460.dp) 2.5.dp else 4.dp)
                                ) {
                                    if (rowA != null) {
                                        RowLabelPill(
                                            row = rowA,
                                            width = rowLabelWidth,
                                            height = seatHeight,
                                            compact = effectiveWidth < 460.dp,
                                            enabled = canEdit,
                                            onClick = { if (canEdit) selectedRowForAction = rowA }
                                        )

                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(seatGap),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            rowA.seats.forEach { seat ->
                                                val hasReadOnlyInfo = !canEdit && seat.status.supportsGuestName && !seat.friendName.isNullOrBlank()
                                                AuditoriumArmchair(
                                                    seat = seat,
                                                    seatWidth = seatWidth,
                                                    showNumber = seatWidth >= 19.dp,
                                                    height = seatHeight,
                                                    enabled = canEdit || hasReadOnlyInfo,
                                                    isSearchHighlighted = seat.id in searchResult.matchingSeatIds,
                                                    isSearchDimmed = searchQuery.isNotBlank() && searchResult.matchingSeatIds.isNotEmpty() && seat.id !in searchResult.matchingSeatIds,
                                                    onClick = { handleSeatShortTap(seat) },
                                                    onLongClick = {
                                                        if (canEdit) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            selectedSeatForAction = seat
                                                        } else if (hasReadOnlyInfo) {
                                                            selectedSeatForInfo = seat
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }
                                    } else {
                                        Spacer(modifier = Modifier.width(rowLabelWidth))
                                        Spacer(modifier = Modifier.weight(1f))
                                    }

                                    // Central Aisle separator
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier
                                            .width(aisleWidth)
                                            .height(seatHeight + 6.dp)
                                            .background(AisleSurface.copy(alpha = 0.65f))
                                    ) {
                                        val aisleLetter = when (i) {
                                            3 -> "P"
                                            4 -> "A"
                                            5 -> "S"
                                            6 -> "I"
                                            7 -> "L"
                                            8 -> "L"
                                            9 -> "O"
                                            else -> ""
                                        }
                                        if (aisleLetter.isNotEmpty()) {
                                            Text(
                                                text = aisleLetter,
                                                fontSize = if (effectiveWidth < 460.dp) 7.sp else 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF475569)
                                            )
                                        }
                                    }

                                    if (rowB != null) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(seatGap),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            rowB.seats.forEach { seat ->
                                                val hasReadOnlyInfo = !canEdit && seat.status.supportsGuestName && !seat.friendName.isNullOrBlank()
                                                AuditoriumArmchair(
                                                    seat = seat,
                                                    seatWidth = seatWidth,
                                                    showNumber = seatWidth >= 19.dp,
                                                    height = seatHeight,
                                                    enabled = canEdit || hasReadOnlyInfo,
                                                    isSearchHighlighted = seat.id in searchResult.matchingSeatIds,
                                                    isSearchDimmed = searchQuery.isNotBlank() && searchResult.matchingSeatIds.isNotEmpty() && seat.id !in searchResult.matchingSeatIds,
                                                    onClick = { handleSeatShortTap(seat) },
                                                    onLongClick = {
                                                        if (canEdit) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                            selectedSeatForAction = seat
                                                        } else if (hasReadOnlyInfo) {
                                                            selectedSeatForInfo = seat
                                                        }
                                                    },
                                                    modifier = Modifier.weight(1f)
                                                )
                                            }
                                        }

                                        RowLabelPill(
                                            row = rowB,
                                            width = rowLabelWidth,
                                            height = seatHeight,
                                            compact = effectiveWidth < 460.dp,
                                            enabled = canEdit,
                                            onClick = { if (canEdit) selectedRowForAction = rowB }
                                        )
                                    } else {
                                        Spacer(modifier = Modifier.weight(1f))
                                        Spacer(modifier = Modifier.width(rowLabelWidth))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            val openGuestSeat: (NamedFriendSeat) -> Unit = { entry ->
                val seat = AuditoriumSeat(
                    id = entry.seatId,
                    side = entry.side,
                    rowLabel = entry.rowLabel,
                    seatNumber = entry.seatNumber,
                    status = entry.status,
                    friendName = entry.name
                )
                if (canEdit) {
                    selectedSeatForAction = seat
                } else {
                    selectedSeatForInfo = seat
                }
            }
            if (namedFriends.isNotEmpty() || waitingFriends.isNotEmpty()) {
                val totalFriends = namedFriends.size + waitingFriends.size
                NamedGuestsSummaryCard(
                    title = "Amigos identificados ($totalFriends)",
                    subtitle = if (waitingFriends.isNotEmpty()) {
                        "${waitingFriends.size} sin asiento asignado"
                    } else {
                        null
                    },
                    guests = namedFriends,
                    waitingGuests = waitingFriends,
                    canEdit = canEdit,
                    assigningGuestId = assigningGuest?.id,
                    cardTag = "auditorium_named_friends_card",
                    chipTagPrefix = "friend_seat_chip_",
                    waitingChipTagPrefix = "unassigned_friend_chip_",
                    containerColor = Color(0xFF0A2417),
                    chipColor = SeatFriendsBody.copy(alpha = 0.8f),
                    borderColor = SeatFriendsBorder,
                    accentIconColor = Color(0xFF86EFAC),
                    onGuestClick = openGuestSeat,
                    onWaitingGuestClick = { guest ->
                        if (canEdit) {
                            assigningGroup = null
                            assigningGuest = if (assigningGuest?.id == guest.id) null else guest
                        }
                    },
                    onAssignGroupClick = { members ->
                        if (canEdit && members.size >= 2) {
                            assigningGuest = null
                            assigningGroup = members
                        }
                    }
                )
            }
            if (namedVisits.isNotEmpty() || waitingVisits.isNotEmpty()) {
                val totalVisits = namedVisits.size + waitingVisits.size
                NamedGuestsSummaryCard(
                    title = "Visitas identificadas ($totalVisits)",
                    subtitle = if (waitingVisits.isNotEmpty()) {
                        "${waitingVisits.size} sin asiento asignado"
                    } else {
                        null
                    },
                    guests = namedVisits,
                    waitingGuests = waitingVisits,
                    canEdit = canEdit,
                    assigningGuestId = assigningGuest?.id,
                    cardTag = "auditorium_named_visits_card",
                    chipTagPrefix = "visit_seat_chip_",
                    waitingChipTagPrefix = "unassigned_visit_chip_",
                    containerColor = Color(0xFF1F113B),
                    chipColor = SeatVisitBody.copy(alpha = 0.82f),
                    borderColor = SeatVisitBorder,
                    accentIconColor = Color(0xFFD8B4FE),
                    onGuestClick = openGuestSeat,
                    onWaitingGuestClick = { guest ->
                        if (canEdit) {
                            assigningGroup = null
                            assigningGuest = if (assigningGuest?.id == guest.id) null else guest
                        }
                    },
                    onAssignGroupClick = { members ->
                        if (canEdit && members.size >= 2) {
                            assigningGuest = null
                            assigningGroup = members
                        }
                    }
                )
            }

            // Bottom quick action bar (Reset + Print/PDF + Share PDF)
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showPrintPreview = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Imprimir / PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Button(
                        onClick = handleSharePdf,
                        enabled = !isSharingPdf,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF15803D),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("auditorium_share_pdf_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartir PDF", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                if (canEdit) {
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        border = BorderStroke(1.dp, Color(0xFFF87171).copy(alpha = 0.65f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFFCA5A5)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Reiniciar mapa", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        }
    }

    // Read-only guest name info dialog (for viewers tapping a named chair)
    selectedSeatForInfo?.let { seat ->
        val sideLabel = if (seat.rowLabel.startsWith("A")) AuditoriumSide.A.labelEs else AuditoriumSide.B.labelEs
        val cardFill = when (seat.status) {
            SeatStatus.VISIT -> SeatVisitBody.copy(alpha = 0.45f)
            SeatStatus.OCCUPIED -> SeatOccupiedBody.copy(alpha = 0.45f)
            else -> SeatFriendsBody.copy(alpha = 0.45f)
        }
        val cardBorder = when (seat.status) {
            SeatStatus.VISIT -> SeatVisitBorder.copy(alpha = 0.65f)
            SeatStatus.OCCUPIED -> SeatOccupiedBorder.copy(alpha = 0.65f)
            else -> SeatFriendsBorder.copy(alpha = 0.65f)
        }
        val accentTint = when (seat.status) {
            SeatStatus.VISIT -> Color(0xFFD8B4FE)
            SeatStatus.OCCUPIED -> Color(0xFFFCA5A5)
            else -> Color(0xFF86EFAC)
        }
        val badgeText = when (seat.status) {
            SeatStatus.VISIT -> "Visita (Morado)"
            SeatStatus.OCCUPIED -> "Ocupada (Rojo)"
            else -> "Amigos (Verde)"
        }
        AlertDialog(
            onDismissRequest = { selectedSeatForInfo = null },
            containerColor = Color(0xFF0E1A35),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text("Silla ${seat.rowLabel}-${seat.seatNumber} · $sideLabel")
            },
            text = {
                Surface(
                    color = cardFill,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = accentTint,
                            modifier = Modifier.size(22.dp)
                        )
                        Column {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentTint
                            )
                            Text(
                                text = seat.friendName.orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val infoName = seat.friendName?.trim().orEmpty()
                    if (canSendToFollowUp && seat.status.supportsDoorQueue && infoName.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                selectedSeatForInfo = null
                                onSendGuestToFollowUp(infoName)
                            }
                        ) {
                            Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF86EFAC))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("A Seguimiento", color = Color(0xFF86EFAC))
                        }
                    }
                    TextButton(onClick = { selectedSeatForInfo = null }) {
                        Text("Cerrar", color = Color(0xFF93C5FD))
                    }
                }
            },
            modifier = Modifier.testTag("auditorium_seat_info_dialog")
        )
    }

    // Confirmation dialog before short-tapping a named OCCUPIED, FRIENDS, or VISIT seat to another state
    if (canEdit) seatPendingStatusChange?.let { seat ->
        val nextStatus = seat.status.next()
        val guestName = seat.friendName.orEmpty()
        val currentColorName = when (seat.status) {
            SeatStatus.VISIT -> "morado"
            SeatStatus.OCCUPIED -> "rojo"
            else -> "verde"
        }
        val warningHeading = when (seat.status) {
            SeatStatus.VISIT -> "Advertencia: se borrará el nombre de la visita"
            SeatStatus.OCCUPIED -> "Advertencia: se borrará el nombre asignado"
            else -> "Advertencia: se borrará el nombre del invitado"
        }
        val guestLineLabel = when (seat.status) {
            SeatStatus.VISIT -> "Visita actual"
            SeatStatus.OCCUPIED -> "Persona actual"
            else -> "Invitado actual"
        }
        AlertDialog(
            onDismissRequest = { seatPendingStatusChange = null },
            containerColor = Color(0xFF0E1A35),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text("¿Cambiar estado de la silla ${seat.rowLabel}-${seat.seatNumber}?")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Esta silla está en $currentColorName (${seat.status.labelEs}) y cambiará a ${nextStatus.labelEs}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFFE2E8F0)
                    )
                    Surface(
                        color = Color(0xFF3A240B),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Text(
                                text = warningHeading,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFDE68A)
                            )
                            Text(
                                text = "$guestLineLabel: $guestName",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCycleSeat(seat.id)
                        seatPendingStatusChange = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auditorium_confirm_clear_friend_button")
                ) {
                    Text("Cambiar y borrar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { seatPendingStatusChange = null },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auditorium_cancel_clear_friend_button")
                ) {
                    Text("Cancelar", color = Color(0xFF93C5FD))
                }
            },
            modifier = Modifier.testTag("auditorium_confirm_clear_friend_dialog")
        )
    }

    // Single seat color/status picker modal (triggered by long press)
    if (canEdit) selectedSeatForAction?.let { seat ->
        val currentStatus = seatStatuses[seat.id] ?: SeatStatus.AVAILABLE
        val sideLabel = if (seat.rowLabel.startsWith("A")) AuditoriumSide.A.labelEs else AuditoriumSide.B.labelEs
        val initialName = seatNames[seat.id].orEmpty()
        val initialGroup = seatGroups[seat.id]
        val availableGroups = remember(seatGroups, waitingGuests) {
            AuditoriumConfig.availableFamilyGroups(seatGroups, waitingGuests)
        }
        var guestNameDraft by remember(seat.id, initialName) {
            mutableStateOf(initialName)
        }
        var activeNameEditorStatus by remember(seat.id, currentStatus) {
            mutableStateOf(currentStatus.takeIf { it.supportsGuestName })
        }
        var selectedGroupDraft by remember(seat.id, initialGroup) {
            mutableStateOf(initialGroup)
        }
        var groupExplicitlyChanged by remember(seat.id) {
            mutableStateOf(false)
        }
        var showNewGroupInput by remember(seat.id) {
            mutableStateOf(false)
        }
        var newGroupLabelDraft by remember(seat.id) {
            mutableStateOf("")
        }
        val handleNameChange: (String) -> Unit = { updated ->
            guestNameDraft = updated
            if (!groupExplicitlyChanged &&
                AuditoriumConfig.sanitizeFriendName(updated) != AuditoriumConfig.sanitizeFriendName(initialName)
            ) {
                selectedGroupDraft = null
            }
        }
        val saveSeatWithResolvedGroup: (SeatStatus) -> Unit = { targetStatus ->
            val resolvedGroup = if (!targetStatus.supportsDoorQueue || guestNameDraft.trim().isBlank()) {
                null
            } else if (showNewGroupInput && newGroupLabelDraft.trim().isNotBlank()) {
                AuditoriumConfig.createOrMatchSeatGroup(newGroupLabelDraft, availableGroups)
            } else {
                selectedGroupDraft
            }
            if (onSetSeatWithGroup != null && targetStatus.supportsDoorQueue) {
                onSetSeatWithGroup(seat.id, targetStatus, guestNameDraft, resolvedGroup)
            } else {
                onSetSeatStatus(seat.id, targetStatus, guestNameDraft)
            }
            selectedSeatForAction = null
        }
        AlertDialog(
            onDismissRequest = { selectedSeatForAction = null },
            containerColor = Color(0xFF0E1A35),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text("Silla ${seat.rowLabel}-${seat.seatNumber} · $sideLabel")
            },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Selecciona el color o estado para esta silla (actual: ${currentStatus.labelEs})",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF93C5FD)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    RowActionChoiceButton(
                        label = "Disponible (Azul)",
                        icon = Icons.Rounded.EventSeat,
                        container = SeatAvailableBody,
                        border = SeatAvailableBorder,
                        tag = "seat_action_available",
                        selected = currentStatus == SeatStatus.AVAILABLE,
                        swatchColor = SeatAvailableBack,
                        onClick = {
                            onSetSeatStatus(seat.id, SeatStatus.AVAILABLE, null)
                            selectedSeatForAction = null
                        }
                    )
                    RowActionChoiceButton(
                        label = "Ocupada (Rojo)",
                        icon = Icons.Rounded.Group,
                        container = SeatOccupiedBody,
                        border = SeatOccupiedBorder,
                        tag = "seat_action_occupied",
                        selected = currentStatus == SeatStatus.OCCUPIED,
                        swatchColor = SeatOccupiedBack,
                        onClick = {
                            if (activeNameEditorStatus != SeatStatus.OCCUPIED) {
                                activeNameEditorStatus = SeatStatus.OCCUPIED
                            } else {
                                onSetSeatStatus(seat.id, SeatStatus.OCCUPIED, guestNameDraft)
                                selectedSeatForAction = null
                            }
                        }
                    )
                    if (activeNameEditorStatus == SeatStatus.OCCUPIED) {
                        GuestNameEditorCard(
                            nameDraft = guestNameDraft,
                            onNameChange = handleNameChange,
                            label = "Nombre (opcional)",
                            placeholder = "Ej. Juan Pérez",
                            saveTextWithName = "Guardar como Ocupada",
                            saveTextWithoutName = "Marcar roja sin nombre",
                            containerColor = Color(0xFF3A1014),
                            accentBorder = SeatOccupiedBorder,
                            accentLight = Color(0xFFFCA5A5),
                            accentMuted = Color(0xFFFECACA),
                            buttonColor = SeatOccupiedBack,
                            inputTag = "seat_occupied_name_input",
                            saveButtonTag = "seat_occupied_name_save_button",
                            onSave = {
                                onSetSeatStatus(seat.id, SeatStatus.OCCUPIED, guestNameDraft)
                                selectedSeatForAction = null
                            }
                        )
                    }
                    RowActionChoiceButton(
                        label = "Amigos (Verde)",
                        icon = Icons.Rounded.Group,
                        container = SeatFriendsBody,
                        border = SeatFriendsBorder,
                        tag = "seat_action_friends",
                        selected = currentStatus == SeatStatus.FRIENDS,
                        swatchColor = SeatFriendsBack,
                        onClick = {
                            if (activeNameEditorStatus != SeatStatus.FRIENDS) {
                                activeNameEditorStatus = SeatStatus.FRIENDS
                            } else {
                                saveSeatWithResolvedGroup(SeatStatus.FRIENDS)
                            }
                        }
                    )
                    if (activeNameEditorStatus == SeatStatus.FRIENDS) {
                        GuestNameEditorCard(
                            nameDraft = guestNameDraft,
                            onNameChange = handleNameChange,
                            label = "Nombre del amigo (opcional)",
                            placeholder = "Ej. María López",
                            saveTextWithName = "Guardar como Amigos",
                            saveTextWithoutName = "Marcar verde sin nombre",
                            containerColor = Color(0xFF0A2E1C),
                            accentBorder = SeatFriendsBorder,
                            accentLight = Color(0xFF86EFAC),
                            accentMuted = Color(0xFFBBF7D0),
                            buttonColor = SeatFriendsBack,
                            inputTag = "seat_friend_name_input",
                            saveButtonTag = "seat_friend_name_save_button",
                            groupSection = if (guestNameDraft.trim().isNotEmpty()) {
                                {
                                    FamilyGroupSelector(
                                        availableGroups = availableGroups,
                                        selectedGroup = selectedGroupDraft,
                                        showNewGroupInput = showNewGroupInput,
                                        newGroupLabelDraft = newGroupLabelDraft,
                                        accentBorder = SeatFriendsBorder,
                                        accentLight = Color(0xFF86EFAC),
                                        onSelectGroup = { group ->
                                            selectedGroupDraft = group
                                            groupExplicitlyChanged = true
                                            showNewGroupInput = false
                                            newGroupLabelDraft = ""
                                        },
                                        onToggleNewGroup = {
                                            showNewGroupInput = !showNewGroupInput
                                            if (showNewGroupInput) {
                                                selectedGroupDraft = null
                                                groupExplicitlyChanged = true
                                            }
                                        },
                                        onNewGroupLabelChange = { newGroupLabelDraft = it }
                                    )
                                }
                            } else {
                                null
                            },
                            onSave = { saveSeatWithResolvedGroup(SeatStatus.FRIENDS) }
                        )
                    }
                    RowActionChoiceButton(
                        label = "Visita (Morado)",
                        icon = Icons.Rounded.Group,
                        container = SeatVisitBody,
                        border = SeatVisitBorder,
                        tag = "seat_action_visit",
                        selected = currentStatus == SeatStatus.VISIT,
                        swatchColor = SeatVisitBack,
                        onClick = {
                            if (activeNameEditorStatus != SeatStatus.VISIT) {
                                activeNameEditorStatus = SeatStatus.VISIT
                            } else {
                                saveSeatWithResolvedGroup(SeatStatus.VISIT)
                            }
                        }
                    )
                    if (activeNameEditorStatus == SeatStatus.VISIT) {
                        GuestNameEditorCard(
                            nameDraft = guestNameDraft,
                            onNameChange = handleNameChange,
                            label = "Nombre de la visita (opcional)",
                            placeholder = "Ej. Carlos Mendoza",
                            saveTextWithName = "Guardar como Visita",
                            saveTextWithoutName = "Marcar morado sin nombre",
                            containerColor = Color(0xFF231144),
                            accentBorder = SeatVisitBorder,
                            accentLight = Color(0xFFD8B4FE),
                            accentMuted = Color(0xFFE9D5FF),
                            buttonColor = SeatVisitBack,
                            inputTag = "seat_visit_name_input",
                            saveButtonTag = "seat_visit_name_save_button",
                            groupSection = if (guestNameDraft.trim().isNotEmpty()) {
                                {
                                    FamilyGroupSelector(
                                        availableGroups = availableGroups,
                                        selectedGroup = selectedGroupDraft,
                                        showNewGroupInput = showNewGroupInput,
                                        newGroupLabelDraft = newGroupLabelDraft,
                                        accentBorder = SeatVisitBorder,
                                        accentLight = Color(0xFFD8B4FE),
                                        onSelectGroup = { group ->
                                            selectedGroupDraft = group
                                            groupExplicitlyChanged = true
                                            showNewGroupInput = false
                                            newGroupLabelDraft = ""
                                        },
                                        onToggleNewGroup = {
                                            showNewGroupInput = !showNewGroupInput
                                            if (showNewGroupInput) {
                                                selectedGroupDraft = null
                                                groupExplicitlyChanged = true
                                            }
                                        },
                                        onNewGroupLabelChange = { newGroupLabelDraft = it }
                                    )
                                }
                            } else {
                                null
                            },
                            onSave = { saveSeatWithResolvedGroup(SeatStatus.VISIT) }
                        )
                    }
                    WaitingGuestPickerStrip(
                        waitingGuests = waitingGuests,
                        onPickGuest = { guest ->
                            onAssignWaitingGuest(guest.id, seat.id)
                            assigningGuest = null
                            selectedSeatForAction = null
                            Toast.makeText(
                                context,
                                "Silla ${seat.rowLabel}-${seat.seatNumber} asignada a ${guest.name}",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val actionName = seat.friendName?.trim().orEmpty()
                    if (canSendToFollowUp && seat.status.supportsDoorQueue && actionName.isNotEmpty()) {
                        TextButton(
                            onClick = {
                                selectedSeatForAction = null
                                onSendGuestToFollowUp(actionName)
                            },
                            modifier = Modifier.testTag("seat_send_to_followup_button")
                        ) {
                            Icon(Icons.Rounded.PersonSearch, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF86EFAC))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("A Seguimiento", color = Color(0xFF86EFAC))
                        }
                    }
                    TextButton(onClick = { selectedSeatForAction = null }) {
                        Text("Cerrar", color = Color(0xFF93C5FD))
                    }
                }
            },
            modifier = Modifier.testTag("auditorium_seat_action_dialog")
        )
    }

    // Door reception check-in dialog
    if (effectiveCanRegisterQueue && showDoorCheckInDialog) {
        DoorCheckInDialog(
            waitingGuests = waitingGuests,
            onAddGuest = onAddWaitingGuest,
            onRemoveGuest = onRemoveWaitingGuest,
            onStartAssignGuest = { guest ->
                assigningGroup = null
                assigningGuest = guest
                showDoorCheckInDialog = false
            },
            onDismiss = { showDoorCheckInDialog = false },
            onAddGroup = onAddWaitingGroup,
            onStartAssignGroup = { members ->
                assigningGuest = null
                assigningGroup = members
                showDoorCheckInDialog = false
            },
            onSendToFollowUp = { guestName ->
                showDoorCheckInDialog = false
                onSendGuestToFollowUp(guestName)
            },
            canSendToFollowUp = canSendToFollowUp,
            canAssignSeats = canEdit
        )
    }

    // Confirmation dialog when assigning a waiting guest onto a seat that is not currently AVAILABLE
    if (canEdit) seatOverwriteCandidate?.let { (seat, guest) ->
        val existingInfo = if (!seat.friendName.isNullOrBlank()) {
            "${seat.status.labelEs}: ${seat.friendName}"
        } else {
            seat.status.labelEs
        }
        AlertDialog(
            onDismissRequest = { seatOverwriteCandidate = null },
            containerColor = Color(0xFF0E1A35),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(28.dp)
                )
            },
            title = {
                Text("¿Reemplazar silla ${seat.rowLabel}-${seat.seatNumber}?")
            },
            text = {
                Text(
                    text = "Esta silla está marcada como $existingInfo. ¿Deseas reemplazarla para asignar a ${guest.name} (${guest.status.labelEs})?",
                    color = Color(0xFFE2E8F0)
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAssignWaitingGuest(guest.id, seat.id)
                        seatOverwriteCandidate = null
                        assigningGuest = null
                        Toast.makeText(
                            context,
                            "Silla ${seat.rowLabel}-${seat.seatNumber} asignada a ${guest.name}",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFD97706),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auditorium_confirm_overwrite_assign_button")
                ) {
                    Text("Sí, asignar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { seatOverwriteCandidate = null },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("auditorium_cancel_overwrite_assign_button")
                ) {
                    Text("Elegir otra", color = Color(0xFF93C5FD))
                }
            },
            modifier = Modifier.testTag("auditorium_confirm_overwrite_assign_dialog")
        )
    }

    // Row bulk action modal dialog
    if (canEdit) selectedRowForAction?.let { row ->
        val freshRow = remember(seatStatuses, row.label, row.side) {
            AuditoriumConfig.buildRows(row.side, seatStatuses).firstOrNull { it.label == row.label } ?: row
        }
        AlertDialog(
            onDismissRequest = { selectedRowForAction = null },
            containerColor = Color(0xFF0E1A35),
            titleContentColor = Color.White,
            textContentColor = Color(0xFFCBD5E1),
            title = {
                Text("Fila ${freshRow.label} · ${freshRow.side.labelEs}")
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Disponibles: ${freshRow.availableCount} · Ocupadas: ${freshRow.occupiedCount} · Amigos: ${freshRow.friendsCount} · Visitas: ${freshRow.visitsCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF93C5FD)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    RowActionChoiceButton(
                        label = "Marcar fila como Disponible",
                        icon = Icons.Rounded.EventSeat,
                        container = SeatAvailableBody,
                        border = SeatAvailableBorder,
                        tag = "row_action_available",
                        onClick = {
                            onSetRowStatus(freshRow.label, SeatStatus.AVAILABLE)
                            selectedRowForAction = null
                        }
                    )
                    RowActionChoiceButton(
                        label = "Marcar fila como Ocupada",
                        icon = Icons.Rounded.Group,
                        container = SeatOccupiedBody,
                        border = SeatOccupiedBorder,
                        tag = "row_action_occupied",
                        onClick = {
                            onSetRowStatus(freshRow.label, SeatStatus.OCCUPIED)
                            selectedRowForAction = null
                        }
                    )
                    RowActionChoiceButton(
                        label = "Marcar fila como Amigos",
                        icon = Icons.Rounded.Group,
                        container = SeatFriendsBody,
                        border = SeatFriendsBorder,
                        tag = "row_action_friends",
                        onClick = {
                            onSetRowStatus(freshRow.label, SeatStatus.FRIENDS)
                            selectedRowForAction = null
                        }
                    )
                    RowActionChoiceButton(
                        label = "Marcar fila como Visita",
                        icon = Icons.Rounded.Group,
                        container = SeatVisitBody,
                        border = SeatVisitBorder,
                        tag = "row_action_visit",
                        onClick = {
                            onSetRowStatus(freshRow.label, SeatStatus.VISIT)
                            selectedRowForAction = null
                        }
                    )
                    OutlinedButton(
                        onClick = {
                            onCycleRow(freshRow.label)
                            selectedRowForAction = null
                        },
                        border = BorderStroke(1.dp, Color(0xFF60A5FA).copy(alpha = 0.6f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFFBFDBFE)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("row_action_cycle")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Ciclar toda la fila")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedRowForAction = null }) {
                    Text("Cerrar", color = Color(0xFF93C5FD))
                }
            },
            modifier = Modifier.testTag("auditorium_row_action_dialog")
        )
    }

    // Service history dialog
    if (showHistoryDialog) {
        AuditoriumServiceHistoryDialog(
            snapshots = serviceSnapshots,
            canEdit = isAdmin,
            onSaveCurrentSnapshot = { title ->
                if (isAdmin) {
                    onSaveServiceSnapshot(title)
                    Toast.makeText(context, "Guardado en historial: $title", Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteSnapshot = { id ->
                if (isAdmin) {
                    onDeleteServiceSnapshot(id)
                }
            },
            onDismiss = { showHistoryDialog = false }
        )
    }

    // Custom confirmation modal for Reset with optional save-to-history (admins only)
    if (canEdit && showResetDialog) {
        AuditoriumSaveAndResetDialog(
            waitingCount = waitingGuests.size,
            canSaveHistory = isAdmin,
            onSaveAndReset = { title ->
                if (isAdmin) {
                    onSaveServiceSnapshot(title)
                    onResetAll()
                    showResetDialog = false
                    Toast.makeText(context, "Guardado en historial y mapa reiniciado", Toast.LENGTH_SHORT).show()
                }
            },
            onResetWithoutSaving = {
                onResetAll()
                showResetDialog = false
            },
            onDismiss = { showResetDialog = false }
        )
    }

    if (showPermissionRevokedDialog) {
        AuditoriumPermissionRevokedDialog(
            onDismiss = { showPermissionRevokedDialog = false }
        )
    }

    // Clean white-background print/PDF preview dialog
    if (showPrintPreview) {
        AuditoriumPrintPreviewDialog(
            seatStatuses = seatStatuses,
            seatNames = seatNames,
            waitingGuests = waitingGuests,
            summary = summary,
            onPrintOrSavePdf = {
                showPrintPreview = false
                AuditoriumPdfPrinter.printOrSavePdf(context, seatStatuses, "CAPES JUDA", seatNames, waitingGuests)
            },
            onSharePdf = {
                showPrintPreview = false
                handleSharePdf()
            },
            onDismiss = { showPrintPreview = false }
        )
    }
}

@Composable
private fun AuditoriumStageHeader(glowPulse: Float) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        // Ambient radial spotlights in blue, magenta and purple
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = glowPulse }
        ) {
            val w = size.width
            val h = size.height
            drawRect(color = Color(0xFF0A1024))
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StageBlueGlow.copy(alpha = 0.55f), Color.Transparent),
                    center = Offset(w * 0.18f, h * 0.15f),
                    radius = w * 0.36f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StageMagentaGlow.copy(alpha = 0.45f), Color.Transparent),
                    center = Offset(w * 0.50f, h * 0.05f),
                    radius = w * 0.34f
                )
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(StagePurpleGlow.copy(alpha = 0.52f), Color.Transparent),
                    center = Offset(w * 0.82f, h * 0.15f),
                    radius = w * 0.36f
                )
            )
            // Subtle light strip along the top edge of the stage
            drawLine(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        StageBlueGlow.copy(alpha = 0.85f),
                        StageMagentaGlow.copy(alpha = 0.90f),
                        StagePurpleGlow.copy(alpha = 0.85f)
                    )
                ),
                start = Offset(w * 0.06f, 4f),
                end = Offset(w * 0.94f, 4f),
                strokeWidth = 3f
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "ESCENARIO / ALTAR",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp
            )
            Text(
                text = "Auditorio Principal · ${AuditoriumConfig.TOTAL_SEATS} Butacas",
                color = Color(0xFFE2E8F0).copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelSmall
            )
        }
    }
}

@Composable
private fun SummaryCounterCard(
    label: String,
    sublabel: String,
    count: Int,
    accent: Color,
    container: Color,
    tag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
        modifier = modifier.testTag(tag)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp)
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                maxLines = 1
            )
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = sublabel,
                fontSize = 9.sp,
                color = Color(0xFF94A3B8),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LegendSwatch(label: String, fill: Color, border: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(fill, RoundedCornerShape(3.dp))
                .border(1.dp, border, RoundedCornerShape(3.dp))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFFCBD5E1)
        )
    }
}

@Composable
private fun RowLabelPill(
    row: AuditoriumRow,
    width: Dp,
    height: Dp,
    compact: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val dotColor = when {
        row.occupiedCount == row.seats.size -> SeatOccupiedBorder
        row.friendsCount == row.seats.size -> SeatFriendsBorder
        row.visitsCount == row.seats.size -> SeatVisitBorder
        row.occupiedCount > 0 || row.friendsCount > 0 || row.visitsCount > 0 -> Color(0xFFFBBF24)
        else -> SeatAvailableBorder.copy(alpha = 0.55f)
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(width)
            .heightIn(min = height.coerceAtLeast(20.dp))
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(RowPillBg)
            .border(1.dp, RowPillBorder, RoundedCornerShape(6.dp))
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = "Editar fila ${row.label}",
                onClick = onClick
            )
            .semantics {
                contentDescription = "Fila ${row.label}: ${row.availableCount} disponibles, ${row.occupiedCount} ocupadas, ${row.friendsCount} amigos, ${row.visitsCount} visitas"
            }
            .testTag("auditorium_row_${row.label}")
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = row.label,
                fontSize = if (compact) 7.5.sp else 9.5.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFE2E8F0),
                maxLines = 1
            )
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .background(dotColor, CircleShape)
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AuditoriumArmchair(
    seat: AuditoriumSeat,
    seatWidth: Dp,
    showNumber: Boolean,
    height: Dp,
    enabled: Boolean = true,
    isSearchHighlighted: Boolean = false,
    isSearchDimmed: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val (backColor, bodyColor, borderColor, textColor) = when (seat.status) {
        SeatStatus.AVAILABLE -> QuadColors(SeatAvailableBack, SeatAvailableBody, SeatAvailableBorder, SeatAvailableText)
        SeatStatus.OCCUPIED -> QuadColors(SeatOccupiedBack, SeatOccupiedBody, SeatOccupiedBorder, Color.White)
        SeatStatus.FRIENDS -> QuadColors(SeatFriendsBack, SeatFriendsBody, SeatFriendsBorder, Color.White)
        SeatStatus.VISIT -> QuadColors(SeatVisitBack, SeatVisitBody, SeatVisitBorder, Color.White)
    }
    val hasGuestName = seat.status.supportsGuestName && !seat.friendName.isNullOrBlank()
    val showInlineName = hasGuestName && seatWidth >= 28.dp

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(height)
            .graphicsLayer { alpha = if (isSearchDimmed) 0.35f else 1f }
            .clip(RoundedCornerShape(4.dp))
            .then(
                if (isSearchHighlighted) {
                    Modifier.border(2.dp, Color(0xFFFBBF24), RoundedCornerShape(4.dp))
                } else {
                    Modifier
                }
            )
            .combinedClickable(
                enabled = enabled,
                role = Role.Button,
                onClickLabel = "Cambiar estado de silla ${seat.rowLabel}-${seat.seatNumber}",
                onLongClickLabel = "Elegir color o nombre para silla ${seat.rowLabel}-${seat.seatNumber}",
                onClick = onClick,
                onLongClick = onLongClick
            )
            .semantics {
                contentDescription = if (hasGuestName) {
                    "Silla ${seat.rowLabel}-${seat.seatNumber}, ${seat.status.labelEs}: ${seat.friendName}"
                } else {
                    "Silla ${seat.rowLabel}-${seat.seatNumber}, ${seat.status.labelEs}"
                }
            }
            .testTag("auditorium_seat_${seat.id}")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val armW = (w * 0.14f).coerceAtLeast(1.6f)
            // Backrest cushion
            drawRoundRect(
                color = backColor,
                topLeft = Offset(armW * 0.8f, 0f),
                size = Size(w - armW * 1.6f, h * 0.44f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = borderColor.copy(alpha = 0.85f),
                topLeft = Offset(armW * 0.8f, 0f),
                size = Size(w - armW * 1.6f, h * 0.44f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 1f)
            )
            // Seat cushion base
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(armW * 0.6f, h * 0.34f),
                size = Size(w - armW * 1.2f, h * 0.60f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            // Left armrest
            drawRoundRect(
                color = borderColor.copy(alpha = 0.65f),
                topLeft = Offset(0f, h * 0.30f),
                size = Size(armW, h * 0.62f),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
            // Right armrest
            drawRoundRect(
                color = borderColor.copy(alpha = 0.65f),
                topLeft = Offset(w - armW, h * 0.30f),
                size = Size(armW, h * 0.62f),
                cornerRadius = CornerRadius(2.5f, 2.5f)
            )
            // Subtle inner front rim
            drawRoundRect(
                color = borderColor.copy(alpha = 0.55f),
                topLeft = Offset(armW * 0.6f, h * 0.34f),
                size = Size(w - armW * 1.2f, h * 0.60f),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 0.9f)
            )
        }

        if (hasGuestName && !showInlineName) {
            // Subtle indicator dot when unzoomed on narrow screens so named friends/visits stand out
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 1.dp, end = 2.dp)
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.6.dp, bodyColor, CircleShape)
            )
        }

        if (showInlineName) {
            val shortName = AuditoriumConfig.shortFriendLabel(
                seat.friendName.orEmpty(),
                maxChars = if (seatWidth >= 46.dp) 8 else 5
            )
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(top = height * 0.14f, start = 2.dp, end = 2.dp)
            ) {
                Text(
                    text = shortName,
                    fontSize = if (seatWidth >= 42.dp) 7.5.sp else 6.sp,
                    lineHeight = 7.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else if (showNumber) {
            Text(
                text = seat.seatNumber.toString(),
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                modifier = Modifier.padding(top = height * 0.24f)
            )
        }
    }
}

@Composable
private fun GuestNameEditorCard(
    nameDraft: String,
    onNameChange: (String) -> Unit,
    label: String,
    placeholder: String,
    saveTextWithName: String,
    saveTextWithoutName: String,
    containerColor: Color,
    accentBorder: Color,
    accentLight: Color,
    accentMuted: Color,
    buttonColor: Color,
    inputTag: String,
    saveButtonTag: String,
    groupSection: (@Composable () -> Unit)? = null,
    onSave: () -> Unit
) {
    Surface(
        color = containerColor,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, accentBorder.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(10.dp)
        ) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { value ->
                    if (value.length <= AuditoriumConfig.MAX_FRIEND_NAME_LENGTH) {
                        onNameChange(value)
                    }
                },
                label = { Text(label) },
                placeholder = { Text(placeholder) },
                singleLine = true,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = accentLight
                    )
                },
                trailingIcon = {
                    if (nameDraft.isNotEmpty()) {
                        IconButton(onClick = { onNameChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar nombre",
                                tint = accentLight
                            )
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = accentBorder,
                    unfocusedBorderColor = accentBorder.copy(alpha = 0.55f),
                    focusedLabelColor = accentLight,
                    unfocusedLabelColor = accentMuted,
                    focusedPlaceholderColor = accentLight.copy(alpha = 0.6f),
                    unfocusedPlaceholderColor = accentLight.copy(alpha = 0.5f),
                    cursorColor = accentBorder
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(inputTag)
            )
            groupSection?.invoke()
            Button(
                onClick = onSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonColor,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(saveButtonTag)
            ) {
                Text(
                    text = if (nameDraft.trim().isNotEmpty()) {
                        saveTextWithName
                    } else {
                        saveTextWithoutName
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyGroupSelector(
    availableGroups: List<SeatGroupInfo>,
    selectedGroup: SeatGroupInfo?,
    showNewGroupInput: Boolean,
    newGroupLabelDraft: String,
    accentBorder: Color,
    accentLight: Color,
    onSelectGroup: (SeatGroupInfo?) -> Unit,
    onToggleNewGroup: () -> Unit,
    onNewGroupLabelChange: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("seat_group_selector")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Group,
                contentDescription = null,
                tint = accentLight,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "Grupo familiar (opcional)",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = accentLight
            )
        }
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            val noGroupSelected = selectedGroup == null && !showNewGroupInput
            Surface(
                color = if (noGroupSelected) accentBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.25f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (noGroupSelected) accentLight else accentBorder.copy(alpha = 0.4f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onSelectGroup(null) }
                    .testTag("seat_group_chip_none")
            ) {
                Text(
                    text = "Sin grupo",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (noGroupSelected) FontWeight.Bold else FontWeight.Medium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            availableGroups.forEach { group ->
                val isSelected = selectedGroup?.groupId == group.groupId && !showNewGroupInput
                Surface(
                    color = if (isSelected) accentBorder.copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) Color(0xFFFBBF24) else accentBorder.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onSelectGroup(group) }
                        .testTag("seat_group_chip_${group.groupId}")
                ) {
                    Text(
                        text = group.groupLabel?.takeIf { it.isNotBlank() } ?: "Familia / Grupo",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            Surface(
                color = if (showNewGroupInput) Color(0xFFD97706).copy(alpha = 0.35f) else Color.Black.copy(alpha = 0.25f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, if (showNewGroupInput) Color(0xFFFBBF24) else accentBorder.copy(alpha = 0.45f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onToggleNewGroup)
                    .testTag("seat_group_chip_new")
            ) {
                Text(
                    text = "+ Nuevo grupo",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        if (showNewGroupInput) {
            OutlinedTextField(
                value = newGroupLabelDraft,
                onValueChange = { if (it.length <= 30) onNewGroupLabelChange(it) },
                label = { Text("Nombre de la familia o grupo") },
                placeholder = { Text("Ej. Familia López") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFFFBBF24),
                    unfocusedBorderColor = accentBorder.copy(alpha = 0.55f),
                    focusedLabelColor = Color(0xFFFDE68A),
                    unfocusedLabelColor = accentLight
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("seat_new_group_input")
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NamedGuestsSummaryCard(
    title: String,
    subtitle: String? = null,
    guests: List<NamedFriendSeat>,
    waitingGuests: List<WaitingGuest> = emptyList(),
    canEdit: Boolean = false,
    assigningGuestId: String? = null,
    cardTag: String,
    chipTagPrefix: String,
    waitingChipTagPrefix: String = "unassigned_guest_chip_",
    containerColor: Color,
    chipColor: Color,
    borderColor: Color,
    accentIconColor: Color,
    onGuestClick: (NamedFriendSeat) -> Unit,
    onWaitingGuestClick: (WaitingGuest) -> Unit = {},
    onAssignGroupClick: (List<WaitingGuest>) -> Unit = {}
) {
    val partition = remember(guests, waitingGuests) {
        AuditoriumConfig.partitionGuestsByGroup(guests, waitingGuests)
    }
    val hasGroups = partition.groups.isNotEmpty()
    val hasIndividuals = partition.individualAssigned.isNotEmpty() || partition.individualWaiting.isNotEmpty()

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, borderColor.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag)
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = accentIconColor,
                    modifier = Modifier.size(18.dp)
                )
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (subtitle != null) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFDE68A)
                        )
                    }
                }
            }

            // Family / group sub-cards
            partition.groups.forEach { group ->
                Surface(
                    color = Color.Black.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, borderColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("${cardTag}_group_${group.groupId}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = "Familia o grupo",
                                    tint = accentIconColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${group.label} (${group.totalMembers})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (group.waitingGuests.isNotEmpty()) {
                                    Text(
                                        text = "· ${group.waitingGuests.size} sin silla",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A),
                                        maxLines = 1
                                    )
                                }
                            }
                            if (canEdit && group.waitingGuests.size >= 2) {
                                Surface(
                                    color = Color(0xFFD97706).copy(alpha = 0.25f),
                                    shape = RoundedCornerShape(999.dp),
                                    border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onAssignGroupClick(group.waitingGuests) }
                                        .testTag("${cardTag}_assign_group_${group.groupId}")
                                ) {
                                    Text(
                                        text = "Ubicar juntos",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFFEF3C7),
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        GuestChipFlow(
                            assigned = group.assignedGuests,
                            waiting = group.waitingGuests,
                            canEdit = canEdit,
                            assigningGuestId = assigningGuestId,
                            chipTagPrefix = chipTagPrefix,
                            waitingChipTagPrefix = waitingChipTagPrefix,
                            containerColor = containerColor,
                            chipColor = chipColor,
                            borderColor = borderColor,
                            onGuestClick = onGuestClick,
                            onWaitingGuestClick = onWaitingGuestClick
                        )
                    }
                }
            }

            if (hasIndividuals) {
                if (hasGroups) {
                    Text(
                        text = "Individuales",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = accentIconColor.copy(alpha = 0.9f),
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }
                GuestChipFlow(
                    assigned = partition.individualAssigned,
                    waiting = partition.individualWaiting,
                    canEdit = canEdit,
                    assigningGuestId = assigningGuestId,
                    chipTagPrefix = chipTagPrefix,
                    waitingChipTagPrefix = waitingChipTagPrefix,
                    containerColor = containerColor,
                    chipColor = chipColor,
                    borderColor = borderColor,
                    onGuestClick = onGuestClick,
                    onWaitingGuestClick = onWaitingGuestClick
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GuestChipFlow(
    assigned: List<NamedFriendSeat>,
    waiting: List<WaitingGuest>,
    canEdit: Boolean,
    assigningGuestId: String?,
    chipTagPrefix: String,
    waitingChipTagPrefix: String,
    containerColor: Color,
    chipColor: Color,
    borderColor: Color,
    onGuestClick: (NamedFriendSeat) -> Unit,
    onWaitingGuestClick: (WaitingGuest) -> Unit
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        assigned.forEach { guest ->
            Surface(
                color = chipColor,
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(1.dp, borderColor.copy(alpha = 0.65f)),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = { onGuestClick(guest) })
                    .testTag("$chipTagPrefix${guest.seatId}")
            ) {
                Text(
                    text = "${guest.rowLabel}-${guest.seatNumber} · ${guest.name}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        waiting.forEach { guest ->
            val isSelected = guest.id == assigningGuestId
            Surface(
                color = containerColor.copy(alpha = 0.95f),
                shape = RoundedCornerShape(999.dp),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = if (isSelected) Color(0xFFFBBF24) else Color(0xFFF59E0B).copy(alpha = 0.85f)
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(
                        enabled = canEdit,
                        onClick = { onWaitingGuestClick(guest) }
                    )
                    .testTag("$waitingChipTagPrefix${guest.id}")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = "Sin asiento asignado · ${guest.name}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFFEF3C7),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (canEdit) {
                        Icon(
                            imageVector = Icons.Rounded.EventSeat,
                            contentDescription = "Asignar asiento a ${guest.name}",
                            tint = Color(0xFFFBBF24),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RowActionChoiceButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    container: Color,
    border: Color,
    tag: String,
    selected: Boolean = false,
    swatchColor: Color? = null,
    onClick: () -> Unit
) {
    Surface(
        color = container,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) Color.White else border.copy(alpha = 0.7f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            if (swatchColor != null) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Estado actual",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

private data class QuadColors(
    val back: Color,
    val body: Color,
    val border: Color,
    val text: Color
)
