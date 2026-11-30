package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom

/** Port to the chat server (public chat API of RealmQuill). Every failure is a [ChatApiException]. */
interface ChatApi {
    suspend fun join(serverUrl: String, code: String, name: String): JoinResult
    suspend fun room(access: ChatAccess): ChatRoom
    suspend fun messagesAfter(access: ChatAccess, afterId: Long): List<ChatMessage>
    suspend fun sendText(access: ChatAccess, text: String, recipientIds: List<Long>): ChatMessage
    suspend fun image(access: ChatAccess, key: String): ByteArray

    /** Opens the push connection. The listener is called on any thread until [ChatStream.close]. */
    fun openStream(access: ChatAccess, listener: ChatStreamListener): ChatStream
}

data class JoinResult(val token: String, val room: ChatRoom)

interface ChatStreamListener {
    fun onReady()
    fun onMessage(message: ChatMessage)

    /** End of the connection: failure null = closed by the server. */
    fun onClosed(failure: ChatApiException?)
}

fun interface ChatStream {
    fun close()
}
