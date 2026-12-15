package com.moontunnel.app
import android.app.*
import android.content.Intent
import android.net.VpnService
import android.os.*
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf

object VpnState {
  val connected = mutableStateOf(false)
  val expiry = mutableLongStateOf(0L)
}

class TunnelService : VpnService() {
  private var tun: ParcelFileDescriptor? = null
  private val handler = Handler(Looper.getMainLooper())

  override fun onStartCommand(i: Intent?, f: Int, id: Int): Int {
    if (i == null || i.action == "STOP") { shutdown(); return START_NOT_STICKY }
    val expiry = i.getLongExtra("expiry", 0)
    val ms = expiry - System.currentTimeMillis()
    if (i.action == "EXTEND") {
      if (VpnState.connected.value && ms > 0) {
        VpnState.expiry.longValue = expiry
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ shutdown() }, ms)
      }
      return START_NOT_STICKY
    }
    val cfg = Config(i.getStringExtra("name") ?: "Server", i.getStringExtra("protocol") ?: "vless",
      i.getStringExtra("host") ?: "", i.getIntExtra("port", 443),
      i.getStringExtra("sni") ?: "", i.getStringExtra("payload") ?: "",
      dns = i.getStringExtra("dns") ?: "1.1.1.1", extra = i.getStringExtra("extra") ?: "")
    if (ms <= 0) { shutdown(); return START_NOT_STICKY }
    startForeground(1, notif())
    tun = Builder().setSession("Moon Tunnel").addAddress("10.8.0.2", 32)
      .addRoute("0.0.0.0", 0).addDnsServer(cfg.dns).setMtu(1500).establish()
    if (tun == null) { shutdown(); return START_NOT_STICKY }
    Engine.start(tun!!.fd, cfg)
    VpnState.expiry.longValue = expiry
    VpnState.connected.value = true
    handler.postDelayed({ shutdown() }, ms)
    return START_NOT_STICKY
  }

  private fun shutdown() {
    handler.removeCallbacksAndMessages(null)
    VpnState.connected.value = false
    VpnState.expiry.longValue = 0L
    Engine.stop(); tun?.close(); tun = null
    stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
  }

  private fun notif(): Notification {
    val ch = "moon"
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel(ch, "Moon Tunnel", NotificationManager.IMPORTANCE_LOW))
    return Notification.Builder(this, ch).setContentTitle("Moon Tunnel connected")
      .setSmallIcon(android.R.drawable.ic_lock_lock).build()
  }
  override fun onRevoke() = shutdown()
}
