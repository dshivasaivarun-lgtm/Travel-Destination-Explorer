package com.pes.travelexplorer.ui.explorer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.pes.travelexplorer.data.local.RegionPlaceEntity
import com.pes.travelexplorer.data.local.RegionReviewEntity
import com.pes.travelexplorer.data.model.PlaceCategory
import com.pes.travelexplorer.data.model.RegionValidation
import com.pes.travelexplorer.data.model.TravelStatus
import com.pes.travelexplorer.data.model.regionTypeLabel
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploConfirmDialog
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens
import com.pes.travelexplorer.ui.theme.RatingGold
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RegionDetailScreen(
    countryCode: String,
    regionId: String,
    viewModel: RegionDetailViewModel,
    onBack: () -> Unit
) {
    val state by viewModel.state.collectAsState()
    val countryName = countryDisplayName(countryCode)
    val snackbar = remember { SnackbarHostState() }

    var showReviewForm by rememberSaveable { mutableStateOf(false) }
    var showPlaceForm by rememberSaveable { mutableStateOf(false) }
    var editingPlaceId by rememberSaveable { mutableIntStateOf(0) }
    var deleteReview by rememberSaveable { mutableStateOf(false) }
    var deletingPlaceId by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(countryCode, regionId) { viewModel.load(countryCode, regionId) }
    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            viewModel.clearMessage()
        }
    }

    fun openPlace(id: Int) {
        editingPlaceId = id
        showPlaceForm = true
    }

    val region = state.region
    val regionName = region?.name ?: state.review?.regionName ?: "Region"

    Scaffold(
        topBar = { ExploTopBar(title = regionName, subtitle = countryName, onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            item(key = "info") {
                when {
                    state.loading -> ExploSkeletonList(rows = 1, description = "Loading region")
                    region == null -> ExploErrorState(
                        message = state.loadError ?: "Region unavailable.",
                        onRetry = viewModel::retry
                    )
                    else -> ExploCard(Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(Dimens.CardPadding),
                            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)
                        ) {
                            Text(regionTypeLabel(countryCode, region), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text("$regionName, $countryName", style = MaterialTheme.typography.titleLarge)
                            region.isoCode?.let { Info("ISO 3166-2: $it") }
                            region.population?.takeIf { it > 0 }?.let { Info("Population: ${NumberFormat.getIntegerInstance().format(it)}") }
                            region.settlements?.takeIf { it > 0 }?.let { Info("Settlements listed by PlaceDB: ${NumberFormat.getIntegerInstance().format(it)}") }
                        }
                    }
                }
            }
            // Personal data is on the device, so it stays usable when the region cannot be loaded.
            if (region != null) {
                item(key = "status") { StatusCard(state.status, viewModel::setStatus) }
            }
            item(key = "review") {
                MyReviewCard(
                    review = state.review,
                    places = state.places,
                    isGuest = state.isGuest,
                    canWrite = region != null || state.review != null,
                    onWrite = { showReviewForm = true },
                    onDelete = { deleteReview = true }
                )
            }
            item(key = "placesHeader") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Places Visited", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    Button(onClick = { openPlace(0) }) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                        Text("Add place")
                    }
                }
            }
            if (state.places.isEmpty()) {
                item(key = "noPlaces") { Info("No places added in this region yet.") }
            } else {
                items(state.places, key = { "place-${it.id}" }) { place ->
                    PlaceCard(place, onEdit = { openPlace(place.id) }, onDelete = { deletingPlaceId = place.id })
                }
            }
        }
    }

    if (showReviewForm) {
        ReviewForm(
            regionName = regionName,
            existing = state.review,
            places = state.places,
            onAddPlace = { openPlace(0) },
            onDismiss = { showReviewForm = false },
            onSave = { rating, text, tips, onError ->
                viewModel.saveReview(countryName, rating, text, tips) { error ->
                    if (error == null) showReviewForm = false else onError(error)
                }
            }
        )
    }
    // Composed after the review form so it opens on top and the review draft is kept.
    if (showPlaceForm) {
        PlaceForm(
            existing = state.places.firstOrNull { it.id == editingPlaceId },
            places = state.places,
            citySuggestions = state.citySuggestions,
            onNeedCities = viewModel::loadCitySuggestions,
            onDismiss = { showPlaceForm = false },
            onSave = { place, onError ->
                viewModel.savePlace(place) { error ->
                    if (error == null) showPlaceForm = false else onError(error)
                }
            }
        )
    }
    if (deleteReview) {
        ExploConfirmDialog(
            title = "Delete review?",
            message = "Your review of $regionName will be removed. Places you added stay.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteReview()
                deleteReview = false
            },
            onDismiss = { deleteReview = false }
        )
    }
    state.places.firstOrNull { it.id == deletingPlaceId }?.let { place ->
        ExploConfirmDialog(
            title = "Delete place?",
            message = "\"${place.name}\" will be removed from $regionName.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deletePlace(place.id)
                deletingPlaceId = 0
            },
            onDismiss = { deletingPlaceId = 0 }
        )
    }
}

