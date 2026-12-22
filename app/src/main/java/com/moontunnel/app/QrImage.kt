package com.moontunnel.app

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer

object QrImage {
  fun decode(ctx: Context, uri: Uri): String? {
    try {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
      var ss = 1
      while (opts.outWidth / ss > 2000 || opts.outHeight / ss > 2000) ss *= 2
      val o2 = BitmapFactory.Options().apply { inSampleSize = ss }
      val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) } ?: return null
      val px = IntArray(bmp.width * bmp.height)
      bmp.getPixels(px, 0, bmp.width, 0, 0, bmp.width, bmp.height)
      val src = RGBLuminanceSource(bmp.width, bmp.height, px)
      val hints = mapOf<DecodeHintType, Any>(DecodeHintType.TRY_HARDER to true, DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE))
      return MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(src)), hints).text
    } catch (e: Exception) {
      return null
    }
  }
}
