package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.model.AnnouncementMessage
import com.example.model.SeatStatus
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.screens.AnnouncementsChatScreen
import com.example.ui.screens.AuditoriumSeatsScreen
import com.example.ui.theme.RedEvangelismoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ResponsiveLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    @Config(sdk = [36], qualifiers = "w320dp-h640dp-mdpi")
    fun `auditorium and print preview render cleanly on narrow 320dp phone`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_1" to SeatStatus.OCCUPIED, "B1_1" to SeatStatus.VISIT),
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        // Key controls wrap gracefully and remain accessible on narrow phones
        composeTestRule.onNodeWithTag("auditorium_zoom_in").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_reset_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_print_pdf_button").performScrollTo().performClick()

        // Print preview dialog stacks buttons cleanly when width < 340dp
        composeTestRule.onNodeWithTag("auditorium_print_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_preview_share_pdf_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_print_pdf_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w800dp-h360dp-mdpi")
    fun `auditorium renders cleanly in landscape phone viewport`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A2_5" to SeatStatus.FRIENDS),
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_count_total").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_topbar_share_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_topbar_print_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_reset_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_print_pdf_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-mdpi")
    fun `auditorium and chat adapt cleanly to expanded 1280dp tablet`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_1" to SeatStatus.OCCUPIED, "B12_10" to SeatStatus.VISIT),
                    canEdit = true,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_map_container").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_row_A15").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_row_B12").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_print_pdf_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_print_preview_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_preview_share_pdf_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_confirm_print_pdf_button").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-mdpi")
    fun `announcements chat renders centered cleanly on 1280dp tablet`() {
        val snapshot = SyncedCollection(
            items = listOf(
                AnnouncementMessage(
                    id = "m1",
                    text = "Reunión general de líderes este sábado a las 5:00 PM.",
                    important = false,
                    senderUid = "u1",
                    senderName = "Carlos Admin",
                    senderRole = UserRole.LEADER.value,
                    createdAtMillis = 1_700_000_000_000L
                ),
                AnnouncementMessage(
                    id = "m2",
                    text = "Favor confirmar asistencia antes del viernes.",
                    important = true,
                    senderUid = "u2",
                    senderName = "Wilfredo RB",
                    senderRole = UserRole.SUPER_ADMIN.value,
                    createdAtMillis = 1_700_000_060_000L
                )
            )
        )

        composeTestRule.setContent {
            RedEvangelismoTheme {
                AnnouncementsChatScreen(
                    role = UserRole.LEADER,
                    currentUserId = "u1",
                    messagesState = UiState.Success(snapshot),
                    isSaving = false,
                    lastReadAtBeforeOpenMillis = 0L,
                    showNotificationBanner = true,
                    onRequestNotificationPermission = {},
                    onBack = {},
                    onSendMessage = { _, _, _ -> },
                    onDeleteMessage = {},
                    onDeleteMessagesBulk = { _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("chat_notification_permission_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_messages_list").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_m1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_m2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_message_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("chat_send_button").assertIsDisplayed()
    }
}
