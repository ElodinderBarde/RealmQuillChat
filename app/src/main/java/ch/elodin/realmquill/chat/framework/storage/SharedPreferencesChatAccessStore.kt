package ch.elodin.realmquill.chat.framework.storage

import android.content.Context
import androidx.core.content.edit
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.entity.SavedRoom
import ch.elodin.realmquill.chat.usecase.ChatAccessStore
import ch.elodin.realmquill.chat.usecase.ChatProfile
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Private storage of the app: name and rooms as JSON. The tokens are the access to the rooms: the backup
 * rules exclude this file (res/xml/data_extraction_rules.xml), so it does not leave the device.
 */
class SharedPreferencesChatAccessStore(context: Context) : ChatAccessStore {

    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
    private val legacyRoomName = context.getString(R.string.legacy_room_name)

    override fun load(): ChatProfile {
        val name = preferences.getString(NAME_KEY, null).orEmpty()
        return ChatProfile(name, storedRooms() + legacyRoom())
    }

    override fun save(profile: ChatProfile) {
        preferences.edit {
            putString(NAME_KEY, profile.name)
            putString(ROOMS_KEY, JSONArray(profile.rooms.map(::toJson)).toString())
            // The single access of the version before the profile is now in the list.
            remove(LEGACY_TOKEN_KEY)
            remove(LEGACY_SERVER_KEY)
        }
    }

    private fun storedRooms(): List<SavedRoom> {
        val json = preferences.getString(ROOMS_KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { index -> fromJson(array.getJSONObject(index)) }
        } catch (e: JSONException) {
            // A broken entry must not block the app; the player joins the rooms again.
            emptyList()
        }
    }

    private fun legacyRoom(): List<SavedRoom> {
        val token = preferences.getString(LEGACY_TOKEN_KEY, null) ?: return emptyList()
        val serverUrl = preferences.getString(LEGACY_SERVER_KEY, null) ?: return emptyList()
        return listOf(SavedRoom(ChatAccess(serverUrl, token), SavedRoom.UNKNOWN_SESSION_ID, legacyRoomName, ""))
    }

    private fun toJson(room: SavedRoom) = JSONObject()
        .put(SERVER, room.access.serverUrl)
        .put(TOKEN, room.access.token)
        .put(SESSION_ID, room.sessionId)
        .put(SESSION_NAME, room.sessionName)
        .put(JOIN_CODE, room.joinCode)

    private fun fromJson(json: JSONObject) = SavedRoom(
        access = ChatAccess(json.getString(SERVER), json.getString(TOKEN)),
        sessionId = json.getLong(SESSION_ID),
        sessionName = json.getString(SESSION_NAME),
        joinCode = json.optString(JOIN_CODE),
    )

    private companion object {
        const val FILE_NAME = "chat_access"
        const val NAME_KEY = "name"
        const val ROOMS_KEY = "rooms"
        const val LEGACY_TOKEN_KEY = "token"
        const val LEGACY_SERVER_KEY = "server_url"
        const val SERVER = "server"
        const val TOKEN = "token"
        const val SESSION_ID = "sessionId"
        const val SESSION_NAME = "sessionName"
        const val JOIN_CODE = "joinCode"
    }
}
