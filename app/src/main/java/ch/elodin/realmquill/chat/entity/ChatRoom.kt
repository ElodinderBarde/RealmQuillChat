package ch.elodin.realmquill.chat.entity

/** Chat room of a game session, seen by one participant (this device). */
data class ChatRoom(
    val sessionId: Long,
    val sessionName: String,
    val joinCode: String,
    val participantId: Long,
    val participantName: String,
    val participants: List<ChatParticipant>,
) {
    val otherParticipants: List<ChatParticipant>
        get() = participants.filter { it.id != participantId }
}
