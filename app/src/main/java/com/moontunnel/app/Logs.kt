package com.moontunnel.app
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.io.File
import java.io.RandomAccessFile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object AppLog {
  private val main = Handler(Looper.getMainLooper())
  val lines = mutableStateListOf<String>()
  @Volatile var boxPath: String = ""

  @Suppress("DEPRECATION")
  fun header(ctx: android.content.Context) {
    try {
      val pi = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
      val code = if (android.os.Build.VERSION.SDK_INT >= 28) pi.longVersionCode else pi.versionCode.toLong()
      var net = "Unknown"
      var op = ""
      try {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        net = when {
          caps == null -> "None"
          caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
          caps.hasTransport(android.net.NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data"
          else -> "Other"
        }
        op = ctx.getSystemService(android.telephony.TelephonyManager::class.java).networkOperatorName ?: ""
      } catch (e: Exception) {}
      add("App Version: " + pi.versionName + " (Build " + code + ")")
    } catch (e: Exception) {}
  }

  fun add(s: String) {if (s.contains("endpoint not connected") || s.contains("context canceled")) return
    
    val t = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
    main.post { lines.add(t + " " + s); while (lines.size > 300) lines.removeAt(0) }
  }

  fun clear() { main.post { lines.clear() }; try { if (boxPath.isNotEmpty()) File(boxPath).writeText("") } catch (e: Exception) {} }

  fun readBox(): String {
    return try {
      val f = File(boxPath)
      if (boxPath.isEmpty() || !f.exists()) return ""
      RandomAccessFile(f, "r").use { r ->
        val n = minOf(r.length(), 20000L).toInt()
        r.seek(r.length() - n)
        val b = ByteArray(n); r.readFully(b)
        String(b).lines().filter { l -> listOf("endpoint is not ready yet","failed to search process","pre-match","hijack-dns","inbound DNS packet","dns: exchange","sniffed packet","router: match","inbound connection","outbound connection to 1.1.1.1").none { l.contains(it) } }.takeLast(150).joinToString("\n")
      }
    } catch (e: Exception) { "" }
  }
}

@Composable
fun LogScreen() {
  val ctx = LocalContext.current
  var box by remember { mutableStateOf("") }
  LaunchedEffect(Unit) { while (true) { box = AppLog.readBox(); delay(2000) } }
  val text = (AppLog.lines.filter(::visible).toList() + (if (box.isNotEmpty()) listOf("", "--- sing-box ---") + box.lines() else emptyList<String>())).joinToString("\n")
  Column(Modifier.fillMaxSize().statusBarsPadding().padding(16.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Text("Logs", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
      TextButton({
        val cm = ctx.getSystemService(ClipboardManager::class.java)
        cm.setPrimaryClip(ClipData.newPlainText("logs", text))
        Toast.makeText(ctx, "Logs copied", Toast.LENGTH_SHORT).show()
      }) { Text("Copy") }
      TextButton({ AppLog.clear(); box = "" }) { Text("Clear") }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
      SelectionContainer {
        val light = C.bg1.luminance() > 0.5f
        val styled = buildAnnotatedString {
          text.lines().forEachIndexed { i, l ->
            if (i > 0) append(System.lineSeparator())
            val c = logColor(l, light)
            if (c != null) { withStyle(SpanStyle(color = c)) { append(l) } } else { append(l) }
          }
        }
        Text(styled, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, color = C.text)
      }
    }
  }
}

private fun visible(l: String): Boolean =
  !Regex("^(INFO|DEBUG|WARN|ERROR|FATAL) \\[").containsMatchIn(l) &&
  !l.contains("endpoint not connected") && !l.contains("context canceled")

private fun logColor(l: String, light: Boolean): Color? {
  val s = l.lowercase()
  val red = if (light) Color(0xFFC62828) else Color(0xFFFF5252)
  val green = if (light) Color(0xFF1B7F3B) else Color(0xFF4ADE80)
  val yellow = if (light) Color(0xFFB26A00) else Color(0xFFFFD54F)
  return when {
    Regex("error|exception|fail|fatal|denied|refused|panic|timeout").containsMatchIn(s) -> red
    s.contains("debug") -> yellow
    s.contains("connected") && !s.contains("disconnected") && !s.contains("not connected") -> green
    else -> null
  }
}