@Composable
private fun Info(text: String) {
    Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StatusCard(status: String?, onSelect: (String?) -> Unit) {
    ExploCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
            Text("Travel status", style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                listOf(
                    TravelStatus.VISITED to "Visited",
                    TravelStatus.PLANNED to "Planned",
                    TravelStatus.WANT_TO_VISIT to "Want to visit"
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = status == value,
                        onClick = { onSelect(if (status == value) null else value) },
                        label = { Text(label) }
                    )
                }
            }
            Info(if (status == null) "Not tracked yet." else "Tap the selected status again to clear it.")
        }
    }
}

@Composable
private fun Stars(rating: Int, onRate: ((Int) -> Unit)? = null) {
    Row(Modifier.semantics { contentDescription = if (rating == 0) "Not rated" else "$rating of 5 stars" }) {
        (1..5).forEach { star ->
            val icon = if (star <= rating) Icons.Default.Star else Icons.Default.StarBorder
            val tint = if (star <= rating) RatingGold else MaterialTheme.colorScheme.outline
            if (onRate == null) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(Dimens.IconSm))
            } else {
                IconButton(onClick = { onRate(star) }) {
                    Icon(icon, contentDescription = "Rate $star of 5", tint = tint)
                }
            }
        }
    }
}

@Composable
private fun MyReviewCard(
    review: RegionReviewEntity?,
    places: List<RegionPlaceEntity>,
    isGuest: Boolean,
    canWrite: Boolean,
    onWrite: () -> Unit,
    onDelete: () -> Unit
) {
    ExploCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(Dimens.CardPadding), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
            Text("My region review", style = MaterialTheme.typography.titleMedium)
            Info(
                if (isGuest) "Private guest review, saved on this device."
                else "Private to your account, saved on this device. Not shared with the community."
            )
            if (review == null) {
                Button(onClick = onWrite, enabled = canWrite) { Text("Write region review") }
            } else {
                Stars(review.rating)
                Text(review.reviewText, style = MaterialTheme.typography.bodyLarge)
                if (review.travelTips.isNotBlank()) {
                    Text("Travel tips", style = MaterialTheme.typography.titleSmall)
                    Info(review.travelTips)
                }
                if (places.isNotEmpty()) Info("Places visited: ${places.joinToString { it.name }}")
                Info("Updated ${SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(review.updatedAt))}")
                Row(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                    Button(onClick = onWrite) { Text("Edit review") }
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
        }
    }
}

