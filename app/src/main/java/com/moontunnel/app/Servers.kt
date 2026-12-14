package com.moontunnel.app
val servers = listOf(
  Config("Moon Fast (Auto)", "VLESS", "example.com", 443),
  Config("Moon SSH", "SSH", "example.com", 22),
  Config("Moon WireGuard", "WireGuard", "example.com", 51820),
  Config("Moon SlowDNS", "SlowDNS", "example.com", 53),
  Config("Moon Trojan TLS", "Trojan", "example.com", 443))
fun fmt(ms: Long): String {
  val s = ms / 1000
  return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}
