package com.moontunnel.app
import android.util.Base64
import org.json.JSONObject
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object ConfigCrypto {
  const val APP_KEY = "moon-tunnel-default-key-v1"

  class Parsed(val needsPassword: Boolean, val salt: ByteArray, val iv: ByteArray, val ct: ByteArray)

  private fun key(password: String?, salt: ByteArray): SecretKeySpec {
    val spec = PBEKeySpec((password ?: APP_KEY).toCharArray(), salt, 100000, 256)
    return SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
  }

  private fun b64(b: ByteArray) = Base64.encodeToString(b, Base64.NO_WRAP)

  fun encrypt(o: JSONObject, password: String?): String {
    val r = SecureRandom()
    val salt = ByteArray(16).also { r.nextBytes(it) }
    val iv = ByteArray(12).also { r.nextBytes(it) }
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.ENCRYPT_MODE, key(password, salt), GCMParameterSpec(128, iv))
    val ct = c.doFinal(o.toString().toByteArray(Charsets.UTF_8))
    val h = JSONObject().put("v", 1).put("pw", !password.isNullOrEmpty())
      .put("s", b64(salt)).put("i", b64(iv)).put("c", b64(ct))
    return "MTC1." + b64(h.toString().toByteArray(Charsets.UTF_8))
  }

  fun parse(text: String): Parsed? = try {
    val t = text.trim()
    if (!t.startsWith("MTC1.")) null else {
      val j = JSONObject(String(Base64.decode(t.substring(5), Base64.DEFAULT)))
      Parsed(j.optBoolean("pw"), Base64.decode(j.getString("s"), Base64.DEFAULT),
        Base64.decode(j.getString("i"), Base64.DEFAULT), Base64.decode(j.getString("c"), Base64.DEFAULT))
    }
  } catch (e: Exception) { null }

  fun decrypt(p: Parsed, password: String?): JSONObject? = try {
    val c = Cipher.getInstance("AES/GCM/NoPadding")
    c.init(Cipher.DECRYPT_MODE, key(password, p.salt), GCMParameterSpec(128, p.iv))
    JSONObject(String(c.doFinal(p.ct), Charsets.UTF_8))
  } catch (e: Exception) { null }
}
