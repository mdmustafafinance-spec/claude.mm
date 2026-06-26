package com.smsexpense.tracker.util

import java.util.Calendar

/** A named time window the dashboard can filter by. */
enum class Period(val label: String) {
    THIS_MONTH("This Month"),
    LAST_MONTH("Last Month"),
    LAST_7_DAYS("Last 7 Days"),
    ALL_TIME("All Time")
}

data class DateRange(val start: Long, val end: Long)

object DateRanges {
    fun of(period: Period, now: Long = System.currentTimeMillis()): DateRange {
        val cal = Calendar.getInstance().apply { timeInMillis = now }
        return when (period) {
            Period.THIS_MONTH -> {
                val start = startOfMonth(now)
                DateRange(start, now)
            }
            Period.LAST_MONTH -> {
                val startThis = startOfMonth(now)
                val startLast = Calendar.getInstance().apply {
                    timeInMillis = startThis
                    add(Calendar.MONTH, -1)
                }.timeInMillis
                DateRange(startLast, startThis - 1)
            }
            Period.LAST_7_DAYS -> {
                val start = Calendar.getInstance().apply {
                    timeInMillis = now
                    add(Calendar.DAY_OF_YEAR, -7)
                }.timeInMillis
                DateRange(start, now)
            }
            Period.ALL_TIME -> DateRange(0L, now)
        }
    }

    private fun startOfMonth(now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.DAY_OF_MONTH, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
