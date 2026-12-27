package com.moontunnel.app
import android.net.ConnectivityManager
import android.net.IpPrefix
import android.net.LinkProperties
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import io.nekohasekai.libbox.BridgeOptions
import io.nekohasekai.libbox.BridgeSession
import io.nekohasekai.libbox.CommandServer
import io.nekohasekai.libbox.CommandServerHandler
import io.nekohasekai.libbox.ConnectionOwner
import io.nekohasekai.libbox.InterfaceUpdateListener
import io.nekohasekai.libbox.Libbox
import io.nekohasekai.libbox.LocalDNSTransport
import io.nekohasekai.libbox.NeighborUpdateListener
import io.nekohasekai.libbox.NetworkInterfaceIterator
import io.nekohasekai.libbox.OverrideOptions
import io.nekohasekai.libbox.PlatformInterface
import io.nekohasekai.libbox.PlatformUser
import io.nekohasekai.libbox.SetupOptions
import io.nekohasekai.libbox.ShellSession
import io.nekohasekai.libbox.StringIterator
import io.nekohasekai.libbox.SystemProxyStatus
import io.nekohasekai.libbox.TunOptions
import io.nekohasekai.libbox.WIFIState
import org.json.JSONObject
import java.io.File
import java.net.InetAddress
import java.net.NetworkInterface as JNetIf

private class StrIt(private val l: List<String>) : StringIterator {
  private var i = 0
  override fun hasNext(): Boolean = i < l.size
  override fun len(): Int = l.size
  override fun next(): String = l[i++]
}

private class IfIt(private val l: List<io.nekohasekai.libbox.NetworkInterface>) : NetworkInterfaceIterator {
  private var i = 0
  override fun hasNext(): Boolean = i < l.size
  override fun next(): io.nekohasekai.libbox.NetworkInterface = l[i++]
}

private class AndroidPlatform(private val svc: TunnelService) : PlatformInterface {
  private val cm = svc.getSystemService(ConnectivityManager::class.java)
  private var cb: ConnectivityManager.NetworkCallback? = null
  private var tunPfd: android.os.ParcelFileDescriptor? = null

  fun shutdown() {
    try { tunPfd?.close() } catch (e: Throwable) {}
    tunPfd = null
    try { cb?.let { cm.unregisterNetworkCallback(it) } } catch (e: Throwable) {}
    cb = null
  }

