package com.moontunnel.app
import android.util.Base64
import org.json.JSONObject
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object ConfigCrypto {
  const val APP_KEY = "moon-tunnel-default-key-v1"

  class Parsed(val needsPassword: Boolean, val salt: ByteArray, val iv: ByteArray, val ct: ByteArray)

  fun parse(text: String): Parsed? = try {
    val t = text.trim()
    if (!t.startsWith("MTC1.")) null else {
      val j = JSONObject(String(Base64.decode(t.substring(5), Base64.DEFAULT)))
      Parsed(j.optBoolean("pw"), Base64.decode(j.getString("s"), Base64.DEFAULT),
        Base64.decode(j.getString("i"), Base64.DEFAULT), Base64.decode(j.getString("c"), Base64.DEFAULT))
    }
  } catch (e: Exception) { null }

  fun decrypt(p: Parsed, password: String?): JSONObject? = try {
    val spec = PBEKeySpec((password ?: APP_KEY).toCharArray(), p.salt, 100000, 256)
    val key = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, p.iv))
    JSONObject(String(c.doFinal(p.ct), Charsets.UTF_8))
  } catch (e: Exception) { null }
}
