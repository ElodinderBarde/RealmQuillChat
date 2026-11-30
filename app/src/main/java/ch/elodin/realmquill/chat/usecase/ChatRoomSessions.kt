package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge

/** New message of another participant in one of the rooms (for notifications). */
data class RoomMessage(val token: String, val room: ChatRoom, val message: ChatMessage)

/**
 * All rooms of this device, each with its own connection, so that messages of every room arrive, also
 * of rooms that are not open on the screen. Key: the token of the access.
 */
class ChatRoomSessions(
    private val api: ChatApi,
    private val scope: CoroutineScope,
    private val reconnectDelayMs: Long = ChatRoomSession.RECONNECT_DELAY_MS,
) {
    private val mutableSessions = MutableStateFlow<Map<String, ChatRoomSession>>(emptyMap())
    val sessions: StateFlow<Map<String, ChatRoomSession>> = mutableSessions.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val incoming: Flow<RoomMessage> = mutableSessions.flatMapLatest { sessions ->
        if (sessions.isEmpty()) {
            emptyFlow()
        } else {
            sessions.map { (token, session) ->
                session.incoming.map { message -> session.state.value.room?.let { RoomMessage(token, it, message) } }
            }.merge().filterNotNull()
        }
    }

    /** Opens a connection for every access that has none; closes the connections of removed accesses. */
    fun keepOpen(accesses: Collection<ChatAccess>) {
        val wanted = accesses.associateBy { it.token }
        val current = mutableSessions.value
        current.filterKeys { it !in wanted }.values.forEach(ChatRoomSession::close)
        mutableSessions.value = wanted.mapValues { (token, access) ->
            current[token] ?: ChatRoomSession(api, scope, reconnectDelayMs).also { it.open(access) }
        }
    }

    fun session(token: String): ChatRoomSession? = mutableSessions.value[token]
}
