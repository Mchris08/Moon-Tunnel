package com.moontunnel.app
data class Config(
  val name: String, val protocol: String, val host: String, val port: Int,
  val sni: String = "", val payload: String = "", val dns: String = "1.1.1.1",
  val requireRoot: Boolean = false, val mobileDataOnly: Boolean = false,
  val extra: String = "")
