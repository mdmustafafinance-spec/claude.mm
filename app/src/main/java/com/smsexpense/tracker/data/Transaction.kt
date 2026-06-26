package com.smsexpense.tracker.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Whether money left (DEBIT) or entered (CREDIT) the account. */
enum class TxnType { DEBIT, CREDIT }

/**
 * A single financial transaction parsed out of an SMS.
 *
 * [smsHash] is a stable hash of the originating message (sender + body + timestamp)
 * and is uniquely indexed so re-scanning the inbox never produces duplicates.
 */
@Entity(
    tableName = "transactions",
    indices = [Index(value = ["smsHash"], unique = true)]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val smsHash: String,
    val amount: Double,
    val type: TxnType,
    val merchant: String,
    val category: String,
    val account: String?,
    val sender: String,
    val rawBody: String,
    /** Epoch millis when the SMS was received. */
    val dateMillis: Long,
    /** User can override the auto-assigned category. */
    val userEdited: Boolean = false
)
