package com.moontunnel.app
import android.app.Activity
import android.os.Handler
import android.os.Looper
import android.widget.Toast

object AdManager {
  const val TEST_MODE = true

  fun showRewarded(a: Activity, onReward: () -> Unit) {
    if (TEST_MODE) {
      Toast.makeText(a, "Test ad playing (3s)...", Toast.LENGTH_SHORT).show()
      Handler(Looper.getMainLooper()).postDelayed(onReward, 3000)
      return
    }
    // Later: AppLovin MAX rewarded ad, call onReward when the user earns the reward
  }
}
