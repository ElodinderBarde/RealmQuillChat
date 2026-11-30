package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.RoomState
import kotlinx.coroutines.launch

/** Same limit as the server (ChatInteractor.MAX_TEXT_LENGTH). */
private const val MAX_TEXT_LENGTH = 2000
private const val MAX_INPUT_LINES = 4

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    state: RoomState,
    recipientIds: List<Long>,
    onToggleRecipient: (Long) -> Unit,
    onSendToAll: () -> Unit,
    onSend: suspend (String) -> Boolean,
    onLeave: () -> Unit,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    var askLeave by rememberSaveable { mutableStateOf(false) }
    val room = state.room
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(room?.sessionName ?: stringResource(R.string.app_name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            text = room?.let { stringResource(R.string.status_line, it.participantName, connectionText(state.connection)) }
                                ?: connectionText(state.connection),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = { TextButton(onClick = { askLeave = true }) { Text(stringResource(R.string.leave)) } },
            )
        },
        bottomBar = {
            if (room != null) Composer(room, recipientIds, state.problem, onToggleRecipient, onSendToAll, onSend)
        },
    ) { padding ->
        if (room == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(state.problem?.let { problemText(it) } ?: stringResource(R.string.status_connecting))
            }
        } else {
            MessageList(state.messages, room, loadImage, Modifier.padding(padding))
        }
    }
    if (askLeave) {
        AlertDialog(
            onDismissRequest = { askLeave = false },
            title = { Text(stringResource(R.string.leave_title)) },
            text = { Text(stringResource(R.string.leave_question)) },
            confirmButton = {
                TextButton(onClick = {
                    askLeave = false
                    onLeave()
                }) { Text(stringResource(R.string.leave)) }
            },
            dismissButton = { TextButton(onClick = { askLeave = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun MessageList(
    messages: List<ChatMessage>,
    room: ChatRoom,
    loadImage: suspend (String) -> ImageBitmap?,
    modifier: Modifier,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.lastIndex)
    }
    if (messages.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.no_messages), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Info messages have no id: their place in the list is their key.
            itemsIndexed(messages, key = { index, message -> if (message.isInfo) "info-$index" else "message-${message.id}" }) { _, message ->
                MessageBubble(message, room, loadImage)
            }
        }
    }
}

/** Recipients ("Alle" or chosen players) and the text field. */
@Composable
private fun Composer(
    room: ChatRoom,
    recipientIds: List<Long>,
    problem: ChatProblem?,
    onToggleRecipient: (Long) -> Unit,
    onSendToAll: () -> Unit,
    onSend: suspend (String) -> Boolean,
) {
    var text by rememberSaveable { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val submit: () -> Unit = {
        if (!sending && text.isNotBlank()) {
            sending = true
            scope.launch {
                if (onSend(text)) text = ""
                sending = false
            }
        }
    }
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            problem?.let { Text(problemText(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = recipientIds.isEmpty(),
                        onClick = onSendToAll,
                        label = { Text(stringResource(R.string.recipients_all)) },
                    )
                }
                items(room.otherParticipants, key = { it.id }) { participant ->
                    FilterChip(
                        selected = participant.id in recipientIds,
                        onClick = { onToggleRecipient(participant.id) },
                        label = {
                            Text(
                                if (participant.gameMaster) {
                                    stringResource(R.string.participant_game_master, participant.name)
                                } else {
                                    participant.name
                                },
                            )
                        },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TEXT_LENGTH) },
                    placeholder = {
                        Text(stringResource(if (recipientIds.isEmpty()) R.string.message_hint_all else R.string.message_hint_private))
                    },
                    maxLines = MAX_INPUT_LINES,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { submit() }),
                    modifier = Modifier.weight(1f),
                )
                FilledIconButton(onClick = submit, enabled = text.isNotBlank() && !sending) {
                    Icon(painterResource(R.drawable.ic_send), contentDescription = stringResource(R.string.send))
                }
            }
        }
    }
}
