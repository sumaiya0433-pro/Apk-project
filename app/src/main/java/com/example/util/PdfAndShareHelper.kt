package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.model.CashEntry
import com.example.model.CashbookMath
import com.example.model.DateUtils
import com.example.model.JobTicket
import com.example.model.KhataParty
import com.example.model.MoneyFormat
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.URLEncoder
import kotlin.math.max
import kotlin.math.roundToInt

object ShareAndDialHelper {

    fun dialPhone(context: Context, phone: String) {
        val clean = phone.filter { it.isDigit() || it == '+' }
        if (clean.isBlank()) return
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        context.startActivity(intent)
    }

    fun sendSms(context: Context, phone: String, message: String) {
        val clean = phone.filter { it.isDigit() || it == '+' }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$clean")).apply {
            putExtra("sms_body", message)
        }
        context.startActivity(intent)
    }

    fun openWhatsApp(context: Context, phone: String, message: String) {
        val digits = phone.filter { it.isDigit() }
        val normalized = when {
            digits.length == 10 -> "91$digits"
            else -> digits
        }
        val encoded = URLEncoder.encode(message, "UTF-8")
        val url = if (normalized.isNotBlank()) "https://wa.me/$normalized?text=$encoded"
        else "https://wa.me/?text=$encoded"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }.onFailure {
            sharePlainText(context, "Share Message", message)
        }
    }

    fun sharePlainText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }
}

