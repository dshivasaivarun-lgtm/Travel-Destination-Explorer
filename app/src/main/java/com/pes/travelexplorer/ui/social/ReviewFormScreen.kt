package com.pes.travelexplorer.ui.social

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Hotel
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pes.travelexplorer.data.model.RecommendationLimits
import com.pes.travelexplorer.data.model.RestaurantRecommendation
import com.pes.travelexplorer.data.model.ReviewFormData
import com.pes.travelexplorer.data.model.ReviewRecommendations
import com.pes.travelexplorer.data.model.StayRecommendation
import com.pes.travelexplorer.data.model.TravelTip
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold

private val ratingWords = listOf("Tap a star to rate", "Poor", "Fair", "Good", "Very good", "Excellent")

/** The review form over the whole screen. Back asks before throwing away changes. */
@Composable
fun ReviewFormDialog(
    destinationName: String,
    destinationType: String,
    data: ReviewFormData,
    original: ReviewFormData,
    submitting: Boolean,
    error: String?,
    onChange: (ReviewFormData) -> Unit,
    onSubmit: () -> Unit,
    onClose: () -> Unit
) {
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    // While saving, the screen stays so the result can be shown.
    val requestClose = {
        if (!submitting) {
            if (data != original) confirmDiscard = true else onClose()
        }
    }

    Dialog(
        onDismissRequest = requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            ReviewFormScreen(destinationName, destinationType, data, submitting, error, onChange, onSubmit, requestClose)
        }
        if (confirmDiscard) {
            ExploConfirmDialog(
                title = "Discard changes?",
                message = "What you have written will not be saved.",
                confirmLabel = "Discard",
                dismissLabel = "Keep writing",
                onConfirm = {
                    confirmDiscard = false
                    onClose()
                },
                onDismiss = { confirmDiscard = false }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReviewFormScreen(
    destinationName: String,
    destinationType: String,
    data: ReviewFormData,
    submitting: Boolean,
    error: String?,
    onChange: (ReviewFormData) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit
) {
    // Field messages appear after the first attempt to publish.
    var attempts by rememberSaveable { mutableIntStateOf(0) }
    val show = attempts > 0
    val focus = LocalFocusManager.current
    val scroll = rememberScrollState()
    val ratingSpot = remember { BringIntoViewRequester() }
    val textSpot = remember { BringIntoViewRequester() }
    val extrasSpot = remember { BringIntoViewRequester() }

    fun attempt() {
        if (submitting) return
        focus.clearFocus()
        if (data.isValid) onSubmit() else attempts++
    }

    LaunchedEffect(attempts) {
        if (attempts == 0) return@LaunchedEffect
        when {
            data.ratingError != null -> ratingSpot.bringIntoView()
            data.titleError != null || data.textError != null -> textSpot.bringIntoView()
            data.recommendationError != null -> extrasSpot.bringIntoView()
        }
    }
    LaunchedEffect(error) { if (error != null) scroll.animateScrollTo(0) }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = if (data.isEditing) "Edit review" else "Write a review",
                onBack = onBack,
                actions = {
                    Button(
                        onClick = ::attempt,
                        enabled = !submitting,
                        modifier = Modifier.padding(end = Dimens.SpaceSm)
                    ) {
                        if (submitting) {
                            CircularProgressIndicator(Modifier.size(Dimens.IconSm), strokeWidth = 2.dp)
                        } else {
                            Text(if (data.isEditing) "Save" else "Publish")
                        }
                    }
                }
            )
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                Modifier
                    .widthIn(max = Dimens.MaxContentWidth)
                    .fillMaxWidth()
                    .verticalScroll(scroll)
                    .padding(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
            ) {
                if (submitting) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (error != null) SocialMessage(error, isError = true)

                FormCard("Destination", Icons.Default.Place) {
                    Text(destinationName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        destinationType.lowercase().replaceFirstChar { it.uppercase() },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Hint("Who can see this review follows your profile visibility.")
                }

                Box(Modifier.bringIntoViewRequester(ratingSpot)) {
                    FormCard("Your rating", Icons.Default.Star) {
                        StarSelector(data.rating, enabled = !submitting) { onChange(data.copy(rating = it)) }
                        Text(
                            if (data.rating in 1..5) "${data.rating} of 5 · ${ratingWords[data.rating]}" else ratingWords[0],
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.align(Alignment.CenterHorizontally)
                        )
                        if (show) FieldError(data.ratingError)
                    }
                }

                Box(Modifier.bringIntoViewRequester(textSpot)) {
                    FormCard("Your experience", null) {
                        FormField(
                            label = "Title",
                            value = data.title,
                            placeholder = "Sum up your visit",
                            error = data.titleError.takeIf { show },
                            enabled = !submitting
                        ) { onChange(data.copy(title = it)) }
                        FormField(
                            label = "Your review",
                            value = data.text,
                            placeholder = "What did you see and do? What would you tell another traveller?",
                            error = data.textError.takeIf { show },
                            enabled = !submitting,
                            lines = 6,
                            counter = ReviewFormData.MAX_TEXT
                        ) {
                            // An older, longer review can still be shortened.
                            if (it.length <= ReviewFormData.MAX_TEXT || it.length < data.text.length) {
                                onChange(data.copy(text = it))
                            }
                        }
                    }
                }

                Column(
                    Modifier.bringIntoViewRequester(extrasSpot),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                ) {
                    Text("Recommendations (optional)", style = MaterialTheme.typography.titleMedium)
                    Hint("Personal experiences shared by travellers. Not verified endorsements.")
                    if (show) FieldError(data.recommendationError)
                    RecommendationSections(data.recommendations, show, !submitting) {
                        onChange(data.copy(recommendations = it))
                    }
                }
            }
        }
    }
}

@Composable
private fun StarSelector(rating: Int, enabled: Boolean, onRate: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
        (1..5).forEach { star ->
            val filled = star <= rating
            val size by animateFloatAsState(if (star == rating) 1.18f else 1f, spring(), label = "star")
            IconButton(
                onClick = { onRate(star) },
                enabled = enabled,
                modifier = Modifier.size(56.dp).semantics {
                    contentDescription = "$star stars"
                    selected = star == rating
                }
            ) {
                Icon(
                    if (filled) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = null,
                    tint = if (filled) RatingGold else MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(40.dp).scale(size)
                )
            }
        }
    }
}

