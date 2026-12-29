package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pes.travelexplorer.data.model.DestinationReview
import com.pes.travelexplorer.data.model.ReviewRecommendations
import com.pes.travelexplorer.data.model.hasAny

private const val RECOMMENDATIONS_DISCLAIMER =
    "Personal experiences shared by travellers. Not verified endorsements."

/** Read-only recommendations for one review, shown inside the review card. */
@Composable
fun ReviewRecommendationsDisplay(recs: ReviewRecommendations) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            RECOMMENDATIONS_DISCLAIMER,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        recs.stays.forEach { s ->
            RecLine(
                headline = "🏨 ${s.name} (${s.type})",
                meta = listOfNotNull(
                    s.priceRange.takeIf { it.isNotBlank() },
                    s.rating.takeIf { it > 0 }?.let { "★ $it/5" }
                ),
                body = s.description
            )
        }
        recs.restaurants.forEach { r ->
            RecLine(
                headline = "🍽 ${r.name}" + if (r.cuisine.isNotBlank()) " (${r.cuisine})" else "",
                meta = listOfNotNull(
                    r.priceRange.takeIf { it.isNotBlank() },
                    r.rating.takeIf { it > 0 }?.let { "★ $it/5" }
                ),
                body = listOfNotNull(
                    r.recommendedDish.takeIf { it.isNotBlank() }?.let { "Try: $it" },
                    r.description.takeIf { it.isNotBlank() }
                ).joinToString(" — ")
            )
        }
        recs.tips.forEach { t ->
            RecLine(
                headline = "💡 ${t.tip}",
                meta = listOfNotNull(
                    t.bestTime.takeIf { it.isNotBlank() }?.let { "Best time: $it" },
                    t.transport.takeIf { it.isNotBlank() }?.let { "Transport: $it" },
                    t.expenses.takeIf { it.isNotBlank() }?.let { "Expenses: $it" }
                ),
                body = ""
            )
        }
    }
}

/** Collapsed-by-default recommendations block inside one review card. Renders nothing if empty. */
@Composable
fun ReviewRecommendationsBlock(recs: ReviewRecommendations, startExpanded: Boolean = false) {
    if (!recs.hasAny) return
    var expanded by remember { mutableStateOf(startExpanded) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text(
                if (expanded) "Hide recommendations" else "Show recommendations (${recs.stays.size + recs.restaurants.size + recs.tips.size})",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
        if (expanded) ReviewRecommendationsDisplay(recs)
    }
}

/**
 * Recommendations from the destination's visible reviews, grouped by type.
 * Only reviews the repository returned (which applies the privacy rules) are used.
 */
@Composable
fun DestinationRecommendationsCard(reviews: List<DestinationReview>) {
    val withRecs = reviews.filter { it.recommendations.hasAny }
    if (withRecs.isEmpty()) return
    var expanded by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget).clickable { expanded = !expanded },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Traveller recommendations", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "From ${withRecs.size} review${if (withRecs.size == 1) "" else "s"}. $RECOMMENDATIONS_DISCLAIMER",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (expanded) {
                withRecs.forEach { rev ->
                    Text(
                        "— ${rev.authorName.ifBlank { "Traveler" }}",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    ReviewRecommendationsDisplay(rev.recommendations)
                }
            }
        }
    }
}

// ---- private building blocks ----

@Composable
private fun RecLine(headline: String, meta: List<String>, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(headline, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        if (meta.isNotEmpty()) {
            Text(meta.joinToString(" • "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (body.isNotBlank()) {
            Text(body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
