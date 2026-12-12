package com.zuno.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import com.zuno.ai.auth.AuthViewModel
import com.zuno.ai.auth.extractMagicLinkToken
import com.zuno.ai.push.CallNotification
import com.zuno.ai.push.DeepLink
import com.zuno.ai.push.Push
import com.zuno.ai.reminders.Reminders
import com.zuno.ai.ui.ZunoApp
import com.zuno.ai.ui.theme.ZunoTheme
import com.zuno.ai.viewmodel.VoiceSessionViewModel
import com.zuno.ai.viewmodel.ZunoViewModel
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {

    private val viewModel: VoiceSessionViewModel by viewModels()
    private val authViewModel: AuthViewModel by viewModels()
    private val zunoViewModel: ZunoViewModel by viewModels()

    /** Where a notification tap should go (chat, scheduled session, topic); cleared once handled. */
    private val deepLink = MutableStateFlow<DeepLink?>(null)
    private var handledChatIntent: String? = null
    private var handledMagicLinkToken: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        window.setBackgroundDrawableResource(R.color.background)

        // Track the redeemed token in saved state so rotation skips re-redeeming a single-use link,
        // while process recreation from the email app still redeems a newly arrived magic link.
        handledMagicLinkToken = savedInstanceState?.getString(KEY_HANDLED_MAGIC_LINK_TOKEN)
        handleMagicLinkIfNeeded(intent)
        // A reminder tap can also recreate the activity from saved state (process was killed), so check
        // the intent whenever it hasn't been handled yet.
        handledChatIntent = savedInstanceState?.getString(KEY_HANDLED_CHAT_INTENT)
        handleOpenChat(intent)
        Push.ensureChannels(this)
        CallNotification.ensureChannel(this)
        Reminders.ensureChannel(this)

        setContent {
            ZunoTheme {
                val permissions = remember {
                    mutableListOf(Manifest.permission.RECORD_AUDIO).apply {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            add(Manifest.permission.BLUETOOTH_CONNECT)
                        }
                    }.toTypedArray()
                }

                var pendingVoiceAction by remember { mutableStateOf<(() -> Unit)?>(null) }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { grantResults ->
                    val audioGranted = grantResults[Manifest.permission.RECORD_AUDIO] == true ||
                        ContextCompat.checkSelfPermission(
                            this@MainActivity,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED

                    val action = pendingVoiceAction
                    pendingVoiceAction = null
                    if (audioGranted) {
                        action?.invoke()
                    }
                }

                fun runWithVoicePermissions(action: () -> Unit) {
                    val missingPermissions = permissions.filter {
                        ContextCompat.checkSelfPermission(this@MainActivity, it) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missingPermissions.isEmpty()) {
                        action()
                    } else {
                        pendingVoiceAction = action
                        permissionLauncher.launch(missingPermissions.toTypedArray())
                    }
                }

                ZunoApp(
                    viewModel = viewModel,
                    authViewModel = authViewModel,
                    zunoViewModel = zunoViewModel,
                    runWithVoicePermissions = ::runWithVoicePermissions,
                    deepLink = deepLink,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        Push.setAppForeground(true)
    }

    override fun onStop() {
        super.onStop()
        Push.setAppForeground(false)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleMagicLinkIfNeeded(intent)
        handledChatIntent = null
        handleOpenChat(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_HANDLED_CHAT_INTENT, handledChatIntent)
        outState.putString(KEY_HANDLED_MAGIC_LINK_TOKEN, handledMagicLinkToken)
    }

    private fun handleMagicLinkIfNeeded(intent: Intent?) {
        val uri = intent?.data
        val token = extractMagicLinkToken(uri) ?: return
        if (token == handledMagicLinkToken) return
        handledMagicLinkToken = token
        authViewModel.handleMagicLink(uri)
    }

    private fun handleOpenChat(intent: Intent?) {
        val link = DeepLink.from(intent) ?: return
        if (intent?.action == handledChatIntent) return
        handledChatIntent = intent?.action
        deepLink.value = link
    }

    private companion object {
        const val KEY_HANDLED_CHAT_INTENT = "handled_chat_intent"
        const val KEY_HANDLED_MAGIC_LINK_TOKEN = "handled_magic_link_token"
    }
}
