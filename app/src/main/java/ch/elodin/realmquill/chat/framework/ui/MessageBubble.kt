package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.usecase.audienceFor
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())

/** Own messages on the right, messages of the DM with a coloured frame, infos in the middle. */
@Composable
fun MessageBubble(message: ChatMessage, room: ChatRoom, loadImage: suspend (String) -> ImageBitmap?) {
    if (message.isInfo) {
        Text(
            text = message.text.orEmpty(),
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val own = message.senderId == room.participantId
    val sender = when {
        own -> stringResource(R.string.sender_you)
        message.fromGameMaster -> stringResource(R.string.participant_game_master, message.senderName)
        else -> message.senderName
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (own) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = if (own) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            border = if (message.fromGameMaster) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(sender, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = "${audienceText(message.audienceFor(room))} · ${TIME_FORMAT.format(message.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                message.imageKey?.let { ChatImage(it, loadImage) }
                message.text?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}
