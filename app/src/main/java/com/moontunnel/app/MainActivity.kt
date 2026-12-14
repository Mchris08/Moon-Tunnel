package com.moontunnel.app
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.Configuration
import android.net.Uri
import android.net.VpnService
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class MainActivity : ComponentActivity() {
  private var pending: Intent? = null
  private val vpnPerm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    if (it.resultCode == Activity.RESULT_OK) pending?.let { i -> startForegroundService(i) } }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    enableEdgeToEdge()
    val prefs = getSharedPreferences("moon", MODE_PRIVATE)
    ThemeState.mode = prefs.getInt("theme", 0)
    ThemeState.sysDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    prefs.getString("cfg", null)?.let { try { Remote.parse(it) } catch (e: Exception) {} }
    setContent { MoonTheme {
      var seen by remember { mutableStateOf(prefs.getBoolean("seen", false)) }
      if (!seen) Onboarding { prefs.edit().putBoolean("seen", true).apply(); seen = true }
      else if (BuildConfig.VERSION_CODE < Remote.minVersion.intValue) UpdateScreen()
      else MainApp(prefs)
    } }
  }

  @Composable
  private fun UpdateScreen() {
    Column(Modifier.fillMaxSize().padding(32.dp), Arrangement.Center, Alignment.CenterHorizontally) {
      Text("Update required", style = MaterialTheme.typography.headlineMedium)
      Spacer(Modifier.height(12.dp))
      Text("Please install the latest version of Moon Tunnel.", color = C.sub)
      Spacer(Modifier.height(20.dp))
      Button({ try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(Remote.updateUrl.value))) } catch (e: Exception) {} }) { Text("Update") }
    }
  }

  @Composable
  private fun MainApp(prefs: SharedPreferences) {
    val scope = rememberCoroutineScope()
    val did = remember { prefs.getString("did", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("did", it).apply() } }
    var tab by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(prefs.getInt("server", 0)) }
    var imported by remember { mutableStateOf(ConfigStore.load(prefs)) }
    var balance by remember { mutableLongStateOf(0L) }
    var errors by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var wasConnected by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showImport by remember { mutableStateOf(false) }
    var importText by remember { mutableStateOf("") }
    var importPw by remember { mutableStateOf("") }
    var importMsg by remember { mutableStateOf("") }
    val connected = VpnState.connected.value
    val all = Remote.servers.toList() + imported
    val server = all.getOrNull(sel) ?: all.firstOrNull() ?: Config("Loading...", "", "", 443)

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) importText = try { contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
    }

    fun body() = JSONObject().put("device_id", did)
    fun apply(j: JSONObject) {
      if (j.optInt("http") != 200) return
      balance = maxOf(0L, j.optLong("expires_at") - j.optLong("server_time")) + j.optLong("balance_ms")
    }
    fun msg(j: JSONObject): String = when (j.optInt("http")) {
      0 -> "Cannot reach the server. Check your internet."
      402 -> "No time left. Tap + Time and watch an ad."
      403 -> "This device is banned."
      429 -> if (j.optString("error") == "daily_limit") "Daily ad limit reached." else "Please wait a moment before the next ad."
      503 -> "Server maintenance. Try again later."
      else -> "Server error. Try again."
    }

    LaunchedEffect(Unit) {
      val txt = Api.getConfig()
      if (txt != null) { try { Remote.parse(txt); prefs.edit().putString("cfg", txt).apply() } catch (e: Exception) {} }
      val j = Api.post("/api/status", body())
      if (j.optInt("http") == 200) apply(j) else errors = listOf(msg(j))
    }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    LaunchedEffect(connected) {
      if (!connected && wasConnected) { val j = Api.post("/api/disconnect", body()); apply(j) }
      wasConnected = connected
    }
    val remaining = if (connected) maxOf(0L, VpnState.expiry.longValue - now) else balance

    fun toggle() {
      if (busy) return
      if (connected) {
        startService(Intent(this, TunnelService::class.java).setAction("STOP"))
        return
      }
      if (all.isEmpty()) { errors = listOf("Servers not loaded yet. Wait a moment."); return }
      val cfg = server
      scope.launch {
        busy = true
        errors = Guard.check(this@MainActivity, cfg)
        if (errors.isEmpty()) {
          val j = Api.post("/api/connect", body())
          if (j.optInt("http") == 200) {
            apply(j)
            val exp = System.currentTimeMillis() + (j.optLong("expires_at") - j.optLong("server_time"))
            val i = Intent(this@MainActivity, TunnelService::class.java)
              .putExtra("expiry", exp).putExtra("name", cfg.name).putExtra("protocol", cfg.protocol)
              .putExtra("host", cfg.host).putExtra("port", cfg.port)
              .putExtra("sni", cfg.sni).putExtra("payload", cfg.payload)
            pending = i
            val p = VpnService.prepare(this@MainActivity)
            if (p != null) vpnPerm.launch(p) else startForegroundService(i)
          } else errors = listOf(msg(j))
        }
        busy = false
      }
    }

    fun addTime() {
      if (busy) return
      AdManager.showRewarded(this) {
        scope.launch {
          val j = Api.post("/api/reward", body())
          if (j.optInt("http") == 200) {
            apply(j)
            errors = listOf()
            if (VpnState.connected.value) {
              val exp = System.currentTimeMillis() + (j.optLong("expires_at") - j.optLong("server_time"))
              startService(Intent(this@MainActivity, TunnelService::class.java).setAction("EXTEND").putExtra("expiry", exp))
            }
            Toast.makeText(this@MainActivity, "Time added", Toast.LENGTH_SHORT).show()
          } else errors = listOf(msg(j))
        }
      }
    }

    fun doImport() {
      val p = ConfigCrypto.parse(importText)
      if (p == null) { importMsg = "This is not a valid Moon Tunnel config."; return }
      if (p.needsPassword && importPw.isEmpty()) { importMsg = "This config needs a password."; return }
      val j = ConfigCrypto.decrypt(p, if (p.needsPassword) importPw else null)
      if (j == null) { importMsg = if (p.needsPassword) "Wrong password." else "The config is damaged."; return }
      val exp = j.optLong("expires", 0L)
      if (exp > 0 && System.currentTimeMillis() > exp) { importMsg = "This config has expired."; return }
      ConfigStore.add(prefs, j)
      imported = ConfigStore.load(prefs)
      showImport = false; importText = ""; importPw = ""; importMsg = ""
      Toast.makeText(this, "Config imported", Toast.LENGTH_SHORT).show()
    }

    if (showImport) ImportDialog(importText, { importText = it }, importPw, { importPw = it }, importMsg,
      { picker.launch(arrayOf("*/*")) }, { doImport() }, { showImport = false; importMsg = "" })

    var showExport by remember { mutableStateOf(false) }
    var saveText by remember { mutableStateOf("") }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
      if (uri != null) try { contentResolver.openOutputStream(uri)?.use { it.write(saveText.toByteArray()) } } catch (e: Exception) {}
    }
    if (showExport) ExportDialog({ showExport = false }) { text, nm -> saveText = text; saver.launch(nm + ".mtc") }

    Scaffold(containerColor = Color.Transparent, bottomBar = {
      NavigationBar(containerColor = C.card) {
        listOf("Home" to Icons.Filled.Home, "Servers" to Icons.Filled.Dns, "Settings" to Icons.Filled.Settings)
          .forEachIndexed { i, (label, icon) ->
            NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label) },
              colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = C.accent,
                unselectedIconColor = C.sub, selectedTextColor = C.accent, unselectedTextColor = C.sub))
          }
      }
    }) { pad ->
      Box(Modifier.padding(pad)) {
        when (tab) {
          0 -> HomeScreen(connected, busy, remaining, server, errors, { toggle() }, { addTime() }, { tab = 1 })
          1 -> ServersScreen(all, sel, { sel = it; prefs.edit().putInt("server", it).apply(); tab = 0 },
            { i ->
              ConfigStore.remove(prefs, i - Remote.servers.size)
              imported = ConfigStore.load(prefs)
              sel = 0
            }, { showImport = true }, { showExport = true })
          else -> SettingsScreen(ThemeState.mode) { ThemeState.mode = it; prefs.edit().putInt("theme", it).apply() }
        }
      }
    }
  }
}
