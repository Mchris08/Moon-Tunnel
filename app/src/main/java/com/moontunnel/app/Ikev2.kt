package com.moontunnel.app

import android.content.Context
import android.content.Intent
import android.net.Ikev2VpnProfile
import android.net.VpnManager
import android.os.Build
import org.json.JSONObject

object Ikev2 {
  fun start(ctx: Context, cfg: Config) {
    if (Build.VERSION.SDK_INT < 30) throw IllegalStateException("IKEv2 needs Android 11 or newer")
    val ex = JSONObject(cfg.extra)
    val ident = ex.optString("serverId").ifBlank { cfg.host }
    val prof = Ikev2VpnProfile.Builder(cfg.host, ident)
      .setAuthUsernamePassword(ex.optString("user"), ex.optString("password"), null)
      .setBypassable(false)
      .build()
    val vm = ctx.getSystemService(VpnManager::class.java)
    val consent = vm.provisionVpnProfile(prof)
    if (consent != null) {
      ctx.startActivity(consent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
      throw IllegalStateException("Approve the VPN request, then tap Connect again")
    }
    vm.startProvisionedVpnProfile()
  }

  fun stop(ctx: Context) {
    if (Build.VERSION.SDK_INT < 30) return
    try { ctx.getSystemService(VpnManager::class.java).stopProvisionedVpnProfile() } catch (e: Throwable) {}
  }
}
