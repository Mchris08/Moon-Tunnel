package com.moontunnel.app
import org.json.JSONArray
import org.json.JSONObject

object SingConfig {
  private val types = mapOf(
    "ss" to "shadowsocks", "shadowsocks" to "shadowsocks", "vless" to "vless", "vmess" to "vmess",
    "trojan" to "trojan", "hysteria2" to "hysteria2", "hy2" to "hysteria2", "hysteria" to "hysteria",
    "tuic" to "tuic", "wireguard" to "wireguard", "wg" to "wireguard", "ssh" to "ssh",
    "shadowtls" to "shadowtls", "anytls" to "anytls", "socks" to "socks", "http" to "http")

  fun outbound(c: Config): JSONObject {
    val ob = if (c.extra.isNotBlank()) JSONObject(c.extra) else JSONObject()
    ob.remove("mt")
    val type = ob.optString("type").ifEmpty { types[c.protocol.lowercase()] ?: c.protocol.lowercase() }
    ob.put("type", type).put("tag", "proxy")
    if (!ob.has("server") && c.host.isNotBlank()) ob.put("server", c.host)
    if (!ob.has("server_port") && c.port > 0) ob.put("server_port", c.port)
    val tls = ob.optJSONObject("tls")
    if (tls != null && c.sni.isNotBlank() && !tls.has("server_name")) tls.put("server_name", c.sni)
    return ob
  }

  fun build(c: Config, logPath: String? = null): String {
    val root = JSONObject()
    val lg = JSONObject().put("level", "info")
    if (logPath != null) lg.put("output", logPath)
    root.put("log", lg)
    root.put("dns", JSONObject().put("servers", JSONArray()
      .put(JSONObject().put("type", "local").put("tag", "local"))
      .put(JSONObject().put("type", "https").put("tag", "remote").put("server", c.dns).put("detour", "proxy")))
      .put("final", "remote"))
    val tun = JSONObject().put("type", "tun").put("tag", "tun-in")
      .put("address", JSONArray().put("172.19.0.1/30")).put("auto_route", true).put("stack", "gvisor")
    if (Opts.mtu > 0) tun.put("mtu", Opts.mtu)
    root.put("inbounds", JSONArray().put(tun))
    root.put("outbounds", JSONArray().put(outbound(c))
      .put(JSONObject().put("type", "direct").put("tag", "direct")))
    val rules = JSONArray()
      .put(JSONObject().put("action", "sniff"))
      .put(JSONObject().put("protocol", "dns").put("action", "hijack-dns"))
    if (Opts.bypassLan)
      rules.put(JSONObject().put("ip_is_private", true).put("action", "route").put("outbound", "direct"))
    if (outbound(c).optString("type") == "ssh")
      rules.put(JSONObject().put("network", "udp").put("port", 443).put("action", "reject"))
    root.put("route", JSONObject()
      .put("rules", rules)
      .put("auto_detect_interface", true).put("default_domain_resolver", "local").put("final", "proxy"))
    return root.toString()
  }
}
