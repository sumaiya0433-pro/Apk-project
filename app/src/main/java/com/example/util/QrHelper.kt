package com.example.util

import android.graphics.Bitmap
import android.graphics.Color
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.net.URLEncoder

object QrHelper {
    fun buildUpiUri(upiId: String, payeeName: String, amount: Double? = null, note: String? = null): String {
        val pa = URLEncoder.encode(upiId.trim(), "UTF-8")
        val pn = URLEncoder.encode(payeeName.ifBlank { "Sumaiya Telecom" }, "UTF-8")
        val sb = StringBuilder("upi://pay?pa=$pa&pn=$pn&cu=INR")
        if (amount != null && amount > 0.0) {
            sb.append("&am=").append(String.format(java.util.Locale.US, "%.2f", amount))
        }
        if (!note.isNullOrBlank()) {
            sb.append("&tn=").append(URLEncoder.encode(note.take(40), "UTF-8"))
        }
        return sb.toString()
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(EncodeHintType.MARGIN to 1)
            val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, sizePx, sizePx, hints)
            val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            for (x in 0 until sizePx) {
                for (y in 0 until sizePx) {
                    bmp.setPixel(x, y, if (matrix.get(x, y)) Color.BLACK else Color.WHITE)
                }
            }
            bmp
        } catch (_: Exception) {
            null
        }
    }
}