  private fun pick(): Network? {
    var best: Network? = null
    var bestScore = -1
    for (n in cm.allNetworks) {
      val c = cm.getNetworkCapabilities(n) ?: continue
      if (!c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) continue
      if (c.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) continue
      var s = 0
      if (c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)) s += 10
      if (c.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || c.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) s += 2 else s += 1
      if (s > bestScore) { best = n; bestScore = s }
    }
    return best
  }

  private fun report(l: InterfaceUpdateListener) {
    try {
      val n = pick()
      val name = if (n == null) null else cm.getLinkProperties(n)?.interfaceName
      if (name == null) { AppLog.add("network: none"); l.updateDefaultInterface("", -1, false, false); return }
      val idx = try { JNetIf.getByName(name)?.index ?: 0 } catch (e: Throwable) { 0 }
      val caps = cm.getNetworkCapabilities(n)
      val kind = if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) "wifi" else if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) "cellular" else "other"
      AppLog.add("network: " + name + " idx=" + idx + " " + kind)
      l.updateDefaultInterface(name, idx, false, false)
    } catch (e: Throwable) { Log.e("MoonEngine", "report", e) }
  }

  override fun startDefaultInterfaceMonitor(l: InterfaceUpdateListener?) {
    val listener = l ?: return
    val c = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(n: Network) { report(listener) }
      override fun onLost(n: Network) { report(listener) }
      override fun onCapabilitiesChanged(n: Network, nc: NetworkCapabilities) { report(listener) }
      override fun onLinkPropertiesChanged(n: Network, lp: LinkProperties) { report(listener) }
    }
    cb = c
    cm.registerNetworkCallback(
      NetworkRequest.Builder().addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET).build(), c)
    report(listener)
  }

  override fun closeDefaultInterfaceMonitor(l: InterfaceUpdateListener?) { shutdown() }

  override fun getInterfaces(): NetworkInterfaceIterator {
    val out = ArrayList<io.nekohasekai.libbox.NetworkInterface>()
    try {
      for (ni in JNetIf.getNetworkInterfaces()) {
        val o = io.nekohasekai.libbox.NetworkInterface()
        o.setIndex(ni.index)
        o.setMTU(ni.mtu)
        o.setName(ni.name)
        val addrs = ni.interfaceAddresses.mapNotNull { ia ->
          val h = ia.address?.hostAddress?.substringBefore('%') ?: return@mapNotNull null
          h + "/" + ia.networkPrefixLength
        }
        o.setAddresses(StrIt(addrs))
        var f = 0
        if (ni.isUp) f = f or 1
        if (ni.isLoopback) f = f or 4
        if (ni.isPointToPoint) f = f or 8
        if (ni.supportsMulticast()) f = f or 16
        o.setFlags(f)
        out.add(o)
      }
    } catch (e: Throwable) { Log.e("MoonEngine", "getInterfaces", e) }
    return IfIt(out)
  }

  override fun openTun(o: TunOptions?): Int {
    val t = o ?: throw IllegalStateException("no tun options")
    val b = svc.newBuilder()
    b.setSession("Moon Tunnel")
    b.setMtu(t.getMTU())
    var has6 = false
    val a4 = t.getInet4Address()
    while (a4 != null && a4.hasNext()) { val p = a4.next(); b.addAddress(p.address(), p.prefix()) }
    val a6 = t.getInet6Address()
    while (a6 != null && a6.hasNext()) { val p = a6.next(); b.addAddress(p.address(), p.prefix()); has6 = true }
    if (t.getAutoRoute()) {
      val dns = t.getDNSServerAddress()
      while (dns != null && dns.hasNext()) b.addDnsServer(dns.next())
      val r4 = t.getInet4RouteAddress()
      if (r4 != null && r4.hasNext()) { while (r4.hasNext()) { val p = r4.next(); b.addRoute(p.address(), p.prefix()) } }
      else b.addRoute("0.0.0.0", 0)
      if (has6) {
        val r6 = t.getInet6RouteAddress()
        if (r6 != null && r6.hasNext()) { while (r6.hasNext()) { val p = r6.next(); b.addRoute(p.address(), p.prefix()) } }
        else b.addRoute("::", 0)
      }
      if (Build.VERSION.SDK_INT >= 33) {
        val e4 = t.getInet4RouteExcludeAddress()
        while (e4 != null && e4.hasNext()) { val p = e4.next(); b.excludeRoute(IpPrefix(InetAddress.getByName(p.address()), p.prefix())) }
      }
    }
    val sp = svc.getSharedPreferences("moon", 0)
    val smode = sp.getInt("split_mode", 0)
    val sapps = (sp.getStringSet("split_apps", null) ?: emptySet<String>()).filter { it != svc.packageName && it != "com.termux" }
    if (smode == 2 && sapps.isNotEmpty()) {
      sapps.forEach { try { b.addAllowedApplication(it) } catch (e: Throwable) {} }
      AppLog.add("split: only " + sapps.size + " apps use the VPN")
    } else {
      try { b.addDisallowedApplication("com.termux") } catch (e: Throwable) {}
      if (smode == 1 && sapps.isNotEmpty()) {
        sapps.forEach { try { b.addDisallowedApplication(it) } catch (e: Throwable) {} }
        AppLog.add("split: " + sapps.size + " apps bypass the VPN")
      }
      val ex = t.getExcludePackage()
      while (ex != null && ex.hasNext()) { try { b.addDisallowedApplication(ex.next()) } catch (e: Throwable) {} }
    }
    AppLog.add("tun: mtu=" + t.getMTU() + " v6=" + has6 + " autoRoute=" + t.getAutoRoute())
    val pfd = b.establish() ?: throw IllegalStateException("VPN permission not granted")
    AppLog.add("tun established")
    tunPfd = pfd
    return pfd.dup().detachFd()
  }

  override fun autoDetectInterfaceControl(fd: Int) { if (!svc.protect(fd)) AppLog.add("protect failed fd=" + fd) }
  override fun cancelNotification(a: String?, b: Int) {}
  override fun checkPlatformShell() {}
  override fun clearDNSCache() {}
  override fun closeNeighborMonitor(l: NeighborUpdateListener?) {}
  override fun createBridge(o: BridgeOptions?): BridgeSession = throw UnsupportedOperationException("bridge")
  override fun findConnectionOwner(a: Int, b: String?, c: Int, d: String?, e: Int): ConnectionOwner =
    throw UnsupportedOperationException("owner")
  override fun includeAllNetworks(): Boolean = false
  override fun localDNSTransport(): LocalDNSTransport? = null
  override fun lookupSFTPServer(): String = throw UnsupportedOperationException("sftp")
  override fun lookupUser(n: String?): PlatformUser = throw UnsupportedOperationException("user")
  override fun openShellSession(u: PlatformUser?, a: String?, b: StringIterator?, c: String?, d: Int, e: Int): ShellSession =
    throw UnsupportedOperationException("shell")
  override fun readSystemSSHHostKey(): String = throw UnsupportedOperationException("hostkey")
  override fun readWIFIState(): WIFIState? = null
  override fun registerMyInterface(name: String?) {}
  override fun sendNotification(n: io.nekohasekai.libbox.Notification?) {}
  override fun startNeighborMonitor(l: NeighborUpdateListener?) {}
  override fun tailscaleHostname(): String = ""
  override fun underNetworkExtension(): Boolean = false
  override fun usePlatformAutoDetectInterfaceControl(): Boolean = true
  override fun usePlatformBridge(): Boolean = false
  override fun usePlatformShell(): Boolean = false
  override fun useProcFS(): Boolean = Build.VERSION.SDK_INT < 29
}

