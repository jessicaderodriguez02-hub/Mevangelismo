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

  @Test
  fun `standard event activities contain all requested labels`() {
    assertEquals(
      listOf(
        "Culto Domingo",
        "Culto Martes",
        "Viernes Oración",
        "Semilla / Hogar",
        "Evangelismo Calle",
        "Servicio Especial"
      ),
      com.example.model.STANDARD_EVENT_ACTIVITIES
    )
  }

  @Test
  fun `recency cohorts and 7 15 30 day presets align cleanly`() {
    val tz = TimeZone.getTimeZone("UTC")
    val now = utcMillis(2026, Calendar.DECEMBER, 31, 15, 0)

    fun daysAgoDecision(id: String, daysAgo: Int): Decision {
      val cal = Calendar.getInstance(tz).apply {
        timeInMillis = now
        add(Calendar.DAY_OF_YEAR, -daysAgo)
      }
      return Decision(
        id = id,
        fullName = "Persona $id",
        phone = "5510000000",
        registeredAtMillis = cal.timeInMillis
      )
    }

    val d0 = daysAgoDecision("d0", 0)
    val d6 = daysAgoDecision("d6", 6)
    val d7 = daysAgoDecision("d7", 7)
    val d14 = daysAgoDecision("d14", 14)
    val d15 = daysAgoDecision("d15", 15)
    val d29 = daysAgoDecision("d29", 29)
    val d30 = daysAgoDecision("d30", 30)
    val dPending = Decision(id = "dp", fullName = "Pendiente", phone = "5510000001", registeredAtMillis = null)

    assertEquals(com.example.model.RecencyCohort.LAST_WEEK, DecisionFiltering.resolveRecencyCohort(d0.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_WEEK, DecisionFiltering.resolveRecencyCohort(d6.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_WEEK, DecisionFiltering.resolveRecencyCohort(dPending.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_FORTNIGHT, DecisionFiltering.resolveRecencyCohort(d7.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_FORTNIGHT, DecisionFiltering.resolveRecencyCohort(d14.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_MONTH, DecisionFiltering.resolveRecencyCohort(d15.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.LAST_MONTH, DecisionFiltering.resolveRecencyCohort(d29.registrationDate, now, tz))
    assertEquals(com.example.model.RecencyCohort.OLDER, DecisionFiltering.resolveRecencyCohort(d30.registrationDate, now, tz))

    val all = listOf(d0, d6, d7, d14, d15, d29, d30)

    assertEquals(
      listOf("d0", "d6"),
      DecisionFiltering.filterAndSort(all, DecisionFilters(datePeriod = DatePeriodPreset.LAST_7_DAYS), now, tz).map { it.id }
    )
    assertEquals(
      listOf("d0", "d6", "d7", "d14"),
      DecisionFiltering.filterAndSort(all, DecisionFilters(datePeriod = DatePeriodPreset.LAST_15_DAYS), now, tz).map { it.id }
    )
    assertEquals(
      listOf("d0", "d6", "d7", "d14", "d15", "d29"),
      DecisionFiltering.filterAndSort(all, DecisionFilters(datePeriod = DatePeriodPreset.LAST_30_DAYS), now, tz).map { it.id }
    )
  }

  @Test
  fun `team contact effectiveWhatsApp and avatar initials resolve cleanly`() {
    val withDistinctWa = UserProfile(
      id = "u1",
      name = "Carlos Méndez",
      email = "carlos@gmail.com",
      phone = "+52 55 1111 2222",
      whatsapp = "525599998888"
    )
    assertEquals("525599998888", withDistinctWa.effectiveWhatsApp)

    val fallbackPhone = com.example.model.AuthorizedEmail(
      email = "ana@gmail.com",
      name = "Ana",
      phone = "+52 55 3333 4444",
      whatsapp = "   "
    )
    assertEquals("+52 55 3333 4444", fallbackPhone.effectiveWhatsApp)
    assertEquals("CM", com.example.util.ProfilePhotoHelper.initialsForName("Carlos Méndez"))
    assertEquals("AN", com.example.util.ProfilePhotoHelper.initialsForName("Ana"))
  }

  @Test
  fun `semilla presets validation and growth ranking order accurately`() {
    val zones = com.example.model.SemillaGeo.ZONE_PRESETS.map { it.name }
    assertEquals(
      listOf("Atiquizaya", "Turín", "San Lorenzo", "Llano Doña María", "Ahuachapán"),
      zones
    )
    assertTrue(com.example.model.SemillaGeo.isValidCoordinates(13.9769, -89.7525))
    assertTrue(!com.example.model.SemillaGeo.isValidCoordinates(95.0, -89.7525))
    assertTrue(!com.example.model.SemillaGeo.isValidCoordinates(Double.NaN, -89.7525))
    assertEquals(13.9769, com.example.model.SemillaGeo.parseCoordinate("13,9769"))
    assertEquals("Atiquizaya", com.example.model.SemillaGeo.nearestZoneName(13.977, -89.753))
    assertEquals("Turín", com.example.model.SemillaGeo.nearestZoneName(13.962, -89.782))

    val s1 = com.example.model.Semilla(
      id = "s1",
      name = "Semilla Alfa",
      zone = "Atiquizaya",
      acceptancesCount = 2,
      reconciliationsCount = 1,
      totalDecisionsCount = 3
    )
    val s2 = com.example.model.Semilla(
      id = "s2",
      name = "Semilla Betel",
      zone = "Ahuachapán",
      acceptancesCount = 5,
      reconciliationsCount = 2,
      totalDecisionsCount = 7
    )
    val s3 = com.example.model.Semilla(
      id = "s3",
      name = "Semilla Cima",
      zone = "San Lorenzo",
      acceptancesCount = 0,
      reconciliationsCount = 0,
      totalDecisionsCount = 0
    )

    val ranked = com.example.model.SemillaAnalytics.buildRanking(
      semillas = listOf(s1, s2, s3),
      visibleDecisions = listOf(
        Decision(
          id = "d1",
          fullName = "Pedro",
          phone = "70001111",
          semillaId = "s2",
          semillaName = "Semilla Betel",
          decisionType = DecisionType.ACCEPTANCE.value,
          registeredAtMillis = 1_000_000L
        )
      ),
      nowMillis = 1_001_000L
    )

    assertEquals(listOf("s2", "s1", "s3"), ranked.map { it.semilla.id })
    assertEquals(listOf(1, 2, 3), ranked.map { it.rank })
    assertEquals(7, ranked[0].total)
    assertEquals(70, ranked[0].sharePercentage)
    assertEquals(1, ranked[0].last7Days)
  }

  @Test
  fun `map projection round-trips Ahuachapan zone coordinates accurately`() {
    val zoom = 12.0
    com.example.model.SemillaGeo.ZONE_PRESETS.forEach { preset ->
      val wx = com.example.ui.components.MapProjection.lngToWorldX(preset.longitude, zoom)
      val wy = com.example.ui.components.MapProjection.latToWorldY(preset.latitude, zoom)
      val backLng = com.example.ui.components.MapProjection.worldXToLng(wx, zoom)
      val backLat = com.example.ui.components.MapProjection.worldYToLat(wy, zoom)
      assertEquals(preset.latitude, backLat, 0.0001)
      assertEquals(preset.longitude, backLng, 0.0001)
    }
  }
}


