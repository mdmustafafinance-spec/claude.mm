package com.smsexpense.tracker.data

import android.content.Context
import kotlinx.coroutines.flow.Flow

/** Single entry point the UI and receivers use to read/write transactions. */
class ExpenseRepository(context: Context) {

    private val dao = AppDatabase.get(context).transactionDao()
    private val reader = SmsReader(context)

    fun observeAll(): Flow<List<Transaction>> = dao.observeAll()

    fun observeBetween(start: Long, end: Long): Flow<List<Transaction>> =
        dao.observeBetween(start, end)

    fun observeCategoryTotals(start: Long, end: Long): Flow<List<CategoryTotal>> =
        dao.observeCategoryTotals(start, end)

    fun observeSpent(start: Long, end: Long): Flow<Double> =
        dao.observeSum(TxnType.DEBIT, start, end)

    fun observeReceived(start: Long, end: Long): Flow<Double> =
        dao.observeSum(TxnType.CREDIT, start, end)

    suspend fun scanInbox(): SmsReader.ScanResult = reader.scanInbox(dao)

    suspend fun insert(txn: Transaction): Long = dao.insert(txn)

    suspend fun updateCategory(txn: Transaction, category: String) =
        dao.update(txn.copy(category = category, userEdited = true))
}
