package com.smsexpense.tracker.data

import android.content.Context
import android.provider.Telephony
import com.smsexpense.tracker.parser.ParseResult
import com.smsexpense.tracker.parser.SmsParser

/** Reads the device SMS inbox via the content provider and parses transactions out of it. */
class SmsReader(private val context: Context) {

    /** Outcome of an inbox scan, surfaced to the UI for feedback. */
    data class ScanResult(val scanned: Int, val parsed: Int, val inserted: Int)

    suspend fun scanInbox(dao: TransactionDao): ScanResult {
        var scanned = 0
        val parsed = mutableListOf<Transaction>()

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )
        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        )?.use { cursor ->
            val addrIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndexOrThrow(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                scanned++
                val sender = cursor.getString(addrIdx) ?: continue
                val body = cursor.getString(bodyIdx) ?: continue
                val date = cursor.getLong(dateIdx)
                val result = SmsParser.parse(sender, body, date)
                if (result is ParseResult.Success) parsed += result.transaction
            }
        }

        val insertedIds = dao.insertAll(parsed)
        val inserted = insertedIds.count { it != -1L }
        return ScanResult(scanned = scanned, parsed = parsed.size, inserted = inserted)
    }
}
