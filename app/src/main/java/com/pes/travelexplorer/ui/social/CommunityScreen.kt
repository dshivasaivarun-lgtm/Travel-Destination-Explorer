package com.pes.travelexplorer.ui.social

import androidx.compose.material3.FilterChip
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import com.pes.travelexplorer.data.model.PostAudience
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Public
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pes.travelexplorer.data.model.SocialPost
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploSectionHeader

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityScreen(
    viewModel: CommunityViewModel = androidx.lifecycle.viewmodel.compose.viewModel(),
    onOpenFindFriends: () -> Unit = {},
    onOpenFriends: () -> Unit = {},
    onOpenFriendRequests: () -> Unit = {},
    onOpenFriendsActivity: () -> Unit = {},
    onOpenPrivacySettings: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenEditProfile: () -> Unit = {},
    onOpenProfile: () -> Unit = {},
    onOpenPostDetail: (String) -> Unit = {}
) {
    val posts by viewModel.posts.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val error by viewModel.error.collectAsState()

    var selectedFilter by rememberSaveable { mutableIntStateOf(0) }
    val filters = listOf("All Public", "Friends' Posts", "My Posts")

    var showCreateDialog by rememberSaveable { mutableStateOf(false) }
    // Null until the user picks; the composer then shows the preselected audience.
    var chosenAudience by rememberSaveable { mutableStateOf<String?>(null) }
    var content by rememberSaveable { mutableStateOf("") }
    var destination by rememberSaveable { mutableStateOf("") }
    var country by rememberSaveable { mutableStateOf("") }

    val currentUid = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid

    val filteredPosts = remember(posts, selectedFilter, currentUid) {
        when (selectedFilter) {
            1 -> posts.filter { it.visibility == "FRIENDS" }
            2 -> posts.filter { it.authorUid == currentUid }
            else -> posts
        }
    }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Travel Community",
                subtitle = "Stories & social connection",
                actions = {
                    IconButton(onClick = onOpenNotifications) {
                        Icon(imageVector = Icons.Default.Notifications, contentDescription = "Notifications")
                    }
                    IconButton(onClick = onOpenProfile) {
                        Icon(imageVector = Icons.Default.AccountCircle, contentDescription = "Profile", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ) {
                Icon(imageVector = Icons.Default.Add, contentDescription = "Create Post")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = Dimens.ScreenPadding, end = Dimens.ScreenPadding, top = Dimens.SpaceSm, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
                    item { ActionChip(label = "Find People", icon = Icons.Default.PersonAdd, onClick = onOpenFindFriends) }
                    item { ActionChip(label = "My Friends", icon = Icons.Default.People, onClick = onOpenFriends) }
                    item { ActionChip(label = "Requests", icon = Icons.Default.PersonSearch, onClick = onOpenFriendRequests) }
                    item { ActionChip(label = "Activity", icon = Icons.Default.MenuBook, onClick = onOpenFriendsActivity) }
                    item { ActionChip(label = "Privacy", icon = Icons.Default.Security, onClick = onOpenPrivacySettings) }
                    item { ActionChip(label = "Edit Profile", icon = Icons.Default.Edit, onClick = onOpenEditProfile) }
                }
            }

            item {
                PrimaryScrollableTabRow(
                    selectedTabIndex = selectedFilter,
                    edgePadding = 0.dp,
                    containerColor = MaterialTheme.colorScheme.background,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    filters.forEachIndexed { index, title ->
                        Tab(
                            selected = selectedFilter == index,
                            onClick = { selectedFilter = index },
                            text = { Text(title, fontWeight = FontWeight.SemiBold) }
                        )
                    }
                }
            }

            error?.let { message ->
                item { SocialMessage(message, isError = true) }
            }

            when {
                loading && posts.isEmpty() -> item {
                    ExploSkeletonList(rows = 3, rowHeight = 128.dp, description = "Loading posts")
                }
                filteredPosts.isEmpty() -> item {
                    ExploEmptyState(
                        icon = Icons.Default.Public,
                        title = "No travel posts found in this view.",
                        message = when (selectedFilter) {
                            1 -> "Friends-only posts from your friends appear here."
                            2 -> "Share a story or tip from your travels."
                            else -> "Be the first to share a travel story."
                        },
                        actionLabel = if (selectedFilter == 1) "Find People" else "Create post",
                        onAction = if (selectedFilter == 1) onOpenFindFriends else ({ showCreateDialog = true })
                    )
                }
                else -> {
                    item {
                        Text(
                            "${filteredPosts.size} " + if (filteredPosts.size == 1) "story" else "stories",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    items(filteredPosts, key = { it.postId }) { post ->
                        PostCard(post = post, onClick = { onOpenPostDetail(post.postId) })
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        val preselected by viewModel.preselectedAudience.collectAsState()
        LaunchedEffect(Unit) { viewModel.loadPreselectedAudience() }
        val audience = chosenAudience ?: preselected
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("Share Travel Experience") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
                ) {
                    OutlinedTextField(
                        value = destination,
                        onValueChange = { destination = it },
                        label = { Text("Destination Name (e.g. Paris)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Country (e.g. France)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Write your story or travel tip...") },
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        shape = MaterialTheme.shapes.medium
                    )
                    Text("Who can see this post", style = MaterialTheme.typography.titleSmall)
                    AudienceChips(selected = audience, onSelect = { chosenAudience = it })
                    Text(
                        "Destination and story are required.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !loading && content.isNotBlank() && destination.isNotBlank() && audience != null,
                    onClick = {
                        viewModel.createPost(content, destination, country, audience ?: return@Button)
                        chosenAudience = null
                        showCreateDialog = false
                        content = ""
                        destination = ""
                        country = ""
                    }
                ) {
                    Text("Publish Post")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun ActionChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = Dimens.TouchTarget)
                .padding(horizontal = Dimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, modifier = Modifier.size(Dimens.IconSm), tint = MaterialTheme.colorScheme.primary)
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

/** Status or error line shared by the social screens. */
@Composable
internal fun SocialMessage(text: String, isError: Boolean = false) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = if (isError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
    ) {
        Text(
            text,
            modifier = Modifier.padding(Dimens.SpaceMd),
            style = MaterialTheme.typography.bodyMedium,
            color = if (isError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

/** Picks the audience of one post. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudienceChips(selected: String?, onSelect: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)) {
        PostAudience.all.forEach { audience ->
            FilterChip(
                selected = selected == audience,
                onClick = { onSelect(audience) },
                label = { Text(audienceLabel(audience)) }
            )
        }
    }
}

internal fun audienceLabel(audience: String): String = when (audience) {
    PostAudience.FRIENDS -> "Friends only"
    PostAudience.PRIVATE -> "Only me"
    else -> "Public"
}

/** Shows who can see a piece of content. */
@Composable
internal fun VisibilityBadge(visibility: String) {
    val (icon, label) = when (visibility) {
        "FRIENDS" -> Icons.Default.People to "Friends only"
        "PRIVATE" -> Icons.Default.Lock to "Only me"
        else -> Icons.Default.Public to "Public"
    }
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = MaterialTheme.shapes.extraSmall) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.SpaceSm, vertical = Dimens.SpaceXs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PostCard(post: SocialPost, onClick: () -> Unit = {}) {
    ExploCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.padding(Dimens.CardPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ExploAvatar(emoji = post.authorAvatarEmoji, size = 40.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = post.authorName.ifBlank { "Traveler" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "@${post.authorUsername.ifBlank { "traveler" }} • ${android.text.format.DateFormat.format("MMM dd", post.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                VisibilityBadge(post.visibility)
            }

            if (post.destinationName.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)
                ) {
                    Icon(Icons.Default.Place, contentDescription = null, modifier = Modifier.size(Dimens.IconSm), tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = listOf(post.destinationName, post.country).filter { it.isNotBlank() }.joinToString(", "),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Text(text = post.content, style = MaterialTheme.typography.bodyMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceLg),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PostCount(Icons.Default.FavoriteBorder, post.likeCount, "likes")
                PostCount(Icons.Default.ChatBubbleOutline, post.commentCount, "comments")
            }
        }
    }
}

@Composable
private fun PostCount(icon: androidx.compose.ui.graphics.vector.ImageVector, count: Int, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceXs)) {
        Icon(imageVector = icon, contentDescription = label, modifier = Modifier.size(Dimens.IconSm), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = "$count", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
