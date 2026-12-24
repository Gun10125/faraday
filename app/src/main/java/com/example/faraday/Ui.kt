package com.example.faraday

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

fun Activity.dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()

fun Activity.column(): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
    }

fun Activity.label(text: String, size: Float, bold: Boolean = false): TextView {
    val prefs = getSharedPreferences("faraday", Activity.MODE_PRIVATE)
    val mode = prefs.getString("theme", "system")
    val systemDark =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
    val dark = mode == "dark" || (mode == "system" && systemDark)
    val textColor = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
    return TextView(this).apply {
        setText(text)
        textSize = size
        setTextColor(textColor)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
}

fun Activity.button(text: String, color: Int, action: () -> Unit): Button =
    Button(this).apply {
        setText(text)
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(6).toFloat()
        }
        setOnClickListener { action() }
    }

fun Activity.gap(top: Int = 12): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(-1, -2).apply {
        topMargin = dp(top)
    }
