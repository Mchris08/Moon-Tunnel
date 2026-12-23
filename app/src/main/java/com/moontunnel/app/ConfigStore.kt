package com.moontunnel.app
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object ConfigStore {
  private fun raw(p: SharedPreferences): JSONArray =
    try { JSONArray(p.getString("imported", "[]")) } catch (e: Exception) { JSONArray() }

  fun toConfig(j: JSONObject): Config {
    val rp = j.optString("rootPolicy", "any")
    return Config(name = j.optString("name", "Config"), protocol = j.optString("protocol"),
      host = j.optString("host"), port = j.optInt("port", 443), sni = j.optString("sni"),
      payload = j.optString("payload"), dns = j.optString("dns", "1.1.1.1"),
      requireRoot = rp == "require", mobileDataOnly = j.optBoolean("mobileOnly"),
      extra = j.optString("extra"), blockRoot = rp == "block",
      blockSniffers = j.optBoolean("blockSniffers", true), blockVpn = j.optBoolean("blockVpn", false),
      expires = j.optLong("expires", 0L), hideDetails = j.optBoolean("hideDetails"), imported = true,
      locked = j.optBoolean("locked", false), hwid = j.optString("hwid"), message = j.optString("message"))
  }

  fun toJson(c: Config): JSONObject = JSONObject().put("name", c.name).put("protocol", c.protocol)
    .put("host", c.host).put("port", c.port).put("sni", c.sni).put("payload", c.payload)
    .put("dns", c.dns).put("extra", c.extra)

  fun load(p: SharedPreferences): List<Config> {
    val a = raw(p)
    return (0 until a.length()).map { toConfig(a.getJSONObject(it)) }
  }

  fun add(p: SharedPreferences, j: JSONObject) {
    val a = raw(p); a.put(j)
    p.edit().putString("imported", a.toString()).apply()
  }

  fun replace(p: SharedPreferences, idx: Int, j: JSONObject) {
    val a = raw(p)
    if (idx in 0 until a.length()) a.put(idx, j)
    p.edit().putString("imported", a.toString()).apply()
  }

  fun remove(p: SharedPreferences, idx: Int) {
    val a = raw(p); val n = JSONArray()
    for (i in 0 until a.length()) if (i != idx) n.put(a.get(i))
    p.edit().putString("imported", n.toString()).apply()
  }
}
