package com.example.faraday

import android.app.Activity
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

fun Activity.label(text: String, size: Float, bold: Boolean = false): TextView =
    TextView(this).apply {
        setText(text)
        textSize = size
        setTextColor(Color.parseColor("#12343B"))
        if (bold) typeface = Typeface.DEFAULT_BOLD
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
