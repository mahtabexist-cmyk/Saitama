package com.example.domain

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Timezone-safe date utility operating on local calendar dates represented as UTC-normalized
 * epoch days (days since 1970-01-01). Works cleanly from Android API 24+ without desugaring.
 */
object DateUtils {
    private const val MILLIS_PER_DAY = 86_400_000L

    private val BN_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    private val BN_MONTHS = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )
    private val BN_DAYS = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    fun todayEpochDay(): Long {
        val local = Calendar.getInstance()
        return toEpochDay(
            year = local.get(Calendar.YEAR),
            month1To12 = local.get(Calendar.MONTH) + 1,
            dayOfMonth = local.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun toEpochDay(year: Int, month1To12: Int, dayOfMonth: Int): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1To12 - 1)
            set(Calendar.DAY_OF_MONTH, dayOfMonth)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return utc.timeInMillis / MILLIS_PER_DAY
    }

    fun epochDayToUtcMillis(epochDay: Long): Long = epochDay * MILLIS_PER_DAY

    fun utcMillisToEpochDay(utcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = utcMillis
        }
        return toEpochDay(
            year = utc.get(Calendar.YEAR),
            month1To12 = utc.get(Calendar.MONTH) + 1,
            dayOfMonth = utc.get(Calendar.DAY_OF_MONTH)
        )
    }

    fun formatEpochDay(epochDay: Long, pattern: String = "dd MMM yyyy"): String {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDayToUtcMillis(epochDay)
        }
        val formatter = SimpleDateFormat(pattern, Locale.ENGLISH).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return formatter.format(utc.time)
    }

    fun formatShortDate(epochDay: Long): String = formatEpochDay(epochDay, "dd MMM")

    fun toBnNum(value: Number): String = toBnNum(value.toString())

    fun toBnNum(raw: String): String {
        val sb = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch in '0'..'9') {
                sb.append(BN_DIGITS[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun formatBnDate(
        epochDay: Long,
        includeYear: Boolean = false,
        includeWeekday: Boolean = false
    ): String {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDayToUtcMillis(epochDay)
        }
        val day = toBnNum(utc.get(Calendar.DAY_OF_MONTH))
        val month = BN_MONTHS[utc.get(Calendar.MONTH)]
        val year = toBnNum(utc.get(Calendar.YEAR))
        val weekday = BN_DAYS[utc.get(Calendar.DAY_OF_WEEK) - 1]
        return buildString {
            append("$day $month")
            if (includeYear) append(" $year")
            if (includeWeekday) append(" ($weekday)")
        }
    }

    /**
     * Returns Monday..Sunday epochDay bounds for the week containing [referenceEpochDay].
     */
    fun weekBoundsEpochDays(referenceEpochDay: Long = todayEpochDay()): Pair<Long, Long> {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDayToUtcMillis(referenceEpochDay)
        }
        // Calendar.DAY_OF_WEEK: Sunday=1, Monday=2, ..., Saturday=7
        val dayOfWeek = utc.get(Calendar.DAY_OF_WEEK)
        val daysSinceMonday = (dayOfWeek + 5) % 7
        val monday = referenceEpochDay - daysSinceMonday
        val sunday = monday + 6L
        return monday to sunday
    }

    fun formatTimerClock(secondsLeft: Int): String {
        val safe = secondsLeft.coerceAtLeast(0)
        val mins = safe / 60
        val secs = safe % 60
        return String.format(Locale.US, "%02d:%02d", mins, secs)
    }

    fun formatHoursMinutes(totalSeconds: Long): String {
        val totalMinutes = (totalSeconds / 60L).coerceAtLeast(0L)
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return "${hours}h ${mins}m"
    }

    fun yearMonthKey(epochDay: Long): Pair<Int, Int> {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            timeInMillis = epochDayToUtcMillis(epochDay)
        }
        return utc.get(Calendar.YEAR) to (utc.get(Calendar.MONTH) + 1)
    }

    fun monthBoundsEpochDays(year: Int, month1To12: Int): Pair<Long, Long> {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1To12 - 1)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val firstDay = utc.timeInMillis / MILLIS_PER_DAY
        val maxDay = utc.getActualMaximum(Calendar.DAY_OF_MONTH)
        val lastDay = firstDay + (maxDay - 1).toLong()
        return firstDay to lastDay
    }

    fun subtractMonths(year: Int, month1To12: Int, deltaMonths: Int): Pair<Int, Int> {
        val totalMonths = year * 12 + (month1To12 - 1) - deltaMonths
        val newYear = totalMonths / 12
        val newMonth = (totalMonths % 12 + 12) % 12 + 1
        return newYear to newMonth
    }

    fun monthShortName(month1To12: Int): String {
        val names = arrayOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
        return names.getOrElse((month1To12 - 1).coerceIn(0, 11)) { "Jan" }
    }
}
