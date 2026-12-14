package com.moontunnel.app
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.net.VpnService
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
  private var pending: Intent? = null
  private val vpnPerm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    if (it.resultCode == Activity.RESULT_OK) pending?.let { i -> startForegroundService(i) } }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    val prefs = getSharedPreferences("moon", MODE_PRIVATE)
    setContent { MoonTheme {
      var seen by remember { mutableStateOf(prefs.getBoolean("seen", false)) }
      if (!seen) Onboarding { prefs.edit().putBoolean("seen", true).apply(); seen = true }
      else MainApp(prefs)
    } }
  }

  @Composable
  private fun MainApp(prefs: SharedPreferences) {
    var tab by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(prefs.getInt("server", 0)) }
    var mobileOnly by remember { mutableStateOf(prefs.getBoolean("mobile", false)) }
    var rootMode by remember { mutableStateOf(prefs.getBoolean("root", false)) }
    var balance by remember { mutableLongStateOf(prefs.getLong("balance", 0L)) }
    var errors by remember { mutableStateOf(listOf<String>()) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(Unit) {
      while (true) {
        delay(1000)
        now = System.currentTimeMillis()
        if (!VpnState.connected.value) balance = prefs.getLong("balance", 0L)
      }
    }
    val connected = VpnState.connected.value
    val remaining = if (connected) maxOf(0L, VpnState.expiry.longValue - now) else balance

    fun toggle() {
      if (connected) {
        startService(Intent(this, TunnelService::class.java).setAction("STOP"))
      } else if (balance <= 0L) {
        errors = listOf("No time left. Tap +30 min and watch an ad.")
      } else {
        val cfg = servers[sel].copy(mobileDataOnly = mobileOnly, requireRoot = rootMode)
        errors = Guard.check(this, cfg)
        if (errors.isEmpty()) {
          val i = Intent(this, TunnelService::class.java)
            .putExtra("expiry", System.currentTimeMillis() + balance)
            .putExtra("name", cfg.name).putExtra("protocol", cfg.protocol)
            .putExtra("host", cfg.host).putExtra("port", cfg.port)
          pending = i
          val p = VpnService.prepare(this)
          if (p != null) vpnPerm.launch(p) else startForegroundService(i)
        }
      }
    }

    fun addTime() {
      // Stage 2: show rewarded ad, then credit time from server
      balance += 30 * 60_000L
      prefs.edit().putLong("balance", balance).apply()
    }

    Scaffold(containerColor = androidx.compose.ui.graphics.Color.Transparent, bottomBar = {
      NavigationBar(containerColor = C.card) {
        listOf("Home" to Icons.Filled.Home, "Servers" to Icons.Filled.Dns, "Settings" to Icons.Filled.Settings)
          .forEachIndexed { i, (label, icon) ->
            NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label) },
              colors = NavigationBarItemDefaults.colors(selectedIconColor = C.text, indicatorColor = C.accent,
                unselectedIconColor = C.sub, selectedTextColor = C.accent, unselectedTextColor = C.sub))
          }
      }
    }) { pad ->
      androidx.compose.foundation.layout.Box(Modifier.padding(pad)) {
        when (tab) {
          0 -> HomeScreen(connected, remaining, servers[sel], errors, { toggle() }, { addTime() }, { tab = 1 })
          1 -> ServersScreen(sel) { sel = it; prefs.edit().putInt("server", it).apply(); tab = 0 }
          else -> SettingsScreen(mobileOnly, rootMode,
            { mobileOnly = it; prefs.edit().putBoolean("mobile", it).apply() },
            { rootMode = it; prefs.edit().putBoolean("root", it).apply() })
        }
      }
    }
  }
}
