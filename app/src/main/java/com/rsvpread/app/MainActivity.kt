package com.rsvpread.app

import android.content.Intent
import android.net.Uri
import android.os.Build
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
import com.rsvpread.app.domain.DocumentSourceType
import com.rsvpread.app.ui.ReaderScreen
import com.rsvpread.app.ui.ReaderViewModel
import com.rsvpread.app.ui.theme.ReaderTheme

class MainActivity : ComponentActivity() {

    private val viewModel: ReaderViewModel by viewModels {
        ReaderViewModel.factory(
            context = applicationContext,
            sampleText = getString(R.string.sample_text),
            defaultPastedTitle = getString(R.string.pasted_text_title)
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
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
                    onSeekToProgress = viewModel::seekToProgress,
                    onWpmChange = viewModel::setWpm,
                    onOpenInputSheet = viewModel::openInputSheet,
                    onCloseInputSheet = viewModel::closeInputSheet,
                    onLoadText = { text ->
                        viewModel.loadText(
                            raw = text,
                            autoPlay = false,
                            title = getString(R.string.pasted_text_title),
                            sourceType = DocumentSourceType.PASTED
                        )
                    },
                    onImportUri = viewModel::importUri,
                    onOpenRecentDocument = viewModel::openRecentDocument,
                    onOpenChaptersSheet = viewModel::openChaptersSheet,
                    onCloseChaptersSheet = viewModel::closeChaptersSheet,
                    onJumpToSection = viewModel::jumpToSection,
                    onOpenSettingsSheet = viewModel::openSettingsSheet,
                    onCloseSettingsSheet = viewModel::closeSettingsSheet,
                    onSelectTheme = viewModel::setThemeStyle,
                    onTogglePureAmoled = viewModel::setPureAmoled,
                    onToggleWarmup = viewModel::setWarmupEnabled,
                    onSelectFontSize = viewModel::setFontSize,
                    onToggleTraining = viewModel::setTrainingEnabled,
                    onTrainingTargetWpmChange = viewModel::setTrainingTargetWpm,
                    onSelectTrainingPace = viewModel::setTrainingPace
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            Intent.ACTION_VIEW -> {
                val uri = intent.data ?: return
                viewModel.importUri(uri)
            }
            Intent.ACTION_SEND -> {
                val streamUri = extractStreamUri(intent)
                if (streamUri != null) {
                    viewModel.importUri(streamUri)
                    return
                }
                if (intent.type?.startsWith("text/") == true) {
                    val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                        ?.takeIf { it.isNotBlank() }
                        ?: return
                    viewModel.loadText(
                        raw = sharedText,
                        autoPlay = false,
                        title = getString(R.string.shared_text_title),
                        sourceType = DocumentSourceType.SHARED
                    )
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractStreamUri(intent: Intent): Uri? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        }
}
