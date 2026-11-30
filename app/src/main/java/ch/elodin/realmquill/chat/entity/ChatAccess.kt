package ch.elodin.realmquill.chat.entity

/** Access of this device to one room: server address and the secret token of the participant. */
data class ChatAccess(val serverUrl: String, val token: String)
