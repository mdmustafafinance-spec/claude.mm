package com.smsexpense.tracker.util

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Format {
    private val currency: NumberFormat =
        NumberFormat.getCurrencyInstance(Locale("en", "IN"))

    private val dateFmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault())
    private val dayFmt = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

    fun money(amount: Double): String = currency.format(amount)

    fun dateTime(millis: Long): String = dateFmt.format(Date(millis))

    fun day(millis: Long): String = dayFmt.format(Date(millis))
}
