package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.ACCESS
import ch.elodin.realmquill.chat.BO_ID
import ch.elodin.realmquill.chat.DM_ID
import ch.elodin.realmquill.chat.OWN_ID
import ch.elodin.realmquill.chat.ROOM
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatParticipant
import ch.elodin.realmquill.chat.info
import ch.elodin.realmquill.chat.message
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatRoomSessionTest {

    private val api = FakeChatApi()
    private val received = mutableListOf<ChatMessage>()

    private fun TestScope.openSession(): ChatRoomSession {
        val session = ChatRoomSession(api, backgroundScope, RECONNECT_DELAY_MS)
        backgroundScope.launch { session.incoming.collect { received += it } }
        session.open(ACCESS)
        runCurrent()
        return session
    }

    @Test
    fun ready_loadsTheHistory_andPushedMessagesOfOthersAreAnnounced() = runTest {
        api.stored += listOf(message(1, DM_ID), message(2, OWN_ID))
        val session = openSession()
        assertEquals(ROOM, session.state.value.room)
        assertEquals(Connection.CONNECTING, session.state.value.connection)

        api.listeners.single().onReady()
        runCurrent()
        assertEquals(Connection.CONNECTED, session.state.value.connection)
        assertEquals(listOf(1L, 2L), session.state.value.messages.map { it.id })
        assertEquals(listOf(0L), api.afterIds)
        assertEquals("newest id of the first load", 2L, session.state.value.historyId)
        assertTrue("the history gives no notification", received.isEmpty())

        api.listeners.single().onMessage(message(3, BO_ID))
        api.listeners.single().onMessage(message(3, BO_ID))
        api.listeners.single().onMessage(message(4, OWN_ID))
        runCurrent()
        assertEquals(listOf(1L, 2L, 3L, 4L), session.state.value.messages.map { it.id })
        assertEquals(listOf(3L), received.map { it.id })
    }

    @Test
    fun joinInfo_loadsTheParticipantsAgain() = runTest {
        val session = openSession()
        api.listeners.single().onReady()
        runCurrent()

        val cara = ChatParticipant(4L, "Cara", gameMaster = false)
        api.room = ROOM.copy(participants = ROOM.participants + cara)
        api.listeners.single().onMessage(info("Cara ist beigetreten."))
        runCurrent()

        assertEquals(cara, session.state.value.room?.participants?.last())
        assertTrue(received.isEmpty())
    }

    @Test
    fun afterABreak_itConnectsAgain_andLoadsOnlyTheMissedMessages() = runTest {
        api.stored += message(1, DM_ID)
        val session = openSession()
        api.listeners.single().onReady()
        runCurrent()

        api.listeners.single().onClosed(ChatApiException(ChatProblem(ProblemKind.NETWORK)))
        runCurrent()
        assertEquals(Connection.WAITING, session.state.value.connection)
        assertEquals(1, api.closedStreams)

        api.stored += message(2, BO_ID, "verpasst")
        advanceTimeBy(RECONNECT_DELAY_MS + 1)
        runCurrent()
        assertEquals(2, api.listeners.size)
        api.listeners.last().onReady()
        runCurrent()

        assertEquals(listOf(0L, 1L), api.afterIds)
        assertEquals(listOf(1L, 2L), session.state.value.messages.map { it.id })
        assertEquals(listOf("verpasst"), received.map { it.text })
        assertEquals(Connection.CONNECTED, session.state.value.connection)
    }

    @Test
    fun deniedToken_stopsWithoutNewAttempts() = runTest {
        api.roomFailure = ChatApiException(ChatProblem(ProblemKind.DENIED))
        val session = openSession()

        assertTrue(session.state.value.denied)
        advanceTimeBy(RECONNECT_DELAY_MS * 3)
        runCurrent()
        assertTrue(api.listeners.isEmpty())
    }

    @Test
    fun sentMessage_isShownOnce_andCloseEndsTheConnection() = runTest {
        val session = openSession()
        api.listeners.single().onReady()
        runCurrent()

        assertTrue(session.sendText("Hallo", listOf(BO_ID)))
        api.listeners.single().onMessage(api.stored.single())
        runCurrent()
        assertEquals(listOf("Hallo"), session.state.value.messages.map { it.text })

        session.close()
        runCurrent()
        assertEquals(1, api.closedStreams)
        assertEquals(RoomState(), session.state.value)
        assertFalse(session.sendText("weg", emptyList()))
    }

    @Test
    fun openingTheSameAccessAgain_keepsTheConnection() = runTest {
        val session = openSession()
        session.open(ACCESS)
        runCurrent()
        assertEquals(1, api.listeners.size)
        assertEquals(0, api.closedStreams)
    }

    private companion object {
        const val RECONNECT_DELAY_MS = 1_000L
    }
}
