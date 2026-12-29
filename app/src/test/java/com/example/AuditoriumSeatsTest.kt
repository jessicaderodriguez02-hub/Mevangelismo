package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import java.io.File
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.AuditoriumSeatStore
import com.example.model.AuditoriumConfig
import com.example.model.AuditoriumSide
import com.example.model.AuthorizedEmail
import com.example.model.SeatStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.WaitingGuest
import com.example.ui.screens.AuditoriumSeatsScreen
import com.example.ui.screens.TeamManagementScreen
import com.example.ui.screens.applyAuditoriumPinchZoom
import com.example.ui.theme.RedEvangelismoTheme
import com.example.util.AuditoriumPdfPrinter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuditoriumSeatsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `auditorium config defines exact A1-A15 and B1-B12 layout totaling 270 seats`() {
        assertEquals((1..15).map { "A$it" }, AuditoriumConfig.SIDE_A_ROWS)
        assertEquals((1..12).map { "B$it" }, AuditoriumConfig.SIDE_B_ROWS)

        val sideA = AuditoriumConfig.buildRows(AuditoriumSide.A, emptyMap())
        val sideB = AuditoriumConfig.buildRows(AuditoriumSide.B, emptyMap())
        assertEquals(15, sideA.size)
        assertEquals(12, sideB.size)
        assertTrue(sideA.all { it.seats.size == 10 })
        assertTrue(sideB.all { it.seats.size == 10 })
        assertEquals(150, sideA.sumOf { it.seats.size })
        assertEquals(120, sideB.sumOf { it.seats.size })
        assertEquals((10 downTo 1).toList(), sideA.first().seats.map { it.seatNumber })
        assertEquals((1..10).toList(), sideB.first().seats.map { it.seatNumber })
        assertEquals(270, AuditoriumConfig.TOTAL_SEATS)

        val summary = AuditoriumConfig.calculateSummary(emptyMap())
        assertEquals(270, summary.total)
        assertEquals(270, summary.available)
        assertEquals(0, summary.occupied)
        assertEquals(0, summary.reservedFriends)
        assertEquals(0, summary.visits)
    }

    @Test
    fun `pinch zoom clamps cleanly between 1x and 3x`() {
        assertEquals(1f, applyAuditoriumPinchZoom(1f, 0.5f), 0.001f)
        assertEquals(1.5f, applyAuditoriumPinchZoom(1f, 1.5f), 0.001f)
        assertEquals(3f, applyAuditoriumPinchZoom(2f, 2.5f), 0.001f)
        assertEquals(1.25f, applyAuditoriumPinchZoom(2.5f, 0.5f), 0.001f)
    }

    @Test
    fun `seat cycling row actions and json round trip work accurately`() {
        var state = emptyMap<String, SeatStatus>()
        val targetId = AuditoriumConfig.seatId("A2", 4)

        // AVAILABLE -> OCCUPIED -> FRIENDS -> VISIT -> AVAILABLE
        state = AuditoriumConfig.cycleSeat(state, targetId)
        assertEquals(SeatStatus.OCCUPIED, state[targetId])
        state = AuditoriumConfig.cycleSeat(state, targetId)
        assertEquals(SeatStatus.FRIENDS, state[targetId])
        state = AuditoriumConfig.cycleSeat(state, targetId)
        assertEquals(SeatStatus.VISIT, state[targetId])
        state = AuditoriumConfig.cycleSeat(state, targetId)
        assertEquals(null, state[targetId])

        // Row bulk set & cycle on B3 and A15
        state = AuditoriumConfig.setRowStatus(state, "B3", SeatStatus.OCCUPIED)
        assertEquals(10, AuditoriumConfig.calculateSummary(state).occupied)
        state = AuditoriumConfig.cycleRowStatus(state, "B3")
        assertEquals(10, AuditoriumConfig.calculateSummary(state).reservedFriends)
        state = AuditoriumConfig.cycleRowStatus(state, "B3")
        assertEquals(10, AuditoriumConfig.calculateSummary(state).visits)
        state = AuditoriumConfig.cycleRowStatus(state, "B3")
        assertEquals(270, AuditoriumConfig.calculateSummary(state).available)

        state = AuditoriumConfig.setRowStatus(state, "A15", SeatStatus.VISIT)
        assertEquals(10, AuditoriumConfig.calculateSummary(state).visits)

        // JSON persistence round trip
        val json = AuditoriumConfig.serializeToJson(state)
        val restored = AuditoriumConfig.deserializeFromJson(json)
        assertEquals(state, restored)

        // Invalid JSON falls back cleanly
        assertTrue(AuditoriumConfig.deserializeFromJson("{not-valid").isEmpty())
    }

    @Test
    fun `seat store persists immediately across instances`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = AuditoriumSeatStore(context)
        store1.resetAll()
        store1.cycleSeat("A1_1")
        store1.setRowStatus("B2", SeatStatus.FRIENDS)
        store1.setRowStatus("A15", SeatStatus.VISIT)

        val store2 = AuditoriumSeatStore(context)
        val summary = AuditoriumConfig.calculateSummary(store2.seatStatuses.value)
        assertEquals(270, summary.total)
        assertEquals(1, summary.occupied)
        assertEquals(10, summary.reservedFriends)
        assertEquals(10, summary.visits)
        assertEquals(249, summary.available)

        store2.resetAll()
    }

    @Test
    fun `auditorium screen renders four states updates counters resets and shares pdf`() {
        composeTestRule.setContent {
            var statuses by remember { mutableStateOf(emptyMap<String, SeatStatus>()) }
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    onCycleSeat = { id -> statuses = AuditoriumConfig.cycleSeat(statuses, id) },
                    onSetRowStatus = { row, status -> statuses = AuditoriumConfig.setRowStatus(statuses, row, status) },
                    onCycleRow = { row -> statuses = AuditoriumConfig.cycleRowStatus(statuses, row) },
                    onResetAll = { statuses = emptyMap() },
                    onBack = {}
                )
            }
        }

        // Initial summary counters show 270
        composeTestRule.onNode(
            hasText("270") and hasAnyAncestor(hasTestTag("auditorium_count_total")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("270") and hasAnyAncestor(hasTestTag("auditorium_count_available")),
            useUnmergedTree = true
        ).assertExists()

        // Verify A15 and B12 exist, and B13 does not
        composeTestRule.onNodeWithTag("auditorium_row_A15").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_row_B12").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_row_B13").assertDoesNotExist()

        // Tap seat A1_1 twice: Available -> Occupied -> Friends
        composeTestRule.onNodeWithTag("auditorium_seat_A1_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_A1_1").performClick()

        // Tap row label B3 to mark entire row Occupied (10 seats)
        composeTestRule.onNodeWithTag("auditorium_row_B3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_row_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("row_action_occupied").performClick()

        // Tap row label A15 to mark entire row Visita (10 seats)
        composeTestRule.onNodeWithTag("auditorium_row_A15").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_row_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("row_action_visit").performClick()

        // Verify counters updated: 270 - 1 - 10 - 10 = 249 available, 10 occupied, 1 friends, 10 visits
        composeTestRule.onNode(
            hasText("249") and hasAnyAncestor(hasTestTag("auditorium_count_available")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("10") and hasAnyAncestor(hasTestTag("auditorium_count_occupied")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_reserved")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("10") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()

        // Verify direct print & share actions in top bar and bottom bar
        composeTestRule.onNodeWithTag("auditorium_topbar_share_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_topbar_print_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_share_pdf_button").performScrollTo().assertIsDisplayed()

        // Open Print/PDF preview modal and verify both Share PDF and Print/PDF buttons exist
        composeTestRule.onNodeWithTag("auditorium_print_pdf_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_print_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_preview_share_pdf_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_print_pdf_button").assertIsDisplayed()
        composeTestRule.onNode(hasText("Cancelar")).performClick()

        // Verify FileProvider configuration and ACTION_SEND PDF share intent including Visitas
        val context = ApplicationProvider.getApplicationContext<Context>()
        val cacheDir = File(context.cacheDir, AuditoriumPdfPrinter.SHARED_PDF_DIR).apply { mkdirs() }
        val dummyPdf = File(cacheDir, AuditoriumPdfPrinter.SHARED_PDF_FILENAME).apply {
            writeBytes("%PDF-1.4\n%test".toByteArray())
        }
        val shareIntent = AuditoriumPdfPrinter.buildSharePdfIntent(
            context = context,
            pdfFile = dummyPdf,
            seatStatuses = mapOf(
                "A1_1" to SeatStatus.FRIENDS,
                "B3_2" to SeatStatus.OCCUPIED,
                "A15_1" to SeatStatus.VISIT
            ),
            churchName = "CAPES JUDA",
            seatNames = mapOf(
                "A1_1" to "María López",
                "A15_1" to "Carlos Mendoza"
            ),
            waitingGuests = listOf(
                WaitingGuest(id = "wg_1", name = "Elena Cruz", status = SeatStatus.VISIT)
            )
        )
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("application/pdf", shareIntent.type)
        assertTrue((shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
        val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            shareIntent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            shareIntent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
        assertEquals("content", streamUri?.scheme)
        assertTrue(streamUri?.authority?.endsWith(".fileprovider") == true)
        val shareBody = shareIntent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        assertTrue(shareBody.contains("Total: 270"))
        assertTrue(shareBody.contains("Visitas: 1"))
        assertTrue(shareBody.contains("Amigos identificados (1):"))
        assertTrue(shareBody.contains("A1-1: María López"))
        assertTrue(shareBody.contains("Visitas identificadas (1):"))
        assertTrue(shareBody.contains("A15-1: Carlos Mendoza"))
        assertTrue(shareBody.contains("En espera en puerta (1):"))
        assertTrue(shareBody.contains("[Visita] Elena Cruz"))
        dummyPdf.delete()

        // Open custom Reset confirmation modal and confirm reset
        composeTestRule.onNodeWithTag("auditorium_reset_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_reset_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_reset_button").performClick()

        // Verify counters restored to 270 available / 0 occupied / 0 friends / 0 visits
        composeTestRule.onNode(
            hasText("270") and hasAnyAncestor(hasTestTag("auditorium_count_available")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("0") and hasAnyAncestor(hasTestTag("auditorium_count_occupied")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("0") and hasAnyAncestor(hasTestTag("auditorium_count_reserved")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("0") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
    }

    @Test
    fun `read only auditorium mode blocks edits hides reset and keeps share print enabled`() {
        var cycleCalls = 0
        var rowCalls = 0
        var resetCalls = 0

        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_1" to SeatStatus.OCCUPIED),
                    canEdit = false,
                    updatedByName = "Carlos Admin",
                    onCycleSeat = { cycleCalls++ },
                    onSetRowStatus = { _, _ -> rowCalls++ },
                    onCycleRow = { rowCalls++ },
                    onResetAll = { resetCalls++ },
                    onBack = {}
                )
            }
        }

        // Read-only banner visible and reset controls hidden
        composeTestRule.onNodeWithTag("auditorium_readonly_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_reset_button").assertDoesNotExist()
        composeTestRule.onNode(hasText("Reiniciar mapa")).assertDoesNotExist()

        // Tapping or long-pressing seats or row labels does not trigger edit callbacks or dialogs
        composeTestRule.onNodeWithTag("auditorium_seat_A1_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_A1_1").performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("auditorium_row_B3").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_row_action_dialog").assertDoesNotExist()
        assertEquals(0, cycleCalls)
        assertEquals(0, rowCalls)
        assertEquals(0, resetCalls)

        // Share and Print/Download PDF remain visible and enabled for all roles
        composeTestRule.onNodeWithTag("auditorium_topbar_share_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_topbar_print_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_share_pdf_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_print_pdf_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_print_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_preview_share_pdf_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_print_pdf_button").assertIsDisplayed()
    }

    @Test
    fun `team management shows auditorium edit toggle only for non admins and invokes callback`() {
        val toggled = mutableListOf<Pair<String, Boolean>>()
        val invites = listOf(
            AuthorizedEmail(
                id = "lider.semilla@gmail.com",
                email = "lider.semilla@gmail.com",
                name = "Daniel Semilla",
                role = UserRole.SEMILLA_LEADER.value,
                active = true,
                canEditAuditorium = false
            ),
            AuthorizedEmail(
                id = "colab@gmail.com",
                email = "colab@gmail.com",
                name = "Ana Colaboradora",
                role = UserRole.MEMBER.value,
                active = true,
                canEditAuditorium = true
            ),
            AuthorizedEmail(
                id = "admin@gmail.com",
                email = "admin@gmail.com",
                name = "Carlos Admin",
                role = UserRole.LEADER.value,
                active = true,
                canEditAuditorium = false
            )
        )
        val users = listOf(
            UserProfile(id = "uid_sem", email = "lider.semilla@gmail.com", name = "Daniel Semilla", role = UserRole.SEMILLA_LEADER.value),
            UserProfile(id = "uid_mem", email = "colab@gmail.com", name = "Ana Colaboradora", role = UserRole.MEMBER.value),
            UserProfile(id = "uid_adm", email = "admin@gmail.com", name = "Carlos Admin", role = UserRole.LEADER.value)
        )

        composeTestRule.setContent {
            RedEvangelismoTheme {
                TeamManagementScreen(
                    currentRole = UserRole.LEADER,
                    currentUserEmail = "admin@gmail.com",
                    authorizedEmailsState = UiState.Success(invites),
                    teamUsersState = UiState.Success(users),
                    isSaving = false,
                    onInviteMember = { _, _, _, _, _ -> },
                    onUpdateAccess = { _, _, _, _ -> },
                    onRemoveAccess = { _, _ -> },
                    onUpdateAuditoriumPermission = { invite, allowed, _ ->
                        toggled.add(invite.email to allowed)
                    }
                )
            }
        }

        // Toggle shown for Semilla Leader and Member, hidden for Admin
        composeTestRule.onNodeWithTag("toggle_auditorium_permission_lider.semilla@gmail.com")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("authorized_member_card_colab@gmail.com"))
        composeTestRule.onNodeWithTag("toggle_auditorium_permission_colab@gmail.com")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        composeTestRule.onNodeWithTag("toggle_auditorium_permission_admin@gmail.com")
            .assertDoesNotExist()

        assertTrue(toggled.contains("lider.semilla@gmail.com" to true))
        assertTrue(toggled.contains("colab@gmail.com" to false))
        assertFalse(toggled.any { it.first == "admin@gmail.com" })
    }

    @Test
    fun `long press opens color picker dialog and tap cycling still works`() {
        composeTestRule.setContent {
            var statuses by remember { mutableStateOf(emptyMap<String, SeatStatus>()) }
            var names by remember { mutableStateOf(emptyMap<String, String>()) }
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    seatNames = names,
                    canEdit = true,
                    onCycleSeat = { id ->
                        val previous = statuses
                        statuses = AuditoriumConfig.cycleSeat(previous, id)
                        names = AuditoriumConfig.pruneNamesOnStatusChange(previous, statuses, names)
                    },
                    onSetSeatStatus = { id, status, friendName ->
                        val prevStatus = statuses[id] ?: SeatStatus.AVAILABLE
                        statuses = AuditoriumConfig.setSeatStatus(statuses, id, status)
                        val updated = names.toMutableMap()
                        if (status.supportsGuestName) {
                            if (friendName != null) {
                                val clean = AuditoriumConfig.sanitizeFriendName(friendName)
                                if (clean != null) {
                                    updated[id] = clean
                                } else {
                                    updated.remove(id)
                                }
                            } else if (prevStatus != status) {
                                updated.remove(id)
                            }
                        } else {
                            updated.remove(id)
                        }
                        names = AuditoriumConfig.pruneNames(statuses, updated)
                    },
                    onSetRowStatus = { row, status ->
                        val previous = statuses
                        statuses = AuditoriumConfig.setRowStatus(previous, row, status)
                        names = AuditoriumConfig.pruneNamesOnStatusChange(previous, statuses, names)
                    },
                    onCycleRow = { row ->
                        val previous = statuses
                        statuses = AuditoriumConfig.cycleRowStatus(previous, row)
                        names = AuditoriumConfig.pruneNamesOnStatusChange(previous, statuses, names)
                    },
                    onResetAll = {
                        statuses = emptyMap()
                        names = emptyMap()
                    },
                    onBack = {}
                )
            }
        }

        // Long-press seat A2_5 -> choose Visita (Morado) -> purple name editor appears inline
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_action_available").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_action_occupied").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_action_friends").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_action_visit").performClick()
        composeTestRule.onNodeWithTag("seat_visit_name_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_visit_name_input").performTextInput("Carlos Mendoza")
        composeTestRule.onNodeWithTag("seat_visit_name_save_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertDoesNotExist()

        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_named_visits_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("visit_seat_chip_A2_5").assertIsDisplayed()
        composeTestRule.onNodeWithText("A2-5 · Carlos Mendoza").assertExists()

        // Short tap on named purple Visita chair asks for confirmation and warns name will be deleted
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Visita actual: Carlos Mendoza").assertExists()
        composeTestRule.onNodeWithTag("auditorium_cancel_clear_friend_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertDoesNotExist()
        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_named_visits_card").performScrollTo().assertIsDisplayed()

        // Confirm clears the visit name and cycles VISIT -> AVAILABLE
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_named_visits_card").assertDoesNotExist()
        composeTestRule.onNode(
            hasText("270") and hasAnyAncestor(hasTestTag("auditorium_count_available")),
            useUnmergedTree = true
        ).assertExists()

        // Long-press again -> choose Amigos (Verde) -> name editor appears inline
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5")
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_action_friends").performClick()
        composeTestRule.onNodeWithTag("seat_friend_name_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_friend_name_input").performTextInput("María López")
        composeTestRule.onNodeWithTag("seat_friend_name_save_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertDoesNotExist()

        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_reserved")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNode(
            hasText("0") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_named_friends_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("friend_seat_chip_A2_5").assertIsDisplayed()
        composeTestRule.onNodeWithText("A2-5 · María López").assertExists()

        // Short tap on named green chair asks for confirmation and warns guest name will be deleted
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Invitado actual: María López").assertExists()

        // Cancel keeps the seat green and preserves the guest name
        composeTestRule.onNodeWithTag("auditorium_cancel_clear_friend_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertDoesNotExist()
        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_reserved")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_named_friends_card").performScrollTo().assertIsDisplayed()

        // Short tap again and confirm -> changes FRIENDS -> VISIT and clears name
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_button").performClick()
        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_named_friends_card").assertDoesNotExist()

        // Single tap still cycles VISIT -> AVAILABLE without confirmation
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertDoesNotExist()
        composeTestRule.onNode(
            hasText("270") and hasAnyAncestor(hasTestTag("auditorium_count_available")),
            useUnmergedTree = true
        ).assertExists()

        // Unnamed green chair cycles directly without showing confirmation dialog
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performClick() // AVAILABLE -> OCCUPIED
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performClick() // OCCUPIED -> FRIENDS (no name)
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performClick() // FRIENDS -> VISIT directly
        composeTestRule.onNodeWithTag("auditorium_confirm_clear_friend_dialog").assertDoesNotExist()
        composeTestRule.onNode(
            hasText("1") and hasAnyAncestor(hasTestTag("auditorium_count_visits")),
            useUnmergedTree = true
        ).assertExists()
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performClick() // VISIT -> AVAILABLE

        // Direct store helper persists setSeatStatus and friend names
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = AuditoriumSeatStore(context)
        store.resetAll()
        store.setSeatStatus("B4_3", SeatStatus.VISIT)
        assertEquals(SeatStatus.VISIT, store.seatStatuses.value["B4_3"])
        store.setSeatStatus("B4_3", SeatStatus.FRIENDS, "Carlos Ruiz")
        assertEquals("Carlos Ruiz", store.seatNames.value["B4_3"])
        store.setSeatStatus("B4_3", SeatStatus.AVAILABLE)
        assertEquals(null, store.seatStatuses.value["B4_3"])
        assertEquals(null, store.seatNames.value["B4_3"])
    }

    @Test
    fun `friend names serialize prune on status change and persist across store instances`() {
        val longName = "  " + "Alejandro ".repeat(6) + "  "
        val sanitized = AuditoriumConfig.sanitizeFriendName(longName)
        assertEquals(AuditoriumConfig.MAX_FRIEND_NAME_LENGTH, sanitized?.length)
        assertEquals("Juan.", AuditoriumConfig.shortFriendLabel("Juancho Morales", 5))
        assertEquals("Ana", AuditoriumConfig.shortFriendLabel("Ana Pérez", 6))

        val statuses = mapOf(
            "A2_5" to SeatStatus.FRIENDS,
            "A4_2" to SeatStatus.VISIT,
            "B1_2" to SeatStatus.OCCUPIED
        )
        val rawNames = mapOf(
            "A2_5" to "  María   López  ",
            "A4_2" to "  Carlos   Mendoza ",
            "B1_2" to "  Pedro   Salas ",
            "B1_3" to "Should Be Pruned"
        )
        val json = AuditoriumConfig.serializeStateToJson(statuses, rawNames)
        val restored = AuditoriumConfig.deserializeStateFromJson(json)
        assertEquals(statuses, restored.seatStatuses)
        assertEquals(
            mapOf(
                "A2_5" to "María López",
                "A4_2" to "Carlos Mendoza",
                "B1_2" to "Pedro Salas"
            ),
            restored.seatNames
        )
        assertEquals(1, AuditoriumConfig.namedFriendsList(restored.seatStatuses, restored.seatNames).size)
        assertEquals(1, AuditoriumConfig.namedVisitsList(restored.seatStatuses, restored.seatNames).size)

        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = AuditoriumSeatStore(context)
        store1.resetAll()
        store1.setSeatStatus("A3_4", SeatStatus.FRIENDS, "Sofía Torres")
        store1.setGuestName("A5_2", SeatStatus.VISIT, "Luis Vargas")
        store1.setSeatStatus("B2_1", SeatStatus.FRIENDS, "Pedro Gómez")
        store1.cycleSeat("B2_1") // FRIENDS -> VISIT clears name
        store1.setSeatStatus("B4_6", SeatStatus.VISIT, "Elena Cruz")
        store1.cycleSeat("B4_6") // VISIT -> AVAILABLE clears name

        val store2 = AuditoriumSeatStore(context)
        assertEquals(mapOf("A3_4" to "Sofía Torres", "A5_2" to "Luis Vargas"), store2.seatNames.value)
        assertEquals(SeatStatus.VISIT, store2.seatStatuses.value["B2_1"])
        assertEquals(null, store2.seatStatuses.value["B4_6"])
        store2.resetAll()
    }

    @Test
    fun `read only user can inspect named friend and visit chips and chairs without edit controls`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf(
                        "A2_5" to SeatStatus.FRIENDS,
                        "B3_4" to SeatStatus.VISIT
                    ),
                    seatNames = mapOf(
                        "A2_5" to "María López",
                        "B3_4" to "Carlos Mendoza"
                    ),
                    canEdit = false,
                    onCycleSeat = {},
                    onSetSeatStatus = { _, _, _ -> },
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        // Named friends list is visible and tapping chip opens read-only info dialog
        composeTestRule.onNodeWithTag("auditorium_named_friends_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("friend_seat_chip_A2_5").performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("María López").assertExists()
        composeTestRule.onNodeWithTag("seat_friend_name_input").assertDoesNotExist()
        composeTestRule.onNode(hasText("Cerrar")).performClick()

        // Named visits list is visible and tapping chip opens read-only info dialog
        composeTestRule.onNodeWithTag("auditorium_named_visits_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("visit_seat_chip_B3_4").performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Visita (Morado)").assertExists()
        composeTestRule.onNodeWithText("Carlos Mendoza").assertExists()
        composeTestRule.onNodeWithTag("seat_visit_name_input").assertDoesNotExist()
        composeTestRule.onNode(hasText("Cerrar")).performClick()

        // Tapping the green and purple seats directly also opens read-only info dialog
        composeTestRule.onNodeWithTag("auditorium_seat_A2_5").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("María López").assertExists()
        composeTestRule.onNode(hasText("Cerrar")).performClick()

        composeTestRule.onNodeWithTag("auditorium_seat_B3_4").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_info_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("Carlos Mendoza").assertExists()
    }

    @Test
    fun `friends pdf directory paginates cleanly by 66 friends per page`() {
        assertEquals(0, AuditoriumPdfPrinter.friendsPageCount(0))
        assertEquals(1, AuditoriumPdfPrinter.friendsPageCount(2))
        assertEquals(1, AuditoriumPdfPrinter.friendsPageCount(66))
        assertEquals(2, AuditoriumPdfPrinter.friendsPageCount(67))
    }

    @Test
    fun `door waiting queue serializes persists and assigns to seat atomically`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store1 = AuditoriumSeatStore(context)
        store1.resetAll()

        val maria = store1.addWaitingGuest("  María   López ", SeatStatus.FRIENDS)
        val carlos = store1.addWaitingGuest("Carlos Mendoza", SeatStatus.VISIT)
        assertTrue(maria != null && carlos != null)
        assertEquals("María López", maria?.name)
        assertEquals(SeatStatus.FRIENDS, maria?.status)
        assertEquals(SeatStatus.VISIT, carlos?.status)

        // Blank or non-guest statuses are ignored
        assertEquals(null, store1.addWaitingGuest("   ", SeatStatus.FRIENDS))
        assertEquals(null, store1.addWaitingGuest("Alguien", SeatStatus.OCCUPIED))

        // Persists across store instances
        val store2 = AuditoriumSeatStore(context)
        assertEquals(2, store2.waitingGuests.value.size)

        // Assigning moves guest from waiting queue onto the target chair
        val assigned = store2.assignWaitingGuestToSeat(maria!!.id, "A3_2")
        assertEquals("María López", assigned?.name)
        assertEquals(SeatStatus.FRIENDS, store2.seatStatuses.value["A3_2"])
        assertEquals("María López", store2.seatNames.value["A3_2"])
        assertEquals(1, store2.waitingGuests.value.size)
        assertEquals(carlos!!.id, store2.waitingGuests.value.first().id)

        // JSON round trip includes _queue and legacy JSON without _queue stays valid
        val json = AuditoriumConfig.serializeStateToJson(
            store2.seatStatuses.value,
            store2.seatNames.value,
            store2.waitingGuests.value
        )
        val restored = AuditoriumConfig.deserializeStateFromJson(json)
        assertEquals(1, restored.waitingGuests.size)
        assertEquals("Carlos Mendoza", restored.waitingGuests.first().name)
        assertEquals(SeatStatus.VISIT, restored.waitingGuests.first().status)

        val legacy = AuditoriumConfig.deserializeStateFromJson("""{"A1_1":"OCCUPIED"}""")
        assertTrue(legacy.waitingGuests.isEmpty())
        assertEquals(SeatStatus.OCCUPIED, legacy.seatStatuses["A1_1"])

        store2.resetAll(clearWaitingQueue = true)
        assertTrue(store2.waitingGuests.value.isEmpty())
    }

    @Test
    fun `door check in registers guests assigns via map tap handles overwrite and supports long press picker`() {
        var currentQueue = emptyList<WaitingGuest>()
        composeTestRule.setContent {
            var statuses by remember { mutableStateOf(mapOf("B1_1" to SeatStatus.OCCUPIED)) }
            var names by remember { mutableStateOf(emptyMap<String, String>()) }
            var queue by remember { mutableStateOf(emptyList<WaitingGuest>()) }
            currentQueue = queue
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    seatNames = names,
                    waitingGuests = queue,
                    canEdit = true,
                    onCycleSeat = { id -> statuses = AuditoriumConfig.cycleSeat(statuses, id) },
                    onSetSeatStatus = { id, status, name ->
                        statuses = AuditoriumConfig.setSeatStatus(statuses, id, status)
                        names = if (status.supportsGuestName && !name.isNullOrBlank()) {
                            names + (id to name.trim())
                        } else {
                            names - id
                        }
                    },
                    onAddWaitingGuest = { name, status ->
                        val (next, added) = AuditoriumConfig.addWaitingGuest(currentQueue, name, status)
                        if (added != null) {
                            currentQueue = next
                            queue = next
                            true
                        } else {
                            false
                        }
                    },
                    onRemoveWaitingGuest = { guestId ->
                        val next = AuditoriumConfig.removeWaitingGuest(currentQueue, guestId)
                        currentQueue = next
                        queue = next
                    },
                    onAssignWaitingGuest = { guestId, seatId ->
                        val guest = currentQueue.firstOrNull { it.id == guestId } ?: return@AuditoriumSeatsScreen
                        statuses = AuditoriumConfig.setSeatStatus(statuses, seatId, guest.status)
                        names = names + (seatId to guest.name)
                        val next = AuditoriumConfig.removeWaitingGuest(currentQueue, guestId)
                        currentQueue = next
                        queue = next
                    },
                    onSetRowStatus = { row, status -> statuses = AuditoriumConfig.setRowStatus(statuses, row, status) },
                    onCycleRow = { row -> statuses = AuditoriumConfig.cycleRowStatus(statuses, row) },
                    onResetAll = {
                        statuses = emptyMap()
                        names = emptyMap()
                        currentQueue = emptyList()
                        queue = emptyList()
                    },
                    onBack = {}
                )
            }
        }

        // Open door check-in dialog and register a Friend and a Visit
        composeTestRule.onNodeWithTag("door_open_checkin_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("door_checkin_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("door_type_friends").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("door_name_input").performScrollTo().performTextInput("María López")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("door_add_guest_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("door_type_visit").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("door_name_input").performScrollTo().performTextInput("Carlos Mendoza")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("door_add_guest_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        val maria = currentQueue.firstOrNull { it.name == "María López" }
            ?: error("María López not found in queue: $currentQueue")
        val carlos = currentQueue.firstOrNull { it.name == "Carlos Mendoza" }
            ?: error("Carlos Mendoza not found in queue: $currentQueue")

        // Start assigning María from the check-in dialog
        composeTestRule.onNodeWithTag("door_assign_guest_${maria.id}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("door_checkin_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("auditorium_assignment_banner").performScrollTo().assertIsDisplayed()

        // Tapping occupied chair B1_1 asks confirmation before replacing
        composeTestRule.onNodeWithTag("auditorium_seat_B1_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_confirm_overwrite_assign_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_cancel_overwrite_assign_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_assignment_banner").performScrollTo().assertIsDisplayed()

        // Tapping available chair A3_2 assigns María directly and removes her from queue
        composeTestRule.onNodeWithTag("auditorium_seat_A3_2").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_assignment_banner").assertDoesNotExist()
        composeTestRule.onNodeWithTag("friend_seat_chip_A3_2").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("A3-2 · María López").assertExists()
        assertEquals(listOf(carlos.id), currentQueue.map { it.id })

        // Long-press free chair B2_4 -> pick waiting guest Carlos directly from the picker strip
        composeTestRule.onNodeWithTag("auditorium_seat_B2_4")
            .performScrollTo()
            .performTouchInput { longClick() }
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("seat_picker_waiting_${carlos.id}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_seat_action_dialog").assertDoesNotExist()
        composeTestRule.onNodeWithTag("visit_seat_chip_B2_4").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("B2-4 · Carlos Mendoza").assertExists()
        assertTrue(currentQueue.isEmpty())
    }

    @Test
    fun `read only user sees waiting queue names without register button`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = emptyMap(),
                    waitingGuests = listOf(
                        WaitingGuest(id = "wg_10", name = "Lucía Romero", status = SeatStatus.VISIT)
                    ),
                    canEdit = false,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("auditorium_door_queue_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("door_open_checkin_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("waiting_guest_chip_wg_10").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_named_visits_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("unassigned_visit_chip_wg_10").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin asiento asignado · Lucía Romero").assertExists()
    }

    @Test
    fun `unassigned door friends and visits always appear in bottom lists until assigned`() {
        var currentQueue = listOf(
            WaitingGuest(id = "wg_f1", name = "Ana Sofía", status = SeatStatus.FRIENDS),
            WaitingGuest(id = "wg_v1", name = "Pedro Ruiz", status = SeatStatus.VISIT)
        )
        composeTestRule.setContent {
            var statuses by remember { mutableStateOf(emptyMap<String, SeatStatus>()) }
            var names by remember { mutableStateOf(emptyMap<String, String>()) }
            var queue by remember { mutableStateOf(currentQueue) }
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = statuses,
                    seatNames = names,
                    waitingGuests = queue,
                    canEdit = true,
                    onCycleSeat = {},
                    onAssignWaitingGuest = { guestId, seatId ->
                        val guest = currentQueue.firstOrNull { it.id == guestId } ?: return@AuditoriumSeatsScreen
                        statuses = AuditoriumConfig.setSeatStatus(statuses, seatId, guest.status)
                        names = names + (seatId to guest.name)
                        val next = AuditoriumConfig.removeWaitingGuest(currentQueue, guestId)
                        currentQueue = next
                        queue = next
                    },
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        // Both cards appear even when zero seats have been assigned yet
        composeTestRule.onNodeWithTag("auditorium_named_friends_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("unassigned_friend_chip_wg_f1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin asiento asignado · Ana Sofía").assertExists()

        composeTestRule.onNodeWithTag("auditorium_named_visits_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("unassigned_visit_chip_wg_v1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin asiento asignado · Pedro Ruiz").assertExists()

        // Tapping unassigned chip in bottom list starts seat assignment mode
        composeTestRule.onNodeWithTag("unassigned_friend_chip_wg_f1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_assignment_banner").performScrollTo().assertIsDisplayed()

        // Assigning Ana Sofía moves her chip to seat A1-1 and keeps Pedro Ruiz as unassigned
        composeTestRule.onNodeWithTag("auditorium_seat_A1_1").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("unassigned_friend_chip_wg_f1").assertDoesNotExist()
        composeTestRule.onNodeWithTag("friend_seat_chip_A1_1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("A1-1 · Ana Sofía").assertExists()
        composeTestRule.onNodeWithTag("unassigned_visit_chip_wg_v1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Sin asiento asignado · Pedro Ruiz").assertExists()
    }
}
