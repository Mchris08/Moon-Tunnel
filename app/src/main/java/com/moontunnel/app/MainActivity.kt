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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.util.UUID

class MainActivity : ComponentActivity() {
  private var pendingVpn: Intent? = null
  private val vpnPerm = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
    if (it.resultCode == Activity.RESULT_OK) pendingVpn?.let { i -> startForegroundService(i) } }

  override fun onCreate(b: Bundle?) {
    super.onCreate(b)
    enableEdgeToEdge()
    val prefs = getSharedPreferences("moon", MODE_PRIVATE)
    ThemeState.mode = prefs.getInt("theme", 0)
    ThemeState.sysDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    prefs.getString("cfg", null)?.let { try { Remote.parse(it) } catch (e: Exception) {} }
    setContent { MoonTheme {
      var seen by remember { mutableStateOf(prefs.getBoolean("consent_v1", false)) }
      UpdatePrompt(seen)
      if (!seen) Onboarding { prefs.edit().putBoolean("consent_v1", true).apply(); seen = true }
      else if (BuildConfig.VERSION_CODE < Remote.minVersion.intValue || Ver.lt(BuildConfig.VERSION_NAME, Remote.minName.value)) UpdateScreen()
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
    val did = remember {
      val aid = android.provider.Settings.Secure.getString(contentResolver, android.provider.Settings.Secure.ANDROID_ID)
      if (!aid.isNullOrBlank() && aid != "9774d56d682e549c") aid
      else prefs.getString("did", null) ?: UUID.randomUUID().toString().also { prefs.edit().putString("did", it).apply() }
    }
    var tab by remember { mutableIntStateOf(0) }
    var sel by remember { mutableIntStateOf(prefs.getInt("server", 0)) }
    var imported by remember { mutableStateOf(ConfigStore.load(prefs)) }
    var balance by remember { mutableLongStateOf(prefs.getLong("bal", 0L)) }
    var errors by remember { mutableStateOf(listOf<String>()) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var wasConnected by remember { mutableStateOf(false) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var showChooser by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<ConfigCrypto.Parsed?>(null) }
    var pw by remember { mutableStateOf("") }
    var pwMsg by remember { mutableStateOf("") }
    var editIdx by remember { mutableIntStateOf(-2) }
    var showExport by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    var saveText by remember { mutableStateOf("") }
    var needVerify by remember { mutableStateOf(false) }
    val connected = VpnState.connected.value
    val all = Remote.servers.toList() + imported
    val server = all.getOrNull(sel) ?: all.firstOrNull() ?: Config("Loading...", "", "", 443)

    fun body() = JSONObject().put("device_id", did).put("app_version", BuildConfig.VERSION_NAME).put("app_build", BuildConfig.VERSION_CODE)
    fun apply(j: JSONObject) {
      if (j.optInt("http") != 200) return
      balance = maxOf(0L, j.optLong("expires_at") - j.optLong("server_time"))
      prefs.edit().putLong("bal", balance).apply()
    }
    fun msg(j: JSONObject): String = when (j.optInt("http")) {
      0 -> "Cannot reach the server. Check your internet."
      402 -> "No time left. Tap + Time and watch an ad."
      403 -> "This device is banned."
      429 -> if (j.optString("error") == "daily_limit") "Daily ad limit reached." else "Please wait a moment before the next ad."
      409 -> "Connect first, then add time."
      503 -> "Server maintenance. Try again later."
      else -> "Server error. Try again."
    }

    LaunchedEffect(Unit) {
      val txt = Api.getConfig()
      if (txt != null) { try { Remote.parse(txt); prefs.edit().putString("cfg", txt).apply() } catch (e: Exception) {} }
      val j = Api.post("/api/status", body())
      if (j.optInt("http") == 200) apply(j) else if (j.optInt("http") != 0) errors = listOf(msg(j))
    }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    LaunchedEffect(connected) {
      if (!connected && wasConnected) { val j = Api.post("/api/disconnect", body()); apply(j) }
      if (connected && !wasConnected && prefs.getBoolean("opt_reset_usage", false)) Usage.clear(this@MainActivity)
      wasConnected = connected
    }
    LaunchedEffect(connected) {
      if (connected && needVerify) {
        var tries = 0
        while (VpnState.connected.value && needVerify) {
          val j = Api.post("/api/connect", body())
          val h = j.optInt("http")
          if (h == 200) {
            apply(j)
            needVerify = false
            val exp = System.currentTimeMillis() + (j.optLong("expires_at") - j.optLong("server_time"))
            startService(Intent(this@MainActivity, TunnelService::class.java).setAction("EXTEND").putExtra("expiry", exp))
            AppLog.add("time verified through the tunnel")
            AppLog.add("connected")
          } else if (h != 0) {
            needVerify = false
            errors = listOf(msg(j))
            AppLog.add("response failed (refused)")
            startService(Intent(this@MainActivity, TunnelService::class.java).setAction("STOP"))
          } else {
            tries++
            if (tries >= 30) {
              needVerify = false
              errors = listOf("Could not verify your time through the tunnel. Disconnected.")
              AppLog.add("response failed (no reply)")
              startService(Intent(this@MainActivity, TunnelService::class.java).setAction("STOP"))
            } else delay(2000)
          }
        }
      }
      if (!connected) needVerify = false
    }
    LaunchedEffect(connected) {
      while (connected && VpnState.connected.value) {
        delay(30000)
        if (!VpnState.connected.value) break
        val t0 = System.currentTimeMillis()
        val ok = try {
          kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            java.net.Socket().use { it.connect(java.net.InetSocketAddress("1.1.1.1", 443), 4000) }
          }; true
        } catch (e: Exception) { false }
        AppLog.add(if (ok) "ping: " + (System.currentTimeMillis() - t0) + " ms" else "ping failed")
      }
    }
    val remaining = if (connected) maxOf(0L, VpnState.expiry.longValue - now) else balance

    var fbTries by remember { mutableIntStateOf(0) }
    val fb = remember { booleanArrayOf(false, false) }
    val fast = remember { booleanArrayOf(false) }
    fun toggle() {
      if (connected || VpnState.connecting.value) {
        startService(Intent(this, TunnelService::class.java).setAction("STOP"))
        return
      }
      if (busy) { job?.cancel(); busy = false; AppLog.add("cancelled"); return }
      if (all.isEmpty()) { errors = listOf("Servers not loaded yet. Wait a moment."); return }
      if (prefs.getBoolean("opt_fastest", false) && !fast[0] && !fb[1] && all.size > 1 && FastPick.ok(all.getOrNull(sel))) {
        busy = true
        AppLog.add("fastest: probing " + all.size + " servers")
        FastPick.run(all.map { it.host }, all.map { it.port }, all.map { FastPick.ok(it) }) { idx ->
          if (idx >= 0 && idx != sel) {
            AppLog.add("fastest: using " + all[idx].name)
            sel = idx
            prefs.edit().putInt("server", idx).apply()
          }
          fast[0] = true
          busy = false
          toggle()
        }
        return
      }
      fast[0] = false
      if (!fb[1]) fbTries = 0
      fb[1] = false
      val cfg = server
      job = scope.launch {
        busy = true
        AppLog.add("checking device...")
        errors = Guard.check(this@MainActivity, cfg, did)
        if (errors.isNotEmpty()) AppLog.add("blocked: " + errors.joinToString("; "))
        if (errors.isEmpty()) {
          AppLog.header(this@MainActivity)
          AppLog.add("starting tunnel - time is verified through the tunnel")
          val isDt = try { org.json.JSONObject(cfg.extra).optJSONObject("mt")?.optString("from") == "dnstt" } catch (e: Exception) { false }
          needVerify = !isDt
          val exp = System.currentTimeMillis() + (if (isDt) 12 * 3600000L else 4 * 60000L)
          val i = Intent(this@MainActivity, TunnelService::class.java)
            .putExtra("expiry", exp).putExtra("name", cfg.name).putExtra("protocol", cfg.protocol)
            .putExtra("host", cfg.host).putExtra("port", cfg.port)
            .putExtra("sni", cfg.sni).putExtra("payload", cfg.payload)
            .putExtra("extra", cfg.extra).putExtra("dns", cfg.dns)
          pendingVpn = i
          val p = VpnService.prepare(this@MainActivity)
          if (p != null) vpnPerm.launch(p) else startForegroundService(i)
        }
        busy = false
      }
    }

    val fbErr = VpnState.error.value
    LaunchedEffect(fbErr) {
      if (fbErr.isNotBlank() && prefs.getBoolean("opt_fallback", false) && all.size > 1 && fbTries < prefs.getInt("opt_fallback_tries", 2)) {
        fbTries++
        val nxt = (sel + 1) % all.size
        AppLog.add("fallback: trying " + (all.getOrNull(nxt)?.name ?: "next config"))
        fb[0] = true
        sel = nxt
        prefs.edit().putInt("server", nxt).apply()
      }
    }
    LaunchedEffect(sel) {
      if (fb[0]) { fb[0] = false; fb[1] = true; delay(1500); toggle() }
    }
    LaunchedEffect(connected) { if (connected) fbTries = 0 }

    var rcCount by remember { mutableIntStateOf(0) }
    DisposableEffect(Unit) {
      val cm = this@MainActivity.getSystemService(android.net.ConnectivityManager::class.java)
      var last: android.net.Network? = null
      val t0 = System.currentTimeMillis()
      fun trigger() {
        if (System.currentTimeMillis() - t0 > 3000 && prefs.getBoolean("opt_autoreconnect", false) && VpnState.connected.value) {
          AppLog.add("network changed - reconnecting")
          startService(Intent(this@MainActivity, TunnelService::class.java).setAction("STOP"))
          rcCount++
        }
      }
      val cb = object : android.net.ConnectivityManager.NetworkCallback() {
        override fun onAvailable(n: android.net.Network) { val prev = last; last = n; if (prev != null && prev != n) trigger() }
        override fun onLost(n: android.net.Network) { if (n == last) { last = null; trigger() } }
      }
      val req = android.net.NetworkRequest.Builder()
        .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
        .addCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build()
      try { cm.registerNetworkCallback(req, cb) } catch (e: Exception) { AppLog.add("network watch failed: " + e.message) }
      onDispose { try { cm.unregisterNetworkCallback(cb) } catch (e: Exception) {} }
    }
    LaunchedEffect(rcCount) {
      if (rcCount > 0) { delay(2500); if (!VpnState.connected.value && !VpnState.connecting.value) { fb[1] = true; toggle() } }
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

    fun finishImport(p: ConfigCrypto.Parsed, password: String?) {
      val j = ConfigCrypto.decrypt(p, password)
      if (j == null) {
        if (password != null) pwMsg = "Wrong password."
        else Toast.makeText(this, "The config is damaged.", Toast.LENGTH_SHORT).show()
        return
      }
      val exp = j.optLong("expires", 0L)
      if (exp > 0 && System.currentTimeMillis() > exp) { pending = null; Toast.makeText(this, "This config has expired.", Toast.LENGTH_LONG).show(); return }
      val h = j.optString("hwid")
      if (h.isNotBlank() && !h.trim().equals(did.take(12), true)) { pending = null; Toast.makeText(this, "This config is locked to another device.", Toast.LENGTH_LONG).show(); return }
      ConfigStore.add(prefs, j)
      imported = ConfigStore.load(prefs)
      pending = null; pw = ""; pwMsg = ""
      Toast.makeText(this, "Config imported", Toast.LENGTH_SHORT).show(); ConfigNotice.set(this, j.optString("message"))
    }

    fun startImport(text: String) {
      val p = ConfigCrypto.parse(text)
      if (p == null) { Toast.makeText(this, "No valid Moon Tunnel config found.", Toast.LENGTH_LONG).show(); return }
      if (p.needsPassword) { pending = p; pw = ""; pwMsg = "" } else finishImport(p, null)
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
      if (uri != null) {
        val t = try { contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: "" } catch (e: Exception) { "" }
        startImport(t)
      }
    }
    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
      if (uri != null) try { contentResolver.openOutputStream(uri)?.use { it.write(saveText.toByteArray()) } } catch (e: Exception) {}
    }

    if (showChooser) ImportChooser({
      showChooser = false
      val cm = getSystemService(android.content.ClipboardManager::class.java)
      val t = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() ?: ""
      startImport(t)
    }, { showChooser = false; picker.launch(arrayOf("*/*")) }, { showChooser = false })
    if (pending != null) PasswordDialog(pw, { pw = it }, pwMsg, { pending?.let { p -> if (pw.isEmpty()) pwMsg = "Enter the password." else finishImport(p, pw) } }, { pending = null })
    if (editIdx != -2) ConfigEditor(if (editIdx >= 0) imported.getOrNull(editIdx) else null, { j ->
      if (editIdx >= 0) ConfigStore.replace(prefs, editIdx, j) else ConfigStore.add(prefs, j)
      imported = ConfigStore.load(prefs); editIdx = -2
    }, { editIdx = -2 })
    if (notice.isNotBlank()) androidx.compose.material3.AlertDialog(
      onDismissRequest = { notice = "" },
      confirmButton = { androidx.compose.material3.TextButton({ notice = "" }) { Text("OK") } },
      title = { Text("Message from config owner") },
      text = { Text(notice) })
    if (showExport) ExportDialog(server, { showExport = false }) { text, nm ->
        val p = FileSave.saveMtc(this@MainActivity, nm + ".mtc", text)
        if (p != null) android.widget.Toast.makeText(this@MainActivity, "Saved to " + p, android.widget.Toast.LENGTH_LONG).show()
        else { saveText = text; saver.launch(nm + ".mtc") }
      }

    Scaffold(containerColor = Color.Transparent, bottomBar = {
      NavigationBar(containerColor = C.card) {
        listOf("Home" to Icons.Filled.Home, "Configs" to Icons.Filled.Dns, "Community" to Icons.Filled.Groups, "Logs" to Icons.Filled.Description, "Settings" to Icons.Filled.Settings)
          .forEachIndexed { i, (label, icon) ->
            NavigationBarItem(tab == i, { tab = i }, { Icon(icon, null) }, label = { Text(label) },
              colors = NavigationBarItemDefaults.colors(selectedIconColor = Color.White, indicatorColor = C.accent,
                unselectedIconColor = C.sub, selectedTextColor = C.accent, unselectedTextColor = C.sub))
          }
      }
    }) { pad ->
      Box(Modifier.padding(pad)) {
        when (tab) {
          0 -> HomeScreen(connected, busy || VpnState.connecting.value, remaining, server, errors, { toggle() }, { addTime() }, { tab = 1 })
          1 -> ServersScreen(all, sel, { sel = it; prefs.edit().putInt("server", it).apply(); tab = 0 },
            { i -> editIdx = i - Remote.servers.size },
            { i ->
              ConfigStore.remove(prefs, i - Remote.servers.size)
              imported = ConfigStore.load(prefs)
              sel = 0
            }, { showChooser = true }, { editIdx = -1 },
            {
              if (!server.imported) Toast.makeText(this@MainActivity, "Server list configs cannot be exported.", Toast.LENGTH_SHORT).show()
              else if (server.locked) Toast.makeText(this@MainActivity, "This config is locked and cannot be exported.", Toast.LENGTH_SHORT).show()
              else showExport = true
            })
          2 -> CommunityScreen()
          3 -> LogScreen()
          else -> SettingsHub(prefs, ThemeState.mode, { ThemeState.mode = it; prefs.edit().putInt("theme", it).apply() }, did.take(12).uppercase())
        }
      }
    }
  }
}
