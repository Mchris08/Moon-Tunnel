package com.moontunnel.app
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.graphics.vector.ImageVector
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
fun HomeScreen(connected: Boolean, busy: Boolean, remaining: Long, server: Config, errors: List<String>,
               onToggle: () -> Unit, onAddTime: () -> Unit, onServers: () -> Unit) {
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
    if (Remote.announcement.value.isNotBlank()) item {
      Card2 { Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Filled.Info, null, tint = C.teal); Spacer(Modifier.width(10.dp))
        Text(Remote.announcement.value, fontSize = 14.sp) } }
    }
    if (Remote.maintenance.value) item {
      Text("Server maintenance in progress. Connecting is paused.", color = C.red, textAlign = TextAlign.Center)
    }
    if (connected) item {
      Card2 {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(Icons.Filled.Timer, null, tint = C.teal)
          Spacer(Modifier.width(10.dp))
          Column(Modifier.weight(1f)) {
            Text("Time left", color = C.sub, fontSize = 13.sp)
            Text(fmt(remaining), fontSize = 28.sp, fontWeight = FontWeight.Bold)
          }
          FilledTonalButton(onAddTime, shape = RoundedCornerShape(14.dp)) {
            Icon(Icons.Filled.PlayCircle, null); Spacer(Modifier.width(6.dp)); Text("+ Time")
          }
        }
      }
    }
    if (connected) item { SpeedCard() }
    item {
      Box(Modifier.padding(vertical = 12.dp).size(230.dp), Alignment.Center) {
        if (connected) Box(Modifier.size(200.dp).scale(pulse).background(c1.copy(alpha = 0.15f), CircleShape))
        Box(Modifier.size(170.dp).clip(CircleShape)
          .background(Brush.verticalGradient(listOf(c1, c2))).clickable { onToggle() }, Alignment.Center) {
          if (busy) CircularProgressIndicator(color = Color.White)
          else Icon(Icons.Filled.PowerSettingsNew, null, Modifier.size(78.dp), tint = Color.White)
        }
      }
    }
    item {
      Text(if (busy) "Please wait..." else if (connected) "Connected" else "Tap to connect",
        fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = if (connected) C.teal else C.text)
    }
    item {
      Card2(Modifier.clickable { onServers() }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(44.dp).background(C.accent.copy(alpha = 0.2f), CircleShape), Alignment.Center) {
            Icon(Icons.Filled.Public, null, tint = C.accent) }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(server.name, fontWeight = FontWeight.SemiBold)
            if (server.message.isNotBlank()) Text(server.message, color = C.accent, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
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
    item {
      val ctx = androidx.compose.ui.platform.LocalContext.current
      androidx.compose.runtime.LaunchedEffect(Unit) { ConfigNotice.load(ctx) }
      if (ConfigNotice.text.value.isNotBlank()) {
        Card2 {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Filled.Info, null, tint = C.teal); Spacer(Modifier.width(10.dp))
            Text("Message from config owner", color = C.sub, fontSize = 13.sp)
          }
          Text(ConfigNotice.text.value, fontSize = 14.sp,
            modifier = Modifier.padding(top = 8.dp).heightIn(max = 160.dp).verticalScroll(rememberScrollState()))
        }
      }
    }
  }
}

private class SD(val key: String, val label: String, val icon: ImageVector)
private val socialDefs = listOf(
  SD("telegram", "Telegram", Icons.Filled.Share), SD("whatsapp", "WhatsApp", Icons.Filled.Call),
  SD("youtube", "YouTube", Icons.Filled.PlayCircle), SD("facebook", "Facebook", Icons.Filled.Language))

@Composable
fun SocialRowOld() {
  val ctx = LocalContext.current
  val shown = socialDefs.filter { !Remote.socials[it.key].isNullOrBlank() }
  if (shown.isEmpty()) return
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
    shown.forEach { d ->
      Column(Modifier.clickable {
        var u = Remote.socials[d.key] ?: ""
        if (!u.startsWith("http")) u = "https://$u"
        try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u))) } catch (e: Exception) {}
      }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(46.dp).background(C.card, CircleShape), Alignment.Center) { Icon(d.icon, null, tint = C.accent) }
        Text(d.label, color = C.sub, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp))
      }
    }
  }
}

