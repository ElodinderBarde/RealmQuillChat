package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess

/** Join and leave a room; the access stays on the device until the player leaves. */
class ChatEntry(private val api: ChatApi, private val store: ChatAccessStore) {

    fun saved(): StoredEntry = store.load()

    suspend fun join(serverInput: String, code: String, name: String): ChatAccess {
        val serverUrl = normalizeServerUrl(serverInput)
            ?: throw ChatApiException(ChatProblem(ProblemKind.INVALID_SERVER_ADDRESS))
        val participantName = name.trim()
        val result = api.join(serverUrl, code.trim().uppercase(), participantName)
        return ChatAccess(serverUrl, result.token).also { store.save(StoredEntry(serverUrl, participantName, it)) }
    }

    /** Server and name stay as defaults for the next room. */
    fun leave() {
        store.save(store.load().copy(access = null))
    }
}
