package com.moontunnel.app
import android.app.*
import android.content.Intent
import android.net.VpnService
import android.os.*
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf

object VpnState {
  val connected = mutableStateOf(false)
  val expiry = mutableLongStateOf(0L)
  val error = mutableStateOf("")
  val connecting = mutableStateOf(false)
}

class TunnelService : VpnService() {
  private val handler = Handler(Looper.getMainLooper())
  @Volatile private var gen = 0

  fun newBuilder(): VpnService.Builder = Builder()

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
    VpnState.error.value = ""
    VpnState.connecting.value = true
    val my = ++gen
    AppLog.add("connecting...")
    Thread {
      try {
        Engine.start(this, cfg)
        handler.post {
          if (my != gen) return@post
          VpnState.connecting.value = false
          VpnState.expiry.longValue = expiry
          VpnState.connected.value = true
          handler.postDelayed({ shutdown() }, ms)
        }
      } catch (e: Throwable) {
        Log.e("MoonTunnel", "engine start failed", e)
        val msg = e.message ?: e.toString()
        AppLog.add("ERROR: " + msg)
        handler.post {
          if (my != gen) return@post
          VpnState.error.value = msg
          Toast.makeText(this, "Connect failed: " + msg, Toast.LENGTH_LONG).show()
          shutdown()
        }
      }
    }.start()
    return START_NOT_STICKY
  }

  private fun shutdown() {
    gen++
    VpnState.connecting.value = false
    AppLog.add("disconnected")
    handler.removeCallbacksAndMessages(null)
    VpnState.connected.value = false
    VpnState.expiry.longValue = 0L
    Thread { try { Engine.stop() } catch (e: Throwable) {} }.start()
    stopForeground(STOP_FOREGROUND_REMOVE); stopSelf()
  }

  private fun notif(): Notification {
    val ch = "moon"
    getSystemService(NotificationManager::class.java)
      .createNotificationChannel(NotificationChannel(ch, "Moon Tunnel", NotificationManager.IMPORTANCE_LOW))
    return Notification.Builder(this, ch).setContentTitle("Moon Tunnel")
      .setSmallIcon(android.R.drawable.ic_lock_lock).build()
  }
  override fun onRevoke() { AppLog.add("another VPN took over"); shutdown() }

  override fun onDestroy() {
    if (VpnState.connected.value || VpnState.connecting.value) Thread { try { Engine.stop() } catch (e: Throwable) {} }.start()
    VpnState.connected.value = false
    VpnState.connecting.value = false
    VpnState.expiry.longValue = 0L
    super.onDestroy()
  }
}
