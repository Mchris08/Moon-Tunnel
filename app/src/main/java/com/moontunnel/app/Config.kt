package com.moontunnel.app
data class Config(
  val name: String, val protocol: String, val host: String, val port: Int,
  val sni: String = "", val payload: String = "", val dns: String = "1.1.1.1",
  val requireRoot: Boolean = false, val mobileDataOnly: Boolean = false,
  val extra: String = "", val blockRoot: Boolean = false,
  val blockSniffers: Boolean = true, val blockVpn: Boolean = true,
  val expires: Long = 0L, val hideDetails: Boolean = false, val imported: Boolean = false,
  val locked: Boolean = false, val hwid: String = "", val message: String = "")
