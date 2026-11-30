package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom

// Pure rules of the message list (same rules as chatMessages.js of the web app).

/** Appends new messages; a known id is not added again. Info messages keep their place. */
fun List<ChatMessage>.mergedWith(incoming: List<ChatMessage>): List<ChatMessage> {
    val knownIds = asSequence().filterNot { it.isInfo }.map { it.id }.toHashSet()
    val added = incoming.filter { it.isInfo || knownIds.add(it.id) }
    return if (added.isEmpty()) this else this + added
}

/** Highest stored id: the next load asks for the messages after it. */
fun List<ChatMessage>.lastStoredId(): Long = maxOfOrNull { it.id } ?: ChatMessage.INFO_ID

/** Recipient on or off; an empty list means "to all". */
fun List<Long>.toggled(participantId: Long): List<Long> =
    if (participantId in this) this - participantId else this + participantId

sealed interface Audience {
    data object All : Audience

    /** Private message: to the reader (includesReader) and/or to other participants. */
    data class Only(val includesReader: Boolean, val otherNames: List<String>) : Audience
}

fun ChatMessage.audienceFor(room: ChatRoom): Audience {
    if (recipientIds.isEmpty()) return Audience.All
    val otherNames = recipientIds
        .filter { it != room.participantId }
        .mapNotNull { id -> room.participants.find { it.id == id }?.name }
    return Audience.Only(room.participantId in recipientIds, otherNames)
}
