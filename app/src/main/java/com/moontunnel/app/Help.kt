package com.moontunnel.app

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun MoonwalkerFooter() {
  val t = rememberInfiniteTransition(label = "glow")
  val g by t.animateFloat(
    initialValue = 10f, targetValue = 34f,
    animationSpec = infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
    label = "g")
  Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
    Text("DEVELOPED BY", color = if (ThemeState.dark) C.sub else Color(0xFF2B3252), fontSize = 11.sp, letterSpacing = 5.sp)
    Spacer(Modifier.height(4.dp))
    Text("MOONWALKER", color = if (ThemeState.dark) Color(0xFFD6D0FF) else Color(0xFF4A3FC4), fontSize = 30.sp, fontWeight = FontWeight.Black,
      fontFamily = FontFamily.SansSerif, letterSpacing = 7.sp,
      style = TextStyle(shadow = Shadow(C.accent, Offset.Zero, g)))
  }
}

@Composable
private fun Guide(title: String, steps: List<String>) {
  var open by remember { mutableStateOf(false) }
  Column(Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
    Card2 {
      Row(Modifier.fillMaxWidth().clickable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
        Text(title, fontWeight = FontWeight.SemiBold, color = if (ThemeState.dark) Color(0xFF6AA9FF) else Color(0xFF1565C0), modifier = Modifier.weight(1f))
        Text(if (open) "-" else "+", color = C.accent, fontSize = 20.sp)
      }
      if (open) {
        Spacer(Modifier.height(8.dp))
        steps.forEachIndexed { i, s -> Text((i + 1).toString() + ". " + s, color = if (ThemeState.dark) Color(0xFF4ADE80) else Color(0xFF1B7F3B), fontSize = 13.sp, modifier = Modifier.padding(bottom = 6.dp)) }
      }
    }
  }
}

@Composable
fun HelpDialog(onClose: () -> Unit) {
  ToolFrame("Help & guides", onClose) {
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
      Text("Tap a mode to open its setup guide. Add a tunnel from the Configs tab, pick the Tunnel Type, fill in the fields, save, then connect from Home.", color = C.sub, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp))
      Guide("Secure Shell (SSH)", listOf(
        "Choose Secure Shell (SSH) as the Tunnel Type.",
        "Enter the server address, SSH port (usually 22), username and password.",
        "Pick how to connect: None (direct), DNS (DNSTT), HTTP Proxy, HTTP (Obfs), TLS/SSL Proxy, TLS/SSL (Obfs), TLS/SSL (stunnel) or XHTTP.",
        "Proxy modes need the proxy host and port. TLS modes need an SNI. Obfs modes use a custom payload.",
        "Save and connect."))
      Guide("SlowDNS (DNSTT)", listOf(
        "In the SSH tunnel, choose DNS (DNSTT).",
        "Fill in the DNS name server IP, the DNSTT domain and the DNSTT public key from your provider.",
        "Enter the SSH username and password as usual, save and connect."))
      Guide("SSH over XHTTP", listOf(
        "In the SSH tunnel, choose XHTTP.",
        "Set the SSH server address and port as seen by your XHTTP server, for example 127.0.0.1 and 22.",
        "Enter the XHTTP server domain, path, mode (auto, packet-up, stream-up or stream-one) and your VLESS UUID. These must match your server.",
        "Optional: change the port (default 443), the TLS SNI and the Host header if your CDN needs them.",
        "Save and connect."))
      Guide("V2Ray / Xray (VLESS, VMess, Trojan)", listOf(
        "Easiest: import a vless://, vmess:// or trojan:// link or a QR code from the Configs tab. This also covers Reality links.",
        "Manual: choose V2Ray/Xray, pick VLESS, VMess or Trojan, enter the server and port, an SNI, and the protocol settings as JSON (uuid, tls, transport).",
        "Save and connect."))
      Guide("Hysteria and Shadowsocks", listOf(
        "Hysteria: choose Hysteria, pick Hysteria2 or Hysteria, enter the server, port, password and optional obfs password and SNI.",
        "Shadowsocks: choose Shadowsocks, enter the server, port, encryption method and password.",
        "Save and connect."))
      Guide("WireGuard", listOf(
        "Choose WireGuard / AmneziaWG as the Tunnel Type.",
        "Paste the full .conf text, or import the .conf file or QR code.",
        "Save and connect."))
      Guide("AmneziaWG", listOf(
        "Choose WireGuard / AmneziaWG and paste the .conf exported from Amnezia (it contains Jc, Jmin, Jmax, S1-S4, H1-H4 and sometimes I1-I5).",
        "These values must match the server exactly, so do not edit them.",
        "If it connects but traffic stalls, set MTU = 1280 in the .conf and re-import.",
        "Save and connect."))
      Guide("OpenVPN", listOf(
        "Choose OpenVPN and paste the full .ovpn text.",
        "Enter a username and password only if the profile asks for one.",
        "Save and connect."))
      Guide("IKEv2 (MSCHAPv2)", listOf(
        "Needs Android 11 or newer.",
        "Choose IKEv2 (MSCHAPv2). Enter the server address, username and password. Server ID is optional and defaults to the address.",
        "The first time, Android shows its own VPN approval dialog. Approve it, then tap Connect again.",
        "This mode runs on Android's built-in VPN, so app routing and speed stats do not apply."))
      Guide("If it does not connect", listOf(
        "Turn on Debug logging in Settings, try again, and open the Logs tab.",
        "Check the server address, port, username and password first. For XHTTP, AmneziaWG and Reality, every value must match the server.",
        "Try another network or a different connection option under SSH.",
        "Split tunneling in Settings can exclude apps. Changes apply on the next connect."))
      Spacer(Modifier.height(12.dp))
    }
  }
}
