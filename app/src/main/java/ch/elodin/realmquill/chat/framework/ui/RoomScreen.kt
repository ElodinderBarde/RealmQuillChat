package ch.elodin.realmquill.chat.framework.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Checkbox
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
import ch.elodin.realmquill.chat.adapter.ChatTab
import ch.elodin.realmquill.chat.adapter.OpenRoomView
import ch.elodin.realmquill.chat.entity.ChatMessage
import ch.elodin.realmquill.chat.entity.ChatParticipant
import ch.elodin.realmquill.chat.entity.ChatRoom
import ch.elodin.realmquill.chat.usecase.ChatKey
import ch.elodin.realmquill.chat.usecase.ChatProblem
import ch.elodin.realmquill.chat.usecase.toggled
import kotlinx.coroutines.launch

/** Same limit as the server (ChatInteractor.MAX_TEXT_LENGTH). */
private const val MAX_TEXT_LENGTH = 2000
private const val MAX_INPUT_LINES = 4

/**
 * Open room: tabs for the room chat (to all) and the private chats (1:1 and group), "+ PM" for a new one.
 * The open tab decides the recipients. Back: to the room list, the connection stays open.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoomScreen(
    view: OpenRoomView,
    onBack: () -> Unit,
    onLeave: () -> Unit,
    onSelectChat: (ChatKey) -> Unit,
    onStartPrivateChat: (List<Long>) -> Unit,
    onSend: suspend (String) -> Boolean,
    loadImage: suspend (String) -> ImageBitmap?,
) {
    var askLeave by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    BackHandler(onBack = onBack)
    val state = view.state
    val room = state.room
    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    navigationIcon = { TextButton(onClick = onBack) { Text(stringResource(R.string.rooms_back)) } },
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
                if (room != null) ChatTabs(view.tabs, view.openKey, onSelectChat, onNewPrivateChat = { picking = true })
            }
        },
        bottomBar = {
            if (room != null) Composer(view.openKey, view.tabs, state.problem, onSend)
        },
    ) { padding ->
        if (room == null) {
            Box(modifier = Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(state.problem?.let { problemText(it) } ?: stringResource(R.string.status_connecting))
            }
        } else {
            MessageList(view.messages, room, loadImage, Modifier.padding(padding))
        }
    }
    if (picking && room != null) {
        PrivateChatDialog(
            others = room.otherParticipants,
            onStart = { memberIds ->
                picking = false
                onStartPrivateChat(memberIds)
            },
            onDismiss = { picking = false },
        )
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
private fun ChatTabs(tabs: List<ChatTab>, openKey: ChatKey, onSelect: (ChatKey) -> Unit, onNewPrivateChat: () -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        items(tabs, key = { it.key.value }) { tab ->
            FilterChip(
                selected = tab.key == openKey,
                onClick = { onSelect(tab.key) },
                label = {
                    BadgedBox(badge = { if (tab.unread > 0) Badge { Text(tab.unread.toString()) } }) {
                        Text(chatTitle(tab), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
            )
        }
        item {
            TextButton(onClick = onNewPrivateChat) { Text(stringResource(R.string.private_chat_new)) }
        }
    }
}

/** Members of a new private chat: one person for 1:1, several for a group. */
@Composable
private fun PrivateChatDialog(others: List<ChatParticipant>, onStart: (List<Long>) -> Unit, onDismiss: () -> Unit) {
    var memberIds by remember { mutableStateOf(emptyList<Long>()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.private_chat_title)) },
        text = {
            Column {
                Text(stringResource(R.string.private_chat_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (others.isEmpty()) Text(stringResource(R.string.private_chat_nobody))
                others.forEach { participant ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { memberIds = memberIds.toggled(participant.id) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = participant.id in memberIds, onCheckedChange = { memberIds = memberIds.toggled(participant.id) })
                        Text(participantLabel(participant))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onStart(memberIds) }, enabled = memberIds.isNotEmpty()) {
                Text(stringResource(R.string.private_chat_open))
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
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

/** Text field; the recipients follow from the open chat. */
@Composable
private fun Composer(openKey: ChatKey, tabs: List<ChatTab>, problem: ChatProblem?, onSend: suspend (String) -> Boolean) {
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
    val openTab = tabs.find { it.key == openKey }
    val placeholder = if (openTab == null || openKey.isRoom) {
        stringResource(R.string.message_hint_all)
    } else {
        stringResource(R.string.message_hint_private_to, chatTitle(openTab))
    }
    Surface(tonalElevation = 3.dp) {
        Column(
            modifier = Modifier
                .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            problem?.let { Text(problemText(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.take(MAX_TEXT_LENGTH) },
                    placeholder = { Text(placeholder, maxLines = 1, overflow = TextOverflow.Ellipsis) },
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
