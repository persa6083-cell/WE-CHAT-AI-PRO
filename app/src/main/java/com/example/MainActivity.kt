package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.app.configureAppCheck
import com.example.notifications.TaskNotificationHelper
import com.example.ui.screens.WeChaChatScreen
import com.example.ui.theme.WeChaAiTheme
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {

    private val chatViewModel: ChatViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        // Create notification channel proactively (no runtime permission requested here)
        TaskNotificationHelper.ensureChannel(this)

        enableEdgeToEdge()

        setContent {
            WeChaAiTheme {
                WeChaChatScreen(viewModel = chatViewModel)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        chatViewModel.setAppInBackground(false)
    }

    override fun onStop() {
        super.onStop()
        chatViewModel.setAppInBackground(true)
    }
}
