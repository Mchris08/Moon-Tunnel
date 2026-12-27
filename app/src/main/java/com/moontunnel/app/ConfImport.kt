package com.moontunnel.app

import org.json.JSONArray
import org.json.JSONObject

object ConfImport {
  private fun pem(s: String): JSONArray {
    val a = s.indexOf("-----BEGIN")
    val b = s.lastIndexOf("-----END")
    var t = s
    if (a >= 0 && b >= 0) {
      val e = s.indexOf("\n", b)
      t = s.substring(a, if (e < 0) s.length else e)
    }
    val r = JSONArray()
    t.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }.forEach { r.put(it) }
    return r
  }
  private fun split(s: String) = s.split(",").map { it.trim() }.filter { it.isNotEmpty() }
  private fun net(s: String) = if (s.lowercase().startsWith("tcp")) "tcp" else "udp"

  fun hostPort(o: JSONObject): Pair<String, Int> {
    if (o.has("peers")) {
      val p = o.getJSONArray("peers").getJSONObject(0)
      return Pair(p.getString("address"), p.getInt("port"))
    }
    val s = o.getJSONArray("servers").getJSONObject(0)
    return Pair(s.getString("server"), s.getInt("server_port"))
  }

  fun wireguard(text: String): JSONObject {
    var section = ""
    val iface = HashMap<String, String>()
    val peer = HashMap<String, String>()
    for (raw in text.lines()) {
      val l = raw.substringBefore("#").trim()
      if (l.isEmpty()) continue
      if (l.startsWith("[")) { section = l.trim('[', ']').lowercase(); continue }
      val i = l.indexOf('=')
      if (i < 0) continue
      val k = l.substring(0, i).trim().lowercase()
      val v = l.substring(i + 1).trim()
      if (section == "interface") iface[k] = v
      else if (section == "peer" && !peer.containsKey(k)) peer[k] = v
    }
    val pk = iface["privatekey"] ?: throw IllegalArgumentException("WireGuard: PrivateKey is missing.")
    val addr = iface["address"] ?: throw IllegalArgumentException("WireGuard: Address is missing.")
    val pub = peer["publickey"] ?: throw IllegalArgumentException("WireGuard: peer PublicKey is missing.")
    val ep = peer["endpoint"] ?: throw IllegalArgumentException("WireGuard: peer Endpoint is missing.")
    val ci = ep.lastIndexOf(':')
    val port = if (ci < 0) null else ep.substring(ci + 1).toIntOrNull()
    if (port == null) throw IllegalArgumentException("WireGuard: Endpoint must look like host:port.")
    val h = ep.substring(0, ci).trim('[', ']')
    val addrs = JSONArray()
    split(addr).forEach { addrs.put(if (it.contains("/")) it else if (it.contains(":")) "$it/128" else "$it/32") }
    val allowed = JSONArray()
    split(peer["allowedips"] ?: "0.0.0.0/0, ::/0").forEach { allowed.put(it) }
    val pe = JSONObject().put("address", h).put("port", port).put("public_key", pub).put("allowed_ips", allowed)
    peer["presharedkey"]?.let { pe.put("pre_shared_key", it) }
    peer["persistentkeepalive"]?.trim()?.let { v -> val n = v.toIntOrNull(); if (n != null) pe.put("persistent_keepalive_interval", n) else if (Regex("[0-9]+-[0-9]+").matches(v)) pe.put("persistent_keepalive_interval", v) else Unit }
    val o = JSONObject().put("type", "wireguard").put("tag", "proxy")
      .put("address", addrs).put("private_key", pk).put("peers", JSONArray().put(pe))
    iface["mtu"]?.toIntOrNull()?.let { o.put("mtu", it) }
    listOf("jc", "jmin", "jmax", "s1", "s2", "s3", "s4").forEach { k -> iface[k]?.trim()?.toIntOrNull()?.let { o.put(k, it) } }
    (1..4).forEach { n -> iface["h" + n]?.trim()?.let { v -> if (v.isNotEmpty()) { val l = v.toLongOrNull(); if (l != null) o.put("h" + n, l) else o.put("h" + n, v) } } }
    (1..5).forEach { n -> iface["i" + n]?.trim()?.let { v -> if (v.isNotEmpty()) o.put("i" + n, v) } }
    iface["headerprotectionkey"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("header_protection_key", it) }
    iface["contentpaddingaddition"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("content_padding_addition", it) }
    iface["rekeyaftertime"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("rekey_after_time", it) }
    iface["rekeytimeout"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("rekey_timeout", it) }
    iface["rejectaftertime"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("reject_after_time", it) }
    iface["keepalivetimeout"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("keepalive_timeout", it) }
    iface["maxhandshakeattempts"]?.trim()?.takeIf { it.isNotEmpty() }?.let { o.put("max_handshake_attempts", it) }
    iface["randomtrailers"]?.trim()?.lowercase()?.let { if (it == "on" || it == "true") o.put("random_trailers", true) }
    iface["disablecookies"]?.trim()?.lowercase()?.let { if (it == "on" || it == "true") o.put("disable_cookies", true) }
    return o
  }

  fun openvpn(text: String, user: String, pass: String): JSONObject {
    val blocks = HashMap<String, String>()
    val body = ArrayList<String>()
    val sb = StringBuilder()
    var cur: String? = null
    for (raw in text.lines()) {
      val l = raw.trim()
      if (cur != null) {
        if (l.startsWith("</")) { blocks[cur] = sb.toString(); sb.setLength(0); cur = null }
        else sb.append(l).append('\n')
        continue
      }
      if (l.startsWith("<") && l.endsWith(">") && !l.startsWith("</")) { cur = l.substring(1, l.length - 1); continue }
      if (l.isEmpty() || l.startsWith("#") || l.startsWith(";")) continue
      body.add(l)
    }
    var proto = "udp"
    val remotes = ArrayList<Triple<String, Int, String?>>()
    var keyDir = ""
    var dataCiphers = ""
    var cipher = ""
    var auth = ""
    var comp = false
    var wantAuth = false
    for (l in body) {
      val t = l.split(Regex("\\s+"))
      when (t[0]) {
        "proto" -> proto = net(t.getOrElse(1) { "udp" })
        "remote" -> if (t.size >= 2) remotes.add(Triple(t[1], t.getOrNull(2)?.toIntOrNull() ?: 1194, t.getOrNull(3)?.let { net(it) }))
        "key-direction" -> keyDir = if (t.getOrNull(1) == "1") "client" else "server"
        "tls-auth" -> t.getOrNull(2)?.let { keyDir = if (it == "1") "client" else "server" }
        "data-ciphers", "ncp-ciphers" -> dataCiphers = t.getOrElse(1) { "" }
        "cipher" -> cipher = t.getOrElse(1) { "" }
        "auth" -> auth = t.getOrElse(1) { "" }
        "compress", "comp-lzo" -> comp = true
        "auth-user-pass" -> wantAuth = true
      }
    }
    if (remotes.isEmpty()) throw IllegalArgumentException("OpenVPN: no 'remote' line found.")
    val ca = blocks["ca"] ?: throw IllegalArgumentException("OpenVPN: the <ca> block must be inline in the .ovpn file.")
    if (wantAuth && user.isBlank()) throw IllegalArgumentException("This profile needs a username and password.")
    val servers = JSONArray()
    remotes.forEach { servers.put(JSONObject().put("server", it.first).put("server_port", it.second).put("network", it.third ?: proto)) }
    val tls = JSONObject().put("certificate", pem(ca))
    blocks["cert"]?.let { tls.put("client_certificate", pem(it)) }
    blocks["key"]?.let { tls.put("client_key", pem(it)) }
    for ((blk, type) in listOf("tls-auth" to "tls_auth", "tls-crypt" to "tls_crypt", "tls-crypt-v2" to "tls_crypt_v2")) {
      val k = blocks[blk] ?: continue
      val ka = JSONArray()
      pem(k).trim().lines().forEach { ka.put(it) }
      val w = JSONObject().put("type", type).put("key", ka)
      if (type == "tls_auth" && keyDir.isNotEmpty()) w.put("direction", keyDir)
      tls.put("control_wrap", w)
    }
    val o = JSONObject().put("type", "openvpn-client").put("tag", "proxy")
      .put("network", proto).put("servers", servers).put("tls", tls)
    if (user.isNotBlank()) o.put("username", user).put("password", pass)
    if (dataCiphers.isNotEmpty()) { val a = JSONArray(); dataCiphers.split(":").forEach { a.put(it) }; o.put("data_ciphers", a) }
    if (cipher.isNotEmpty()) o.put("data_ciphers_fallback", cipher)
    if (dataCiphers.isEmpty() && cipher.isNotEmpty()) {
      val a = JSONArray()
      listOf("AES-256-GCM", "AES-128-GCM", "CHACHA20-POLY1305", cipher.uppercase()).distinct().forEach { a.put(it) }
      o.put("data_ciphers", a)
    }
    if (auth.isNotEmpty()) o.put("auth", auth.uppercase())
    if (comp) o.put("allow_compression", "asym")
    return o
  }
}
