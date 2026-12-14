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
fun ExportDialog(onClose: () -> Unit, onSave: (String, String) -> Unit) {
  val ctx = LocalContext.current
  var name by remember { mutableStateOf("") }
  var protocol by remember { mutableStateOf("") }
  var host by remember { mutableStateOf("") }
  var port by remember { mutableStateOf("443") }
  var sni by remember { mutableStateOf("") }
  var payload by remember { mutableStateOf("") }
  var dns by remember { mutableStateOf("1.1.1.1") }
  var extra by remember { mutableStateOf("") }
  var pw by remember { mutableStateOf("") }
  var days by remember { mutableStateOf("0") }
  var mobile by remember { mutableStateOf(false) }
  var sniffers by remember { mutableStateOf(true) }
  var vpn by remember { mutableStateOf(false) }
  var hide by remember { mutableStateOf(true) }
  var root by remember { mutableIntStateOf(0) }
  var result by remember { mutableStateOf("") }
  var err by remember { mutableStateOf("") }

  fun generate() {
    err = ""
    if (name.isBlank() || protocol.isBlank() || host.isBlank()) { err = "Name, protocol and host are required."; return }
    if (extra.isNotBlank()) {
      try { JSONObject(extra) } catch (e: Exception) { err = "Protocol settings must be valid JSON."; return }
    }
    val d = days.toLongOrNull() ?: 0L
    val o = JSONObject().put("name", name.trim()).put("protocol", protocol.trim()).put("host", host.trim())
      .put("port", port.toIntOrNull() ?: 443).put("sni", sni.trim()).put("payload", payload)
      .put("dns", dns.ifBlank { "1.1.1.1" }).put("extra", extra.trim())
      .put("mobileOnly", mobile).put("rootPolicy", listOf("any", "require", "block")[root])
      .put("blockSniffers", sniffers).put("blockVpn", vpn).put("hideDetails", hide)
      .put("expires", if (d > 0) System.currentTimeMillis() + d * 86400000L else 0L)
    result = ConfigCrypto.encrypt(o, pw.trim().ifEmpty { null })
  }

  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = C.bg1) {
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Text("Export config", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
          IconButton(onClose) { Icon(Icons.Filled.Close, null) }
        }
        Spacer(Modifier.height(8.dp))
        Text("Server", fontWeight = FontWeight.SemiBold, color = C.sub)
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
        Spacer(Modifier.height(8.dp))
        Text("Locks", fontWeight = FontWeight.SemiBold, color = C.sub)
        Sw("Mobile data only", mobile) { mobile = it }
        Sw("Block packet-capture apps", sniffers) { sniffers = it }
        Sw("Block when another VPN is active", vpn) { vpn = it }
        Sw("Hide server details", hide) { hide = it }
        Text("Rooted devices", Modifier.padding(top = 8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState())) {
          listOf("Any device", "Root only", "No root").forEachIndexed { i, l ->
            FilterChip(root == i, { root = i }, { Text(l) }, modifier = Modifier.padding(end = 6.dp))
          }
        }
        Spacer(Modifier.height(8.dp))
        Fld("Expires in days (0 = never)", days, { days = it })
        Fld("Config password (optional)", pw, { pw = it })
        if (err.isNotEmpty()) Text(err, color = C.red, modifier = Modifier.padding(bottom = 8.dp))
        Button({ generate() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("Generate config") }
        if (result.isNotEmpty()) {
          Spacer(Modifier.height(16.dp))
          OutlinedTextField(result, {}, readOnly = true, maxLines = 5, label = { Text("Config") }, modifier = Modifier.fillMaxWidth())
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
            OutlinedButton({ onSave(result, name.trim().replace(Regex("\\W+"), "_")) }) { Text("Save file") }
          }
        }
        Spacer(Modifier.height(40.dp))
      }
    }
  }
}
