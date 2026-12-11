package com.example.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

data class ComputedLineItem(
    val grossPaisa: Long,
    val discountPaisa: Long,
    val discountBps: Int,
    val afterDiscountPaisa: Long,
    val gstPaisa: Long,
    val gstBps: Int,
    val totalPaisa: Long
)

object MoneyMath {
    /**
     * Parses a user-entered rupee string (e.g., "1,250.50", "500", "99.5") into exact integer paisa
     * without floating-point arithmetic.
     */
    fun parseRupeesToPaisa(raw: String): Long {
        val cleaned = raw.replace(",", "").replace("Rs.", "", ignoreCase = true).trim()
        if (cleaned.isEmpty()) return 0L
        val negative = cleaned.startsWith("-")
        val unsigned = cleaned.removePrefix("-").removePrefix("+")
        val parts = unsigned.split(".")
        val wholeStr = parts.getOrNull(0)?.filter { it.isDigit() }.orEmpty()
        val fracStr = parts.getOrNull(1)?.filter { it.isDigit() }.orEmpty()

        val whole = wholeStr.toLongOrNull() ?: 0L
        val paddedFrac = (fracStr + "00").take(2)
        val paisaPart = paddedFrac.toLongOrNull() ?: 0L
        val total = whole * 100L + paisaPart
        return if (negative) -total else total
    }

    /**
     * Parses a percentage string (e.g., "18", "2.5", "17.50") into integer basis points (1% = 100 bps).
     */
    fun parsePercentToBps(raw: String): Int {
        val cleaned = raw.replace("%", "").trim()
        if (cleaned.isEmpty()) return 0
        val parts = cleaned.split(".")
        val whole = parts.getOrNull(0)?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        val fracStr = parts.getOrNull(1)?.filter { it.isDigit() }.orEmpty()
        val frac = (fracStr + "00").take(2).toIntOrNull() ?: 0
        return (whole * 100 + frac).coerceIn(0, 10000)
    }

    /**
     * Computes exact integer-paisa invoice line amounts with half-up rounding.
     */
    fun computeLineAmounts(
        qty: Long,
        ratePaisa: Long,
        discountBps: Int,
        explicitDiscountPaisa: Long?,
        gstBps: Int,
        withGst: Boolean
    ): ComputedLineItem {
        val safeQty = qty.coerceAtLeast(0L)
        val safeRate = ratePaisa.coerceAtLeast(0L)
        val gross = safeQty * safeRate
        val safeDiscBps = discountBps.coerceIn(0, 10000)
        val computedDisc = if (explicitDiscountPaisa != null) {
            explicitDiscountPaisa.coerceIn(0L, gross)
        } else {
            (gross * safeDiscBps + 5000L) / 10000L
        }
        val effectiveDiscBps = if (explicitDiscountPaisa != null && gross > 0L) {
            ((computedDisc * 10000L + gross / 2L) / gross).toInt().coerceIn(0, 10000)
        } else {
            safeDiscBps
        }
        val afterDiscount = (gross - computedDisc).coerceAtLeast(0L)
        val safeGstBps = if (withGst) gstBps.coerceIn(0, 10000) else 0
        val gst = if (withGst && safeGstBps > 0) {
            (afterDiscount * safeGstBps + 5000L) / 10000L
        } else {
            0L
        }
        val total = afterDiscount + gst
        return ComputedLineItem(
            grossPaisa = gross,
            discountPaisa = computedDisc,
            discountBps = effectiveDiscBps,
            afterDiscountPaisa = afterDiscount,
            gstPaisa = gst,
            gstBps = safeGstBps,
            totalPaisa = total
        )
    }

    fun formatPkr(paisa: Long, alwaysShowDecimals: Boolean = false): String {
        val negative = paisa < 0L
        val absPaisa = abs(paisa)
        val whole = absPaisa / 100L
        val frac = (absPaisa % 100L).toInt()
        val nf = NumberFormat.getIntegerInstance(Locale.US)
        val wholeFormatted = nf.format(whole)
        val numberStr = if (alwaysShowDecimals || frac != 0) {
            "$wholeFormatted.${frac.toString().padStart(2, '0')}"
        } else {
            wholeFormatted
        }
        return if (negative) "-Rs. $numberStr" else "Rs. $numberStr"
    }

    fun formatPaisaAsInput(paisa: Long): String {
        if (paisa == 0L) return ""
        val whole = paisa / 100L
        val frac = (paisa % 100L).toInt()
        return if (frac == 0) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
    }

    fun formatBpsPercent(bps: Int): String {
        val whole = bps / 100
        val frac = bps % 100
        return when {
            frac == 0 -> "$whole%"
            frac % 10 == 0 -> "$whole.${frac / 10}%"
            else -> "$whole.${frac.toString().padStart(2, '0')}%"
        }
    }

    fun formatBpsAsInput(bps: Int): String {
        if (bps == 0) return "0"
        val whole = bps / 100
        val frac = bps % 100
        return when {
            frac == 0 -> whole.toString()
            frac % 10 == 0 -> "$whole.${frac / 10}"
            else -> "$whole.${frac.toString().padStart(2, '0')}"
        }
    }

    fun formatDate(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }

    fun formatDateTime(millis: Long): String {
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return sdf.format(Date(millis))
    }
}
