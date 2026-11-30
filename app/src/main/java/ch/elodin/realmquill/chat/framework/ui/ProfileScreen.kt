package ch.elodin.realmquill.chat.framework.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import ch.elodin.realmquill.chat.R
import ch.elodin.realmquill.chat.usecase.ChatEntry

/** Name of the player, once per device; every room uses it. onCancel null: first start, no way back. */
@Composable
fun ProfileScreen(initialName: String, privacyUrl: String, onSave: (String) -> Unit, onCancel: (() -> Unit)?) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    val save = { if (name.isNotBlank()) onSave(name) }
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
            Text(stringResource(R.string.profile_hint), color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(ChatEntry.MAX_NAME_LENGTH) },
                label = { Text(stringResource(R.string.name_label)) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                onCancel?.let { TextButton(onClick = it) { Text(stringResource(R.string.cancel)) } }
                Button(onClick = save, enabled = name.isNotBlank()) { Text(stringResource(R.string.save)) }
            }
            PrivacyLink(privacyUrl)
        }
    }
}

/** Opens the privacy policy of the server in the browser. */
@Composable
fun PrivacyLink(privacyUrl: String) {
    val uriHandler = LocalUriHandler.current
    TextButton(onClick = { uriHandler.openUri(privacyUrl) }) { Text(stringResource(R.string.privacy)) }
}
