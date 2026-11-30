package ch.elodin.realmquill.chat.entity

import java.time.Instant

/**
 * Message of the chat. recipientIds empty: to all.
 * Id [INFO_ID]: info like "Anna ist beigetreten"; the server does not store it and only pushes it.
 */
data class ChatMessage(
    val id: Long,
    val senderId: Long,
    val senderName: String,
    val fromGameMaster: Boolean,
    val text: String?,
    val imageKey: String?,
    val recipientIds: List<Long>,
    val createdAt: Instant,
) {
    val isInfo: Boolean
        get() = id == INFO_ID

    companion object {
        const val INFO_ID = 0L
    }
}
