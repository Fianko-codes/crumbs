package com.crumbs.sweep

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/**
 * Whether US shares are trading. Tokenized stocks trade around the clock and drift from the share
 * price when Wall Street is shut, so the receipt says which it was.
 *
 * Regular hours only, Monday to Friday, 9:30 to 16:00 in New York. Exchange holidays are not known
 * here, so a holiday reads as open.
 */
object UsMarket {
    private val newYork = ZoneId.of("America/New_York")
    private val opens = LocalTime.of(9, 30)
    private val closes = LocalTime.of(16, 0)

    fun isOpen(at: Instant): Boolean {
        val now = at.atZone(newYork)
        if (now.dayOfWeek == DayOfWeek.SATURDAY || now.dayOfWeek == DayOfWeek.SUNDAY) return false
        val time = now.toLocalTime()
        return !time.isBefore(opens) && time.isBefore(closes)
    }
}
