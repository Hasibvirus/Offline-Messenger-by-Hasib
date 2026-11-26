package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.example.model.QrInvitePayload
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.PlanarYUVLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

object QrCodeUtils {

  private val json = Json { ignoreUnknownKeys = true }

  fun encodeInviteQrContent(payload: QrInvitePayload): String {
    return "OFFLINE_MSG:" + json.encodeToString(payload)
  }

  fun decodeInviteQrContent(raw: String): QrInvitePayload? {
    val trimmed = raw.trim()
    val payloadJson =
      if (trimmed.startsWith("OFFLINE_MSG:")) {
        trimmed.removePrefix("OFFLINE_MSG:")
      } else {
        trimmed
      }
    return runCatching { json.decodeFromString<QrInvitePayload>(payloadJson) }.getOrNull()
  }

  fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
    return runCatching {
        val hints = mapOf(EncodeHintType.MARGIN to 1)
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
          for (y in 0 until sizePx) {
            bitmap.setPixel(x, y, if (bitMatrix[x, y]) Color.BLACK else Color.WHITE)
          }
        }
        bitmap
      }
      .getOrNull()
  }

  fun decodeQrFromYuv(
    yuvData: ByteArray,
    width: Int,
    height: Int,
  ): String? {
    return runCatching {
        val source = PlanarYUVLuminanceSource(yuvData, width, height, 0, 0, width, height, false)
        val bitmap = BinaryBitmap(HybridBinarizer(source))
        MultiFormatReader().decode(bitmap).text
      }
      .getOrNull()
  }
}
