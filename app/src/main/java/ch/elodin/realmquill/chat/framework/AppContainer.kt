package ch.elodin.realmquill.chat.framework

import android.content.Context
import ch.elodin.realmquill.chat.framework.http.OkHttpChatApi
import ch.elodin.realmquill.chat.framework.image.ChatImageCache
import ch.elodin.realmquill.chat.framework.notification.ChatNotifications
import ch.elodin.realmquill.chat.framework.service.ConnectionServiceControl
import ch.elodin.realmquill.chat.framework.storage.SharedPreferencesChatAccessStore
import ch.elodin.realmquill.chat.usecase.ChatApi
import ch.elodin.realmquill.chat.usecase.ChatEntry
import ch.elodin.realmquill.chat.usecase.ChatRoomSession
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

    val session = ChatRoomSession(api, appScope)
    val entry = ChatEntry(api, SharedPreferencesChatAccessStore(context))
    val images = ChatImageCache(session::image)
    val notifications = ChatNotifications(context)
    val connectionService = ConnectionServiceControl(context)

    private companion object {
        const val CONNECT_TIMEOUT_SECONDS = 10L
    }
}
