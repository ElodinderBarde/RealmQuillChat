package ch.elodin.realmquill.chat.framework.http

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.usecase.ChatApiException
import ch.elodin.realmquill.chat.usecase.ChatStreamListener
import ch.elodin.realmquill.chat.usecase.ProblemKind
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** HTTP contract with the backend (ChatPublicController), against a local test server. */
class OkHttpChatApiTest {

    private val server = MockWebServer().apply { start() }
    private val serverUrl = server.url("/").toString().trimEnd('/')
    private val api = OkHttpChatApi(OkHttpClient())
    private val access = ChatAccess(serverUrl, "geheim")

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun join_postsCodeAndName_andReadsTheRoom() = runBlocking {
        server.enqueue(json(JOIN_ANSWER))

        val result = api.join(serverUrl, "K7MPQ2", "Anna")

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/chat/public/join", request.path)
        val body = JSONObject(request.body.readUtf8())
        assertEquals("K7MPQ2", body.getString("code"))
        assertEquals("Anna", body.getString("name"))
        assertEquals("tok", result.token)
        assertEquals("Sitzung 12", result.room.sessionName)
        assertEquals(listOf("Spielleiter", "Anna"), result.room.participants.map { it.name })
        assertTrue(result.room.participants.first().gameMaster)
    }

    @Test
    fun messages_sendTheTokenInTheHeader_andReadNullFields() = runBlocking {
        server.enqueue(json("[$MESSAGE]"))

        val messages = api.messagesAfter(access, 5)

        val request = server.takeRequest()
        assertEquals("/api/chat/public/messages?after=5", request.path)
        assertEquals("geheim", request.getHeader("X-Chat-Token"))
        val message = messages.single()
        assertEquals(7L, message.id)
        assertNull(message.text)
        assertEquals("map 1.png", message.imageKey)
        assertEquals(listOf(2L), message.recipientIds)
        assertEquals(Instant.parse("2026-11-28T09:17:27.603667100Z"), message.createdAt)
    }

    @Test
    fun sendText_andImage() = runBlocking {
        server.enqueue(json(MESSAGE))
        server.enqueue(MockResponse().setBody("PNG").setHeader("Content-Type", "image/png"))

        api.sendText(access, "Hallo", listOf(2L, 3L))
        val bytes = api.image(access, "map 1.png")

        val body = JSONObject(server.takeRequest().body.readUtf8())
        assertEquals("Hallo", body.getString("text"))
        assertEquals("[2,3]", body.getJSONArray("recipientIds").toString())
        assertEquals("/api/chat/public/images/map%201.png", server.takeRequest().path)
        assertEquals("PNG", String(bytes))
    }

    @Test
    fun errors_becomeProblems() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(403).setBody("""{"message":"Kein Zugang."}"""))
        server.enqueue(MockResponse().setResponseCode(400).setBody("""{"error":"INVALID_INPUT","message":"Der Name ist schon vergeben."}"""))
        server.enqueue(MockResponse().setResponseCode(500).setBody("<html>"))

        assertEquals(ProblemKind.DENIED, problemOf { api.room(access) }.kind)
        val rejected = problemOf { api.join(serverUrl, "K7MPQ2", "Anna") }
        assertEquals(ProblemKind.REJECTED, rejected.kind)
        assertEquals("Der Name ist schon vergeben.", rejected.detail)
        assertEquals(ProblemKind.SERVER, problemOf { api.room(access) }.kind)

        server.shutdown()
        assertEquals(ProblemKind.NETWORK, problemOf { api.room(access) }.kind)
    }

    @Test
    fun stream_deliversReadyAndMessages_andIgnoresTheHeartbeat() {
        server.enqueue(
            MockResponse()
                .setHeader("Content-Type", "text/event-stream")
                .setBody("event:ready\ndata:\"ok\"\n\n:ping\n\nevent:message\ndata:$MESSAGE\n\n"),
        )
        val events = mutableListOf<String>()
        val ended = CountDownLatch(1)

        val stream = api.openStream(access, object : ChatStreamListener {
            override fun onReady() {
                events += "ready"
            }

            override fun onMessage(message: ChatMessage) {
                events += "message ${message.id}"
            }

            override fun onClosed(failure: ChatApiException?) {
                failure?.let { found -> events += "failure ${found.problem.kind}" }
                ended.countDown()
            }
        })

        assertTrue(ended.await(WAIT_SECONDS, TimeUnit.SECONDS))
        stream.close()
        assertEquals(listOf("ready", "message 7"), events)
        assertEquals("/api/chat/public/stream?token=geheim", server.takeRequest().path)
    }

    @Test
    fun stream_withInvalidToken_endsAsDenied() {
        server.enqueue(MockResponse().setResponseCode(403))
        val ended = CountDownLatch(1)
        var kind: ProblemKind? = null
        api.openStream(access, object : ChatStreamListener {
            override fun onReady() = Unit
            override fun onMessage(message: ChatMessage) = Unit
            override fun onClosed(failure: ChatApiException?) {
                kind = failure?.problem?.kind
                ended.countDown()
            }
        })
        assertTrue(ended.await(WAIT_SECONDS, TimeUnit.SECONDS))
        assertEquals(ProblemKind.DENIED, kind)
    }

    private suspend fun problemOf(action: suspend () -> Unit) =
        (runCatching { action() }.exceptionOrNull() as ChatApiException).problem

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    private companion object {
        const val WAIT_SECONDS = 5L
        const val JOIN_ANSWER = """{"token":"tok","participantId":2,"participantName":"Anna","gameMaster":false,
            "sessionId":10,"sessionName":"Sitzung 12","joinCode":"K7MPQ2",
            "participants":[{"id":1,"name":"Spielleiter","gameMaster":true},{"id":2,"name":"Anna","gameMaster":false}]}"""
        const val MESSAGE = """{"id":7,"senderId":1,"senderName":"Spielleiter","fromGameMaster":true,"text":null,""" +
            """"imageKey":"map 1.png","recipientIds":[2],"createdAt":"2026-11-28T09:17:27.603667100Z"}"""
    }
}