@Composable
fun ServersScreen(list: List<Config>, selected: Int, onSelect: (Int) -> Unit, onEdit: (Int) -> Unit,
                  onDelete: (Int) -> Unit, onImport: () -> Unit, onNew: () -> Unit, onExport: () -> Unit) {
  Column(Modifier.fillMaxSize().statusBarsPadding().padding(20.dp)) {
    Text("Configs", fontSize = 24.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(12.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      FilledTonalButton(onImport, Modifier.weight(1f), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(Icons.Filled.Download, null); Spacer(Modifier.width(4.dp)); Text("Import")
      }
      OutlinedButton(onNew, Modifier.weight(1f), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(Icons.Filled.Add, null); Spacer(Modifier.width(4.dp)); Text("New")
      }
      OutlinedButton(onExport, Modifier.weight(1f), shape = RoundedCornerShape(14.dp), contentPadding = PaddingValues(horizontal = 8.dp)) {
        Icon(Icons.Filled.Share, null); Spacer(Modifier.width(4.dp)); Text("Export")
      }
    }
    Spacer(Modifier.height(12.dp))
    if (list.isEmpty()) Text("Loading servers...", color = C.sub)
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      itemsIndexed(list) { i, s ->
        val sel = i == selected
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
          .background(if (sel) C.accent.copy(alpha = 0.25f) else C.card).clickable { onSelect(i) }.padding(16.dp),
          verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(42.dp).background(C.bg2, CircleShape), Alignment.Center) { Icon(Icons.Filled.Dns, null, tint = C.teal) }
          Spacer(Modifier.width(12.dp))
          Column(Modifier.weight(1f)) {
            Text(s.name, fontWeight = FontWeight.SemiBold)
            val tags = listOfNotNull(
              if (s.locked) "Locked" else null,
              if (s.requireRoot) "Root only" else null,
              if (s.blockRoot) "No root" else null,
              if (s.mobileDataOnly) "Mobile data" else null,
              if (s.hwid.isNotBlank()) "Device lock" else null,
              if (s.expires > 0) "Expires " + java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(java.util.Date(s.expires)) else null)
            val base = if (s.hideDetails) s.protocol else s.protocol + " : " + s.port
            Text(base + (if (tags.isEmpty()) "" else "  |  " + tags.joinToString(", ")), color = C.sub, fontSize = 13.sp)
          }
          if (s.imported && !s.locked) IconButton({ onEdit(i) }) { Icon(Icons.Filled.Edit, null, tint = C.sub) }
          if (s.imported) IconButton({ onDelete(i) }) { Icon(Icons.Filled.Delete, null, tint = C.red) }
          if (sel) Icon(Icons.Filled.CheckCircle, null, tint = C.teal)
        }
      }
    }
  }
}

@Composable
fun ImportChooser(onClipboard: () -> Unit, onFile: () -> Unit, onClose: () -> Unit) {
  AlertDialog(onDismissRequest = onClose, title = { Text("Import config") },
    text = { Column {
      Button(onClipboard, Modifier.fillMaxWidth()) { Text("From clipboard") }
      Spacer(Modifier.height(8.dp))
      Button(onFile, Modifier.fillMaxWidth()) { Text("From file (storage)") }
    } },
    confirmButton = {}, dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

@Composable
fun PasswordDialog(pw: String, onPw: (String) -> Unit, msg: String, onOk: () -> Unit, onClose: () -> Unit) {
  AlertDialog(onDismissRequest = onClose, title = { Text("Config password") },
    text = { Column {
      OutlinedTextField(pw, onPw, label = { Text("Password") }, singleLine = true, modifier = Modifier.fillMaxWidth())
      if (msg.isNotEmpty()) Text(msg, color = C.red, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
    } },
    confirmButton = { Button(onOk) { Text("Import") } },
    dismissButton = { TextButton(onClose) { Text("Cancel") } })
}

@Composable
fun SettingsScreen(themeMode: Int, onTheme: (Int) -> Unit, deviceId: String) {
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp)) {
    item { Text("Settings", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    item {
      Card2 {
        Text("Theme", fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Row {
          listOf("System", "Light", "Dark").forEachIndexed { i, label ->
            FilterChip(themeMode == i, { onTheme(i) }, { Text(label) }, modifier = Modifier.padding(end = 8.dp))
          }
        }
      }
    }
    item { Card2 {
      Text("Your device ID", fontWeight = FontWeight.SemiBold)
      Text(deviceId.take(12), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = C.accent)
      Text("Give this ID to a config maker if they lock a config to your device.", color = C.sub, fontSize = 13.sp)
    } }
    item { Card2 {
      Text("Config locks", fontWeight = FontWeight.SemiBold)
      Text("Mobile data only, root rules, packet-capture protection, expiry, device lock and passwords are set when a config is exported. They cannot be changed here.", color = C.sub, fontSize = 13.sp)
    } }
    item { Text("Moon Tunnel v1.3", color = C.sub, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth()) }
  }
}


object ConfigNotice {
  val text = androidx.compose.runtime.mutableStateOf("")
  fun load(c: android.content.Context) { text.value = c.getSharedPreferences("moon", 0).getString("cfg_notice", "") ?: "" }
  fun set(c: android.content.Context, v: String) { text.value = v; c.getSharedPreferences("moon", 0).edit().putString("cfg_notice", v).apply() }
}
