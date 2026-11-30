package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatMessage

// Chats inside one room (same rules as chatThreads.js of the web app): the room chat (messages to all)
// and one private chat per group of members. The server knows no chats: a message has a sender and
// recipients. Members = sender + recipients without the reader. Same members = same chat (1:1 and group).

/** Key of a chat: [ROOM] or the sorted ids of the other members. */
@JvmInline
value class ChatKey(val value: String) {
    val isRoom: Boolean
        get() = this == ROOM

    /** The other members; also the recipients of a new message. Empty for the room chat. */
    val memberIds: List<Long>
        get() = if (isRoom) emptyList() else value.split(SEPARATOR).map(String::toLong)

    companion object {
        val ROOM = ChatKey("room")
        private const val SEPARATOR = ","

        fun of(memberIds: Collection<Long>): ChatKey =
            if (memberIds.isEmpty()) ROOM else ChatKey(memberIds.sorted().joinToString(SEPARATOR))
    }
}

data class ChatThread(val key: ChatKey, val messages: List<ChatMessage>) {
    val lastId: Long
        get() = messages.maxOfOrNull { it.id } ?: ChatMessage.INFO_ID
}

/** Chat of a message from the view of the reader. Info messages and messages to all: room chat. */
fun ChatMessage.chatKeyFor(ownId: Long): ChatKey {
    if (recipientIds.isEmpty()) return ChatKey.ROOM
    return ChatKey.of((recipientIds + senderId).toSet() - ownId)
}

/**
 * The room chat first, then the private chats with the newest message first.
 * extraKeys: chats without a message yet (a new private chat), so that they appear in the list.
 */
fun List<ChatMessage>.groupedIntoChats(ownId: Long, extraKeys: Collection<ChatKey> = emptyList()): List<ChatThread> {
    val byKey = linkedMapOf<ChatKey, MutableList<ChatMessage>>(ChatKey.ROOM to mutableListOf())
    extraKeys.forEach { byKey.getOrPut(it) { mutableListOf() } }
    forEach { byKey.getOrPut(it.chatKeyFor(ownId)) { mutableListOf() }.add(it) }
    val threads = byKey.map { (key, messages) -> ChatThread(key, messages) }
    return listOf(threads.first()) + threads.drop(1).sortedByDescending { it.lastId }
}

/** Messages of other members after the last seen id. */
fun ChatThread.unreadAfter(seenId: Long, ownId: Long): Int =
    messages.count { !it.isInfo && it.id > seenId && it.senderId != ownId }
