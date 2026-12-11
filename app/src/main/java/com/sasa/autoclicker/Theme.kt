package com.sasa.autoclicker

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

class Pal(
    val bg: Color, val surface: Color, val surface2: Color,
    val text: Color, val sub: Color, val accent: Color, val dark: Boolean
) {
    val border: Color get() = if (dark) Color.White.copy(alpha = 0.07f) else Color.Black.copy(alpha = 0.06f)
}

val LocalPal = staticCompositionLocalOf<Pal> { error("Pal not provided") }

@Composable
private fun anim(c: Color): Color = animateColorAsState(c, tween(Store.ms(350)), label = "c").value

@Composable
fun LuminaTheme(content: @Composable () -> Unit) {
    val dark = when (Store.themeMode) { 1 -> false; 2 -> true; else -> isSystemInDarkTheme() }
    val accent = Color(Store.highlights[Store.highlight.coerceIn(0, Store.highlights.lastIndex)])
    val t = if (dark)
        Pal(Color(0xFF0B0E17), Color(0xFF141926), Color(0xFF1E2535), Color.White, Color(0xFF8A93A8), accent, true)
    else
        Pal(Color(0xFFF2F4F9), Color.White, Color(0xFFE9EDF5), Color(0xFF111522), Color(0xFF6A7288), accent, false)
    val pal = Pal(anim(t.bg), anim(t.surface), anim(t.surface2), anim(t.text), anim(t.sub), anim(t.accent), dark)

    val view = LocalView.current
    SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            val c = WindowCompat.getInsetsController(w, view)
            c.isAppearanceLightStatusBars = !dark
            c.isAppearanceLightNavigationBars = !dark
        }
    }
    val scheme = if (dark)
        darkColorScheme(primary = pal.accent, background = pal.bg, surface = pal.surface2, onSurface = pal.text)
    else
        lightColorScheme(primary = pal.accent, background = pal.bg, surface = pal.surface, onSurface = pal.text)
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPal provides pal, content = content)
    }
}
