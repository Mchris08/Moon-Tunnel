package com.moontunnel.app
import android.app.Activity
import android.content.Intent
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
  private var pending: Intent? = null
  private val vpnPerm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    if (it.resultCode == Activity.RESULT_OK) pending?.let { i -> startForegroundService(i) } }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val prefs = getSharedPreferences("moon", MODE_PRIVATE)
    setContent { MaterialTheme(colorScheme = darkColorScheme()) { Surface(Modifier.fillMaxSize()) {
      var seen by remember { mutableStateOf(prefs.getBoolean("seen", false)) }
      var errors by remember { mutableStateOf(listOf<String>()) }
      if (!seen) Onboarding { prefs.edit().putBoolean("seen", true).apply(); seen = true }
      else Column(Modifier.padding(24.dp)) {
        Text("Moon Tunnel", style = MaterialTheme.typography.headlineLarge)
        Spacer(Modifier.height(24.dp))
        Button({ /* Stage 2: rewarded ad then /api/reward */ }) { Text("Watch ad: add time") }
        Spacer(Modifier.height(12.dp))
        Button({
          val cfg = Config("Demo", "vless", "example.com", 443)
          errors = Guard.check(this@MainActivity, cfg)
          if (errors.isEmpty()) {
            val i = Intent(this@MainActivity, TunnelService::class.java)
              .putExtra("expiry", System.currentTimeMillis() + 30 * 60_000L)
            pending = i
            val p = VpnService.prepare(this@MainActivity)
            if (p != null) vpnPerm.launch(p) else startForegroundService(i)
          }
        }) { Text("Connect") }
        Spacer(Modifier.height(12.dp))
        Button({ startService(Intent(this@MainActivity, TunnelService::class.java).setAction("STOP")) }) { Text("Disconnect") }
        if (errors.isNotEmpty()) {
          Spacer(Modifier.height(16.dp))
          Text("Error log", color = MaterialTheme.colorScheme.error)
          errors.forEach { Text("- $it", color = MaterialTheme.colorScheme.error) }
        }
      }
    } } }
  }
}
