package com.rsvpread.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.rsvpread.app.ui.ReaderScreen
import com.rsvpread.app.ui.ReaderViewModel
import com.rsvpread.app.ui.theme.ReaderTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ReaderViewModel by viewModels {
        ReaderViewModel.factory(
            context = applicationContext,
            sampleText = getString(R.string.sample_text)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleShareIntent(intent)
        }

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val lifecycleOwner = LocalLifecycleOwner.current

            // Keep screen awake only while actively playing RSVP words
            DisposableEffect(uiState.isPlaying) {
                if (uiState.isPlaying) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                onDispose {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Pause playback automatically when leaving the foreground
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        viewModel.pause()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose {
                    lifecycleOwner.lifecycle.removeObserver(observer)
                }
            }

            ReaderTheme(
                themeStyle = uiState.themeStyle,
                pureAmoled = uiState.pureAmoled
            ) {
                ReaderScreen(
                    uiState = uiState,
                    onTogglePlayPause = viewModel::togglePlayPause,
                    onRestart = viewModel::restart,
                    onStepBack = { viewModel.stepBy(-10) },
                    onStepForward = { viewModel.stepBy(10) },
                    onWpmChange = viewModel::setWpm,
                    onOpenInputSheet = viewModel::openInputSheet,
                    onCloseInputSheet = viewModel::closeInputSheet,
                    onLoadText = { text -> viewModel.loadText(text, autoPlay = false) },
                    onOpenSettingsSheet = viewModel::openSettingsSheet,
                    onCloseSettingsSheet = viewModel::closeSettingsSheet,
                    onSelectTheme = viewModel::setThemeStyle,
                    onTogglePureAmoled = viewModel::setPureAmoled,
                    onToggleWarmup = viewModel::setWarmupEnabled,
                    onSelectFontSize = viewModel::setFontSize
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        if (intent.type?.startsWith("text/") != true) return
        val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)?.takeIf { it.isNotBlank() } ?: return
        viewModel.loadText(sharedText, autoPlay = false)
    }
}
