package com.example.faraday

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject

object DeviceScreen {
    fun render(
        activity: Activity,
        content: LinearLayout,
        devices: JSONArray,
        onEdit: (Int) -> Unit,
        onWake: (List<JSONObject>) -> Unit
    ) {
        if (devices.length() == 0) {
            content.addView(activity.label("No computers yet. Add one to wake it.", 16f), activity.gap())
        }

        repeat(devices.length()) { index ->
            val device = devices.getJSONObject(index)
            content.addView(row(activity, index, device, onEdit, onWake), activity.gap())
        }

        content.addView(
            activity.button("Add computer", Color.parseColor("#12343B")) { onEdit(-1) },
            activity.gap(20)
        )
    }

    private fun row(
        activity: Activity,
        index: Int,
        device: JSONObject,
        onEdit: (Int) -> Unit,
        onWake: (List<JSONObject>) -> Unit
    ) = LinearLayout(activity).apply {
        setPadding(activity.dp(16), activity.dp(12), activity.dp(12), activity.dp(12))
        background = GradientDrawable().apply {
            setColor(Color.WHITE)
            cornerRadius = activity.dp(6).toFloat()
        }

        val info = activity.column()
        info.addView(activity.label(device.getString("name"), 19f, true))
        info.addView(activity.label(device.getString("mac"), 13f))
        info.addView(activity.label("Tap to edit", 12f))
        info.setOnClickListener { onEdit(index) }

        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        addView(
            activity.button("Wake", Color.parseColor("#9A4F1C")) {
                onWake(listOf(device))
            }
        )
    }
}
