package com.moontunnel.app
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private class Soc(val key: String, val label: String, val res: Int, val color: Color)

private val socs = listOf(
  Soc("telegram", "Telegram", R.drawable.ic_brand_telegram, Color(0xFF26A5E4)),
  Soc("whatsapp", "WhatsApp", R.drawable.ic_brand_whatsapp, Color(0xFF25D366)),
  Soc("youtube", "YouTube", R.drawable.ic_brand_youtube, Color(0xFFFF0000)),
  Soc("facebook", "Facebook", R.drawable.ic_brand_facebook, Color(0xFF0866FF)),
  Soc("tiktok", "TikTok", R.drawable.ic_brand_tiktok, Color(0xFF000000)),
  Soc("instagram", "Instagram", R.drawable.ic_brand_instagram, Color(0xFFE4405F)),
  Soc("x", "X", R.drawable.ic_brand_x, Color(0xFF000000)),
  Soc("discord", "Discord", R.drawable.ic_brand_discord, Color(0xFF5865F2)))

private fun openLink(ctx: Context, raw: String) {
  var u = raw.trim()
  if (!u.startsWith("http")) u = "https://$u"
  try { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) {}
}

@Composable
fun CommunityScreen() {
  val ctx = LocalContext.current
  val shown = socs.filter { !Remote.socials[it.key].isNullOrBlank() }
  LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)) {
    item { Text("Community", fontSize = 24.sp, fontWeight = FontWeight.Bold) }
    item { Text("Follow us for updates, support and announcements.", color = C.sub, fontSize = 14.sp) }
    if (shown.isEmpty()) item { Card2 { Text("Our links will appear here soon.", color = C.sub) } }
    items(shown) { d ->
      val link = Remote.socials[d.key] ?: ""
      Card2(Modifier.clickable { openLink(ctx, link) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(Modifier.size(48.dp).background(d.color, CircleShape), Alignment.Center) {
            Icon(painterResource(d.res), null, tint = Color.White, modifier = Modifier.size(26.dp))
          }
          Spacer(Modifier.width(14.dp))
          Column(Modifier.weight(1f)) {
            Text(d.label, fontWeight = FontWeight.SemiBold)
            Text(link.removePrefix("https://").removePrefix("http://"), color = C.sub, fontSize = 12.sp, maxLines = 1)
          }
          Icon(Icons.Filled.OpenInNew, null, tint = C.sub)
        }
      }
    }
  }
}
