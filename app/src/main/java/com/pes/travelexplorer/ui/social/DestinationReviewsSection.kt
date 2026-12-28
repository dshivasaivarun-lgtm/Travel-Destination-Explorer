package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DestinationReviewsSection(
    destinationId: String,
    destinationName: String,
    countryCode: String,
    destinationType: String = "COUNTRY",
    initialOpenReview: Boolean = false,
    onAddReview: (DestinationReview) -> Unit = {}
) {
    val repository = remember { SocialRepository() }
    val scope = rememberCoroutineScope()
    val currentUid = repository.currentUid

    var reviews by remember { mutableStateOf<List<DestinationReview>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var sortBy by remember { mutableStateOf("Newest") }

    fun refreshReviews() {
        if (destinationId.isBlank()) return
        loading = true
        scope.launch {
            repository.getDestinationReviews(destinationId).fold(
                onSuccess = { list ->
                    reviews = list
                    loading = false
                },
                onFailure = {
                    loading = false
                }
            )
        }
    }

    LaunchedEffect(destinationId) {
        refreshReviews()
    }

    var showDialog by remember { mutableStateOf(initialOpenReview) }
    var editingReview by remember { mutableStateOf<DestinationReview?>(null) }
    var rating by remember { mutableIntStateOf(5) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var submitError by remember { mutableStateOf<String?>(null) }
    val draft = remember { RecommendationDraft() }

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
                    if (currentUid.isNullOrBlank()) {
                        submitError = "Please sign in to write a review."
                    } else {
                        submitError = null
                    }
                    editingReview = null
                    rating = 5
                    title = ""
                    description = ""
                    draft.clear()
                    showDialog = true
                },
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Text("Write Review", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }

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
                                        tint = if (i < averageRating.toInt()) Color(0xFFFFC107) else Color.LightGray,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                            Text("$totalReviews verified reviews", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                        color = Color(0xFFFFC107),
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
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Sort by:", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                listOf("Newest", "Highest", "Lowest").forEach { sortOption ->
                    FilterChip(
                        selected = sortBy == sortOption,
                        onClick = { sortBy = sortOption },
                        label = { Text(sortOption, fontSize = 11.sp) }
                    )
                }
            }
        }

        if (loading) {
            Box(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp))
            }
        } else if (sortedReviews.isEmpty()) {
            ExploCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    if (currentUid.isNullOrBlank()) {
                        submitError = "Please sign in to write a review."
                    } else {
                        submitError = null
                    }
                    editingReview = null
                    rating = 5
                    title = ""
                    description = ""
                    draft.clear()
                    showDialog = true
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

                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    repeat(rev.rating) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = Color(0xFFFFC107),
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
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.FavoriteBorder,
                                            contentDescription = "Like",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text("${rev.likeCount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    if (isOwnReview) {
                                        IconButton(
                                            onClick = {
                                                editingReview = rev
                                                rating = rev.rating
                                                title = rev.title
                                                description = rev.reviewText
                                                draft.load(rev.recommendations)
                                                showDialog = true
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                        }
                                        IconButton(
                                            onClick = { deletingReviewId = rev.reviewId },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                                        }
                                    } else {
                                        IconButton(
                                            onClick = { reportingReviewId = rev.reviewId },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(imageVector = Icons.Default.Flag, contentDescription = "Report", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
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

    // Write / Edit Review Dialog
    if (showDialog) {
        val isEditing = editingReview != null
        val recError = draft.toModel().prepared().validationError()
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(if (isEditing) "Edit Your Review" else "Rate & Review $destinationName", fontWeight = FontWeight.Bold) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (submitError != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = submitError.orEmpty(),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(8.dp)
                            )
                        }
                    }

                    Text("Rating: $rating / 5 stars")
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        for (i in 1..5) {
                            IconButton(onClick = { rating = i }) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = if (i <= rating) Color(0xFFFFC107) else Color.LightGray
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Review Title (e.g. Incredible journey)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 500) description = it },
                        label = { Text("Your detailed feedback (min 10 chars)...") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        shape = RoundedCornerShape(12.dp),
                        supportingText = { Text("${description.length}/500") }
                    )

                    RecommendationsForm(draft)
                    if (recError != null) {
                        Text(recError, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = title.isNotBlank() && description.length >= 10 && recError == null,
                    onClick = {
                        if (currentUid.isNullOrBlank()) {
                            submitError = "You must be signed in to submit a review."
                            return@Button
                        }
                        scope.launch {
                            val res = if (isEditing && editingReview != null) {
                                repository.editReview(editingReview!!.reviewId, rating, title, description, draft.toModel())
                            } else {
                                val review = DestinationReview(
                                    destinationId = destinationId,
                                    destinationType = destinationType,
                                    destinationName = destinationName,
                                    rating = rating,
                                    title = title.trim(),
                                    reviewText = description.trim(),
                                    recommendations = draft.toModel()
                                )
                                onAddReview(review)
                                repository.submitReview(review).map { Unit }
                            }
                            res.fold(
                                onSuccess = {
                                    showDialog = false
                                    title = ""
                                    description = ""
                                    editingReview = null
                                    submitError = null
                                    refreshReviews()
                                },
                                onFailure = { err ->
                                    submitError = err.localizedMessage ?: "Failed to submit review."
                                }
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(if (isEditing) "Update Review" else "Submit Review")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (deletingReviewId != null) {
        AlertDialog(
            onDismissRequest = { deletingReviewId = null },
            title = { Text("Delete Review") },
            text = { Text("Are you sure you want to delete your review? This action cannot be undone.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        val rId = deletingReviewId
                        deletingReviewId = null
                        if (rId != null) {
                            scope.launch {
                                repository.deleteReview(rId)
                                refreshReviews()
                            }
                        }
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingReviewId = null }) {
                    Text("Cancel")
                }
            }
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
                                repository.reportReview(rId, reason)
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
