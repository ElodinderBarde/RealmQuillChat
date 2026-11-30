package ch.elodin.realmquill.chat.framework.storage

import android.content.Context
import androidx.core.content.edit
import ch.elodin.realmquill.chat.entity.ChatAccess
import ch.elodin.realmquill.chat.usecase.ChatAccessStore
import ch.elodin.realmquill.chat.usecase.StoredEntry

/**
 * Private storage of the app. The token is the access to the room: the backup rules exclude this file
 * (res/xml/data_extraction_rules.xml), so it does not leave the device.
 */
class SharedPreferencesChatAccessStore(context: Context) : ChatAccessStore {

    private val preferences = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)

    override fun load(): StoredEntry {
        val serverUrl = preferences.getString(SERVER_KEY, null).orEmpty()
        val token = preferences.getString(TOKEN_KEY, null)
        return StoredEntry(
            serverUrl = serverUrl,
            name = preferences.getString(NAME_KEY, null).orEmpty(),
            access = token?.let { ChatAccess(serverUrl, it) },
        )
    }

    override fun save(entry: StoredEntry) {
        preferences.edit {
            putString(SERVER_KEY, entry.access?.serverUrl ?: entry.serverUrl)
            putString(NAME_KEY, entry.name)
            if (entry.access == null) remove(TOKEN_KEY) else putString(TOKEN_KEY, entry.access.token)
        }
    }

    private companion object {
        const val FILE_NAME = "chat_access"
        const val SERVER_KEY = "server_url"
        const val NAME_KEY = "name"
        const val TOKEN_KEY = "token"
    }
}
