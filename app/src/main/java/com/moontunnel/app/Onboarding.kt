package com.moontunnel.app
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private class Page(val icon: ImageVector, val c1: Color, val c2: Color, val title: String, val body: String)

private val pages = listOf(
  Page(Icons.Filled.NightsStay, Color(0xFF7C6CFF), Color(0xFF4B3FD1), "Welcome to Moon Tunnel", "Fast, secure tunneling with many protocols in one app."),
  Page(Icons.Filled.Public, Color(0xFF00B3E6), Color(0xFF0072C6), "Choose a server", "Pick a server and protocol that works best on your network."),
  Page(Icons.Filled.PlayCircle, Color(0xFFFF8A4C), Color(0xFFE5484D), "Get connection time", "Watch a short ad to add time, then connect and browse freely."),
  Page(Icons.Filled.Shield, Color(0xFF00D4AA), Color(0xFF00916F), "Stay protected", "Packet-capture apps and other VPNs must be off. We will warn you if any are found."),
  Page(Icons.Filled.VpnKey, Color(0xFFB06CFF), Color(0xFF6C3FD1), "Allow VPN access", "Android will ask permission to set up a VPN. Tap OK to continue."))

@Composable
private fun Illustration(p: Page) {
  Box(Modifier.size(280.dp), Alignment.Center) {
    Box(Modifier.size(280.dp).background(Brush.radialGradient(listOf(p.c1.copy(alpha = 0.35f), Color.Transparent)), CircleShape))
    Box(Modifier.size(180.dp).background(Brush.linearGradient(listOf(p.c1, p.c2)), CircleShape), Alignment.Center) {
      Icon(p.icon, null, Modifier.size(90.dp), tint = Color.White)
    }
    Box(Modifier.align(Alignment.TopStart).padding(start = 24.dp, top = 40.dp).size(48.dp)
      .background(C.card, CircleShape), Alignment.Center) { Icon(Icons.Filled.Lock, null, tint = C.teal) }
    Box(Modifier.align(Alignment.BottomEnd).padding(end = 24.dp, bottom = 40.dp).size(48.dp)
      .background(C.card, CircleShape), Alignment.Center) { Icon(Icons.Filled.Bolt, null, tint = Color(0xFFFFC857)) }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Onboarding(onDone: () -> Unit) {
  val state = rememberPagerState { pages.size }
  val scope = rememberCoroutineScope()
  val last = state.currentPage == pages.lastIndex
  Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.End) {
      TextButton(onDone) { Text("Skip", color = C.sub) }
    }
    HorizontalPager(state, Modifier.weight(1f)) { i ->
      Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Illustration(pages[i])
        Spacer(Modifier.height(24.dp))
        Text(pages[i].title, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(pages[i].body, color = C.sub, fontSize = 16.sp, textAlign = TextAlign.Center)
      }
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 16.dp), Arrangement.Center) {
      repeat(pages.size) { i ->
        val sel = i == state.currentPage
        Box(Modifier.padding(4.dp).height(8.dp).width(if (sel) 24.dp else 8.dp)
          .background(if (sel) C.accent else C.sub.copy(alpha = 0.4f), RoundedCornerShape(4.dp)))
      }
    }
    Button({ if (last) onDone() else scope.launch { state.animateScrollToPage(state.currentPage + 1) } },
      Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp),
      colors = ButtonDefaults.buttonColors(containerColor = C.accent)) {
      Text(if (last) "Get started" else "Next", fontSize = 17.sp)
    }
  }
}
