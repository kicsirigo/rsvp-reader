package com.rsvpread.app.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.rsvpread.app.data.ReaderThemeStyle

@Immutable
data class ReaderPalette(
    val isLightTheme: Boolean,
    val backgroundGlow: Color,
    val backgroundTop: Color,
    val backgroundMid: Color,
    val backgroundBottom: Color,
    val cardSurface: Color,
    val cardSurfaceHighlighted: Color,
    val accent: Color,
    val accentText: Color,
    val onAccent: Color,
    val orpAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val borderSubtle: Color,
    val pillContainer: Color
)

val DarkReaderPalette = ReaderPalette(
    isLightTheme = false,
    backgroundGlow = Color(0xFF191724),
    backgroundTop = Color(0xFF161420),
    backgroundMid = Color(0xFF13111C),
    backgroundBottom = Color(0xFF100E18),
    cardSurface = Color(0xFF1F1D2E),
    cardSurfaceHighlighted = Color(0xFF26233A),
    accent = Color(0xFFEBBCBA),
    accentText = Color(0xFFEBBCBA),
    onAccent = Color(0xFF100E18),
    orpAccent = Color(0xFFEB6F92),
    textPrimary = Color(0xFFE0DEF4),
    textSecondary = Color(0xFFABA6C7),
    borderSubtle = Color(0xFF403D52),
    pillContainer = Color(0xFF1B1929)
)

val LightReaderPalette = ReaderPalette(
    isLightTheme = true,
    backgroundGlow = Color(0xFFFAF4ED),
    backgroundTop = Color(0xFFFAF4ED),
    backgroundMid = Color(0xFFF6EFE8),
    backgroundBottom = Color(0xFFF2EAE1),
    cardSurface = Color(0xFFFFFDF9),
    cardSurfaceHighlighted = Color(0xFFF2E9E1),
    accent = Color(0xFFB86B68),
    accentText = Color(0xFF9E514E),
    onAccent = Color(0xFFFFFDF9),
    orpAccent = Color(0xFFB43E5C),
    textPrimary = Color(0xFF3E3A55),
    textSecondary = Color(0xFF6E6A86),
    borderSubtle = Color(0xFFDDD4CB),
    pillContainer = Color(0xFFEFE6DD)
)

fun paletteForTheme(
    themeStyle: ReaderThemeStyle = ReaderThemeStyle.DARK,
    pureAmoled: Boolean = false
): ReaderPalette {
    val base = when (themeStyle) {
        ReaderThemeStyle.DARK -> DarkReaderPalette
        ReaderThemeStyle.LIGHT -> LightReaderPalette
    }
    return if (pureAmoled && !base.isLightTheme) {
        base.copy(
            backgroundGlow = Color(0xFF000000),
            backgroundTop = Color(0xFF000000),
            backgroundMid = Color(0xFF000000),
            backgroundBottom = Color(0xFF000000)
        )
    } else {
        base
    }
}

val LocalReaderPalette = compositionLocalOf { DarkReaderPalette }
val LocalReaderThemeStyle = compositionLocalOf { ReaderThemeStyle.DARK }

object ReaderTheme {
    val palette: ReaderPalette
        @Composable
        get() = LocalReaderPalette.current

    val themeStyle: ReaderThemeStyle
        @Composable
        get() = LocalReaderThemeStyle.current
}

const val READER_THEME_TRANSITION_MS = 600

@Composable
fun ReaderTheme(
    themeStyle: ReaderThemeStyle = ReaderThemeStyle.DARK,
    pureAmoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val target = paletteForTheme(themeStyle = themeStyle, pureAmoled = pureAmoled)
    val animSpec = tween<Color>(durationMillis = READER_THEME_TRANSITION_MS)

    val backgroundGlow by animateColorAsState(target.backgroundGlow, animSpec, label = "bgGlow")
    val backgroundTop by animateColorAsState(target.backgroundTop, animSpec, label = "bgTop")
    val backgroundMid by animateColorAsState(target.backgroundMid, animSpec, label = "bgMid")
    val backgroundBottom by animateColorAsState(target.backgroundBottom, animSpec, label = "bgBottom")
    val cardSurface by animateColorAsState(target.cardSurface, animSpec, label = "cardSurface")
    val cardSurfaceHighlighted by animateColorAsState(
        target.cardSurfaceHighlighted,
        animSpec,
        label = "cardSurfaceHighlighted"
    )
    val accent by animateColorAsState(target.accent, animSpec, label = "accent")
    val accentText by animateColorAsState(target.accentText, animSpec, label = "accentText")
    val onAccent by animateColorAsState(target.onAccent, animSpec, label = "onAccent")
    val orpAccent by animateColorAsState(target.orpAccent, animSpec, label = "orpAccent")
    val textPrimary by animateColorAsState(target.textPrimary, animSpec, label = "textPrimary")
    val textSecondary by animateColorAsState(target.textSecondary, animSpec, label = "textSecondary")
    val borderSubtle by animateColorAsState(target.borderSubtle, animSpec, label = "borderSubtle")
    val pillContainer by animateColorAsState(target.pillContainer, animSpec, label = "pillContainer")

    val animatedPalette = ReaderPalette(
        isLightTheme = target.isLightTheme,
        backgroundGlow = backgroundGlow,
        backgroundTop = backgroundTop,
        backgroundMid = backgroundMid,
        backgroundBottom = backgroundBottom,
        cardSurface = cardSurface,
        cardSurfaceHighlighted = cardSurfaceHighlighted,
        accent = accent,
        accentText = accentText,
        onAccent = onAccent,
        orpAccent = orpAccent,
        textPrimary = textPrimary,
        textSecondary = textSecondary,
        borderSubtle = borderSubtle,
        pillContainer = pillContainer
    )

    val colorScheme = if (target.isLightTheme) {
        lightColorScheme(
            primary = accent,
            onPrimary = onAccent,
            background = backgroundBottom,
            onBackground = textPrimary,
            surface = cardSurface,
            onSurface = textPrimary,
            surfaceVariant = pillContainer,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    } else {
        darkColorScheme(
            primary = accent,
            onPrimary = onAccent,
            background = backgroundBottom,
            onBackground = textPrimary,
            surface = cardSurface,
            onSurface = textPrimary,
            surfaceVariant = pillContainer,
            onSurfaceVariant = textSecondary,
            outline = borderSubtle
        )
    }

    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val isLightBars = target.isLightTheme

    fun syncSystemBars() {
        if (view.isInEditMode) return
        val window = view.context.findActivity()?.window ?: return
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = isLightBars
        controller.isAppearanceLightNavigationBars = isLightBars
    }

    LaunchedEffect(view, isLightBars) {
        syncSystemBars()
    }

    DisposableEffect(lifecycleOwner, view, isLightBars) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                syncSystemBars()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    CompositionLocalProvider(
        LocalReaderPalette provides animatedPalette,
        LocalReaderThemeStyle provides themeStyle
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReaderTypography,
            content = content
        )
    }
}

internal tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
