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
import ch.elodin.realmquill.chat.framework.notification.ConnectionSummary
import ch.elodin.realmquill.chat.usecase.ChatRoomSession
import ch.elodin.realmquill.chat.usecase.Connection
import ch.elodin.realmquill.chat.usecase.RoomState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

/**
 * Keeps the push connections of all rooms alive while the phone shows another app (Android stops the
 * network of background apps). Shows new messages of every room as notifications.
 */
class ChatConnectionService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var observing = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as ChatApplication).container
        ServiceCompat.startForeground(
            this,
            ChatNotifications.CONNECTION_ID,
            container.notifications.connection(summaryOf(container.sessions.sessions.value.values.map { it.state.value })),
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

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observe(container: AppContainer) {
        scope.launch {
            container.sessions.incoming.collect { roomMessage ->
                if (!isAppVisible()) container.notifications.showMessage(roomMessage)
            }
        }
        scope.launch {
            container.sessions.sessions
                .flatMapLatest { byToken -> summaries(byToken.values) }
                .distinctUntilChanged()
                .collect { summary ->
                    if (summary.rooms == 0) stopSelf() else container.notifications.updateConnection(summary)
                }
        }
    }

    private fun summaries(sessions: Collection<ChatRoomSession>): Flow<ConnectionSummary> =
        if (sessions.isEmpty()) {
            flowOf(ConnectionSummary(rooms = 0, connected = 0, singleRoomName = null))
        } else {
            combine(sessions.map { it.state }) { states -> summaryOf(states.toList()) }
        }

    private fun summaryOf(states: List<RoomState>): ConnectionSummary =
        ConnectionSummary(
            rooms = states.size,
            connected = states.count { it.connection == Connection.CONNECTED },
            singleRoomName = states.singleOrNull()?.room?.sessionName,
        )

    private fun isAppVisible(): Boolean =
        ProcessLifecycleOwner.get().lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun foregroundServiceType(): Int =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING else 0
}
