package com.example.model

import java.security.SecureRandom
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

object DateUtils {
    private val dayFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
    private val isoFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
    private val prettyFmt = SimpleDateFormat("dd MMM yyyy", Locale("en", "IN"))

    fun today(): String = synchronized(dayFmt) { dayFmt.format(Date()) }
    fun nowTime(): String = synchronized(timeFmt) { timeFmt.format(Date()) }
    fun nowIso(): String = synchronized(isoFmt) { isoFmt.format(Date()) }

    fun formatPretty(yyyyMmDd: String): String {
        if (yyyyMmDd.isBlank()) return ""
        return try {
            val d = synchronized(dayFmt) { dayFmt.parse(yyyyMmDd) } ?: return yyyyMmDd
            synchronized(prettyFmt) { prettyFmt.format(d) }
        } catch (_: Exception) {
            yyyyMmDd
        }
    }

    fun currentYearMonth(): Pair<Int, Int> {
        val cal = Calendar.getInstance()
        return cal.get(Calendar.YEAR) to (cal.get(Calendar.MONTH) + 1)
    }

    fun daysInMonth(year: Int, month1to12: Int): Int {
        val cal = Calendar.getInstance()
        cal.set(year, month1to12 - 1, 1)
        return cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    fun monthsElapsedSince(startDate: String): Int {
        if (startDate.length < 7) return 0
        return try {
            val sy = startDate.substring(0, 4).toInt()
            val sm = startDate.substring(5, 7).toInt()
            val cal = Calendar.getInstance()
            val cy = cal.get(Calendar.YEAR)
            val cm = cal.get(Calendar.MONTH) + 1
            max(0, (cy - sy) * 12 + (cm - sm))
        } catch (_: Exception) {
            0
        }
    }
}

object MoneyFormat {
    private val inFormat = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = 0
    }

    fun inr(amount: Double): String {
        val rounded = amount.roundToLong()
        val prefix = if (rounded < 0) "-₹" else "₹"
        return "$prefix${inFormat.format(abs(rounded))}"
    }

    fun plain(amount: Double): String = inFormat.format(amount.roundToLong())
}

object CashbookMath {
    data class DaySummary(
        val date: String,
        val opening: Double,
        val cashIn: Double,
        val onlineIn: Double,
        val cashOut: Double,
        val onlineOut: Double,
        val profit: Double
    ) {
        val totalIn: Double get() = cashIn + onlineIn
        val totalOut: Double get() = cashOut + onlineOut
        val dayNet: Double get() = totalIn - totalOut
        val closing: Double get() = opening + dayNet
    }

    data class Totals(
        val cashBalance: Double,
        val onlineBalance: Double,
        val totalBalance: Double,
        val todayCashIn: Double,
        val todayOnlineIn: Double,
        val todayCashOut: Double,
        val todayOnlineOut: Double,
        val todayProfit: Double
    ) {
        val todayIn: Double get() = todayCashIn + todayOnlineIn
        val todayOut: Double get() = todayCashOut + todayOnlineOut
        val todayNet: Double get() = todayIn - todayOut
    }

    fun splitAmounts(entry: CashEntry): Pair<Double, Double> {
        return when (entry.mode.uppercase()) {
            "ONLINE", "UPI" -> 0.0 to entry.amt
            "SPLIT" -> {
                val c = entry.cashAmt.coerceAtLeast(0.0)
                val o = entry.onlineAmt.coerceAtLeast(0.0)
                if (c + o > 0.0) c to o else entry.amt to 0.0
            }
            else -> entry.amt to 0.0
        }
    }

