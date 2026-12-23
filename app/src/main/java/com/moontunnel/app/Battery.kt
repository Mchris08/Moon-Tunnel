package com.moontunnel.app
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun BatteryCard() {
  val ctx = LocalContext.current
  Card2 {
    Text("Background running", fontWeight = FontWeight.SemiBold)
    Text("Stops the system from killing the tunnel when the screen is off.", color = C.sub, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    Button({
      val pm = ctx.getSystemService(PowerManager::class.java)
      if (pm.isIgnoringBatteryOptimizations(ctx.packageName)) {
        Toast.makeText(ctx, "Already exempt from battery optimization", Toast.LENGTH_SHORT).show()
      } else {
        try {
          ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Throwable) {
          try { ctx.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Throwable) {}
        }
      }
    }, Modifier.fillMaxWidth()) { Text("Disable battery optimization") }
    Spacer(Modifier.height(6.dp))
    OutlinedButton({
      val vendor = Intent().setComponent(ComponentName("com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      try { ctx.startActivity(vendor) } catch (e: Throwable) {
        try { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Throwable) {}
      }
    }, Modifier.fillMaxWidth()) { Text("Allow background launch") }
  }
}

@Composable
fun StorageCard() {
  val ctx = LocalContext.current
  val perm = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
  Card2 {
    Text("Export folder", fontWeight = FontWeight.SemiBold)
    Text("Allow all files access to save exported configs in internal storage under MoonTunnel. Without it they go to Download/MoonTunnel.", color = C.sub, fontSize = 13.sp)
    Spacer(Modifier.height(8.dp))
    Button({
      if (android.os.Build.VERSION.SDK_INT < 30) { perm.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE) } else {
        try {
          ctx.startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Throwable) {
          try { ctx.startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e2: Throwable) {}
        }
      }
    }, Modifier.fillMaxWidth()) { Text("Allow all files access") }
  }
}
