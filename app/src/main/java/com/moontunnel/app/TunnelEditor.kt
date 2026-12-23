package com.moontunnel.app

import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext


import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONObject

private val tunnelNames = listOf("Secure Shell (SSH)", "V2Ray/Xray", "Hysteria", "Shadowsocks", "WireGuard / AmneziaWG", "OpenVPN", "IKEv2 (MSCHAPv2)")
private val fromNames = listOf("None (Direct)", "DNS (DNSTT)", "HTTP Proxy", "HTTP (Obfs)", "TLS/SSL Proxy", "TLS/SSL (Obfs)", "TLS/SSL (stunnel)", "XHTTP")
private val fromKeys = listOf("none", "dnstt", "http_proxy", "http_obfs", "tls_proxy", "tls_obfs", "stunnel", "xhttp")
private val ssMethods = listOf("2022-blake3-aes-128-gcm", "aes-256-gcm", "chacha20-ietf-poly1305")

private fun summary(t: Int, f: Int): String = when (t) {
  0 -> when (f) {
    0 -> "SSH [TCP]"; 1 -> "DNS (DNSTT) \u2192 SSH [UDP]"; 2 -> "HTTP Proxy \u2192 SSH [TCP]"
    3 -> "HTTP (Obfs) \u2192 SSH [TCP]"; 4 -> "TLS/SSL Proxy \u2192 SSH [TCP (TLS)]"
    5 -> "TLS/SSL (Obfs) \u2192 SSH [TCP (TLS)]"; else -> "SSL/TLS \u2192 SSH [TCP (TLS)]"
  }
  1 -> "V2Ray/Xray [TCP/TLS]"
  2 -> "Hysteria [UDP]"
  else -> "Shadowsocks [TCP/UDP]"
}

@Composable
private fun Grid2(items: List<String>, sel: Int, onSel: (Int) -> Unit) {
  items.chunked(2).forEachIndexed { r, pair ->
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
      pair.forEachIndexed { c, label ->
        val i = r * 2 + c
        Row(Modifier.weight(1f).clickable { onSel(i) }, verticalAlignment = Alignment.CenterVertically) {
          RadioButton(sel == i, { onSel(i) })
          Text(label, fontSize = 14.sp)
        }
      }
      if (pair.size == 1) Spacer(Modifier.weight(1f))
    }
  }
}

