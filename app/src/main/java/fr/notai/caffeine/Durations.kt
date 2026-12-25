package fr.notai.caffeine

import android.content.Context

/** A duration in minutes. [NO_LIMIT] means "until I turn it off". */
const val NO_LIMIT = 0

const val MINUTE_MS = 60_000L

/** Rounds up, so the last minute shows as "1 min" and never as "0 min". */
fun minutesLeft(leftMs: Long): Int = ((leftMs + MINUTE_MS - 1) / MINUTE_MS).toInt().coerceAtLeast(1)

/** How long until [minutesLeft] changes. */
fun msUntilNextMinute(leftMs: Long): Long = (leftMs - 1).mod(MINUTE_MS) + 1

fun Context.durationText(minutes: Int): String {
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0 -> getString(R.string.duration_minutes, rest)
        rest == 0 -> getString(R.string.duration_hours, hours)
        else -> getString(R.string.duration_hours_minutes, hours, rest)
    }
}

fun Context.timeLeftText(leftMs: Long): String =
    getString(R.string.time_left, durationText(minutesLeft(leftMs)))
