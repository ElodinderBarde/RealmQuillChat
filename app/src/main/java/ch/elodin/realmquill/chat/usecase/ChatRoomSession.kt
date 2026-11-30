package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.buffer
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Connection { CONNECTING, CONNECTED, WAITING }

data class RoomState(
    val room: ChatRoom? = null,
    val messages: List<ChatMessage> = emptyList(),
    val connection: Connection = Connection.CONNECTING,
    val problem: ChatProblem? = null,
    /** The token is no longer valid: the player must join again. */
    val denied: Boolean = false,
    /** Newest message id after the first load; later messages of others count as new (unread). */
    val historyId: Long? = null,
)

/**
 * One room of this device: loads room and messages, keeps the push connection and connects again after
 * a break. After a reconnect it loads the missed messages (by the last id), like the web app.
 * One instance per room ([ChatRoomSessions]): the UI and the background service share it.
 */
class ChatRoomSession(
    private val api: ChatApi,
    private val scope: CoroutineScope,
    private val reconnectDelayMs: Long = RECONNECT_DELAY_MS,
) {
    private val mutableState = MutableStateFlow(RoomState())
    val state: StateFlow<RoomState> = mutableState.asStateFlow()

    private val mutableIncoming = MutableSharedFlow<ChatMessage>(extraBufferCapacity = INCOMING_BUFFER)

    /** New messages of other participants, after the first load (for notifications). */
    val incoming: SharedFlow<ChatMessage> = mutableIncoming.asSharedFlow()

    private var access: ChatAccess? = null
    private var connection: Job? = null

    /** Opening the same access again keeps the running connection (the UI can be created again). */
    fun open(access: ChatAccess) {
        if (access == this.access && connection?.isActive == true) return
        close()
        this.access = access
        connection = scope.launch { stayConnected(access) }
    }

    fun close() {
        connection?.cancel()
        connection = null
        access = null
        mutableState.value = RoomState()
    }

    suspend fun sendText(text: String, recipientIds: List<Long>): Boolean {
        val current = access ?: return false
        return try {
            val sent = api.sendText(current, text, recipientIds)
            mutableState.update { it.copy(messages = it.messages.mergedWith(listOf(sent)), problem = null) }
            true
        } catch (e: ChatApiException) {
            mutableState.update {
                it.copy(problem = e.problem, denied = it.denied || e.problem.kind == ProblemKind.DENIED)
            }
            false
        }
    }

    /** Image of a message; null if it cannot be loaded. */
    suspend fun image(key: String): ByteArray? {
        val current = access ?: return null
        return try {
            api.image(current, key)
        } catch (e: ChatApiException) {
            null
        }
    }

    private suspend fun stayConnected(access: ChatAccess) {
        var historyLoaded = false
        while (true) {
            try {
                refreshRoom(access)
                api.events(access).collect { event ->
                    when (event) {
                        StreamEvent.Ready -> {
                            mutableState.update { it.copy(connection = Connection.CONNECTED, problem = null) }
                            addMessages(api.messagesAfter(access, mutableState.value.messages.lastStoredId()), historyLoaded)
                            if (!historyLoaded) mutableState.update { it.copy(historyId = it.messages.lastStoredId()) }
                            historyLoaded = true
                        }
                        is StreamEvent.Pushed -> {
                            addMessages(listOf(event.message), announce = true)
                            // "X ist beigetreten": the list of participants changed.
                            if (event.message.isInfo) refreshRoom(access)
                        }
                    }
                }
            } catch (e: ChatApiException) {
                if (e.problem.kind == ProblemKind.DENIED) {
                    mutableState.update { it.copy(denied = true, connection = Connection.WAITING, problem = e.problem) }
                    return
                }
                mutableState.update { it.copy(problem = e.problem) }
            }
            mutableState.update { it.copy(connection = Connection.WAITING) }
            delay(reconnectDelayMs)
        }
    }

    private suspend fun refreshRoom(access: ChatAccess) {
        val room = api.room(access)
        mutableState.update { it.copy(room = room) }
    }

    private fun addMessages(loaded: List<ChatMessage>, announce: Boolean) {
        val before = mutableState.value
        val merged = before.messages.mergedWith(loaded)
        mutableState.value = before.copy(messages = merged)
        if (!announce) return
        val ownId = before.room?.participantId
        merged.drop(before.messages.size)
            .filter { !it.isInfo && it.senderId != ownId }
            .forEach { mutableIncoming.tryEmit(it) }
    }

    companion object {
        const val RECONNECT_DELAY_MS = 3_000L
        private const val INCOMING_BUFFER = 64
    }
}

internal sealed interface StreamEvent {
    data object Ready : StreamEvent
    data class Pushed(val message: ChatMessage) : StreamEvent
}

/** Push connection as a flow: ends when the server closes it, fails with the reason of a break. */
internal fun ChatApi.events(access: ChatAccess): Flow<StreamEvent> = callbackFlow {
    val stream = openStream(access, object : ChatStreamListener {
        override fun onReady() {
            trySend(StreamEvent.Ready)
        }

        override fun onMessage(message: ChatMessage) {
            trySend(StreamEvent.Pushed(message))
        }

        override fun onClosed(failure: ChatApiException?) {
            close(failure)
        }
    })
    awaitClose { stream.close() }
}.buffer(Channel.UNLIMITED)