    fun computeTotals(entries: List<CashEntry>, today: String = DateUtils.today()): Totals {
        var cashBal = 0.0
        var onlineBal = 0.0
        var tCashIn = 0.0
        var tOnlineIn = 0.0
        var tCashOut = 0.0
        var tOnlineOut = 0.0
        var tProfit = 0.0

        entries.forEach { e ->
            val (c, o) = splitAmounts(e)
            if (e.type == "IN") {
                cashBal += c
                onlineBal += o
                if (e.date == today) {
                    tCashIn += c
                    tOnlineIn += o
                    tProfit += e.profit
                }
            } else {
                cashBal -= c
                onlineBal -= o
                if (e.date == today) {
                    tCashOut += c
                    tOnlineOut += o
                }
            }
        }
        return Totals(
            cashBalance = cashBal,
            onlineBalance = onlineBal,
            totalBalance = cashBal + onlineBal,
            todayCashIn = tCashIn,
            todayOnlineIn = tOnlineIn,
            todayCashOut = tCashOut,
            todayOnlineOut = tOnlineOut,
            todayProfit = tProfit
        )
    }

    fun buildDailyBreakdown(
        entries: List<CashEntry>,
        fromDate: String,
        toDate: String
    ): List<DaySummary> {
        val sorted = entries.sortedBy { it.date }
        var runningOpening = sorted
            .filter { it.date < fromDate }
            .sumOf { if (it.type == "IN") it.amt else -it.amt }

        val grouped = sorted
            .filter { it.date in fromDate..toDate }
            .groupBy { it.date }

        val out = mutableListOf<DaySummary>()
        grouped.toSortedMap().forEach { (date, list) ->
            var ci = 0.0
            var oi = 0.0
            var co = 0.0
            var oo = 0.0
            var profit = 0.0
            list.forEach { e ->
                val (c, o) = splitAmounts(e)
                if (e.type == "IN") {
                    ci += c; oi += o; profit += e.profit
                } else {
                    co += c; oo += o
                }
            }
            val summary = DaySummary(date, runningOpening, ci, oi, co, oo, profit)
            out.add(summary)
            runningOpening = summary.closing
        }
        return out
    }
}

object KhataMath {
    data class Summary(
        val youWillGet: Double,
        val youWillGive: Double,
        val customerCount: Int,
        val supplierCount: Int
    )

    fun summarize(parties: List<KhataParty>): Summary {
        var getAmt = 0.0
        var giveAmt = 0.0
        var cust = 0
        var supp = 0
        parties.forEach { p ->
            if (p.partyType == "SUPPLIER") supp++ else cust++
            val net = p.netBalance
            if (net > 0) getAmt += net
            else if (net < 0) giveAmt += abs(net)
        }
        return Summary(getAmt, giveAmt, cust, supp)
    }

    /**
     * FIFO oldest-first settlement badge per GAVE entry for supplier/customer ledgers.
     * Returns map of entryId -> "PAID" | "PARTIAL" | "DUE"
     */
    fun settlementBadges(entries: List<KhataEntry>): Map<String, String> {
        val totalGot = entries.filter { it.type == "GOT" }.sumOf { it.amt }
        var remaining = totalGot
        val result = mutableMapOf<String, String>()
        entries.sortedBy { it.date }.forEach { e ->
            if (e.type == "GAVE") {
                when {
                    remaining >= e.amt && e.amt > 0 -> {
                        result[e.id] = "PAID"
                        remaining -= e.amt
                    }
                    remaining > 0 -> {
                        result[e.id] = "PARTIAL"
                        remaining = 0.0
                    }
                    else -> result[e.id] = "DUE"
                }
            }
        }
        return result
    }
}

object StaffMath {
    data class MonthSalarySummary(
        val presentDays: Int,
        val halfDays: Double,
        val paidLeaveDays: Int,
        val absentDays: Int,
        val earnedSalary: Double,
        val paidThisMonth: Double,
        val pendingSalary: Double
    )

