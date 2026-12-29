package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AssigneeFilterMode
import com.example.model.DatePeriodPreset
import com.example.model.Decision
import com.example.model.DecisionFiltering
import com.example.model.DecisionFilters
import com.example.model.DecisionSortOrder
import com.example.model.DecisionType
import com.example.model.FollowUpReport
import com.example.model.FollowUpStatus
import com.example.model.MemberDecisionTab
import com.example.model.RecencyCohort
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.DecisionCompactListRow
import com.example.ui.components.DecisionListCard
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.FollowUpFilterSheet
import com.example.ui.components.FollowUpReportDialog
import com.example.ui.components.FollowUpViewMode
import com.example.ui.components.FollowUpViewModeToggle
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.RecencyGroupHeader
import com.example.ui.components.RecencyQuickFilterStrip
import com.example.ui.components.WhatsAppComposerDialog
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun FollowUpListScreen(
    role: UserRole,
    decisionsState: UiState<SyncedCollection<Decision>>,
    filters: DecisionFilters,
    teamMembers: List<UserProfile>,
    onSearchChange: (String) -> Unit,
    onSelectMemberTab: (MemberDecisionTab) -> Unit,
    onTypeFilterChange: (DecisionType?) -> Unit,
    onStatusFilterChange: (FollowUpStatus?) -> Unit,
    onVolunteerFilterChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onDecisionClick: (String) -> Unit,
    modifier: Modifier = Modifier,
    unfilteredDecisions: List<Decision> = emptyList(),
    availableEvents: List<String> = emptyList(),
    followUpReport: FollowUpReport? = null,
    onFiltersChange: ((DecisionFilters) -> Unit)? = null,
    onShowFeedback: (String) -> Unit = {},
    semillas: List<com.example.model.Semilla> = emptyList()
) {
    val cardDateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    val compactDateFormat = remember { SimpleDateFormat("dd MMM", Locale.getDefault()) }
    var decisionForWhatsApp by remember { mutableStateOf<Decision?>(null) }
    var showFilterSheet by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var viewMode by rememberSaveable { mutableStateOf(FollowUpViewMode.CARDS) }

    val filteredItems = (decisionsState as? UiState.Success)?.data?.items.orEmpty()
    val effectiveSourceDecisions = remember(unfilteredDecisions, filteredItems) {
        if (unfilteredDecisions.isNotEmpty()) unfilteredDecisions else filteredItems
    }
    val effectiveEvents = remember(availableEvents, effectiveSourceDecisions) {
        if (availableEvents.isNotEmpty()) {
            availableEvents
        } else {
            effectiveSourceDecisions
                .mapNotNull { it.eventOrService.trim().takeIf(String::isNotEmpty) }
                .distinct()
                .sorted()
        }
    }

    decisionForWhatsApp?.let { target ->
        val matchedSemilla = remember(target.semillaId, semillas) {
            target.semillaId?.let { id -> semillas.firstOrNull { it.id == id } }
        }
        WhatsAppComposerDialog(
            decision = target,
            semillaAddress = matchedSemilla?.address,
            onDismiss = { decisionForWhatsApp = null }
        )
    }

    val overdueCount = remember(effectiveSourceDecisions) {
        DecisionFiltering.countOverdueFollowUps(effectiveSourceDecisions)
    }

    if (showFilterSheet) {
        FollowUpFilterSheet(
            initialFilters = filters,
            role = role,
            teamMembers = teamMembers,
            availableEvents = effectiveEvents,
            sourceDecisions = effectiveSourceDecisions,
            onApply = { updated ->
                if (onFiltersChange != null) {
                    onFiltersChange(updated)
                } else {
                    onSearchChange(updated.searchQuery)
                    onTypeFilterChange(updated.selectedTypes.firstOrNull())
                    onStatusFilterChange(updated.selectedStatuses.firstOrNull())
                    onVolunteerFilterChange(updated.assigneeUid)
                }
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showReportDialog) {
        val activeReport = remember(followUpReport, filteredItems, filters, teamMembers) {
            followUpReport ?: DecisionFiltering.buildReport(filteredItems, filters, teamMembers)
        }
        FollowUpReportDialog(
            report = activeReport,
            filteredDecisions = filteredItems,
            onShowFeedback = onShowFeedback,
            onDismiss = { showReportDialog = false }
        )
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            if (decisionsState is UiState.Success) {
                OfflineSyncBanner(
                    isFromCache = decisionsState.data.isFromCache,
                    hasPendingWrites = decisionsState.data.hasPendingWrites
                )
            }

            if (!role.isAdminOrAbove) {
                TabRow(
                    selectedTabIndex = filters.memberTab.ordinal,
                    containerColor = MaterialTheme.colorScheme.surface
                ) {
                    MemberDecisionTab.entries.forEach { tab ->
                        Tab(
                            selected = filters.memberTab == tab,
                            onClick = { onSelectMemberTab(tab) },
                            text = {
                                Text(
                                    text = tab.labelEs,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            },
                            modifier = Modifier.testTag("member_tab_${tab.name.lowercase()}")
                        )
                    }
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                if (overdueCount > 0) {
                    Surface(
                        onClick = { onStatusFilterChange(FollowUpStatus.NEW) },
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("overdue_followup_banner")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (overdueCount == 1) {
                                    "1 persona lleva más de 48 h sin contacto. Toca para ver."
                                } else {
                                    "$overdueCount personas llevan más de 48 h sin contacto. Toca para ver."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = filters.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar por nombre, teléfono, culto o encargado...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Buscar")
                    },
                    trailingIcon = {
                        if (filters.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Limpiar búsqueda")
                            }
                        }
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("followup_search_input")
                )

                // Barra de herramientas: Filtros avanzados (fechas, edades, encargados...) y Reporte
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = { showFilterSheet = true },
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(
                            1.dp,
                            if (filters.hasAnyActiveFilter)
                                MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_filters_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Filtros",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                        if (filters.activeFilterCount > 0) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Badge(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ) {
                                Text(filters.activeFilterCount.toString())
                            }
                        }
                    }

                    FilledTonalButton(
                        onClick = { showReportDialog = true },
                        shape = MaterialTheme.shapes.small,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_report_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Assessment,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Reporte",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }

                // Acceso rápido por colores semanales: Última semana, Quincena, Último mes
                RecencyQuickFilterStrip(
                    sourceDecisions = effectiveSourceDecisions,
                    selectedPeriod = filters.datePeriod,
                    onSelectPeriod = { nextPeriod ->
                        onFiltersChange?.invoke(filters.copy(datePeriod = nextPeriod))
                    }
                )

                // Chips rápidos de acceso directo
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item {
                        FilterChip(
                            selected = filters.datePeriod != DatePeriodPreset.ALL,
                            onClick = { showFilterSheet = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (filters.datePeriod == DatePeriodPreset.ALL) "Fechas"
                                    else DecisionFiltering.formatDatePeriodLabel(filters)
                                )
                            },
                            modifier = Modifier.testTag("quick_date_filter_chip")
                        )
                    }
                    item {
                        FilterChip(
                            selected = filters.selectedAgeRanges.isNotEmpty(),
                            onClick = { showFilterSheet = true },
                            leadingIcon = {
                                Icon(
                                    Icons.Rounded.Cake,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    if (filters.selectedAgeRanges.isEmpty()) "Edades"
                                    else "Edades (${filters.selectedAgeRanges.size})"
                                )
                            },
                            modifier = Modifier.testTag("quick_age_filter_chip")
                        )
                    }
                    if (role.isAdminOrAbove) {
                        item {
                            val isUnassigned = filters.assigneeMode == AssigneeFilterMode.UNASSIGNED
                            FilterChip(
                                selected = isUnassigned,
                                onClick = {
                                    val nextMode = if (isUnassigned) AssigneeFilterMode.ALL else AssigneeFilterMode.UNASSIGNED
                                    if (onFiltersChange != null) {
                                        onFiltersChange(filters.copy(assigneeMode = nextMode, assigneeUid = null))
                                    } else {
                                        onVolunteerFilterChange(null)
                                    }
                                },
                                label = { Text("Sin encargado") },
                                modifier = Modifier.testTag("quick_unassigned_chip")
                            )
                        }
                    }
                    items(DecisionType.entries) { type ->
                        val selected = type in filters.selectedTypes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (onFiltersChange != null) {
                                    val next = filters.selectedTypes.toMutableSet().apply {
                                        if (!add(type)) remove(type)
                                    }
                                    onFiltersChange(filters.copy(selectedTypes = next))
                                } else {
                                    onTypeFilterChange(if (selected) null else type)
                                }
                            },
                            label = { Text(type.labelEs) }
                        )
                    }
                    items(FollowUpStatus.entries) { status ->
                        val selected = status in filters.selectedStatuses
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (onFiltersChange != null) {
                                    val next = filters.selectedStatuses.toMutableSet().apply {
                                        if (!add(status)) remove(status)
                                    }
                                    onFiltersChange(filters.copy(selectedStatuses = next))
                                } else {
                                    onStatusFilterChange(if (selected) null else status)
                                }
                            },
                            label = { Text(status.labelEs) }
                        )
                    }
                }

                // Resumen de conteo, selector de vista (Tarjetas / Lista) y limpiar filtros
                if (decisionsState is UiState.Success) {
                    val activeDescriptions = remember(filters, teamMembers) {
                        DecisionFiltering.describeFilters(filters, teamMembers)
                    }
                    val totalBase = effectiveSourceDecisions.size
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (filters.hasAnyActiveFilter && totalBase > 0) {
                                    "Mostrando ${filteredItems.size} de $totalBase registros"
                                } else {
                                    "${filteredItems.size} registros en lista"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("followup_results_count")
                            )
                            if (filters.hasAnyActiveFilter) {
                                TextButton(
                                    onClick = onClearFilters,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("clear_all_filters_button")
                                ) {
                                    Text("Limpiar filtros")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        FollowUpViewModeToggle(
                            viewMode = viewMode,
                            onViewModeChange = { viewMode = it }
                        )
                    }

                    if (activeDescriptions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(activeDescriptions) { summaryTag ->
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(8.dp),
                                    onClick = { showFilterSheet = true }
                                ) {
                                    Text(
                                        text = summaryTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            when (decisionsState) {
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
                        icon = Icons.Rounded.FilterListOff,
                        title = "No se pudieron cargar los registros",
                        subtitle = decisionsState.message,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                is UiState.Success -> {
                    val items = decisionsState.data.items
                    if (items.isEmpty()) {
                        EmptyMinistryState(
                            icon = Icons.Rounded.PeopleOutline,
                            title = if (filters.hasAnyActiveFilter) {
                                "No hay registros que coincidan"
                            } else if (!role.isAdminOrAbove) {
                                "Sin registros en \"${filters.memberTab.labelEs}\""
                            } else {
                                "No hay registros todavía"
                            },
                            subtitle = if (filters.hasAnyActiveFilter) {
                                "Prueba ajustando fechas, edades, encargado o limpiando los filtros."
                            } else {
                                "Las decisiones registradas aparecerán aquí en tiempo real."
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        val cohortOrder = remember(filters.sortOrder) {
                            if (filters.sortOrder == DecisionSortOrder.OLDEST_FIRST) {
                                RecencyCohort.entries.reversed()
                            } else {
                                RecencyCohort.entries
                            }
                        }
                        val groupedByCohort = remember(items, cohortOrder) {
                            val byCohort = items.groupBy {
                                DecisionFiltering.resolveRecencyCohort(it.registrationDate)
                            }
                            cohortOrder.mapNotNull { cohort ->
                                byCohort[cohort]?.takeIf { it.isNotEmpty() }?.let { cohort to it }
                            }
                        }

                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(
                                if (viewMode == FollowUpViewMode.CARDS) 10.dp else 8.dp
                            ),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag(
                                    if (viewMode == FollowUpViewMode.CARDS) "followup_cards_list"
                                    else "followup_compact_list"
                                )
                        ) {
                            if (viewMode == FollowUpViewMode.CARDS) {
                                items(items, key = { it.id }) { decision ->
                                    val cohort = DecisionFiltering.resolveRecencyCohort(decision.registrationDate)
                                    DecisionListCard(
                                        decision = decision,
                                        cohort = cohort,
                                        dateFormatted = decision.registrationDate?.let { cardDateFormat.format(it) }
                                            ?: "Recién registrado",
                                        onClick = { onDecisionClick(decision.id) },
                                        onWhatsAppClick = { decisionForWhatsApp = decision }
                                    )
                                }
                            } else if (filters.sortOrder == DecisionSortOrder.NAME_AZ) {
                                items(items, key = { it.id }) { decision ->
                                    val cohort = DecisionFiltering.resolveRecencyCohort(decision.registrationDate)
                                    DecisionCompactListRow(
                                        decision = decision,
                                        cohort = cohort,
                                        shortDateFormatted = decision.registrationDate?.let { compactDateFormat.format(it) }
                                            ?: "Hoy",
                                        showCohortBadge = true,
                                        onClick = { onDecisionClick(decision.id) },
                                        onWhatsAppClick = { decisionForWhatsApp = decision }
                                    )
                                }
                            } else {
                                groupedByCohort.forEach { (cohort, cohortItems) ->
                                    item(key = "header_${cohort.name}") {
                                        RecencyGroupHeader(
                                            cohort = cohort,
                                            count = cohortItems.size,
                                            modifier = Modifier.padding(top = 4.dp)
                                        )
                                    }
                                    items(cohortItems, key = { it.id }) { decision ->
                                        DecisionCompactListRow(
                                            decision = decision,
                                            cohort = cohort,
                                            shortDateFormatted = decision.registrationDate?.let { compactDateFormat.format(it) }
                                                ?: "Hoy",
                                            showCohortBadge = false,
                                            onClick = { onDecisionClick(decision.id) },
                                            onWhatsAppClick = { decisionForWhatsApp = decision }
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
}
