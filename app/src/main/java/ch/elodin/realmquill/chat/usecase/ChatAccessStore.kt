package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.SavedRoom

/** Profile of the player on this device: one name, several rooms (one token per room). No server account. */
data class ChatProfile(val name: String, val rooms: List<SavedRoom>) {

    /** A new access to the same room replaces the old one; the newest room comes first. */
    fun withRoom(room: SavedRoom): ChatProfile =
        copy(rooms = listOf(room) + rooms.filterNot { it.sessionId == room.sessionId && it.sessionId != SavedRoom.UNKNOWN_SESSION_ID })

    fun withoutRoom(token: String): ChatProfile = copy(rooms = rooms.filterNot { it.token == token })

    fun room(token: String): SavedRoom? = rooms.find { it.token == token }

    companion object {
        val EMPTY = ChatProfile(name = "", rooms = emptyList())
    }
}

/** Port to the storage of the device. */
interface ChatAccessStore {
    fun load(): ChatProfile
    fun save(profile: ChatProfile)
}
