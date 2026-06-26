package com.smsexpense.tracker.parser

import com.smsexpense.tracker.data.TxnType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmsParserTest {

    private fun success(sender: String, body: String): com.smsexpense.tracker.data.Transaction {
        val r = SmsParser.parse(sender, body, 1_700_000_000_000L)
        assertTrue("Expected Success for: $body, got $r", r is ParseResult.Success)
        return (r as ParseResult.Success).transaction
    }

    @Test
    fun parsesHdfcDebitWithMerchant() {
        val txn = success(
            "HDFCBK",
            "Rs.499.00 spent on HDFC Bank Card xx1234 at SWIGGY on 12-06-26. Avl bal Rs.5000"
        )
        assertEquals(499.0, txn.amount, 0.001)
        assertEquals(TxnType.DEBIT, txn.type)
        assertEquals("Food & Dining", txn.category)
        assertEquals("1234", txn.account)
    }

    @Test
    fun parsesUpiDebitWithThousandsSeparator() {
        val txn = success(
            "ICICIB",
            "INR 1,250.50 debited from a/c XX5678 on 01-Jun-26 to VPA merchant@okhdfcbank. UPI Ref 123"
        )
        assertEquals(1250.50, txn.amount, 0.001)
        assertEquals(TxnType.DEBIT, txn.type)
        assertEquals("5678", txn.account)
    }

    @Test
    fun parsesCreditAsIncome() {
        val txn = success(
            "SBIINB",
            "Your a/c XX9999 is credited with Rs.50,000.00 on 30-May by SALARY"
        )
        assertEquals(50000.0, txn.amount, 0.001)
        assertEquals(TxnType.CREDIT, txn.type)
    }

    @Test
    fun parsesRupeeSymbol() {
        val txn = success("AXISBK", "₹2,000 debited for AMAZON purchase")
        assertEquals(2000.0, txn.amount, 0.001)
        assertEquals(TxnType.DEBIT, txn.type)
        assertEquals("Shopping", txn.category)
    }

    @Test
    fun ignoresOtpMessage() {
        val r = SmsParser.parse("VM-HDFCBK", "123456 is your OTP for txn of Rs.500. Do not share.", 1L)
        assertTrue(r is ParseResult.Ignored)
    }

    @Test
    fun ignoresPromoWithoutTransaction() {
        val r = SmsParser.parse("PROMO", "Get a loan up to Rs.5,00,000 at low interest! Apply now.", 1L)
        // Has an amount but no debit/credit verb -> ignored
        assertTrue(r is ParseResult.Ignored)
    }

    @Test
    fun ignoresBalanceEnquiry() {
        val r = SmsParser.parse("SBIINB", "Available balance in a/c XX1234 is Rs.12,345.00", 1L)
        assertTrue(r is ParseResult.Ignored)
    }

    @Test
    fun deduplicatesViaStableHash() {
        val a = success("HDFCBK", "Rs.100 spent at CAFE on card xx1")
        val b = success("HDFCBK", "Rs.100 spent at CAFE on card xx1")
        assertEquals(a.smsHash, b.smsHash)
    }
}
