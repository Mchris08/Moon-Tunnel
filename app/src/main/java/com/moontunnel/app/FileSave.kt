package com.moontunnel.app
import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File

object FileSave {
  fun saveMtc(ctx: Context, name: String, text: String): String? {
    try {
      val ok = if (Build.VERSION.SDK_INT >= 30) Environment.isExternalStorageManager() else ctx.checkSelfPermission(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) == android.content.pm.PackageManager.PERMISSION_GRANTED
      if (ok) {
        val d = File(Environment.getExternalStorageDirectory(), "MoonTunnel")
        d.mkdirs()
        File(d, name).writeText(text)
        return "MoonTunnel/" + name
      }
    } catch (e: Exception) {}
    if (Build.VERSION.SDK_INT < 29) return null
    return try {
      val v = ContentValues()
      v.put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      v.put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
      v.put(MediaStore.MediaColumns.RELATIVE_PATH, "Download/MoonTunnel")
      val uri = ctx.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v) ?: return null
      ctx.contentResolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
      "Download/MoonTunnel/" + name
    } catch (e: Exception) { null }
  }
}
