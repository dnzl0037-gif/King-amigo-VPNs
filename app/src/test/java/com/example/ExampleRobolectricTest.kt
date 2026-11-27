package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.PlatformSettings
import com.example.data.model.UiState
import com.example.domain.FormatRegistry
import com.example.ui.screens.HomeScreen
import com.example.ui.theme.KingAmigoTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun `main activity launches safely without crashing`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        composeTestRule.waitForIdle()
        val activity = controller.get()
        assertTrue(!activity.isFinishing)
        if (FirebaseApp.getApps(context).isNotEmpty()) {
            composeTestRule.onNodeWithText("KING AMIGO VPNS").assertIsDisplayed()
            composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        } else {
            composeTestRule.onNodeWithTag("offline_firebase_notice").assertIsDisplayed()
        }
    }

    @Test
    fun `offline setup screen renders notice and decodes configs locally`() {
        composeTestRule.setContent {
            KingAmigoTheme {
                com.example.ui.screens.OfflineSetupScreen(onRetryFirebaseInit = {})
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_firebase_notice").assertIsDisplayed()
        composeTestRule.onNodeWithTag("offline_inspector_input")
            .performTextInput("vless://11111111-1111-1111-1111-111111111111@vpn.example.com:443#TestNode")
        composeTestRule.onNodeWithTag("offline_inspect_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("offline_result_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("vpn.example.com").assertIsDisplayed()
    }

    @Test
    fun `main activity launches auth screen cleanly when firebase is initialized`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(
                context,
                FirebaseOptions.Builder()
                    .setApplicationId("1:321939409654:android:e2ff0cdea0c87f6af77ad7")
                    .setApiKey("AIzaSyTestKeyForRobolectricVerificationOnly")
                    .setProjectId("gen-lang-client-0678927405")
                    .build()
            )
        }

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        composeTestRule.waitForIdle()
        val activity = controller.get()
        assertTrue(!activity.isFinishing)
        composeTestRule.onNodeWithText("KING AMIGO VPNS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `read string from context matches King Amigo VPNs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("King Amigo VPNs", appName)
    }

    @Test
    fun `home screen renders hero, registry counters, and primary actions`() {
        val registry = FormatRegistry.mergedRegistry(emptyList())
        composeTestRule.setContent {
            KingAmigoTheme {
                HomeScreen(
                    settings = PlatformSettings(),
                    approvedState = UiState.Success(emptyList()),
                    announcements = emptyList(),
                    formats = registry,
                    onSearchSubmit = {},
                    onBrowseClick = {},
                    onUploadClick = {},
                    onConfigClick = {}
                )
            }
        }

        composeTestRule.onNodeWithText("KING AMIGO VPNS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_search_input").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_browse_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_upload_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `firebase applet config database id resource is present`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        assertTrue(dbId.isNotBlank())
    }
}
