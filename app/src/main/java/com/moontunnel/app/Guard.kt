package com.moontunnel.app
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.io.File

object Guard {
  private val blocked = mapOf(
    "app.greyshirts.sslcapture" to "Packet Capture",
    "com.minhui.networkcapture" to "Network Capture",
    "com.guoshi.httpcanary" to "HttpCanary",
    "com.guoshi.httpcanary.premium" to "HttpCanary Premium",
    "com.emanuelef.remote_capture" to "PCAPdroid",
    "eu.faircode.netguard" to "NetGuard",
    "com.evbadroid.wicap" to "WiCap",
    "com.network.proxy" to "ProxyPin",
    "com.reqable.android" to "Reqable",
    "tech.httptoolkit.android.v1" to "HTTP Toolkit")

  fun check(ctx: Context, cfg: Config, deviceId: String): List<String> {
    val errors = mutableListOf<String>()
    if (cfg.hwid.isNotBlank() && !cfg.hwid.trim().equals(deviceId.take(12), true)) errors += "This config is locked to another device."
    if (cfg.expires > 0 && System.currentTimeMillis() > cfg.expires) errors += "This config has expired."
    if (cfg.blockSniffers) {
      blocked.forEach { (pkg, name) ->
        try { ctx.packageManager.getPackageInfo(pkg, 0)
          errors += "Anti-sniffing: detected $name. Stop or uninstall it, then try again."
        } catch (_: Exception) {}
      }
    }
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    if (cfg.blockSniffers) {
      val hp = try { cm.getLinkProperties(cm.activeNetwork)?.httpProxy } catch (e: Exception) { null }
      val gp = try { android.provider.Settings.Global.getString(ctx.contentResolver, "http_proxy") } catch (e: Exception) { null }
      if (hp != null || (!gp.isNullOrBlank() && gp != ":0")) errors += "Anti-sniffing: a proxy is set on this device. Remove it and try again."
    }
    if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true)
      errors += "Another VPN is active. Turn it off first."
    if (cfg.mobileDataOnly && caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) != true)
      errors += "This config works on mobile data only. Turn off Wi-Fi."
    val rooted = isRooted()
    if (cfg.requireRoot && !rooted) errors += "This config requires a rooted device."
    if (cfg.blockRoot && rooted) errors += "This config does not work on rooted devices."
    if (cfg.blockSniffers && android.os.Debug.isDebuggerConnected()) errors += "Anti-sniffing: debugger detected."
    return errors
  }

  private fun isRooted() = listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/su/bin/su", "/system/app/Superuser.apk")
    .any { File(it).exists() }
}
