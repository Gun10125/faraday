package com.example.faraday

import android.app.Activity
import android.content.SharedPreferences
import android.graphics.Color
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.Switch

object SettingsScreen {
    fun render(
        activity: Activity,
        content: LinearLayout,
        prefs: SharedPreferences
    ) {
        content.addView(activity.label("Packets per wake", 16f, true), activity.gap())
        content.addView(RadioGroup(activity).apply {
            listOf(1, 3, 5).forEach { count ->
                addView(RadioButton(context).apply {
                    id = count
                    text = "$count"
                    setTextColor(Color.parseColor("#12343B"))
                })
            }
            check(prefs.getInt("count", 3))
            setOnCheckedChangeListener { _, count ->
                prefs.edit().putInt("count", count).apply()
            }
        })

        content.addView(Switch(activity).apply {
            text = "Ask before waking"
            textSize = 16f
            setTextColor(Color.parseColor("#12343B"))
            isChecked = prefs.getBoolean("ask", false)
            setOnCheckedChangeListener { _, ask ->
                prefs.edit().putBoolean("ask", ask).apply()
            }
        }, activity.gap(20))
    }
}
