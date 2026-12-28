package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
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
import com.pes.travelexplorer.data.model.RecommendationLimits
import com.pes.travelexplorer.data.model.RestaurantRecommendation
import com.pes.travelexplorer.data.model.ReviewRecommendations
import com.pes.travelexplorer.data.model.StayRecommendation
import com.pes.travelexplorer.data.model.TravelTip
import com.pes.travelexplorer.data.model.hasAny

private const val RECOMMENDATIONS_DISCLAIMER =
    "Personal experiences shared by travellers. Not verified endorsements."

/** Editable copy of a review's recommendations, used by the review form. */
class RecommendationDraft {
    val stays = mutableStateListOf<StayRecommendation>()
    val restaurants = mutableStateListOf<RestaurantRecommendation>()
    val tips = mutableStateListOf<TravelTip>()

    fun load(value: ReviewRecommendations) {
        stays.clear(); stays.addAll(value.stays)
        restaurants.clear(); restaurants.addAll(value.restaurants)
        tips.clear(); tips.addAll(value.tips)
    }

    fun clear() = load(ReviewRecommendations())

    fun toModel(): ReviewRecommendations =
        ReviewRecommendations(stays.toList(), restaurants.toList(), tips.toList())
}

/** The three optional, collapsible sections of the review form. */
@Composable
fun RecommendationsForm(draft: RecommendationDraft) {
    var staysOpen by remember { mutableStateOf(false) }
    var restaurantsOpen by remember { mutableStateOf(false) }
    var tipsOpen by remember { mutableStateOf(false) }
    val max = RecommendationLimits.MAX_ENTRIES

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            RECOMMENDATIONS_DISCLAIMER,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        RecSection("Places I stayed", draft.stays.size, staysOpen, { staysOpen = !staysOpen }) {
            draft.stays.forEachIndexed { i, s ->
                EntryCard(title = "Place ${i + 1}", onRemove = { draft.stays.removeAt(i) }) {
                    RecTextField(
                        label = "Accommodation name",
                        value = s.name,
                        max = RecommendationLimits.NAME,
                        onChange = { draft.stays[i] = s.copy(name = it) }
                    )
                    ChoiceRow(RecommendationLimits.STAY_TYPES, s.type) { draft.stays[i] = s.copy(type = it) }
                    RecTextField(
                        label = "Price range (optional, e.g. ₹2000–4000/night)",
                        value = s.priceRange,
                        max = RecommendationLimits.PRICE,
                        onChange = { draft.stays[i] = s.copy(priceRange = it) }
                    )
                    RatingPicker(s.rating) { draft.stays[i] = s.copy(rating = it) }
                    RecTextField(
                        label = "Short experience (optional)",
                        value = s.description,
                        max = RecommendationLimits.DESCRIPTION,
                        lines = 2,
                        onChange = { draft.stays[i] = s.copy(description = it) }
                    )
                }
            }
            if (draft.stays.size < max) {
                TextButton(onClick = { draft.stays.add(StayRecommendation()) }) { Text("+ Add a place") }
            }
        }

        RecSection("Restaurants I visited", draft.restaurants.size, restaurantsOpen, { restaurantsOpen = !restaurantsOpen }) {
            draft.restaurants.forEachIndexed { i, r ->
                EntryCard(title = "Restaurant ${i + 1}", onRemove = { draft.restaurants.removeAt(i) }) {
                    RecTextField(
                        label = "Restaurant or cafe name",
                        value = r.name,
                        max = RecommendationLimits.NAME,
                        onChange = { draft.restaurants[i] = r.copy(name = it) }
                    )
                    RecTextField(
                        label = "Cuisine or food type (optional)",
                        value = r.cuisine,
                        max = RecommendationLimits.CUISINE,
                        onChange = { draft.restaurants[i] = r.copy(cuisine = it) }
                    )
                    RecTextField(
                        label = "Price range (optional)",
                        value = r.priceRange,
                        max = RecommendationLimits.PRICE,
                        onChange = { draft.restaurants[i] = r.copy(priceRange = it) }
                    )
                    RatingPicker(r.rating) { draft.restaurants[i] = r.copy(rating = it) }
                    RecTextField(
                        label = "Recommended dish (optional)",
                        value = r.recommendedDish,
                        max = RecommendationLimits.DISH,
                        onChange = { draft.restaurants[i] = r.copy(recommendedDish = it) }
                    )
                    RecTextField(
                        label = "Short experience (optional)",
                        value = r.description,
                        max = RecommendationLimits.DESCRIPTION,
                        lines = 2,
                        onChange = { draft.restaurants[i] = r.copy(description = it) }
                    )
                }
            }
            if (draft.restaurants.size < max) {
                TextButton(onClick = { draft.restaurants.add(RestaurantRecommendation()) }) { Text("+ Add a restaurant") }
            }
        }

        RecSection("Travel tips", draft.tips.size, tipsOpen, { tipsOpen = !tipsOpen }) {
            draft.tips.forEachIndexed { i, t ->
                EntryCard(title = "Tip ${i + 1}", onRemove = { draft.tips.removeAt(i) }) {
                    RecTextField(
                        label = "Tip for other travellers",
                        value = t.tip,
                        max = RecommendationLimits.TIP,
                        lines = 2,
                        onChange = { draft.tips[i] = t.copy(tip = it) }
                    )
                    RecTextField(
                        label = "Best time to visit (optional)",
                        value = t.bestTime,
                        max = RecommendationLimits.BEST_TIME,
                        onChange = { draft.tips[i] = t.copy(bestTime = it) }
                    )
                    RecTextField(
                        label = "Transport advice (optional)",
                        value = t.transport,
                        max = RecommendationLimits.TRANSPORT,
                        onChange = { draft.tips[i] = t.copy(transport = it) }
                    )
                    RecTextField(
                        label = "Approximate expenses (optional)",
                        value = t.expenses,
                        max = RecommendationLimits.EXPENSES,
                        onChange = { draft.tips[i] = t.copy(expenses = it) }
                    )
                }
            }
            if (draft.tips.size < max) {
                TextButton(onClick = { draft.tips.add(TravelTip()) }) { Text("+ Add a tip") }
            }
        }
    }
}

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
fun ReviewRecommendationsBlock(recs: ReviewRecommendations) {
    if (!recs.hasAny) return
    var expanded by remember { mutableStateOf(false) }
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
                modifier = Modifier.fillMaxWidth().clickable { expanded = !expanded },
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
private fun RecSection(
    title: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().clickable(onClick = onToggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (count > 0) "$title ($count)" else "$title (optional)",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            if (expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
            }
        }
    }
}

@Composable
private fun EntryCard(title: String, onRemove: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                IconButton(onClick = onRemove, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                }
            }
            content()
        }
    }
}

@Composable
private fun RecTextField(
    label: String,
    value: String,
    max: Int,
    lines: Int = 1,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= max) onChange(it) },
        label = { Text(label, fontSize = 12.sp) },
        singleLine = lines == 1,
        minLines = lines,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        supportingText = { Text("${value.length}/$max", fontSize = 10.sp) }
    )
}

@Composable
private fun ChoiceRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected == option,
                onClick = { onSelect(option) },
                label = { Text(option, fontSize = 11.sp) }
            )
        }
    }
}

/** Optional 1–5 rating. Tapping the selected star clears it. */
@Composable
private fun RatingPicker(rating: Int, onRate: (Int) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Rating (optional): ", style = MaterialTheme.typography.labelMedium)
        for (i in 1..5) {
            IconButton(onClick = { onRate(if (rating == i) 0 else i) }, modifier = Modifier.size(32.dp)) {
                Icon(
                    imageVector = Icons.Default.Star,
                    contentDescription = "$i stars",
                    tint = if (i <= rating) Color(0xFFFFC107) else Color.LightGray,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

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
