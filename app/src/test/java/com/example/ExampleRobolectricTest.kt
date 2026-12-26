package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.EvangelismRepository
import com.example.model.AuthorizedEmail
import com.example.model.Decision
import com.example.model.DecisionDraft
import com.example.model.EVENT_SEMILLA_HOGAR
import com.example.model.Semilla
import com.example.model.SyncedCollection
import com.example.model.UiState
import com.example.model.UserRole
import com.example.ui.components.LegalDocumentTab
import com.example.ui.components.LegalPolicyDialog
import com.example.ui.screens.DecisionDetailScreen
import com.example.ui.screens.FollowUpListScreen
import com.example.ui.screens.QuickRegisterScreen
import com.example.ui.screens.TeamManagementScreen
import com.example.ui.theme.RedEvangelismoTheme
import com.example.util.WhatsAppHelper
import com.example.model.DecisionFilters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createComposeRule()

  @Test
  fun `read app_name from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("CAPES JUDA", appName)
    assertTrue(appName.length <= 30)
  }

  @Test
  fun `uninvited gmail is not super admin and cannot escalate role`() {
    assertNotEquals("ahuachago@gmail.com", EvangelismRepository.SUPER_ADMIN_EMAIL)
    assertEquals(UserRole.MEMBER, UserRole.fromRaw(null))
    assertFalse(UserRole.MEMBER.isAdminOrAbove)
  }

  @Test
  fun `quick register save button stays visible above keyboard height and submits`() {
    var submittedDraft: DecisionDraft? = null

    composeTestRule.setContent {
      RedEvangelismoTheme {
        // Simulates remaining viewport height above an open on-screen keyboard
        Box(modifier = Modifier.width(380.dp).height(360.dp)) {
          QuickRegisterScreen(
            isSaving = false,
            onSubmitDecision = { draft, onSuccess ->
              submittedDraft = draft
              onSuccess("dec_test")
            },
            onViewDecision = {}
          )
        }
      }
    }

    composeTestRule.onNodeWithTag("save_decision_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("decision_name_input").performTextInput("Juan Pérez")
    composeTestRule.onNodeWithTag("decision_phone_input").performTextInput("5512345678")
    composeTestRule.onNodeWithTag("save_decision_button").assertIsDisplayed().performClick()

    assertNotNull(submittedDraft)
    assertEquals("Juan Pérez", submittedDraft?.fullName)
    composeTestRule.onNodeWithTag("decision_success_dialog").assertIsDisplayed()
  }

  @Test
  fun `legal policy dialog switches tabs and triggers account deletion confirmation`() {
    var deleteTriggered = false

    composeTestRule.setContent {
      RedEvangelismoTheme {
        LegalPolicyDialog(
          initialTab = LegalDocumentTab.TERMS,
          canDeleteAccountInApp = true,
          isSuperAdmin = false,
          onDeleteMyAccount = { deleteTriggered = true },
          onDismiss = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("legal_policy_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("legal_tab_privacy").performClick()
    composeTestRule.onNodeWithTag("legal_tab_deletion").performClick()
    composeTestRule.onNodeWithTag("delete_own_account_button").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("confirm_delete_own_account_button").assertIsDisplayed().performClick()

    assertTrue(deleteTriggered)
  }

  @Test
  fun `admin deactivating or deleting own account shows centered loss of access warning dialog`() {
    var deactivatedCalled = false
    var removedCalled = false
    val adminInvite = AuthorizedEmail(
      email = "admin.lider@gmail.com",
      name = "Carlos Líder",
      role = UserRole.LEADER.value,
      active = true
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        TeamManagementScreen(
          currentRole = UserRole.LEADER,
          currentUserEmail = "admin.lider@gmail.com",
          authorizedEmailsState = UiState.Success(listOf(adminInvite)),
          teamUsersState = UiState.Success(emptyList()),
          isSaving = false,
          onInviteMember = { _, _, _, _, _ -> },
          onUpdateAccess = { _, _, active, _ -> if (!active) deactivatedCalled = true },
          onRemoveAccess = { _, _ -> removedCalled = true }
        )
      }
    }

    // Pressing Deactivate switch opens centered warning dialog before mutating state
    composeTestRule.onNodeWithTag("toggle_member_active_admin.lider@gmail.com").performClick()
    composeTestRule.onNodeWithTag("confirm_deactivate_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("perderás el acceso", substring = true).assertIsDisplayed()
    assertFalse(deactivatedCalled)
    composeTestRule.onNodeWithTag("confirm_deactivate_button").performClick()
    assertTrue(deactivatedCalled)

    // Pressing Delete icon opens centered warning dialog before revoking access
    composeTestRule.onNodeWithTag("delete_member_admin.lider@gmail.com").performClick()
    composeTestRule.onNodeWithTag("confirm_delete_member_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithText("perderás el acceso", substring = true).assertIsDisplayed()
    assertFalse(removedCalled)
    composeTestRule.onNodeWithTag("confirm_delete_member_button").performClick()
    assertTrue(removedCalled)
  }

  @Test
  fun `admin cannot change own role but can change collaborator role`() {
    var roleChangedEmail: String? = null
    var roleChangedTo: UserRole? = null

    val adminInvite = AuthorizedEmail(
      email = "admin.lider@gmail.com",
      name = "Carlos Líder",
      role = UserRole.LEADER.value,
      active = true
    )
    val collaboratorInvite = AuthorizedEmail(
      email = "ana.colab@gmail.com",
      name = "Ana Colaboradora",
      role = UserRole.MEMBER.value,
      active = true
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        TeamManagementScreen(
          currentRole = UserRole.LEADER,
          currentUserEmail = "admin.lider@gmail.com",
          authorizedEmailsState = UiState.Success(listOf(adminInvite, collaboratorInvite)),
          teamUsersState = UiState.Success(emptyList()),
          isSaving = false,
          onInviteMember = { _, _, _, _, _ -> },
          onUpdateAccess = { invite, role, _, _ ->
            roleChangedEmail = invite.email
            roleChangedTo = role
          },
          onRemoveAccess = { _, _ -> }
        )
      }
    }

    // Admin's own role chips must be disabled with security note
    composeTestRule.onNodeWithTag("role_chip_member_admin.lider@gmail.com").assertIsNotEnabled()
    composeTestRule.onNodeWithTag("role_chip_leader_admin.lider@gmail.com").assertIsNotEnabled()
    composeTestRule.onNodeWithText("Por seguridad no puedes cambiar tu propio rol.").assertIsDisplayed()

    // Collaborator's role chips remain enabled and trigger role change
    composeTestRule.onNodeWithTag("role_chip_leader_ana.colab@gmail.com")
      .performScrollTo()
      .assertIsDisplayed()
      .assertIsEnabled()
      .performClick()

    assertEquals("ana.colab@gmail.com", roleChangedEmail)
    assertEquals(UserRole.LEADER, roleChangedTo)
  }

  @Test
  fun `whatsapp helper normalizes numbers and opens composer from detail and list`() {
    assertEquals("525512345678", WhatsAppHelper.normalizePhoneForWhatsApp("+52 55-1234-5678"))
    assertEquals("50371234567", WhatsAppHelper.normalizePhoneForWhatsApp("00503 (7123)-4567"))
    assertNull(WhatsAppHelper.normalizePhoneForWhatsApp("12345"))

    val sampleDecision = Decision(
      id = "dec_wa_1",
      fullName = "María López",
      phone = "+52 55 9876 5432",
      eventOrService = "Culto Domingo"
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        FollowUpListScreen(
          role = UserRole.MEMBER,
          decisionsState = UiState.Success(SyncedCollection(listOf(sampleDecision))),
          filters = DecisionFilters(),
          teamMembers = emptyList(),
          onSearchChange = {},
          onSelectMemberTab = {},
          onTypeFilterChange = {},
          onStatusFilterChange = {},
          onVolunteerFilterChange = {},
          onClearFilters = {},
          onDecisionClick = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("list_whatsapp_button_dec_wa_1")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.onNodeWithTag("whatsapp_composer_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("whatsapp_template_prayer").performClick()
    composeTestRule.onNodeWithText("Seguimos orando por ti", substring = true).assertIsDisplayed()
  }

  @Test
  fun `detail screen displays whatsapp button and opens composer`() {
    val sampleDecision = Decision(
      id = "dec_wa_2",
      fullName = "Pedro Gómez",
      phone = "5512345678",
      eventOrService = "Campaña"
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        DecisionDetailScreen(
          decisionState = UiState.Success(sampleDecision),
          role = UserRole.LEADER,
          currentUserId = "uid_1",
          teamMembers = emptyList(),
          isSaving = false,
          onBack = {},
          onStatusChange = { _, _ -> },
          onUpdateDetails = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
          onAddNote = { _, _, _ -> },
          onDeleteNote = { _, _ -> },
          onAssignMember = { _, _ -> },
          onDeleteDecision = { _, _, _, _ -> }
        )
      }
    }

    composeTestRule.onNodeWithTag("whatsapp_person_button")
      .assertIsDisplayed()
      .performClick()
    composeTestRule.onNodeWithTag("whatsapp_composer_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_send_whatsapp_button").assertIsDisplayed()
  }

  @Test
  fun `follow up screen opens advanced filters and filtered report dialog`() {
    var updatedFilters: DecisionFilters? = null
    val sampleDecisions = listOf(
      Decision(
        id = "dec_f1",
        fullName = "Sofía Joven",
        phone = "5511112222",
        ageRange = "Joven (13-25)",
        eventOrService = "Culto Domingo AM",
        assignedToUid = null,
        assignedToName = null,
        registeredAtMillis = System.currentTimeMillis()
      ),
      Decision(
        id = "dec_f2",
        fullName = "Mateo Mayor",
        phone = "5599998888",
        ageRange = "Mayor (60+)",
        eventOrService = "Evangelismo Calle",
        assignedToUid = "u_admin",
        assignedToName = "Líder",
        registeredAtMillis = System.currentTimeMillis()
      )
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        FollowUpListScreen(
          role = UserRole.LEADER,
          decisionsState = UiState.Success(SyncedCollection(sampleDecisions)),
          filters = DecisionFilters(),
          teamMembers = listOf(com.example.model.UserProfile(id = "u_admin", name = "Líder")),
          unfilteredDecisions = sampleDecisions,
          availableEvents = listOf("Culto Domingo AM", "Evangelismo Calle"),
          onSearchChange = {},
          onSelectMemberTab = {},
          onTypeFilterChange = {},
          onStatusFilterChange = {},
          onVolunteerFilterChange = {},
          onFiltersChange = { updatedFilters = it },
          onClearFilters = {},
          onDecisionClick = {}
        )
      }
    }

    // Open advanced filter sheet and pick "Este mes", age "Joven (13-25)", and "Sin encargado"
    composeTestRule.onNodeWithTag("open_filters_button").performClick()
    composeTestRule.onNodeWithTag("followup_filter_sheet").assertIsDisplayed()
    composeTestRule.onNodeWithTag("filter_date_this_month").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("filter_age_Joven (13-25)").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("filter_assignee_unassigned").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("filter_apply_button").performClick()

    assertNotNull(updatedFilters)
    assertEquals(com.example.model.DatePeriodPreset.THIS_MONTH, updatedFilters?.datePeriod)
    assertTrue("Joven (13-25)" in updatedFilters?.selectedAgeRanges.orEmpty())
    assertEquals(com.example.model.AssigneeFilterMode.UNASSIGNED, updatedFilters?.assigneeMode)

    // Open filtered report dialog
    composeTestRule.onNodeWithTag("open_report_button").performClick()
    composeTestRule.onNodeWithTag("followup_report_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("report_export_csv_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("report_share_button").assertIsDisplayed()
  }

  @Test
  fun `follow up screen toggles cards vs list view with weekly color groups and quick period filters`() {
    var updatedFilters: DecisionFilters? = null
    val now = System.currentTimeMillis()
    val dayMs = 86_400_000L
    val sampleDecisions = listOf(
      Decision(
        id = "dec_w1",
        fullName = "Ana Semana",
        phone = "5511110001",
        eventOrService = "Culto Domingo",
        registeredAtMillis = now - 2L * dayMs
      ),
      Decision(
        id = "dec_w2",
        fullName = "Luis Quincena",
        phone = "5511110002",
        eventOrService = "Semilla / Hogar",
        registeredAtMillis = now - 10L * dayMs
      ),
      Decision(
        id = "dec_w3",
        fullName = "Elena Mes",
        phone = "5511110003",
        eventOrService = "Evangelismo Calle",
        registeredAtMillis = now - 22L * dayMs
      )
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        FollowUpListScreen(
          role = UserRole.LEADER,
          decisionsState = UiState.Success(SyncedCollection(sampleDecisions)),
          filters = DecisionFilters(),
          teamMembers = emptyList(),
          unfilteredDecisions = sampleDecisions,
          onSearchChange = {},
          onSelectMemberTab = {},
          onTypeFilterChange = {},
          onStatusFilterChange = {},
          onVolunteerFilterChange = {},
          onFiltersChange = { updatedFilters = it },
          onClearFilters = {},
          onDecisionClick = {}
        )
      }
    }

    // Default presentation is Cards (Tarjetas)
    composeTestRule.onNodeWithTag("followup_cards_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("decision_card_dec_w1").assertIsDisplayed()

    // Switch to List (Lista) presentation grouped by weekly color cohorts
    composeTestRule.onNodeWithTag("view_mode_list").performClick()
    composeTestRule.onNodeWithTag("followup_compact_list").assertIsDisplayed()
    composeTestRule.onNodeWithTag("recency_group_header_last_week").assertIsDisplayed()
    composeTestRule.onNodeWithTag("decision_list_row_dec_w1").assertIsDisplayed()

    // Quick recency filter pills update datePeriod
    composeTestRule.onNodeWithTag("recency_filter_last_fortnight").performClick()
    assertEquals(com.example.model.DatePeriodPreset.LAST_15_DAYS, updatedFilters?.datePeriod)

    composeTestRule.onNodeWithTag("recency_filter_last_month").performClick()
    assertEquals(com.example.model.DatePeriodPreset.LAST_30_DAYS, updatedFilters?.datePeriod)

    // Switch back to Cards (Tarjetas)
    composeTestRule.onNodeWithTag("view_mode_cards").performClick()
    composeTestRule.onNodeWithTag("followup_cards_list").assertIsDisplayed()
  }

  @Test
  fun `team management displays admin phone and whatsapp actions and edits contact`() {
    var savedEmail: String? = null
    var savedPhone: String? = null
    var savedWhatsapp: String? = null

    val adminInvite = AuthorizedEmail(
      email = "otro.admin@gmail.com",
      name = "Sofía Admin",
      role = UserRole.LEADER.value,
      active = true,
      phone = "+52 55 2233 4455",
      whatsapp = "525599887766"
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        TeamManagementScreen(
          currentRole = UserRole.LEADER,
          currentUserEmail = "mi.admin@gmail.com",
          authorizedEmailsState = UiState.Success(listOf(adminInvite)),
          teamUsersState = UiState.Success(emptyList()),
          isSaving = false,
          onInviteMember = { _, _, _, _, _ -> },
          onUpdateAccess = { _, _, _, _ -> },
          onRemoveAccess = { _, _ -> },
          onUpdateMemberProfile = { emailKey, _, phone, whatsapp, _, _, _, onDone ->
            savedEmail = emailKey
            savedPhone = phone
            savedWhatsapp = whatsapp
            onDone()
          }
        )
      }
    }

    composeTestRule.onNodeWithTag("call_member_otro.admin@gmail.com").assertIsDisplayed()
    composeTestRule.onNodeWithTag("whatsapp_member_otro.admin@gmail.com").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_member_contact_otro.admin@gmail.com").performClick()

    composeTestRule.onNodeWithTag("edit_member_contact_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_member_pick_photo_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("edit_member_phone_input").performTextInput("1")
    composeTestRule.onNodeWithTag("confirm_edit_member_contact_button").performClick()

    assertEquals("otro.admin@gmail.com", savedEmail)
    assertEquals("+52 55 2233 44551", savedPhone)
    assertEquals("525599887766", savedWhatsapp)
  }

  @Test
  fun `quick register sets semilla to none when event is not semilla hogar`() {
    val ledSemilla = Semilla(
      id = "sem_1",
      name = "Casa Luz",
      zone = "Atiquizaya",
      latitude = 13.977,
      longitude = -89.754,
      leaderUid = "leader_1",
      active = true
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        QuickRegisterScreen(
          isSaving = false,
          semillas = listOf(ledSemilla),
          defaultSemillaId = ledSemilla.id,
          onSubmitDecision = { _, _ -> },
          onViewDecision = {}
        )
      }
    }

    // Por defecto inicia en "Culto Domingo" -> debe estar en "Ninguna"
    composeTestRule.onNodeWithTag("register_semilla_chip_none").performScrollTo().assertIsSelected()
    composeTestRule.onNodeWithTag("register_semilla_chip_sem_1").assertIsNotSelected()

    // Al seleccionar "Semilla / Hogar" -> selecciona por defecto la semilla del líder
    composeTestRule.onNodeWithText(EVENT_SEMILLA_HOGAR).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("register_semilla_chip_sem_1").performScrollTo().assertIsSelected()
    composeTestRule.onNodeWithTag("register_semilla_chip_none").assertIsNotSelected()

    // Al cambiar a otro culto distinto a "Semilla / Hogar" -> vuelve a "Ninguna"
    composeTestRule.onNodeWithText("Culto Martes").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("register_semilla_chip_none").performScrollTo().assertIsSelected()
    composeTestRule.onNodeWithTag("register_semilla_chip_sem_1").assertIsNotSelected()
  }

  @Test
  fun `member without admin permission sees warning and cannot save semilla hogar event`() {
    var submittedDraft: DecisionDraft? = null

    composeTestRule.setContent {
      RedEvangelismoTheme {
        QuickRegisterScreen(
          isSaving = false,
          semillas = emptyList(),
          userRole = UserRole.MEMBER,
          hasAdminSemillaPermission = false,
          onSubmitDecision = { draft, onSuccess ->
            submittedDraft = draft
            onSuccess("dec_ok")
          },
          onViewDecision = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("decision_name_input").performTextInput("Carlos Culto")
    composeTestRule.onNodeWithTag("decision_phone_input").performTextInput("71234567")
    // En "Culto Domingo" sí puede guardar
    composeTestRule.onNodeWithTag("save_decision_button").assertIsEnabled()

    // Al seleccionar "Semilla / Hogar" aparece el aviso y se bloquea el botón Guardar
    composeTestRule.onNodeWithText(EVENT_SEMILLA_HOGAR).performScrollTo().performClick()
    composeTestRule.onNodeWithTag("semilla_permission_warning").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("save_decision_button").assertIsNotEnabled()

    // Al volver a "Culto Martes" desaparece el aviso y puede registrar normalmente
    composeTestRule.onNodeWithText("Culto Martes").performScrollTo().performClick()
    composeTestRule.onNodeWithTag("save_decision_button").assertIsEnabled().performClick()
    assertNotNull(submittedDraft)
    assertEquals("Culto Martes", submittedDraft?.eventOrService)
    assertNull(submittedDraft?.semillaId)
  }

  @Test
  fun `admin can toggle semilla permission switch for collaborator in team management`() {
    var toggledEmail: String? = null
    var toggledAllowed: Boolean? = null

    val collaboratorInvite = AuthorizedEmail(
      email = "ana.colab@gmail.com",
      name = "Ana Colaboradora",
      role = UserRole.MEMBER.value,
      active = true,
      canRegisterInSemilla = false
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        TeamManagementScreen(
          currentRole = UserRole.LEADER,
          currentUserEmail = "admin.lider@gmail.com",
          authorizedEmailsState = UiState.Success(listOf(collaboratorInvite)),
          teamUsersState = UiState.Success(emptyList()),
          isSaving = false,
          onInviteMember = { _, _, _, _, _ -> },
          onUpdateAccess = { _, _, _, _ -> },
          onRemoveAccess = { _, _ -> },
          onUpdateSemillaPermission = { invite, allowed, _ ->
            toggledEmail = invite.email
            toggledAllowed = allowed
          }
        )
      }
    }

    composeTestRule.onNodeWithTag("toggle_semilla_permission_ana.colab@gmail.com")
      .performScrollTo()
      .assertIsDisplayed()
      .performClick()

    assertEquals("ana.colab@gmail.com", toggledEmail)
    assertEquals(true, toggledAllowed)
  }

  @Test
  fun `announcement unread counter ignores own messages and counts newer foreign messages`() {
    val messages = listOf(
      com.example.model.AnnouncementMessage(
        id = "m1",
        text = "Antiguo",
        senderUid = "other_1",
        createdAtMillis = 1000L
      ),
      com.example.model.AnnouncementMessage(
        id = "m2",
        text = "Mío nuevo",
        senderUid = "me",
        createdAtMillis = 5000L
      ),
      com.example.model.AnnouncementMessage(
        id = "m3",
        text = "Nuevo 1",
        senderUid = "other_1",
        createdAtMillis = 6000L
      ),
      com.example.model.AnnouncementMessage(
        id = "m4",
        text = "Nuevo 2",
        senderUid = "other_2",
        createdAtMillis = 7000L
      )
    )

    assertEquals(2, com.example.model.AnnouncementUnreadCounter.countUnread(messages, "me", 2000L))
    assertEquals(0, com.example.model.AnnouncementUnreadCounter.countUnread(messages, "me", 7000L))
    assertEquals(7000L, com.example.model.AnnouncementUnreadCounter.latestTimestampMillis(messages))
  }

  @Test
  fun `announcements chat allows sending highlighted announcements and admin delete`() {
    var sentText: String? = null
    var sentImportant: Boolean? = null
    var deletedId: String? = null

    val sampleMessages = listOf(
      com.example.model.AnnouncementMessage(
        id = "msg_1",
        text = "Reunión de líderes este viernes",
        important = true,
        senderUid = "other_uid",
        senderName = "Carlos Admin",
        senderRole = UserRole.LEADER.value,
        createdAtMillis = System.currentTimeMillis() - 10_000L
      )
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        com.example.ui.screens.AnnouncementsChatScreen(
          role = UserRole.LEADER,
          currentUserId = "admin_me",
          messagesState = UiState.Success(SyncedCollection(sampleMessages)),
          isSaving = false,
          lastReadAtBeforeOpenMillis = System.currentTimeMillis() - 60_000L,
          showNotificationBanner = false,
          onRequestNotificationPermission = {},
          onBack = {},
          onSendMessage = { text, important, onSent ->
            sentText = text
            sentImportant = important
            onSent()
          },
          onDeleteMessage = { deletedId = it },
          onDeleteMessagesBulk = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("chat_unread_divider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("chat_toggle_announcement_chip").performClick()
    composeTestRule.onNodeWithTag("chat_message_input").performTextInput("Oración 6 AM")
    composeTestRule.onNodeWithTag("chat_send_button").performClick()
    assertEquals("Oración 6 AM", sentText)
    assertEquals(true, sentImportant)

    composeTestRule.onNodeWithTag("delete_chat_message_msg_1").performClick()
    composeTestRule.onNodeWithTag("delete_chat_message_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("confirm_delete_chat_message_button").performClick()
    assertEquals("msg_1", deletedId)
  }

  @Test
  fun `announcements chat hides delete controls for semilla leader`() {
    val sampleMessages = listOf(
      com.example.model.AnnouncementMessage(
        id = "msg_2",
        text = "Aviso importante",
        important = false,
        senderUid = "other_uid",
        senderName = "Wilfredo RB",
        senderRole = UserRole.SUPER_ADMIN.value,
        createdAtMillis = System.currentTimeMillis()
      )
    )

    composeTestRule.setContent {
      RedEvangelismoTheme {
        com.example.ui.screens.AnnouncementsChatScreen(
          role = UserRole.SEMILLA_LEADER,
          currentUserId = "leader_1",
          messagesState = UiState.Success(SyncedCollection(sampleMessages)),
          isSaving = false,
          lastReadAtBeforeOpenMillis = 0L,
          showNotificationBanner = true,
          onRequestNotificationPermission = {},
          onBack = {},
          onSendMessage = { _, _, _ -> },
          onDeleteMessage = {},
          onDeleteMessagesBulk = {}
        )
      }
    }

    composeTestRule.onNodeWithTag("chat_notification_permission_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("delete_chat_message_msg_2").assertDoesNotExist()
    composeTestRule.onNodeWithTag("chat_cleanup_menu_button").assertDoesNotExist()
  }
}


