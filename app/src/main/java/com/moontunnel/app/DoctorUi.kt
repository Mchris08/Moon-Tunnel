package com.moontunnel.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket

private class DocCheck(val name: String, val ok: Boolean, val msg: String)

private fun tcpOk(host: String, port: Int, ms: Int): Boolean =
  try { Socket().use { it.connect(InetSocketAddress(host, port), ms) }; true } catch (e: Exception) { false }

private fun runDocChecks(): List<DocCheck> {
  val out = ArrayList<DocCheck>()
  var dnsOk = false
  try {
    val t = System.currentTimeMillis()
    InetAddress.getAllByName("example.com")
    dnsOk = true
    out.add(DocCheck("DNS", true, "Name lookup works (" + (System.currentTimeMillis() - t) + " ms)."))
  } catch (e: Exception) {
    out.add(DocCheck("DNS", false, "Could not look up names. The DNS server is not answering or is blocked. Try another DNS in Settings."))
  }
  val tcp = tcpOk("1.1.1.1", 443, 4000)
  out.add(DocCheck("TCP 443", tcp, if (tcp) "Normal HTTPS connections work." else "Connections on port 443 are failing. The network or the tunnel is blocking traffic."))
  var udp = false
  try {
    DatagramSocket().use { s ->
      s.soTimeout = 3000
      val q = intArrayOf(0x12, 0x34, 1, 0, 0, 1, 0, 0, 0, 0, 0, 0, 7, 101, 120, 97, 109, 112, 108, 101, 3, 99, 111, 109, 0, 0, 1, 0, 1).map { it.toByte() }.toByteArray()
      s.send(DatagramPacket(q, q.size, InetAddress.getByName("8.8.8.8"), 53))
      s.receive(DatagramPacket(ByteArray(512), 512))
      udp = true
    }
  } catch (e: Exception) {}
  out.add(DocCheck("UDP", udp, if (udp) "UDP traffic gets through." else "UDP replies did not arrive. UDP modes (OpenVPN UDP, WireGuard, Hysteria, QUIC) will likely fail here. Try a TCP mode."))
  val v6 = try { Socket().use { it.connect(InetSocketAddress(InetAddress.getByName("2606:4700:4700::1111"), 443), 3000) }; true } catch (e: Exception) { false }
  out.add(DocCheck("IPv6", v6, if (v6) "IPv6 works." else "No IPv6 route. This is normal on many mobile networks."))
  var code = ""
  try {
    Socket().use { s ->
      s.soTimeout = 4000
      s.connect(InetSocketAddress("connectivitycheck.gstatic.com", 80), 4000)
      s.getOutputStream().write("GET /generate_204 HTTP/1.1\r\nHost: connectivitycheck.gstatic.com\r\nConnection: close\r\n\r\n".toByteArray())
      code = s.getInputStream().bufferedReader().readLine() ?: ""
    }
  } catch (e: Exception) {}
  val portal = code.isNotEmpty() && !code.contains(" 204")
  out.add(DocCheck("Login page", !portal && code.isNotEmpty(), if (code.isEmpty()) "Could not reach the test page." else if (portal) "A login page may be blocking internet. Open your browser and sign in first." else "No login page is blocking you."))
  val dg = if (!tcp) "No internet traffic gets through. Check your data, the server, or whether the port is blocked."
    else if (!dnsOk) "Traffic flows but DNS fails. Change the DNS server in Settings."
    else if (!udp) "TCP works but UDP is blocked. Use a TCP mode."
    else "Everything basic works. If a config still fails, the server, password or port is the likely cause."
  out.add(0, DocCheck("Summary", tcp && dnsOk, dg))
  return out
}

@Composable
fun DoctorDialog(onClose: () -> Unit) {
  val scope = rememberCoroutineScope()
  var busy by remember { mutableStateOf(false) }
  var res by remember { mutableStateOf(listOf<DocCheck>()) }
  ToolFrame("Connection Doctor", onClose) {
    Text("Run while connected to test the tunnel, or while disconnected to test your network.", color = C.sub, fontSize = 13.sp)
    Spacer(Modifier.height(10.dp))
    Button({ if (!busy) { busy = true; scope.launch { res = withContext(Dispatchers.IO) { runDocChecks() }; busy = false } } }) {
      Text(if (busy) "Testing..." else "Run tests")
    }
    Spacer(Modifier.height(10.dp))
    Column(Modifier.verticalScroll(rememberScrollState())) {
      res.forEach { c ->
        Column(Modifier.padding(vertical = 6.dp)) {
          Text((if (c.ok) "PASS  " else "FAIL  ") + c.name, fontWeight = FontWeight.Bold, color = if (c.ok) C.teal else MaterialTheme.colorScheme.error)
          Text(c.msg, color = C.sub, fontSize = 13.sp)
        }
      }
    }
  }
}
