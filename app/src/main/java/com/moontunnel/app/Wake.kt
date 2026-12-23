package com.moontunnel.app
import android.content.Context
import android.os.PowerManager
object Wake {
  private var wl: PowerManager.WakeLock? = null
  fun on(c: Context, ms: Long) {
    try {
      if (wl == null) wl = (c.getSystemService(Context.POWER_SERVICE) as PowerManager).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MoonTunnel:tunnel").apply { setReferenceCounted(false) }
      wl?.acquire(ms)
    } catch (e: Throwable) {}
  }
  fun off() { try { wl?.let { if (it.isHeld) it.release() } } catch (e: Throwable) {} }
}
