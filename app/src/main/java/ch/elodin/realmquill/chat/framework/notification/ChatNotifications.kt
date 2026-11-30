package ch.elodin.realmquill.chat.framework.notification

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.framework.ui.MainActivity
import ch.elodin.realmquill.chat.usecase.RoomMessage

/** Connections of all rooms for the quiet notification of the foreground service. */
data class ConnectionSummary(val rooms: Int, val connected: Int, val singleRoomName: String?)

/**
 * Notifications of the app: a quiet one for the open connections (foreground service) and one for new
 * messages of all rooms while the app is not visible. Called on the main thread only.
 */
class ChatNotifications(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)
    private val unreadLines = ArrayDeque<String>()
    private var unreadCount = 0

    fun createChannels() {
        val system = context.getSystemService(NotificationManager::class.java)
        system.createNotificationChannel(
            NotificationChannel(MESSAGES_CHANNEL, context.getString(R.string.channel_messages), NotificationManager.IMPORTANCE_HIGH),
        )
        system.createNotificationChannel(
            NotificationChannel(CONNECTION_CHANNEL, context.getString(R.string.channel_connection), NotificationManager.IMPORTANCE_MIN),
        )
    }

    fun connection(summary: ConnectionSummary): Notification {
        val text = if (summary.rooms == 1) {
            val name = summary.singleRoomName ?: context.getString(R.string.app_name)
            context.getString(if (summary.connected == 1) R.string.connection_connected else R.string.connection_waiting, name)
        } else {
            context.getString(R.string.connection_rooms, summary.connected, summary.rooms)
        }
        return NotificationCompat.Builder(context, CONNECTION_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chat)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openApp(token = null))
            .build()
    }

    // canPost() checks the permission; lint does not see the check in another method.
    @SuppressLint("MissingPermission")
    fun updateConnection(summary: ConnectionSummary) {
        if (canPost()) manager.notify(CONNECTION_ID, connection(summary))
    }

    @SuppressLint("MissingPermission")
    /** A tap opens the room of the newest message. */
    fun showMessage(roomMessage: RoomMessage) {
        if (!canPost()) return
        val (token, room, message) = roomMessage
        val sender = if (message.fromGameMaster) {
            context.getString(R.string.participant_game_master, message.senderName)
        } else {
            message.senderName
        }
        val content = message.text?.takeIf { it.isNotBlank() } ?: context.getString(R.string.notification_image)
        val body = if (message.recipientIds.isEmpty()) content else context.getString(R.string.notification_private, content)
        unreadCount += 1
        unreadLines.addLast(context.getString(R.string.notification_room_line, room.sessionName, sender, body))
        while (unreadLines.size > MAX_LINES) unreadLines.removeFirst()

        val style = if (unreadCount == 1) {
            NotificationCompat.BigTextStyle().bigText(body)
        } else {
            NotificationCompat.InboxStyle().also { inbox -> unreadLines.forEach(inbox::addLine) }
        }
        val notification = NotificationCompat.Builder(context, MESSAGES_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chat)
            .setContentTitle(sender)
            .setContentText(body)
            .setSubText(room.sessionName)
            .setStyle(style)
            .setNumber(unreadCount)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setContentIntent(openApp(token))
            .build()
        manager.notify(MESSAGE_ID, notification)
    }

    /** The player sees the chat: the message notification is no longer needed. */
    fun clearMessages() {
        unreadLines.clear()
        unreadCount = 0
        manager.cancel(MESSAGE_ID)
    }

    private fun canPost(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** token null: the app opens where it was; else the room of the token. */
    private fun openApp(token: String?): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        token?.let { intent.putExtra(MainActivity.EXTRA_ROOM_TOKEN, it) }
        val requestCode = if (token == null) OPEN_APP_REQUEST else OPEN_ROOM_REQUEST
        return PendingIntent.getActivity(context, requestCode, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CONNECTION_ID = 1
        private const val MESSAGE_ID = 2
        private const val MESSAGES_CHANNEL = "messages"
        private const val CONNECTION_CHANNEL = "connection"
        private const val MAX_LINES = 5
        private const val OPEN_APP_REQUEST = 0
        private const val OPEN_ROOM_REQUEST = 1
    }
}
