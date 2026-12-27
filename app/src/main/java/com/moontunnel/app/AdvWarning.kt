package com.moontunnel.app
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun AdvWarning() {
  Surface(color = C.red.copy(alpha = 0.14f), shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)) {
    Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Icon(Icons.Filled.Warning, null, tint = C.red)
      Spacer(Modifier.width(10.dp))
      Column {
        Text("Advanced settings", color = C.red, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text("Do not change these unless you know what you are doing. Wrong values can stop the VPN from connecting.", color = C.red, fontSize = 12.sp)
      }
    }
  }
}
