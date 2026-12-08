package com.example.ui.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.FilterListOff
import androidx.compose.material.icons.rounded.PeopleOutline
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Decision
import com.example.model.DecisionType
import com.example.model.FollowUpStatus
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.ui.components.DecisionTypeBadge
import com.example.ui.components.EmptyMinistryState
import com.example.ui.components.FollowUpStatusBadge
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.components.WhatsAppComposerDialog
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.viewmodel.DecisionFilters
import com.example.viewmodel.MemberDecisionTab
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
    modifier: Modifier = Modifier
) {
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()) }
    var decisionForWhatsApp by remember { mutableStateOf<Decision?>(null) }

    decisionForWhatsApp?.let { target ->
        WhatsAppComposerDialog(
            decision = target,
            onDismiss = { decisionForWhatsApp = null }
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
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                OutlinedTextField(
                    value = filters.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Buscar por nombre, teléfono o culto...") },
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

                if (role.isAdminOrAbove) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LeaderFilterBar(
                        filters = filters,
                        teamMembers = teamMembers,
                        onTypeFilterChange = onTypeFilterChange,
                        onStatusFilterChange = onStatusFilterChange,
                        onVolunteerFilterChange = onVolunteerFilterChange,
                        onClearFilters = onClearFilters
                    )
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
                            title = if (!role.isAdminOrAbove) {
                                "Sin registros en \"${filters.memberTab.labelEs}\""
                            } else {
                                "No hay registros que coincidan"
                            },
                            subtitle = if (filters.searchQuery.isNotBlank() || filters.decisionType != null || filters.followUpStatus != null) {
                                "Prueba ajustando o limpiando los filtros de búsqueda."
                            } else {
                                "Las decisiones registradas aparecerán aquí en tiempo real."
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 16.dp,
                                end = 16.dp,
                                top = 4.dp,
                                bottom = 24.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(items, key = { it.id }) { decision ->
                                DecisionListCard(
                                    decision = decision,
                                    dateFormatted = decision.registrationDate?.let { dateFormat.format(it) } ?: "Recién registrado",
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

@Composable
private fun LeaderFilterBar(
    filters: DecisionFilters,
    teamMembers: List<UserProfile>,
    onTypeFilterChange: (DecisionType?) -> Unit,
    onStatusFilterChange: (FollowUpStatus?) -> Unit,
    onVolunteerFilterChange: (String?) -> Unit,
    onClearFilters: () -> Unit
) {
    var showVolunteerMenu by remember { mutableStateOf(false) }
    val selectedVolunteerName = teamMembers.firstOrNull { it.id == filters.volunteerUid }?.name

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filters.decisionType == DecisionType.ACCEPTANCE,
                    onClick = {
                        onTypeFilterChange(
                            if (filters.decisionType == DecisionType.ACCEPTANCE) null
                            else DecisionType.ACCEPTANCE
                        )
                    },
                    label = { Text("Aceptación") }
                )
            }
            item {
                FilterChip(
                    selected = filters.decisionType == DecisionType.RECONCILIATION,
                    onClick = {
                        onTypeFilterChange(
                            if (filters.decisionType == DecisionType.RECONCILIATION) null
                            else DecisionType.RECONCILIATION
                        )
                    },
                    label = { Text("Reconciliación") }
                )
            }
            items(FollowUpStatus.entries) { status ->
                FilterChip(
                    selected = filters.followUpStatus == status,
                    onClick = {
                        onStatusFilterChange(
                            if (filters.followUpStatus == status) null else status
                        )
                    },
                    label = { Text(status.labelEs) }
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box {
                OutlinedButton(
                    onClick = { showVolunteerMenu = true },
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(
                        Icons.Rounded.AssignmentInd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = selectedVolunteerName?.let { "Voluntario: $it" } ?: "Todos los voluntarios",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                DropdownMenu(
                    expanded = showVolunteerMenu,
                    onDismissRequest = { showVolunteerMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Todos los voluntarios") },
                        onClick = {
                            onVolunteerFilterChange(null)
                            showVolunteerMenu = false
                        }
                    )
                    teamMembers.forEach { member ->
                        DropdownMenuItem(
                            text = { Text(member.name) },
                            onClick = {
                                onVolunteerFilterChange(member.id)
                                showVolunteerMenu = false
                            }
                        )
                    }
                }
            }

            if (filters.decisionType != null || filters.followUpStatus != null || filters.volunteerUid != null || filters.searchQuery.isNotBlank()) {
                TextButton(onClick = onClearFilters) {
                    Text("Limpiar filtros")
                }
            }
        }
    }
}

@Composable
private fun DecisionListCard(
    decision: Decision,
    dateFormatted: String,
    onClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("decision_card_${decision.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                DecisionTypeBadge(type = decision.parsedDecisionType)
                FollowUpStatusBadge(status = decision.parsedStatus)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = decision.fullName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Phone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = decision.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = decision.eventOrService,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                FilledTonalIconButton(
                    onClick = onWhatsAppClick,
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = OliveSageContainer,
                        contentColor = OliveSage
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("list_whatsapp_button_${decision.id}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = "Enviar WhatsApp a ${decision.fullName}"
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (decision.assignedToName.isNullOrBlank()) {
                        "Sin encargado asignado"
                    } else {
                        "Encargado: ${decision.assignedToName}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (decision.assignedToName.isNullOrBlank()) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
                Text(
                    text = dateFormatted,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
