package com.moontunnel.app
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject

object ConfigStore {
  private fun raw(p: SharedPreferences): JSONArray =
    try { JSONArray(p.getString("imported", "[]")) } catch (e: Exception) { JSONArray() }

  fun toConfig(j: JSONObject): Config {
    val rp = j.optString("rootPolicy", "any")
    return Config(j.optString("name", "Config"), j.optString("protocol"), j.optString("host"),
      j.optInt("port", 443), j.optString("sni"), j.optString("payload"), j.optString("dns", "1.1.1.1"),
      rp == "require", j.optBoolean("mobileOnly"), j.optString("extra"), rp == "block",
      j.optBoolean("blockSniffers", true), j.optBoolean("blockVpn", false),
      j.optLong("expires", 0L), j.optBoolean("hideDetails"), true)
  }

  fun load(p: SharedPreferences): List<Config> {
    val a = raw(p)
    return (0 until a.length()).map { toConfig(a.getJSONObject(it)) }
  }

  fun add(p: SharedPreferences, j: JSONObject) {
    val a = raw(p); a.put(j)
    p.edit().putString("imported", a.toString()).apply()
  }

  fun remove(p: SharedPreferences, idx: Int) {
    val a = raw(p); val n = JSONArray()
    for (i in 0 until a.length()) if (i != idx) n.put(a.get(i))
    p.edit().putString("imported", n.toString()).apply()
  }
}
