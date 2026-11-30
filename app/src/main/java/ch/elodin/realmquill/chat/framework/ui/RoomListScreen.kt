package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.adapter.JoinForm
import ch.elodin.realmquill.chat.adapter.RoomListItem

/** Rooms of the player with new messages, join with the code of another room. */
@Composable
fun RoomListScreen(
    name: String,
    rooms: List<RoomListItem>,
    form: JoinForm,
    privacyUrl: String,
    onCodeChange: (String) -> Unit,
    onJoin: () -> Unit,
    onOpen: (String) -> Unit,
    onEditName: () -> Unit,
) {
    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(stringResource(R.string.join_title), style = MaterialTheme.typography.headlineMedium)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.profile_you_are, name), modifier = Modifier.weight(1f))
                TextButton(onClick = onEditName) { Text(stringResource(R.string.profile_change)) }
            }
            if (rooms.isNotEmpty()) {
                Text(stringResource(R.string.rooms_title), style = MaterialTheme.typography.titleMedium)
                Column {
                    rooms.forEach { item ->
                        RoomRow(item, onOpen)
                        HorizontalDivider()
                    }
                }
            }
            JoinField(form, onCodeChange, onJoin)
            PrivacyLink(privacyUrl)
        }
    }
}

@Composable
private fun RoomRow(item: RoomListItem, onOpen: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen(item.room.token) }
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(item.title, style = MaterialTheme.typography.bodyLarge)
            if (item.room.joinCode.isNotEmpty()) {
                Text(
                    stringResource(R.string.room_code, item.room.joinCode),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (item.unread > 0) Badge { Text(item.unread.toString()) }
    }
}

@Composable
private fun JoinField(form: JoinForm, onCodeChange: (String) -> Unit, onJoin: () -> Unit) {
    OutlinedTextField(
        value = form.code,
        onValueChange = onCodeChange,
        label = { Text(stringResource(R.string.code_label)) },
        placeholder = { Text(stringResource(R.string.code_placeholder)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(
            capitalization = KeyboardCapitalization.Characters,
            autoCorrectEnabled = false,
            keyboardType = KeyboardType.Ascii,
            imeAction = ImeAction.Done,
        ),
        keyboardActions = KeyboardActions(onDone = { onJoin() }),
        modifier = Modifier.fillMaxWidth(),
    )
    form.problem?.let { Text(problemText(it), color = MaterialTheme.colorScheme.error) }
    Button(onClick = onJoin, enabled = form.canJoin, modifier = Modifier.fillMaxWidth()) {
        if (form.busy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Text(stringResource(R.string.join_button))
        }
    }
}
