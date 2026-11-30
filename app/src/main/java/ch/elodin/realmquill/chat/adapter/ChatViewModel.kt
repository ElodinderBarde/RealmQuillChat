package ch.elodin.realmquill.chat.adapter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatParticipant
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.entity.SavedRoom
import ch.elodin.realmquill.chat.usecase.ChatApiException
import ch.elodin.realmquill.chat.usecase.ChatEntry
import ch.elodin.realmquill.chat.usecase.ChatKey
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.ChatProfile
import ch.elodin.realmquill.chat.usecase.ChatRoomSessions
import ch.elodin.realmquill.chat.usecase.ChatThread
import ch.elodin.realmquill.chat.usecase.ProblemKind
import ch.elodin.realmquill.chat.usecase.RoomState
import ch.elodin.realmquill.chat.usecase.groupedIntoChats
import ch.elodin.realmquill.chat.usecase.unreadAfter
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JoinForm(
    val code: String = "",
    val busy: Boolean = false,
    val problem: ChatProblem? = null,
) {
    val canJoin: Boolean
        get() = !busy && code.isNotBlank()
}

/** Entry of the room list; title from the open connection, else from the storage. */
data class RoomListItem(val room: SavedRoom, val title: String, val unread: Int)

/** Tab of a chat in the open room. members: empty for the room chat. */
data class ChatTab(val key: ChatKey, val members: List<ChatParticipant>, val unread: Int)

data class OpenRoomView(
    val token: String,
    val state: RoomState,
    val tabs: List<ChatTab>,
    val openKey: ChatKey,
    val messages: List<ChatMessage>,
)

/** What the player chose in a room: open chat, new chats without a message yet, last seen message per chat. */
private data class RoomSelection(
    val openKey: ChatKey = ChatKey.ROOM,
    val newKeys: Set<ChatKey> = emptySet(),
    val seenIds: Map<ChatKey, Long> = emptyMap(),
)

