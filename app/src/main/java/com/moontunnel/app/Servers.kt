package com.moontunnel.app
fun fmt(ms: Long): String {
  val s = ms / 1000
  return "%02d:%02d:%02d".format(s / 3600, (s % 3600) / 60, s % 60)
}
