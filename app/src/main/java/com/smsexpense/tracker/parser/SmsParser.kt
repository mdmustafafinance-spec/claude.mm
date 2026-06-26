package com.smsexpense.tracker.parser

import com.smsexpense.tracker.data.Transaction
import com.smsexpense.tracker.data.TxnType
import java.security.MessageDigest

/** Result of attempting to parse a single SMS into a transaction. */
sealed interface ParseResult {
    data class Success(val transaction: Transaction) : ParseResult
    /** The SMS was not a financial/transaction message and was skipped. */
    data class Ignored(val reason: String) : ParseResult
}

/**
 * Parses bank / wallet / card transaction SMS into structured [Transaction]s.
 *
 * The parser is deliberately format-tolerant: banks differ widely in wording, so it
 * works off a small set of orthogonal signals — a currency amount, a debit/credit
 * keyword, and an optional merchant phrase — rather than per-bank templates.
 */
object SmsParser {

    // Rs. 1,234.56  |  INR 1234  |  ₹1,234.00  |  1,234.56 INR
    private val amountRegex = Regex(
        """(?:(?:rs|inr|mrp)\.?\s*|₹\s*)([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)|""" +
            """([0-9]{1,3}(?:,[0-9]{2,3})*(?:\.[0-9]{1,2})?)\s*(?:rs|inr)\b""",
        RegexOption.IGNORE_CASE
    )

    private val debitKeywords = listOf(
        "debited", "debit", "spent", "paid", "withdrawn", "purchase", "purchased",
        "deducted", "sent to", "txn of", "charged", "payment of"
    )
    private val creditKeywords = listOf(
        "credited", "credit", "received", "deposited", "refund", "refunded", "added to"
    )

    // Phrases that introduce the counterparty / merchant.
    private val merchantRegexes = listOf(
        Regex("""\bat\s+([A-Za-z0-9&@.\-_ ]{2,40}?)(?:\s+on\b|\.|,|;|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bto\s+(?:VPA\s+)?([A-Za-z0-9&@.\-_ ]{2,40}?)(?:\s+on\b|\.|,|;|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bfor\s+([A-Za-z0-9&@.\-_ ]{2,40}?)(?:\s+on\b|\.|,|;|$)""", RegexOption.IGNORE_CASE),
        Regex("""\bVPA\s+([A-Za-z0-9@.\-_]{2,40})""", RegexOption.IGNORE_CASE),
        Regex("""\binfo[:\- ]+([A-Za-z0-9&@.\-_ ]{2,40}?)(?:\.|,|;|$)""", RegexOption.IGNORE_CASE)
    )

    // a/c XX1234  |  A/C no. xxxx5678  |  card ending 1234
    private val accountRegex = Regex(
        """(?:a/?c|acct|account|card)(?:\s*(?:no|number|ending|ending\s*in))?\.?\s*[:#]?\s*(?:x+|\*+)?\s*(\d{3,4})""",
        RegexOption.IGNORE_CASE
    )

    // OTP / verification messages: ALWAYS ignored. These frequently quote a transaction
    // amount ("OTP for txn of Rs.500"), so they must override any debit/credit keyword.
    private val hardIgnoreKeywords = listOf(
        "otp", "one time password", "one-time password", "verification code",
        "is your code", "is your password"
    )

    // Informational / promotional messages: ignored only when there is no actual
    // debit/credit verb (e.g. a balance enquiry, a loan offer that mentions an amount).
    private val softIgnoreKeywords = listOf(
        "will expire", "e-mandate", "balance is", "avl bal", "available balance",
        "min balance", "due date", "bill of", "statement", "apply now", "offer"
    )

    fun parse(sender: String, body: String, dateMillis: Long): ParseResult {
        val lower = body.lowercase()

        // OTP / verification messages are never expenses, even when they quote an amount.
        if (hardIgnoreKeywords.any { lower.contains(it) }) {
            return ParseResult.Ignored("verification/otp message")
        }

        // Informational messages (balance, offers) are skipped unless a real txn verb is present.
        val hasTxnVerb = debitKeywords.any { lower.contains(it) } || creditKeywords.any { lower.contains(it) }
        if (softIgnoreKeywords.any { lower.contains(it) } && !hasTxnVerb) {
            return ParseResult.Ignored("non-transactional (promo/info)")
        }

        val amount = extractAmount(body) ?: return ParseResult.Ignored("no amount found")

        val type = when {
            // Order matters: "credited" must be checked before "debit" substring traps.
            creditKeywords.any { lower.contains(it) } && debitKeywords.none { lower.contains(it) } -> TxnType.CREDIT
            debitKeywords.any { lower.contains(it) } -> TxnType.DEBIT
            creditKeywords.any { lower.contains(it) } -> TxnType.CREDIT
            else -> return ParseResult.Ignored("no debit/credit signal")
        }

        val merchant = extractMerchant(body) ?: defaultMerchant(sender, type)
        val account = accountRegex.find(body)?.groupValues?.getOrNull(1)
        val category = Categorizer.categorize(merchant, body)

        val txn = Transaction(
            smsHash = hash(sender, body, dateMillis),
            amount = amount,
            type = type,
            merchant = merchant.trim().take(60),
            category = category,
            account = account,
            sender = sender,
            rawBody = body,
            dateMillis = dateMillis
        )
        return ParseResult.Success(txn)
    }

    internal fun extractAmount(body: String): Double? {
        val match = amountRegex.find(body) ?: return null
        val raw = (match.groupValues[1].ifBlank { match.groupValues[2] }).replace(",", "")
        return raw.toDoubleOrNull()?.takeIf { it > 0 }
    }

    private fun extractMerchant(body: String): String? {
        for (regex in merchantRegexes) {
            val m = regex.find(body)?.groupValues?.getOrNull(1)?.trim()
            if (!m.isNullOrBlank() && m.length >= 2 && !m.equals("a", true)) {
                return m.removeSuffix(".").trim()
            }
        }
        return null
    }

    private fun defaultMerchant(sender: String, type: TxnType): String {
        val cleaned = sender.filter { it.isLetter() }
        return if (cleaned.length >= 2) cleaned else if (type == TxnType.CREDIT) "Income" else "Unknown"
    }

    private fun hash(sender: String, body: String, dateMillis: Long): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$sender|$body|$dateMillis".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
