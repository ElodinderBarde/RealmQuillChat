package ch.elodin.realmquill.chat.entity

/** Room in the list of this device: the access and what the list shows before the connection is open. */
data class SavedRoom(val access: ChatAccess, val sessionId: Long, val sessionName: String, val joinCode: String) {
    val token: String
        get() = access.token

    companion object {
        /** Room of the version before the profile: only server and token are known. */
        const val UNKNOWN_SESSION_ID = -1L
    }
}
