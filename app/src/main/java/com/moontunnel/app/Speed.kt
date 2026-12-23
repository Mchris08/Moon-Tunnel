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
  var td by remember { mutableStateOf(0L) }
  var tu by remember { mutableStateOf(0L) }
  LaunchedEffect(Unit) {
    val uid = Process.myUid()
    var lr = TrafficStats.getUidRxBytes(uid)
    var lt = TrafficStats.getUidTxBytes(uid)
    val br = lr
    val bt = lt
    while (true) {
      delay(1000)
      val r = TrafficStats.getUidRxBytes(uid)
      val t = TrafficStats.getUidTxBytes(uid)
      if (r >= 0 && lr >= 0) down = maxOf(0L, r - lr)
      if (r >= 0 && br >= 0) td = maxOf(0L, r - br)
      if (t >= 0 && lt >= 0) up = maxOf(0L, t - lt)
      if (t >= 0 && bt >= 0) tu = maxOf(0L, t - bt)
      lr = r
      lt = t
    }
  }
  Card2 {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Column(Modifier.weight(1f)) {
        Text("\u2193 Download", color = C.sub, fontSize = 13.sp)
        Text(rate(down), fontSize = 18.sp, fontWeight = FontWeight.Bold)
      }
      Column(Modifier.weight(1f)) {
        Text("\u2191 Upload", color = C.sub, fontSize = 13.sp)
        Text(rate(up), fontSize = 18.sp, fontWeight = FontWeight.Bold)
      }
      Column(Modifier.weight(1f)) {
        Text("Total used", color = C.sub, fontSize = 13.sp)
        Text(size(Usage.total(androidx.compose.ui.platform.LocalContext.current) + (td + tu) * 0L), fontSize = 18.sp, fontWeight = FontWeight.Bold)
      }
    }
  }
}

private fun size(b: Long): String = when {
  b >= 1073741824L -> String.format("%.2f GB", b / 1073741824.0)
  b >= 1048576L -> String.format("%.1f MB", b / 1048576.0)
  b >= 1024L -> String.format("%.0f KB", b / 1024.0)
  else -> b.toString() + " B"
}
