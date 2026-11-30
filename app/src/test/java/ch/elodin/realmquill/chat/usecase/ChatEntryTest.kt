package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ChatEntryTest {

    private class MemoryStore : ChatAccessStore {
        var entry = StoredEntry("", "", null)
        override fun load() = entry
        override fun save(entry: StoredEntry) {
            this.entry = entry
        }
    }

    private val api = FakeChatApi()
    private val store = MemoryStore()
    private val chatEntry = ChatEntry(api, store)

    @Test
    fun join_normalizesTheInput_andRemembersTheAccess() = runTest {
        val access = chatEntry.join("192.168.1.20:8081/", " k7mpq2 ", " Anna ")

        assertEquals(ChatAccess("http://192.168.1.20:8081", FakeChatApi.TOKEN), access)
        assertEquals(Triple("http://192.168.1.20:8081", "K7MPQ2", "Anna"), api.lastJoin)
        assertEquals(StoredEntry("http://192.168.1.20:8081", "Anna", access), store.entry)
    }

    @Test
    fun join_withInvalidServer_doesNotCallTheServer() = runTest {
        val problem = runCatching { chatEntry.join("ftp://x", "K7MPQ2", "Anna") }.exceptionOrNull() as ChatApiException
        assertEquals(ProblemKind.INVALID_SERVER_ADDRESS, problem.problem.kind)
        assertNull(api.lastJoin)
    }

    @Test
    fun leave_keepsServerAndName() = runTest {
        chatEntry.join("192.168.1.20:8081", "K7MPQ2", "Anna")
        chatEntry.leave()
        assertEquals(StoredEntry("http://192.168.1.20:8081", "Anna", null), store.entry)
    }
}
