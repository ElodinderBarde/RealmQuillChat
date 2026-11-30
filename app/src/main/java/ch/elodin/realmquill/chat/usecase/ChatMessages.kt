package ch.elodin.realmquill.chat.usecase

import ch.elodin.realmquill.chat.entity.ChatMessage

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
