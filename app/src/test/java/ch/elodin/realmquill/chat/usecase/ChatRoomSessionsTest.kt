package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.BO_ID
import ch.elodin.realmquill.chat.DM_ID
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.message
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatRoomSessionsTest {

    private val api = FakeChatApi()
    private val first = ChatAccess("https://realmquill.com", "token-1")
    private val second = ChatAccess("https://realmquill.com", "token-2")

    @Test
    fun keepOpen_opensOneConnectionPerRoom_andKeepsRunningOnes() = runTest {
        val sessions = ChatRoomSessions(api, backgroundScope)

        sessions.keepOpen(listOf(first))
        runCurrent()
        val firstSession = sessions.session(first.token)
        sessions.keepOpen(listOf(first, second))
        runCurrent()

        assertSame("a running connection is not opened again", firstSession, sessions.session(first.token))
        assertEquals(2, api.listeners.size)
    }

    @Test
    fun keepOpen_closesTheConnectionOfARemovedRoom() = runTest {
        val sessions = ChatRoomSessions(api, backgroundScope)
        sessions.keepOpen(listOf(first, second))
        runCurrent()

        sessions.keepOpen(listOf(second))
        runCurrent()

        assertEquals(setOf(second.token), sessions.sessions.value.keys)
        assertEquals(1, api.closedStreams)
    }

    @Test
    fun incoming_carriesTheTokenOfTheRoom() = runTest {
        val sessions = ChatRoomSessions(api, backgroundScope)
        val received = mutableListOf<RoomMessage>()
        sessions.keepOpen(listOf(first))
        runCurrent()
        backgroundScope.launch { sessions.incoming.collect { received += it } }
        runCurrent()
        api.listeners.single().onReady()
        runCurrent()

        api.listeners.single().onMessage(message(1, BO_ID))
        api.listeners.single().onMessage(message(2, DM_ID))
        runCurrent()

        assertEquals(listOf(first.token, first.token), received.map { it.token })
        assertEquals(listOf(1L, 2L), received.map { it.message.id })
    }
}
