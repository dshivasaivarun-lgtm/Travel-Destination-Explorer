package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.FriendshipStatus
import com.pes.travelexplorer.data.model.UserProfile
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploAvatar
import com.pes.travelexplorer.ui.components.ExploCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FindFriendsScreen(
    viewModel: SocialFriendsViewModel = viewModel(),
    onBack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val results by viewModel.searchResults.collectAsState()
    val statuses by viewModel.statuses.collectAsState()
    val loading by viewModel.loading.collectAsState()
    val msg by viewModel.message.collectAsState()

    val repository = remember { SocialRepository() }
    var currentUserProfile by remember { mutableStateOf<UserProfile?>(null) }

    LaunchedEffect(Unit) {
        val uid = repository.currentUid
        if (uid != null) {
            repository.getProfile(uid).onSuccess { prof ->
                currentUserProfile = prof
            }
        }
    }


    Scaffold(
        topBar = { ExploTopBar(title = "Find People", subtitle = "Search travelers and add friends", onBack = onBack) }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        viewModel.search(it)
                    },
                    label = { Text("Search by username or name...") },
                    leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = {
                                searchQuery = ""
                                viewModel.search("")
                            }) { Icon(Icons.Default.Close, contentDescription = "Clear search") }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large
                )
            }

            // Display Current User's Profile / Username Banner
            currentUserProfile?.let { myProf ->
                item {
                    ExploCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(Dimens.SpaceMd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd)
                        ) {
                            ExploAvatar(emoji = myProf.safeAvatarEmoji(), size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Your Profile Username", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                Text("@${myProf.username.ifBlank { "traveler" }} (${myProf.displayName.ifBlank { "Traveler" }})", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            }
                        }
                    }
                }
            }

            msg?.let {
                item { SocialMessage(it) }
            }

            if (loading) {
                item { ExploSkeletonList(rows = 3, description = "Searching") }
            } else if (results.isEmpty()) {
                item {
                    ExploEmptyState(
                        icon = Icons.Default.PersonSearch,
                        title = if (searchQuery.isBlank()) "Discover fellow travelers" else "No travelers found",
                        message = if (searchQuery.isBlank()) "Type a username or display name." else "Nothing matches '$searchQuery'."
                    )
                }
            } else {
                items(results, key = { it.uid }) { user ->
                    val relation = statuses[user.uid]?.status ?: FriendshipStatus.NOT_FRIENDS
                    val pendingIncoming = statuses[user.uid]?.pendingRequest
                    ExploCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier
                                .padding(Dimens.SpaceMd)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ExploAvatar(emoji = user.safeAvatarEmoji(), size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = user.displayName.ifBlank { "Traveler" }, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(text = "@${user.username.ifBlank { "user" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }

                            when (relation) {
                                FriendshipStatus.FRIENDS -> OutlinedButton(onClick = {}, enabled = false) { Text("Friends") }
                                FriendshipStatus.REQUEST_SENT -> OutlinedButton(onClick = {}, enabled = false) { Text("Requested") }
                                FriendshipStatus.REQUEST_RECEIVED -> Button(
                                    onClick = { viewModel.acceptRequest(user.uid) },
                                    enabled = pendingIncoming != null
                                ) { Text("Accept") }
                                FriendshipStatus.BLOCKED -> OutlinedButton(onClick = {}, enabled = false) { Text("Unavailable") }
                                else -> Button(onClick = { viewModel.sendRequest(user) }) {
                                    Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(Dimens.IconSm))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Add Friend")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
