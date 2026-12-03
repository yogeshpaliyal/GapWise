package com.yogeshpaliyal.gapwise.domain

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/** How long since a milestone's date, and what's coming up. All in calendar days, local time. */
data class MilestoneInfo(
    val since: LocalDate,
    val years: Int,
    /** Months past the last whole year. */
    val months: Int,
    /** Days past the last whole month. */
    val days: Int,
    val totalDays: Long,
    /** The next anniversary, which may be today. */
    val nextAnniversary: LocalDate,
    /** How many years the next anniversary marks. */
    val nextAnniversaryYears: Int,
    val daysToAnniversary: Long,
    /** The next round number of days (100, 500, 1,000, 2,000…), which may be today. */
    val nextRoundDays: Long,
    val nextRoundDate: LocalDate,
    val daysToRound: Long,
) {
    val anniversaryToday: Boolean get() = daysToAnniversary == 0L
    val roundToday: Boolean get() = daysToRound == 0L
}

/** How long until a countdown's date. */
data class CountdownInfo(
    val target: LocalDate,
    /** Whole days left (calendar days for a date-only countdown). */
    val daysLeft: Long,
    val years: Int,
    val months: Int,
    val days: Int,
    /** Counting down to a time of day, not just a date. */
    val hasTime: Boolean = false,
    /** With a time: hours and minutes past the whole days left. */
    val hours: Int = 0,
    val minutes: Int = 0,
    /** With a time: the exact moment. */
    val targetAt: Long = 0,
)

object Milestones {
    fun countdown(target: LocalDate, today: LocalDate): CountdownInfo {
        val p = if (target.isBefore(today)) Period.ZERO else Period.between(today, target)
        return CountdownInfo(
            target = target,
            daysLeft = ChronoUnit.DAYS.between(today, target).coerceAtLeast(0),
            years = p.years, months = p.months, days = p.days,
        )
    }

    /** 100, 500, then every 1,000 days. */
    fun roundAtOrAfter(days: Long): Long = when {
        days <= 100 -> 100
        days <= 500 -> 500
        else -> ((days + 999) / 1000) * 1000
    }

    /** The anniversary in [year]. A 29 February date is marked on 28 February in other years. */
    fun anniversaryIn(since: LocalDate, year: Int): LocalDate =
        since.withYear(year) // withYear already clamps 29 Feb to 28 Feb

    fun info(since: LocalDate, today: LocalDate): MilestoneInfo {
        val p = if (today.isBefore(since)) Period.ZERO else Period.between(since, today)
        val total = ChronoUnit.DAYS.between(since, today).coerceAtLeast(0)

        var years = (today.year - since.year).coerceAtLeast(1)
        var next = anniversaryIn(since, since.year + years)
        if (next.isBefore(today)) {
            years += 1
            next = anniversaryIn(since, since.year + years)
        }

        val round = roundAtOrAfter(total.coerceAtLeast(1))
        return MilestoneInfo(
            since = since,
            years = p.years,
            months = p.months,
            days = p.days,
            totalDays = total,
            nextAnniversary = next,
            nextAnniversaryYears = years,
            daysToAnniversary = ChronoUnit.DAYS.between(today, next),
            nextRoundDays = round,
            nextRoundDate = since.plusDays(round),
            daysToRound = round - total,
        )
    }
}
