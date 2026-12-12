package com.example

import com.example.data.CsvExporter
import com.example.model.AGE_RANGE_UNSPECIFIED
import com.example.model.AssigneeFilterMode
import com.example.model.DatePeriodPreset
import com.example.model.Decision
import com.example.model.DecisionFiltering
import com.example.model.DecisionFilters
import com.example.model.DecisionSortOrder
import com.example.model.DecisionType
import com.example.model.FollowUpNote
import com.example.model.FollowUpStatus
import com.example.model.NotesFilterMode
import com.example.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class ExampleUnitTest {

  private fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
    return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
      set(year, month, day, hour, minute, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  @Test
  fun `filterAndSort filters by date period, age range, assignee, notes, and prayer`() {
    val tz = TimeZone.getTimeZone("UTC")
    val now = utcMillis(2026, Calendar.DECEMBER, 12, 14, 0)

    val todayYouth = Decision(
      id = "d1",
      fullName = "Carlos Joven",
      phone = "5511112222",
      ageRange = "Joven (13-25)",
      decisionType = DecisionType.ACCEPTANCE.value,
      followUpStatus = FollowUpStatus.NEW.value,
      eventOrService = "Culto Domingo AM",
      assignedToUid = "u_ana",
      assignedToName = "Ana",
      registeredByUid = "u_luis",
      registeredByName = "Luis",
      prayerRequest = "Por su familia",
      followUpNotes = emptyList(),
      registeredAtMillis = utcMillis(2026, Calendar.DECEMBER, 12, 9, 0)
    )
    val lastWeekAdult = Decision(
      id = "d2",
      fullName = "Marta Adulta",
      phone = "5533334444",
      ageRange = "Adulto (41-60)",
      decisionType = DecisionType.RECONCILIATION.value,
      followUpStatus = FollowUpStatus.CONTACTED.value,
      eventOrService = "Conferencia Jóvenes",
      assignedToUid = null,
      assignedToName = null,
      registeredByUid = "u_luis",
      registeredByName = "Luis",
      prayerRequest = null,
      followUpNotes = listOf(FollowUpNote("n1", "u_luis", "Luis", "Llamada exitosa", 1000L)),
      registeredAtMillis = utcMillis(2026, Calendar.DECEMBER, 7, 18, 0)
    )
    val lastMonthNoAge = Decision(
      id = "d3",
      fullName = "Andrés Noviembre",
      phone = "5555556666",
      ageRange = null,
      decisionType = DecisionType.ACCEPTANCE.value,
      followUpStatus = FollowUpStatus.CONNECTED.value,
      eventOrService = "Culto Domingo PM",
      assignedToUid = "u_ana",
      assignedToName = "Ana",
      registeredByUid = "u_ana",
      registeredByName = "Ana",
      prayerRequest = "Salud",
      followUpNotes = emptyList(),
      registeredAtMillis = utcMillis(2026, Calendar.NOVEMBER, 15, 11, 0)
    )

    val all = listOf(todayYouth, lastWeekAdult, lastMonthNoAge)

    // Periodo: Hoy
    val todayOnly = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(datePeriod = DatePeriodPreset.TODAY),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d1"), todayOnly.map { it.id })

    // Periodo: Mes pasado
    val lastMonthOnly = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(datePeriod = DatePeriodPreset.LAST_MONTH),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d3"), lastMonthOnly.map { it.id })

    // Rango personalizado (UTC picker boundaries Dec 1 - Dec 10)
    val customRange = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(
        datePeriod = DatePeriodPreset.CUSTOM,
        customStartDateMillis = utcMillis(2026, Calendar.DECEMBER, 1, 0, 0),
        customEndDateMillis = utcMillis(2026, Calendar.DECEMBER, 10, 0, 0)
      ),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d2"), customRange.map { it.id })

    // Edades: Joven + Sin especificar
    val byAges = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(selectedAgeRanges = setOf("Joven (13-25)", AGE_RANGE_UNSPECIFIED)),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d1", "d3"), byAges.map { it.id })

    // Encargado: Sin encargado
    val unassigned = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(assigneeMode = AssigneeFilterMode.UNASSIGNED),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d2"), unassigned.map { it.id })

    // Encargado específico + sin notas + petición de oración + orden A-Z
    val specificCombo = DecisionFiltering.filterAndSort(
      all,
      DecisionFilters(
        assigneeMode = AssigneeFilterMode.SPECIFIC,
        assigneeUid = "u_ana",
        notesFilter = NotesFilterMode.WITHOUT_NOTES,
        onlyWithPrayerRequest = true,
        sortOrder = DecisionSortOrder.NAME_AZ
      ),
      nowMillis = now,
      timeZone = tz
    )
    assertEquals(listOf("d3", "d1"), specificCombo.map { it.id })
  }

  @Test
  fun `buildReport summarizes filtered subset and exports clean report text`() {
    val members = listOf(UserProfile(id = "u1", name = "Ana Líder", email = "ana@gmail.com"))
    val items = listOf(
      Decision(
        id = "1",
        fullName = "Persona Uno",
        phone = "5512345678",
        ageRange = "Joven (13-25)",
        decisionType = DecisionType.ACCEPTANCE.value,
        followUpStatus = FollowUpStatus.NEW.value,
        eventOrService = "Culto Domingo AM",
        assignedToUid = "u1",
        assignedToName = "Ana Líder",
        prayerRequest = "Paz",
        registeredAtMillis = 10_000L
      ),
      Decision(
        id = "2",
        fullName = "Persona Dos",
        phone = "5598765432",
        ageRange = "Joven (13-25)",
        decisionType = DecisionType.RECONCILIATION.value,
        followUpStatus = FollowUpStatus.CONNECTED.value,
        eventOrService = "Culto Domingo AM",
        assignedToUid = null,
        assignedToName = null,
        registeredAtMillis = 20_000L
      )
    )
    val filters = DecisionFilters(
      datePeriod = DatePeriodPreset.THIS_MONTH,
      selectedAgeRanges = setOf("Joven (13-25)")
    )
    val report = DecisionFiltering.buildReport(items, filters, members, generatedAtMillis = 30_000L)

    assertEquals(2, report.totalCount)
    assertEquals(1, report.acceptancesCount)
    assertEquals(1, report.reconciliationsCount)
    assertEquals(1, report.unassignedCount)
    assertEquals(1, report.withPrayerRequestCount)
    assertEquals(2, report.withoutNotesCount)
    assertEquals("Joven (13-25)", report.byAgeRange.first().label)
    assertEquals(100, report.byAgeRange.first().percentage)

    val text = CsvExporter.buildFilteredReportText(report)
    assertTrue(text.contains("Periodo: Este mes"))
    assertTrue(text.contains("Edades: Joven (13-25)"))
    assertTrue(text.contains("Aceptaciones: 1"))
    assertTrue(text.contains("Sin encargado asignado: 1"))
  }
}