object Engine {
  private var server: CommandServer? = null
  private var platform: AndroidPlatform? = null
  private var setupDone = false

  private val handler = object : CommandServerHandler {
    override fun connectSSHAgent(): Int = throw UnsupportedOperationException("ssh agent")
    override fun getSystemProxyStatus(): SystemProxyStatus = SystemProxyStatus()
    override fun serviceReload() {}
    override fun serviceStop() {}
    override fun setSystemProxyEnabled(v: Boolean) {}
    override fun triggerNativeCrash() {}
    override fun writeDebugMessage(m: String?) { Log.d("MoonEngine", m ?: "") }
  }

  @Synchronized
  fun start(svc: TunnelService, cfg0: Config) {
    stopLocked()
    var cfg = cfg0
    AppLog.add("start " + cfg.protocol + " " + cfg.host + ":" + cfg.port)
    try { AppLog.add("sing-box " + Libbox.version()) } catch (e: Throwable) {}
    Opts.load(svc.getSharedPreferences("moon", 0))
    if (Opts.dns.isNotBlank()) { cfg = cfg.copy(dns = Opts.dns.trim()); AppLog.add("dns override " + cfg.dns) }
    if (cfg.protocol.equals("ssh", true)) {
      val mt = try { JSONObject(cfg.extra).optJSONObject("mt") ?: JSONObject() } catch (e: Exception) { JSONObject() }
      val from = mt.optString("from", "none")
      if (from == "dnstt") { val dp = Dnstt.start(svc, mt); cfg = cfg.copy(host = "127.0.0.1", port = dp) }
      if (from != "none" && from != "dnstt") {
        val rp = Relay.start(svc, cfg, mt)
        cfg = cfg.copy(host = "127.0.0.1", port = rp)
      }
    }
    if (cfg.host.isNotBlank() && !cfg.host.contains(":") && !cfg.host.all { it.isDigit() || it == '.' }) {
      val net = Relay.underlying(svc)
      val all = try { if (net != null) net.getAllByName(cfg.host).toList() else InetAddress.getAllByName(cfg.host).toList() } catch (e: Exception) { emptyList<InetAddress>() }
      var ip = (all.firstOrNull { it is java.net.Inet4Address } ?: all.firstOrNull())?.hostAddress
      var rn = 0
      while (ip == null && rn < 3) {
        rn++
        AppLog.add("resolve retry " + rn)
        try { Thread.sleep(1500) } catch (e: Exception) {}
        val a2 = try { if (net != null) net.getAllByName(cfg.host).toList() else InetAddress.getAllByName(cfg.host).toList() } catch (e: Exception) { emptyList<InetAddress>() }
        ip = (a2.firstOrNull { it is java.net.Inet4Address } ?: a2.firstOrNull())?.hostAddress
      }
      if (ip == null) throw IllegalStateException("Cannot resolve " + cfg.host + ". Check your internet.")
      AppLog.add("resolved " + cfg.host + " -> " + ip + " (all: " + all.joinToString { it.hostAddress ?: "" } + ")")
      cfg = cfg.copy(host = ip, sni = if (cfg.sni.isBlank()) cfg.host else cfg.sni)
    }
    Opts.gwActive = false
    if (cfg.protocol.equals("ssh", true) && Opts.udpgw > 0) {
      val q = java.net.ServerSocket(0).use { it.localPort }
      val p = UdpGw.start(q, Opts.udpgw)
      Opts.gwIn = q
      Opts.gwOut = p
      Opts.gwActive = true
      AppLog.add("udpgw on, server port " + Opts.udpgw)
    }
    if (!setupDone) {
      val o = SetupOptions()
      val work = File(svc.filesDir, "work"); work.mkdirs()
      o.setBasePath(svc.filesDir.absolutePath)
      o.setWorkingPath(work.absolutePath)
      o.setTempPath(svc.cacheDir.absolutePath)
      o.setFixAndroidStack(true)
      o.setLogMaxLines(3000L)
      Libbox.setup(o)
      setupDone = true
    }
    val logFile = File(svc.filesDir, "work/box.log")
    try { logFile.delete() } catch (e: Exception) {}
    AppLog.boxPath = logFile.absolutePath
    val json = SingConfig.build(cfg, logFile.absolutePath)
    Libbox.checkConfig(json)
    val p = AndroidPlatform(svc)
    val s = Libbox.newCommandServer(handler, p)
    platform = p
    server = s
    s.start()
    s.startOrReloadService(json, OverrideOptions())
    AppLog.add("engine started")
  }

  @Synchronized
  fun stop() { stopLocked() }

  private fun stopLocked() {
    AppLog.add("engine stop")
    try { Relay.stop() } catch (e: Throwable) {}
    try { Dnstt.stop() } catch (e: Throwable) {}
    try { UdpGw.stop() } catch (e: Throwable) {}
    try { server?.closeService() } catch (e: Throwable) { Log.e("MoonEngine", "closeService", e) }
    try { server?.close() } catch (e: Throwable) { Log.e("MoonEngine", "close", e) }
    server = null
    platform?.shutdown()
    platform = null
  }
}
