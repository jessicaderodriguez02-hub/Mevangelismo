package com.example

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditoriumHistoryStore
import com.example.data.AuditoriumSeatStore
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumServiceSnapshot
import com.example.model.Decision
import com.example.model.DecisionFiltering
import com.example.model.FollowUpNote
import com.example.model.FollowUpStatus
import com.example.model.SeatGroupInfo
import com.example.model.SeatStatus
import com.example.model.WaitingGuest
import com.example.ui.components.AuditoriumPrintPreviewDialog
import com.example.ui.screens.AuditoriumSeatsScreen
import com.example.ui.theme.RedEvangelismoTheme
import com.example.util.WhatsAppHelper
import com.example.util.WhatsAppTemplate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditoriumEnhancementsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `parseGroupNames and addWaitingGroup preserve shared group metadata across JSON`() {
        val parsed = AuditoriumConfig.parseGroupNames("Ana López, Carlos Ruiz\nSofia Méndez; Ana López")
        assertEquals(listOf("Ana López", "Carlos Ruiz", "Sofia Méndez"), parsed)

        val (queue, added) = AuditoriumConfig.addWaitingGroup(
            queue = emptyList(),
            names = parsed,
            status = SeatStatus.VISIT,
            groupLabel = "Familia López"
        )
        assertEquals(3, added.size)
        assertEquals(3, queue.size)
        val groupId = added.first().groupId
        assertNotNull(groupId)
        assertTrue(added.all { it.groupId == groupId && it.groupLabel == "Familia López" && it.status == SeatStatus.VISIT })

        val encoded = AuditoriumConfig.serializeStateToJson(
            statuses = emptyMap(),
            seatNames = emptyMap(),
            waitingGuests = queue
        )
        val decoded = AuditoriumConfig.deserializeStateFromJson(encoded).waitingGuests
        assertEquals(3, decoded.size)
        assertTrue(decoded.all { it.groupId == groupId && it.groupLabel == "Familia López" })
    }

    @Test
    fun `findContiguousSeatsForGroup respects row edges and occupied seats`() {
        val available = emptyMap<String, SeatStatus>()
        // Going down from A1_10 (since 10+3-1 > 10) yields A1_8, A1_9, A1_10
        val fromEdge = AuditoriumConfig.findContiguousSeatsForGroup(available, "A1_10", 3)
        assertEquals(listOf("A1_8", "A1_9", "A1_10"), fromEdge)

        // Starting from A1_1 goes up: A1_1, A1_2, A1_3
        val fromStart = AuditoriumConfig.findContiguousSeatsForGroup(available, "A1_1", 3)
        assertEquals(listOf("A1_1", "A1_2", "A1_3"), fromStart)

        // Fully fragmented row where no 3 contiguous seats remain returns null
        val fragmented = mapOf(
            "A1_3" to SeatStatus.OCCUPIED,
            "A1_6" to SeatStatus.OCCUPIED,
            "A1_9" to SeatStatus.OCCUPIED
        )
        assertNull(AuditoriumConfig.findContiguousSeatsForGroup(fragmented, "A1_1", 3))
    }

    @Test
    fun `assignWaitingGroupToSeats assigns statuses names and clears queue atomically`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumSeatStore(context)
        store.resetAll(clearWaitingQueue = true)

        val added = store.addWaitingGroup(listOf("Luis", "Marta"), SeatStatus.FRIENDS, "Familia Perez")
        assertEquals(2, added.size)

        val count = store.assignWaitingGroupToSeats(added.map { it.id }, listOf("B1_1", "B1_2"))
        assertEquals(2, count)
        assertEquals(SeatStatus.FRIENDS, store.seatStatuses.value["B1_1"])
        assertEquals(SeatStatus.FRIENDS, store.seatStatuses.value["B1_2"])
        assertEquals("Luis", store.seatNames.value["B1_1"])
        assertEquals("Marta", store.seatNames.value["B1_2"])
        assertTrue(store.waitingGuests.value.isEmpty())
    }

    @Test
    fun `searchAuditorium matches assigned seats labels and waiting guests ignoring accents`() {
        val statuses = mapOf(
            "A2_5" to SeatStatus.FRIENDS,
            "B3_2" to SeatStatus.VISIT
        )
        val names = mapOf(
            "A2_5" to "José Martínez",
            "B3_2" to "Elena Gómez"
        )
        val waiting = listOf(
            WaitingGuest(id = "wg_1", name = "María José", status = SeatStatus.VISIT, createdAtMillis = 1L)
        )

        val byName = AuditoriumConfig.searchAuditorium("jose", statuses, names, waiting)
        assertEquals(2, byName.totalMatches)
        assertEquals(setOf("A2_5"), byName.matchingSeatIds)
        assertEquals(1, byName.matchingAssigned.size)
        assertEquals(1, byName.matchingWaiting.size)

        val bySeat = AuditoriumConfig.searchAuditorium("B3-2", statuses, names, waiting)
        assertEquals(setOf("B3_2"), bySeat.matchingSeatIds)
        assertTrue(bySeat.matchingWaiting.isEmpty())
    }

    @Test
    fun `service snapshot round-trips JSON and persists in AuditoriumHistoryStore`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumHistoryStore(context, loadImmediately = true, persistAsync = false)
        val statuses = mapOf("A1_10" to SeatStatus.FRIENDS, "B1_1" to SeatStatus.VISIT)
        val names = mapOf("A1_10" to "Pedro", "B1_1" to "Lucía")
        val waiting = listOf(
            WaitingGuest(id = "w1", name = "Andrea", status = SeatStatus.FRIENDS, createdAtMillis = 100L)
        )
        val snap = AuditoriumConfig.buildServiceSnapshot(
            title = "Domingo AM",
            statuses = statuses,
            seatNames = names,
            waitingGuests = waiting,
            nowMillis = 5000L
        )

        val json = AuditoriumConfig.serializeSnapshotsToJson(listOf(snap))
        val parsed = AuditoriumConfig.deserializeSnapshotsFromJson(json)
        assertEquals(1, parsed.size)
        assertEquals("Domingo AM", parsed.first().title)
        assertEquals(2, parsed.first().namedGuests.size)
        assertEquals(1, parsed.first().unassignedGuests.size)

        store.saveSnapshot(snap)
        assertTrue(store.snapshots.value.any { it.id == snap.id })
        val reloaded = AuditoriumHistoryStore(context, loadImmediately = true, persistAsync = false)
        assertTrue(reloaded.snapshots.value.any { it.id == snap.id })

        store.deleteSnapshot(snap.id)
        assertFalse(store.snapshots.value.any { it.id == snap.id })
    }

    @Test
    fun `WhatsApp welcome and invitation templates include Semilla Hogar name and address`() {
        val welcome = WhatsAppHelper.buildTemplateMessage(
            template = WhatsAppTemplate.WELCOME,
            fullName = "Daniel Ortiz",
            eventOrService = "Culto Dominical",
            semillaName = "Semilla Norte",
            semillaAddress = "Av. Principal 123"
        )
        assertTrue(welcome.contains("Semilla Norte"))
        assertTrue(welcome.contains("Av. Principal 123"))

        val invite = WhatsAppHelper.buildTemplateMessage(
            template = WhatsAppTemplate.INVITATION,
            fullName = "Daniel Ortiz",
            eventOrService = "Culto Dominical",
            semillaName = "Semilla Norte",
            semillaAddress = "Av. Principal 123"
        )
        assertTrue(invite.contains("Semilla Norte"))
        assertTrue(invite.contains("Av. Principal 123"))

        val prayer = WhatsAppHelper.buildTemplateMessage(
            template = WhatsAppTemplate.PRAYER,
            fullName = "Daniel Ortiz",
            eventOrService = "Culto Dominical",
            semillaName = "Semilla Norte",
            semillaAddress = "Av. Principal 123"
        )
        assertFalse(prayer.contains("Av. Principal 123"))
    }

    @Test
    fun `DecisionFiltering detects overdue NEW decisions without notes after 48 hours`() {
        val now = 10_000_000_000L
        val threeDaysAgo = now - 3L * 24L * 60L * 60L * 1000L
        val oneDayAgo = now - 1L * 24L * 60L * 60L * 1000L

        val overdue = Decision(
            id = "d1",
            fullName = "Uno",
            followUpStatus = FollowUpStatus.NEW.name,
            registeredAtMillis = threeDaysAgo
        )
        val recent = Decision(
            id = "d2",
            fullName = "Dos",
            followUpStatus = FollowUpStatus.NEW.name,
            registeredAtMillis = oneDayAgo
        )
        val withNote = Decision(
            id = "d3",
            fullName = "Tres",
            followUpStatus = FollowUpStatus.NEW.name,
            registeredAtMillis = threeDaysAgo,
            followUpNotes = listOf(FollowUpNote(id = "n1", comment = "Llamada realizada"))
        )
        val contacted = Decision(
            id = "d4",
            fullName = "Cuatro",
            followUpStatus = FollowUpStatus.CONTACTED.name,
            registeredAtMillis = threeDaysAgo
        )

        assertTrue(DecisionFiltering.isOverdueFollowUp(overdue, now))
        assertFalse(DecisionFiltering.isOverdueFollowUp(recent, now))
        assertFalse(DecisionFiltering.isOverdueFollowUp(withNote, now))
        assertFalse(DecisionFiltering.isOverdueFollowUp(contacted, now))
        assertEquals(1, DecisionFiltering.countOverdueFollowUps(listOf(overdue, recent, withNote, contacted), now))
    }

    @Test
    fun `search bar, door-only mode, and save-and-reset work in AuditoriumSeatsScreen`() {
        var addedGuest: Pair<String, SeatStatus>? = null
        var savedTitle: String? = null
        var resetCalled = false

        composeTestRule.setContent {
            RedEvangelismoTheme {
                var waiting by remember {
                    mutableStateOf(
                        listOf(
                            WaitingGuest(id = "wg_9", name = "Valeria", status = SeatStatus.VISIT, createdAtMillis = 1L)
                        )
                    )
                }
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_10" to SeatStatus.FRIENDS),
                    seatNames = mapOf("A1_10" to "Tomás"),
                    waitingGuests = waiting,
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onAddWaitingGuest = { name, status ->
                        addedGuest = name to status
                        waiting = waiting + WaitingGuest(id = "wg_new", name = name, status = status, createdAtMillis = 2L)
                        true
                    },
                    onSaveServiceSnapshot = { title -> savedTitle = title },
                    onResetAll = { resetCalled = true },
                    serviceSnapshots = emptyList<AuditoriumServiceSnapshot>(),
                    onBack = {}
                )
            }
        }

        // Search finds assigned friend
        composeTestRule.onNodeWithTag("auditorium_search_input").performScrollTo().performTextInput("Tomas")
        composeTestRule.onNodeWithTag("auditorium_search_results").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("search_result_seat_A1_10").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_search_clear_button").performScrollTo().performClick()

        // Toggle Door-Only mode and register a guest
        composeTestRule.onNodeWithTag("auditorium_door_mode_toggle_button").performClick()
        composeTestRule.onNodeWithTag("door_only_mode_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("door_mode_name_input").performScrollTo().performTextInput("Mateo")
        composeTestRule.onNodeWithTag("door_mode_add_button").performScrollTo().performClick()
        assertEquals("Mateo" to SeatStatus.FRIENDS, addedGuest)

        // Exit Door-Only mode and save snapshot before reset
        composeTestRule.onNodeWithTag("exit_door_mode_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_reset_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_save_and_reset_button").performClick()
        assertNotNull(savedTitle)
        assertTrue(resetCalled)
    }

    @Test
    fun `print preview displays unassigned waiting guests strip`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumPrintPreviewDialog(
                    seatStatuses = emptyMap(),
                    seatNames = emptyMap(),
                    waitingGuests = listOf(
                        WaitingGuest(id = "w1", name = "Natalia", status = SeatStatus.VISIT, createdAtMillis = 1L)
                    ),
                    summary = AuditoriumConfig.calculateSummary(emptyMap()),
                    onPrintOrSavePdf = {},
                    onSharePdf = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("print_preview_unassigned_strip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Natalia", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `seatGroups persist through assignment JSON round-trip and prune on status or name change`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumSeatStore(context, loadImmediately = true, persistAsync = false)
        store.resetAll(clearWaitingQueue = true)

        val added = store.addWaitingGroup(
            names = listOf("Carlos Gómez", "Elena Gómez", "Sofía Gómez"),
            status = SeatStatus.FRIENDS,
            groupLabel = "Familia Gómez"
        )
        val groupId = added.first().groupId!!

        // Assign two together and one individually — all should retain group metadata
        assertEquals(2, store.assignWaitingGroupToSeats(listOf(added[0].id, added[1].id), listOf("A1_10", "A1_9")))
        assertNotNull(store.assignWaitingGuestToSeat(added[2].id, "A1_8"))

        assertEquals(groupId, store.seatGroups.value["A1_10"]?.groupId)
        assertEquals("Familia Gómez", store.seatGroups.value["A1_10"]?.groupLabel)
        assertEquals(groupId, store.seatGroups.value["A1_9"]?.groupId)
        assertEquals(groupId, store.seatGroups.value["A1_8"]?.groupId)

        // Reloading from disk preserves _groups
        val reloaded = AuditoriumSeatStore(context, loadImmediately = true, persistAsync = false)
        assertEquals(groupId, reloaded.seatGroups.value["A1_10"]?.groupId)
        assertEquals("Familia Gómez", reloaded.seatGroups.value["A1_9"]?.groupLabel)

        // Changing name manually or cycling seat status clears stale group info
        store.setSeatStatus("A1_9", SeatStatus.FRIENDS, "Otro Invitado")
        assertNull(store.seatGroups.value["A1_9"])

        store.cycleSeat("A1_8")
        assertNull(store.seatGroups.value["A1_8"])
        assertEquals(groupId, store.seatGroups.value["A1_10"]?.groupId)
    }

    @Test
    fun `Amigos identificados card groups family members together including unassigned members`() {
        val statuses = mapOf(
            "A1_10" to SeatStatus.FRIENDS,
            "A1_9" to SeatStatus.FRIENDS,
            "B2_1" to SeatStatus.FRIENDS
        )
        val names = mapOf(
            "A1_10" to "Luis Pérez",
            "A1_9" to "Marta Pérez",
            "B2_1" to "Juan Solo"
        )
        val groups = mapOf(
            "A1_10" to SeatGroupInfo("grp_perez", "Familia Pérez"),
            "A1_9" to SeatGroupInfo("grp_perez", "Familia Pérez")
        )
        val waiting = listOf(
            WaitingGuest(
                id = "wg_perez3",
                name = "Leo Pérez",
                status = SeatStatus.FRIENDS,
                createdAtMillis = 10L,
                groupId = "grp_perez",
                groupLabel = "Familia Pérez"
            )
        )

        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    seatNames = names,
                    waitingGuests = waiting,
                    seatGroups = groups,
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_named_friends_card_group_grp_perez")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Familia Pérez (3)", substring = true)
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Individuales")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("friend_seat_chip_A1_10")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("unassigned_friend_chip_wg_perez3")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("friend_seat_chip_B2_1")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun `occupied seat supports optional name via long press, warns before clearing, and stays out of door queue`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumSeatStore(context, loadImmediately = true, persistAsync = false)
        store.resetAll(clearWaitingQueue = true)

        // Door queue must still reject OCCUPIED
        assertNull(store.addWaitingGuest("Regular", SeatStatus.OCCUPIED))

        // Persist optional name on OCCUPIED and reload
        store.setSeatStatus("A2_3", SeatStatus.OCCUPIED, "Ricardo Silva")
        val reloaded = AuditoriumSeatStore(context, loadImmediately = true, persistAsync = false)
        assertEquals(SeatStatus.OCCUPIED, reloaded.seatStatuses.value["A2_3"])
        assertEquals("Ricardo Silva", reloaded.seatNames.value["A2_3"])

        // Search finds named OCCUPIED seat, while Amigos/Visitas lists exclude it
        val found = AuditoriumConfig.searchAuditorium(
            "ricardo",
            reloaded.seatStatuses.value,
            reloaded.seatNames.value,
            emptyList()
        )
        assertEquals(setOf("A2_3"), found.matchingSeatIds)
        assertTrue(AuditoriumConfig.namedFriendsList(reloaded.seatStatuses.value, reloaded.seatNames.value).isEmpty())
        assertTrue(AuditoriumConfig.namedVisitsList(reloaded.seatStatuses.value, reloaded.seatNames.value).isEmpty())

        // UI flow: long press to assign optional name on OCCUPIED, then short tap warns before clearing
        var savedTriple: Triple<String, SeatStatus, String?>? = null
        composeTestRule.setContent {
            RedEvangelismoTheme {
                var statuses by remember { mutableStateOf(emptyMap<String, SeatStatus>()) }
                var names by remember { mutableStateOf(emptyMap<String, String>()) }
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    seatNames = names,
                    canEdit = true,
                    onCycleSeat = { id ->
                        val next = AuditoriumConfig.cycleSeat(statuses, id)
                        names = AuditoriumConfig.pruneNamesOnStatusChange(statuses, next, names)
                        statuses = next
                    },
                    onSetSeatStatus = { id, status, guestName ->
                        savedTriple = Triple(id, status, guestName)
                        statuses = AuditoriumConfig.setSeatStatus(statuses, id, status)
                        val clean = AuditoriumConfig.sanitizeFriendName(guestName)
                        names = if (status.supportsGuestName && clean != null) {
                            names + (id to clean)
                        } else {
                            names - id
                        }
                    },
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_seat_A2_3")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("seat_action_occupied").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("seat_occupied_name_input").performScrollTo().performTextInput("Elena Torres")
        composeTestRule.onNodeWithTag("seat_occupied_name_save_button").performScrollTo().performClick()
        assertEquals(Triple("A2_3", SeatStatus.OCCUPIED, "Elena Torres"), savedTriple)

        // Short tap warns before changing status and deleting name
        composeTestRule.onNodeWithTag("auditorium_seat_A2_3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Persona actual: Elena Torres", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_cancel_clear_friend_button").performClick()
    }

    @Test
    fun `friend seat can be re-added to an existing or new family group from long press dialog`() {
        val existingGroups = AuditoriumConfig.availableFamilyGroups(
            seatGroups = mapOf("A1_10" to SeatGroupInfo("grp_gomez", "Familia Gómez")),
            waitingGuests = listOf(
                WaitingGuest("w1", "Hijo Gómez", SeatStatus.FRIENDS, 1L, "grp_gomez", "Familia Gómez"),
                WaitingGuest("w2", "Ana Ruiz", SeatStatus.VISIT, 2L, "grp_ruiz", "Familia Ruiz")
            )
        )
        assertEquals(2, existingGroups.size)

        // Matching label reuses existing groupId (case/accent-insensitive)
        val matched = AuditoriumConfig.createOrMatchSeatGroup("familia gomez", existingGroups)
        assertEquals("grp_gomez", matched?.groupId)

        // New label generates a new groupId
        val created = AuditoriumConfig.createOrMatchSeatGroup("Familia Vega", existingGroups)
        assertNotNull(created)
        assertTrue(created!!.groupId.startsWith("grp_"))
        assertEquals("Familia Vega", created.groupLabel)

        // Store atomic save
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumSeatStore(context, loadImmediately = true, persistAsync = false)
        store.resetAll(clearWaitingQueue = true)
        store.setSeatStatusWithGroup("B1_1", SeatStatus.FRIENDS, "Pedro Gómez", matched)
        assertEquals("grp_gomez", store.seatGroups.value["B1_1"]?.groupId)
        assertEquals("Familia Gómez", store.seatGroups.value["B1_1"]?.groupLabel)

        // UI flow: open friend seat dialog, pick existing family group chip, and save
        var savedGroup: SeatGroupInfo? = null
        var savedName: String? = null
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf(
                        "A1_10" to SeatStatus.FRIENDS,
                        "B1_1" to SeatStatus.FRIENDS
                    ),
                    seatNames = mapOf(
                        "A1_10" to "Carlos Gómez",
                        "B1_1" to "Pedro Gómez"
                    ),
                    seatGroups = mapOf("A1_10" to SeatGroupInfo("grp_gomez", "Familia Gómez")),
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onSetSeatWithGroup = { _, _, name, group ->
                        savedName = name
                        savedGroup = group
                    },
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_seat_B1_1")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("seat_group_selector").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_group_chip_grp_gomez").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("seat_friend_name_save_button").performScrollTo().performClick()
        assertEquals("Pedro Gómez", savedName)
        assertEquals("grp_gomez", savedGroup?.groupId)
        assertEquals("Familia Gómez", savedGroup?.groupLabel)
    }
}
