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
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.framework.ui.MainActivity

/**
 * Notifications of the app: a quiet one for the open connection (foreground service) and one for new
 * messages while the app is not visible. Called on the main thread only.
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

    fun connection(roomName: String?, connected: Boolean): Notification {
        val name = roomName ?: context.getString(R.string.app_name)
        val text = context.getString(if (connected) R.string.connection_connected else R.string.connection_waiting, name)
        return NotificationCompat.Builder(context, CONNECTION_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_chat)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText(text)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(openApp())
            .build()
    }

    // canPost() checks the permission; lint does not see the check in another method.
    @SuppressLint("MissingPermission")
    fun updateConnection(roomName: String?, connected: Boolean) {
        if (canPost()) manager.notify(CONNECTION_ID, connection(roomName, connected))
    }

    @SuppressLint("MissingPermission")
    fun showMessage(message: ChatMessage, room: ChatRoom) {
        if (!canPost()) return
        val sender = if (message.fromGameMaster) {
            context.getString(R.string.participant_game_master, message.senderName)
        } else {
            message.senderName
        }
        val content = message.text?.takeIf { it.isNotBlank() } ?: context.getString(R.string.notification_image)
        val body = if (message.recipientIds.isEmpty()) content else context.getString(R.string.notification_private, content)
        unreadCount += 1
        unreadLines.addLast(context.getString(R.string.notification_line, sender, body))
        while (unreadLines.size > MAX_LINES) unreadLines.removeFirst()

        val style = if (unreadCount == 1) {
            NotificationCompat.BigTextStyle().bigText(body)
        } else {
            NotificationCompat.InboxStyle().also { inbox -> unreadLines.forEach(inbox::addLine) }
                .setSummaryText(room.sessionName)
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
            .setContentIntent(openApp())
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

    private fun openApp(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }

    companion object {
        const val CONNECTION_ID = 1
        private const val MESSAGE_ID = 2
        private const val MESSAGES_CHANNEL = "messages"
        private const val CONNECTION_CHANNEL = "connection"
        private const val MAX_LINES = 5
    }
}
