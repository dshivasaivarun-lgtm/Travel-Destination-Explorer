package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.ui.components.ExploTopBar
import com.pes.travelexplorer.ui.components.ExploSkeletonList
import com.pes.travelexplorer.ui.components.ExploEmptyState
import com.pes.travelexplorer.ui.theme.Dimens
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pes.travelexplorer.data.model.SocialNotification
import com.pes.travelexplorer.data.repository.SocialRepository
import com.pes.travelexplorer.ui.components.ExploCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class NotificationsViewModel(
    private val repository: SocialRepository = SocialRepository()
) : ViewModel() {
    private val _notifications = MutableStateFlow<List<SocialNotification>>(emptyList())
    val notifications: StateFlow<List<SocialNotification>> = _notifications.asStateFlow()

    private val _loading = MutableStateFlow(false)
    val loading: StateFlow<Boolean> = _loading.asStateFlow()

    init {
        loadNotifications()
    }

    fun loadNotifications() {
        viewModelScope.launch {
            _loading.value = true
            val uid = repository.currentUid
            if (uid != null) {
                repository.getNotifications(uid).onSuccess { _notifications.value = it }
            }
            _loading.value = false
        }
    }

    fun markAsRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(notificationId).onSuccess { loadNotifications() }
        }
    }

    fun markAllAsRead() {
        viewModelScope.launch {
            repository.markAllNotificationsAsRead().onSuccess { loadNotifications() }
        }
    }

    fun deleteNotification(notificationId: String) {
        viewModelScope.launch {
            repository.deleteNotification(notificationId).onSuccess { loadNotifications() }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel = viewModel(),
    onBack: () -> Unit = {},
    onNavigateToDetail: (type: String, relatedId: String) -> Unit = { _, _ -> }
) {
    val notifications by viewModel.notifications.collectAsState()
    val loading by viewModel.loading.collectAsState()

    val unreadCount = notifications.count { !it.isRead }

    Scaffold(
        topBar = {
            ExploTopBar(
                title = "Notifications",
                subtitle = "$unreadCount unread",
                onBack = onBack,
                actions = {
                    if (unreadCount > 0) {
                        TextButton(onClick = { viewModel.markAllAsRead() }) {
                            Text("Mark All Read")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(Dimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(Dimens.SpaceSm)
        ) {
            if (loading && notifications.isEmpty()) {
                item { ExploSkeletonList(rows = 5, description = "Loading notifications") }
            } else if (notifications.isEmpty()) {
                item {
                    ExploEmptyState(
                        icon = Icons.Default.NotificationsNone,
                        title = "No notifications yet.",
                        message = "Friend requests, likes and comments show up here."
                    )
                }
            } else {
                items(notifications, key = { it.notificationId }) { notif ->
                    ExploCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = if (notif.isRead) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer,
                        onClick = {
                            if (!notif.isRead) viewModel.markAsRead(notif.notificationId)
                            onNavigateToDetail(notif.type, notif.relatedId)
                        }
                    ) {
                        val content = if (notif.isRead) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimaryContainer
                        Row(
                            modifier = Modifier
                                .padding(start = Dimens.SpaceMd, top = Dimens.SpaceSm, bottom = Dimens.SpaceSm, end = Dimens.SpaceXs)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(Dimens.SpaceMd),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val (icon, text) = when (notif.type) {
                                "FRIEND_REQUEST" -> Icons.Default.PersonAdd to "${notif.actorName} sent you a friend request."
                                "FRIEND_ACCEPT" -> Icons.Default.People to "${notif.actorName} accepted your friend request."
                                "POST_LIKE" -> Icons.Default.Favorite to "${notif.actorName} liked your post."
                                "POST_COMMENT" -> Icons.Default.ChatBubbleOutline to "${notif.actorName} commented on your post."
                                else -> Icons.Default.Notifications to "${notif.actorName} interacted with your profile."
                            }
                            Icon(icon, contentDescription = if (notif.isRead) null else "Unread", tint = MaterialTheme.colorScheme.primary)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text, fontWeight = if (!notif.isRead) FontWeight.Bold else FontWeight.Normal, style = MaterialTheme.typography.bodyMedium, color = content)
                                Text("Tap to view", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary.takeIf { notif.isRead } ?: content)
                            }

                            IconButton(onClick = { viewModel.deleteNotification(notif.notificationId) }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Delete", tint = content.copy(alpha = 0.6f))
                            }
                        }
                    }
                }
            }
        }
    }
}
