package ch.elodin.realmquill.chat.framework.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.elodin.realmquill.chat.adapter.ChatViewModel

/** Join screen or open room. */
@Composable
fun ChatApp(viewModel: ChatViewModel, loadImage: suspend (String) -> ImageBitmap?) {
    val inRoom by viewModel.inRoom.collectAsStateWithLifecycle()
    if (inRoom) {
        NotificationPermissionRequest()
        val room by viewModel.room.collectAsStateWithLifecycle()
        val recipientIds by viewModel.recipientIds.collectAsStateWithLifecycle()
        RoomScreen(
            state = room,
            recipientIds = recipientIds,
            onToggleRecipient = viewModel::toggleRecipient,
            onSendToAll = viewModel::sendToAll,
            onSend = viewModel::send,
            onLeave = { viewModel.leave() },
            loadImage = loadImage,
        )
    } else {
        val form by viewModel.form.collectAsStateWithLifecycle()
        JoinScreen(
            form = form,
            onServerChange = viewModel::changeServer,
            onCodeChange = viewModel::changeCode,
            onNameChange = viewModel::changeName,
            onJoin = viewModel::join,
        )
    }
}

/** Android 13+: without this permission new messages give no notification. Asked once per room. */
@Composable
private fun NotificationPermissionRequest() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