    fun computeMonthSalary(member: StaffMember, year: Int, month1to12: Int): MonthSalarySummary {
        val prefix = String.format(Locale.US, "%04d-%02d-", year, month1to12)
        val daysInMonth = DateUtils.daysInMonth(year, month1to12)
        var present = 0
        var half = 0.0
        var pl = 0
        var absent = 0

        member.attendance.forEach { (date, status) ->
            if (date.startsWith(prefix)) {
                when (status) {
                    "P" -> present++
                    "H" -> half += 0.5
                    "PL" -> pl++
                    "A" -> absent++
                }
            }
        }

        val effectiveUnits = present + half + pl
        val earned = if (member.salaryType == "DAILY") {
            effectiveUnits * member.baseSalary
        } else {
            val perDay = member.baseSalary / max(1, daysInMonth)
            effectiveUnits * perDay
        }
        val paid = member.payouts
            .filter { it.date.startsWith(prefix) }
            .sumOf { it.amount }
        return MonthSalarySummary(
            presentDays = present,
            halfDays = half,
            paidLeaveDays = pl,
            absentDays = absent,
            earnedSalary = earned,
            paidThisMonth = paid,
            pendingSalary = max(0.0, earned - paid)
        )
    }
}

object LoanMath {
    data class LoanMetrics(
        val emi: Double,
        val totalPayable: Double,
        val totalInterest: Double,
        val paidMonths: Int,
        val remainingMonths: Int,
        val paidAmount: Double,
        val remainingAmount: Double,
        val progressFraction: Float
    )

    fun computeEmi(principal: Double, annualRate: Double, tenureMonths: Int): Double {
        if (principal <= 0 || tenureMonths <= 0) return 0.0
        val monthlyRate = annualRate / 12.0 / 100.0
        if (monthlyRate <= 0.0) return principal / tenureMonths
        val factor = (1.0 + monthlyRate).pow(tenureMonths)
        return (principal * monthlyRate * factor) / (factor - 1.0)
    }

    fun calculateMetrics(loan: LoanItem): LoanMetrics {
        val emi = if (loan.emiAmount > 0.0) loan.emiAmount else computeEmi(loan.principal, loan.annualRate, loan.tenureMonths)
        val totalPayable = emi * max(1, loan.tenureMonths)
        val totalInterest = max(0.0, totalPayable - loan.principal)
        val elapsed = if (loan.autoCountMonths) DateUtils.monthsElapsedSince(loan.startDate) else 0
        val paidMonths = min(loan.tenureMonths, max(loan.manualPaidMonths, elapsed))
        val remainingMonths = max(0, loan.tenureMonths - paidMonths)
        val paidAmt = emi * paidMonths
        val remainingAmt = max(0.0, totalPayable - paidAmt)
        val progress = if (loan.tenureMonths > 0) (paidMonths.toFloat() / loan.tenureMonths).coerceIn(0f, 1f) else 0f
        return LoanMetrics(
            emi = ceil(emi),
            totalPayable = ceil(totalPayable),
            totalInterest = ceil(totalInterest),
            paidMonths = paidMonths,
            remainingMonths = remainingMonths,
            paidAmount = ceil(paidAmt),
            remainingAmount = ceil(remainingAmt),
            progressFraction = progress
        )
    }
}

object PinCrypto {
    private const val ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun hashPin(pin: String): String {
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val hash = pbkdf2(pin.toCharArray(), salt)
        return "v2:${salt.toHex()}:${hash.toHex()}"
    }

    fun verifyPin(pin: String, stored: String): Boolean {
        if (stored.isBlank()) return false
        val parts = stored.split(":")
        if (parts.size != 3 || parts[0] != "v2") return false
        val salt = parts[1].fromHex() ?: return false
        val expected = parts[2].fromHex() ?: return false
        val actual = pbkdf2(pin.toCharArray(), salt)
        return constantTimeEquals(expected, actual)
    }

    private fun pbkdf2(chars: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(chars, salt, ITERATIONS, KEY_LENGTH_BITS)
        val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return skf.generateSecret(spec).encoded
    }

    private fun constantTimeEquals(a: ByteArray, b: ByteArray): Boolean {
        if (a.size != b.size) return false
        var diff = 0
        for (i in a.indices) diff = diff or (a[i].toInt() xor b[i].toInt())
        return diff == 0
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.fromHex(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: Exception) {
            null
        }
    }
}
