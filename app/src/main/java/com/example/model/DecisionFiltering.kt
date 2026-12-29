package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

val STANDARD_AGE_RANGES = listOf(
    "Niño/a",
    "Joven (13-25)",
    "Adulto joven (26-40)",
    "Adulto (41-60)",
    "Mayor (60+)"
)

const val AGE_RANGE_UNSPECIFIED = "Sin especificar"

const val EVENT_SEMILLA_HOGAR = "Semilla / Hogar"

val STANDARD_EVENT_ACTIVITIES = listOf(
    "Culto Domingo",
    "Culto Martes",
    "Viernes Oración",
    EVENT_SEMILLA_HOGAR,
    "Evangelismo Calle",
    "Servicio Especial"
)

enum class MemberDecisionTab(val labelEs: String) {
    ASSIGNED("Mis asignados"),
    REGISTERED("Registrados por mí")
}

enum class DatePeriodPreset(val labelEs: String) {
    ALL("Todas las fechas"),
    TODAY("Hoy"),
    LAST_7_DAYS("Última semana"),
    LAST_15_DAYS("Última quincena"),
    LAST_30_DAYS("Último mes"),
    THIS_MONTH("Este mes"),
    LAST_MONTH("Mes pasado"),
    CUSTOM("Rango personalizado")
}

enum class RecencyCohort(
    val labelEs: String,
    val shortLabelEs: String,
    val subtitleEs: String
) {
    LAST_WEEK(
        labelEs = "Última semana (0-7 días)",
        shortLabelEs = "Última sem.",
        subtitleEs = "0 a 7 días"
    ),
    LAST_FORTNIGHT(
        labelEs = "Última quincena (8-15 días)",
        shortLabelEs = "Quincena",
        subtitleEs = "8 a 15 días"
    ),
    LAST_MONTH(
        labelEs = "Último mes (16-30 días)",
        shortLabelEs = "Último mes",
        subtitleEs = "16 a 30 días"
    ),
    OLDER(
        labelEs = "Más de 1 mes (+30 días)",
        shortLabelEs = "+30 días",
        subtitleEs = "Anteriores"
    )
}

enum class AssigneeFilterMode(val labelEs: String) {
    ALL("Todos"),
    UNASSIGNED("Sin encargado"),
    ASSIGNED_ONLY("Con encargado"),
    SPECIFIC("Encargado específico")
}

enum class DecisionSortOrder(val labelEs: String) {
    NEWEST_FIRST("Más recientes"),
    OLDEST_FIRST("Más antiguos"),
    NAME_AZ("Nombre (A-Z)")
}

enum class NotesFilterMode(val labelEs: String) {
    ALL("Todas"),
    WITHOUT_NOTES("Sin notas"),
    WITH_NOTES("Con notas")
}

data class DecisionFilters(
    val searchQuery: String = "",
    val selectedTypes: Set<DecisionType> = emptySet(),
    val selectedStatuses: Set<FollowUpStatus> = emptySet(),
    val datePeriod: DatePeriodPreset = DatePeriodPreset.ALL,
    val customStartDateMillis: Long? = null,
    val customEndDateMillis: Long? = null,
    val selectedAgeRanges: Set<String> = emptySet(),
    val assigneeMode: AssigneeFilterMode = AssigneeFilterMode.ALL,
    val assigneeUid: String? = null,
    val registeredByUid: String? = null,
    val selectedEvent: String? = null,
    val onlyWithPrayerRequest: Boolean = false,
    val onlyWithEmail: Boolean = false,
    val notesFilter: NotesFilterMode = NotesFilterMode.ALL,
    val sortOrder: DecisionSortOrder = DecisionSortOrder.NEWEST_FIRST,
    val memberTab: MemberDecisionTab = MemberDecisionTab.ASSIGNED
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (searchQuery.isNotBlank()) count++
            if (selectedTypes.isNotEmpty()) count++
            if (selectedStatuses.isNotEmpty()) count++
            if (datePeriod != DatePeriodPreset.ALL) count++
            if (selectedAgeRanges.isNotEmpty()) count++
            if (assigneeMode != AssigneeFilterMode.ALL) count++
            if (!registeredByUid.isNullOrBlank()) count++
            if (!selectedEvent.isNullOrBlank()) count++
            if (onlyWithPrayerRequest) count++
            if (onlyWithEmail) count++
            if (notesFilter != NotesFilterMode.ALL) count++
            if (sortOrder != DecisionSortOrder.NEWEST_FIRST) count++
            return count
        }

    val hasAnyActiveFilter: Boolean
        get() = activeFilterCount > 0
}

