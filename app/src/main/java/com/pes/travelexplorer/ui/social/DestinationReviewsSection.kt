package com.pes.travelexplorer.ui.social

import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import com.google.gson.Gson
import com.pes.travelexplorer.data.model.ReviewFormData
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.prepared
import com.pes.travelexplorer.data.model.validationError
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader
import kotlinx.coroutines.launch

private val reviewFormSaver = Saver<ReviewFormData?, String>(
    save = { value -> value?.let { Gson().toJson(it) }.orEmpty() },
    restore = { json -> if (json.isEmpty()) null else Gson().fromJson(json, ReviewFormData::class.java) }
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationReviewsSection(
    destinationId: String,
    destinationName: String,
    countryCode: String,
    destinationType: String = "COUNTRY",
    initialOpenReview: Boolean = false,
    onOpenReview: (reviewId: String) -> Unit = {},
    onAddReview: (DestinationReview) -> Unit = {}
) {
    val repository = remember { SocialRepository() }
    val scope = rememberCoroutineScope()
    val currentUid = repository.currentUid

    var reviews by remember { mutableStateOf<List<DestinationReview>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf("Newest") }
    var loadFailed by remember { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }

    fun refreshReviews() {
        if (destinationId.isBlank()) return
        loading = true
        loadFailed = false
        scope.launch {
            repository.getDestinationReviews(destinationId).fold(
                onSuccess = { list ->
                    reviews = list
                    loading = false
                },
                onFailure = {
                    loading = false
                    loadFailed = true
                }
            )
        }
    }

    LaunchedEffect(destinationId) {
        refreshReviews()
    }

    // A null value means the form is closed.
    var form by rememberSaveable(stateSaver = reviewFormSaver) {
        mutableStateOf(if (initialOpenReview) ReviewFormData() else null)
    }
    var original by rememberSaveable(stateSaver = reviewFormSaver) {
        mutableStateOf(if (initialOpenReview) ReviewFormData() else null)
    }
    var submitError by remember { mutableStateOf<String?>(null) }

    // The form belongs to this list item, so keep the item alive while the form is open,
    // even if a resize or rotation moves it off screen.
    val pinnable = LocalPinnableContainer.current
    DisposableEffect(pinnable, form != null) {
        val handle = if (form != null) pinnable?.pin() else null
        onDispose { handle?.release() }
    }

    fun openForm(data: ReviewFormData) {
        notice = null
        submitError = if (currentUid.isNullOrBlank()) "Please sign in to write a review." else null
        original = data
        form = data
    }

    var deletingReviewId by remember { mutableStateOf<String?>(null) }
    var reportingReviewId by remember { mutableStateOf<String?>(null) }
    var reportReason by remember { mutableStateOf("") }

    val totalReviews = reviews.size
    val averageRating = if (totalReviews > 0) reviews.map { it.rating }.average() else 0.0
    val ratingCounts = (1..5).associateWith { star -> reviews.count { it.rating == star } }

    val sortedReviews = remember(reviews, sortBy) {
        when (sortBy) {
            "Highest" -> reviews.sortedByDescending { it.rating }
            "Lowest" -> reviews.sortedBy { it.rating }
            else -> reviews.sortedByDescending { it.createdAt }
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ExploSectionHeader(
                modifier = Modifier.weight(1f),
                title = "Community Reviews",
                subtitle = if (totalReviews == 0) "No reviews yet" else String.format(java.util.Locale.US, "%.1f ★ (%d reviews)", averageRating, totalReviews)
            )

            Button(
                onClick = {
                    openForm(ReviewFormData())
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Write Review")
            }
        }

        notice?.let { SocialMessage(it) }

        DestinationRecommendationsCard(reviews)

        // Rating Summary Card if reviews exist
        if (totalReviews > 0) {
            ExploCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f", averageRating),
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                repeat(5) { i ->
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = if (i < averageRating.toInt()) RatingGold else MaterialTheme.colorScheme.outlineVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text(if (totalReviews == 1) "1 review" else "$totalReviews reviews", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        // Rating distribution bars
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            for (star in 5 downTo 1) {
                                val count = ratingCounts[star] ?: 0
                                val fraction = if (totalReviews > 0) count.toFloat() / totalReviews else 0f
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text("$star★", style = MaterialTheme.typography.labelSmall)
                                    LinearProgressIndicator(
                                        progress = { fraction },
                                        modifier = Modifier.width(90.dp).height(6.dp),
                                        color = RatingGold,
                                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    Text("$count", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sort Filter Chips
        if (totalReviews > 1) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort by:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                listOf("Newest", "Highest", "Lowest").forEach { sortOption ->
                    FilterChip(
                        selected = sortBy == sortOption,
                        onClick = { sortBy = sortOption },
                        label = { Text(sortOption) }
                    )
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        } else if (loadFailed && reviews.isEmpty()) {
            ExploErrorState(
                title = "Couldn't load reviews",
                message = "Check your connection and try again.",
                onRetry = { refreshReviews() }
            )
        } else if (sortedReviews.isEmpty()) {
            ExploCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    openForm(ReviewFormData())
                }
            ) {
                Box(
                    modifier = Modifier.padding(18.dp).fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No reviews yet. Tap here to write the first review!",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sortedReviews.forEach { rev ->
                    val isOwnReview = currentUid != null && rev.authorUid == currentUid
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ExploAvatar(emoji = rev.authorAvatarEmoji, size = 36.dp)
                                    Column {
                                        Text(
                                            text = rev.authorName.ifBlank { "Traveler" },
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        Text(
                                            text = "@${rev.authorUsername.ifBlank { "traveler" }} • ${android.text.format.DateFormat.format("MMM dd, yyyy", rev.createdAt)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.semantics(mergeDescendants = true) { contentDescription = "Rated ${rev.rating} of 5" },
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    repeat(rev.rating) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = RatingGold,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                }
                            }

                            if (rev.title.isNotBlank()) {
                                Text(
                                    text = rev.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Text(
                                text = rev.reviewText,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            ReviewRecommendationsBlock(rev.recommendations)

                            // Actions Row: Like, Edit, Delete, Report
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repository.likeReview(rev.reviewId)
                                                refreshReviews()
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FavoriteBorder,
                                            contentDescription = "Like",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(Dimens.IconSm)
                                        )
                                    }
                                    Text("${rev.likeCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    IconButton(onClick = { onOpenReview(rev.reviewId) }) {
                                        Icon(
                                            imageVector = Icons.Default.ChatBubbleOutline,
                                            contentDescription = "Comments",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(Dimens.IconSm)
                                        )
                                    }
                                    Text("${rev.commentCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (isOwnReview) {
                                        IconButton(
                                            onClick = {
                                                openForm(ReviewFormData.from(rev))
                                            }
                                        ) {
                                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.IconSm))
                                        }
                                        IconButton(
                                            onClick = { deletingReviewId = rev.reviewId }
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(Dimens.IconSm))
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { reportingReviewId = rev.reviewId }
                                        ) {
                                            Icon(imageVector = Icons.Default.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(Dimens.IconSm))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Full-screen write / edit form
    form?.let { data ->
        ReviewFormDialog(
            destinationName = destinationName,
            destinationType = destinationType,
            data = data,
            original = original ?: data,
            submitting = submitting,
            error = submitError,
            onChange = { form = it },
            onClose = {
                form = null
                submitError = null
            },
            onSubmit = submit@{
                if (currentUid.isNullOrBlank()) {
                    submitError = "You must be signed in to submit a review."
                    return@submit
                }
                // Set before the coroutine starts, so a second tap cannot submit twice.
                if (submitting) return@submit
                submitting = true
                submitError = null
                scope.launch {
                    val reviewId = data.reviewId
                    val res = if (reviewId != null) {
                        repository.editReview(reviewId, data.rating, data.title, data.text, data.recommendations)
                    } else {
                        val review = DestinationReview(
                            destinationId = destinationId,
                            destinationType = destinationType,
                            destinationName = destinationName,
                            rating = data.rating,
                            title = data.title.trim(),
                            reviewText = data.text.trim(),
                            recommendations = data.recommendations
                        )
                        onAddReview(review)
                        repository.submitReview(review).map { Unit }
                    }
                    submitting = false
                    res.fold(
                        onSuccess = {
                            form = null
                            notice = if (reviewId != null) "Review updated." else "Review published."
                            refreshReviews()
                        },
                        onFailure = { err ->
                            submitError = err.localizedMessage ?: "Failed to submit review."
                        }
                    )
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (deletingReviewId != null) {
        ExploConfirmDialog(
            title = "Delete Review",
            message = "Are you sure you want to delete your review? This action cannot be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                val rId = deletingReviewId
                deletingReviewId = null
                if (rId != null) {
                    scope.launch {
                        repository.deleteReview(rId)
                            .onFailure { notice = it.localizedMessage ?: "Failed to delete review." }
                        refreshReviews()
                    }
                }
            },
            onDismiss = { deletingReviewId = null }
        )
    }

    // Report Review Dialog
    if (reportingReviewId != null) {
        AlertDialog(
            onDismissRequest = { reportingReviewId = null },
            title = { Text("Report Review") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Please specify why you are reporting this review:")
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Reason (e.g. spam, offensive)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = reportReason.isNotBlank(),
                    onClick = {
                        val rId = reportingReviewId
                        val reason = reportReason
                        reportingReviewId = null
                        reportReason = ""
                        if (rId != null) {
                            scope.launch {
                                repository.reportReview(rId, reason).fold(
                                    onSuccess = { notice = "Report submitted." },
                                    onFailure = { notice = it.localizedMessage ?: "Failed to submit report." }
                                )
                            }
                        }
                    }
                ) {
                    Text("Submit Report")
                }
            },
            dismissButton = {
                TextButton(onClick = { reportingReviewId = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}
