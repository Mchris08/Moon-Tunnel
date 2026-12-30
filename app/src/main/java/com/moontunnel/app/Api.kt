package com.moontunnel.app
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Response
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.IOException
import kotlin.coroutines.resume
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object Remote {
  val servers = mutableStateListOf<Config>()
  val socials = mutableStateMapOf<String, String>()
  val socialLinks = androidx.compose.runtime.mutableStateListOf<SocialLink>()
  val announcement = mutableStateOf("")
  val maintenance = mutableStateOf(false)
  val minVersion = mutableIntStateOf(1)
  val updateUrl = mutableStateOf("")
  val minName = mutableStateOf("")
  val latestName = mutableStateOf("")
  val notes = mutableStateOf("")

  fun parse(text: String) {
    val j = JSONObject(text)
    val s = j.getJSONObject("settings")
    val arr = j.getJSONArray("servers")
    val list = (0 until arr.length()).map {
      val o = arr.getJSONObject(it)
      Config(o.optString("name"), o.optString("protocol"), o.optString("host"), o.optInt("port", 443),
        o.optString("sni"), o.optString("payload"), o.optString("dns", "1.1.1.1"),
        o.optBoolean("require_root"), o.optBoolean("mobile_only"), o.optString("extra"))
    }
    servers.clear(); servers.addAll(list)
    socials.clear()
    val so = s.optJSONObject("socials")
    if (so != null) so.keys().forEach { socials[it] = so.optString(it) }
    socialLinks.clear()
    val sl = s.optJSONArray("social_links")
    if (sl != null) for (i in 0 until sl.length()) { val o = sl.optJSONObject(i) ?: continue; val u = o.optString("url"); if (u.isNotBlank()) socialLinks.add(SocialLink(o.optString("platform"), o.optString("label"), u)) }
    if (socialLinks.isEmpty()) socials.forEach { (k, v) -> if (v.isNotBlank()) socialLinks.add(SocialLink(k, "", v)) }
    announcement.value = s.optString("announcement")
    maintenance.value = s.optBoolean("maintenance")
    minVersion.intValue = s.optInt("min_version", 1)
    updateUrl.value = s.optString("update_url")
    minName.value = s.optString("min_version_name")
    latestName.value = s.optString("latest_version_name")
    notes.value = s.optString("update_notes")
  }
}

object Api {
  const val BASE = "https://moon-tunnel.onrender.com"
  private val client = OkHttpClient.Builder()
    .connectTimeout(20, TimeUnit.SECONDS).readTimeout(75, TimeUnit.SECONDS).build()

  suspend fun post(path: String, body: JSONObject): JSONObject {
    val req = Request.Builder().url(BASE + path)
      .post(body.toString().toRequestBody("application/json".toMediaType())).build()
    val call = client.newCall(req)
    return suspendCancellableCoroutine { c ->
      c.invokeOnCancellation { call.cancel() }
      call.enqueue(object : Callback {
        override fun onFailure(call: Call, e: IOException) {
          AppLog.add("api " + path + " failed: " + e.javaClass.simpleName + " " + (e.message ?: ""))
          if (c.isActive) c.resume(JSONObject().put("http", 0))
        }
        override fun onResponse(call: Call, response: Response) {
          val o = response.use { r ->
            val j = try { JSONObject(r.body?.string() ?: "{}") } catch (e: Exception) { JSONObject() }
            j.put("http", r.code)
            j
          }
          AppLog.add("api " + path + " -> " + o.optInt("http"))
          if (c.isActive) c.resume(o)
        }
      })
    }
  }

  suspend fun getConfig(): String? = withContext(Dispatchers.IO) {
    try {
      client.newCall(Request.Builder().url("$BASE/api/config").build()).execute().use { r ->
        if (r.isSuccessful) r.body?.string() else null
      }
    } catch (e: Exception) { null }
  }
}
