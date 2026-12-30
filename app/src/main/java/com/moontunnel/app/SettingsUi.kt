package com.moontunnel.app

import androidx.compose.material.icons.filled.Info
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object Opts {
  var debug = false
  @Volatile var mtu = 0
  @Volatile var bypassLan = false
  @Volatile var dns = ""
  @Volatile var dnsType = "https"
  @Volatile var blockQuic = false
  @Volatile var fragment = false
  @Volatile var recFrag = false
  @Volatile var fp = ""
  @Volatile var sniOv = ""
  @Volatile var udpgw = 0
  @Volatile var gwActive = false
  @Volatile var gwIn = 0
  @Volatile var gwOut = 0
  fun load(p: SharedPreferences) {
    udpgw = if (p.getBoolean("opt_udpgw", false)) p.getInt("opt_udpgw_port", 7300) else 0
    mtu = p.getInt("opt_mtu", 0)
    bypassLan = p.getBoolean("opt_lan", false)
    debug = p.getBoolean("opt_debug", false)
    dns = p.getString("opt_dns", "") ?: ""
    dnsType = p.getString("opt_dns_type", "https") ?: "https"
    blockQuic = p.getBoolean("opt_block_quic", false)
    fragment = p.getBoolean("opt_tls_frag", false)
    recFrag = p.getBoolean("opt_rec_frag", false)
    fp = p.getString("opt_fp", "") ?: ""
    sniOv = p.getString("opt_sni_ov", "") ?: ""
  }
}

fun copyText(ctx: Context, label: String, text: String) {
  ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(label, text))
  Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
}

@Composable
fun ToolFrame(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = C.bg1) {
      Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
          IconButton(onClose) { Icon(Icons.Filled.Close, null) }
        }
        Spacer(Modifier.height(8.dp))
        content()
      }
    }
  }
}

@Composable
private fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, sub: String, onClick: () -> Unit) {
  Row(Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
    Icon(icon, null, tint = C.accent)
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
      Text(title, fontWeight = FontWeight.SemiBold)
      Text(sub, color = C.sub, fontSize = 12.sp)
    }
    Icon(Icons.Filled.ChevronRight, null, tint = C.sub)
  }
}

