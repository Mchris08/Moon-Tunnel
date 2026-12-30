package com.moontunnel.app
import android.content.Context
import android.net.TrafficStats

object Usage {
  private var last = -1L

  @Synchronized fun reset() { last = -1L }

  fun clear(ctx: Context) {
    ctx.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE).edit().putLong("total", 0L).apply()
    reset()
  }

  @Synchronized fun poll(ctx: Context) {
    val uid = android.os.Process.myUid()
    val rx = TrafficStats.getUidRxBytes(uid)
    val tx = TrafficStats.getUidTxBytes(uid)
    if (rx < 0 || tx < 0) return
    val now = rx + tx
    if (last < 0 || now < last) { last = now; return }
    val d = now - last
    last = now
    if (d > 0) {
      val p = ctx.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE)
      p.edit().putLong("total", p.getLong("total", 0L) + d).apply()
    }
  }

  fun total(ctx: Context): Long =
    ctx.applicationContext.getSharedPreferences("usage", Context.MODE_PRIVATE).getLong("total", 0L)

  fun fmt(b: Long): String = when {
    b >= 1073741824L -> String.format("%.2f GB", b / 1073741824.0)
    b >= 1048576L -> String.format("%.1f MB", b / 1048576.0)
    b >= 1024L -> String.format("%.0f KB", b / 1024.0)
    else -> b.toString() + " B"
  }
}
