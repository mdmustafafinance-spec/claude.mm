package com.smsexpense.tracker.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.smsexpense.tracker.data.ExpenseRepository
import com.smsexpense.tracker.parser.ParseResult
import com.smsexpense.tracker.parser.SmsParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Captures incoming SMS in real time. Multi-part messages from the same sender are
 * concatenated before parsing so a split transaction alert is read as one message.
 */
class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent) ?: return
        if (messages.isEmpty()) return

        val sender = messages.first().originatingAddress ?: "Unknown"
        val body = messages.joinToString("") { it.messageBody ?: "" }
        val date = messages.first().timestampMillis

        val result = SmsParser.parse(sender, body, date)
        if (result !is ParseResult.Success) return

        // Persist off the main thread; keep the receiver alive until the insert finishes.
        val pending = goAsync()
        val repo = ExpenseRepository(context.applicationContext)
        CoroutineScope(Dispatchers.IO).launch {
            try {
                repo.insert(result.transaction)
            } finally {
                pending.finish()
            }
        }
    }
}
