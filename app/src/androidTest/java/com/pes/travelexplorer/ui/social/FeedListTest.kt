package com.pes.travelexplorer.ui.social

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class FeedListTest {
    @get:Rule
    val compose = createComposeRule()

    private var refreshes = 0

    private fun show(state: FeedListState<String>, shown: List<String> = state.items, signedOut: Boolean = false) =
        compose.setContent {
            FeedList(
                state = state, shown = shown, key = { it }, filters = remember { FeedFilters(query = if (shown.size < state.items.size) "x" else "") },
                noun = "reviews", signedOut = signedOut, onRefresh = { refreshes++ }, onLoadMore = {}, onOpenProfile = {},
                header = {}, empty = { Text("Nothing yet") }
            ) { Text(it) }
        }

    @Test
    fun tabsSwitch() {
        compose.setContent {
            var tab by remember { mutableStateOf(FeedTab.Posts) }
            FeedTabs(tab) { tab = it }
            Text("Showing $tab")
        }
        compose.onNodeWithText("Reviews").performClick()
        compose.onNodeWithText("Showing Reviews").assertIsDisplayed()
    }

    @Test
    fun loadingIsAnnounced() {
        show(FeedListState(loading = true))
        compose.onNodeWithContentDescription("Loading reviews").assertIsDisplayed()
    }

    @Test
    fun emptyAndFailedLookDifferentAndRetryWorks() {
        show(FeedListState(failed = true))
        compose.onNodeWithText("Nothing yet").assertDoesNotExist()
        compose.onNodeWithText("Retry").performClick()
        assertEquals(1, refreshes)
    }

    @Test
    fun emptyFeedSaysSo() {
        show(FeedListState())
        compose.onNodeWithText("Nothing yet").assertIsDisplayed()
    }

    @Test
    fun noMatchesOffersToLookFurther() {
        show(FeedListState(items = listOf("Goa"), hasMore = true), shown = emptyList())
        compose.onNodeWithText("No matches in the latest 1 reviews.").assertIsDisplayed()
        compose.onNodeWithText("Search older reviews").assertIsDisplayed()
    }

    @Test
    fun guestsAreAskedToSignIn() {
        show(FeedListState(loading = true), signedOut = true)
        compose.onNodeWithText("Sign in to see reviews.").assertIsDisplayed()
    }
}
