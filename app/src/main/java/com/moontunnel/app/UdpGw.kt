package com.moontunnel.app
import java.io.IOException
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket

object UdpGw {
  private var ctl: ServerSocket? = null
  private var udp: DatagramSocket? = null
  private var gw: Socket? = null
  @Volatile private var running = false
  private var boxPort = 0
  private var gwPort = 0
  private val lock = Any()
  private val lock2 = Any()
  private val byClient = HashMap<String, Int>()
  private val byId = HashMap<Int, InetSocketAddress>()
  private val seen = HashMap<Int, Long>()
  private var next = 1
  private var lastErr = 0L
  @Volatile private var lastSend = 0L
  private val conns = java.util.Collections.synchronizedSet(HashSet<Socket>())

  fun start(boxSocksPort: Int, udpgwPort: Int): Int {
    stop()
    boxPort = boxSocksPort
    gwPort = udpgwPort
    val loop = InetAddress.getByName("127.0.0.1")
    val u = DatagramSocket(0, loop)
    val c = ServerSocket(0, 50, loop)
    udp = u
    ctl = c
    running = true
    Thread { udpLoop(u) }.start()
    Thread {
      while (running) {
        val s = try { c.accept() } catch (e: Exception) { break }
        conns.add(s)
        Thread { control(s, u.localPort) }.start()
      }
    }.start()
    Thread {
      while (running) {
        try { Thread.sleep(30000) } catch (e: Exception) {}
        sweep()
      }
    }.start()
    Thread {
      while (running) {
        try { Thread.sleep(8000) } catch (e: Exception) {}
        if (running && System.currentTimeMillis() - lastSend > 8000L) send(byteArrayOf(3, 0, 1, 0, 0), true)
      }
    }.start()
    return c.localPort
  }

  fun stop() {
    running = false
    try { ctl?.close() } catch (e: Exception) {}
    try { udp?.close() } catch (e: Exception) {}
    try { gw?.close() } catch (e: Exception) {}
    val l = synchronized(conns) { conns.toList() }
    l.forEach { try { it.close() } catch (e: Exception) {} }
    conns.clear()
    ctl = null
    udp = null
    gw = null
    synchronized(lock) { byClient.clear(); byId.clear(); seen.clear(); next = 1 }
  }

  private fun readFully(i: InputStream, b: ByteArray) {
    var n = 0
    while (n < b.size) {
      val r = i.read(b, n, b.size - n)
      if (r < 0) throw IOException("closed")
      n += r
    }
  }

  private fun control(s: Socket, udpPort: Int) {
    try {
      val i = s.getInputStream()
      val o = s.getOutputStream()
      val h = ByteArray(2)
      readFully(i, h)
      readFully(i, ByteArray(h[1].toInt() and 255))
      o.write(byteArrayOf(5, 0)); o.flush()
      val r = ByteArray(4)
      readFully(i, r)
      when (r[3].toInt()) {
        1 -> readFully(i, ByteArray(6))
        3 -> { val l = i.read(); readFully(i, ByteArray(l + 2)) }
        4 -> readFully(i, ByteArray(18))
      }
      if (r[1].toInt() != 3) { o.write(byteArrayOf(5, 7, 0, 1, 0, 0, 0, 0, 0, 0)); o.flush(); return }
      o.write(byteArrayOf(5, 0, 0, 1, 127, 0, 0, 1, (udpPort shr 8).toByte(), udpPort.toByte())); o.flush()
      while (i.read() >= 0) {}
    } catch (e: Exception) {
    } finally {
      try { s.close() } catch (e: Exception) {}
      conns.remove(s)
    }
  }

  private fun conId(c: InetSocketAddress): Int = synchronized(lock) {
    val key = (c.address?.hostAddress ?: "") + ":" + c.port
    val old = byClient[key]
    if (old != null) { seen[old] = System.currentTimeMillis(); return@synchronized old }
    var id = next
    var tries = 0
    while (byId.containsKey(id) && tries < 65535) { id = if (id >= 65535) 1 else id + 1; tries++ }
    next = if (id >= 65535) 1 else id + 1
    byClient[key] = id
    byId[id] = c
    seen[id] = System.currentTimeMillis()
    id
  }

  private fun sweep() {
    val now = System.currentTimeMillis()
    synchronized(lock) {
      val dead = seen.filter { now - it.value > 120000L }.keys.toList()
      dead.forEach { id ->
        seen.remove(id)
        val c = byId.remove(id)
        if (c != null) byClient.remove((c.address?.hostAddress ?: "") + ":" + c.port)
      }
    }
  }

