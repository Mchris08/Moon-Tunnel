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
    "com.emanuelef.remote_capture" to "PCAPdroid",
    "eu.faircode.netguard" to "NetGuard",
    "com.evbadroid.wicap" to "WiCap")

  fun check(ctx: Context, cfg: Config): List<String> {
    val errors = mutableListOf<String>()
    blocked.forEach { (pkg, name) ->
      try { ctx.packageManager.getPackageInfo(pkg, 0)
        errors += "Detected $name ($pkg). Stop or uninstall it, then try again."
      } catch (_: Exception) {}
    }
    val cm = ctx.getSystemService(ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true)
      errors += "Another VPN is active. Turn it off first."
    if (cfg.mobileDataOnly && caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) != true)
      errors += "This config works on mobile data only. Turn off Wi-Fi."
    if (cfg.requireRoot && !isRooted()) errors += "This config requires a rooted device."
    if (android.os.Debug.isDebuggerConnected()) errors += "Debugger detected."
    return errors
  }

  private fun isRooted() = listOf("/system/bin/su","/system/xbin/su","/sbin/su","/su/bin/su")
    .any { File(it).exists() }
}
