package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.PostAudience
import com.pes.travelexplorer.data.model.ProfileVisibility
import com.pes.travelexplorer.data.model.countryName
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold

/** A review in the Feed. The place and its rating lead, which sets it apart from a post. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReviewCard(review: DestinationReview, onClick: () -> Unit) {
    ExploCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Column(Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExploAvatar(emoji = review.authorAvatarEmoji, size = 40.dp)
                Column(Modifier.weight(1f)) {
                    Text(
                        review.authorName.ifBlank { "Traveler" },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "@${review.authorUsername.ifBlank { "traveler" }} • ${android.text.format.DateFormat.format("MMM dd, yyyy", review.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                // A private account's reviews are shared with its friends.
                VisibilityBadge(
                    if (review.authorVisibility == ProfileVisibility.PUBLIC) PostAudience.PUBLIC else PostAudience.FRIENDS
                )
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = RatingGold.copy(alpha = 0.12f),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(Modifier.padding(Dimens.SpaceMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                    val country = remember(review.destinationId, review.destinationType) { review.countryName() }
                    val type = review.destinationType.lowercase().replaceFirstChar { it.uppercase() }
                    Text(
                        review.destinationName.ifBlank { "Unknown destination" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        listOfNotNull(type.ifBlank { null }, country?.takeIf { it != review.destinationName }).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(Modifier.semantics(mergeDescendants = true) { contentDescription = "Rated ${review.rating} of 5" }) {
                        (1..5).forEach {
                            Icon(
                                if (it <= review.rating) Icons.Default.Star else Icons.Default.StarBorder,
                                contentDescription = null,
                                tint = RatingGold,
                                modifier = Modifier.size(Dimens.IconSm)
                            )
                        }
                    }
                }
            }

            if (review.title.isNotBlank()) {
                Text(review.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(review.reviewText, style = MaterialTheme.typography.bodyMedium, maxLines = 4, overflow = TextOverflow.Ellipsis)

            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                RecommendationTag(Icons.Default.Hotel, review.recommendations.stays.size, "stay", "stays")
                RecommendationTag(Icons.Default.Restaurant, review.recommendations.restaurants.size, "restaurant", "restaurants")
                RecommendationTag(Icons.Default.Lightbulb, review.recommendations.tips.size, "tip", "tips")
            }

            Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceLg), verticalAlignment = Alignment.CenterVertically) {
                LikeButton(
                    itemId = review.reviewId,
                    likeCount = review.likeCount,
                    isLiked = { isReviewLiked(review.reviewId) },
                    setLiked = { if (it) likeReview(review.reviewId) else unlikeReview(review.reviewId) }
                )
                PostCount(Icons.Default.ChatBubbleOutline, review.commentCount, "comments")
            }
        }
    }
}

@Composable
private fun RecommendationTag(icon: ImageVector, count: Int, one: String, many: String) {
    if (count == 0) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.small) {
        Row(
            Modifier.padding(horizontal = Dimens.SpaceSm, vertical = Dimens.SpaceXs),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
            Text("$count ${if (count == 1) one else many}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
