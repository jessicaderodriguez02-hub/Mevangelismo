package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.DatePeriodPreset
import com.example.model.Decision
import com.example.model.DecisionFiltering
import com.example.model.RecencyCohort
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.DawnAmberContent
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.ui.theme.OliveSageContent
import com.example.ui.theme.SapphireAccent
import com.example.ui.theme.SapphireContainer
import com.example.ui.theme.SapphireContent
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaContent
import com.example.ui.theme.TerracottaRose

enum class FollowUpViewMode(val labelEs: String) {
    CARDS("Tarjetas"),
    LIST("Lista")
}

data class RecencyVisualStyle(
    val accentColor: Color,
    val containerColor: Color,
    val contentColor: Color
)

fun RecencyCohort.visualStyle(): RecencyVisualStyle = when (this) {
    RecencyCohort.LAST_WEEK -> RecencyVisualStyle(
        accentColor = OliveSage,
        containerColor = OliveSageContainer,
        contentColor = OliveSageContent
    )
    RecencyCohort.LAST_FORTNIGHT -> RecencyVisualStyle(
        accentColor = DawnAmber,
        containerColor = DawnAmberContainer,
        contentColor = DawnAmberContent
    )
    RecencyCohort.LAST_MONTH -> RecencyVisualStyle(
        accentColor = SapphireAccent,
        containerColor = SapphireContainer,
        contentColor = SapphireContent
    )
    RecencyCohort.OLDER -> RecencyVisualStyle(
        accentColor = TerracottaRose,
        containerColor = TerracottaContainer,
        contentColor = TerracottaContent
    )
}

