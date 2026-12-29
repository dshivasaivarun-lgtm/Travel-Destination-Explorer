package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.repository.FeedScope
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.theme.Dimens

/** What one tab is narrowed to. */
class FeedFilters(query: String = "", scope: FeedScope = FeedScope.Everyone, sort: FeedSort = FeedSort.Latest, minRating: Int = 0) {
    var query by mutableStateOf(query)
    var scope by mutableStateOf(scope)
    var sort by mutableStateOf(sort)
    var minRating by mutableIntStateOf(minRating)

    /** Hiding loaded items, so more may match further down. */
    val narrowing: Boolean get() = query.isNotBlank() || minRating > 0

    fun clearNarrowing() {
        query = ""
        minRating = 0
    }
}

@Composable
fun rememberFeedFilters(): FeedFilters = rememberSaveable(
    saver = listSaver(
        save = { listOf(it.query, it.scope.name, it.sort.name, it.minRating) },
        restore = {
            FeedFilters(it[0] as String, FeedScope.valueOf(it[1] as String), FeedSort.valueOf(it[2] as String), it[3] as Int)
        }
    )
) { FeedFilters() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedTabs(selected: FeedTab, onSelect: (FeedTab) -> Unit) {
    SingleChoiceSegmentedButtonRow(
        Modifier
            .widthIn(max = Dimens.MaxContentWidth)
            .fillMaxWidth()
            .padding(horizontal = Dimens.ScreenPadding, vertical = Dimens.SpaceSm)
    ) {
        FeedTab.entries.forEachIndexed { index, tab ->
            SegmentedButton(
                selected = tab == selected,
                onClick = { onSelect(tab) },
                shape = SegmentedButtonDefaults.itemShape(index, FeedTab.entries.size),
                modifier = Modifier.heightIn(min = Dimens.TouchTarget),
                // Tinted rather than solid orange: white text on the brand orange is hard to read.
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    activeContentColor = MaterialTheme.colorScheme.onSurface,
                    activeBorderColor = MaterialTheme.colorScheme.primary,
                    inactiveContainerColor = MaterialTheme.colorScheme.surface,
                    inactiveContentColor = MaterialTheme.colorScheme.onSurface
                ),
                icon = {
                    Icon(
                        if (tab == FeedTab.Posts) Icons.AutoMirrored.Filled.Article else Icons.Default.RateReview,
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSm),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            ) {
                Text(tab.name, fontWeight = if (tab == selected) FontWeight.Bold else FontWeight.Medium)
            }
        }
    }
}

/**
 * One tab: search and filters, then the items with every loading, empty, error and offline state.
 *
 * @param shown the loaded items that match the filters
 * @param noun plural name of the items, for messages
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun <T : Any> FeedList(
    state: FeedListState<T>,
    shown: List<T>,
    key: (T) -> String,
    filters: FeedFilters,
    noun: String,
    signedOut: Boolean,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onOpenProfile: () -> Unit,
    header: @Composable () -> Unit,
    empty: @Composable () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    showRating: Boolean = false,
    notice: String? = null,
    card: @Composable (T) -> Unit
) {
    val shownCount by rememberUpdatedState(shown.size)
    val nearEnd by remember(listState) {
        derivedStateOf {
            val layout = listState.layoutInfo
            // Until the new items are laid out, the end only looks near.
            layout.totalItemsCount > shownCount &&
                (layout.visibleItemsInfo.lastOrNull()?.index ?: 0) >= layout.totalItemsCount - LOAD_AHEAD
        }
    }
    // While a filter hides items the end is always near, so older items are only read on request.
    val loadsByScrolling = nearEnd && state.hasMore && !filters.narrowing && !state.moreFailed
    LaunchedEffect(loadsByScrolling, state.items) { if (loadsByScrolling) onLoadMore() }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        // Always a scrolling list, so pulling works in every state.
        LazyColumn(
            state = listState,
            modifier = Modifier.align(Alignment.TopCenter).widthIn(max = Dimens.MaxContentWidth).fillMaxSize(),
            contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = Dimens.SpaceXs, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            item(key = "shortcuts") { header() }
            if (signedOut) {
                item(key = "signed out") {
                    ExploEmptyState(
                        icon = Icons.Default.Lock,
                        title = "Sign in to see $noun.",
                        message = "Travel stories and reviews are shared between members.",
                        actionLabel = "Go to Profile",
                        onAction = onOpenProfile
                    )
                }
                return@LazyColumn
            }

            item(key = "filters") { FilterBar(filters, showRating) }
            notice?.let { item(key = "notice") { SocialMessage(it, isError = true) } }
            if (state.offline && state.items.isNotEmpty()) {
                item(key = "offline") { SocialMessage("You're offline. Showing saved $noun.") }
            }
            // Items already on screen stay below the message.
            if (state.failed) {
                item(key = "failed") {
                    ExploErrorState(
                        title = "Couldn't load $noun.",
                        message = "Please check your internet connection and try again.",
                        onRetry = onRefresh
                    )
                }
            }

            when {
                state.failed && state.items.isEmpty() -> Unit
                state.loading -> item(key = "loading") {
                    ExploSkeletonList(rows = 3, rowHeight = 148.dp, description = "Loading $noun")
                }
                state.items.isEmpty() && !state.hasMore -> item(key = "empty") { empty() }
                shown.isEmpty() -> item(key = "no match") {
                    ExploEmptyState(
                        icon = Icons.Default.SearchOff,
                        title = "No matches in the latest ${state.items.size} $noun.",
                        actionLabel = if (filters.narrowing) "Clear filters" else null,
                        onAction = filters::clearNarrowing
                    )
                }
                else -> {
                    if (filters.sort == FeedSort.Popular) item(key = "popular") {
                        Text(
                            "Most liked of the latest ${state.items.size} $noun",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(shown, key = { "item " + key(it) }) { card(it) }
                }
            }
            if (state.items.isNotEmpty() || state.hasMore) {
                item(key = "footer") { ListEnd(state, filters, noun, onLoadMore) }
            }
        }
    }
}

@Composable
private fun <T> ListEnd(state: FeedListState<T>, filters: FeedFilters, noun: String, onLoadMore: () -> Unit) {
    Box(Modifier.fillMaxWidth().heightIn(min = Dimens.TouchTarget), contentAlignment = Alignment.Center) {
        when {
            state.loadingMore -> CircularProgressIndicator(Modifier.size(Dimens.IconMd))
            state.moreFailed -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Couldn't load more $noun.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
                TextButton(onClick = onLoadMore) { Text("Retry") }
            }
            state.hasMore -> TextButton(onClick = onLoadMore) {
                Text(if (filters.narrowing) "Search older $noun" else "Load more")
            }
            state.offline -> EndNote("Reconnect and refresh to see more.")
            filters.sort == FeedSort.Latest && !filters.narrowing -> EndNote("You're all caught up.")
        }
    }
}

@Composable
private fun EndNote(text: String) = Text(
    text,
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    textAlign = TextAlign.Center
)

@Composable
private fun FilterBar(filters: FeedFilters, showRating: Boolean) {
    val focus = LocalFocusManager.current
    Column(verticalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
        OutlinedTextField(
            value = filters.query,
            onValueChange = { filters.query = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search by destination") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
                if (filters.query.isNotEmpty()) {
                    IconButton(onClick = { filters.query = "" }) { Icon(Icons.Default.Close, contentDescription = "Clear search") }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
            shape = MaterialTheme.shapes.large,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FeedScope.entries.forEach { scope ->
                FilterChip(
                    selected = filters.scope == scope,
                    onClick = { filters.scope = scope },
                    label = { Text(scope.name) }
                )
            }
            ChoiceChip(
                label = filters.sort.name,
                changed = filters.sort != FeedSort.Latest,
                icon = Icons.AutoMirrored.Filled.Sort,
                options = FeedSort.entries.map { it.name },
                onChoose = { filters.sort = FeedSort.entries[it] }
            )
            if (showRating) {
                val ratings = listOf(0, 3, 4, 5)
                fun name(rating: Int) = when (rating) {
                    0 -> "Any rating"
                    5 -> "5 stars"
                    else -> "$rating stars and up"
                }
                ChoiceChip(
                    label = name(filters.minRating),
                    changed = filters.minRating > 0,
                    icon = Icons.Default.Star,
                    options = ratings.map(::name),
                    onChoose = { filters.minRating = ratings[it] }
                )
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    changed: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    options: List<String>,
    onChoose: (Int) -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = changed,
            onClick = { open = true },
            label = { Text(label) },
            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(Dimens.IconSm)) }
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEachIndexed { index, option ->
                DropdownMenuItem(
                    text = { Text(option, fontWeight = if (option == label) FontWeight.Bold else FontWeight.Normal) },
                    onClick = {
                        open = false
                        onChoose(index)
                    }
                )
            }
        }
    }
}

private const val LOAD_AHEAD = 4
