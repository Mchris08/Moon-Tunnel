package com.moontunnel.app

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp

@Composable
fun Onboarding(onDone: () -> Unit) {
  val ctx = LocalContext.current
  val uri = LocalUriHandler.current
  Column(
    Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
    verticalArrangement = Arrangement.Center
  ) {
    Text("Before you connect", style = MaterialTheme.typography.headlineMedium)
    Spacer(Modifier.height(16.dp))
    Text("Moon Tunnel uses Android's VPN service to send your device's internet traffic through an encrypted tunnel to a VPN server. Android will ask you to approve this.")
    Spacer(Modifier.height(12.dp))
    Text("What we collect: a device identifier and your connection status and time used, to manage access and abuse. We do not record the sites you visit or the content of your traffic, and we do not sell or share your data.")
    Spacer(Modifier.height(12.dp))
    Text("Rewarded ads: ad networks may collect device identifiers such as the advertising ID and your IP address under their own policies.")
    Spacer(Modifier.height(16.dp))
    TextButton({ uri.openUri("https://moon-tunnel.onrender.com/privacy") }) { Text("Read the Privacy Policy") }
    Spacer(Modifier.height(8.dp))
    Button(onDone, Modifier.fillMaxWidth()) { Text("Agree and continue") }
    TextButton({ (ctx as? Activity)?.finish() }, Modifier.fillMaxWidth()) { Text("Decline and exit") }
  }
}
