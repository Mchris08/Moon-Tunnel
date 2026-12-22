package com.moontunnel.app

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

object PayloadGen {
  val methods = listOf("CONNECT", "GET", "POST", "HEAD", "PUT", "OPTIONS")

  fun build(host: String, method: String, mode: Int, inject: Int, query: Int,
            keep: Boolean, online: Boolean, forward: Boolean, ua: Boolean, raw: Boolean, dual: Boolean): String {
    val h = host.trim().ifEmpty { "example.com" }
    val hd = StringBuilder("Host: ${h}[crlf]")
    if (online) hd.append("X-Online-Host: ${h}[crlf]")
    if (forward) hd.append("X-Forward-Host: ${h}[crlf]")
    if (keep) hd.append("Connection: Keep-Alive[crlf]")
    if (ua) hd.append("User-Agent: [ua][crlf]")
    val target = when (query) {
      1 -> "${h}@[host_port]"
      2 -> "[host_port]@${h}"
      else -> if (method == "CONNECT") "[host_port]" else "http://${h}/"
    }
    val line = if (raw) "[raw]" else "$method $target [protocol]"
    val main = line + "[crlf]" + hd + "[crlf]"
    val fake = "GET http://${h}/ [protocol][crlf]" + hd + "[crlf]"
    val parts = ArrayList<String>()
    if (dual) parts.add("CONNECT [host_port] [protocol][crlf][crlf]")
    when (inject) {
      1 -> { parts.add(fake); parts.add(main) }
      2 -> { parts.add(main); parts.add(fake) }
      else -> parts.add(main)
    }
    val sep = when (mode) { 0 -> "[instant_split]"; 1 -> "[split]"; else -> "[delay_split]" }
    return parts.joinToString(sep)
  }
}

@Composable
private fun GenChoice(title: String, items: List<String>, sel: Int, onSel: (Int) -> Unit) {
  Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
  Row(Modifier.horizontalScroll(rememberScrollState()), verticalAlignment = Alignment.CenterVertically) {
    items.forEachIndexed { i, t ->
      RadioButton(sel == i, { onSel(i) })
      Text(t, fontSize = 14.sp, modifier = Modifier.padding(end = 10.dp))
    }
  }
}

@Composable
private fun GenTick(label: String, v: Boolean, onV: (Boolean) -> Unit) {
  Row(verticalAlignment = Alignment.CenterVertically) {
    Checkbox(v, { onV(it) })
    Text(label, fontSize = 14.sp)
  }
}

@Composable
fun PayloadGenDialog(onUse: (String) -> Unit, onClose: () -> Unit) {
  var host by remember { mutableStateOf("") }
  var method by remember { mutableIntStateOf(0) }
  var mode by remember { mutableIntStateOf(0) }
  var inject by remember { mutableIntStateOf(0) }
  var query by remember { mutableIntStateOf(0) }
  var keep by remember { mutableStateOf(false) }
  var online by remember { mutableStateOf(false) }
  var forward by remember { mutableStateOf(false) }
  var ua by remember { mutableStateOf(false) }
  var raw by remember { mutableStateOf(false) }
  var dual by remember { mutableStateOf(false) }
  val out = PayloadGen.build(host, PayloadGen.methods[method], mode, inject, query, keep, online, forward, ua, raw, dual)
  Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
    Surface(Modifier.fillMaxWidth().padding(12.dp), shape = RoundedCornerShape(16.dp)) {
      Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState())) {
        Text("Payload generator", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(host, { host = it }, label = { Text("URL / Host") }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        GenChoice("Request method", PayloadGen.methods, method) { method = it }
        GenChoice("Between requests", listOf("Instant", "Split", "Delay split"), mode) { mode = it }
        GenChoice("Injection", listOf("Normal", "Front inject", "Back inject"), inject) { inject = it }
        GenChoice("Query", listOf("None", "Front query", "Back query"), query) { query = it }
        Text("Extra headers", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        GenTick("Keep-Alive", keep) { keep = it }
        GenTick("Online host", online) { online = it }
        GenTick("Forward host", forward) { forward = it }
        GenTick("User-Agent", ua) { ua = it }
        Text("Extra", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp))
        GenTick("Raw", raw) { raw = it }
        GenTick("Dual CONNECT", dual) { dual = it }
        Text("Split options only matter when two requests are sent (Front/Back inject or Dual CONNECT).", fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Text(out, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.fillMaxWidth().padding(top = 12.dp)) {
          Button({ onClose() }, Modifier.weight(1f).padding(end = 6.dp)) { Text("Cancel") }
          Button({ onUse(out) }, Modifier.weight(1f)) { Text("Use payload") }
        }
      }
    }
  }
}
