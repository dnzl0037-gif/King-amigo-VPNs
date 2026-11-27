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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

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
