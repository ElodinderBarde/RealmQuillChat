package ch.elodin.realmquill.chat.framework.http

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.usecase.ChatApi
import ch.elodin.realmquill.chat.usecase.ChatApiException
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.ChatStream
import ch.elodin.realmquill.chat.usecase.ChatStreamListener
import ch.elodin.realmquill.chat.usecase.JoinResult
import ch.elodin.realmquill.chat.usecase.ProblemKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.ResponseBody
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONException
import java.io.IOException
import java.time.format.DateTimeParseException
import java.util.concurrent.TimeUnit

/**
 * Public chat API of the RealmQuill backend (/api/chat/public): the token goes in the header X-Chat-Token;
 * only the push connection takes it as a parameter (like the EventSource of the browser).
 */
class OkHttpChatApi(private val client: OkHttpClient, private val json: ChatJson = ChatJson()) : ChatApi {

    // The server sends a heartbeat every 25 s: without data for this time the connection is dead.
    private val streamClient = client.newBuilder().readTimeout(STREAM_READ_TIMEOUT_SECONDS, TimeUnit.SECONDS).build()

    override suspend fun join(serverUrl: String, code: String, name: String): JoinResult {
        val request = Request.Builder()
            .url(url(serverUrl, "join"))
            .post(json.joinRequest(code, name).toRequestBody(JSON))
            .build()
        return execute(request) { json.joinResult(it.string()) }
    }

    override suspend fun room(access: ChatAccess): ChatRoom =
        execute(authorized(access, url(access.serverUrl, "me")).build()) { json.room(it.string()) }

    override suspend fun messagesAfter(access: ChatAccess, afterId: Long): List<ChatMessage> {
        val url = url(access.serverUrl, "messages").newBuilder().addQueryParameter("after", afterId.toString()).build()
        return execute(authorized(access, url).build()) { json.messages(it.string()) }
    }

    override suspend fun sendText(access: ChatAccess, text: String, recipientIds: List<Long>): ChatMessage {
        val request = authorized(access, url(access.serverUrl, "messages"))
            .post(json.textRequest(text, recipientIds).toRequestBody(JSON))
            .build()
        return execute(request) { json.message(it.string()) }
    }

    override suspend fun image(access: ChatAccess, key: String): ByteArray {
        val url = url(access.serverUrl, "images").newBuilder().addPathSegment(key).build()
        return execute(authorized(access, url).build()) { it.bytes() }
    }

    override fun openStream(access: ChatAccess, listener: ChatStreamListener): ChatStream {
        val url = try {
            url(access.serverUrl, "stream").newBuilder().addQueryParameter("token", access.token).build()
        } catch (e: ChatApiException) {
            listener.onClosed(e)
            return ChatStream {}
        }
        val source = EventSources.createFactory(streamClient)
            .newEventSource(Request.Builder().url(url).build(), StreamListener(listener))
        return ChatStream { source.cancel() }
    }

    private inner class StreamListener(private val listener: ChatStreamListener) : EventSourceListener() {
        override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
            when (type) {
                READY_EVENT -> listener.onReady()
                MESSAGE_EVENT -> try {
                    listener.onMessage(json.message(data))
                } catch (e: JSONException) {
                    // A broken message must not end the connection; the next reload brings it again.
                }
            }
        }

        override fun onClosed(eventSource: EventSource) {
            listener.onClosed(null)
        }

        override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
            val failure = if (response != null && !response.isSuccessful) {
                problemOf(response.code, null)
            } else {
                ChatApiException(ChatProblem(ProblemKind.NETWORK, t?.message))
            }
            listener.onClosed(failure)
        }
    }

    private fun authorized(access: ChatAccess, url: HttpUrl): Request.Builder =
        Request.Builder().url(url).header(TOKEN_HEADER, access.token)

    private fun url(serverUrl: String, path: String): HttpUrl =
        "$serverUrl/$API_PATH/$path".toHttpUrlOrNull()
            ?: throw ChatApiException(ChatProblem(ProblemKind.INVALID_SERVER_ADDRESS))

    private suspend fun <T> execute(request: Request, read: (ResponseBody) -> T): T {
        val response = try {
            client.newCall(request).await()
        } catch (e: IOException) {
            throw ChatApiException(ChatProblem(ProblemKind.NETWORK, e.message))
        }
        return withContext(Dispatchers.IO) {
            response.use {
                if (!it.isSuccessful) throw problemOf(it.code, it.body?.string())
                try {
                    read(it.body ?: throw IOException("Antwort ohne Inhalt"))
                } catch (e: IOException) {
                    throw ChatApiException(ChatProblem(ProblemKind.NETWORK, e.message))
                } catch (e: JSONException) {
                    throw ChatApiException(ChatProblem(ProblemKind.SERVER, e.message))
                } catch (e: DateTimeParseException) {
                    throw ChatApiException(ChatProblem(ProblemKind.SERVER, e.message))
                }
            }
        }
    }

    private fun problemOf(code: Int, body: String?): ChatApiException {
        val kind = when (code) {
            HTTP_UNAUTHORIZED, HTTP_FORBIDDEN -> ProblemKind.DENIED
            in HTTP_CLIENT_ERRORS -> ProblemKind.REJECTED
            else -> ProblemKind.SERVER
        }
        return ChatApiException(ChatProblem(kind, json.errorMessage(body)))
    }

    private companion object {
        const val API_PATH = "api/chat/public"
        const val TOKEN_HEADER = "X-Chat-Token"
        const val READY_EVENT = "ready"
        const val MESSAGE_EVENT = "message"
        const val STREAM_READ_TIMEOUT_SECONDS = 60L
        const val HTTP_UNAUTHORIZED = 401
        const val HTTP_FORBIDDEN = 403
        val HTTP_CLIENT_ERRORS = 400..499
        val JSON = "application/json; charset=utf-8".toMediaType()
    }
}
