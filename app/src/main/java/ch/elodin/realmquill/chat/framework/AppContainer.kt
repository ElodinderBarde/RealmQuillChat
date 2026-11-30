package ch.elodin.realmquill.chat.framework

import android.content.Context
import ch.elodin.realmquill.chat.BuildConfig
import ch.elodin.realmquill.chat.framework.http.OkHttpChatApi
import ch.elodin.realmquill.chat.framework.image.ChatImageCache
import ch.elodin.realmquill.chat.framework.notification.ChatNotifications
import ch.elodin.realmquill.chat.framework.service.ConnectionServiceControl
import ch.elodin.realmquill.chat.framework.storage.SharedPreferencesChatAccessStore
import ch.elodin.realmquill.chat.usecase.ChatApi
import ch.elodin.realmquill.chat.usecase.ChatEntry
import ch.elodin.realmquill.chat.usecase.ChatRoomSessions
import ch.elodin.realmquill.chat.usecase.normalizeServerUrl
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** Composition root: one instance of every part for the whole app (activity and service share them). */
class AppContainer(context: Context) {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val api: ChatApi = OkHttpChatApi(
        OkHttpClient.Builder().connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS).build(),
    )

    val sessions = ChatRoomSessions(api, appScope)
    // A wrong build property must fail at the start, not at the first join.
    private val serverUrl = requireNotNull(normalizeServerUrl(BuildConfig.SERVER_URL)) {
        "Invalid server address in the build configuration: ${BuildConfig.SERVER_URL}"
    }
    val entry = ChatEntry(api, SharedPreferencesChatAccessStore(context), serverUrl)
    val images = ChatImageCache { token, key -> sessions.session(token)?.image(key) }

    /** Privacy policy of the server (public page of the web app). */
    val privacyUrl = "$serverUrl/$PRIVACY_PATH"
    val notifications = ChatNotifications(context)
    val connectionService = ConnectionServiceControl(context)

    private companion object {
        const val CONNECT_TIMEOUT_SECONDS = 10L
        const val PRIVACY_PATH = "datenschutz"
    }
}
