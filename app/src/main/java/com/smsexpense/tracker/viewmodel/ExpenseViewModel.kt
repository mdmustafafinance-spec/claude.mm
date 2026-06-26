package com.smsexpense.tracker.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.smsexpense.tracker.data.CategoryTotal
import com.smsexpense.tracker.data.ExpenseRepository
import com.smsexpense.tracker.data.SmsReader
import com.smsexpense.tracker.data.Transaction
import com.smsexpense.tracker.util.DateRanges
import com.smsexpense.tracker.util.Period
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Transient one-shot messages (e.g. scan results) surfaced as a snackbar. */
data class UiMessage(val text: String, val id: Long = System.nanoTime())

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseViewModel(private val repo: ExpenseRepository) : ViewModel() {

    private val _period = MutableStateFlow(Period.THIS_MONTH)
    val period: StateFlow<Period> = _period.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _message = MutableStateFlow<UiMessage?>(null)
    val message: StateFlow<UiMessage?> = _message.asStateFlow()

    val transactions: StateFlow<List<Transaction>> =
        _period.flatMapLatest { p ->
            val r = DateRanges.of(p)
            repo.observeBetween(r.start, r.end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categoryTotals: StateFlow<List<CategoryTotal>> =
        _period.flatMapLatest { p ->
            val r = DateRanges.of(p)
            repo.observeCategoryTotals(r.start, r.end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val totalSpent: StateFlow<Double> =
        _period.flatMapLatest { p ->
            val r = DateRanges.of(p)
            repo.observeSpent(r.start, r.end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    val totalReceived: StateFlow<Double> =
        _period.flatMapLatest { p ->
            val r = DateRanges.of(p)
            repo.observeReceived(r.start, r.end)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    fun setPeriod(p: Period) {
        _period.value = p
    }

    fun consumeMessage() {
        _message.value = null
    }

    /** Triggered after SMS permission is granted, and from the manual refresh button. */
    fun scanInbox() {
        if (_scanning.value) return
        _scanning.value = true
        viewModelScope.launch {
            try {
                val result: SmsReader.ScanResult = repo.scanInbox()
                _message.value = UiMessage(
                    "Scanned ${result.scanned} SMS · ${result.inserted} new transaction" +
                        if (result.inserted == 1) "" else "s"
                )
            } catch (e: SecurityException) {
                _message.value = UiMessage("SMS permission needed to scan messages")
            } catch (e: Exception) {
                _message.value = UiMessage("Scan failed: ${e.message}")
            } finally {
                _scanning.value = false
            }
        }
    }

    fun updateCategory(txn: Transaction, category: String) {
        viewModelScope.launch { repo.updateCategory(txn, category) }
    }

    class Factory(private val repo: ExpenseRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ExpenseViewModel(repo) as T
    }
}
