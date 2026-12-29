package com.pes.travelexplorer.ui.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import com.pes.travelexplorer.data.model.NotificationItem
import com.pes.travelexplorer.data.model.NotificationType
import com.pes.travelexplorer.data.model.notificationMessage
import com.pes.travelexplorer.data.model.notificationRoute
import com.pes.travelexplorer.ui.components.ExploCard
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.components.ExploErrorState
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.theme.Dimens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel,
    onBack: () -> Unit = {},
    onOpen: (route: String) -> Unit = {}
) {
    val state by viewModel.state.collectAsState()

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Notifications",
                subtitle = if (state.unread == 0) "All caught up" else "${state.unread} unread",
                onBack = onBack,
                actions = {
                    if (state.unread > 0) {
                        TextButton(onClick = viewModel::markAllRead) { Text("Mark All Read") }
                    }
                }
            )
        }
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
            onRefresh = viewModel::refresh,
            modifier = Modifier.fillMaxSize().padding(padding)
        ) {
            // Always a scrolling list, so pulling works in every state.
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(Dimens.ScreenPadding),
                verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
            ) {
                state.message?.let { item { SocialMessage(it, isError = true) } }
                if (state.uid != null) item { PhoneNotificationsOffCard() }
                if (state.offline && state.items.isNotEmpty()) {
                    item { SocialMessage("You're offline. Showing saved notifications.") }
                }
                if (state.loadFailed) {
                    item {
                        ExploErrorState(
                            title = "Couldn't load notifications.",
                            message = "Please check your internet connection and try again.",
                            onRetry = viewModel::retry
                        )
                    }
                }

                when {
                    state.loading -> item { ExploSkeletonList(rows = 5, description = "Loading notifications") }
                    state.items.isEmpty() && !state.loadFailed -> item {
                        ExploEmptyState(
                            icon = Icons.Default.NotificationsNone,
                            title = if (state.offline) "Waiting for connection" else "No notifications yet.",
                            message = when {
                                state.uid == null -> "Sign in to see your notifications."
                                state.offline -> "Notifications appear when you're back online."
                                else -> "Friend requests, likes and comments show up here."
                            }
                        )
                    }
                    else -> items(state.items, key = { it.notification.notificationId }) { item ->
                        NotificationRow(
                            item = item,
                            onClick = {
                                if (!item.isRead) viewModel.markRead(item)
                                notificationRoute(item.notification)?.let(onOpen)
                            },
                            onDelete = { viewModel.delete(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NotificationRow(item: NotificationItem, onClick: () -> Unit, onDelete: () -> Unit) {
    val notification = item.notification
    ExploCard(
        modifier = Modifier.fillMaxWidth(),
        containerColor = if (item.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
        onClick = onClick
    ) {
        val content = if (item.isRead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer
        Row(
            modifier = Modifier
                .padding(start = Dimens.SpaceMd, top = Dimens.SpaceSm, bottom = Dimens.SpaceSm, end = Dimens.SpaceXs)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val icon = when (notification.type) {
                NotificationType.FRIEND_REQUEST -> Icons.Default.PersonAdd
                NotificationType.FRIEND_ACCEPT -> Icons.Default.People
                NotificationType.POST_LIKE -> Icons.Default.Favorite
                in NotificationType.COMMENTS -> Icons.Default.ChatBubbleOutline
                NotificationType.REVIEW_LIKE -> Icons.Default.Star
                else -> Icons.Default.Notifications
            }
            Icon(icon, contentDescription = if (item.isRead) null else "Unread", tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    notificationMessage(notification),
                    fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.Bold,
                    style = MaterialTheme.typography.bodyMedium,
                    color = content
                )
                Text(
                    android.text.format.DateUtils.getRelativeTimeSpanString(notification.createdAt).toString(),
                    style = MaterialTheme.typography.labelSmall,
                    color = content
                )
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = content.copy(alpha = 0.6f))
            }
        }
    }
}
