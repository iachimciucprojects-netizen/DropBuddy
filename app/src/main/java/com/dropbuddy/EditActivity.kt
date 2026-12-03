package com.dropbuddy

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import kotlin.math.sign

/** Change one value with − / + or by turning the crown. Saved on every change. */
class EditActivity : Activity() {

    private lateinit var field: Field
    private lateinit var value: TextView
    private var v = 0
    private var rotaryAcc = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        field = Field.byKey(intent.getStringExtra("key") ?: "weight")
        v = Water.prefs(this).getInt(field.key, field.def)
        val s = Ui.screen(this)

        value = Ui.text(this, "", 0.14f, Ui.PALE, bold = true)
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            addView(round("−") { change(-1) })
            addView(value, LinearLayout.LayoutParams(s * 2 / 5, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(round("+") { change(+1) })
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(android.graphics.Color.BLACK)
            addView(Ui.text(this@EditActivity, field.title, 0.07f, Ui.DIM))
            addView(row)
            addView(Ui.text(this@EditActivity, "крутите колёсико", 0.042f, Ui.DIM))
            addView(Ui.button(this@EditActivity, "OK") { finish() })
            isFocusable = true
            isFocusableInTouchMode = true
            setOnGenericMotionListener { _, e -> rotary(e) }
        }
        setContentView(root)
        root.requestFocus()
        show()
    }

    private fun round(label: String, onClick: () -> Unit): View {
        val s = Ui.screen(this)
        return Ui.text(this, label, 0.10f, Ui.PALE, bold = true).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Ui.CARD)
            }
            layoutParams = LinearLayout.LayoutParams(s / 5, s / 5)
            setOnClickListener { onClick() }
            setOnLongClickListener { change(if (label == "+") 5 else -5); true }
        }
    }

    private fun rotary(e: MotionEvent): Boolean {
        if (e.action != MotionEvent.ACTION_SCROLL ||
            !e.isFromSource(InputDevice.SOURCE_ROTARY_ENCODER)) return false
        rotaryAcc += -e.getAxisValue(MotionEvent.AXIS_SCROLL)
        if (kotlin.math.abs(rotaryAcc) >= 0.5f) {
            change(rotaryAcc.sign.toInt())
            rotaryAcc = 0f
        }
        return true
    }

    private fun change(steps: Int) {
        v = (v + steps * field.step).coerceIn(field.min, field.max)
        Water.prefs(this).edit().putInt(field.key, v).apply()
        show()
    }

    private fun show() {
        if (field.isTime) {
            value.text = Water.clock(v)
            return
        }
        val num = v.toString()
        val sp = android.text.SpannableString("$num\n${field.unit}")
        sp.setSpan(android.text.style.RelativeSizeSpan(0.4f), num.length, sp.length, 0)
        sp.setSpan(android.text.style.ForegroundColorSpan(Ui.DIM), num.length, sp.length, 0)
        value.text = sp
    }
}
