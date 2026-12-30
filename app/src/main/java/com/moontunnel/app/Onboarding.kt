package com.moontunnel.app

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun Section(title: String, body: String) {
  Card(
    Modifier.fillMaxWidth().padding(vertical = 6.dp),
    shape = RoundedCornerShape(16.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
  ) {
    Column(Modifier.padding(16.dp)) {
      Text(title, fontWeight = FontWeight.Bold, color = Color(0xFF00C896))
      Spacer(Modifier.height(6.dp))
      Text(body, style = MaterialTheme.typography.bodyMedium)
    }
  }
}

@Composable
fun Onboarding(onDone: () -> Unit) {
  val ctx = LocalContext.current
  val uri = LocalUriHandler.current
  Column(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp)) {
    Text("Privacy and permissions", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(8.dp))
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
      Section("VPN permission", "Moon Tunnel uses Android's VPN service to send your device's traffic through an encrypted tunnel to the server you pick. Android will ask you to approve this before connecting.")
      Section("Data we collect", "A device identifier, your connection status and the time you have used. This is used to manage access and stop abuse.")
      Section("What we do not do", "We do not record the sites you visit or the content of your traffic. We do not sell your data.")
      Section("Ads", "Rewarded ads may be shown to earn extra time. Ad networks may collect device identifiers such as the advertising ID and IP address under their own policies.")
      Section("Your control", "You can disconnect at any time and ask us to delete your device record. See the full policy for contact details.")
      TextButton({ uri.openUri("https://moon-tunnel.onrender.com/privacy") }) { Text("Read the full Privacy Policy") }
    }
    Spacer(Modifier.height(8.dp))
    Button(
      onDone, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1FA85A), contentColor = Color.White)
    ) { Text("Agree and continue", fontWeight = FontWeight.Bold) }
    Spacer(Modifier.height(8.dp))
    Button(
      { (ctx as? Activity)?.finish() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp),
      colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White)
    ) { Text("Decline and exit", fontWeight = FontWeight.Bold) }
  }
}
