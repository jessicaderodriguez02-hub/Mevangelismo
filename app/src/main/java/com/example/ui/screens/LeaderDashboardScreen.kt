package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.PendingActions
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CsvExporter
import com.example.model.Decision
import com.example.model.MinistryMetrics
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.ui.components.MetricKpiCard
import com.example.ui.components.OfflineSyncBanner
import com.example.ui.theme.DawnAmber
import com.example.ui.theme.DawnAmberContainer
import com.example.ui.theme.OliveSage
import com.example.ui.theme.OliveSageContainer
import com.example.ui.theme.SanctuaryTeal
import com.example.ui.theme.SapphireContainer
import com.example.ui.theme.TerracottaContainer
import com.example.ui.theme.TerracottaRose
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LeaderDashboardScreen(
    metrics: MinistryMetrics,
    decisionsState: UiState<SyncedCollection<Decision>>,
    onShowFeedback: (String) -> Unit,
    modifier: Modifier = Modifier,
    semillaRanking: List<com.example.model.SemillaRankingItem> = emptyList()
) {
    val context = LocalContext.current
    val allDecisions = (decisionsState as? UiState.Success)?.data?.items.orEmpty()

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                val csv = CsvExporter.buildCsv(allDecisions)
                context.contentResolver.openOutputStream(uri)?.use { stream ->
                    stream.write(csv.toByteArray(Charsets.UTF_8))
                }
            }.onSuccess {
                onShowFeedback("Reporte CSV exportado (${allDecisions.size} registros)")
            }.onFailure { err ->
                onShowFeedback("No se pudo guardar el CSV: ${err.localizedMessage}")
            }
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            if (decisionsState is UiState.Success) {
                OfflineSyncBanner(
                    isFromCache = decisionsState.data.isFromCache,
                    hasPendingWrites = decisionsState.data.hasPendingWrites
                )
            }

            Text(
                text = "Panel de liderazgo",
                style = MaterialTheme.typography.headlineMedium
            )
            Text(
                text = "Métricas en tiempo real del Ministerio de Evangelismo y exportación de reportes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Contadores clave solicitados (Aceptaciones, Reconciliaciones, Pendientes, Conectados)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricKpiCard(
                    title = "Aceptaciones",
                    value = metrics.totalAcceptances.toString(),
                    icon = Icons.Rounded.Favorite,
                    accentColor = DawnAmber,
                    containerColor = DawnAmberContainer,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Reconciliaciones",
                    value = metrics.totalReconciliations.toString(),
                    icon = Icons.Rounded.Handshake,
                    accentColor = OliveSage,
                    containerColor = OliveSageContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                MetricKpiCard(
                    title = "Pendientes de contacto",
                    value = metrics.pendingContact.toString(),
                    icon = Icons.Rounded.HourglassTop,
                    accentColor = TerracottaRose,
                    containerColor = TerracottaContainer,
                    modifier = Modifier.weight(1f)
                )
                MetricKpiCard(
                    title = "Semilla",
                    value = metrics.connectedCount.toString(),
                    icon = Icons.Rounded.Groups,
                    accentColor = SanctuaryTeal,
                    containerColor = SapphireContainer,
                    modifier = Modifier.weight(1f)
                )
            }

            // Embudo de seguimiento
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(18.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Embudo de seguimiento (${metrics.totalDecisions} total)",
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (metrics.unassignedCount > 0) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Rounded.PendingActions,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "${metrics.unassignedCount} sin asignar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    val total = metrics.totalDecisions.coerceAtLeast(1).toFloat()
                    FunnelProgressRow(
                        label = "Pendiente de llamada",
                        count = metrics.pendingContact,
                        fraction = metrics.pendingContact / total,
                        color = TerracottaRose
                    )
                    FunnelProgressRow(
                        label = "Contactados / Visitados",
                        count = metrics.inProgressCount,
                        fraction = metrics.inProgressCount / total,
                        color = DawnAmber
                    )
                    FunnelProgressRow(
                        label = "Semilla",
                        count = metrics.connectedCount,
                        fraction = metrics.connectedCount / total,
                        color = OliveSage
                    )
                    FunnelProgressRow(
                        label = "Sin respuesta",
                        count = metrics.noResponseCount,
                        fraction = metrics.noResponseCount / total,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Desglose por evento/culto y voluntario
            if (metrics.byEvent.isNotEmpty() || metrics.byVolunteer.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        if (metrics.byEvent.isNotEmpty()) {
                            Text(
                                text = "Por culto o actividad",
                                style = MaterialTheme.typography.titleMedium
                            )
                            metrics.byEvent.take(5).forEach { (event, count) ->
                                BreakdownRow(label = event, count = count)
                            }
                        }

                        if (metrics.byVolunteer.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Registros por voluntario",
                                style = MaterialTheme.typography.titleMedium
                            )
                            metrics.byVolunteer.take(5).forEach { (vol, count) ->
                                BreakdownRow(label = vol, count = count)
                            }
                        }
                    }
                }
            }

            if (semillaRanking.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(18.dp)
                    ) {
                        Text(
                            text = "Semillas con mayor crecimiento",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val maxTotal = (semillaRanking.maxOfOrNull { it.total } ?: 0).coerceAtLeast(1).toFloat()
                        semillaRanking.take(5).forEach { item ->
                            FunnelProgressRow(
                                label = "#${item.rank} ${item.semilla.name} (${item.semilla.zone})",
                                count = item.total,
                                fraction = item.total / maxTotal,
                                color = if (item.rank == 1 && item.total > 0) DawnAmber else OliveSage
                            )
                        }
                    }
                }
            }

            // Exportación de reportes (SAF sin permisos de almacenamiento + ShareSheet)
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.getDefault()).format(Date())
                        csvExportLauncher.launch("decisiones_evangelismo_$stamp.csv")
                    },
                    enabled = allDecisions.isNotEmpty(),
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("export_csv_button")
                ) {
                    Icon(
                        Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Exportar CSV")
                }

                OutlinedButton(
                    onClick = {
                        val summary = CsvExporter.buildWeeklySummaryText(metrics)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "Resumen Ministerio de Evangelismo")
                            putExtra(Intent.EXTRA_TEXT, summary)
                        }
                        context.startActivity(
                            Intent.createChooser(shareIntent, "Compartir resumen semanal")
                        )
                    },
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("share_summary_button")
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Resumen")
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun FunnelProgressRow(
    label: String,
    count: Int,
    fraction: Float,
    color: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
        )
    }
}

@Composable
private fun BreakdownRow(label: String, count: Int) {
    Row(
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$count",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