  private fun err(m: String) {
    val now = System.currentTimeMillis()
    if (now - lastErr > 5000L) { lastErr = now; AppLog.add("udpgw: " + m) }
  }

  private fun openGw(): Socket {
    val s = Socket()
    s.connect(InetSocketAddress("127.0.0.1", boxPort), 5000)
    s.soTimeout = 15000
    val o = s.getOutputStream()
    val i = s.getInputStream()
    o.write(byteArrayOf(5, 1, 0)); o.flush()
    val g = ByteArray(2)
    readFully(i, g)
    if (g[1].toInt() != 0) throw IOException("socks refused")
    o.write(byteArrayOf(5, 1, 0, 1, 127, 0, 0, 1, (gwPort shr 8).toByte(), gwPort.toByte())); o.flush()
    val r = ByteArray(10)
    readFully(i, r)
    if (r[1].toInt() != 0) throw IOException("udpgw port unreachable (code " + r[1] + ")")
    s.soTimeout = 0
    AppLog.add("udpgw connected")
    val t0 = System.currentTimeMillis()
    Thread { readLoop(s, t0) }.start()
    return s
  }

  private fun send(pkt: ByteArray, keep: Boolean = false) {
    synchronized(lock2) {
      val cur = gw
      if (keep && (cur == null || cur.isClosed)) return
      if (!keep) lastSend = System.currentTimeMillis()
      val g: Socket
      if (cur == null || cur.isClosed) {
        try { g = openGw() } catch (e: Exception) { err(e.javaClass.simpleName + " " + (e.message ?: "")); return }
        gw = g
      } else {
        g = cur
      }
      try {
        val os = g.getOutputStream()
        os.write(pkt)
        os.flush()
      } catch (e: Exception) {
        try { g.close() } catch (x: Exception) {}
        gw = null
      }
    }
  }

  private fun udpLoop(u: DatagramSocket) {
    val buf = ByteArray(65535)
    while (running) {
      val p = DatagramPacket(buf, buf.size)
      try { u.receive(p) } catch (e: Exception) { break }
      try {
        val d = p.data
        val n = p.length
        if (n < 10 || d[2].toInt() != 0 || d[3].toInt() != 1) continue
        val payload = d.copyOfRange(10, n)
        if (payload.size > 16000) continue
        val id = conId(InetSocketAddress(p.address, p.port))
        val pkt = ByteArray(11 + payload.size)
        val len = pkt.size - 2
        pkt[0] = len.toByte()
        pkt[1] = (len shr 8).toByte()
        pkt[2] = 0
        pkt[3] = id.toByte()
        pkt[4] = (id shr 8).toByte()
        System.arraycopy(d, 4, pkt, 5, 6)
        System.arraycopy(payload, 0, pkt, 11, payload.size)
        send(pkt)
      } catch (e: Exception) {}
    }
  }

  private fun readLoop(g: Socket, t0: Long) {
    var got = 0
    var why = "closed"
    try {
      val i = g.getInputStream()
      val hdr = ByteArray(2)
      while (running) {
        readFully(i, hdr)
        val len = (hdr[0].toInt() and 255) or ((hdr[1].toInt() and 255) shl 8)
        val b = ByteArray(len)
        readFully(i, b)
        if (len < 9) continue
        got++
        val flags = b[0].toInt() and 255
        if ((flags and 1) != 0 || (flags and 8) != 0) continue
        val id = (b[1].toInt() and 255) or ((b[2].toInt() and 255) shl 8)
        val client = synchronized(lock) { seen[id] = System.currentTimeMillis(); byId[id] } ?: continue
        val pl = len - 9
        val out = ByteArray(10 + pl)
        out[3] = 1
        System.arraycopy(b, 3, out, 4, 6)
        System.arraycopy(b, 9, out, 10, pl)
        try { udp?.send(DatagramPacket(out, out.size, client)) } catch (e: Exception) {}
      }
    } catch (e: Exception) {
      why = e.javaClass.simpleName + " " + (e.message ?: "")
    } finally {
      err("server closed after " + (System.currentTimeMillis() - t0) + "ms, replies=" + got + " (" + why + ")")
      try { g.close() } catch (e: Exception) {}
      synchronized(lock2) { if (gw === g) gw = null }
    }
  }
}
