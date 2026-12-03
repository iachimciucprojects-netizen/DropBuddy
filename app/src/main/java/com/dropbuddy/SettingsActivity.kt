package com.dropbuddy

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.ScrollView

/** Weight, height, age, glass size, wake / bed time and reminders. */
class SettingsActivity : Activity() {

    private lateinit var col: LinearLayout
    private lateinit var scroll: ScrollView
    private var confirmReset = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Water.prefs(this).edit().putBoolean("setup", true).apply()
        col = Ui.column(this)
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(col)
        }
        setContentView(scroll)
    }

    override fun onResume() {
        super.onResume()
        build()
        scroll.requestFocus()
        Reminders.schedule(this)
    }

    private fun build() {
        val p = Water.profile(this)
        val goal = Water.goalMl(p, Water.waterDate())
        col.removeAllViews()
        col.addView(Ui.text(this, "Настройки", 0.07f, Ui.PALE, bold = true))
        col.addView(Ui.text(this, "Норма: $goal мл", 0.05f, Ui.ACCENT))
        for (f in Field.ALL) {
            col.addView(Ui.row(this, f.title, f.format(Water.prefs(this).getInt(f.key, f.def))) {
                startActivity(Intent(this, EditActivity::class.java).putExtra("key", f.key))
            })
        }
        col.addView(Ui.row(this, "Напоминания", if (p.remind) "Вкл" else "Выкл") {
            Water.prefs(this).edit().putBoolean("remind", !p.remind).apply()
            Reminders.schedule(this)
            build()
        })
        // Two taps so a stray touch doesn't wipe the day.
        val drunk = Water.drunk(this)
        val resetValue = when {
            drunk == 0 -> "Пока ничего не выпито"
            confirmReset -> "Нажмите ещё раз"
            else -> "Выпито: $drunk стак."
        }
        col.addView(Ui.row(this, "Сбросить сегодня", resetValue) {
            if (Water.drunk(this) == 0) return@row
            if (!confirmReset) {
                confirmReset = true
            } else {
                Water.add(this, -Water.drunk(this))
                confirmReset = false
                getSystemService(android.os.Vibrator::class.java)
                    ?.vibrate(android.os.VibrationEffect.createOneShot(120, 255))
                getSystemService(android.app.NotificationManager::class.java).cancel(Reminders.NOTIF_ID)
                Reminders.schedule(this)
            }
            build()
        })
        col.addView(Ui.button(this, "Готово") { finish() })
    }
}

/** One editable number in settings. Time fields hold minutes after midnight. */
class Field(
    val key: String,
    val title: String,
    val def: Int,
    val min: Int,
    val max: Int,
    val step: Int,
    val unit: String,
    val isTime: Boolean = false,
) {
    fun format(v: Int) = if (isTime) Water.clock(v) else "$v $unit"

    companion object {
        val ALL = listOf(
            Field("weight", "Вес", 70, 30, 200, 1, "кг"),
            Field("height", "Рост", 170, 120, 220, 1, "см"),
            Field("age", "Возраст", 30, 10, 100, 1, "лет"),
            Field("glass", "Объём стакана", 250, 100, 1000, 50, "мл"),
            Field("wake", "Подъём", 7 * 60, 4 * 60, 14 * 60, 15, "", isTime = true),
            Field("sleep", "Отбой", 23 * 60, 18 * 60, 27 * 60 + 45, 15, "", isTime = true),
        )

        fun byKey(k: String) = ALL.first { it.key == k }
    }
}
