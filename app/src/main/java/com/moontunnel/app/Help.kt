package com.moontunnel.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp


@Composable
fun MoonwalkerFooter() {
  val light = C.bg1.luminance() > 0.5f
  val glow = if (light) Color(0xFF5B21D6) else Color(0xFFC4A8FF)
  val fill = if (light) Color(0xFF2E1065) else Color(0xFFFFFFFF)
  val t = rememberInfiniteTransition(label = "glow")
  val g by t.animateFloat(10f, 30f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "g")
  Column(Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("DEVELOPED BY", color = if (light) Color(0xFF4C3A8A) else C.sub, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 5.sp)
    Spacer(Modifier.height(4.dp))
    Text("MOONWALKER", color = fill, fontSize = 28.sp, fontWeight = FontWeight.Black,
      fontFamily = FontFamily.SansSerif, letterSpacing = 7.sp,
      style = TextStyle(shadow = Shadow(color = glow, offset = Offset(0f, 0f), blurRadius = g)))
  }
}
