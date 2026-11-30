package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatAccess

/** What the device remembers: last server and name, and the access while the player is in a room. */
data class StoredEntry(val serverUrl: String, val name: String, val access: ChatAccess?)

/** Port to the storage of the device. */
interface ChatAccessStore {
    fun load(): StoredEntry
    fun save(entry: StoredEntry)
}