/**
 * Profile, room list and open room. The connections live in [ChatRoomSessions] (app scope), so that they
 * outlive the screen and the background service shares them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(private val entry: ChatEntry, private val sessions: ChatRoomSessions) : ViewModel() {

    private val mutableProfile = MutableStateFlow(entry.saved())
    val profile: StateFlow<ChatProfile> = mutableProfile.asStateFlow()

    private val mutableForm = MutableStateFlow(JoinForm())
    val form: StateFlow<JoinForm> = mutableForm.asStateFlow()

    private val mutableOpenToken = MutableStateFlow<String?>(null)
    private val selections = MutableStateFlow<Map<String, RoomSelection>>(emptyMap())

    private val roomStates: StateFlow<Map<String, RoomState>> = sessions.sessions
        .flatMapLatest { byToken ->
            if (byToken.isEmpty()) {
                flowOf(emptyMap())
            } else {
                combine(byToken.map { (token, session) -> session.state.map { token to it } }) { it.toMap() }
            }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val rooms: StateFlow<List<RoomListItem>> = combine(mutableProfile, roomStates, selections) { profile, states, chosen ->
        profile.rooms.map { room ->
            val state = states[room.token]
            RoomListItem(
                room = room,
                title = state?.room?.sessionName ?: room.sessionName,
                unread = state?.let { unreadOf(it, chosen[room.token] ?: RoomSelection()) } ?: 0,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val openRoom: StateFlow<OpenRoomView?> = combine(mutableOpenToken, roomStates, selections) { token, states, chosen ->
        val state = token?.let(states::get) ?: return@combine null
        openRoomView(token, state, chosen[token] ?: RoomSelection())
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** The background service runs while the device is in at least one room. */
    val hasRooms: StateFlow<Boolean> = mutableProfile.map { it.rooms.isNotEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, mutableProfile.value.rooms.isNotEmpty())

    init {
        viewModelScope.launch { mutableProfile.collect { profile -> sessions.keepOpen(profile.rooms.map { it.access }) } }
        // The open chat is read up to its newest message.
        viewModelScope.launch { openRoom.collect { view -> view?.let(::markSeen) } }
        // A token that is no longer valid (room closed): the room leaves the list.
        viewModelScope.launch {
            roomStates.collect { states ->
                states.filterValues { it.denied }.keys.forEach { leave(it, ChatProblem(ProblemKind.DENIED)) }
            }
        }
    }

    fun saveName(name: String) {
        if (name.isBlank()) return
        mutableProfile.value = entry.saveName(name)
    }

    fun changeCode(value: String) = mutableForm.update {
        it.copy(code = value.filter(Char::isLetterOrDigit).uppercase().take(MAX_CODE_LENGTH), problem = null)
    }

    fun join() {
        val current = mutableForm.value
        if (!current.canJoin) return
        mutableForm.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            try {
                val room = entry.join(current.code)
                mutableProfile.value = entry.saved()
                mutableForm.value = JoinForm()
                mutableOpenToken.value = room.token
            } catch (e: ChatApiException) {
                mutableForm.update { it.copy(busy = false, problem = e.problem) }
            }
        }
    }

    /** Opens a room, e.g. from the list or from a notification; unknown tokens are ignored. */
    fun openRoom(token: String) {
        if (mutableProfile.value.room(token) != null) mutableOpenToken.value = token
    }

    /** Back to the room list; the connection stays open. */
    fun closeRoom() {
        mutableOpenToken.value = null
    }

    fun leave(token: String, problem: ChatProblem? = null) {
        mutableProfile.value = entry.leave(token)
        selections.update { it - token }
        if (mutableOpenToken.value == token) mutableOpenToken.value = null
        mutableForm.update { it.copy(problem = problem) }
    }

    fun selectChat(key: ChatKey) = updateSelection { it.copy(openKey = key) }

    /** Opens the private chat with these members (one: 1:1, several: group); it appears before the first message. */
    fun startPrivateChat(memberIds: Collection<Long>) {
        if (memberIds.isEmpty()) return
        val key = ChatKey.of(memberIds)
        updateSelection { it.copy(openKey = key, newKeys = it.newKeys + key) }
    }

    /** Sends to the members of the open chat; the room chat sends to all. */
    suspend fun send(text: String): Boolean {
        val view = openRoom.value ?: return false
        val session = sessions.session(view.token) ?: return false
        return text.isNotBlank() && session.sendText(text.trim(), view.openKey.memberIds)
    }

    private fun updateSelection(change: (RoomSelection) -> RoomSelection) {
        val token = mutableOpenToken.value ?: return
        selections.update { it + (token to change(it[token] ?: RoomSelection())) }
    }

    private fun markSeen(view: OpenRoomView) {
        val lastId = view.messages.maxOfOrNull { it.id } ?: return
        val selection = selections.value[view.token] ?: RoomSelection()
        if ((selection.seenIds[view.openKey] ?: NOTHING_SEEN) >= lastId) return
        selections.update { it + (view.token to selection.copy(seenIds = selection.seenIds + (view.openKey to lastId))) }
    }

    private fun threadsOf(state: RoomState, selection: RoomSelection): List<ChatThread> {
        val ownId = state.room?.participantId ?: return listOf(ChatThread(ChatKey.ROOM, state.messages))
        return state.messages.groupedIntoChats(ownId, selection.newKeys)
    }

    private fun unreadOf(state: RoomState, selection: RoomSelection, thread: ChatThread): Int {
        val historyId = state.historyId ?: return 0
        val ownId = state.room?.participantId ?: return 0
        return thread.unreadAfter(maxOf(selection.seenIds[thread.key] ?: NOTHING_SEEN, historyId), ownId)
    }

    private fun unreadOf(state: RoomState, selection: RoomSelection): Int =
        threadsOf(state, selection).sumOf { unreadOf(state, selection, it) }

    private fun openRoomView(token: String, state: RoomState, selection: RoomSelection): OpenRoomView {
        val threads = threadsOf(state, selection)
        val open = threads.find { it.key == selection.openKey } ?: threads.first()
        return OpenRoomView(
            token = token,
            state = state,
            tabs = threads.map { ChatTab(it.key, membersOf(it.key, state.room), unreadOf(state, selection, it)) },
            openKey = open.key,
            messages = open.messages,
        )
    }

    private fun membersOf(key: ChatKey, room: ChatRoom?): List<ChatParticipant> =
        key.memberIds.mapNotNull { id -> room?.participants?.find { it.id == id } }

    companion object {
        // Same limit as the server (ChatInteractor) and the web app.
        const val MAX_CODE_LENGTH = 12
        private const val NOTHING_SEEN = 0L

        fun factory(entry: ChatEntry, sessions: ChatRoomSessions): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(entry, sessions) }
        }
    }
}
