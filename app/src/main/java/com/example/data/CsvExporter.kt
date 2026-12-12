package com.example.data

import com.example.model.Decision
import com.example.model.MinistryMetrics
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Utilidad para exportar reportes en CSV (UTF-8 con BOM para Excel)
 * y generar resúmenes semanales compartibles para el liderazgo.
 */
object CsvExporter {
    private val dateFormatter = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())

    fun buildCsv(decisions: List<Decision>): String {
        val sb = StringBuilder()
        // BOM UTF-8 para tildes y eñes correctas al abrir en Excel
        sb.append('\uFEFF')
        sb.appendLine(
            "ID,Nombre,Telefono,Correo,Direccion,RangoEdad,TipoDecision,EventoOServicio,EstadoSeguimiento,RegistradoPor,AsignadoA,FechaHoraRegistro,PeticionOracion,CantidadNotas"
        )
        decisions.forEach { d ->
            val dateStr = d.registrationDate?.let { dateFormatter.format(it) } ?: ""
            sb.appendLine(
                listOf(
                    d.id,
                    d.fullName,
                    d.phone,
                    d.email.orEmpty(),
                    d.address.orEmpty(),
                    d.ageRange.orEmpty(),
                    d.parsedDecisionType.labelEs,
                    d.eventOrService,
                    d.parsedStatus.labelEs,
                    d.registeredByName,
                    d.assignedToName ?: "Sin asignar",
                    dateStr,
                    d.prayerRequest.orEmpty(),
                    d.followUpNotes.size.toString()
                ).joinToString(",") { escapeCsv(it) }
            )
        }
        return sb.toString()
    }

    fun buildWeeklySummaryText(metrics: MinistryMetrics): String {
        val sb = StringBuilder()
        sb.appendLine("Resumen del Ministerio de Evangelismo")
        sb.appendLine("------------------------------------")
        sb.appendLine("Total de decisiones: ${metrics.totalDecisions}")
        sb.appendLine("• Aceptaciones: ${metrics.totalAcceptances}")
        sb.appendLine("• Reconciliaciones: ${metrics.totalReconciliations}")
        sb.appendLine("")
        sb.appendLine("Estado de seguimiento:")
        sb.appendLine("• Pendientes de llamada: ${metrics.pendingContact}")
        sb.appendLine("• Contactados / Visitados: ${metrics.inProgressCount}")
        sb.appendLine("• Semilla: ${metrics.connectedCount}")
        sb.appendLine("• Sin respuesta: ${metrics.noResponseCount}")
        sb.appendLine("• Sin encargado asignado: ${metrics.unassignedCount}")
        if (metrics.byEvent.isNotEmpty()) {
            sb.appendLine("")
            sb.appendLine("Por evento o servicio:")
            metrics.byEvent.take(5).forEach { (event, count) ->
                sb.appendLine("• $event: $count")
            }
        }
        sb.appendLine("")
        sb.appendLine("Generado el ${dateFormatter.format(Date())}")
        return sb.toString()
    }

    fun buildFilteredReportText(report: com.example.model.FollowUpReport): String {
        val sb = StringBuilder()
        sb.appendLine("Reporte de Seguimiento - Red Evangelismo")
        sb.appendLine("========================================")
        if (report.appliedFiltersSummary.isEmpty()) {
            sb.appendLine("Filtros: Todos los registros")
        } else {
            sb.appendLine("Filtros aplicados:")
            report.appliedFiltersSummary.forEach { sb.appendLine("• $it") }
        }
        sb.appendLine("")
        sb.appendLine("Resumen general (${report.totalCount} personas):")
        sb.appendLine("• Aceptaciones: ${report.acceptancesCount}")
        sb.appendLine("• Reconciliaciones: ${report.reconciliationsCount}")
        sb.appendLine("• Sin encargado asignado: ${report.unassignedCount}")
        sb.appendLine("• Con petición de oración: ${report.withPrayerRequestCount}")
        sb.appendLine("• Sin notas de seguimiento: ${report.withoutNotesCount}")

        fun appendSection(title: String, items: List<com.example.model.ReportBreakdownItem>) {
            if (items.isNotEmpty()) {
                sb.appendLine("")
                sb.appendLine("$title:")
                items.take(8).forEach { item ->
                    sb.appendLine("• ${item.label}: ${item.count} (${item.percentage}%)")
                }
            }
        }

        appendSection("Por estado de seguimiento", report.byStatus)
        appendSection("Por rango de edad", report.byAgeRange)
        appendSection("Por encargado", report.byAssignee)
        appendSection("Por culto o actividad", report.byEvent)

        sb.appendLine("")
        sb.appendLine("Generado el ${dateFormatter.format(Date(report.generatedAtMillis))}")
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val clean = value.replace("\r\n", " ").replace("\n", " ")
        return if (clean.contains(",") || clean.contains("\"") || clean.contains(";")) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }
}
