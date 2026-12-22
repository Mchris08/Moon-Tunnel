package com.moontunnel.app
import android.net.TrafficStats
import android.os.Process
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

private fun rate(b: Long): String = when {
  b >= 1048576L -> String.format("%.1f MB/s", b / 1048576.0)
  b >= 1024L -> String.format("%.0f KB/s", b / 1024.0)
  else -> b.toString() + " B/s"
}

@Composable
fun SpeedCard() {
  var down by remember { mutableStateOf(0L) }
  var up by remember { mutableStateOf(0L) }
  LaunchedEffect(Unit) {
    val uid = Process.myUid()
    var lr = TrafficStats.getUidRxBytes(uid)
    var lt = TrafficStats.getUidTxBytes(uid)
    while (true) {
      delay(1000)
      val r = TrafficStats.getUidRxBytes(uid)
      val t = TrafficStats.getUidTxBytes(uid)
      if (r >= 0 && lr >= 0) down = maxOf(0L, r - lr)
      if (t >= 0 && lt >= 0) up = maxOf(0L, t - lt)
      lr = r
      lt = t
    }
  }
  Card2 {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text("\u2193 Download", color = C.sub, fontSize = 13.sp)
        Text(rate(down), fontSize = 20.sp, fontWeight = FontWeight.Bold)
      }
      Column(Modifier.weight(1f)) {
        Text("\u2191 Upload", color = C.sub, fontSize = 13.sp)
        Text(rate(up), fontSize = 20.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}
