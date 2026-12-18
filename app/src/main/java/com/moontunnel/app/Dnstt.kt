package com.moontunnel.app
import android.content.Context
import org.json.JSONObject
import java.io.File
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

object Dnstt {
  @Volatile var ns = ""
  private var proc: Process? = null

  fun start(ctx: Context, mt: JSONObject): Int {
    stop()
    val nsIp = mt.optString("nameserver").trim()
    val domain = mt.optString("dnsDomain").trim()
    val key = mt.optString("pubkey").trim()
    if (nsIp.isEmpty() || domain.isEmpty() || key.isEmpty()) throw IllegalStateException("DNSTT needs name server, domain and public key.")
    val bin = File(ctx.applicationInfo.nativeLibraryDir, "libdnstt.so")
    if (!bin.exists()) throw IllegalStateException("DNSTT client is missing from this build.")
    val kf = File(ctx.filesDir, "dnstt.pub")
    kf.writeText(key + "\n")
    val port = ServerSocket(0).use { it.localPort }
    ns = nsIp
    val addr = if (nsIp.contains(":")) nsIp else nsIp + ":53"
    val pb = ProcessBuilder(bin.absolutePath, "-udp", addr, "-pubkey-file", kf.absolutePath, domain, "127.0.0.1:" + port)
    pb.redirectErrorStream(true)
    val p = pb.start()
    proc = p
    Thread { try { p.inputStream.bufferedReader().forEachLine { AppLog.add("dnstt: " + it) } } catch (e: Exception) {} }.start()
    var ok = false
    for (i in 0 until 50) {
      if (!p.isAlive) break
      try { Socket().use { it.connect(InetSocketAddress("127.0.0.1", port), 200); ok = true } } catch (e: Exception) { Thread.sleep(100) }
      if (ok) break
    }
    if (!ok) { stop(); throw IllegalStateException("DNSTT client did not start.") }
    AppLog.add("dnstt on 127.0.0.1:" + port)
    return port
  }

  fun stop() {
    try { proc?.destroy() } catch (e: Exception) {}
    proc = null
    ns = ""
  }
}
