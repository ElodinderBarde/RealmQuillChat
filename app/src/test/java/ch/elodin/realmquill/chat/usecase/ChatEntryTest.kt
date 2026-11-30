package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatEntryTest {

    private class MemoryStore : ChatAccessStore {
        var entry = StoredEntry("", null)
        override fun load() = entry
        override fun save(entry: StoredEntry) {
            this.entry = entry
        }
    }

    private val api = FakeChatApi()
    private val store = MemoryStore()
    private val chatEntry = ChatEntry(api, store, SERVER_URL)

    @Test
    fun join_usesTheFixedServer_normalizesCodeAndName_andRemembersTheAccess() = runTest {
        val access = chatEntry.join(" k7mpq2 ", " Anna ")

        assertEquals(ChatAccess(SERVER_URL, FakeChatApi.TOKEN), access)
        assertEquals(Triple(SERVER_URL, "K7MPQ2", "Anna"), api.lastJoin)
        assertEquals(StoredEntry("Anna", access), store.entry)
    }

    @Test
    fun leave_keepsTheName_andForgetsTheAccess() = runTest {
        chatEntry.join("K7MPQ2", "Anna")
        chatEntry.leave()
        assertEquals(StoredEntry("Anna", null), store.entry)
    }

    private companion object {
        const val SERVER_URL = "https://realmquill.com"
    }
}
