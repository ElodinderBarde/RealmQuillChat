package ch.elodin.realmquill.chat.framework.ui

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

    private val viewModel: ChatViewModel by viewModels { ChatViewModel.factory(container.entry, container.session) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The service starts while the activity is visible; Android 12+ refuses a start from the background.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.inRoom.collect { inRoom ->
                    if (inRoom) container.connectionService.start() else container.connectionService.stop()
                }
            }
        }
        setContent {
            ChatTheme {
                ChatApp(viewModel, container.images::load)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        container.notifications.clearMessages()
    }
}