data class ReportBreakdownItem(
    val label: String,
    val count: Int,
    val percentage: Int
)

data class FollowUpReport(
    val totalCount: Int,
    val acceptancesCount: Int,
    val reconciliationsCount: Int,
    val unassignedCount: Int,
    val withPrayerRequestCount: Int,
    val withoutNotesCount: Int,
    val byStatus: List<ReportBreakdownItem>,
    val byAgeRange: List<ReportBreakdownItem>,
    val byAssignee: List<ReportBreakdownItem>,
    val byEvent: List<ReportBreakdownItem>,
    val byRegisteredBy: List<ReportBreakdownItem>,
    val appliedFiltersSummary: List<String>,
    val periodLabel: String,
    val generatedAtMillis: Long
)

object DecisionFiltering {

    /**
     * Convierte milisegundos de calendario UTC (como los que devuelve Material 3 DateRangePicker)
     * al inicio o fin del día correspondiente en la zona horaria local.
     */
    fun utcPickerMillisToLocalDayBoundary(
        utcMillis: Long,
        endOfDay: Boolean,
        localTimeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        val localCal = Calendar.getInstance(localTimeZone).apply {
            set(Calendar.YEAR, utcCal.get(Calendar.YEAR))
            set(Calendar.MONTH, utcCal.get(Calendar.MONTH))
            set(Calendar.DAY_OF_MONTH, utcCal.get(Calendar.DAY_OF_MONTH))
            if (endOfDay) {
                set(Calendar.HOUR_OF_DAY, 23)
                set(Calendar.MINUTE, 59)
                set(Calendar.SECOND, 59)
                set(Calendar.MILLISECOND, 999)
            } else {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
        }
        return localCal.timeInMillis
    }

    fun resolveDateRangeBounds(
        filters: DecisionFilters,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): Pair<Long?, Long?> {
        return when (filters.datePeriod) {
            DatePeriodPreset.ALL -> null to null
            DatePeriodPreset.TODAY -> {
                val start = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            DatePeriodPreset.LAST_7_DAYS -> {
                val start = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -6)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            DatePeriodPreset.LAST_15_DAYS -> {
                val start = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -14)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            DatePeriodPreset.LAST_30_DAYS -> {
                val start = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -29)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            DatePeriodPreset.THIS_MONTH -> {
                val start = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            DatePeriodPreset.LAST_MONTH -> {
                val startCal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = nowMillis
                    add(Calendar.MONTH, -1)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val endCal = Calendar.getInstance(timeZone).apply {
                    timeInMillis = startCal.timeInMillis
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            DatePeriodPreset.CUSTOM -> {
                val rawStart = filters.customStartDateMillis
                val rawEnd = filters.customEndDateMillis ?: rawStart
                val start = rawStart?.let { utcPickerMillisToLocalDayBoundary(it, endOfDay = false, localTimeZone = timeZone) }
                val end = rawEnd?.let { utcPickerMillisToLocalDayBoundary(it, endOfDay = true, localTimeZone = timeZone) }
                if (start != null && end != null && start > end) {
                    end to start
                } else {
                    start to end
                }
            }
        }
    }

    fun resolveRecencyCohort(
        registrationDate: Date?,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): RecencyCohort {
        if (registrationDate == null) return RecencyCohort.LAST_WEEK
        val todayStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val regStart = Calendar.getInstance(timeZone).apply {
            timeInMillis = registrationDate.time
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val daysDiff = ((todayStart - regStart) / 86_400_000L).coerceAtLeast(0L)
        return when {
            daysDiff <= 6L -> RecencyCohort.LAST_WEEK
            daysDiff <= 14L -> RecencyCohort.LAST_FORTNIGHT
            daysDiff <= 29L -> RecencyCohort.LAST_MONTH
            else -> RecencyCohort.OLDER
        }
    }

    fun formatDatePeriodLabel(
        filters: DecisionFilters,
        locale: Locale = Locale.getDefault()
    ): String {
        if (filters.datePeriod != DatePeriodPreset.CUSTOM) {
            return filters.datePeriod.labelEs
        }
        val start = filters.customStartDateMillis
        val end = filters.customEndDateMillis ?: start
        if (start == null) return "Rango personalizado"
        val fmt = SimpleDateFormat("dd MMM yyyy", locale).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val startText = fmt.format(Date(start))
        val endText = end?.let { fmt.format(Date(it)) } ?: startText
        return if (startText == endText) startText else "$startText - $endText"
    }

    fun filterAndSort(
        decisions: List<Decision>,
        filters: DecisionFilters,
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<Decision> {
        val query = filters.searchQuery.trim().lowercase()
        val (dateStart, dateEnd) = resolveDateRangeBounds(filters, nowMillis, timeZone)

        val filtered = decisions.filter { d ->
            val matchesQuery = query.isEmpty() ||
                d.fullName.lowercase().contains(query) ||
                d.phone.lowercase().contains(query) ||
                d.address.orEmpty().lowercase().contains(query) ||
                d.eventOrService.lowercase().contains(query) ||
                d.prayerRequest.orEmpty().lowercase().contains(query) ||
                d.assignedToName.orEmpty().lowercase().contains(query) ||
                d.registeredByName.lowercase().contains(query)

            val matchesType = filters.selectedTypes.isEmpty() ||
                d.parsedDecisionType in filters.selectedTypes

            val matchesStatus = filters.selectedStatuses.isEmpty() ||
                d.parsedStatus in filters.selectedStatuses

            val matchesDate = if (dateStart == null && dateEnd == null) {
                true
            } else {
                val regMillis = d.registrationDate?.time
                regMillis != null &&
                    (dateStart == null || regMillis >= dateStart) &&
                    (dateEnd == null || regMillis <= dateEnd)
            }

            val matchesAge = if (filters.selectedAgeRanges.isEmpty()) {
                true
            } else {
                val rawAge = d.ageRange?.trim().orEmpty()
                if (rawAge.isEmpty()) {
                    AGE_RANGE_UNSPECIFIED in filters.selectedAgeRanges
                } else {
                    rawAge in filters.selectedAgeRanges
                }
            }

            val matchesAssignee = when (filters.assigneeMode) {
                AssigneeFilterMode.ALL -> true
                AssigneeFilterMode.UNASSIGNED -> d.assignedToUid.isNullOrBlank()
                AssigneeFilterMode.ASSIGNED_ONLY -> !d.assignedToUid.isNullOrBlank()
                AssigneeFilterMode.SPECIFIC -> !filters.assigneeUid.isNullOrBlank() &&
                    d.assignedToUid == filters.assigneeUid
            }

            val matchesRegisteredBy = filters.registeredByUid.isNullOrBlank() ||
                d.registeredByUid == filters.registeredByUid

            val matchesEvent = filters.selectedEvent.isNullOrBlank() ||
                d.eventOrService.trim().equals(filters.selectedEvent.trim(), ignoreCase = true)

            val matchesPrayer = !filters.onlyWithPrayerRequest ||
                !d.prayerRequest.isNullOrBlank()

            val matchesEmail = !filters.onlyWithEmail ||
                !d.email.isNullOrBlank()

            val matchesNotes = when (filters.notesFilter) {
                NotesFilterMode.ALL -> true
                NotesFilterMode.WITHOUT_NOTES -> d.followUpNotes.isEmpty()
                NotesFilterMode.WITH_NOTES -> d.followUpNotes.isNotEmpty()
            }

            matchesQuery &&
                matchesType &&
                matchesStatus &&
                matchesDate &&
                matchesAge &&
                matchesAssignee &&
                matchesRegisteredBy &&
                matchesEvent &&
                matchesPrayer &&
                matchesEmail &&
                matchesNotes
        }

        return when (filters.sortOrder) {
            DecisionSortOrder.NEWEST_FIRST -> filtered.sortedByDescending {
                it.registrationDate?.time ?: Long.MIN_VALUE
            }
            DecisionSortOrder.OLDEST_FIRST -> filtered.sortedBy {
                it.registrationDate?.time ?: Long.MAX_VALUE
            }
            DecisionSortOrder.NAME_AZ -> filtered.sortedBy {
                it.fullName.lowercase(Locale.getDefault())
            }
        }
    }

    fun describeFilters(
        filters: DecisionFilters,
        teamMembers: List<UserProfile>
    ): List<String> = buildList {
        if (filters.datePeriod != DatePeriodPreset.ALL) {
            add("Periodo: ${formatDatePeriodLabel(filters)}")
        }
        if (filters.selectedAgeRanges.isNotEmpty()) {
            add("Edades: ${filters.selectedAgeRanges.joinToString(", ")}")
        }
        when (filters.assigneeMode) {
            AssigneeFilterMode.ALL -> Unit
            AssigneeFilterMode.UNASSIGNED -> add("Encargado: Sin asignar")
            AssigneeFilterMode.ASSIGNED_ONLY -> add("Encargado: Con encargado")
            AssigneeFilterMode.SPECIFIC -> {
                val name = teamMembers.firstOrNull { it.id == filters.assigneeUid }?.name ?: "Seleccionado"
                add("Encargado: $name")
            }
        }
        if (!filters.registeredByUid.isNullOrBlank()) {
            val name = teamMembers.firstOrNull { it.id == filters.registeredByUid }?.name ?: "Voluntario"
            add("Registrado por: $name")
        }
        if (filters.selectedTypes.isNotEmpty()) {
            add("Tipo: ${filters.selectedTypes.joinToString(", ") { it.labelEs }}")
        }
        if (filters.selectedStatuses.isNotEmpty()) {
            add("Estado: ${filters.selectedStatuses.joinToString(", ") { it.labelEs }}")
        }
        if (!filters.selectedEvent.isNullOrBlank()) {
            add("Culto/Actividad: ${filters.selectedEvent}")
        }
        if (filters.onlyWithPrayerRequest) {
            add("Con petición de oración")
        }
        if (filters.onlyWithEmail) {
            add("Con correo electrónico")
        }
        if (filters.notesFilter != NotesFilterMode.ALL) {
            add("Notas: ${filters.notesFilter.labelEs}")
        }
        if (filters.searchQuery.isNotBlank()) {
            add("Búsqueda: \"${filters.searchQuery.trim()}\"")
        }
    }

    fun buildReport(
        filteredDecisions: List<Decision>,
        filters: DecisionFilters,
        teamMembers: List<UserProfile>,
        generatedAtMillis: Long = System.currentTimeMillis()
    ): FollowUpReport {
        val total = filteredDecisions.size
        fun toBreakdown(counts: Map<String, Int>): List<ReportBreakdownItem> {
            return counts.entries
                .sortedByDescending { it.value }
                .map { (label, count) ->
                    val pct = if (total == 0) 0 else ((count * 100f) / total).toInt()
                    ReportBreakdownItem(label = label, count = count, percentage = pct)
                }
        }

        val statusCounts = FollowUpStatus.entries.associate { status ->
            status.labelEs to filteredDecisions.count { it.parsedStatus == status }
        }.filterValues { it > 0 }

        val ageCounts = filteredDecisions.groupingBy { d ->
            d.ageRange?.trim()?.takeIf { it.isNotEmpty() } ?: AGE_RANGE_UNSPECIFIED
        }.eachCount()

        val assigneeCounts = filteredDecisions.groupingBy { d ->
            d.assignedToName?.trim()?.takeIf { it.isNotEmpty() } ?: "Sin encargado asignado"
        }.eachCount()

        val eventCounts = filteredDecisions.groupingBy { d ->
            d.eventOrService.trim().ifEmpty { "Sin especificar" }
        }.eachCount()

        val registeredByCounts = filteredDecisions.groupingBy { d ->
            d.registeredByName.trim().ifEmpty { "Integrante" }
        }.eachCount()

        return FollowUpReport(
            totalCount = total,
            acceptancesCount = filteredDecisions.count { it.parsedDecisionType == DecisionType.ACCEPTANCE },
            reconciliationsCount = filteredDecisions.count { it.parsedDecisionType == DecisionType.RECONCILIATION },
            unassignedCount = filteredDecisions.count { it.assignedToUid.isNullOrBlank() },
            withPrayerRequestCount = filteredDecisions.count { !it.prayerRequest.isNullOrBlank() },
            withoutNotesCount = filteredDecisions.count { it.followUpNotes.isEmpty() },
            byStatus = toBreakdown(statusCounts),
            byAgeRange = toBreakdown(ageCounts),
            byAssignee = toBreakdown(assigneeCounts),
            byEvent = toBreakdown(eventCounts),
            byRegisteredBy = toBreakdown(registeredByCounts),
            appliedFiltersSummary = describeFilters(filters, teamMembers),
            periodLabel = formatDatePeriodLabel(filters),
            generatedAtMillis = generatedAtMillis
        )
    }

    const val OVERDUE_FOLLOW_UP_MILLIS: Long = 2L * 24L * 60L * 60L * 1000L

    /**
     * Indica si una decisión nueva lleva más de 48 horas sin notas ni avance de seguimiento.
     */
    fun isOverdueFollowUp(
        decision: Decision,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        if (decision.parsedStatus != FollowUpStatus.NEW) return false
        if (decision.followUpNotes.isNotEmpty()) return false
        val registeredAt = decision.registrationDate?.time ?: return false
        return nowMillis - registeredAt >= OVERDUE_FOLLOW_UP_MILLIS
    }

    fun countOverdueFollowUps(
        decisions: List<Decision>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int = decisions.count { isOverdueFollowUp(it, nowMillis) }
}
