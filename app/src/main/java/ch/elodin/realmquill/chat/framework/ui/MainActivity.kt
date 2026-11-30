package ch.elodin.realmquill.chat.framework.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import ch.elodin.realmquill.chat.adapter.ChatViewModel
import ch.elodin.realmquill.chat.framework.AppContainer
import ch.elodin.realmquill.chat.framework.ChatApplication
import ch.elodin.realmquill.chat.framework.ui.theme.ChatTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val container: AppContainer
        get() = (application as ChatApplication).container

    private val viewModel: ChatViewModel by viewModels { ChatViewModel.factory(container.entry, container.sessions) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The service starts while the activity is visible; Android 12+ refuses a start from the background.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.hasRooms.collect { hasRooms ->
                    if (hasRooms) container.connectionService.start() else container.connectionService.stop()
                }
            }
        }
        if (savedInstanceState == null) openRoomOf(intent)
        setContent {
            ChatTheme {
                ChatApp(viewModel, container.privacyUrl, container.images::load)
            }
        }
    }

    /** A tap on a message notification while the activity exists. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRoomOf(intent)
    }

    override fun onResume() {
        super.onResume()
        container.notifications.clearMessages()
    }

    private fun openRoomOf(intent: Intent?) {
        intent?.getStringExtra(EXTRA_ROOM_TOKEN)?.let(viewModel::openRoom)
    }

    companion object {
        /** Token of the room that a notification opens. */
        const val EXTRA_ROOM_TOKEN = "ch.elodin.realmquill.chat.ROOM_TOKEN"
    }
}
