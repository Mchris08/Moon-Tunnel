package com.moontunnel.app

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLDecoder

class LinkResult(val tunnel: Int, val name: String, val host: String, val port: Int, val sni: String = "",
                 val proto: String = "", val json: String = "", val password: String = "",
                 val method: String = "", val obfs: String = "")

object LinkImport {
  private fun dec(s: String) = try { URLDecoder.decode(s, "UTF-8") } catch (e: Exception) { s }
  private fun b64(s: String): String? = try {
    String(Base64.decode(s.trim().replace('-', '+').replace('_', '/'), Base64.DEFAULT))
  } catch (e: Exception) { null }

  private fun hostPort(s: String): Pair<String, Int>? {
    val i = s.lastIndexOf(':')
    if (i < 0) return null
    val p = s.substring(i + 1).trimEnd('/').toIntOrNull() ?: return null
    return Pair(s.substring(0, i).trim('[', ']'), p)
  }

  private fun transport(q: Map<String, String>): JSONObject? {
    val host = q["host"] ?: ""
    val path = q["path"] ?: ""
    return when ((q["type"] ?: "tcp").lowercase()) {
      "ws" -> JSONObject().put("type", "ws").put("path", path.ifEmpty { "/" }).also { if (host.isNotEmpty()) it.put("headers", JSONObject().put("Host", host)) }
      "grpc" -> JSONObject().put("type", "grpc").put("service_name", q["serviceName"] ?: path)
      "httpupgrade" -> JSONObject().put("type", "httpupgrade").put("path", path.ifEmpty { "/" }).also { if (host.isNotEmpty()) it.put("host", host) }
      "http", "h2" -> JSONObject().put("type", "http").put("path", path.ifEmpty { "/" }).also { if (host.isNotEmpty()) it.put("host", JSONArray().put(host)) }
      else -> null
    }
  }

  private fun tlsOf(q: Map<String, String>, sni: String, force: Boolean): JSONObject? {
    val sec = (q["security"] ?: "").lowercase()
    if (sec != "tls" && sec != "reality" && !force) return null
    val t = JSONObject().put("enabled", true)
    if (sni.isNotEmpty()) t.put("server_name", sni)
    if (q["allowInsecure"] == "1" || q["insecure"] == "1") t.put("insecure", true)
    q["alpn"]?.takeIf { it.isNotEmpty() }?.let { a -> t.put("alpn", JSONArray(a.split(",").map { it.trim() })) }
    val fp = q["fp"] ?: ""
    if (sec == "reality") {
      t.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp.ifEmpty { "chrome" }))
      t.put("reality", JSONObject().put("enabled", true).put("public_key", q["pbk"] ?: "").put("short_id", q["sid"] ?: ""))
    } else if (fp.isNotEmpty()) t.put("utls", JSONObject().put("enabled", true).put("fingerprint", fp))
    return t
  }

  private fun vmess(rest: String, name: String): LinkResult? {
    val d = b64(rest.trim()) ?: return null
    val o = try { JSONObject(d) } catch (e: Exception) { return null }
    val host = o.optString("add")
    val port = o.optString("port").toIntOrNull() ?: return null
    val sni = o.optString("sni").ifEmpty { o.optString("host") }
    val q = HashMap<String, String>()
    q["type"] = o.optString("net", "tcp"); q["host"] = o.optString("host"); q["path"] = o.optString("path")
    q["security"] = if (o.optString("tls") == "tls") "tls" else ""
    o.optString("alpn").takeIf { it.isNotEmpty() }?.let { q["alpn"] = it }
    val j = JSONObject().put("uuid", o.optString("id")).put("security", o.optString("scy").ifEmpty { "auto" })
      .put("alter_id", o.optString("aid").toIntOrNull() ?: 0)
    tlsOf(q, sni, false)?.let { j.put("tls", it) }
    transport(q)?.let { j.put("transport", it) }
    return LinkResult(1, o.optString("ps").ifEmpty { name }, host, port, sni, "VMess", j.toString())
  }

  private fun ss(auth: String, name: String): LinkResult? {
    val ui: String
    val hs: String
    val at = auth.lastIndexOf('@')
    if (at >= 0) { ui = dec(auth.substring(0, at)); hs = auth.substring(at + 1) }
    else {
      val d = b64(auth) ?: return null
      val a2 = d.lastIndexOf('@')
      if (a2 < 0) return null
      ui = d.substring(0, a2); hs = d.substring(a2 + 1)
    }
    val userinfo = if (ui.contains(":")) ui else (b64(ui) ?: return null)
    val hp = hostPort(hs) ?: return null
    return LinkResult(3, name, hp.first, hp.second, method = userinfo.substringBefore(":"), password = userinfo.substringAfter(":"))
  }

  fun parse(text: String): LinkResult? {
    val t = text.trim()
    val si = t.indexOf("://")
    if (si < 0) return null
    val scheme = t.substring(0, si).lowercase()
    var rest = t.substring(si + 3)
    val name = if (rest.contains("#")) dec(rest.substringAfterLast("#")) else ""
    rest = rest.substringBefore("#")
    if (scheme == "vmess") return vmess(rest, name)
    val q = HashMap<String, String>()
    if (rest.contains("?")) rest.substringAfter("?").split("&").forEach { kv ->
      val k = kv.substringBefore("=")
      if (k.isNotEmpty()) q[k] = dec(kv.substringAfter("=", ""))
    }
    val auth = rest.substringBefore("?").trimEnd('/')
    if (scheme == "ss") return ss(auth, name)
    val at = auth.lastIndexOf('@')
    if (at < 0) return null
    val user = dec(auth.substring(0, at))
    val hp = hostPort(auth.substring(at + 1)) ?: return null
    val sni = q["sni"] ?: q["peer"] ?: ""
    return when (scheme) {
      "vless" -> {
        val j = JSONObject().put("uuid", user)
        q["flow"]?.takeIf { it.isNotEmpty() }?.let { j.put("flow", it) }
        tlsOf(q, sni, false)?.let { j.put("tls", it) }
        transport(q)?.let { j.put("transport", it) }
        LinkResult(1, name, hp.first, hp.second, sni, "VLESS", j.toString())
      }
      "trojan" -> {
        val j = JSONObject().put("password", user)
        tlsOf(q, sni, true)?.let { j.put("tls", it) }
        transport(q)?.let { j.put("transport", it) }
        LinkResult(1, name, hp.first, hp.second, sni, "Trojan", j.toString())
      }
      "hysteria2", "hy2" -> LinkResult(2, name, hp.first, hp.second, sni, password = user,
        obfs = if (q["obfs"] == "salamander") (q["obfs-password"] ?: "") else "")
      else -> null
    }
  }
}
