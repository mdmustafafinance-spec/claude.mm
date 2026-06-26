package com.smsexpense.tracker.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/** Aggregated spend for a single category, used by the dashboard breakdown. */
data class CategoryTotal(val category: String, val total: Double)

@Dao
interface TransactionDao {

    /** Ignores rows whose smsHash already exists, making re-scans idempotent. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(txn: Transaction): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(txns: List<Transaction>): List<Long>

    @Update
    suspend fun update(txn: Transaction)

    @Query("SELECT * FROM transactions ORDER BY dateMillis DESC")
    fun observeAll(): Flow<List<Transaction>>

    @Query("SELECT * FROM transactions WHERE dateMillis BETWEEN :start AND :end ORDER BY dateMillis DESC")
    fun observeBetween(start: Long, end: Long): Flow<List<Transaction>>

    @Query(
        "SELECT category, SUM(amount) AS total FROM transactions " +
            "WHERE type = 'DEBIT' AND dateMillis BETWEEN :start AND :end " +
            "GROUP BY category ORDER BY total DESC"
    )
    fun observeCategoryTotals(start: Long, end: Long): Flow<List<CategoryTotal>>

    @Query(
        "SELECT COALESCE(SUM(amount), 0) FROM transactions " +
            "WHERE type = :type AND dateMillis BETWEEN :start AND :end"
    )
    fun observeSum(type: TxnType, start: Long, end: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int
}
