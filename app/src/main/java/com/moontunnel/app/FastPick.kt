package com.moontunnel.app
import android.os.Handler
import android.os.Looper
import java.net.InetSocketAddress
import java.net.Socket

object FastPick {
  fun ok(c: Config?): Boolean {
    if (c == null || c.host.isBlank()) return false
    val p = c.protocol.lowercase()
    return listOf("wire", "hyst", "amnezia", "quic", "udp", "dns", "openvpn").none { p.contains(it) }
  }

  fun run(hosts: List<String>, ports: List<Int>, use: List<Boolean>, onDone: (Int) -> Unit) {
    Thread {
      val res = IntArray(hosts.size) { -1 }
      val ts = hosts.indices.map { i ->
        Thread {
          if (use[i]) {
            val t0 = System.currentTimeMillis()
            try {
              Socket().use { it.connect(InetSocketAddress(hosts[i], ports[i]), 2500) }
              res[i] = maxOf(1L, System.currentTimeMillis() - t0).toInt()
            } catch (e: Exception) {}
          }
        }
      }
      ts.forEach { it.start() }
      ts.forEach { it.join() }
      var best = -1
      for (i in res.indices) if (res[i] > 0 && (best < 0 || res[i] < res[best])) best = i
      Handler(Looper.getMainLooper()).post { onDone(best) }
    }.start()
  }
}
