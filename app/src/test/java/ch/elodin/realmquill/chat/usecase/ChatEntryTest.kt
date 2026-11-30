package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.ROOM
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.SavedRoom
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatEntryTest {

    private class MemoryStore : ChatAccessStore {
        var profile = ChatProfile.EMPTY
        override fun load() = profile
        override fun save(profile: ChatProfile) {
            this.profile = profile
        }
    }

    private val api = FakeChatApi()
    private val store = MemoryStore()
    private val chatEntry = ChatEntry(api, store, SERVER_URL)

    @Test
    fun saveName_trimsTheName() {
        chatEntry.saveName("  Anna ")
        assertEquals("Anna", store.profile.name)
    }

    @Test
    fun join_usesTheFixedServer_andTheNameOfTheProfile_andAddsTheRoom() = runTest {
        chatEntry.saveName("Anna")

        val room = chatEntry.join(" k7mpq2 ")

        assertEquals(Triple(SERVER_URL, "K7MPQ2", "Anna"), api.lastJoin)
        assertEquals(SavedRoom(ChatAccess(SERVER_URL, FakeChatApi.TOKEN), ROOM.sessionId, ROOM.sessionName, ROOM.joinCode), room)
        assertEquals(listOf(room), store.profile.rooms)
    }

    @Test
    fun join_ofTheSameRoomAgain_replacesTheOldAccess_andKeepsOtherRooms() = runTest {
        val other = savedRoom("token-other", sessionId = 99L)
        val old = savedRoom("token-old", sessionId = ROOM.sessionId)
        store.profile = ChatProfile("Anna", listOf(other, old))

        val room = chatEntry.join("K7MPQ2")

        assertEquals(listOf(room.token, "token-other"), store.profile.rooms.map { it.token })
    }

    @Test
    fun leave_removesOnlyThisRoom_andKeepsTheName() {
        store.profile = ChatProfile("Anna", listOf(savedRoom("a", 1L), savedRoom("b", 2L)))

        chatEntry.leave("a")

        assertEquals(listOf("b"), store.profile.rooms.map { it.token })
        assertEquals("Anna", store.profile.name)
        assertNull(store.profile.room("a"))
    }

    @Test
    fun withRoom_keepsSeveralRoomsOfTheOldVersion() {
        val legacyA = savedRoom("a", SavedRoom.UNKNOWN_SESSION_ID)
        val legacyB = savedRoom("b", SavedRoom.UNKNOWN_SESSION_ID)
        assertEquals(listOf("b", "a"), ChatProfile("Anna", listOf(legacyA)).withRoom(legacyB).rooms.map { it.token })
    }

    private fun savedRoom(token: String, sessionId: Long) =
        SavedRoom(ChatAccess(SERVER_URL, token), sessionId, "Raum $sessionId", "CODE$sessionId")

    private companion object {
        const val SERVER_URL = "https://realmquill.com"
    }
}
