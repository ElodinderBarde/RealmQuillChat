package ch.elodin.realmquill.chat.adapter

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.usecase.ChatApiException
import ch.elodin.realmquill.chat.usecase.ChatEntry
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.ChatRoomSession
import ch.elodin.realmquill.chat.usecase.ProblemKind
import ch.elodin.realmquill.chat.usecase.RoomState
import ch.elodin.realmquill.chat.usecase.toggled
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class JoinForm(
    val serverUrl: String = "",
    val code: String = "",
    val name: String = "",
    val busy: Boolean = false,
    val problem: ChatProblem? = null,
) {
    val canJoin: Boolean
        get() = !busy && serverUrl.isNotBlank() && code.isNotBlank() && name.isNotBlank()
}

/** Join form and open room. The room itself lives in [ChatRoomSession], so that it outlives the screen. */
class ChatViewModel(private val entry: ChatEntry, private val session: ChatRoomSession) : ViewModel() {

    private val mutableForm = MutableStateFlow(JoinForm())
    val form: StateFlow<JoinForm> = mutableForm.asStateFlow()

    private val mutableInRoom = MutableStateFlow(false)
    val inRoom: StateFlow<Boolean> = mutableInRoom.asStateFlow()

    private val mutableRecipientIds = MutableStateFlow<List<Long>>(emptyList())

    /** Empty: to all. */
    val recipientIds: StateFlow<List<Long>> = mutableRecipientIds.asStateFlow()

    val room: StateFlow<RoomState> = session.state

    init {
        val saved = entry.saved()
        mutableForm.value = JoinForm(serverUrl = saved.serverUrl, name = saved.name)
        saved.access?.let(::enter)
        viewModelScope.launch {
            session.state.map { it.denied }.distinctUntilChanged().filter { it }
                .collect { leave(ChatProblem(ProblemKind.DENIED)) }
        }
    }

    fun changeServer(value: String) = mutableForm.update { it.copy(serverUrl = value, problem = null) }

    fun changeCode(value: String) = mutableForm.update {
        it.copy(code = value.filter(Char::isLetterOrDigit).uppercase().take(MAX_CODE_LENGTH), problem = null)
    }

    fun changeName(value: String) = mutableForm.update { it.copy(name = value.take(MAX_NAME_LENGTH), problem = null) }

    fun join() {
        val current = mutableForm.value
        if (!current.canJoin) return
        mutableForm.update { it.copy(busy = true, problem = null) }
        viewModelScope.launch {
            try {
                enter(entry.join(current.serverUrl, current.code, current.name))
                mutableForm.update { it.copy(code = "", busy = false) }
            } catch (e: ChatApiException) {
                mutableForm.update { it.copy(busy = false, problem = e.problem) }
            }
        }
    }

    fun toggleRecipient(participantId: Long) = mutableRecipientIds.update { it.toggled(participantId) }

    fun sendToAll() {
        mutableRecipientIds.value = emptyList()
    }

    suspend fun send(text: String): Boolean = text.isNotBlank() && session.sendText(text.trim(), mutableRecipientIds.value)

    fun leave(problem: ChatProblem? = null) {
        session.close()
        entry.leave()
        mutableRecipientIds.value = emptyList()
        mutableInRoom.value = false
        mutableForm.update { it.copy(problem = problem) }
    }

    private fun enter(access: ChatAccess) {
        session.open(access)
        mutableInRoom.value = true
    }

    companion object {
        // Same limits as the server (ChatInteractor) and the web app.
        const val MAX_CODE_LENGTH = 12
        const val MAX_NAME_LENGTH = 40

        fun factory(entry: ChatEntry, session: ChatRoomSession): ViewModelProvider.Factory = viewModelFactory {
            initializer { ChatViewModel(entry, session) }
        }
    }
}
