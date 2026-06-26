package com.smsexpense.tracker

import android.app.Application
import com.smsexpense.tracker.data.ExpenseRepository

class ExpenseApp : Application() {
    // App-wide singleton repository, created lazily on first use.
    val repository: ExpenseRepository by lazy { ExpenseRepository(this) }
}