@Composable
fun ConfigEditor(initial: Config?, onSave: (JSONObject) -> Unit, onClose: () -> Unit) {
  val ex0 = remember { try { JSONObject(initial?.extra ?: "") } catch (e: Exception) { JSONObject() } }
  val mt0 = remember { ex0.optJSONObject("mt") ?: JSONObject() }
  val p0 = initial?.protocol ?: "SSH"
  var tunnel by remember { mutableIntStateOf(when (p0.lowercase()) { "wireguard" -> 4; "openvpn" -> 5; "ikev2" -> 6;
    "vless", "vmess", "trojan" -> 1; "hysteria", "hysteria2" -> 2; "shadowsocks" -> 3; else -> 0 }) }
  var from by remember { mutableIntStateOf(fromKeys.indexOf(mt0.optString("from", "none")).coerceAtLeast(0)) }
  var customPayload by remember { mutableStateOf(!initial?.payload.isNullOrBlank()) }
  var name by remember { mutableStateOf(initial?.name ?: "") }
  var host by remember { mutableStateOf(initial?.host ?: "") }
  var port by remember { mutableStateOf((initial?.port ?: 22).toString()) }
  var sni by remember { mutableStateOf(initial?.sni ?: "") }
  var payload by remember { mutableStateOf(initial?.payload ?: "") }
  var user by remember { mutableStateOf(ex0.optString("user")) }
  var pass by remember { mutableStateOf(ex0.optString("password")) }
  var proxyHost by remember { mutableStateOf(mt0.optString("proxyHost")) }
  var proxyPort by remember { mutableStateOf(mt0.optInt("proxyPort", 8080).toString()) }
  var cfgText by remember { mutableStateOf(ex0.optString("raw")) }
  var scanned by remember { mutableStateOf<String?>(null) }
  val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { r -> r.contents?.let { scanned = it } }
  val qrCtx = LocalContext.current
  val qrPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri -> if (uri != null) scanned = QrImage.decode(qrCtx, uri) ?: "" }
  var showGen by remember { mutableStateOf(false) }
  var xHost by remember { mutableStateOf(mt0.optString("xHost")) }
  var xPath by remember { mutableStateOf(mt0.optString("xPath")) }
  var xMode by remember { mutableStateOf(mt0.optString("xMode", "auto")) }
  var xUuid by remember { mutableStateOf(mt0.optString("xUuid")) }
  var xPort by remember { mutableStateOf(mt0.optString("xPort", "443")) }
  var xSni by remember { mutableStateOf(mt0.optString("xSni")) }
  var xHdr by remember { mutableStateOf(mt0.optString("xHdr")) }
  var ns by remember { mutableStateOf(mt0.optString("nameserver")) }
  var dnsDomain by remember { mutableStateOf(mt0.optString("dnsDomain")) }
  var pubkey by remember { mutableStateOf(mt0.optString("pubkey")) }
  var v2proto by remember { mutableStateOf(if (tunnel == 1) p0 else "VLESS") }
  var v2json by remember { mutableStateOf(if (tunnel == 1) initial?.extra ?: "" else "") }
  var hy by remember { mutableStateOf(if (tunnel == 2) p0 else "Hysteria2") }
  var obfs by remember { mutableStateOf(ex0.optJSONObject("obfs")?.optString("password") ?: "") }
  var ssMethod by remember { mutableStateOf(ex0.optString("method", ssMethods[0])) }
  var err by remember { mutableStateOf("") }

  fun save() {
    if (name.isBlank() || (host.isBlank() && tunnel < 4)) { err = "Name and host are required."; return }
    val ex = JSONObject()
    when (tunnel) {
      0 -> {
        if (user.isBlank()) { err = "SSH username is required."; return }
        ex.put("user", user.trim()).put("password", pass)
        ex.put("mt", JSONObject().put("from", fromKeys[from]).put("customPayload", customPayload)
          .put("proxyHost", proxyHost.trim()).put("proxyPort", proxyPort.toIntOrNull() ?: 8080)
          .put("nameserver", ns.trim()).put("dnsDomain", dnsDomain.trim()).put("pubkey", pubkey.trim()).put("xHost", xHost.trim()).put("xPath", xPath.trim()).put("xMode", xMode.trim()).put("xUuid", xUuid.trim()).put("xPort", xPort.trim()).put("xSni", xSni.trim()).put("xHdr", xHdr.trim()))
      }
      1 -> if (v2json.isNotBlank()) {
        try { val o = JSONObject(v2json); o.keys().forEach { ex.put(it, o.get(it)) } }
        catch (e: Exception) { err = "Protocol settings must be valid JSON."; return }
      }
      2 -> {
        ex.put("password", pass)
        if (obfs.isNotBlank()) ex.put("obfs", JSONObject().put("type", "salamander").put("password", obfs))
        ex.put("tls", JSONObject().put("enabled", true))
      }
      6 -> {
        if (host.isBlank() || user.isBlank()) { err = "Server address and username are required."; return }
        ex.put("user", user.trim()).put("password", pass).put("serverId", sni.trim())
      }
      4, 5 -> {
        try {
          val o = if (tunnel == 4) ConfImport.wireguard(cfgText) else ConfImport.openvpn(cfgText, user.trim(), pass)
          val hp = ConfImport.hostPort(o)
          host = hp.first; port = hp.second.toString()
          o.keys().forEach { ex.put(it, o.get(it)) }
          ex.put("raw", cfgText)
        } catch (e: Exception) { err = e.message ?: "Invalid configuration."; return }
      }
      else -> ex.put("method", ssMethod).put("password", pass)
    }
    val proto = when (tunnel) { 0 -> "SSH"; 1 -> v2proto; 2 -> hy; 4 -> "WireGuard"; 5 -> "OpenVPN"; 6 -> "IKEv2"; else -> "Shadowsocks" }
    val usePayload = tunnel == 0 && (customPayload || from == 3)
    onSave(JSONObject().put("name", name.trim()).put("protocol", proto).put("host", host.trim())
      .put("port", port.toIntOrNull() ?: 22).put("sni", sni.trim()).put("payload", if (usePayload) payload else "")
      .put("dns", initial?.dns ?: "1.1.1.1").put("extra", ex.toString())
      .put("locked", false).put("mobileOnly", false).put("rootPolicy", "any")
      .put("blockSniffers", true).put("blockVpn", false).put("hideDetails", false).put("expires", 0L))
  }

  LaunchedEffect(scanned) {
    val t = scanned
    if (t != null) {
      scanned = null
      val link = if (t.isBlank()) null else LinkImport.parse(t)
      if (t.isBlank()) err = "No QR code found in that image."
      else if (link != null) {
        tunnel = link.tunnel; name = link.name.ifBlank { name }; host = link.host; port = link.port.toString(); sni = link.sni
        when (link.tunnel) {
          1 -> { v2proto = link.proto; v2json = link.json }
          2 -> { hy = "Hysteria2"; pass = link.password; obfs = link.obfs }
          3 -> { ssMethod = link.method; pass = link.password }
        }
        err = ""
      } else if (t.contains("[Interface]")) { tunnel = 4; cfgText = t; err = "" }
      else if (tunnel == 4) cfgText = t
      else err = "QR code not recognised."
    }
  }
  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxSize(), color = C.bg1) {
      Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          IconButton(onClose) { Icon(Icons.Filled.ArrowBack, null) }
          Text("Tunnel Type", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Spacer(Modifier.height(8.dp))
        Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
          Text("Selected Tunnel Type", color = C.sub, fontSize = 13.sp)
          Text(summary(tunnel, from), color = C.accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        Text("Tunnel Type", fontWeight = FontWeight.SemiBold)
        Grid2(tunnelNames, tunnel) { tunnel = it }
        if (tunnel == 0) {
          Spacer(Modifier.height(12.dp))
          Text("Connect From", fontWeight = FontWeight.SemiBold)
          Grid2(fromNames, from) { from = it }
          Spacer(Modifier.height(8.dp))
          Text("Options", fontWeight = FontWeight.SemiBold)
          Row(Modifier.clickable { customPayload = !customPayload }, verticalAlignment = Alignment.CenterVertically) {
            Checkbox(customPayload || from == 3, { customPayload = it }); Text("Custom Payload")
          }
        }
        Spacer(Modifier.height(12.dp))
        Fld("Config name", name, { name = it })
        Fld("Host / server", host, { host = it })
        Fld("Port", port, { port = it })
        if (tunnel != 0 && tunnel != 5) Row(Modifier.fillMaxWidth()) {
          Button({ scanLauncher.launch(ScanOptions().setDesiredBarcodeFormats(ScanOptions.QR_CODE).setPrompt("Scan the QR code").setBeepEnabled(false).setOrientationLocked(false)) }, Modifier.weight(1f).padding(end = 6.dp)) { Text("Scan QR") }
          Button({ qrPicker.launch("image/*") }, Modifier.weight(1f)) { Text("QR from gallery") }
        }
        when (tunnel) {
          0 -> {
            Fld("SSH username", user, { user = it })
            Fld("SSH password", pass, { pass = it })
            if (from == 2 || from == 4) { Fld("Proxy host", proxyHost, { proxyHost = it }); Fld("Proxy port", proxyPort, { proxyPort = it }) }
            if (from == 4 || from == 5 || from == 6) Fld("SNI", sni, { sni = it })
            if (from == 1) { Fld("DNS name server (IP)", ns, { ns = it }); Fld("DNSTT domain", dnsDomain, { dnsDomain = it }); Fld("DNSTT public key", pubkey, { pubkey = it }) }
            if (from == 7) { Fld("XHTTP server (domain)", xHost, { xHost = it }); Fld("XHTTP path", xPath, { xPath = it }); Fld("XHTTP mode: auto, packet-up, stream-up or stream-one", xMode, { xMode = it }); Fld("VLESS UUID", xUuid, { xUuid = it }) }
            if (from == 7) { Fld("XHTTP port (default 443)", xPort, { xPort = it }); Fld("TLS SNI (optional, defaults to domain)", xSni, { xSni = it }); Fld("Host header (optional, defaults to domain)", xHdr, { xHdr = it }) }
            if (customPayload || from == 3) {
              Fld("Payload (use [host] [port] [crlf])", payload, { payload = it }, 4)
              Button({ showGen = true }, Modifier.fillMaxWidth()) { Text("Generate payload") }
            }
            if (showGen) PayloadGenDialog({ payload = it; customPayload = true; showGen = false }, { showGen = false })
          }
          1 -> {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
              listOf("VLESS", "VMess", "Trojan").forEach { FilterChip(v2proto == it, { v2proto = it }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) }
            }
            Fld("SNI", sni, { sni = it })
            Fld("Protocol settings (JSON: uuid, tls, transport...)", v2json, { v2json = it }, 6)
          }
          2 -> {
            Row { listOf("Hysteria2", "Hysteria").forEach { FilterChip(hy == it, { hy = it }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) } }
            Fld("Password / auth", pass, { pass = it })
            Fld("Obfs password (optional)", obfs, { obfs = it })
            Fld("SNI", sni, { sni = it })
          }
          6 -> {
            Fld("Server address", host, { host = it })
            Fld("Username", user, { user = it })
            Fld("Password", pass, { pass = it })
            Fld("Server ID (optional, defaults to address)", sni, { sni = it })
          }
          4, 5 -> {
            if (tunnel == 5) { Fld("Username (only if the profile asks for one)", user, { user = it }); Fld("Password", pass, { pass = it }) }
            Fld(if (tunnel == 4) "Paste the WireGuard or AmneziaWG .conf text" else "Paste the OpenVPN .ovpn text", cfgText, { cfgText = it }, 12)
          }
          else -> {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
              ssMethods.forEach { FilterChip(ssMethod == it, { ssMethod = it }, { Text(it) }, modifier = Modifier.padding(end = 6.dp)) }
            }
            Fld("Password", pass, { pass = it })
          }
        }
        if (err.isNotEmpty()) Text(err, color = C.red, modifier = Modifier.padding(bottom = 8.dp))
        Button({ save() }, Modifier.fillMaxWidth().height(52.dp), shape = RoundedCornerShape(14.dp)) { Text("SAVE") }
        Spacer(Modifier.height(40.dp))
      }
    }
  }
}