@Composable
fun SettingsHub(prefs: SharedPreferences, themeMode: Int, onTheme: (Int) -> Unit, deviceId: String) {
  val ctx = LocalContext.current
  var dialog by remember { mutableIntStateOf(0) }
  var dns by remember { mutableStateOf(prefs.getString("opt_dns", "") ?: "") }
  var mtu by remember { mutableIntStateOf(prefs.getInt("opt_mtu", 0)) }
  var lan by remember { mutableStateOf(prefs.getBoolean("opt_lan", false)) }
  var splitMode by remember { mutableIntStateOf(prefs.getInt("split_mode", 0)) }
  var gw by remember { mutableStateOf(prefs.getBoolean("opt_udpgw", false)) }
  var dbg by remember { mutableStateOf(prefs.getBoolean("opt_debug", false)) }
  var gwPort by remember { mutableStateOf(prefs.getInt("opt_udpgw_port", 7300).toString()) }

  if (dialog == 1) SplitDialog(prefs) { dialog = 0; splitMode = prefs.getInt("split_mode", 0) }
  if (dialog == 2) IpHunterDialog { dialog = 0 }
  if (dialog == 3) SubdomainDialog { dialog = 0 }
  if (dialog == 4) DoctorDialog { dialog = 0 }

  val splitText = when (splitMode) { 1 -> "Selected apps bypass the VPN"; 2 -> "Only selected apps use the VPN"; else -> "Off - all apps use the VPN" }

  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)) {
    item { Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    item {
      Card2 {
        Text("Theme", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row {
          listOf("System", "Light", "Dark").forEachIndexed { i, label ->
            FilterChip(themeMode == i, { onTheme(i) }, { Text(label) }, modifier = Modifier.padding(end = 8.dp))
          }
        }
      }
    }
    item {
      Card2 {
        Text("Your device ID", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(deviceId, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.accent, modifier = Modifier.weight(1f))
          FilledTonalButton({ copyText(ctx, "device id", deviceId) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Filled.ContentCopy, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Copy")
          }
        }
        Text("This ID comes from your device and stays the same after reinstalling. Give it to a config maker to lock a config to this phone.", color = C.sub, fontSize = 13.sp)
      }
    }
    item { BatteryCard() }
    item { StorageCard() }
    item {
      Card2 {
        Text("VPN settings", fontWeight = FontWeight.SemiBold)
        Text("Applied the next time you connect.", color = C.sub, fontSize = 12.sp)
        Spacer(Modifier.height(10.dp))
        MenuRow(Icons.Filled.CallSplit, "Split tunneling", splitText) { dialog = 1 }
        MenuRow(Icons.Filled.Lock, "Kill switch (Always-on VPN)", "Open Android VPN settings, tap the gear next to Moon Tunnel, then turn on Always-on VPN and Block connections without VPN") {
          try { ctx.startActivity(Intent(android.provider.Settings.ACTION_VPN_SETTINGS)) } catch (e: Exception) {}
        }
        Text("DNS server", Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
          listOf("Config default" to "", "Cloudflare" to "1.1.1.1", "Google" to "8.8.8.8", "Quad9" to "9.9.9.9").forEach { (l, v) ->
            FilterChip(dns == v, { dns = v; prefs.edit().putString("opt_dns", v).apply() }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        OutlinedTextField(dns, { dns = it.trim(); prefs.edit().putString("opt_dns", dns).apply() },
          label = { Text("Custom DNS (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
        Text("MTU", Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
          listOf("Auto" to 0, "1280" to 1280, "1400" to 1400, "1500" to 1500).forEach { (l, v) ->
            FilterChip(mtu == v, { mtu = v; prefs.edit().putInt("opt_mtu", v).apply() }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("Bypass local network")
            Text("Keep traffic to private IPs (router, printers) outside the tunnel.", color = C.sub, fontSize = 12.sp)
          }
          Switch(lan, { lan = it; prefs.edit().putBoolean("opt_lan", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("Debug logging")
            Text("Record detailed connection logs in the Logs tab for troubleshooting. Reconnect after changing.", color = C.sub, fontSize = 12.sp)
          }
          Switch(dbg, { dbg = it; prefs.edit().putBoolean("opt_debug", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text("UDP over SSH (UDPGW)")
            Text("For calls and games on SSH configs. Your SSH server must run badvpn-udpgw on the port below.", color = C.sub, fontSize = 12.sp)
          }
          Switch(gw, { gw = it; prefs.edit().putBoolean("opt_udpgw", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        if (gw) OutlinedTextField(gwPort, { v ->
          gwPort = v.filter { ch -> ch.isDigit() }.take(5)
          prefs.edit().putInt("opt_udpgw_port", gwPort.toIntOrNull() ?: 7300).apply()
        }, label = { Text("UDPGW port") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 6.dp))
      }
    }
    item {
      var dnsType by remember { mutableStateOf(prefs.getString("opt_dns_type", "https") ?: "https") }
      var quic by remember { mutableStateOf(prefs.getBoolean("opt_block_quic", false)) }
      var frag by remember { mutableStateOf(prefs.getBoolean("opt_tls_frag", false)) }
      Card2 {
        Text("Privacy & anti-block", fontWeight = FontWeight.SemiBold)
        Text("Applied the next time you connect.", color = C.sub, fontSize = 12.sp)
        Text("DNS type", Modifier.padding(top = 8.dp))
        Row {
          listOf("DoH (HTTPS)" to "https", "DoT (TLS)" to "tls").forEach { (l, v) ->
            FilterChip(dnsType == v, { dnsType = v; prefs.edit().putString("opt_dns_type", v).apply() }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Block QUIC")
            Text("Rejects UDP port 443 so apps fall back to TCP. Helps when QUIC is blocked or slow.", color = C.sub, fontSize = 12.sp)
          }
          Switch(quic, { quic = it; prefs.edit().putBoolean("opt_block_quic", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        AdvWarning()
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("TLS fragment")
            Text("Splits the TLS handshake to get past DPI. Only affects TLS configs.", color = C.sub, fontSize = 12.sp)
          }
          Switch(frag, { frag = it; prefs.edit().putBoolean("opt_tls_frag", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        var recOn by remember { mutableStateOf(prefs.getBoolean("opt_rec_frag", false)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("TLS record fragment")
            Text("Splits the handshake into two TLS records so the domain name is cut in half. Try this if TLS fragment alone fails.", color = C.sub, fontSize = 12.sp)
          }
          Switch(recOn, { recOn = it; prefs.edit().putBoolean("opt_rec_frag", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        val fps = listOf("", "chrome", "firefox", "safari", "ios", "android", "edge", "random")
        var fpV by remember { mutableStateOf(prefs.getString("opt_fp", "") ?: "") }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Browser fingerprint (uTLS)")
            Text("Makes the handshake look like a real browser. Tap to cycle. Only changes configs that already use uTLS.", color = C.sub, fontSize = 12.sp)
          }
          OutlinedButton({ val n = fps[(fps.indexOf(fpV) + 1) % fps.size]; fpV = n; prefs.edit().putString("opt_fp", n).apply() }) {
            Text(if (fpV.isEmpty()) "Per config" else fpV)
          }
        }
        var sniV by remember { mutableStateOf(prefs.getString("opt_sni_ov", "") ?: "") }
        OutlinedTextField(sniV, { sniV = it.trim(); prefs.edit().putString("opt_sni_ov", it.trim()).apply() },
          singleLine = true, label = { Text("SNI override (advanced, empty = off)") },
          modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
      }
    }
    item {
      var fbOn by remember { mutableStateOf(prefs.getBoolean("opt_fallback", false)) }
      var fbN by remember { mutableIntStateOf(prefs.getInt("opt_fallback_tries", 2)) }
      Card2 {
        Text("Smart connection", fontWeight = FontWeight.SemiBold)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Fallback to next config")
            Text("If a connection fails, try the next config in your list. Off by default.", color = C.sub, fontSize = 12.sp)
          }
          Switch(fbOn, { fbOn = it; prefs.edit().putBoolean("opt_fallback", it).apply() }, colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        var fsOn by remember { mutableStateOf(prefs.getBoolean("opt_fastest", false)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Fastest server first")
            Text("Before connecting, tests every TCP-based server and picks the quickest. Skips UDP types such as WireGuard, Hysteria and OpenVPN.", color = C.sub, fontSize = 12.sp)
          }
          Switch(fsOn, { fsOn = it; prefs.edit().putBoolean("opt_fastest", it).apply() },
            colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        var arOn by remember { mutableStateOf(prefs.getBoolean("opt_autoreconnect", false)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Reconnect on network change")
            Text("Reconnects when you switch between Wi-Fi and mobile data or between networks. Off by default.", color = C.sub, fontSize = 12.sp)
          }
          Switch(arOn, { arOn = it; prefs.edit().putBoolean("opt_autoreconnect", it).apply() }, colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        var ruOn by remember { mutableStateOf(prefs.getBoolean("opt_reset_usage", false)) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
          Column(Modifier.weight(1f)) {
            Text("Reset data usage on connect")
            Text("Starts the data counter from zero every time you connect. Off by default, so usage keeps adding up.", color = C.sub, fontSize = 12.sp)
          }
          Switch(ruOn, { ruOn = it; prefs.edit().putBoolean("opt_reset_usage", it).apply() }, colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
        }
        if (fbOn) Row {
          listOf(1, 2, 3).forEach { v ->
            FilterChip(fbN == v, { fbN = v; prefs.edit().putInt("opt_fallback_tries", v).apply() }, { Text(v.toString() + " retry") }, modifier = Modifier.padding(end = 6.dp))
          }
        }
      }
    }
    item {
      Card2 {
        Text("Tools", fontWeight = FontWeight.SemiBold)
        MenuRow(Icons.Filled.Search, "IP Hunter", "Scan an IP, range or hostname for hosts that answer") { dialog = 2 }
        MenuRow(Icons.Filled.Language, "Subdomain Finder", "List known subdomains of a domain") { dialog = 3 }
        MenuRow(Icons.Filled.Info, "Connection Doctor", "Test DNS, TCP, UDP and login pages, explained simply") { dialog = 4 }
      }
    }
    item {
      Card2 {
        Text("Config locks", fontWeight = FontWeight.SemiBold)
        Text("Mobile data only, root rules, anti-sniffing, expiry, device lock and passwords are set when a config is exported. They cannot be changed here.", color = C.sub, fontSize = 13.sp)
      }
    }
    item {
      var helpOpen by remember { mutableStateOf(false) }
      Card2 { MenuRow(Icons.Filled.Info, "Help & guides", "Step-by-step setup for every connection mode") { helpOpen = true } }
      if (helpOpen) HelpDialog { helpOpen = false }
    }
    item { Text("Moon Tunnel v1.3", color = C.sub, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
    item { MoonwalkerFooter() }
  }
}

private class AppRow(val pkg: String, val label: String)

private fun Drawable.toBmp(sz: Int): Bitmap {
  val b = Bitmap.createBitmap(sz, sz, Bitmap.Config.ARGB_8888)
  val c = Canvas(b)
  setBounds(0, 0, sz, sz)
  draw(c)
  return b
}

@Composable
fun SplitDialog(prefs: SharedPreferences, onClose: () -> Unit) {
  val ctx = LocalContext.current
  var mode by remember { mutableIntStateOf(prefs.getInt("split_mode", 0)) }
  var sel by remember { mutableStateOf((prefs.getStringSet("split_apps", null) ?: emptySet<String>()).toSet()) }
  var q by remember { mutableStateOf("") }
  var apps by remember { mutableStateOf<List<AppRow>>(emptyList()) }
  LaunchedEffect(Unit) {
    apps = withContext(Dispatchers.Default) {
      val pm = ctx.packageManager
      val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
      pm.queryIntentActivities(i, 0)
        .map { AppRow(it.activityInfo.packageName, it.loadLabel(pm).toString()) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
    }
  }
  fun save() { prefs.edit().putInt("split_mode", mode).putStringSet("split_apps", HashSet(sel)).apply() }
  val shown = apps.filter { q.isBlank() || it.label.contains(q, true) || it.pkg.contains(q, true) }

  ToolFrame("Split tunneling", { save(); onClose() }) {
    Row(Modifier.horizontalScroll(rememberScrollState())) {
      listOf("Off", "Bypass selected", "Only selected").forEachIndexed { i, l ->
        FilterChip(mode == i, { mode = i; save() }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
      }
    }
    Text(when (mode) {
      1 -> "Selected apps use the normal internet. Everything else goes through the tunnel."
      2 -> "Only selected apps go through the tunnel. Everything else uses the normal internet."
      else -> "All apps use the tunnel."
    }, color = C.sub, fontSize = 12.sp, modifier = Modifier.padding(vertical = 6.dp))
    Text(sel.size.toString() + " selected. Changes apply the next time you connect.", color = C.sub, fontSize = 12.sp)
    OutlinedTextField(q, { q = it }, label = { Text("Search apps") }, singleLine = true,
      modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
    LazyColumn(Modifier.weight(1f)) {
      items(shown, key = { it.pkg }) { a ->
        val bmp = remember(a.pkg) { try { ctx.packageManager.getApplicationIcon(a.pkg).toBmp(72).asImageBitmap() } catch (e: Exception) { null } }
        Row(Modifier.fillMaxWidth().clickable {
          sel = if (a.pkg in sel) sel - a.pkg else sel + a.pkg
          save()
        }.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          if (bmp != null) Image(bitmap = bmp, contentDescription = null, modifier = Modifier.size(36.dp))
          else Spacer(Modifier.size(36.dp))
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(a.label, maxLines = 1)
            Text(a.pkg, color = C.sub, fontSize = 11.sp, maxLines = 1)
          }
          Checkbox(a.pkg in sel, { c -> sel = if (c) sel + a.pkg else sel - a.pkg; save() })
        }
      }
    }
  }
}
