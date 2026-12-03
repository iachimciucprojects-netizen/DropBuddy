package com.dropbuddy

import android.content.Context
import android.content.SharedPreferences
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/** What the user entered in settings. Times are minutes after midnight. */
data class Profile(
    val weight: Int,
    val height: Int,
    val age: Int,
    val glass: Int,
    val wake: Int,
    val sleep: Int,
    val remind: Boolean,
)

/** Today's plan and progress. Slot times are minutes in the "water day" (see [Water.dayMinute]). */
data class Day(
    val date: LocalDate,
    val goalMl: Int,
    val glasses: Int,
    val slots: List<Int>,
    val drunk: Int,
    val now: Int,
    val sleep: Int,
) {
    /** Slots whose time has come. */
    val passed get() = slots.count { it <= now }
    val due get() = drunk < passed && drunk < glasses
    val done get() = drunk >= glasses
    val asleep get() = now >= sleep || now < slots.first() - 30
    val next get() = slots.firstOrNull { it > now }
    val interval get() = if (slots.size > 1) slots[1] - slots[0] else 0
}

object Water {
    /** The water day starts at 04:00, so a late evening still counts as "today". */
    private const val DAY_START_H = 4L

    fun prefs(c: Context): SharedPreferences = c.getSharedPreferences("water", Context.MODE_PRIVATE)

    fun profile(c: Context): Profile = prefs(c).run {
        Profile(
            weight = getInt("weight", 70),
            height = getInt("height", 170),
            age = getInt("age", 30),
            glass = getInt("glass", 250),
            wake = getInt("wake", 7 * 60),
            sleep = getInt("sleep", 23 * 60),
            remind = getBoolean("remind", true),
        )
    }

    fun waterDate(t: LocalDateTime = LocalDateTime.now()): LocalDate =
        t.minusHours(DAY_START_H).toLocalDate()

    /** Minutes since midnight of the water day (after midnight continues as 1440+). */
    fun dayMinute(minuteOfDay: Int): Int =
        if (minuteOfDay < DAY_START_H * 60) minuteOfDay + 1440 else minuteOfDay

    /**
     * Daily goal in ml: 30-35 ml per kg depending on age. For a high BMI only half of the weight
     * above BMI 27 counts. Summer months add 10%.
     */
    fun goalMl(p: Profile, date: LocalDate): Int {
        val perKg = when {
            p.age < 30 -> 35.0
            p.age <= 55 -> 32.0
            else -> 30.0
        }
        val h = p.height / 100.0
        val heavy = 27 * h * h
        val weight = if (p.weight > heavy) heavy + (p.weight - heavy) * 0.5 else p.weight.toDouble()
        var ml = weight * perKg
        if (date.monthValue in 6..8) ml *= 1.10
        val rounded = (ml / 50).roundToInt() * 50
        return rounded.coerceIn(1200, 4500)
    }

    fun glasses(p: Profile, goalMl: Int) = max(1, ceil(goalMl / p.glass.toDouble()).toInt())

    /** First glass 15 min after waking, last one an hour before bed, evenly spaced. */
    fun slots(p: Profile, n: Int): List<Int> {
        val start = dayMinute(p.wake) + 15
        var end = dayMinute(p.sleep) - 60
        if (end <= start) end = start + 60
        if (n == 1) return listOf(start)
        return (0 until n).map { start + (end - start) * it / (n - 1) }
    }

    fun today(c: Context, t: LocalDateTime = LocalDateTime.now()): Day {
        val p = profile(c)
        val date = waterDate(t)
        val goal = goalMl(p, date)
        val n = glasses(p, goal)
        return Day(date, goal, n, slots(p, n), drunk(c, date),
            dayMinute(t.hour * 60 + t.minute), dayMinute(p.sleep))
    }

    fun drunk(c: Context, date: LocalDate = waterDate()): Int {
        val pr = prefs(c)
        return if (pr.getString("date", "") == date.toString()) pr.getInt("drunk", 0) else 0
    }

    fun add(c: Context, delta: Int): Int {
        val date = waterDate()
        val v = max(0, drunk(c, date) + delta)
        prefs(c).edit().putString("date", date.toString()).putInt("drunk", v).apply()
        return v
    }

    /** Wall-clock time of the next reminder (today's next slot, or tomorrow's first). */
    fun nextReminderMillis(c: Context): Long {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now()
        val d = today(c, now)
        val base = d.date.atStartOfDay(zone)
        d.next?.let { return base.plusMinutes(it.toLong()).toInstant().toEpochMilli() }
        val tomorrow = d.date.plusDays(1)
        val p = profile(c)
        val first = slots(p, glasses(p, goalMl(p, tomorrow))).first()
        return tomorrow.atStartOfDay(zone).plusMinutes(first.toLong()).toInstant().toEpochMilli()
    }

    fun clock(dayMin: Int): String {
        val m = dayMin % 1440
        return "%02d:%02d".format(m / 60, m % 60)
    }

    fun duration(min: Int): String = when {
        min < 60 -> "$min мин"
        min % 60 == 0 -> "${min / 60} ч"
        else -> "${min / 60} ч ${min % 60} мин"
    }

    fun dateLabel(d: LocalDate): String {
        val ru = Locale.forLanguageTag("ru")
        val wd = d.dayOfWeek.getDisplayName(TextStyle.FULL, ru)
        val mon = d.month.getDisplayName(TextStyle.FULL, ru) // "декабря" form on Android
        return "${wd.replaceFirstChar { it.uppercase() }}, ${d.dayOfMonth} $mon"
    }

}
