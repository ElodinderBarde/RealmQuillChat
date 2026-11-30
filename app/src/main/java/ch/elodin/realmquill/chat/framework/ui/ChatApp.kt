package ch.elodin.realmquill.chat.framework.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ch.elodin.realmquill.chat.adapter.ChatViewModel

/** Profile (name once), room list or open room. loadImage: token of the room and key of the image. */
@Composable
fun ChatApp(viewModel: ChatViewModel, privacyUrl: String, loadImage: suspend (String, String) -> ImageBitmap?) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val openRoom by viewModel.openRoom.collectAsStateWithLifecycle()
    val hasRooms by viewModel.hasRooms.collectAsStateWithLifecycle()
    var editingName by rememberSaveable { mutableStateOf(false) }

    if (hasRooms) NotificationPermissionRequest()
    val room = openRoom
    when {
        profile.name.isBlank() || editingName -> ProfileScreen(
            initialName = profile.name,
            privacyUrl = privacyUrl,
            onSave = { name ->
                viewModel.saveName(name)
                editingName = false
            },
            onCancel = if (profile.name.isBlank()) null else ({ editingName = false }),
        )
        room != null -> RoomScreen(
            view = room,
            onBack = viewModel::closeRoom,
            onLeave = { viewModel.leave(room.token) },
            onSelectChat = viewModel::selectChat,
            onStartPrivateChat = viewModel::startPrivateChat,
            onSend = viewModel::send,
            loadImage = { key -> loadImage(room.token, key) },
        )
        else -> {
            val rooms by viewModel.rooms.collectAsStateWithLifecycle()
            val form by viewModel.form.collectAsStateWithLifecycle()
            RoomListScreen(
                name = profile.name,
                rooms = rooms,
                form = form,
                privacyUrl = privacyUrl,
                onCodeChange = viewModel::changeCode,
                onJoin = viewModel::join,
                onOpen = viewModel::openRoom,
                onEditName = { editingName = true },
            )
        }
    }
}

/** Android 13+: without this permission new messages give no notification. Asked once while in a room. */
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
