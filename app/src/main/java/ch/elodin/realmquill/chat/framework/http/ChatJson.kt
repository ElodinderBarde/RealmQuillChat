package ch.elodin.realmquill.chat.framework.http

import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatParticipant
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.usecase.JoinResult
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import kotlin.math.floor

/** JSON of the chat API (ChatJoinDTO, ChatMessageDTO of the backend) to the entities and back. */
class ChatJson {

    fun joinResult(body: String): JoinResult {
        val json = JSONObject(body)
        return JoinResult(json.getString("token"), room(json))
    }

    fun room(body: String): ChatRoom = room(JSONObject(body))

    fun messages(body: String): List<ChatMessage> = JSONArray(body).objects().map(::message)

    fun message(body: String): ChatMessage = message(JSONObject(body))

    fun joinRequest(code: String, name: String): String = JSONObject().put("code", code).put("name", name).toString()

    fun textRequest(text: String, recipientIds: List<Long>): String =
        JSONObject().put("text", text).put("recipientIds", JSONArray(recipientIds)).toString()

    /** Text of an error answer of the backend ({ "message": ... }), if there is one. */
    fun errorMessage(body: String?): String? {
        if (body.isNullOrBlank()) return null
        return try {
            JSONObject(body).optString("message").ifBlank { null }
        } catch (e: org.json.JSONException) {
            null
        }
    }

    private fun room(json: JSONObject) = ChatRoom(
        sessionId = json.getLong("sessionId"),
        sessionName = json.getString("sessionName"),
        joinCode = json.getString("joinCode"),
        participantId = json.getLong("participantId"),
        participantName = json.getString("participantName"),
        participants = json.getJSONArray("participants").objects().map {
            ChatParticipant(it.getLong("id"), it.getString("name"), it.getBoolean("gameMaster"))
        },
    )

    private fun message(json: JSONObject) = ChatMessage(
        id = json.getLong("id"),
        senderId = json.getLong("senderId"),
        senderName = json.stringOrNull("senderName").orEmpty(),
        fromGameMaster = json.optBoolean("fromGameMaster"),
        text = json.stringOrNull("text"),
        imageKey = json.stringOrNull("imageKey"),
        recipientIds = json.optJSONArray("recipientIds")?.let { ids -> (0 until ids.length()).map(ids::getLong) }.orEmpty(),
        createdAt = instant(json.opt("createdAt")),
    )

    /** Spring writes an Instant as ISO text; with other Jackson settings it is a number of seconds. */
    private fun instant(value: Any?): Instant = when (value) {
        is String -> Instant.parse(value)
        is Number -> {
            val seconds = value.toDouble()
            val whole = floor(seconds)
            Instant.ofEpochSecond(whole.toLong(), ((seconds - whole) * NANOS_PER_SECOND).toLong())
        }
        else -> Instant.EPOCH
    }

    private fun JSONObject.stringOrNull(key: String): String? = if (isNull(key)) null else getString(key)

    private fun JSONArray.objects(): List<JSONObject> = (0 until length()).map(::getJSONObject)

    private companion object {
        const val NANOS_PER_SECOND = 1_000_000_000.0
    }
}
