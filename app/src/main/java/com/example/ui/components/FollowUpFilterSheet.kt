package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AssignmentInd
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Church
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DateRange
import androidx.compose.material.icons.rounded.FilterAlt
import androidx.compose.material.icons.rounded.HowToReg
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AGE_RANGE_UNSPECIFIED
import com.example.model.AssigneeFilterMode
import com.example.model.DatePeriodPreset
import com.example.model.Decision
import com.example.model.DecisionFiltering
import com.example.model.DecisionFilters
import com.example.model.DecisionSortOrder
import com.example.model.DecisionType
import com.example.model.FollowUpStatus
import com.example.model.NotesFilterMode
import com.example.model.STANDARD_AGE_RANGES
import com.example.model.UserProfile
import com.example.model.UserRole

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FollowUpFilterSheet(
    initialFilters: DecisionFilters,
    role: UserRole,
    teamMembers: List<UserProfile>,
    availableEvents: List<String>,
    sourceDecisions: List<Decision>,
    onApply: (DecisionFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var draft by remember(initialFilters) { mutableStateOf(initialFilters) }
    var showDateRangePicker by remember { mutableStateOf(false) }
    var showAssigneeMenu by remember { mutableStateOf(false) }
    var showRegisteredByMenu by remember { mutableStateOf(false) }
    var showEventMenu by remember { mutableStateOf(false) }

    val previewCount = remember(draft, sourceDecisions) {
        if (sourceDecisions.isEmpty()) null
        else DecisionFiltering.filterAndSort(sourceDecisions, draft).size
    }

    if (showDateRangePicker) {
        val dateRangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = draft.customStartDateMillis,
            initialSelectedEndDateMillis = draft.customEndDateMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        val start = dateRangeState.selectedStartDateMillis
                        val end = dateRangeState.selectedEndDateMillis ?: start
                        if (start != null) {
                            draft = draft.copy(
                                datePeriod = DatePeriodPreset.CUSTOM,
                                customStartDateMillis = start,
                                customEndDateMillis = end
                            )
                        }
                        showDateRangePicker = false
                    },
                    enabled = dateRangeState.selectedStartDateMillis != null,
                    modifier = Modifier.testTag("confirm_date_range_button")
                ) {
                    Text("Aplicar rango")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DateRangePicker(
                state = dateRangeState,
                title = {
                    Text(
                        text = "Selecciona periodo de fechas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp)
                    )
                },
                showModeToggle = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("followup_filter_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(8.dp).size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Filtros de seguimiento",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Combina fechas, edades, encargados y más",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Cerrar filtros")
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier
                    .weight(1f, fill = false)
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 14.dp)
            ) {
                // 1. Periodo de fechas
                FilterSectionHeader(
                    icon = Icons.Rounded.CalendarMonth,
                    title = "Periodo de fechas"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DatePeriodPreset.entries.forEach { preset ->
                        val isCustom = preset == DatePeriodPreset.CUSTOM
                        val selected = draft.datePeriod == preset
                        val chipLabel = if (isCustom && selected && draft.customStartDateMillis != null) {
                            DecisionFiltering.formatDatePeriodLabel(draft)
                        } else {
                            preset.labelEs
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (isCustom) {
                                    showDateRangePicker = true
                                } else {
                                    draft = draft.copy(datePeriod = preset)
                                }
                            },
                            leadingIcon = if (isCustom) {
                                {
                                    Icon(
                                        Icons.Rounded.DateRange,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null,
                            label = { Text(chipLabel) },
                            modifier = Modifier.testTag("filter_date_${preset.name.lowercase()}")
                        )
                    }
                }
                if (draft.datePeriod == DatePeriodPreset.CUSTOM) {
                    OutlinedButton(
                        onClick = { showDateRangePicker = true },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.testTag("edit_custom_date_range_button")
                    ) {
                        Icon(Icons.Rounded.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Cambiar rango: ${DecisionFiltering.formatDatePeriodLabel(draft)}")
                    }
                }

                // 2. Rango de edades
                FilterSectionHeader(
                    icon = Icons.Rounded.PersonSearch,
                    title = "Rango de edades"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    (STANDARD_AGE_RANGES + AGE_RANGE_UNSPECIFIED).forEach { range ->
                        val selected = range in draft.selectedAgeRanges
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = draft.selectedAgeRanges.toMutableSet().apply {
                                    if (!add(range)) remove(range)
                                }
                                draft = draft.copy(selectedAgeRanges = next)
                            },
                            label = { Text(range) },
                            modifier = Modifier.testTag("filter_age_$range")
                        )
                    }
                }

                // 3. Encargado del seguimiento
                FilterSectionHeader(
                    icon = Icons.Rounded.AssignmentInd,
                    title = "Encargado de seguimiento"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        AssigneeFilterMode.ALL,
                        AssigneeFilterMode.UNASSIGNED,
                        AssigneeFilterMode.ASSIGNED_ONLY
                    ).forEach { mode ->
                        FilterChip(
                            selected = draft.assigneeMode == mode,
                            onClick = {
                                draft = draft.copy(
                                    assigneeMode = mode,
                                    assigneeUid = null
                                )
                            },
                            label = { Text(mode.labelEs) },
                            modifier = Modifier.testTag("filter_assignee_${mode.name.lowercase()}")
                        )
                    }
                }
                if (role.isAdminOrAbove && teamMembers.isNotEmpty()) {
                    val selectedAssigneeName = teamMembers.firstOrNull { it.id == draft.assigneeUid }?.name
                    Box {
                        OutlinedButton(
                            onClick = { showAssigneeMenu = true },
                            shape = MaterialTheme.shapes.small,
                            border = BorderStroke(
                                1.dp,
                                if (draft.assigneeMode == AssigneeFilterMode.SPECIFIC)
                                    MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("filter_specific_assignee_button")
                        ) {
                            Icon(
                                Icons.Rounded.AssignmentInd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (draft.assigneeMode == AssigneeFilterMode.SPECIFIC && selectedAssigneeName != null) {
                                    "Encargado: $selectedAssigneeName"
                                } else {
                                    "Elegir encargado específico..."
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DropdownMenu(
                            expanded = showAssigneeMenu,
                            onDismissRequest = { showAssigneeMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Cualquier encargado") },
                                onClick = {
                                    draft = draft.copy(
                                        assigneeMode = AssigneeFilterMode.ALL,
                                        assigneeUid = null
                                    )
                                    showAssigneeMenu = false
                                }
                            )
                            teamMembers.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text("${member.name} (${member.parsedRole.labelEs})") },
                                    onClick = {
                                        draft = draft.copy(
                                            assigneeMode = AssigneeFilterMode.SPECIFIC,
                                            assigneeUid = member.id
                                        )
                                        showAssigneeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 4. Tipo de decisión y Estado de seguimiento
                FilterSectionHeader(
                    icon = Icons.Rounded.FilterAlt,
                    title = "Tipo de decisión y estado"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DecisionType.entries.forEach { type ->
                        val selected = type in draft.selectedTypes
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = draft.selectedTypes.toMutableSet().apply {
                                    if (!add(type)) remove(type)
                                }
                                draft = draft.copy(selectedTypes = next)
                            },
                            label = { Text(type.labelEs) },
                            modifier = Modifier.testTag("filter_type_${type.name.lowercase()}")
                        )
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FollowUpStatus.entries.forEach { status ->
                        val selected = status in draft.selectedStatuses
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val next = draft.selectedStatuses.toMutableSet().apply {
                                    if (!add(status)) remove(status)
                                }
                                draft = draft.copy(selectedStatuses = next)
                            },
                            label = { Text(status.labelEs) },
                            modifier = Modifier.testTag("filter_status_${status.name.lowercase()}")
                        )
                    }
                }

                // 5. Culto o actividad y quién registró
                if (availableEvents.isNotEmpty()) {
                    FilterSectionHeader(
                        icon = Icons.Rounded.Church,
                        title = "Culto o actividad"
                    )
                    Box {
                        OutlinedButton(
                            onClick = { showEventMenu = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("filter_event_button")
                        ) {
                            Icon(Icons.Rounded.Church, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = draft.selectedEvent ?: "Todos los cultos y actividades",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DropdownMenu(
                            expanded = showEventMenu,
                            onDismissRequest = { showEventMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Todos los cultos y actividades") },
                                onClick = {
                                    draft = draft.copy(selectedEvent = null)
                                    showEventMenu = false
                                }
                            )
                            availableEvents.forEach { eventName ->
                                DropdownMenuItem(
                                    text = { Text(eventName) },
                                    onClick = {
                                        draft = draft.copy(selectedEvent = eventName)
                                        showEventMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (role.isAdminOrAbove && teamMembers.isNotEmpty()) {
                    FilterSectionHeader(
                        icon = Icons.Rounded.HowToReg,
                        title = "Registrado por (voluntario)"
                    )
                    val regName = teamMembers.firstOrNull { it.id == draft.registeredByUid }?.name
                    Box {
                        OutlinedButton(
                            onClick = { showRegisteredByMenu = true },
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("filter_registered_by_button")
                        ) {
                            Icon(Icons.Rounded.HowToReg, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = regName?.let { "Registrado por: $it" } ?: "Cualquier integrante",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        DropdownMenu(
                            expanded = showRegisteredByMenu,
                            onDismissRequest = { showRegisteredByMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Cualquier integrante") },
                                onClick = {
                                    draft = draft.copy(registeredByUid = null)
                                    showRegisteredByMenu = false
                                }
                            )
                            teamMembers.forEach { member ->
                                DropdownMenuItem(
                                    text = { Text(member.name) },
                                    onClick = {
                                        draft = draft.copy(registeredByUid = member.id)
                                        showRegisteredByMenu = false
                                    }
                                )
                            }
                        }
                    }
                }

                // 6. Otros criterios de seguimiento y orden
                FilterSectionHeader(
                    icon = Icons.Rounded.Tune,
                    title = "Otros aspectos de seguimiento"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = draft.onlyWithPrayerRequest,
                        onClick = {
                            draft = draft.copy(onlyWithPrayerRequest = !draft.onlyWithPrayerRequest)
                        },
                        label = { Text("Con petición de oración") },
                        modifier = Modifier.testTag("filter_prayer_chip")
                    )
                    FilterChip(
                        selected = draft.onlyWithEmail,
                        onClick = {
                            draft = draft.copy(onlyWithEmail = !draft.onlyWithEmail)
                        },
                        label = { Text("Con correo") },
                        modifier = Modifier.testTag("filter_email_chip")
                    )
                    NotesFilterMode.entries.filter { it != NotesFilterMode.ALL }.forEach { mode ->
                        val selected = draft.notesFilter == mode
                        FilterChip(
                            selected = selected,
                            onClick = {
                                draft = draft.copy(
                                    notesFilter = if (selected) NotesFilterMode.ALL else mode
                                )
                            },
                            label = { Text(mode.labelEs) },
                            modifier = Modifier.testTag("filter_notes_${mode.name.lowercase()}")
                        )
                    }
                }

                FilterSectionHeader(
                    icon = Icons.Rounded.Sort,
                    title = "Ordenar resultados"
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DecisionSortOrder.entries.forEach { order ->
                        FilterChip(
                            selected = draft.sortOrder == order,
                            onClick = { draft = draft.copy(sortOrder = order) },
                            label = { Text(order.labelEs) },
                            modifier = Modifier.testTag("filter_sort_${order.name.lowercase()}")
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = {
                        draft = DecisionFilters(memberTab = draft.memberTab)
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("filter_reset_all_button")
                ) {
                    Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Limpiar")
                }

                Button(
                    onClick = { onApply(draft) },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(48.dp)
                        .testTag("filter_apply_button")
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (previewCount != null) "Ver $previewCount resultados" else "Aplicar filtros",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSectionHeader(
    icon: ImageVector,
    title: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
