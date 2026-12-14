package com.moontunnel.app
import android.app.Activity
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

object ThemeState {
  var mode by mutableIntStateOf(0)
  var sysDark by mutableStateOf(true)
  val dark: Boolean get() = when (mode) { 1 -> false; 2 -> true; else -> sysDark }
}

object C {
  private fun pick(d: Long, l: Long) = Color(if (ThemeState.dark) d else l)
  val bg1: Color get() = pick(0xFF0B1020, 0xFFF4F6FF)
  val bg2: Color get() = pick(0xFF151D42, 0xFFE2E7FF)
  val card: Color get() = pick(0xFF182046, 0xFFFFFFFF)
  val accent: Color get() = Color(0xFF7C6CFF)
  val teal: Color get() = pick(0xFF00D4AA, 0xFF00A88A)
  val text: Color get() = pick(0xFFE8ECFF, 0xFF12162E)
  val sub: Color get() = pick(0xFF8B93B8, 0xFF5B6486)
  val red: Color get() = pick(0xFFFF5C7A, 0xFFE0345A)
}

@Composable
fun MoonTheme(content: @Composable () -> Unit) {
  val sys = isSystemInDarkTheme()
  SideEffect { ThemeState.sysDark = sys }
  val dark = ThemeState.dark
  val view = LocalView.current
  SideEffect {
    val w = (view.context as Activity).window
    val ic = WindowCompat.getInsetsController(w, view)
    ic.isAppearanceLightStatusBars = !dark
    ic.isAppearanceLightNavigationBars = !dark
  }
  val scheme = if (dark) darkColorScheme(primary = C.accent, background = C.bg1, surface = C.card,
    onSurface = C.text, onBackground = C.text)
  else lightColorScheme(primary = C.accent, background = C.bg1, surface = C.card,
    onSurface = C.text, onBackground = C.text)
  MaterialTheme(colorScheme = scheme) {
    CompositionLocalProvider(LocalContentColor provides C.text) {
      Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.bg1, C.bg2)))) { content() }
    }
  }
}
