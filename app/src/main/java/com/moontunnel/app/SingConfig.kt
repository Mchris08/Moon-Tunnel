package com.moontunnel.app
import org.json.JSONArray
import org.json.JSONObject

object SingConfig {
  private val types = mapOf(
    "ss" to "shadowsocks", "shadowsocks" to "shadowsocks", "vless" to "vless", "vmess" to "vmess",
    "trojan" to "trojan", "hysteria2" to "hysteria2", "hy2" to "hysteria2", "hysteria" to "hysteria",
    "tuic" to "tuic", "openvpn" to "openvpn-client", "wireguard" to "wireguard", "wg" to "wireguard", "ssh" to "ssh",
    "shadowtls" to "shadowtls", "anytls" to "anytls", "socks" to "socks", "http" to "http")

  fun outbound(c: Config): JSONObject {
    val ob = if (c.extra.isNotBlank()) JSONObject(c.extra) else JSONObject()
    ob.remove("mt")
    ob.remove("raw")
    val type = ob.optString("type").ifEmpty { types[c.protocol.lowercase()] ?: c.protocol.lowercase() }
    ob.put("type", type).put("tag", "proxy")
    val ep = type == "wireguard" || type == "openvpn-client"
    if (type == "wireguard" && c.host.isNotBlank() && c.host != "127.0.0.1" && c.host.all { it.isDigit() || it == '.' }) {
      val ps = ob.optJSONArray("peers")
      if (ps != null) for (i in 0 until ps.length()) {
        val p = ps.optJSONObject(i) ?: continue
        val a = p.optString("address")
        if (a.isNotBlank() && !a.contains(":") && !a.all { it.isDigit() || it == '.' }) p.put("address", c.host)
      }
    }
    if (type == "openvpn-client" && c.host.isNotBlank() && c.host.all { it.isDigit() || it == '.' }) {
      fun isIp(x: String) = x.all { it.isDigit() || it == '.' || it == ':' }
      val sv = ob.optJSONArray("servers")
      if (sv != null) for (i in 0 until sv.length()) {
        val q = sv.optJSONObject(i) ?: continue
        val h = q.optString("server")
        if (h.isNotBlank() && !isIp(h)) q.put("server", c.host)
      }
      val h0 = ob.optString("server")
      if (h0.isNotBlank() && !isIp(h0)) ob.put("server", c.host)
    }
    if (!ep && !ob.has("server") && c.host.isNotBlank()) ob.put("server", c.host)
    if (!ep && !ob.has("server_port") && c.port > 0) ob.put("server_port", c.port)
    val tls = ob.optJSONObject("tls")
    if (tls != null && type != "openvpn-client" && c.sni.isNotBlank() && !tls.has("server_name")) tls.put("server_name", c.sni)
    if (tls != null && Opts.fragment) tls.put("fragment", true)
    if (tls != null && Opts.recFrag) tls.put("record_fragment", true)
    if (tls != null && Opts.fp.isNotBlank() && tls.has("utls")) tls.getJSONObject("utls").put("fingerprint", Opts.fp)
    if (tls != null && type != "openvpn-client" && Opts.sniOv.isNotBlank() && tls.has("server_name")) tls.put("server_name", Opts.sniOv)
    return ob
  }

  fun build(c: Config, logPath: String? = null): String {
    val root = JSONObject()
    val lg = JSONObject().put("level", if (Opts.debug) "debug" else "warn")
    if (logPath != null) lg.put("output", logPath)
    root.put("log", lg)
    root.put("dns", JSONObject().put("servers", JSONArray()
      .put(JSONObject().put("type", "local").put("tag", "local"))
      .put(JSONObject().put("type", Opts.dnsType).put("tag", "remote").put("server", c.dns).put("detour", "proxy")))
      .put("final", "remote"))
    val tun = JSONObject().put("type", "tun").put("tag", "tun-in")
      .put("address", JSONArray().put("172.19.0.1/30")).put("auto_route", true).put("stack", "gvisor")
    if (Opts.mtu > 0) tun.put("mtu", Opts.mtu)
    val inb = JSONArray().put(tun)
    if (Opts.gwActive) inb.put(JSONObject().put("type", "socks").put("tag", "udpgw-in").put("listen", "127.0.0.1").put("listen_port", Opts.gwIn))
    root.put("inbounds", inb)
    val main = outbound(c)
    val obs = JSONArray()
    val mtx = try { JSONObject(c.extra).optJSONObject("mt") } catch (e: Exception) { null }
    if (mtx != null && mtx.optString("from") == "xhttp" && mtx.optString("xHost").isNotBlank()) {
      val xh = mtx.optString("xHost")
      obs.put(JSONObject().put("type", "vless").put("tag", "xhttp-hop").put("server", xh).put("server_port", mtx.optString("xPort").toIntOrNull() ?: 443)
        .put("uuid", mtx.optString("xUuid"))
        .put("tls", JSONObject().put("enabled", true).put("server_name", mtx.optString("xSni").ifBlank { xh }))
        .put("transport", JSONObject().put("type", "xhttp").put("host", mtx.optString("xHdr").ifBlank { xh }).put("path", mtx.optString("xPath")).put("mode", mtx.optString("xMode").ifBlank { "auto" })))
      main.put("detour", "xhttp-hop")
    }
    if (main.optString("type") == "wireguard" || main.optString("type") == "openvpn-client") root.put("endpoints", JSONArray().put(main))
    else obs.put(main)
    obs.put(JSONObject().put("type", "direct").put("tag", "direct"))
    if (Opts.gwActive) obs.put(JSONObject().put("type", "socks").put("tag", "udp-out").put("server", "127.0.0.1").put("server_port", Opts.gwOut).put("version", "5"))
    root.put("outbounds", obs)
    val rules = JSONArray()
    if (Dnstt.ns.isNotBlank()) rules.put(JSONObject().put("ip_cidr", JSONArray().put(Dnstt.ns.substringBefore(":") + "/32")).put("action", "route").put("outbound", "direct"))
    if (Opts.gwActive) rules.put(JSONObject().put("inbound", "udpgw-in").put("action", "route").put("outbound", "proxy"))
    rules.put(JSONObject().put("action", "sniff"))
      .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns")).apply { if (Opts.blockQuic) put(JSONObject().put("network", "udp").put("port", 443).put("action", "reject")) }
    if (Opts.bypassLan)
      rules.put(JSONObject().put("ip_is_private", true).put("action", "route").put("outbound", "direct"))
    if (outbound(c).optString("type") == "ssh")
      rules.put(JSONObject().put("network", "udp").put("port", 443).put("action", "reject"))
    if (Opts.gwActive)
      rules.put(JSONObject().put("network", "udp").put("action", "route").put("outbound", "udp-out"))
    root.put("route", JSONObject()
      .put("rules", rules)
      .put("auto_detect_interface", true).put("default_domain_resolver", "local").put("final", "proxy"))
    return root.toString()
  }
}
