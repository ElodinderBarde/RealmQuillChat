package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.SavedRoom

/**
 * Profile and rooms of the player: name once, then join with the code only. The accesses stay on the
 * device until the player leaves a room. The server is fixed (build configuration).
 */
class ChatEntry(private val api: ChatApi, private val store: ChatAccessStore, private val serverUrl: String) {

    fun saved(): ChatProfile = store.load()

    fun saveName(name: String): ChatProfile {
        val trimmed = name.trim().take(MAX_NAME_LENGTH)
        require(trimmed.isNotEmpty()) { "The name of the profile is empty." }
        return store.load().copy(name = trimmed).also(store::save)
    }

    suspend fun join(code: String): SavedRoom {
        val profile = store.load()
        require(profile.name.isNotBlank()) { "Join needs the name of the profile." }
        val result = api.join(serverUrl, code.trim().uppercase(), profile.name)
        val room = SavedRoom(
            access = ChatAccess(serverUrl, result.token),
            sessionId = result.room.sessionId,
            sessionName = result.room.sessionName,
            joinCode = result.room.joinCode,
        )
        store.save(profile.withRoom(room))
        return room
    }

    /** The server keeps the participant: the same name is taken in this room afterwards. */
    fun leave(token: String): ChatProfile = store.load().withoutRoom(token).also(store::save)

    companion object {
        // Same limit as the server (ChatInteractor) and the web app.
        const val MAX_NAME_LENGTH = 40
    }
}
