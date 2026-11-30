package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.OWN_ID
import ch.elodin.realmquill.chat.ROOM
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.message

/** Server in memory: stored messages, the open push connections and the calls of the session. */
class FakeChatApi : ChatApi {
    var room: ChatRoom = ROOM
    var roomFailure: ChatApiException? = null
    val stored = mutableListOf<ChatMessage>()
    val afterIds = mutableListOf<Long>()
    val listeners = mutableListOf<ChatStreamListener>()
    var closedStreams = 0
    var lastJoin: Triple<String, String, String>? = null

    override suspend fun join(serverUrl: String, code: String, name: String): JoinResult {
        lastJoin = Triple(serverUrl, code, name)
        return JoinResult(TOKEN, room)
    }

    override suspend fun room(access: ChatAccess): ChatRoom {
        roomFailure?.let { throw it }
        return room
    }

    override suspend fun messagesAfter(access: ChatAccess, afterId: Long): List<ChatMessage> {
        afterIds += afterId
        return stored.filter { it.id > afterId }
    }

    override suspend fun sendText(access: ChatAccess, text: String, recipientIds: List<Long>): ChatMessage =
        message(stored.size + 1L, OWN_ID, text, recipientIds).also { stored += it }

    override suspend fun image(access: ChatAccess, key: String): ByteArray = ByteArray(0)

    override fun openStream(access: ChatAccess, listener: ChatStreamListener): ChatStream {
        listeners += listener
        return ChatStream { closedStreams += 1 }
    }

    companion object {
        const val TOKEN = "token-anna"
    }
}
