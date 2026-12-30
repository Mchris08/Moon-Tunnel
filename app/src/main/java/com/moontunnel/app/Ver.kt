package com.moontunnel.app

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalUriHandler

object Ver {
  private fun parse(s: String) = s.trim().removePrefix("v").removePrefix("V").split('.').map { it.takeWhile { c -> c.isDigit() }.toIntOrNull() ?: 0 }
  fun lt(a: String, b: String): Boolean {
    if (b.isBlank()) return false
    val x = parse(a); val y = parse(b)
    for (i in 0 until maxOf(x.size, y.size)) {
      val p = x.getOrElse(i) { 0 }; val q = y.getOrElse(i) { 0 }
      if (p != q) return p < q
    }
    return false
  }
}

@Composable
fun UpdatePrompt(ready: Boolean) {
  var dismissed by remember { mutableStateOf(false) }
  val uri = LocalUriHandler.current
  val latest = Remote.latestName.value
  val forced = BuildConfig.VERSION_CODE < Remote.minVersion.intValue || Ver.lt(BuildConfig.VERSION_NAME, Remote.minName.value)
  if (!ready || dismissed || forced || !Ver.lt(BuildConfig.VERSION_NAME, latest)) return
  AlertDialog(
    onDismissRequest = { dismissed = true },
    title = { Text("Update available") },
    text = { Text("Version " + latest + " is available." + (if (Remote.notes.value.isNotBlank()) "\n\n" + Remote.notes.value else "")) },
    confirmButton = { TextButton({ if (Remote.updateUrl.value.isNotBlank()) uri.openUri(Remote.updateUrl.value); dismissed = true }) { Text("Update") } },
    dismissButton = { TextButton({ dismissed = true }) { Text("Later") } }
  )
}
