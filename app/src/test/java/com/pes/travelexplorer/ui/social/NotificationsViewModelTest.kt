package com.pes.travelexplorer.ui.social

import com.pes.travelexplorer.data.model.SocialNotification
import com.pes.travelexplorer.data.repository.NotificationSnapshot
import com.pes.travelexplorer.data.repository.NotificationSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {

    private class FakeSource : NotificationSource {
        val lists = mutableMapOf<String, MutableSharedFlow<NotificationSnapshot>>()
        val active = mutableSetOf<String>()
        val calls = mutableListOf<String>()
        var fail = false
        var listFails = false

        fun list(uid: String) = lists.getOrPut(uid) { MutableSharedFlow(replay = 1) }

        override fun observeNotifications(uid: String): Flow<NotificationSnapshot> = flow {
            if (listFails) error("denied")
            active.add(uid)
            try {
                list(uid).collect { emit(it) }
            } finally {
                active.remove(uid)
            }
        }

        override fun observeUnreadNotifications(uid: String): Flow<List<SocialNotification>> = flow {
            list(uid).collect { snapshot -> emit(snapshot.items.filter { !it.isRead }) }
        }

        private fun result(call: String): Result<Unit> {
            calls.add(call)
            return if (fail) Result.failure(Exception("no")) else Result.success(Unit)
        }

        override suspend fun refreshNotifications(uid: String) =
            if (fail) Result.failure(Exception("offline")) else Result.success(NotificationSnapshot(listOf(note("r"))))

        override suspend fun markNotificationsRead(uid: String, ids: List<String>) = result("read $uid $ids")
        override suspend fun markAllNotificationsRead(uid: String) = result("readAll $uid")
        override suspend fun deleteNotifications(uid: String, ids: List<String>) = result("delete $uid $ids")
    }

    private companion object {
        fun note(id: String, read: Boolean = false) =
            SocialNotification(notificationId = id, actorUid = id, type = "POST_LIKE", relatedId = "p", isRead = read)
    }

    private val dispatcher = StandardTestDispatcher()
    private val source = FakeSource()
    private val uids = MutableStateFlow<String?>("alice")

    @Before
    fun setUp() = Dispatchers.setMain(dispatcher)

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.model(): NotificationsViewModel =
        NotificationsViewModel(source, uids).also { runCurrent() }

    private fun TestScope.send(uid: String, vararg notes: SocialNotification, fromCache: Boolean = false) {
        source.list(uid).tryEmit(NotificationSnapshot(notes.toList(), fromCache))
        runCurrent()
    }

    @Test
    fun listAndBadgeFollowTheListener() = runTest(dispatcher) {
        val model = model()
        assertTrue(model.state.value.loading)
        send("alice", note("1"), note("2", read = true))
        assertEquals(2, model.state.value.items.size)
        assertEquals(1, model.state.value.unread)
        send("alice", note("1", read = true))
        assertEquals(0, model.state.value.unread)
    }

    @Test
    fun switchingAccountShowsNothingFromThePreviousOne() = runTest(dispatcher) {
        val model = model()
        send("alice", note("secret"))

        uids.value = null
        runCurrent()
        assertTrue(model.state.value.items.isEmpty())
        assertEquals(0, model.state.value.unread)
        assertTrue(source.active.isEmpty())

        uids.value = "bob"
        runCurrent()
        assertEquals(setOf("alice").intersect(source.active), emptySet<String>())
        send("alice", note("late"))
        assertTrue(model.state.value.items.isEmpty())
        send("bob", note("own"))
        assertEquals(listOf("own"), model.state.value.items.map { it.notification.notificationId })
    }

    @Test
    fun offlineNoticeAppearsOnlyIfTheServerStaysSilent() = runTest(dispatcher) {
        val model = model()
        send("alice", note("1"), fromCache = true)
        assertFalse(model.state.value.offline)
        advanceTimeBy(3_001)
        runCurrent()
        assertTrue(model.state.value.offline)
        send("alice", note("1"), note("2"))
        assertFalse(model.state.value.offline)
    }

    @Test
    fun failuresAreShownAndRetryRecovers() = runTest(dispatcher) {
        source.listFails = true
        val model = model()
        assertTrue(model.state.value.loadFailed)
        source.listFails = false
        model.retry()
        runCurrent()
        send("alice", note("1"))
        assertFalse(model.state.value.loadFailed)

        source.fail = true
        model.refresh()
        runCurrent()
        assertNotNull(model.state.value.message)
        assertEquals(1, model.state.value.items.size)
        model.delete(model.state.value.items[0])
        runCurrent()
        assertNotNull(model.state.value.message)
    }

    @Test
    fun actionsNameTheCurrentAccount() = runTest(dispatcher) {
        val model = model()
        send("alice", note("1"))
        model.markRead(model.state.value.items[0])
        model.markAllRead()
        model.delete(model.state.value.items[0])
        runCurrent()
        assertEquals(listOf("read alice [1]", "readAll alice", "delete alice [1]"), source.calls)
    }
}
