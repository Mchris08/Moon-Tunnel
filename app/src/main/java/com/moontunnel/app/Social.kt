package com.moontunnel.app

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Language
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SocialLink(val platform: String, val label: String, val url: String)

fun brandRes(p: String): Int? = when (p) {
  "telegram" -> R.drawable.ic_brand_telegram
  "whatsapp" -> R.drawable.ic_brand_whatsapp
  "youtube" -> R.drawable.ic_brand_youtube
  "facebook" -> R.drawable.ic_brand_facebook
  "instagram" -> R.drawable.ic_brand_instagram
  "tiktok" -> R.drawable.ic_brand_tiktok
  "x" -> R.drawable.ic_brand_x
  "discord" -> R.drawable.ic_brand_discord
  else -> null
}

fun brandColor(p: String): androidx.compose.ui.graphics.Color = when (p) {
  "telegram" -> androidx.compose.ui.graphics.Color(0xFF26A5E4)
  "whatsapp" -> androidx.compose.ui.graphics.Color(0xFF25D366)
  "youtube" -> androidx.compose.ui.graphics.Color(0xFFFF0000)
  "facebook" -> androidx.compose.ui.graphics.Color(0xFF0866FF)
  "instagram" -> androidx.compose.ui.graphics.Color(0xFFE1306C)
  "tiktok" -> androidx.compose.ui.graphics.Color(0xFF111111)
  "x" -> androidx.compose.ui.graphics.Color(0xFF000000)
  "discord" -> androidx.compose.ui.graphics.Color(0xFF5865F2)
  else -> androidx.compose.ui.graphics.Color(0xFF6B7280)
}

fun platLabel(p: String): String = when (p) {
  "telegram" -> "Telegram"; "whatsapp" -> "WhatsApp"; "youtube" -> "YouTube"; "facebook" -> "Facebook"
  "instagram" -> "Instagram"; "tiktok" -> "TikTok"; "x" -> "X"; "discord" -> "Discord"
  else -> "Website"
}

fun openUrl(ctx: android.content.Context, link: String) {
  var u = link.trim()
  if (!u.startsWith("http")) u = "https://$u"
  try { ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(u))) } catch (e: Exception) {}
}

@androidx.compose.runtime.Composable
fun BrandIcon(platform: String) {
  val r = brandRes(platform)
  if (r != null) androidx.compose.material3.Icon(androidx.compose.ui.res.painterResource(r), null, tint = androidx.compose.ui.graphics.Color.White, modifier = androidx.compose.ui.Modifier.size(26.dp))
  else androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Language, null, tint = androidx.compose.ui.graphics.Color.White, modifier = androidx.compose.ui.Modifier.size(26.dp))
}

@androidx.compose.runtime.Composable
fun SocialRow() {
  val ctx = androidx.compose.ui.platform.LocalContext.current
  val shown = Remote.socialLinks.toList()
  if (shown.isEmpty()) return
  androidx.compose.foundation.layout.Row(
    androidx.compose.ui.Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()),
    androidx.compose.foundation.layout.Arrangement.spacedBy(18.dp)
  ) {
    shown.forEach { d ->
      androidx.compose.foundation.layout.Column(
        androidx.compose.ui.Modifier.clickable { openUrl(ctx, d.url) },
        horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally
      ) {
        androidx.compose.foundation.layout.Box(
          androidx.compose.ui.Modifier.size(46.dp).background(brandColor(d.platform), androidx.compose.foundation.shape.CircleShape),
          androidx.compose.ui.Alignment.Center
        ) { BrandIcon(d.platform) }
        androidx.compose.material3.Text(d.label.ifBlank { platLabel(d.platform) }, color = C.sub, fontSize = 11.sp, maxLines = 1,
          modifier = androidx.compose.ui.Modifier.padding(top = 4.dp).widthIn(max = 78.dp))
      }
    }
  }
}
