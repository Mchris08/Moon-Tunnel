package com.moontunnel.app
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun Card2(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
  Column(modifier.fillMaxWidth().background(C.card, RoundedCornerShape(20.dp)).padding(16.dp), content = content)
}

@Composable
fun HomeScreen(connected: Boolean, remaining: Long, server: Config, errors: List<String>,
               onToggle: () -> Unit, onAddTime: () -> Unit, onServers: () -> Unit) {
  val ctx = LocalContext.current
  val inf = rememberInfiniteTransition(label = "pulse")
  val pulse by inf.animateFloat(1f, 1.22f, infiniteRepeatable(tween(1300), RepeatMode.Reverse), label = "s")
  val c1 = if (connected) C.teal else C.accent
  val c2 = if (connected) Color(0xFF00916F) else Color(0xFF4B3FD1)
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
    item {
      Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.NightsStay, null, tint = C.accent, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(8.dp))
        Text("Moon Tunnel", fontSize = 22.sp, fontWeight = FontWeight.Bold)
      }
    }
    item {
      Card2 {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Timer, null, tint = C.teal)
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text("Time left", color = C.sub, fontSize = 13.sp)
            Text(fmt(remaining), fontSize = 28.sp, fontWeight = FontWeight.Bold)
          }
          FilledTonalButton(onAddTime, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.PlayCircle, null); Spacer(Modifier.width(6.dp)); Text("+30 min")
          }
        }
      }
    }
    item {
      Box(Modifier.padding(vertical = 12.dp).size(230.dp), Alignment.Center) {
        if (connected) Box(Modifier.size(200.dp).scale(pulse).background(c1.copy(alpha = 0.15f), CircleShape))
        Box(Modifier.size(170.dp).clip(CircleShape)
          .background(Brush.verticalGradient(listOf(c1, c2))).clickable { onToggle() }, Alignment.Center) {
          Icon(Icons.Filled.PowerSettingsNew, null, Modifier.size(78.dp), tint = Color.White)
        }
      }
    }
    item {
      Text(if (connected) "Connected" else "Tap to connect", fontSize = 22.sp, fontWeight = FontWeight.SemiBold,
        color = if (connected) C.teal else C.text)
    }
    item {
      Card2(Modifier.clickable { onServers() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(44.dp).background(C.accent.copy(alpha = 0.2f), CircleShape), Alignment.Center) {
            Icon(Icons.Filled.Public, null, tint = C.accent) }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(server.name, fontWeight = FontWeight.SemiBold)
            Text(server.protocol, color = C.sub, fontSize = 13.sp)
          }
          Icon(Icons.Filled.ChevronRight, null, tint = C.sub)
        }
      }
    }
    if (errors.isNotEmpty()) item {
      Column(Modifier.fillMaxWidth().background(C.red.copy(alpha = 0.12f), RoundedCornerShape(16.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Warning, null, tint = C.red); Spacer(Modifier.width(8.dp))
          Text("Error log", color = C.red, fontWeight = FontWeight.Bold)
        }
        errors.forEach { Text("- $it", color = C.red, fontSize = 14.sp, modifier = Modifier.padding(top = 6.dp)) }
      }
    }
    item { SocialRow() }
  }
}

val socials = listOf(
  Triple("Telegram", Icons.Filled.Share, "https://t.me/yourchannel"),
  Triple("WhatsApp", Icons.Filled.Call, "https://wa.me/0000000000"),
  Triple("YouTube", Icons.Filled.PlayCircle, "https://youtube.com/@yourchannel"),
  Triple("Facebook", Icons.Filled.Language, "https://facebook.com/yourpage"))

@Composable
fun SocialRow() {
  val ctx = LocalContext.current
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
    socials.forEach { (name, icon, url) ->
      Column(Modifier.clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).background(C.card, CircleShape), Alignment.Center) { Icon(icon, null, tint = C.accent) }
        Text(name, color = C.sub, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
      }
    }
  }
}

@Composable
fun ServersScreen(selected: Int, onSelect: (Int) -> Unit) {
  Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
    Text("Servers", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      itemsIndexed(servers) { i, s ->
        val sel = i == selected
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
          .background(if (sel) C.accent.copy(alpha = 0.25f) else C.card).clickable { onSelect(i) }.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(42.dp).background(C.bg2, CircleShape), Alignment.Center) { Icon(Icons.Filled.Dns, null, tint = C.teal) }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(s.name, fontWeight = FontWeight.SemiBold)
            Text(s.protocol + " : " + s.port, color = C.sub, fontSize = 13.sp)
          }
          if (sel) Icon(Icons.Filled.CheckCircle, null, tint = C.teal)
        }
      }
    }
  }
}

@Composable
private fun ToggleRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
  Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.SemiBold); Text(sub, color = C.sub, fontSize = 13.sp) }
    Switch(value, onChange, colors = SwitchDefaults.colors(checkedTrackColor = C.accent))
  }
}

@Composable
fun SettingsScreen(mobileOnly: Boolean, rootMode: Boolean, onMobile: (Boolean) -> Unit, onRoot: (Boolean) -> Unit) {
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)) {
    item { Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    item {
      Card2 {
        ToggleRow("Mobile data only", "Refuse to connect on Wi-Fi", mobileOnly, onMobile)
        HorizontalDivider(color = C.sub.copy(alpha = 0.2f))
        ToggleRow("Rooted device mode", "Use configs that need root access", rootMode, onRoot)
      }
    }
    item { Card2 {
      Text("Security", fontWeight = FontWeight.SemiBold)
      Text("Moon Tunnel will not start while packet-capture apps or another VPN are active.", color = C.sub, fontSize = 13.sp)
    } }
    item { Text("Follow us", color = C.sub) }
    item { SocialRow() }
    item { Text("Moon Tunnel v1.1", color = C.sub, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
  }
}
