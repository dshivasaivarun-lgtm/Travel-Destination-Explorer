package com.pes.travelexplorer.ui.social

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.pes.travelexplorer.data.model.ReviewFormData
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ReviewFormScreenTest {

    @get:Rule
    val compose = createComposeRule()

    private var submitted = 0
    private var latest = ReviewFormData()

    private fun show() {
        compose.setContent {
            var data by remember { mutableStateOf(ReviewFormData()) }
            ReviewFormScreen("Goa", "STATE", data, false, null, { data = it; latest = it }, { submitted++ }, {})
        }
    }

    @Test
    fun emptyFormShowsMessagesAndDoesNotSubmit() {
        show()
        compose.onNodeWithText("Publish").performClick()
        compose.onNodeWithText("Choose a rating from 1 to 5 stars.").assertIsDisplayed()
        assertEquals(0, submitted)
    }

    @Test
    fun completeFormSubmitsOnceWithSeveralTips() {
        show()
        compose.onNodeWithContentDescription("4 stars").performClick()
        compose.onNodeWithText("Title").performScrollTo().performTextInput("Lovely")
        compose.onNodeWithText("Your review").performScrollTo().performTextInput("A lovely long trip")
        compose.onNodeWithText("Travel tips").performScrollTo().performClick()
        compose.onNodeWithText("Add a tip").performScrollTo().performClick()
        compose.onNodeWithText("Add a tip").performScrollTo().performClick()
        compose.onNodeWithText("Publish").performClick()
        assertEquals(2, latest.recommendations.tips.size)
        assertEquals(1, submitted)
    }
}