object ImageCodec {
    fun uriToDataUrl(context: Context, uri: Uri, maxDimPx: Int = 1080): String? {
        return try {
            val input = context.contentResolver.openInputStream(uri) ?: return null
            val original = input.use { BitmapFactory.decodeStream(it) } ?: return null
            val scale = max(original.width, original.height).let { largest ->
                if (largest > maxDimPx) maxDimPx.toFloat() / largest.toFloat() else 1f
            }
            val bmp = if (scale < 1f) {
                Bitmap.createScaledBitmap(
                    original,
                    max(1, (original.width * scale).roundToInt()),
                    max(1, (original.height * scale).roundToInt()),
                    true
                )
            } else original

            var quality = 80
            var bytes: ByteArray
            do {
                val out = ByteArrayOutputStream()
                bmp.compress(Bitmap.CompressFormat.JPEG, quality, out)
                bytes = out.toByteArray()
                quality -= 10
            } while (bytes.size > 600_000 && quality >= 30)

            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }

    fun dataUrlToBitmap(dataUrl: String?): Bitmap? {
        if (dataUrl.isNullOrBlank()) return null
        val comma = dataUrl.indexOf(',')
        val b64 = if (comma >= 0) dataUrl.substring(comma + 1) else dataUrl
        return try {
            val bytes = Base64.decode(b64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}

object PdfReportGenerator {

    private fun reportsDir(context: Context): File =
        File(context.cacheDir, "reports").apply { mkdirs() }

    fun generateJobSlipPdf(context: Context, job: JobTicket, shopName: String): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val c = page.canvas

        val titlePaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint().apply {
            color = Color.parseColor("#475569")
            textSize = 11f
        }
        val labelPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 12.5f
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            strokeWidth = 1.2f
        }

        var y = 52f
        c.drawText(shopName.uppercase(), 40f, y, titlePaint)
        y += 18f
        c.drawText("Suranjana Cinema Gali, Nandigram • Job Repair Slip", 40f, y, subPaint)
        y += 16f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 28f

        fun row(k: String, v: String) {
            c.drawText(k, 40f, y, labelPaint)
            c.drawText(v, 200f, y, bodyPaint)
            y += 22f
        }

        row("Ticket ID:", job.id)
        row("Date / Time:", "${DateUtils.formatPretty(job.date)} ${job.time}")
        row("Mode / Status:", "${job.jobMode} • ${job.status}")
        row("Customer:", "${job.customer} (${job.phone})")
        row("Device Model:", job.model)
        row("Problem / Fault:", job.fault)
        if (job.partsUsed.isNotBlank()) row("Parts Used:", job.partsUsed)
        if (job.warrantyDays > 0) row("Warranty:", "${job.warrantyDays} days ${job.warrantyNote}")

        y += 8f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 26f
        row("Total Bill:", MoneyFormat.inr(job.totalEffectiveBill))
        row("Advance / Paid:", "${MoneyFormat.inr(job.totalPaid)} (${job.payMode})")
        row("Balance Due:", MoneyFormat.inr(job.dueAmount))
        if (job.addIns.isNotEmpty()) {
            y += 10f
            c.drawText("Add-In Items:", 40f, y, labelPaint)
            y += 20f
            job.addIns.forEach { a ->
                c.drawText("• ${a.name} (x${a.qty})  ${MoneyFormat.inr(a.amount)}", 54f, y, bodyPaint)
                y += 18f
            }
        }

        y += 24f
        c.drawText("Thank you for visiting $shopName!", 40f, y, subPaint)
        doc.finishPage(page)

        val outFile = File(reportsDir(context), "job_${job.id}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateKhataStatementPdf(context: Context, party: KhataParty, shopName: String): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        var page = doc.startPage(pageInfo)
        var c: Canvas = page.canvas

        val hPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bPaint = Paint().apply {
            color = Color.parseColor("#1E293B")
            textSize = 11.5f
        }
        val boldPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val linePaint = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        var y = 48f
        c.drawText("$shopName — KHATA STATEMENT", 40f, y, hPaint)
        y += 20f
        c.drawText("Party: ${party.name} (${party.partyType})  •  Phone: ${party.phone.ifBlank { "-" }}", 40f, y, bPaint)
        y += 18f
        val net = party.netBalance
        val netText = if (net >= 0) "Net Receivable: ${MoneyFormat.inr(net)}" else "Net Payable: ${MoneyFormat.inr(-net)}"
        c.drawText("$netText   •   Generated: ${DateUtils.formatPretty(DateUtils.today())}", 40f, y, boldPaint)
        y += 16f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 20f

        c.drawText("Date", 40f, y, boldPaint)
        c.drawText("Type", 125f, y, boldPaint)
        c.drawText("Details", 190f, y, boldPaint)
        c.drawText("Amount", 495f, y, boldPaint)
        y += 14f
        c.drawLine(40f, y, 555f, y, linePaint)
        y += 18f

        party.entries.sortedByDescending { it.date }.forEach { e ->
            if (y > 790f) {
                doc.finishPage(page)
                page = doc.startPage(pageInfo)
                c = page.canvas
                y = 50f
            }
            val amtTxt = if (e.type == "RETURN") "₹0 (Ret ${MoneyFormat.inr(e.origAmt)})" else MoneyFormat.inr(e.amt)
            c.drawText(e.date, 40f, y, bPaint)
            c.drawText(e.type, 125f, y, boldPaint)
            c.drawText(e.desc.ifBlank { "-" }.take(40), 190f, y, bPaint)
            c.drawText(amtTxt, 480f, y, boldPaint)
            y += 18f
        }

        doc.finishPage(page)
        val outFile = File(reportsDir(context), "khata_${party.id}.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }

    fun generateCashbookReportPdf(
        context: Context,
        shopName: String,
        fromDate: String,
        toDate: String,
        entries: List<CashEntry>
    ): File {
        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        var page = doc.startPage(pageInfo)
        var c = page.canvas

        val hPaint = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bold = Paint().apply {
            color = Color.parseColor("#0F172A")
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val body = Paint().apply { color = Color.parseColor("#334155"); textSize = 10.5f }
        val line = Paint().apply { color = Color.parseColor("#CBD5E1"); strokeWidth = 1f }

        val breakdown = CashbookMath.buildDailyBreakdown(entries, fromDate, toDate)
        val totIn = breakdown.sumOf { it.totalIn }
        val totOut = breakdown.sumOf { it.totalOut }
        val totProfit = breakdown.sumOf { it.profit }

        var y = 48f
        c.drawText("$shopName — CASHBOOK REPORT", 40f, y, hPaint)
        y += 20f
        c.drawText("Period: ${DateUtils.formatPretty(fromDate)} to ${DateUtils.formatPretty(toDate)}", 40f, y, body)
        y += 18f
        c.drawText("Total IN: ${MoneyFormat.inr(totIn)}   |   Total OUT: ${MoneyFormat.inr(totOut)}   |   Profit: ${MoneyFormat.inr(totProfit)}", 40f, y, bold)
        y += 14f
        c.drawLine(40f, y, 555f, y, line)
        y += 20f

        c.drawText("Date", 40f, y, bold)
        c.drawText("Opening", 120f, y, bold)
        c.drawText("IN", 210f, y, bold)
        c.drawText("OUT", 290f, y, bold)
        c.drawText("Closing", 370f, y, bold)
        c.drawText("Profit", 465f, y, bold)
        y += 12f
        c.drawLine(40f, y, 555f, y, line)
        y += 18f

        breakdown.forEach { d ->
            if (y > 790f) {
                doc.finishPage(page)
                page = doc.startPage(pageInfo)
                c = page.canvas
                y = 50f
            }
            c.drawText(d.date, 40f, y, body)
            c.drawText(MoneyFormat.inr(d.opening), 120f, y, body)
            c.drawText(MoneyFormat.inr(d.totalIn), 210f, y, body)
            c.drawText(MoneyFormat.inr(d.totalOut), 290f, y, body)
            c.drawText(MoneyFormat.inr(d.closing), 370f, y, bold)
            c.drawText(MoneyFormat.inr(d.profit), 465f, y, body)
            y += 18f
        }

        doc.finishPage(page)
        val outFile = File(reportsDir(context), "cashbook_${fromDate}_$toDate.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        return outFile
    }
}