@Composable
fun FollowUpViewModeToggle(
    viewMode: FollowUpViewMode,
    onViewModeChange: (FollowUpViewMode) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.padding(2.dp)
        ) {
            FollowUpViewMode.entries.forEach { mode ->
                val selected = viewMode == mode
                val icon = if (mode == FollowUpViewMode.CARDS) {
                    Icons.Rounded.ViewAgenda
                } else {
                    Icons.AutoMirrored.Rounded.FormatListBulleted
                }
                val tag = if (mode == FollowUpViewMode.CARDS) "view_mode_cards" else "view_mode_list"

                Surface(
                    onClick = { onViewModeChange(mode) },
                    selected = selected,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    contentColor = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 48.dp)
                        .testTag(tag)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = "Vista ${mode.labelEs}",
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mode.labelEs,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecencyQuickFilterStrip(
    sourceDecisions: List<Decision>,
    selectedPeriod: DatePeriodPreset,
    onSelectPeriod: (DatePeriodPreset) -> Unit,
    modifier: Modifier = Modifier
) {
    val weekCount = sourceDecisions.count {
        DecisionFiltering.resolveRecencyCohort(it.registrationDate) == RecencyCohort.LAST_WEEK
    }
    val fortnightCount = sourceDecisions.count {
        val c = DecisionFiltering.resolveRecencyCohort(it.registrationDate)
        c == RecencyCohort.LAST_WEEK || c == RecencyCohort.LAST_FORTNIGHT
    }
    val monthCount = sourceDecisions.count {
        val c = DecisionFiltering.resolveRecencyCohort(it.registrationDate)
        c != RecencyCohort.OLDER
    }
    val olderCount = sourceDecisions.count {
        DecisionFiltering.resolveRecencyCohort(it.registrationDate) == RecencyCohort.OLDER
    }

    val quickPeriods = listOf(
        Triple(DatePeriodPreset.LAST_7_DAYS, RecencyCohort.LAST_WEEK, weekCount),
        Triple(DatePeriodPreset.LAST_15_DAYS, RecencyCohort.LAST_FORTNIGHT, fortnightCount),
        Triple(DatePeriodPreset.LAST_30_DAYS, RecencyCohort.LAST_MONTH, monthCount)
    )

    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        contentPadding = PaddingValues(vertical = 2.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        items(quickPeriods.size) { index ->
            val (preset, cohort, count) = quickPeriods[index]
            val style = cohort.visualStyle()
            val selected = selectedPeriod == preset
            val tag = when (preset) {
                DatePeriodPreset.LAST_7_DAYS -> "recency_filter_last_week"
                DatePeriodPreset.LAST_15_DAYS -> "recency_filter_last_fortnight"
                else -> "recency_filter_last_month"
            }

            FilterChip(
                selected = selected,
                onClick = {
                    onSelectPeriod(if (selected) DatePeriodPreset.ALL else preset)
                },
                leadingIcon = {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .background(style.accentColor, CircleShape)
                    )
                },
                label = {
                    Text(
                        text = "${cohort.shortLabelEs} ($count)",
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = style.containerColor,
                    selectedLabelColor = style.contentColor,
                    selectedLeadingIconColor = style.accentColor
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selected,
                    borderColor = style.accentColor.copy(alpha = 0.45f),
                    selectedBorderColor = style.accentColor
                ),
                modifier = Modifier.testTag(tag)
            )
        }

        if (olderCount > 0) {
            item {
                val olderStyle = RecencyCohort.OLDER.visualStyle()
                Surface(
                    color = olderStyle.containerColor.copy(alpha = 0.65f),
                    contentColor = olderStyle.contentColor,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, olderStyle.accentColor.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("recency_legend_older")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .background(olderStyle.accentColor, CircleShape)
                        )
                        Text(
                            text = "${RecencyCohort.OLDER.shortLabelEs} ($olderCount)",
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RecencyCohortBadge(
    cohort: RecencyCohort,
    modifier: Modifier = Modifier
) {
    val style = cohort.visualStyle()
    Surface(
        color = style.containerColor,
        contentColor = style.contentColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(0.75.dp, style.accentColor.copy(alpha = 0.55f)),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .background(style.accentColor, CircleShape)
            )
            Text(
                text = cohort.shortLabelEs,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun RecencyGroupHeader(
    cohort: RecencyCohort,
    count: Int,
    modifier: Modifier = Modifier
) {
    val style = cohort.visualStyle()
    Surface(
        color = style.containerColor.copy(alpha = 0.85f),
        contentColor = style.contentColor,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, style.accentColor.copy(alpha = 0.5f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("recency_group_header_${cohort.name.lowercase()}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(style.accentColor, CircleShape)
                )
                Text(
                    text = cohort.labelEs,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                color = style.accentColor.copy(alpha = 0.22f),
                shape = RoundedCornerShape(50)
            ) {
                Text(
                    text = if (count == 1) "1 persona" else "$count personas",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = style.contentColor,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DecisionListCard(
    decision: Decision,
    cohort: RecencyCohort,
    dateFormatted: String,
    onClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    val recencyStyle = cohort.visualStyle()
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("decision_card_${decision.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = recencyStyle.accentColor,
                        size = Size(width = 4.dp.toPx(), height = size.height)
                    )
                }
        ) {
            Column(modifier = Modifier.padding(start = 18.dp, top = 16.dp, end = 16.dp, bottom = 16.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    DecisionTypeBadge(type = decision.parsedDecisionType)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RecencyCohortBadge(cohort = cohort)
                        FollowUpStatusBadge(status = decision.parsedStatus)
                    }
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

                        if (!decision.ageRange.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Cake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = decision.ageRange,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary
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
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = dateFormatted,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun DecisionCompactListRow(
    decision: Decision,
    cohort: RecencyCohort,
    shortDateFormatted: String,
    showCohortBadge: Boolean,
    onClick: () -> Unit,
    onWhatsAppClick: () -> Unit
) {
    val recencyStyle = cohort.visualStyle()
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, recencyStyle.accentColor.copy(alpha = 0.30f)),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .testTag("decision_list_row_${decision.id}")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(
                        color = recencyStyle.accentColor,
                        size = Size(width = 4.dp.toPx(), height = size.height)
                    )
                }
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = decision.fullName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        FollowUpStatusBadge(status = decision.parsedStatus)
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (showCohortBadge) {
                            RecencyCohortBadge(cohort = cohort)
                        }
                        Text(
                            text = "$shortDateFormatted · ${decision.parsedDecisionType.labelEs} · ${decision.eventOrService}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = if (decision.assignedToName.isNullOrBlank()) {
                            "Sin encargado · ${decision.phone}"
                        } else {
                            "${decision.assignedToName} · ${decision.phone}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (decision.assignedToName.isNullOrBlank()) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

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
                        contentDescription = "Enviar WhatsApp a ${decision.fullName}",
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
