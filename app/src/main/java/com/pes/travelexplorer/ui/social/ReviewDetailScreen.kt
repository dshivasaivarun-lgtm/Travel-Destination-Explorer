package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.firebase.firestore.FirebaseFirestoreException
import com.pes.travelexplorer.data.model.CommentsOn
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold

private const val CLOCK_MARGIN_MS = 5 * 60_000L

/** One review and its comments, opened from the Feed, a destination or a notification. */
@Composable
fun ReviewDetailScreen(reviewId: String, onBack: () -> Unit) {
    val repository = remember { SocialRepository() }
    var review by remember { mutableStateOf<DestinationReview?>(null) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var attempt by remember { mutableIntStateOf(0) }

    val comments: CommentsViewModel = viewModel(key = "comments_$reviewId") { CommentsViewModel(CommentsOn.Review, reviewId) }
    val discussion by comments.state.collectAsState()

    LaunchedEffect(reviewId, attempt) {
        loading = true
        failed = false
        repository.getReview(reviewId).fold(
            onSuccess = {
                review = it
                // A review written again for the same place gets the same id, so comments on the
                // earlier one are left out. The margin allows for clocks that differ.
                if (it != null) comments.load(since = it.createdAt - CLOCK_MARGIN_MS)
            },
            // A refused read means it is gone or no longer visible.
            onFailure = {
                failed = (it as? FirebaseFirestoreException)?.code != FirebaseFirestoreException.Code.PERMISSION_DENIED
            }
        )
        loading = false
    }

    Scaffold(
        topBar = { ExploTopBar(title = "Review", onBack = onBack) },
        bottomBar = {
            if (review != null && !loading) {
                CommentInput(
                    draft = comments.draft,
                    onDraftChange = { comments.draft = it },
                    replyingTo = comments.replyingTo,
                    onCancelReply = { comments.reply(null) },
                    sending = discussion.sending,
                    onSend = comments::send
                )
            }
        }
    ) { padding ->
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
            else -> LazyColumn(
                modifier = modifier,
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
            ) {
                item(key = "review") { ExploCard(Modifier.fillMaxWidth()) {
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
                        ReviewRecommendationsBlock(shown.recommendations, startExpanded = true)
                    }
                } }
                commentItems(
                    on = CommentsOn.Review,
                    itemId = reviewId,
                    state = discussion,
                    currentUid = comments.currentUid,
                    onReply = comments::reply,
                    onDelete = comments::delete,
                    onRetry = { comments.load() }
                )
            }
        }
    }
}