@Composable
private fun PlaceCard(place: RegionPlaceEntity, onEdit: () -> Unit, onDelete: () -> Unit) {
    ExploCard(Modifier.fillMaxWidth()) {
        Row(Modifier.padding(Dimens.SpaceMd)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                Text(place.name, style = MaterialTheme.typography.titleMedium)
                Info(listOf(place.category, place.visitDate).filter { it.isNotBlank() }.joinToString(" · "))
                if (place.rating > 0) Stars(place.rating)
                if (place.description.isNotBlank()) Text(place.description, style = MaterialTheme.typography.bodyMedium)
                if (place.notes.isNotBlank()) Info("Notes: ${place.notes}")
            }
            IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, contentDescription = "Edit ${place.name}") }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete ${place.name}", tint = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReviewForm(
    regionName: String,
    existing: RegionReviewEntity?,
    places: List<RegionPlaceEntity>,
    onAddPlace: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (rating: Int, text: String, tips: String, onError: (String) -> Unit) -> Unit
) {
    var rating by rememberSaveable { mutableIntStateOf(existing?.rating ?: 0) }
    var text by rememberSaveable { mutableStateOf(existing?.reviewText.orEmpty()) }
    var tips by rememberSaveable { mutableStateOf(existing?.travelTips.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    val changed = rating != (existing?.rating ?: 0) || text != existing?.reviewText.orEmpty() ||
        tips != existing?.travelTips.orEmpty()
    val requestClose = {
        if (!saving) {
            if (changed) confirmDiscard = true else onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = requestClose,
        title = { Text("Review of $regionName") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
            ) {
                Info("This review is about the state or province, not the whole country.")
                Stars(rating) { rating = it }
                TextField(text, { text = it.take(RegionValidation.MAX_TEXT) }, "Your experience", minLines = 3)
                TextField(tips, { tips = it.take(RegionValidation.MAX_TEXT) }, "Travel tips (optional)", minLines = 2)
                Text("Places visited in this region", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                    places.forEach { SuggestionChip(onClick = {}, label = { Text(it.name) }, enabled = false) }
                    AssistChip(
                        onClick = onAddPlace,
                        label = { Text("Add place") },
                        leadingIcon = { Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(Dimens.IconSm)) }
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(enabled = !saving, onClick = {
                error = RegionValidation.reviewError(rating, text, tips)
                if (error == null) {
                    saving = true
                    onSave(rating, text, tips) {
                        saving = false
                        error = it
                    }
                }
            }) { Text("Save review") }
        },
        dismissButton = { TextButton(onClick = requestClose, enabled = !saving) { Text("Cancel") } }
    )
    if (confirmDiscard) {
        ExploConfirmDialog(
            title = "Discard changes?",
            message = "What you have written will not be saved.",
            confirmLabel = "Discard",
            dismissLabel = "Keep writing",
            onConfirm = {
                confirmDiscard = false
                onDismiss()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
}

@Composable
private fun TextField(
    value: String,
    onChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    minLines: Int = 1
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth(),
        singleLine = minLines == 1,
        minLines = minLines,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        shape = MaterialTheme.shapes.medium
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlaceForm(
    existing: RegionPlaceEntity?,
    places: List<RegionPlaceEntity>,
    citySuggestions: List<String>,
    onNeedCities: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (RegionPlaceEntity, onError: (String) -> Unit) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(existing?.name.orEmpty()) }
    var category by rememberSaveable { mutableStateOf(existing?.category ?: PlaceCategory.all.first()) }
    var description by rememberSaveable { mutableStateOf(existing?.description.orEmpty()) }
    var date by rememberSaveable { mutableStateOf(existing?.visitDate.orEmpty()) }
    var rating by rememberSaveable { mutableIntStateOf(existing?.rating ?: 0) }
    var notes by rememberSaveable { mutableStateOf(existing?.notes.orEmpty()) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }

    val changed = name != existing?.name.orEmpty() ||
        category != (existing?.category ?: PlaceCategory.all.first()) ||
        description != existing?.description.orEmpty() || date != existing?.visitDate.orEmpty() ||
        rating != (existing?.rating ?: 0) || notes != existing?.notes.orEmpty()
    val requestClose = {
        if (!saving) {
            if (changed) confirmDiscard = true else onDismiss()
        }
    }

    if (category == "City") LaunchedEffect(Unit) { onNeedCities() }

    AlertDialog(
        onDismissRequest = requestClose,
        title = { Text(if (existing == null) "Add place" else "Edit place") },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
            ) {
                Text("Category", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                    PlaceCategory.all.forEach {
                        FilterChip(selected = category == it, onClick = { category = it }, label = { Text(it) })
                    }
                }
                TextField(name, { name = it.take(RegionValidation.MAX_NAME) }, "Place name")
                if (category == "City" && name.length >= 2) {
                    val matches = citySuggestions
                        .filter { it.contains(name.trim(), ignoreCase = true) && !it.equals(name.trim(), ignoreCase = true) }
                        .take(4)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
                        matches.forEach { city -> SuggestionChip(onClick = { name = city }, label = { Text(city) }) }
                    }
                }
                TextField(description, { description = it.take(RegionValidation.MAX_TEXT) }, "Description (optional)", minLines = 2)
                TextField(date, { date = it.take(10) }, "Visit date, YYYY-MM-DD (optional)")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rating (optional)", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                    if (rating > 0) TextButton(onClick = { rating = 0 }) { Text("Clear") }
                }
                Stars(rating) { rating = it }
                TextField(notes, { notes = it.take(RegionValidation.MAX_TEXT) }, "Travel notes (optional)", minLines = 2)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        confirmButton = {
            Button(
                modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                enabled = !saving,
                onClick = {
                    val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                    val duplicate = places.any {
                        it.id != (existing?.id ?: 0) && it.category == category &&
                            it.nameKey == RegionValidation.nameKey(name)
                    }
                    error = RegionValidation.placeError(name, category, date.trim(), rating, today)
                        ?: if (duplicate) "You already added this place." else null
                    if (error == null) {
                        saving = true
                        onSave(
                            RegionPlaceEntity(
                                id = existing?.id ?: 0,
                                ownerUid = "", countryCode = "", regionId = "",
                                name = name, nameKey = RegionValidation.nameKey(name), category = category,
                                description = description, visitDate = date.trim(), rating = rating, notes = notes,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        ) {
                            saving = false
                            error = it
                        }
                    }
                }
            ) { Text("Save place") }
        },
        dismissButton = { TextButton(onClick = requestClose, enabled = !saving) { Text("Cancel") } }
    )
    if (confirmDiscard) {
        ExploConfirmDialog(
            title = "Discard changes?",
            message = "What you have written will not be saved.",
            confirmLabel = "Discard",
            dismissLabel = "Keep writing",
            onConfirm = {
                confirmDiscard = false
                onDismiss()
            },
            onDismiss = { confirmDiscard = false }
        )
    }
}
