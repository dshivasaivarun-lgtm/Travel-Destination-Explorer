package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.google.firebase.firestore.FirebaseFirestoreException
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold

/** One review on its own page, opened from a notification. */
@Composable
fun ReviewDetailScreen(reviewId: String, onBack: () -> Unit) {
    val repository = remember { SocialRepository() }
    var review by remember { mutableStateOf<DestinationReview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    LaunchedEffect(reviewId, attempt) {
        loading = true
        failed = false
        repository.getReview(reviewId).fold(
            onSuccess = { review = it },
            // A refused read means it is gone or no longer visible.
            onFailure = {
                failed = (it as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.PERMISSION_DENIED
            }
        )
        loading = false
    }

    Scaffold(topBar = { ExploTopBar(title = "Review", onBack = onBack) }) { padding ->
        val modifier = Modifier.fillMaxSize().padding(padding)
        val shown = review
        when {
            loading -> ExploSkeletonList(
                modifier = modifier.padding(Dimens.ScreenPadding),
                rows = 2,
                description = "Loading review"
            )
            failed -> ExploErrorState(
                title = "Couldn't load the review.",
                message = "Please check your internet connection and try again.",
                modifier = modifier,
                onRetry = { attempt++ }
            )
            shown == null -> ExploEmptyState(
                icon = Icons.Default.SearchOff,
                title = "Review not found.",
                message = "It may have been removed, or you may not have access to it.",
                modifier = modifier
            )
            else -> Column(modifier.verticalScroll(rememberScrollState()).padding(Dimens.ScreenPadding)) {
                ExploCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                        Text(shown.destinationName, style = MaterialTheme.typography.titleLarge)
                        Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "${shown.rating} of 5 stars" }) {
                            (1..5).forEach {
                                Icon(
                                    if (it <= shown.rating) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    tint = RatingGold,
                                    modifier = Modifier.size(Dimens.IconMd)
                                )
                            }
                        }
                        Text(shown.title, style = MaterialTheme.typography.titleMedium)
                        Text(shown.reviewText, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "By ${shown.authorName.ifBlank { "Traveler" }} · ${shown.likeCount} likes",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        ReviewRecommendationsBlock(shown.recommendations)
                    }
                }
            }
        }
    }
}
