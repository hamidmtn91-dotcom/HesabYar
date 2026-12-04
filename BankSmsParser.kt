package ir.hesabyar.accounting.parser

import java.security.MessageDigest

data class ParsedBankMessage(
    val bankName: String,
    val amountToman: Long,
    val type: String,
    val rawText: String,
    val fingerprint: String
)

object BankSmsParser {
    private val amountRegex = Regex(
        """(?i)(?:مبلغ|واریز|برداشت|خرید|انتقال)[^\d۰-۹٠-٩]{0,24}([\d۰-۹٠-٩٬,،]+)\s*(ریال|تومان)"""
    )

    fun parse(text: String, sourceLabel: String, postedAt: Long): ParsedBankMessage? {
        val normalized = normalizeDigits(text)
        if (normalized.isBlank()) return null

        val lower = normalized.lowercase()
        val financialWords = listOf("واریز", "برداشت", "خرید", "انتقال", "کارت", "تراکنش", "مانده")
        if (financialWords.none { lower.contains(it) }) return null

        // پیامک رمز پویا یا هشدار امنیتی نباید به‌عنوان تراکنش ثبت شود.
        val otpWords = listOf("رمز پویا", "رمز یکبار", "رمز یک‌بار", "کد تایید", "کد تأیید")
        if (otpWords.any { lower.contains(it) }) return null

        val match = amountRegex.find(normalized) ?: return null
        val digits = match.groupValues[1].replace(Regex("[^0-9]"), "")
        val amount = digits.toLongOrNull() ?: return null
        if (amount <= 0L) return null

        val currency = match.groupValues[2]
        val toman = if (currency == "ریال") amount / 10L else amount
        if (toman <= 0L) return null

        val type = when {
            listOf("واریز", "دریافت").any { lower.contains(it) } -> "واریز"
            listOf("برداشت", "خرید", "پرداخت").any { lower.contains(it) } -> "برداشت"
            else -> return null // انتقال مبهم را خودکار جهت‌دهی نمی‌کنیم.
        }

        val bank = detectBank("$sourceLabel $normalized")
        val digestInput = "$postedAt|$normalized"
        val fingerprint = MessageDigest.getInstance("SHA-256")
            .digest(digestInput.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

        return ParsedBankMessage(bank, toman, type, text, fingerprint)
    }

    private fun detectBank(value: String): String {
        val banks = listOf(
            "ملت", "ملی", "صادرات", "تجارت", "سپه", "رفاه", "کشاورزی",
            "مسکن", "پاسارگاد", "پارسیان", "سامان", "اقتصاد نوین",
            "شهر", "آینده", "دی", "کارآفرین", "گردشگری", "قوامین",
            "پست بانک", "توسعه تعاون", "سینا", "انصار", "رسالت", "خاورمیانه"
        )
        return banks.firstOrNull { value.contains(it) }?.let { "بانک $it" } ?: "بانک شناسایی‌نشده"
    }

    private fun normalizeDigits(value: String): String {
        val out = StringBuilder(value.length)
        value.forEach { ch ->
            val converted = when (ch) {
                in '۰'..'۹' -> ('0'.code + (ch.code - '۰'.code)).toChar()
                in '٠'..'٩' -> ('0'.code + (ch.code - '٠'.code)).toChar()
                else -> ch
            }
            out.append(converted)
        }
        return out.toString()
    }
}
