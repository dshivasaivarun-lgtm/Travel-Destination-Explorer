package com.pes.travelexplorer.ui.social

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
        topBar = {
            TopAppBar(
                title = { Text("Find Travelers & Friends", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Display Current User's Profile / Username Banner
            currentUserProfile?.let { myProf ->
                ExploCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExploAvatar(
                            emoji = myProf.safeAvatarEmoji(),
                            size = 44.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Your Profile Username", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
                            Text("@${myProf.username.ifBlank { "traveler" }} (${myProf.displayName.ifBlank { "Traveler" }})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = {
                    searchQuery = it
                    viewModel.search(it)
                },
                label = { Text("Search by username or name...") },
                leadingIcon = { Icon(imageVector = Icons.Default.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            )

            msg?.let {
                Text(text = it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxWidth().height(100.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (results.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        if (searchQuery.isBlank()) "Type a username or display name to discover fellow travelers." else "No travelers found matching '$searchQuery'.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(results, key = { it.uid }) { user ->
                        val relation = statuses[user.uid]?.status ?: FriendshipStatus.NOT_FRIENDS
                        val pendingIncoming = statuses[user.uid]?.pendingRequest
                        ExploCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .padding(16.dp)
                                    .fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    ExploAvatar(emoji = user.safeAvatarEmoji(), size = 40.dp)
                                    Column {
                                        Text(text = user.displayName.ifBlank { "Traveler" }, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                        Text(text = "@${user.username.ifBlank { "user" }}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }

                                when (relation) {
                                    FriendshipStatus.FRIENDS -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(10.dp)) { Text("Friends") }
                                    FriendshipStatus.REQUEST_SENT -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(10.dp)) { Text("Requested") }
                                    FriendshipStatus.REQUEST_RECEIVED -> Button(
                                        onClick = { viewModel.acceptRequest(user.uid) },
                                        enabled = pendingIncoming != null,
                                        shape = RoundedCornerShape(10.dp)
                                    ) { Text("Accept Request") }
                                    FriendshipStatus.BLOCKED -> OutlinedButton(onClick = {}, enabled = false, shape = RoundedCornerShape(10.dp)) { Text("Unavailable") }
                                    else -> Button(
                                        onClick = { viewModel.sendRequest(user) },
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(imageVector = Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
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
}
