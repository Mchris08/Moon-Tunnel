package com.moontunnel.app
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject

@Composable
private fun Fld(label: String, v: String, on: (String) -> Unit, lines: Int = 1) {
  OutlinedTextField(v, on, label = { Text(label) }, singleLine = lines == 1, maxLines = lines,
    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
}

@Composable
private fun Sw(title: String, v: Boolean, on: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
    Text(title, Modifier.weight(1f))
    Switch(v, on, colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
  }
}

@Composable
fun ConfigEditor(initial: Config?, onSave: (JSONObject) -> Unit, onClose: () -> Unit) {
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var protocol by remember { mutableStateOf(initial?.protocol ?: "") }
  var host by remember { mutableStateOf(initial?.host ?: "") }
  var port by remember { mutableStateOf((initial?.port ?: 443).toString()) }
  var sni by remember { mutableStateOf(initial?.sni ?: "") }
  var payload by remember { mutableStateOf(initial?.payload ?: "") }
  var dns by remember { mutableStateOf(initial?.dns ?: "1.1.1.1") }
  var extra by remember { mutableStateOf(initial?.extra ?: "") }
  var err by remember { mutableStateOf("") }

  fun save() {
    if (name.isBlank() || protocol.isBlank() || host.isBlank()) { err = "Name, protocol and host are required."; return }
    if (extra.isNotBlank()) {
      try { JSONObject(extra) } catch (e: Exception) { err = "Protocol settings must be valid JSON."; return }
    }
    onSave(JSONObject().put("name", name.trim()).put("protocol", protocol.trim()).put("host", host.trim())
      .put("port", port.toIntOrNull() ?: 443).put("sni", sni.trim()).put("payload", payload)
      .put("dns", dns.ifBlank { "1.1.1.1" }).put("extra", extra.trim())
      .put("locked", false).put("mobileOnly", false).put("rootPolicy", "any")
      .put("blockSniffers", true).put("blockVpn", false).put("hideDetails", false).put("expires", 0L))
  }

  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = C.bg1) {
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text(if (initial == null) "New config" else "Edit config", fontSize = 24.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
          IconButton(onClose) { Icon(Icons.Filled.Close, null) }
        }
        Spacer(Modifier.height(8.dp))
        Fld("Config name", name, { name = it })
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
          listOf("VLESS", "VMess", "Trojan", "Shadowsocks", "Hysteria2", "TUIC", "WireGuard", "SSH", "ShadowTLS").forEach {
            FilterChip(protocol == it, { protocol = it }, { Text(it) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        Fld("Protocol", protocol, { protocol = it })
        Fld("Host", host, { host = it })
        Fld("Port", port, { port = it })
        Fld("SNI (optional)", sni, { sni = it })
        Fld("Payload (optional)", payload, { payload = it })
        Fld("DNS", dns, { dns = it })
        Fld("Protocol settings (JSON: uuid, password, tls...)", extra, { extra = it }, 5)
        if (err.isNotEmpty()) Text(err, color = C.red, modifier = Modifier.padding(bottom = 8.dp))
        Button({ save() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("Save") }
        Spacer(Modifier.height(40.dp))
      }
    }
  }
}

@Composable
fun ExportDialog(cfg: Config, onClose: () -> Unit, onSave: (String, String) -> Unit) {
  val ctx = LocalContext.current
  var fname by remember { mutableStateOf(cfg.name) }
  var lock by remember { mutableStateOf(true) }
  var mobile by remember { mutableStateOf(false) }
  var sniffers by remember { mutableStateOf(true) }
  var vpn by remember { mutableStateOf(false) }
  var hide by remember { mutableStateOf(true) }
  var root by remember { mutableIntStateOf(0) }
  var hwid by remember { mutableStateOf("") }
  var days by remember { mutableStateOf("0") }
  var pw by remember { mutableStateOf("") }
  var result by remember { mutableStateOf("") }

  fun generate() {
    val d = days.toLongOrNull() ?: 0L
    val locked = lock || mobile || vpn || root != 0 || hwid.isNotBlank() || d > 0 || hide
    val o = ConfigStore.toJson(cfg).put("name", fname.ifBlank { cfg.name })
      .put("locked", locked).put("mobileOnly", mobile).put("rootPolicy", listOf("any", "require", "block")[root])
      .put("blockSniffers", sniffers).put("blockVpn", vpn).put("hideDetails", hide)
      .put("hwid", hwid.trim()).put("expires", if (d > 0) System.currentTimeMillis() + d * 86400000L else 0L)
    result = ConfigCrypto.encrypt(o, pw.trim().ifEmpty { null })
  }

  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = C.bg1) {
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Export config", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
          IconButton(onClose) { Icon(Icons.Filled.Close, null) }
        }
        Text("Exports the settings you are using now: " + cfg.protocol + " / " + cfg.name, color = C.sub, fontSize = 13.sp)
        Spacer(Modifier.height(12.dp))
        Fld("File name", fname, { fname = it })
        Sw("Lock config (no editing or re-export)", lock) { lock = it }
        Sw("Hide server details", hide) { hide = it }
        Sw("Mobile data only", mobile) { mobile = it }
        Sw("Block packet-capture apps", sniffers) { sniffers = it }
        Sw("Block when another VPN is active", vpn) { vpn = it }
        Text("Rooted devices", Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
          listOf("Any device", "Root only", "No root").forEachIndexed { i, l ->
            FilterChip(root == i, { root = i }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        Spacer(Modifier.height(8.dp))
        Fld("Lock to device ID (optional)", hwid, { hwid = it })
        Fld("Expires in days (0 = never)", days, { days = it })
        Fld("Config password (optional)", pw, { pw = it })
        Text("Any restriction above also locks the config.", color = C.sub, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Button({ generate() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("Export") }
        if (result.isNotEmpty()) {
          Spacer(Modifier.height(16.dp))
          OutlinedTextField(result, {}, readOnly = true, maxLines = 4, label = { Text("Config") }, modifier = Modifier.fillMaxWidth())
          Row(Modifier.padding(top = 8.dp)) {
            OutlinedButton({
              ctx.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("config", result))
              Toast.makeText(ctx, "Copied", Toast.LENGTH_SHORT).show()
            }) { Text("Copy") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton({
              ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, result), "Share config"))
            }) { Text("Share") }
            Spacer(Modifier.width(8.dp))
            OutlinedButton({ onSave(result, fname.trim().replace(Regex("\\W+"), "_")) }) { Text("Save file") }
          }
        }
        Spacer(Modifier.height(40.dp))
      }
    }
  }
}
