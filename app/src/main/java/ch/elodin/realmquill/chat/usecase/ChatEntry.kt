package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess

/**
 * Join and leave a room; the access stays on the device until the player leaves.
 * The server is fixed (build configuration): the player enters only the code of the room and his name.
 */
class ChatEntry(private val api: ChatApi, private val store: ChatAccessStore, private val serverUrl: String) {

    fun saved(): StoredEntry = store.load()

    suspend fun join(code: String, name: String): ChatAccess {
        val participantName = name.trim()
        val result = api.join(serverUrl, code.trim().uppercase(), participantName)
        return ChatAccess(serverUrl, result.token).also { store.save(StoredEntry(participantName, it)) }
    }

    /** The name stays as default for the next room. */
    fun leave() {
        store.save(store.load().copy(access = null))
    }
}
