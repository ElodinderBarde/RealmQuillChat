package ch.elodin.realmquill.chat.framework.http

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.usecase.ChatApiException
import ch.elodin.realmquill.chat.usecase.ChatStreamListener
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit

/**
 * Test against a running RealmQuill backend (only the test database, never real data). Skipped without
 * the environment variables CHAT_LIVE_SERVER (for example http://localhost:18081) and CHAT_LIVE_CODE
 * (code of an open test room).
 */
class LiveBackendTest {

    private val serverUrl: String? = System.getenv("CHAT_LIVE_SERVER")
    private val code: String? = System.getenv("CHAT_LIVE_CODE")

    @Test
    fun twoPlayers_pushAndPrivateMessages() = runBlocking {
        assumeTrue(serverUrl != null && code != null)
        val api = OkHttpChatApi(OkHttpClient())
        val suffix = System.nanoTime() % NAME_SUFFIX_RANGE
        val anna = api.join(serverUrl!!, code!!, "Anna$suffix")
        val bo = api.join(serverUrl, code, "Bo$suffix")
        val annaAccess = ChatAccess(serverUrl, anna.token)
        val boAccess = ChatAccess(serverUrl, bo.token)

        val pushed = LinkedBlockingQueue<String>()
        val stream = api.openStream(annaAccess, object : ChatStreamListener {
            override fun onReady() {
                pushed += "ready"
            }

            override fun onMessage(message: ChatMessage) {
                pushed += message.text.orEmpty()
            }

            override fun onClosed(failure: ChatApiException?) {
                pushed += "closed ${failure?.problem?.kind}"
            }
        })
        try {
            assertEquals("ready", pushed.poll(WAIT_SECONDS, TimeUnit.SECONDS))
            val toAll = api.sendText(boAccess, "Hallo alle", emptyList())
            assertEquals("Hallo alle", pushed.poll(WAIT_SECONDS, TimeUnit.SECONDS))
            api.sendText(boAccess, "Nur Anna", listOf(anna.room.participantId))
            assertEquals("Nur Anna", pushed.poll(WAIT_SECONDS, TimeUnit.SECONDS))

            val seenByAnna = api.messagesAfter(annaAccess, toAll.id - 1).map { it.text }
            assertEquals(listOf("Hallo alle", "Nur Anna"), seenByAnna)
            assertTrue(api.room(annaAccess).participants.any { it.name == "Bo$suffix" })
        } finally {
            stream.close()
        }
    }

    private companion object {
        const val WAIT_SECONDS = 5L
        const val NAME_SUFFIX_RANGE = 100_000L
    }
}
