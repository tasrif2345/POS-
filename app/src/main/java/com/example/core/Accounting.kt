package com.example.core

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class AppLanguage(val code: String) {
    BN("bn"),
    EN("en");

    companion object {
        fun fromCode(code: String): AppLanguage = if (code == "en") EN else BN
    }
}

enum class DiscountType {
    FIXED,
    PERCENT
}

enum class TaxMode {
    EXCLUSIVE,
    INCLUSIVE
}

/**
 * Pure integer accounting engine.
 * - Money is strictly stored and calculated in integer paisa (100 paisa = 1 BDT).
 * - Quantities are strictly stored as fixed-point milli-units (1000 milli = 1.000 unit).
 * - Rates/percentages are stored in basis points (100 bps = 1.00%, 10000 bps = 100.00%).
 */
object Accounting {
    private const val BENGALI_DIGITS = "০১২৩৪৫৬৭৮৯"

    /** Converts Bengali digits (০-৯) to ASCII digits (0-9) and strips common separators. */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = BENGALI_DIGITS.indexOf(ch)
            if (idx >= 0) {
                sb.append(('0' + idx))
            } else {
                sb.append(ch)
            }
        }
        return sb.toString().trim()
    }

    /** Formats ASCII digits in a string into Bengali digits if language is BN. */
    fun localizeDigits(text: String, language: AppLanguage): String {
        if (language != AppLanguage.BN) return text
        val sb = StringBuilder(text.length)
        for (ch in text) {
            if (ch in '0'..'9') {
                sb.append(BENGALI_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Parses a decimal BDT string (accepting Bengali or English digits) into integer paisa with half-up rounding. */
    fun parseMoneyToPaisa(input: String): Long? {
        val clean = normalizeDigits(input)
            .replace(",", "")
            .replace("৳", "")
            .replace("BDT", "", ignoreCase = true)
            .trim()
        if (clean.isEmpty()) return 0L
        val negative = clean.startsWith("-")
        val unsigned = if (negative) clean.substring(1) else clean
        if (!unsigned.matches(Regex("^\\d+(\\.\\d{0,4})?$"))) return null
        val parts = unsigned.split(".")
        val whole = parts[0].toLongOrNull() ?: return null
        val fracRaw = if (parts.size > 1) parts[1] else ""
        val fracPadded = (fracRaw + "000").take(3)
        val fracMilli = fracPadded.toLongOrNull() ?: return null
        // Half-up rounding from 3rd decimal digit to paisa
        val paisaFrac = (fracMilli + 5L) / 10L
        val total = whole * 100L + paisaFrac
        return if (negative) -total else total
    }

    /** Parses decimal quantity string (accepting Bengali/English digits) into milli-units (x1000). */
    fun parseQtyToMilli(input: String): Long? {
        val clean = normalizeDigits(input).replace(",", "").trim()
        if (clean.isEmpty()) return null
        if (!clean.matches(Regex("^\\d+(\\.\\d{0,3})?$"))) return null
        val parts = clean.split(".")
        val whole = parts[0].toLongOrNull() ?: return null
        val fracRaw = if (parts.size > 1) parts[1] else ""
        val fracPadded = (fracRaw + "000").take(3)
        val frac = fracPadded.toLongOrNull() ?: return null
        return whole * 1000L + frac
    }

    /** Parses percentage string (e.g. "5", "7.5", "১২.৫") into basis points (x100). */
    fun parsePercentToBps(input: String): Int? {
        val clean = normalizeDigits(input).replace("%", "").trim()
        if (clean.isEmpty()) return 0
        if (!clean.matches(Regex("^\\d+(\\.\\d{0,2})?$"))) return null
        val parts = clean.split(".")
        val whole = parts[0].toIntOrNull() ?: return null
        val fracRaw = if (parts.size > 1) parts[1] else ""
        val fracPadded = (fracRaw + "00").take(2)
        val frac = fracPadded.toIntOrNull() ?: return null
        val bps = whole * 100 + frac
        return if (bps in 0..10000) bps else null
    }

    /** Formats paisa as South Asian / Bangladesh grouped currency string: `১,২৫০.০০ ৳` (BN) or `৳1,250.00` (EN). */
    fun formatMoney(paisa: Long, language: AppLanguage, includeSymbol: Boolean = true): String {
        val negative = paisa < 0
        val absPaisa = abs(paisa)
        val taka = absPaisa / 100L
        val remPaisa = absPaisa % 100L
        val grouped = formatBangladeshiGrouping(taka)
        val raw = "$grouped.${remPaisa.toString().padStart(2, '0')}"
        val localized = localizeDigits(raw, language)
        val signed = if (negative) "-$localized" else localized
        return if (!includeSymbol) {
            signed
        } else if (language == AppLanguage.BN) {
            "$signed ৳"
        } else {
            "৳$signed"
        }
    }

    /** Formats integer taka using Bangladeshi lakh/crore grouping (e.g., 1,25,000). */
    fun formatBangladeshiGrouping(value: Long): String {
        val s = value.toString()
        if (s.length <= 3) return s
        val lastThree = s.takeLast(3)
        var rest = s.dropLast(3)
        val parts = mutableListOf<String>()
        while (rest.length > 2) {
            parts.add(0, rest.takeLast(2))
            rest = rest.dropLast(2)
        }
        if (rest.isNotEmpty()) parts.add(0, rest)
        parts.add(lastThree)
        return parts.joinToString(",")
    }

    /** Plain editable decimal string in English digits for text inputs. */
    fun paisaToInputString(paisa: Long): String {
        val taka = paisa / 100L
        val rem = abs(paisa % 100L)
        return if (rem == 0L) taka.toString() else "$taka.${rem.toString().padStart(2, '0').trimEnd('0')}"
    }

    fun milliToString(milli: Long, language: AppLanguage = AppLanguage.EN): String {
        val negative = milli < 0
        val absM = abs(milli)
        val whole = absM / 1000L
        val frac = absM % 1000L
        val raw = if (frac == 0L) {
            whole.toString()
        } else {
            "$whole.${frac.toString().padStart(3, '0').trimEnd('0')}"
        }
        val signed = if (negative) "-$raw" else raw
        return localizeDigits(signed, language)
    }

    fun milliToInputString(milli: Long): String = milliToString(milli, AppLanguage.EN)

    fun bpsToString(bps: Int, language: AppLanguage = AppLanguage.EN): String {
        val whole = bps / 100
        val frac = bps % 100
        val raw = if (frac == 0) "$whole%" else "$whole.${frac.toString().padStart(2, '0').trimEnd('0')}%"
        return localizeDigits(raw, language)
    }

    /** Exact half-up division for non-negative integers. */
    fun divRoundHalfUp(numerator: Long, denominator: Long): Long {
        if (denominator == 0L) return 0L
        val sign = if ((numerator < 0) xor (denominator < 0)) -1L else 1L
        val n = abs(numerator)
        val d = abs(denominator)
        return sign * ((n + (d / 2L)) / d)
    }

    /** Line gross amount = qtyMilli * unitPricePaisa / 1000 (half-up). */
    fun calculateLineGrossPaisa(qtyMilli: Long, unitPricePaisa: Long): Long {
        return divRoundHalfUp(qtyMilli * unitPricePaisa, 1000L)
    }

    /** Calculate percentage of an amount using basis points (half-up). */
    fun calculateBpsAmount(amountPaisa: Long, bps: Int): Long {
        if (bps <= 0 || amountPaisa <= 0L) return 0L
        return divRoundHalfUp(amountPaisa * bps.toLong(), 10000L)
    }

    /** Calculate discount paisa capped to [0, maxAmountPaisa]. */
    fun calculateDiscountPaisa(basePaisa: Long, type: DiscountType, value: Long): Long {
        if (basePaisa <= 0L || value <= 0L) return 0L
        val raw = when (type) {
            DiscountType.FIXED -> value
            DiscountType.PERCENT -> calculateBpsAmount(basePaisa, value.coerceAtMost(10000L).toInt())
        }
        return raw.coerceIn(0L, basePaisa)
    }

    data class BillTotals(
        val subtotalPaisa: Long,
        val itemDiscountTotalPaisa: Long,
        val billDiscountPaisa: Long,
        val netTaxablePaisa: Long,
        val taxPaisa: Long,
        val preRoundingTotalPaisa: Long,
        val roundingPaisa: Long,
        val grandTotalPaisa: Long,
        val netSalesExTaxPaisa: Long
    )

    /**
     * Computes invoice totals accurately in integer paisa.
     * Supports EXCLUSIVE and INCLUSIVE tax and optional whole-taka rounding.
     */
    fun calculateBillTotals(
        lineGrosses: List<Long>,
        lineDiscounts: List<Long>,
        billDiscountType: DiscountType,
        billDiscountValue: Long,
        taxEnabled: Boolean,
        taxRateBps: Int,
        taxMode: TaxMode,
        roundToWholeTaka: Boolean
    ): BillTotals {
        val subtotal = lineGrosses.sum()
        val itemDiscounts = lineDiscounts.zip(lineGrosses).sumOf { (d, g) -> d.coerceIn(0L, g) }
        val afterItemDiscount = (subtotal - itemDiscounts).coerceAtLeast(0L)
        val billDiscount = calculateDiscountPaisa(afterItemDiscount, billDiscountType, billDiscountValue)
        val discountedTotal = (afterItemDiscount - billDiscount).coerceAtLeast(0L)

        val taxPaisa: Long
        val preRoundingTotal: Long
        val netSalesExTax: Long

        if (!taxEnabled || taxRateBps <= 0) {
            taxPaisa = 0L
            preRoundingTotal = discountedTotal
            netSalesExTax = discountedTotal
        } else if (taxMode == TaxMode.EXCLUSIVE) {
            taxPaisa = calculateBpsAmount(discountedTotal, taxRateBps)
            preRoundingTotal = discountedTotal + taxPaisa
            netSalesExTax = discountedTotal
        } else {
            // Inclusive: discountedTotal already contains tax -> tax = total * rate / (10000 + rate)
            taxPaisa = divRoundHalfUp(discountedTotal * taxRateBps.toLong(), 10000L + taxRateBps.toLong())
            preRoundingTotal = discountedTotal
            netSalesExTax = discountedTotal - taxPaisa
        }

        val roundingPaisa = if (roundToWholeTaka) {
            val rounded = divRoundHalfUp(preRoundingTotal, 100L) * 100L
            rounded - preRoundingTotal
        } else {
            0L
        }

        return BillTotals(
            subtotalPaisa = subtotal,
            itemDiscountTotalPaisa = itemDiscounts,
            billDiscountPaisa = billDiscount,
            netTaxablePaisa = netSalesExTax,
            taxPaisa = taxPaisa,
            preRoundingTotalPaisa = preRoundingTotal,
            roundingPaisa = roundingPaisa,
            grandTotalPaisa = preRoundingTotal + roundingPaisa,
            netSalesExTaxPaisa = netSalesExTax
        )
    }

    /**
     * Moving weighted average cost calculation.
     * If existing stock <= 0 (e.g. negative stock allowed or opening balance), adopts the incoming unit cost.
     */
    fun calculateMovingWeightedAverageCost(
        existingQtyMilli: Long,
        existingCostPaisa: Long,
        incomingQtyMilli: Long,
        incomingCostPaisa: Long
    ): Long {
        if (incomingQtyMilli <= 0L) return existingCostPaisa
        if (existingQtyMilli <= 0L) return incomingCostPaisa
        val existingValue = existingQtyMilli * existingCostPaisa
        val incomingValue = incomingQtyMilli * incomingCostPaisa
        val totalQty = existingQtyMilli + incomingQtyMilli
        return divRoundHalfUp(existingValue + incomingValue, totalQty)
    }

    /** Format UTC epoch millis in local device timezone for readable display. */
    fun formatDateTime(utcMillis: Long, language: AppLanguage): String {
        val pattern = "dd MMM yyyy, hh:mm a"
        val formatted = SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(utcMillis))
        return localizeDigits(formatted, language)
    }

    fun formatDate(utcMillis: Long, language: AppLanguage): String {
        val pattern = "dd MMM yyyy"
        val formatted = SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(utcMillis))
        return localizeDigits(formatted, language)
    }

    fun formatTime(utcMillis: Long, language: AppLanguage): String {
        val pattern = "hh:mm a"
        val formatted = SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(utcMillis))
        return localizeDigits(formatted, language)
    }

    fun startOfTodayUtcMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysAgoUtcMillis(days: Int): Long {
        return startOfTodayUtcMillis() - (days.toLong() * 86_400_000L)
    }

    fun roundToWholePaisaDouble(v: Double): Long = (v * 100.0).roundToLong()
}
