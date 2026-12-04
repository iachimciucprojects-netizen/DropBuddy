package com.dropbuddy

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Small helpers so every screen shares the same look: the amber and sage on black palette of
 * WristEyes, DropBuddy and Air Move.
 */
object Ui {
    val PALE = Color.rgb(238, 235, 221)
    val ACCENT = Color.rgb(232, 165, 75)
    val DIM = Color.rgb(163, 173, 133)
    val CARD = Color.rgb(32, 35, 26)

    fun screen(c: Context) = c.resources.displayMetrics.let { minOf(it.widthPixels, it.heightPixels) }

    fun column(c: Context): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        gravity = Gravity.CENTER_HORIZONTAL
        val s = screen(c)
        setPadding(s / 8, s / 7, s / 8, s / 5)
    }

    fun text(c: Context, t: String, sizeK: Float, color: Int = PALE, bold: Boolean = false) =
        TextView(c).apply {
            text = t
            setTextColor(color)
            textSize = 0f
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, screen(c) * sizeK)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    /** A rounded card row: label on top, value below. */
    fun row(c: Context, label: String, value: String, onClick: () -> Unit): View {
        val s = screen(c)
        return LinearLayout(c).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(CARD)
                cornerRadius = s * 0.08f
            }
            setPadding(s / 20, s / 40, s / 20, s / 40)
            addView(text(c, label, 0.045f, DIM))
            addView(text(c, value, 0.065f, PALE, bold = true))
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = s / 45 }
        }
    }

    fun button(c: Context, label: String, onClick: () -> Unit): TextView {
        val s = screen(c)
        return text(c, label, 0.06f, Color.BLACK, bold = true).apply {
            background = GradientDrawable().apply {
                setColor(ACCENT)
                cornerRadius = s * 0.1f
            }
            setPadding(s / 12, s / 40, s / 12, s / 40)
            setOnClickListener { onClick() }
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = s / 25 }
        }
    }
}
