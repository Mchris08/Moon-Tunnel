package com.moontunnel.app
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object Relay {
  private var server: ServerSocket? = null
  @Volatile private var running = false
  private val conns = java.util.Collections.synchronizedSet(HashSet<Socket>())

  fun start(svc: VpnService, cfg: Config, mt: JSONObject): Int {
    stop()
    val mode = mt.optString("from")
    val viaProxy = mode == "http_proxy" || mode == "tls_proxy"
    if (viaProxy && mt.optString("proxyHost").isBlank()) throw IllegalStateException("Proxy host is empty.")
    val ss = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
    server = ss
    running = true
    AppLog.add("relay " + mode + " on 127.0.0.1:" + ss.localPort)
    Thread {
      while (running) {
        val c = try { ss.accept() } catch (e: Exception) { break }
        Thread { handle(svc, cfg, mt, mode, c) }.start()
      }
    }.start()
    return ss.localPort
  }

  fun stop() {
    running = false
    try { server?.close() } catch (e: Exception) {}
    server = null
    val l = synchronized(conns) { conns.toList() }
    l.forEach { try { it.close() } catch (e: Exception) {} }
    conns.clear()
  }

  fun underlying(svc: VpnService): Network? {
    val cm = svc.getSystemService(ConnectivityManager::class.java)
    var best: Network? = null
    var score = -1
    for (n in cm.allNetworks) {
      val c = cm.getNetworkCapabilities(n) ?: continue
      if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
      if (c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
      var s = 0
      if (c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) s += 10
      if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) s += 2 else s += 1
      if (s > score) { best = n; score = s }
    }
    return best
  }

  private fun fmt(p: String, cfg: Config): String {
    var s = p.replace("\r\n", "\n").replace("\n", "\r\n")
    val hp = cfg.host + ":" + cfg.port
    s = s.replace("[crlf]", "\r\n").replace("[cr]", "\r").replace("[lf]", "\n")
      .replace("[host_port]", hp).replace("[host]", cfg.host).replace("[port]", cfg.port.toString())
      .replace("[protocol]", "HTTP/1.1").replace("[ua]", "Mozilla/5.0").replace("[lfcr]", "\n\r").replace("[netData]", "CONNECT " + hp + " HTTP/1.1").replace("[raw]", "CONNECT " + hp + " HTTP/1.1").replace("[real_raw]", "CONNECT " + hp + " HTTP/1.1\r\n\r\n")
    return s.trimEnd('\r', '\n') + "\r\n\r\n"
  }

  private fun sendPayload(out: java.io.OutputStream, pin: PushbackInputStream, cfg: Config) {
    val rx = Regex("\\[(split|delay_split|instant_split)\\]")
    val parts = rx.split(cfg.payload)
    val delays = rx.findAll(cfg.payload).map { if (it.groupValues[1] == "instant_split") 0L else 300L }.toList()
    for (i in parts.indices) {
      if (parts[i].isBlank()) continue
      out.write(fmt(parts[i], cfg).toByteArray()); out.flush()
      if (i < parts.size - 1 && delays[i] > 0) Thread.sleep(delays[i])
    }
    repeat(parts.count { it.isNotBlank() } - 1) { skipReply(pin) }
  }

  private fun skipReply(p: PushbackInputStream) {
    val sb = StringBuilder()
    while (!sb.endsWith("\r\n\r\n") && sb.length < 16384) {
      val b = p.read()
      if (b < 0) throw IOException("closed by server")
      sb.append(b.toChar())
    }
    AppLog.add("reply (split part): " + sb.lineSequence().first())
    var n = Regex("(?i)content-length:\\s*(\\d+)").find(sb)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
    if (n > 1000000L) n = 1000000L
    while (n > 0) { if (p.read() < 0) break; n-- }
  }

  fun tlsWrap(raw: Socket, sni: String): Socket {
    val tm = object : X509TrustManager {
      override fun checkClientTrusted(c: Array<X509Certificate>?, a: String?) {}
      override fun checkServerTrusted(c: Array<X509Certificate>?, a: String?) {}
      override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
    }
    val ctx = SSLContext.getInstance("TLS")
    ctx.init(null, arrayOf<TrustManager>(tm), SecureRandom())
    val s = ctx.socketFactory.createSocket(raw, sni, raw.port, true) as SSLSocket
    val isIp = sni.all { it.isDigit() || it == '.' || it == ':' }
    if (sni.isNotBlank() && !isIp) {
      val p = s.sslParameters
      p.serverNames = listOf(SNIHostName(sni))
      s.sslParameters = p
    }
    s.startHandshake()
    return s
  }

  private fun readHead(p: PushbackInputStream) {
    val first = ByteArray(5)
    var n = 0
    while (n < 5) {
      val r = p.read(first, n, 5 - n)
      if (r < 0) throw IOException("closed by server")
      n += r
    }
    if (String(first) != "HTTP/") { p.unread(first, 0, n); AppLog.add("reply: not HTTP, passing through"); return }
    val sb = StringBuilder("HTTP/")
    while (!sb.endsWith("\r\n\r\n") && sb.length < 16384) {
      val b = p.read()
      if (b < 0) throw IOException("closed by server")
      sb.append(b.toChar())
    }
    val line = sb.lineSequence().first()
    AppLog.add("reply: " + line)
    val code = line.split(" ").getOrNull(1)?.toIntOrNull() ?: 0
    if (code !in 200..299 && code != 101) throw IOException("server replied: " + line)
  }

  private fun pipe(i: InputStream, o: OutputStream, a: Socket, b: Socket) {
    try {
      val buf = ByteArray(16384)
      while (true) {
        val r = i.read(buf)
        if (r < 0) break
        o.write(buf, 0, r)
        o.flush()
      }
    } catch (e: Exception) {}
    try { a.close() } catch (e: Exception) {}
    try { b.close() } catch (e: Exception) {}
  }

  private fun handle(svc: VpnService, cfg: Config, mt: JSONObject, mode: String, local: Socket) {
    conns.add(local)
    try {
      val tls = mode == "tls_proxy" || mode == "tls_obfs" || mode == "stunnel"
      val viaProxy = mode == "http_proxy" || mode == "tls_proxy"
      val th = if (viaProxy) mt.optString("proxyHost").trim() else cfg.host
      val tp = if (viaProxy) mt.optInt("proxyPort", 8080) else cfg.port
      val net = underlying(svc)
      val addr = if (net != null) net.getByName(th) else InetAddress.getByName(th)
      val raw = Socket()
      if (net != null) net.bindSocket(raw) else svc.protect(raw)
      conns.add(raw)
      AppLog.add("relay connect " + th + ":" + tp + (if (tls) " (TLS)" else ""))
      raw.connect(InetSocketAddress(addr, tp), 15000)
      raw.tcpNoDelay = true
      raw.soTimeout = 15000
      val sni = if (cfg.sni.isNotBlank()) cfg.sni.trim() else th
      val s: Socket = if (tls) tlsWrap(raw, sni) else raw
      conns.add(s)
      val out = s.getOutputStream()
      val pin = PushbackInputStream(s.getInputStream(), 16)
      val hp = cfg.host + ":" + cfg.port
      val custom = mt.optBoolean("customPayload") && cfg.payload.isNotBlank()
      if (viaProxy) {
        if (custom) sendPayload(out, pin, cfg) else { out.write(("CONNECT " + hp + " HTTP/1.1\r\nHost: " + hp + "\r\n\r\n").toByteArray()); out.flush() }
        readHead(pin)
      } else if ((mode == "http_obfs" || mode == "tls_obfs") && custom) {
        sendPayload(out, pin, cfg)
        readHead(pin)
      }
      s.soTimeout = 0
      AppLog.add("relay ready")
      Thread { pipe(local.getInputStream(), out, s, local) }.start()
      pipe(pin, local.getOutputStream(), s, local)
    } catch (e: Throwable) {
      AppLog.add("relay failed: " + e.javaClass.simpleName + " " + (e.message ?: ""))
      try { local.close() } catch (x: Exception) {}
    }
  }
}
