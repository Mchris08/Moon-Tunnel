package com.moontunnel.app
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

object C {
  val bg1 = Color(0xFF0B1020); val bg2 = Color(0xFF151D42)
  val card = Color(0xFF182046); val accent = Color(0xFF7C6CFF)
  val teal = Color(0xFF00D4AA); val text = Color(0xFFE8ECFF)
  val sub = Color(0xFF8B93B8); val red = Color(0xFFFF5C7A)
}

@Composable
fun MoonTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = darkColorScheme(primary = C.accent, background = C.bg1,
    surface = C.card, onSurface = C.text, onBackground = C.text)) {
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(C.bg1, C.bg2)))) { content() }
  }
}
