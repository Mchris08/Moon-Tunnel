package com.moontunnel.app
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

private val pages = listOf(
  "Welcome to Moon Tunnel" to "Fast, encrypted tunneling with many protocols.",
  "Pick a server" to "Choose a config. Some work only on mobile data or rooted devices.",
  "Get connection time" to "Watch a short ad to add time. Your time shows on the home screen.",
  "Stay protected" to "Packet-capture apps and other VPNs must be off. We will tell you if any are found.",
  "Allow VPN access" to "Android will ask for permission to create a VPN connection. Tap OK.")

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Onboarding(onDone: () -> Unit) {
  val state = rememberPagerState { pages.size }
  val scope = rememberCoroutineScope()
  Column(Modifier.fillMaxSize().padding(24.dp)) {
    HorizontalPager(state, Modifier.weight(1f)) { p ->
      Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
        Text(pages[p].first, style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(16.dp))
        Text(pages[p].second, style = MaterialTheme.typography.bodyLarge)
      }
    }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
      TextButton(onDone) { Text("Skip") }
      Button({ if (state.currentPage == pages.lastIndex) onDone()
        else scope.launch { state.animateScrollToPage(state.currentPage + 1) } }) {
        Text(if (state.currentPage == pages.lastIndex) "Start" else "Next") }
    }
  }
}
