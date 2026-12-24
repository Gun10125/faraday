package com.example.faraday

import android.app.Activity
import android.content.res.Configuration
import android.content.SharedPreferences
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

object SettingsScreen {
    fun render(
        activity: Activity,
        content: LinearLayout,
        prefs: SharedPreferences
    ) {
        val systemDark =
            (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val theme = prefs.getString("theme", "system")
        val dark = theme == "dark" || (theme == "system" && systemDark)
        val background = if (dark) Color.rgb(35, 35, 35) else Color.rgb(235, 235, 235)
        val card = if (dark) Color.rgb(43, 43, 43) else Color.WHITE
        val text = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
        val muted = if (dark) Color.rgb(160, 160, 160) else Color.rgb(90, 100, 100)

        content.setBackgroundColor(background)

        content.addView(sectionTitle(activity, "Appearance", text), activity.gap(18))
        content.addView(settingCard(activity, card, text, muted).apply {
            addView(themePicker(activity, prefs, dark, text, card))
        }, activity.gap(8))
    }

    private fun sectionTitle(activity: Activity, title: String, text: Int): TextView =
        TextView(activity).apply {
            setText(title)
            textSize = 13f
            setTextColor(text)
        }

    private fun settingCard(
        activity: Activity,
        card: Int,
        text: Int,
        muted: Int
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(activity.dp(14), activity.dp(10), activity.dp(14), activity.dp(10))
        background = GradientDrawable().apply {
            setColor(card)
            cornerRadius = activity.dp(8).toFloat()
        }
    }

    private fun settingRow(
        activity: Activity,
        title: String,
        subtitle: String,
        text: Int,
        muted: Int
    ): LinearLayout {
        val row = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, activity.dp(6), 0, activity.dp(8))
        }
        row.addView(TextView(activity).apply {
            setText(title)
            textSize = 15f
            setTextColor(text)
        })
        row.addView(TextView(activity).apply {
            setText(subtitle)
            textSize = 12f
            setTextColor(muted)
        })
        return row
    }

    private fun settingSwitch(
        activity: Activity,
        title: String,
        subtitle: String,
        prefs: SharedPreferences,
        key: String,
        text: Int,
        muted: Int
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        val copy = settingRow(activity, title, subtitle, text, muted)
        addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
        addView(Switch(activity).apply {
            isChecked = prefs.getBoolean(key, false)
            setOnCheckedChangeListener { _, checked ->
                prefs.edit().putBoolean(key, checked).apply()
            }
        })
    }

    private fun packetPicker(
        activity: Activity,
        prefs: SharedPreferences,
        dark: Boolean,
        text: Int,
        card: Int
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        val selected = prefs.getInt("count", 3)
        listOf(1, 3, 5).forEachIndexed { index, count ->
            addView(pickerButton(activity, count.toString(), count == selected, dark, text, card) {
                prefs.edit().putInt("count", count).apply()
                activity.recreate()
            }, LinearLayout.LayoutParams(0, activity.dp(38), 1f).apply {
                if (index > 0) leftMargin = activity.dp(4)
            })
        }
    }

    private fun themePicker(
        activity: Activity,
        prefs: SharedPreferences,
        dark: Boolean,
        text: Int,
        card: Int
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.HORIZONTAL
        val selected = prefs.getString("theme", "system")
        listOf("System", "Light", "Dark").forEachIndexed { index, name ->
            val value = name.lowercase()
            addView(pickerButton(activity, name, value == selected, dark, text, card) {
                prefs.edit().putString("theme", value).apply()
                activity.recreate()
            }, LinearLayout.LayoutParams(0, activity.dp(38), 1f).apply {
                if (index > 0) leftMargin = activity.dp(4)
            })
        }
    }

    private fun pickerButton(
        activity: Activity,
        label: String,
        selected: Boolean,
        dark: Boolean,
        text: Int,
        card: Int,
        action: () -> Unit
    ): TextView = TextView(activity).apply {
        setText(label)
        textSize = 13f
        gravity = android.view.Gravity.CENTER
        setTextColor(if (selected) Color.WHITE else text)
        setBackgroundColor(
            if (selected) Color.rgb(73, 73, 73)
            else if (dark) card else Color.rgb(226, 226, 226)
        )
        setOnClickListener { action() }
    }
}