@Composable
private fun FormCard(title: String, icon: ImageVector?, content: @Composable ColumnScope.() -> Unit) {
    ExploCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                if (icon != null) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.IconSm))
                }
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun FieldError(message: String?) {
    if (message != null) {
        Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun FormField(
    label: String,
    value: String,
    placeholder: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    lines: Int = 1,
    counter: Int? = null,
    onChange: (String) -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        enabled = enabled,
        isError = error != null,
        singleLine = lines == 1,
        minLines = lines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        supportingText = if (error != null || counter != null) {
            {
                Row(Modifier.fillMaxWidth()) {
                    Text(error.orEmpty(), Modifier.weight(1f))
                    if (counter != null) Text("${value.length}/$counter")
                }
            }
        } else null,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium
    )
}

/** An entry field that stops at its limit. */
@Composable
private fun EntryField(
    label: String,
    value: String,
    max: Int,
    enabled: Boolean,
    lines: Int = 1,
    error: String? = null,
    onChange: (String) -> Unit
) {
    FormField(label, value, error = error, enabled = enabled, lines = lines, counter = max) {
        if (it.length <= max || it.length < value.length) onChange(it)
    }
}

private fun <T> List<T>.replaced(index: Int, value: T) = mapIndexed { i, old -> if (i == index) value else old }
private fun <T> List<T>.without(index: Int) = filterIndexed { i, _ -> i != index }

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecommendationSections(
    value: ReviewRecommendations,
    showErrors: Boolean,
    enabled: Boolean,
    onChange: (ReviewRecommendations) -> Unit
) {
    val stays = value.stays
    val restaurants = value.restaurants
    val tips = value.tips

    // An entry with details but no name (or tip text) cannot be saved.
    val staysInvalid = showErrors && ReviewRecommendations(stays = stays).invalid()
    val restaurantsInvalid = showErrors && ReviewRecommendations(restaurants = restaurants).invalid()
    val tipsInvalid = showErrors && ReviewRecommendations(tips = tips).invalid()

    ExpandableSection("Places to stay", Icons.Default.Hotel, stays.size, staysInvalid) {
        stays.forEachIndexed { i, s ->
            fun set(new: StayRecommendation) = onChange(value.copy(stays = stays.replaced(i, new)))
            val missing = showErrors && s.name.isBlank() &&
                (s.priceRange.isNotBlank() || s.description.isNotBlank() || s.rating > 0)
            EntryBox("Stay ${i + 1}", enabled, { onChange(value.copy(stays = stays.without(i))) }) {
                EntryField("Accommodation name", s.name, RecommendationLimits.NAME, enabled,
                    error = "Add a name.".takeIf { missing }) { set(s.copy(name = it)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                    RecommendationLimits.STAY_TYPES.forEach { type ->
                        FilterChip(selected = s.type == type, enabled = enabled, onClick = { set(s.copy(type = type)) }, label = { Text(type) })
                    }
                }
                EntryField("Price range (optional, e.g. ₹2000–4000/night)", s.priceRange, RecommendationLimits.PRICE, enabled) {
                    set(s.copy(priceRange = it))
                }
                OptionalRating(s.rating, enabled) { set(s.copy(rating = it)) }
                EntryField("Short experience (optional)", s.description, RecommendationLimits.DESCRIPTION, enabled, lines = 2) {
                    set(s.copy(description = it))
                }
            }
        }
        AddButton("Add a place to stay", stays.size, enabled) { onChange(value.copy(stays = stays + StayRecommendation())) }
    }

    ExpandableSection("Restaurants", Icons.Default.Restaurant, restaurants.size, restaurantsInvalid) {
        restaurants.forEachIndexed { i, r ->
            fun set(new: RestaurantRecommendation) = onChange(value.copy(restaurants = restaurants.replaced(i, new)))
            val missing = showErrors && r.name.isBlank() && (r.cuisine.isNotBlank() || r.priceRange.isNotBlank() ||
                r.recommendedDish.isNotBlank() || r.description.isNotBlank() || r.rating > 0)
            EntryBox("Restaurant ${i + 1}", enabled, { onChange(value.copy(restaurants = restaurants.without(i))) }) {
                EntryField("Restaurant or cafe name", r.name, RecommendationLimits.NAME, enabled,
                    error = "Add a name.".takeIf { missing }) { set(r.copy(name = it)) }
                EntryField("Cuisine or food type (optional)", r.cuisine, RecommendationLimits.CUISINE, enabled) { set(r.copy(cuisine = it)) }
                EntryField("Price range (optional)", r.priceRange, RecommendationLimits.PRICE, enabled) { set(r.copy(priceRange = it)) }
                OptionalRating(r.rating, enabled) { set(r.copy(rating = it)) }
                EntryField("Recommended dish (optional)", r.recommendedDish, RecommendationLimits.DISH, enabled) {
                    set(r.copy(recommendedDish = it))
                }
                EntryField("Short experience (optional)", r.description, RecommendationLimits.DESCRIPTION, enabled, lines = 2) {
                    set(r.copy(description = it))
                }
            }
        }
        AddButton("Add a restaurant", restaurants.size, enabled) {
            onChange(value.copy(restaurants = restaurants + RestaurantRecommendation()))
        }
    }

    ExpandableSection("Travel tips", Icons.Default.Lightbulb, tips.size, tipsInvalid) {
        tips.forEachIndexed { i, t ->
            fun set(new: TravelTip) = onChange(value.copy(tips = tips.replaced(i, new)))
            val missing = showErrors && t.tip.isBlank() &&
                (t.bestTime.isNotBlank() || t.transport.isNotBlank() || t.expenses.isNotBlank())
            EntryBox("Tip ${i + 1}", enabled, { onChange(value.copy(tips = tips.without(i))) }) {
                EntryField("Tip for other travellers", t.tip, RecommendationLimits.TIP, enabled, lines = 2,
                    error = "Write the tip.".takeIf { missing }) { set(t.copy(tip = it)) }
                EntryField("Best time to visit (optional)", t.bestTime, RecommendationLimits.BEST_TIME, enabled) { set(t.copy(bestTime = it)) }
                EntryField("Transport advice (optional)", t.transport, RecommendationLimits.TRANSPORT, enabled) { set(t.copy(transport = it)) }
                EntryField("Approximate expenses (optional)", t.expenses, RecommendationLimits.EXPENSES, enabled) { set(t.copy(expenses = it)) }
            }
        }
        AddButton("Add a tip", tips.size, enabled) { onChange(value.copy(tips = tips + TravelTip())) }
    }
}

private fun ReviewRecommendations.invalid(): Boolean =
    ReviewFormData(recommendations = this).recommendationError != null

@Composable
private fun ExpandableSection(
    title: String,
    icon: ImageVector,
    count: Int,
    invalid: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    // Opens by itself when something inside needs attention.
    LaunchedEffect(invalid) { if (invalid) expanded = true }

    ExploCard(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = if (expanded) "Collapse" else "Expand") { expanded = !expanded }
                .heightIn(min = 56.dp)
                .padding(horizontal = Dimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(Dimens.IconSm))
            Text(
                if (count > 0) "$title ($count)" else title,
                style = MaterialTheme.typography.titleMedium,
                color = if (invalid) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null)
        }
        AnimatedVisibility(expanded) {
            Column(
                Modifier.padding(start = Dimens.CardPadding, end = Dimens.CardPadding, bottom = Dimens.CardPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                content = content
            )
        }
    }
}

@Composable
private fun EntryBox(title: String, enabled: Boolean, onRemove: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(Modifier.padding(Dimens.SpaceMd), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = onRemove, enabled = enabled) {
                    Icon(Icons.Default.Delete, contentDescription = "Remove $title", tint = MaterialTheme.colorScheme.error)
                }
            }
            content()
        }
    }
}

@Composable
private fun AddButton(label: String, count: Int, enabled: Boolean, onClick: () -> Unit) {
    if (count < RecommendationLimits.MAX_ENTRIES) {
        OutlinedButton(onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget)) {
            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
            Text(label)
        }
    } else {
        Hint("You can add up to ${RecommendationLimits.MAX_ENTRIES}.")
    }
}

/** Optional 1–5 rating for one entry. Tapping the selected star clears it. */
@Composable
private fun OptionalRating(rating: Int, enabled: Boolean, onRate: (Int) -> Unit) {
    Column {
        Text("Rating (optional)", style = MaterialTheme.typography.labelMedium)
        Row {
            (1..5).forEach { star ->
                IconButton(onClick = { onRate(if (rating == star) 0 else star) }, enabled = enabled) {
                    Icon(
                        if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder,
                        contentDescription = "$star stars",
                        tint = if (star <= rating) RatingGold else MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}
