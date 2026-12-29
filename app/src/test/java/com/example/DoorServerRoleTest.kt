package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.model.AuthorizedEmail
import com.example.model.SeatStatus
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.UserRole
import com.example.model.WaitingGuest
import com.example.ui.components.CreateTeamMemberDialog
import com.example.ui.screens.AuditoriumSeatsScreen
import com.example.ui.screens.TeamManagementScreen
import com.example.ui.theme.RedEvangelismoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DoorServerRoleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `UserRole parses door_server and aliases correctly`() {
        assertEquals(UserRole.DOOR_SERVER, UserRole.fromRaw("door_server"))
        assertEquals(UserRole.DOOR_SERVER, UserRole.fromRaw("DOOR_SERVER"))
        assertEquals(UserRole.DOOR_SERVER, UserRole.fromRaw("servidor_puerta"))
        assertEquals(UserRole.DOOR_SERVER, UserRole.fromRaw("puerta"))
        assertEquals("Servidor en puerta", UserRole.DOOR_SERVER.labelEs)
        assertTrue(UserRole.DOOR_SERVER.isDoorServer)
        assertFalse(UserRole.DOOR_SERVER.isAdminOrAbove)
        assertFalse(UserRole.DOOR_SERVER.canDeleteOwnDecisions)
    }

    @Test
    fun `AuditoriumSeatsScreen launches directly in door mode for door server with sign out and without back button`() {
        var signedOut = false
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_1" to SeatStatus.FRIENDS),
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = false,
                    canRegisterQueue = true,
                    startInDoorMode = true,
                    canUseDoorMode = true,
                    canSendToFollowUp = false,
                    isDoorServerRole = true,
                    showBackButton = false,
                    onSignOut = { signedOut = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("door_only_mode_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_sign_out_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_back_button").assertIsNotDisplayed()

        // Exit to full map and verify back button returns to reception mode + readonly banner shows
        composeTestRule.onNodeWithTag("exit_door_mode_button").performClick()
        composeTestRule.onNodeWithTag("door_only_mode_view").assertIsNotDisplayed()
        composeTestRule.onNodeWithTag("auditorium_readonly_banner").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("door_open_checkin_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_back_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_back_button").performClick()
        composeTestRule.onNodeWithTag("door_only_mode_view").assertIsDisplayed()

        composeTestRule.onNodeWithTag("auditorium_sign_out_button").performClick()
        assertTrue(signedOut)
    }

    @Test
    fun `Door server without auditorium permission can register friends and visits but cannot assign seats`() {
        val guests = mutableStateListOf<WaitingGuest>()
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = emptyMap(),
                    waitingGuests = guests,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = false,
                    canRegisterQueue = true,
                    startInDoorMode = true,
                    canUseDoorMode = true,
                    canSendToFollowUp = false,
                    isDoorServerRole = true,
                    showBackButton = false,
                    onAddWaitingGuest = { name, status ->
                        guests.add(WaitingGuest(id = "g_${guests.size + 1}", name = name, status = status))
                        true
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("door_mode_type_visit").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("door_mode_name_input").performScrollTo().performTextInput("Sofía López")
        composeTestRule.onNodeWithTag("door_mode_add_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, guests.size)
        assertEquals("Sofía López", guests.first().name)
        assertEquals(SeatStatus.VISIT, guests.first().status)

        composeTestRule.onNodeWithText("Sofía López").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("door_only_assign_guest_g_1").assertDoesNotExist()
    }

    @Test
    fun `Door server with admin auditorium permission can assign seats from door mode`() {
        val guests = listOf(WaitingGuest(id = "g_1", name = "Mateo Cruz", status = SeatStatus.FRIENDS))
        var startedAssignGuestId: String? = null
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = emptyMap(),
                    waitingGuests = guests,
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = true,
                    canRegisterQueue = true,
                    startInDoorMode = true,
                    canUseDoorMode = true,
                    canSendToFollowUp = false,
                    isDoorServerRole = true,
                    showBackButton = false,
                    onAssignWaitingGuest = { gid, _ -> startedAssignGuestId = gid }
                )
            }
        }

        composeTestRule.onNodeWithTag("door_only_assign_guest_g_1")
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(null, startedAssignGuestId)
    }

    @Test
    fun `AuditoriumSeatsScreen hides door mode toggle when collaborator lacks permission`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = emptyMap(),
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = false,
                    startInDoorMode = false,
                    canUseDoorMode = false
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_door_mode_toggle_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("door_only_mode_view").assertDoesNotExist()
    }

    @Test
    fun `TeamManagementScreen shows door server chip and door mode permission toggle for collaborators`() {
        var changedRole: UserRole? = null
        var toggledDoorMode: Boolean? = null
        val collaborator = AuthorizedEmail(
            id = "colab@gmail.com",
            email = "colab@gmail.com",
            name = "Carlos Pérez",
            role = UserRole.MEMBER.value,
            active = true,
            canAccessDoorMode = false
        )

        composeTestRule.setContent {
            RedEvangelismoTheme {
                TeamManagementScreen(
                    currentRole = UserRole.LEADER,
                    currentUserEmail = "admin@gmail.com",
                    authorizedEmailsState = UiState.Success(listOf(collaborator)),
                    teamUsersState = UiState.Success(
                        listOf(
                            UserProfile(
                                id = "uid_colab",
                                name = "Carlos Pérez",
                                email = "colab@gmail.com",
                                role = UserRole.MEMBER.value,
                                active = true
                            )
                        )
                    ),
                    isSaving = false,
                    onInviteMember = { _, _, _, _, _ -> },
                    onUpdateAccess = { _, role, _, _ -> changedRole = role },
                    onRemoveAccess = { _, _ -> },
                    onUpdateDoorModePermission = { _, allowed, _ -> toggledDoorMode = allowed }
                )
            }
        }

        composeTestRule.onNodeWithTag("role_chip_door_server_colab@gmail.com").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_door_mode_permission_colab@gmail.com").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_door_mode_permission_colab@gmail.com").performClick()
        assertEquals(true, toggledDoorMode)

        composeTestRule.onNodeWithTag("role_chip_door_server_colab@gmail.com").performClick()
        assertEquals(UserRole.DOOR_SERVER, changedRole)
    }

    @Test
    fun `TeamManagementScreen allows admin to grant auditorium editing permission to door_server`() {
        var toggledAuditorium: Boolean? = null
        val doorServer = AuthorizedEmail(
            id = "puerta@gmail.com",
            email = "puerta@gmail.com",
            name = "Servidor Puerta",
            role = UserRole.DOOR_SERVER.value,
            active = true,
            canEditAuditorium = false
        )

        composeTestRule.setContent {
            RedEvangelismoTheme {
                TeamManagementScreen(
                    currentRole = UserRole.LEADER,
                    currentUserEmail = "admin@gmail.com",
                    authorizedEmailsState = UiState.Success(listOf(doorServer)),
                    teamUsersState = UiState.Success(
                        listOf(
                            UserProfile(
                                id = "uid_door",
                                name = "Servidor Puerta",
                                email = "puerta@gmail.com",
                                role = UserRole.DOOR_SERVER.value,
                                active = true
                            )
                        )
                    ),
                    isSaving = false,
                    onInviteMember = { _, _, _, _, _ -> },
                    onUpdateAccess = { _, _, _, _ -> },
                    onRemoveAccess = { _, _ -> },
                    onUpdateAuditoriumPermission = { _, allowed, _ -> toggledAuditorium = allowed }
                )
            }
        }

        composeTestRule.onNodeWithTag("toggle_auditorium_permission_puerta@gmail.com").assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_auditorium_permission_puerta@gmail.com").performClick()
        assertEquals(true, toggledAuditorium)
    }

    @Test
    fun `CreateTeamMemberDialog allows selecting Servidor en puerta role`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                CreateTeamMemberDialog(
                    isSaving = false,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("role_option_door_server")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithText("Servidor en puerta").assertIsDisplayed()
    }

    @Test
    fun `Revoking auditorium permission shows centered notification dialog`() {
        var canEditState by mutableStateOf(true)
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = emptyMap(),
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = canEditState,
                    isAdmin = false
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_permission_revoked_dialog").assertDoesNotExist()

        composeTestRule.runOnUiThread {
            canEditState = false
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("auditorium_permission_revoked_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithText("No cuentas con los permisos para modificar el auditorio.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_permission_revoked_ok_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_permission_revoked_dialog").assertDoesNotExist()
    }

    @Test
    fun `Non-admin cannot see save service history options in history or reset dialogs`() {
        composeTestRule.setContent {
            RedEvangelismoTheme {
                AuditoriumSeatsScreen(
                    seatStatuses = mapOf("A1_1" to SeatStatus.OCCUPIED),
                    onCycleSeat = {},
                    onSetRowStatus = { _, _ -> },
                    onCycleRow = {},
                    onResetAll = {},
                    onBack = {},
                    canEdit = true,
                    isAdmin = false
                )
            }
        }

        composeTestRule.onNodeWithTag("auditorium_history_button").performClick()
        composeTestRule.onNodeWithTag("auditorium_history_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("history_save_snapshot_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("history_snapshot_title_input").assertDoesNotExist()
        composeTestRule.onNodeWithText("Cerrar").performClick()

        composeTestRule.onNodeWithTag("auditorium_reset_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("auditorium_reset_confirm_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("auditorium_save_and_reset_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("auditorium_confirm_reset_button").assertIsDisplayed()
    }
}
