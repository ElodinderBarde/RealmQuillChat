package ch.elodin.realmquill.chat

import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatParticipant
import ch.elodin.realmquill.chat.entity.ChatRoom
import java.time.Instant

// Synthetic test data: a DM, the player of this device (Anna) and a second player (Bo).
const val DM_ID = 1L
const val OWN_ID = 2L
const val BO_ID = 3L

val ACCESS = ChatAccess("http://192.168.1.20:8081", "token-anna")

val ROOM = ChatRoom(
    sessionId = 10L,
    sessionName = "Sitzung 12",
    joinCode = "K7MPQ2",
    participantId = OWN_ID,
    participantName = "Anna",
    participants = listOf(
        ChatParticipant(DM_ID, "Spielleiter", gameMaster = true),
        ChatParticipant(OWN_ID, "Anna", gameMaster = false),
        ChatParticipant(BO_ID, "Bo", gameMaster = false),
    ),
)

fun message(id: Long, senderId: Long, text: String = "Text $id", recipientIds: List<Long> = emptyList()) = ChatMessage(
    id = id,
    senderId = senderId,
    senderName = ROOM.participants.first { it.id == senderId }.name,
    fromGameMaster = senderId == DM_ID,
    text = text,
    imageKey = null,
    recipientIds = recipientIds,
    createdAt = Instant.EPOCH,
)

fun info(text: String) = message(ChatMessage.INFO_ID, BO_ID, text)
