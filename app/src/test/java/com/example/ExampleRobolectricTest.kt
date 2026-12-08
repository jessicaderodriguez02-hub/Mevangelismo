package com.example

import android.content.Context
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.EvangelismRepository
import com.example.model.DecisionDraft
import com.example.model.UserRole
import com.example.ui.components.LegalDocumentTab
import com.example.ui.components.LegalPolicyDialog
import com.example.ui.screens.QuickRegisterScreen
import com.example.ui.theme.RedEvangelismoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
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
    assertEquals("Red Evangelismo", appName)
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
}
