package com.moontunnel.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.concurrent.TimeUnit

class Hit(val ip: String, val status: String, val server: String, val ms: Long)

object NetTools {
  private val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(40, TimeUnit.SECONDS).build()

  private fun toLong(ip: String): Long? {
    val p = ip.trim().split(".")
    if (p.size != 4) return null
    var v = 0L
    for (x in p) {
      val n = x.trim().toIntOrNull() ?: return null
      if (n !in 0..255) return null
      v = v * 256L + n.toLong()
    }
    return v
  }

  private fun toIp(v: Long): String =
    ((v shr 24) and 255L).toString() + "." + ((v shr 16) and 255L) + "." + ((v shr 8) and 255L) + "." + (v and 255L)

  fun expand(s: String): List<String> {
    val t = s.trim()
    if (t.isEmpty()) return emptyList()
    val out = ArrayList<String>()
    if (t.contains("/")) {
      val a = t.split("/")
      val base = toLong(a[0]) ?: return emptyList()
      val bits = a[1].trim().toIntOrNull() ?: return emptyList()
      if (bits !in 22..32) return emptyList()
      val size = 1L shl (32 - bits)
      val start = base and (size - 1L).inv()
      var i = 0L
      while (i < size) { out.add(toIp(start + i)); i++ }
    } else if (t.contains("-")) {
      val a = t.split("-")
      val s0 = toLong(a[0]) ?: return emptyList()
      val e0 = toLong(a[1]) ?: (a[1].trim().toLongOrNull()?.let { (s0 and 255L.inv()) + it } ?: return emptyList())
      if (e0 < s0 || e0 - s0 > 1023L) return emptyList()
      var v = s0
      while (v <= e0) { out.add(toIp(v)); v++ }
    } else if (toLong(t) != null) {
      out.add(t)
    } else {
      try { InetAddress.getAllByName(t).filterIsInstance<Inet4Address>().forEach { out.add(it.hostAddress ?: "") } } catch (e: Exception) {}
    }
    return out.filter { it.isNotBlank() }
  }

  fun probe(ip: String, port: Int, hostHdr: String): Hit? {
    val t0 = System.currentTimeMillis()
    var s: Socket? = null
    var connected = false
    try {
      val raw = Socket()
      s = raw
      raw.connect(InetSocketAddress(ip, port), 3000)
      connected = true
      raw.soTimeout = 4000
      val host = hostHdr.ifBlank { ip }
      val tls = port == 443 || port == 8443 || port == 2053 || port == 2083 || port == 2087 || port == 2096
      val sock: Socket = if (tls) Relay.tlsWrap(raw, host) else raw
      s = sock
      sock.getOutputStream().write(("HEAD / HTTP/1.1\r\nHost: " + host + "\r\nUser-Agent: Mozilla/5.0\r\nConnection: close\r\n\r\n").toByteArray())
      sock.getOutputStream().flush()
      val rd = sock.getInputStream().bufferedReader()
      val first = rd.readLine() ?: return Hit(ip, "open", "", System.currentTimeMillis() - t0)
      var server = ""
      var n = 0
      while (n < 40) {
        val l = rd.readLine() ?: break
        if (l.isEmpty()) break
        if (l.startsWith("server:", true)) server = l.substring(7).trim()
        n++
      }
      val code = if (first.startsWith("HTTP/")) first.split(" ").getOrNull(1) ?: "?" else "open"
      return Hit(ip, code, server, System.currentTimeMillis() - t0)
    } catch (e: Exception) {
      return if (connected) Hit(ip, "open", "", System.currentTimeMillis() - t0) else null
    } finally {
      try { s?.close() } catch (e: Exception) {}
    }
  }

  private fun addSub(set: MutableSet<String>, raw: String, d: String) {
    val h = raw.trim().lowercase().removePrefix("*.")
    if ((h == d || h.endsWith("." + d)) && !h.contains("*") && !h.contains(" ") && !h.contains("@")) set.add(h)
  }

  fun subdomains(d: String): Pair<Set<String>, String> {
    val set = java.util.TreeSet<String>()
    val notes = ArrayList<String>()
    try {
      http.newCall(Request.Builder().url("https://crt.sh/?q=%25." + d + "&output=json").build()).execute().use { r ->
        if (!r.isSuccessful) throw IOException("HTTP " + r.code)
        val a = JSONArray(r.body?.string() ?: "[]")
        for (i in 0 until a.length()) a.getJSONObject(i).optString("name_value").split("\n").forEach { addSub(set, it, d) }
      }
    } catch (e: Exception) { notes.add("crt.sh: " + (e.message ?: e.javaClass.simpleName)) }
    try {
      http.newCall(Request.Builder().url("https://api.hackertarget.com/hostsearch/?q=" + d).build()).execute().use { r ->
        val t = r.body?.string() ?: ""
        if (!r.isSuccessful || t.startsWith("error", true)) throw IOException(if (t.length < 80) t else "HTTP " + r.code)
        t.lines().forEach { addSub(set, it.substringBefore(","), d) }
      }
    } catch (e: Exception) { notes.add("hackertarget: " + (e.message ?: e.javaClass.simpleName)) }
    return Pair(set, notes.joinToString("; "))
  }
}

