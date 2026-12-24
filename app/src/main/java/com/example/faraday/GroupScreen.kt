package com.example.faraday

import android.app.Activity
import android.graphics.Color
import android.widget.LinearLayout
import org.json.JSONArray
import org.json.JSONObject

object GroupScreen {
    fun render(
        activity: Activity,
        content: LinearLayout,
        devices: JSONArray,
        onWake: (List<JSONObject>) -> Unit
    ) {
        val all = List(devices.length()) { devices.getJSONObject(it) }
        val groups = all.groupBy {
            it.optString("group").ifEmpty { "No group" }
        }

        if (groups.isEmpty()) {
            content.addView(
                activity.label("Give a computer a group name to see it here.", 16f),
                activity.gap()
            )
            return
        }

        groups.forEach { (name, list) ->
            content.addView(activity.label(name, 22f, true), activity.gap(20))
            content.addView(activity.label(list.joinToString(", ") { it.getString("name") }, 15f))
            content.addView(
                activity.button("Wake group", Color.parseColor("#9A4F1C")) {
                    onWake(list)
                },
                activity.gap(8)
            )
        }
    }
}
