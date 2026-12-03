package com.dropbuddy

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView

/** Drop character on top; scroll (or turn the crown) for today's plan and settings. */
class MainActivity : Activity() {

    private lateinit var drop: DropView
    private lateinit var info: LinearLayout
    private lateinit var scroll: ScrollView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, 30_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val s = Ui.screen(this)

        drop = DropView(this)
        drop.setOnClickListener { drink(+1) }
        drop.setOnLongClickListener { drink(-1); true }

        info = Ui.column(this).apply { setPadding(s / 8, s / 30, s / 8, s / 5) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(drop, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                resources.displayMetrics.heightPixels))
            addView(info)
        }
        scroll = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(col)
        }
        setContentView(scroll)

        if (checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        if (!Water.prefs(this).getBoolean("setup", false)) {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        scroll.requestFocus()
        Reminders.schedule(this)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    private fun drink(delta: Int) {
        if (delta < 0 && Water.drunk(this) == 0) return
        Water.add(this, delta)
        if (delta > 0) {
            drop.celebrate()
            buzz(longArrayOf(0, 40, 60, 40))
            getSystemService(NotificationManager::class.java).cancel(Reminders.NOTIF_ID)
        } else {
            drop.oops()
            buzz(longArrayOf(0, 120))
        }
        Reminders.schedule(this)
        refresh()
    }

    private fun buzz(pattern: LongArray) {
        getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createWaveform(pattern, -1))
    }

    private fun refresh() {
        val d = Water.today(this)
        val p = Water.profile(this)
        drop.progress = d.drunk / d.glasses.toFloat()
        drop.mood = when {
            d.done -> DropView.Mood.DONE
            d.asleep -> DropView.Mood.SLEEPY
            d.due -> DropView.Mood.THIRSTY
            else -> DropView.Mood.NORMAL
        }
        drop.title = "${d.drunk} из ${d.glasses}"
        drop.subtitleAlert = d.due && !d.asleep
        drop.subtitle = when {
            d.done -> "Норма выполнена!"
            d.due && !d.asleep -> "Пора пить воду!"
            d.asleep -> "Спокойной ночи"
            d.next != null -> "далее в ${Water.clock(d.next!!)}"
            else -> ""
        }

        info.removeAllViews()
        info.addView(Ui.text(this, Water.dateLabel(d.date), 0.05f, Ui.DIM))
        info.addView(Ui.text(this, "${d.drunk * p.glass} / ${d.goalMl} мл", 0.08f, Ui.PALE, bold = true))
        info.addView(Ui.text(this, "${d.glasses} стаканов по ${p.glass} мл", 0.05f, Ui.PALE))
        if (d.interval > 0) {
            info.addView(Ui.text(this, "каждые ${Water.duration(d.interval)}", 0.05f, Ui.ACCENT))
        }
        if (d.date.monthValue in 6..8) {
            info.addView(Ui.text(this, "летом +10%", 0.042f, Ui.DIM))
        }
        info.addView(Ui.text(this, "\nПлан на сегодня", 0.05f, Ui.DIM))
        d.slots.forEachIndexed { i, m ->
            val (mark, color) = when {
                i < d.drunk -> "✓" to Ui.ACCENT
                m <= d.now -> "•" to Ui.PALE
                else -> "○" to Ui.DIM
            }
            info.addView(Ui.text(this, "$mark  ${Water.clock(m)}", 0.06f, color))
        }
        info.addView(Ui.text(this, "\nНажмите на каплю — выпил стакан.\nУдержание — отменить.", 0.04f, Ui.DIM))
        info.addView(Ui.button(this, "Настройки") {
            startActivity(Intent(this, SettingsActivity::class.java))
        })
    }
}
