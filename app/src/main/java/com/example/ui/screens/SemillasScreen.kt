package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Decision
import com.example.model.DecisionDraft
import com.example.model.DecisionType
import com.example.model.Semilla
import com.example.model.SemillaDraft
import com.example.model.SemillaGeo
import com.example.model.SemillaLogoStyle
import com.example.model.SemillaRankingItem
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.HistoricalDecisionPin
import com.example.ui.components.MapFocusTarget
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.QuickSemillaDecisionDialog
import com.example.ui.components.SemillaFormDialog
import com.example.ui.components.SemillaLogoPickerDialog
import com.example.ui.components.SemillasMapView
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.ui.theme.SapphireAccent
import com.example.ui.theme.SapphireContainer
import kotlin.math.abs

private enum class SemillasTab { MAP, RANKING }

@Composable
fun SemillasScreen(
    role: UserRole,
    currentUserId: String,
    semillasState: UiState<SyncedCollection<Semilla>>,
    rankedSemillas: List<SemillaRankingItem>,
    teamMembers: List<UserProfile>,
    isSaving: Boolean,
    onSaveSemilla: (SemillaDraft, onSuccess: (String) -> Unit) -> Unit,
    onDeleteSemilla: (String, onDeleted: () -> Unit) -> Unit,
    onRegisterDecisionForSemilla: (DecisionDraft, onSuccess: (String) -> Unit) -> Unit,
    onRecalculateStats: () -> Unit,
    onShowFeedback: (String) -> Unit,
    visibleDecisions: List<Decision> = emptyList(),
    onOpenDecision: (String) -> Unit = {},
    logoStyle: SemillaLogoStyle = SemillaLogoStyle.SEMILLA,
    onUpdateLogoStyle: (SemillaLogoStyle) -> Unit = {},
    hasAdminSemillaPermission: Boolean = false,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val isAdmin = role.isAdminOrAbove
    val isSuperAdmin = role == UserRole.SUPER_ADMIN
    val isSemillaLeader = role.isSemillaLeader

    var activeTab by remember { mutableStateOf(SemillasTab.MAP) }
    var selectedZoneFilter by remember { mutableStateOf<String?>(null) }
    var selectedSemillaId by remember { mutableStateOf<String?>(null) }
    var pickModeEnabled by remember { mutableStateOf(false) }
    var showHistoricalPins by remember { mutableStateOf(true) }
    var pickedCoordinates by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var focusSeq by remember { mutableLongStateOf(0L) }
    var focusTarget by remember { mutableStateOf<MapFocusTarget?>(null) }

    var showFormDialog by remember { mutableStateOf(false) }
    var showLogoPickerDialog by remember { mutableStateOf(false) }
    var editingSemilla by remember { mutableStateOf<Semilla?>(null) }
    var quickDecisionSemilla by remember { mutableStateOf<Semilla?>(null) }
    var semillaToDelete by remember { mutableStateOf<Semilla?>(null) }

    val customZoneNames = remember(rankedSemillas) {
        val presetNames = SemillaGeo.ZONE_PRESETS.map { it.name }
        rankedSemillas
            .map { it.semilla.zone.trim() }
            .filter { z -> z.isNotBlank() && presetNames.none { it.equals(z, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }
    val filteredRanking = remember(rankedSemillas, selectedZoneFilter) {
        if (selectedZoneFilter == null) rankedSemillas
        else rankedSemillas.filter { it.semilla.zone.equals(selectedZoneFilter, ignoreCase = true) }
    }
    val growthRanking = remember(filteredRanking, isSemillaLeader, currentUserId) {
        if (isSemillaLeader) {
            filteredRanking.filter { it.semilla.leaderUid == currentUserId }
        } else {
            filteredRanking
        }
    }
    val selectedItem = remember(rankedSemillas, selectedSemillaId) {
        rankedSemillas.firstOrNull { it.semilla.id == selectedSemillaId }
    }
    val semillasById = remember(rankedSemillas) {
        rankedSemillas.associateBy { it.semilla.id }
    }
    val historicalPins = remember(visibleDecisions, semillasById, selectedZoneFilter) {
        visibleDecisions.mapNotNull { decision ->
            val lat = decision.semillaLatitude ?: return@mapNotNull null
            val lng = decision.semillaLongitude ?: return@mapNotNull null
            if (!SemillaGeo.isValidCoordinates(lat, lng)) return@mapNotNull null
            val live = decision.semillaId?.let { semillasById[it]?.semilla }
            if (selectedZoneFilter != null && live != null &&
                !live.zone.equals(selectedZoneFilter, ignoreCase = true)
            ) {
                return@mapNotNull null
            }
            val movedOrDeleted = live == null ||
                abs(live.latitude - lat) > 0.00015 ||
                abs(live.longitude - lng) > 0.00015
            if (!movedOrDeleted) return@mapNotNull null
            HistoricalDecisionPin(
                decisionId = decision.id,
                personName = decision.fullName,
                semillaName = decision.semillaName ?: live?.name ?: "Semilla anterior",
                latitude = lat,
                longitude = lng
            )
        }
    }

    if (showFormDialog) {
        SemillaFormDialog(
            existing = editingSemilla,
            initialCoordinates = pickedCoordinates,
            teamMembers = teamMembers,
            isAdmin = isAdmin,
            isSaving = isSaving,
            availableZones = customZoneNames,
            onDismiss = {
                showFormDialog = false
                editingSemilla = null
            },
            onSave = { draft ->
                onSaveSemilla(draft) { savedId ->
                    showFormDialog = false
                    editingSemilla = null
                    pickModeEnabled = false
                    pickedCoordinates = null
                    selectedSemillaId = savedId
                    focusSeq++
                    focusTarget = MapFocusTarget(draft.latitude, draft.longitude, 15, focusSeq)
                }
            }
        )
    }

    if (showLogoPickerDialog && isSuperAdmin) {
        SemillaLogoPickerDialog(
            currentStyle = logoStyle,
            isSaving = isSaving,
            onDismiss = { showLogoPickerDialog = false },
            onSelect = { selectedStyle ->
                onUpdateLogoStyle(selectedStyle)
                showLogoPickerDialog = false
            }
        )
    }

    quickDecisionSemilla?.let { targetSemilla ->
        QuickSemillaDecisionDialog(
            semilla = targetSemilla,
            isSaving = isSaving,
            onDismiss = { quickDecisionSemilla = null },
            onSubmit = { draft ->
                onRegisterDecisionForSemilla(draft) {
                    quickDecisionSemilla = null
                    onShowFeedback("Registrado en ${targetSemilla.name}")
                }
            }
        )
    }

    semillaToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { semillaToDelete = null },
            title = { Text("Eliminar Semilla") },
            text = {
                Text("¿Deseas eliminar \"${target.name}\"? Las fichas ya registradas conservarán su información.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        semillaToDelete = null
                        onDeleteSemilla(target.id) {
                            if (selectedSemillaId == target.id) selectedSemillaId = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Eliminar")
                }
            },
            dismissButton = {
                TextButton(onClick = { semillaToDelete = null }) {
                    Text("Cancelar")
                }
            }
        )
    }

    fun openExternalMaps(semilla: Semilla) {
        val label = Uri.encode("${semilla.name} (${semilla.zone})")
        val uri = Uri.parse("geo:${semilla.latitude},${semilla.longitude}?q=${semilla.latitude},${semilla.longitude}($label)")
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, uri))
        }.onFailure {
            onShowFeedback("Coordenadas: ${SemillaGeo.formatCoord(semilla.latitude)}, ${SemillaGeo.formatCoord(semilla.longitude)}")
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(top = 8.dp)
    ) {
        // Cabecera compacta + selector Mapa / Ranking
        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .widthIn(max = 960.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Mapa de Semillas",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Atiquizaya, Turín, San Lorenzo, Llano Doña María y Ahuachapán",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isSuperAdmin) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = { showLogoPickerDialog = true },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("choose_semilla_logo_button")
                    ) {
                        Icon(
                            Icons.Rounded.Image,
                            contentDescription = "Elegir logo de Semilla",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Logo")
                    }
                }
                if (isAdmin) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            editingSemilla = null
                            showFormDialog = true
                        },
                        enabled = !isSaving,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("add_semilla_button")
                    ) {
                        Icon(
                            Icons.Rounded.AddLocationAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Nueva")
                    }
                }
            }

            if (semillasState is UiState.Success) {
                OfflineSyncBanner(
                    isFromCache = semillasState.data.isFromCache,
                    hasPendingWrites = semillasState.data.hasPendingWrites
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = activeTab == SemillasTab.MAP,
                    onClick = { activeTab = SemillasTab.MAP },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    icon = { Icon(Icons.Rounded.Map, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("semillas_tab_map")
                ) {
                    Text("Mapa (${filteredRanking.size})")
                }
                SegmentedButton(
                    selected = activeTab == SemillasTab.RANKING,
                    onClick = { activeTab = SemillasTab.RANKING },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    icon = { Icon(Icons.Rounded.BarChart, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("semillas_tab_ranking")
                ) {
                    Text(if (isSemillaLeader) "Mi informe" else "Crecimiento")
                }
            }

            // Chips rápidos por municipio (centran el mapa y filtran la lista)
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
            ) {
                FilterChip(
                    selected = selectedZoneFilter == null,
                    onClick = {
                        selectedZoneFilter = null
                        focusSeq++
                        focusTarget = MapFocusTarget(
                            SemillaGeo.DEFAULT_CENTER_LAT,
                            SemillaGeo.DEFAULT_CENTER_LNG,
                            SemillaGeo.DEFAULT_CENTER_ZOOM,
                            focusSeq
                        )
                    },
                    label = { Text("Todas") }
                )
                SemillaGeo.ZONE_PRESETS.forEach { preset ->
                    FilterChip(
                        selected = selectedZoneFilter.equals(preset.name, ignoreCase = true),
                        onClick = {
                            selectedZoneFilter = preset.name
                            focusSeq++
                            focusTarget = MapFocusTarget(
                                preset.latitude,
                                preset.longitude,
                                preset.defaultZoom,
                                focusSeq
                            )
                        },
                        label = { Text(preset.name) },
                        modifier = Modifier.testTag("zone_chip_${preset.id}")
                    )
                }
                customZoneNames.forEach { customZone ->
                    FilterChip(
                        selected = selectedZoneFilter.equals(customZone, ignoreCase = true),
                        onClick = {
                            selectedZoneFilter = customZone
                            val firstInZone = rankedSemillas.firstOrNull {
                                it.semilla.zone.equals(customZone, ignoreCase = true)
                            }?.semilla
                            if (firstInZone != null) {
                                focusSeq++
                                focusTarget = MapFocusTarget(
                                    firstInZone.latitude,
                                    firstInZone.longitude,
                                    14,
                                    focusSeq
                                )
                            }
                        },
                        label = { Text(customZone) }
                    )
                }
            }
        }
        }

        Spacer(modifier = Modifier.height(6.dp))

        if (activeTab == SemillasTab.MAP) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                SemillasMapView(
                    rankedSemillas = filteredRanking,
                    selectedSemillaId = selectedSemillaId,
                    pickedCoordinates = pickedCoordinates,
                    pickModeEnabled = pickModeEnabled,
                    focusTarget = focusTarget,
                    historicalPins = if (showHistoricalPins) historicalPins else emptyList(),
                    onHistoricalPinClick = onOpenDecision,
                    logoStyle = logoStyle,
                    onMarkerClick = { id ->
                        selectedSemillaId = id
                        val hit = rankedSemillas.firstOrNull { it.semilla.id == id }
                        if (hit != null) {
                            focusSeq++
                            focusTarget = MapFocusTarget(
                                hit.semilla.latitude,
                                hit.semilla.longitude,
                                15,
                                focusSeq
                            )
                        }
                    },
                    onMapTap = { lat, lng ->
                        pickedCoordinates = lat to lng
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Barra flotante inferior sobre el mapa
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .widthIn(max = 600.dp)
                        .padding(12.dp)
                ) {
                    when (semillasState) {
                        is UiState.Loading -> {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shape = MaterialTheme.shapes.medium,
                                tonalElevation = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Sincronizando Semillas guardadas...",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        is UiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.96f),
                                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No se pudieron sincronizar las Semillas: ${semillasState.message}",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        is UiState.Success -> Unit
                    }

                    if (isAdmin || historicalPins.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            if (isAdmin) {
                                FilterChip(
                                    selected = pickModeEnabled,
                                    onClick = {
                                        pickModeEnabled = !pickModeEnabled
                                        if (!pickModeEnabled) pickedCoordinates = null
                                    },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.MyLocation,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            if (pickModeEnabled) "Modo pin activo" else "Ubicar en mapa"
                                        )
                                    },
                                    modifier = Modifier.testTag("toggle_pick_mode_chip")
                                )
                            }
                            if (historicalPins.isNotEmpty()) {
                                FilterChip(
                                    selected = showHistoricalPins,
                                    onClick = { showHistoricalPins = !showHistoricalPins },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Rounded.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text("Históricos (${historicalPins.size})") },
                                    modifier = Modifier.testTag("toggle_historical_pins_chip")
                                )
                            }
                            if (isAdmin) {
                                pickedCoordinates?.let { (lat, lng) ->
                                    Button(
                                        onClick = {
                                            editingSemilla = null
                                            showFormDialog = true
                                        },
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("create_semilla_at_pin_button")
                                    ) {
                                        Text(
                                            text = "Crear aquí (${SemillaGeo.formatCoord(lat).take(7)}, ${SemillaGeo.formatCoord(lng).take(8)})",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    selectedItem?.let { item ->
                        val canEditThisSemilla = isAdmin || item.semilla.leaderUid == currentUserId
                        val canAddDecision = isAdmin ||
                            (isSemillaLeader && item.semilla.leaderUid == currentUserId) ||
                            (role == UserRole.MEMBER && hasAdminSemillaPermission)
                        SelectedSemillaMapCard(
                            item = item,
                            canEdit = canEditThisSemilla,
                            canAddDecision = canAddDecision,
                            isAdmin = isAdmin,
                            onClose = { selectedSemillaId = null },
                            onQuickAdd = { quickDecisionSemilla = item.semilla },
                            onEdit = {
                                editingSemilla = item.semilla
                                showFormDialog = true
                            },
                            onDirections = { openExternalMaps(item.semilla) },
                            onDelete = { semillaToDelete = item.semilla }
                        )
                    } ?: run {
                        if (semillasState is UiState.Success && rankedSemillas.isEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                shape = MaterialTheme.shapes.medium,
                                tonalElevation = 4.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (isAdmin) {
                                        "Aún no hay Semillas registradas. Activa \"Ubicar en mapa\" o pulsa \"Nueva\" para colocar la primera por coordenadas."
                                    } else {
                                        "Aún no hay Semillas ubicadas en el mapa. Pronto el Administrador las agregará."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            when (semillasState) {
                is UiState.Loading -> {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        CircularProgressIndicator()
                    }
                }

                is UiState.Error -> {
                    EmptyMinistryState(
                        icon = Icons.Rounded.LocationOn,
                        title = "No se pudieron cargar las estadísticas",
                        subtitle = semillasState.message,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is UiState.Success -> {
                    val mySemillaIds = remember(growthRanking) {
                        growthRanking.map { it.semilla.id }.toSet()
                    }
                    val myOwnDecisionsInSemilla = remember(visibleDecisions, currentUserId, mySemillaIds, isSemillaLeader) {
                        if (!isSemillaLeader) emptyList()
                        else visibleDecisions.filter { decision ->
                            decision.registeredByUid == currentUserId &&
                                (decision.semillaId != null && decision.semillaId in mySemillaIds)
                        }
                    }
                    SemillasGrowthRankingList(
                        rankedItems = growthRanking,
                        isAdmin = isAdmin,
                        isSemillaLeader = isSemillaLeader,
                        hasMemberSemillaPermission = role == UserRole.MEMBER && hasAdminSemillaPermission,
                        currentUserId = currentUserId,
                        isSaving = isSaving,
                        ownDecisions = myOwnDecisionsInSemilla,
                        onOpenDecision = onOpenDecision,
                        onRecalculateStats = onRecalculateStats,
                        onQuickAdd = { quickDecisionSemilla = it },
                        onFocusOnMap = { s ->
                            selectedSemillaId = s.id
                            activeTab = SemillasTab.MAP
                            focusSeq++
                            focusTarget = MapFocusTarget(s.latitude, s.longitude, 15, focusSeq)
                        },
                        onEdit = { s ->
                            editingSemilla = s
                            showFormDialog = true
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectedSemillaMapCard(
    item: SemillaRankingItem,
    canEdit: Boolean,
    canAddDecision: Boolean,
    isAdmin: Boolean,
    onClose: () -> Unit,
    onQuickAdd: () -> Unit,
    onEdit: () -> Unit,
    onDirections: () -> Unit,
    onDelete: () -> Unit
) {
    val s = item.semilla
    val isTop = item.rank == 1 && item.total > 0

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isTop) DawnAmber else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("selected_semilla_card")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = if (isTop) DawnAmberContainer else SapphireContainer,
                            shape = CircleShape
                        ) {
                            Text(
                                text = "#${item.rank}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isTop) DawnAmber else SapphireAccent,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = s.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildString {
                            append(s.zone)
                            s.leaderName?.takeIf { it.isNotBlank() }?.let { append(" · Líder: $it") }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (s.address.isNotBlank() || s.meetingSchedule.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (s.meetingSchedule.isNotBlank()) {
                                Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(13.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(s.meetingSchedule, style = MaterialTheme.typography.labelSmall)
                            }
                            if (s.address.isNotBlank()) {
                                Text(
                                    text = s.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar tarjeta")
                }
            }

            // Métricas rápidas de la semilla
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MiniStatPill("Convertidos", item.acceptances.toString(), DawnAmberContainer, DawnAmber, Modifier.weight(1f))
                MiniStatPill("Reconcilios", item.reconciliations.toString(), OliveSageContainer, OliveSage, Modifier.weight(1f))
                MiniStatPill("Total", item.total.toString(), SapphireContainer, SapphireAccent, Modifier.weight(1f))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (canAddDecision) {
                    Button(
                        onClick = onQuickAdd,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("semilla_card_add_decision_button")
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Agregar convertido")
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Solo lectura · Otra semilla",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                OutlinedButton(
                    onClick = onDirections,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Rounded.Directions, contentDescription = "Abrir en mapa externo", modifier = Modifier.size(18.dp))
                }
                if (canEdit) {
                    OutlinedButton(
                        onClick = onEdit,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar semilla", modifier = Modifier.size(18.dp))
                    }
                }
                if (isAdmin) {
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Eliminar semilla",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SemillasGrowthRankingList(
    rankedItems: List<SemillaRankingItem>,
    isAdmin: Boolean,
    isSemillaLeader: Boolean,
    hasMemberSemillaPermission: Boolean,
    currentUserId: String,
    isSaving: Boolean,
    ownDecisions: List<Decision>,
    onOpenDecision: (String) -> Unit,
    onRecalculateStats: () -> Unit,
    onQuickAdd: (Semilla) -> Unit,
    onFocusOnMap: (Semilla) -> Unit,
    onEdit: (Semilla) -> Unit,
    modifier: Modifier = Modifier
) {
    val totalDecisionsAll = remember(rankedItems) { rankedItems.sumOf { it.total } }
    val maxTotal = remember(rankedItems) { (rankedItems.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1) }
    val topLeader = rankedItems.firstOrNull { it.total > 0 }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxWidth()
    ) {
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .widthIn(max = 820.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
        ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.TrendingUp, contentDescription = null, tint = OliveSage)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isSemillaLeader) "Informe de mi Semilla" else "Estadísticas por Semilla",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = onRecalculateStats,
                                enabled = !isSaving,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Sincronizar estadísticas"
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        MiniStatPill(
                            if (isSemillaLeader) "Asignadas" else "Semillas",
                            rankedItems.count { it.semilla.active }.toString(),
                            SapphireContainer,
                            SapphireAccent,
                            Modifier.weight(1f)
                        )
                        MiniStatPill("Total nuevos", totalDecisionsAll.toString(), OliveSageContainer, OliveSage, Modifier.weight(1f))
                        MiniStatPill(
                            if (isSemillaLeader) "Últ. 7 días" else "Mayor fruto",
                            if (isSemillaLeader) "+${rankedItems.sumOf { it.last7Days }}" else (topLeader?.semilla?.name?.take(12) ?: "—"),
                            DawnAmberContainer,
                            DawnAmber,
                            Modifier.weight(1.2f)
                        )
                    }
                }
            }
        }

        if (rankedItems.isEmpty()) {
            item {
                EmptyMinistryState(
                    icon = Icons.Rounded.Home,
                    title = if (isSemillaLeader) "Aún no tienes una Semilla asignada" else "Sin Semillas en esta zona",
                    subtitle = if (isSemillaLeader) {
                        "Pide a un Administrador o Super Administrador que te asigne como líder de una semilla para ver su informe y gestionar tus registros."
                    } else {
                        "Selecciona \"Todas\" o agrega una nueva semilla con sus coordenadas."
                    }
                )
            }
        } else {
            items(rankedItems, key = { it.semilla.id }) { item ->
                val isTop = item.rank == 1 && item.total > 0
                val canEdit = isAdmin || item.semilla.leaderUid == currentUserId
                val canAddDecision = isAdmin ||
                    (isSemillaLeader && item.semilla.leaderUid == currentUserId) ||
                    hasMemberSemillaPermission

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = if (isTop) BorderStroke(1.5.dp, DawnAmber) else null,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("semilla_ranking_card_${item.semilla.id}")
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = if (isTop) DawnAmberContainer else SapphireContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (isTop) {
                                            Icon(
                                                Icons.Rounded.EmojiEvents,
                                                contentDescription = "Mayor crecimiento",
                                                tint = DawnAmber,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        } else {
                                            Text(
                                                text = "#${item.rank}",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = SapphireAccent
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = item.semilla.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${item.semilla.zone}" +
                                            (item.semilla.leaderName?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${item.total}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isTop) DawnAmber else MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (item.total.toFloat() / maxTotal.toFloat()).coerceIn(0f, 1f) },
                            color = if (isTop) DawnAmber else OliveSage,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(MaterialTheme.shapes.small)
                        )

                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Conv: ${item.acceptances} · Reconc: ${item.reconciliations} · ${item.sharePercentage}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if ((isAdmin || isSemillaLeader) && (item.last7Days > 0 || item.last30Days > 0)) {
                                Text(
                                    text = "+${item.last7Days} (7d) · +${item.last30Days} (30d)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OliveSage,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (canAddDecision) {
                                Button(
                                    onClick = { onQuickAdd(item.semilla) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Registrar")
                                }
                            }
                            OutlinedButton(
                                onClick = { onFocusOnMap(item.semilla) },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Map, contentDescription = "Ver en mapa", modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Mapa")
                            }
                            if (canEdit) {
                                IconButton(onClick = { onEdit(item.semilla) }, modifier = Modifier.size(48.dp)) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Editar semilla")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (isSemillaLeader && rankedItems.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Mis registros agregados (${ownDecisions.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Solo puedes editar o eliminar los convertidos y reconciliaciones que tú agregaste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (ownDecisions.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Todavía no has registrado convertidos en tu semilla. Usa el botón \"Registrar\" para agregar el primero.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            } else {
                items(ownDecisions, key = { "own_${it.id}" }) { decision ->
                    val liveName = rankedItems.firstOrNull { it.semilla.id == decision.semillaId }?.semilla?.name
                    val renamed = !decision.semillaName.isNullOrBlank() &&
                        !liveName.isNullOrBlank() &&
                        decision.semillaName != liveName
                    Card(
                        onClick = { onOpenDecision(decision.id) },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("leader_own_decision_${decision.id}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = decision.fullName,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(
                                            if (decision.parsedDecisionType == DecisionType.ACCEPTANCE) "Convertido"
                                            else "Reconcilio"
                                        )
                                        append(" · ")
                                        append(decision.parsedStatus.labelEs)
                                        if (renamed) {
                                            append(" · antes: ${decision.semillaName}")
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.Rounded.ChevronRight,
                                contentDescription = "Abrir registro para editar o eliminar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun MiniStatPill(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        color = containerColor,
        shape = MaterialTheme.shapes.small,
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}
