package ch.elodin.realmquill.chat.framework.service

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import ch.elodin.realmquill.chat.framework.AppContainer
import ch.elodin.realmquill.chat.framework.ChatApplication
import ch.elodin.realmquill.chat.framework.notification.ChatNotifications
import ch.elodin.realmquill.chat.usecase.Connection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps the push connection alive while the player is in a room and the phone shows another app
 * (Android stops the network of background apps). Shows new messages as notifications.
 */
class ChatConnectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as ChatApplication).container
        val state = container.session.state.value
        ServiceCompat.startForeground(
            this,
            ChatNotifications.CONNECTION_ID,
            container.notifications.connection(state.room?.sessionName, state.connection == Connection.CONNECTED),
            foregroundServiceType(),
        )
        if (!observing) {
            observing = true
            observe(container)
        }
        // After the system ends the app, the player opens it again; the app then restarts the service.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun observe(container: AppContainer) {
        scope.launch {
            container.session.incoming.collect { message ->
                val room = container.session.state.value.room
                if (room != null && !isAppVisible()) container.notifications.showMessage(message, room)
            }
        }
        scope.launch {
            container.session.state
                .map { ConnectionView(it.room?.sessionName, it.connection == Connection.CONNECTED, it.denied) }
                .distinctUntilChanged()
                .collect { view ->
                    if (view.denied) stopSelf() else container.notifications.updateConnection(view.roomName, view.connected)
                }
        }
    }

    private fun isAppVisible(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING else 0

    private data class ConnectionView(val roomName: String?, val connected: Boolean, val denied: Boolean)
}