@Composable
fun IpHunterDialog(onClose: () -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  var target by remember { mutableStateOf("") }
  var port by remember { mutableStateOf("80") }
  var hostHdr by remember { mutableStateOf("") }
  var running by remember { mutableStateOf(false) }
  var info by remember { mutableStateOf("") }
  var job by remember { mutableStateOf<Job?>(null) }
  val hits = remember { mutableStateListOf<Hit>() }

  fun start() {
    hits.clear()
    running = true
    info = "Preparing..."
    job = scope.launch {
      try {
        val ips = withContext(Dispatchers.IO) { NetTools.expand(target) }
        if (ips.isEmpty()) { info = "Nothing to scan. Use an IP, a range (a.b.c.d-e.f.g.h) or a CIDR of /22 or smaller."; return@launch }
        val p = port.trim().toIntOrNull() ?: 80
        var done = 0
        val sem = Semaphore(40)
        coroutineScope {
          ips.forEach { ip ->
            launch(Dispatchers.IO) {
              sem.withPermit {
                val h = NetTools.probe(ip, p, hostHdr.trim())
                withContext(Dispatchers.Main) {
                  done++
                  if (h != null) hits.add(h)
                  info = "Scanned " + done + "/" + ips.size + " - " + hits.size + " answered"
                }
              }
            }
          }
        }
        info = "Done: " + hits.size + " of " + ips.size + " answered."
      } finally { running = false }
    }
  }

  ToolFrame("IP Hunter", onClose) {
    OutlinedTextField(target, { target = it }, label = { Text("IP, range, CIDR or hostname") }, singleLine = true,
      modifier = Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(port, { port = it }, label = { Text("Port") }, singleLine = true, modifier = Modifier.weight(1f))
      OutlinedTextField(hostHdr, { hostHdr = it }, label = { Text("Host header (optional)") }, singleLine = true, modifier = Modifier.weight(2f))
    }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button({ if (running) job?.cancel() else start() }, Modifier.weight(1f)) { Text(if (running) "Stop" else "Start") }
      OutlinedButton({ copyText(ctx, "ip hunter", hits.joinToString("\n") { it.ip + " " + it.status }) },
        Modifier.weight(1f), enabled = hits.isNotEmpty()) { Text("Copy all") }
    }
    Text(info, color = C.sub, fontSize = 12.sp)
    LazyColumn(Modifier.weight(1f)) {
      items(hits.toList()) { h ->
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
          Column(Modifier.weight(1f)) {
            Text(h.ip, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold)
            Text(h.status + (if (h.server.isNotBlank()) " - " + h.server else "") + " - " + h.ms + " ms", color = C.sub, fontSize = 12.sp)
          }
          IconButton({ copyText(ctx, "ip", h.ip) }) { Icon(Icons.Filled.ContentCopy, null, tint = C.accent) }
        }
      }
    }
  }
}

@Composable
fun SubdomainDialog(onClose: () -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  var domain by remember { mutableStateOf("") }
  var running by remember { mutableStateOf(false) }
  var info by remember { mutableStateOf("") }
  val results = remember { mutableStateListOf<String>() }

  fun start() {
    val d = domain.trim().lowercase().removePrefix("http://").removePrefix("https://").removePrefix("www.").substringBefore("/")
    if (d.isEmpty() || !d.contains(".")) { info = "Enter a domain such as example.com"; return }
    running = true
    info = "Searching..."
    results.clear()
    scope.launch {
      try {
        val r = withContext(Dispatchers.IO) { NetTools.subdomains(d) }
        results.addAll(r.first)
        info = r.first.size.toString() + " subdomains found" + (if (r.second.isNotBlank()) " (" + r.second + ")" else "")
      } finally { running = false }
    }
  }

  ToolFrame("Subdomain Finder", onClose) {
    OutlinedTextField(domain, { domain = it }, label = { Text("Domain") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      Button({ if (!running) start() }, Modifier.weight(1f), enabled = !running) { Text(if (running) "Searching..." else "Find") }
      OutlinedButton({ copyText(ctx, "subdomains", results.joinToString("\n")) },
        Modifier.weight(1f), enabled = results.isNotEmpty()) { Text("Copy all") }
    }
    Text(info, color = C.sub, fontSize = 12.sp)
    LazyColumn(Modifier.weight(1f)) {
      items(results.toList()) { h ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
          Text(h, fontFamily = FontFamily.Monospace, fontSize = 13.sp, modifier = Modifier.weight(1f))
          IconButton({ copyText(ctx, "subdomain", h) }) { Icon(Icons.Filled.ContentCopy, null, tint = C.accent) }
        }
      }
    }
  }
}
