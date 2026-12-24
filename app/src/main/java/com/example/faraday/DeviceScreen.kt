package com.example.faraday

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.Typeface
import android.text.Editable
import android.text.TextWatcher
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.view.animation.OvershootInterpolator
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.graphics.PorterDuff
import android.widget.ImageView
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

object DeviceScreen {
    private var filter = "All"
    private var query = ""
    private lateinit var deviceList: LinearLayout
    private lateinit var activity: Activity
    private lateinit var devices: JSONArray
    private lateinit var onEdit: (Int) -> Unit
    private lateinit var onWake: (List<JSONObject>) -> Unit
    private val filterButtons = mutableListOf<TextView>()

    fun render(
        activity: Activity,
        content: LinearLayout,
        devices: JSONArray,
        onEdit: (Int) -> Unit,
        onWake: (List<JSONObject>) -> Unit
    ) {
        this.activity = activity
        this.devices = devices
        this.onEdit = onEdit
        this.onWake = onWake
        filterButtons.clear()
        val dark = isDark(activity)
        val text = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
        val card = if (dark) Color.rgb(43, 43, 43) else Color.WHITE

        val search = EditText(activity).apply {
            hint = "Search devices"
            setSingleLine()
            textSize = 14f
            setText(query)
            setTextColor(text)
            setHintTextColor(if (dark) Color.rgb(150, 150, 150) else Color.rgb(110, 110, 110))
            setPadding(activity.dp(14), activity.dp(12), activity.dp(14), activity.dp(12))
            background = GradientDrawable().apply {
                setColor(card)
                cornerRadius = activity.dp(8).toFloat()
                setStroke(activity.dp(1), if (dark) Color.rgb(75, 75, 75) else Color.rgb(215, 215, 215))
            }
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    query = s?.toString().orEmpty()
                    refreshDevices()
                }
                override fun afterTextChanged(s: Editable?) {}
            })
        }
        content.addView(search)

        val filters = HorizontalScrollView(activity).apply {
            isHorizontalScrollBarEnabled = false
        }
        val filterRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("All", "Online", "Offline").forEachIndexed { index, name ->
            val chip = filterChip(activity, name, name == filter, dark, text, card) { view ->
                filter = name
                refreshFilterButtons()
                refreshDevices()
                view.animate().scaleX(0.94f).scaleY(0.94f).setDuration(70).withEndAction {
                    view.animate().scaleX(1f).scaleY(1f).setDuration(160).start()
                }.start()
            }
            filterButtons += chip
            filterRow.addView(chip, LinearLayout.LayoutParams(-2, activity.dp(34)).apply {
                if (index > 0) leftMargin = activity.dp(6)
            })
        }
        filters.addView(filterRow)
        content.addView(filters, activity.gap(10))

        deviceList = activity.column()
        content.addView(deviceList)
        refreshDevices()
    }

    private fun refreshFilterButtons() {
        val dark = isDark(activity)
        val text = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
        val card = if (dark) Color.rgb(43, 43, 43) else Color.WHITE
        filterButtons.forEach { button ->
            val selected = button.text.toString() == filter
            button.setTextColor(if (selected) Color.WHITE else text)
            button.background = GradientDrawable().apply {
                setColor(if (selected) Color.rgb(73, 73, 73) else card)
                cornerRadius = activity.dp(17).toFloat()
            }
        }
    }

    private fun refreshDevices() {
        if (!::deviceList.isInitialized) return
        val dark = isDark(activity)
        val text = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
        val card = if (dark) Color.rgb(43, 43, 43) else Color.WHITE
        deviceList.removeAllViews()

        val matches = mutableListOf<Pair<Int, JSONObject>>()
        repeat(devices.length()) { index ->
            val device = devices.getJSONObject(index)
            val name = device.optString("name")
            val matchesQuery = query.isBlank() || name.contains(query, ignoreCase = true)
            val matchesFilter = when (filter) {
                "Online" -> device.optBoolean("online")
                "Offline" -> !device.optBoolean("online")
                else -> true
            }
            if (matchesQuery && matchesFilter) matches += index to device
        }

        if (matches.isEmpty()) {
            val empty = LinearLayout(activity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(0, activity.dp(32), 0, activity.dp(32))
                background = GradientDrawable().apply {
                    setColor(card)
                    cornerRadius = activity.dp(12).toFloat()
                }
                addView(TextView(activity).apply {
                    setText("No computers found")
                    textSize = 16f
                    setTextColor(text)
                    gravity = Gravity.CENTER
                    typeface = Typeface.DEFAULT_BOLD
                })
                addView(TextView(activity).apply {
                    setText("Try another search or filter")
                    textSize = 12f
                    setTextColor(if (dark) Color.rgb(170, 170, 170) else Color.rgb(105, 105, 105))
                    gravity = Gravity.CENTER
                    setPadding(0, activity.dp(6), 0, 0)
                })
            }
            deviceList.addView(empty, activity.gap(12))
        }

        matches.forEach { (index, device) ->
            val item = row(activity, index, device, card, dark, text, onEdit, onWake)
            deviceList.addView(item, activity.gap(8))
            item.alpha = 0f
            item.translationY = activity.dp(12).toFloat()
            item.animate()
                .alpha(1f)
                .translationY(0f)
                .setDuration(260)
                .setStartDelay(index * 45L)
                .start()
        }
    }

    private fun isDark(activity: Activity): Boolean {
        val mode = activity.getSharedPreferences("faraday", Activity.MODE_PRIVATE)
            .getString("theme", "system")
        val systemDark =
            (activity.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
                android.content.res.Configuration.UI_MODE_NIGHT_YES
        return mode == "dark" || (mode == "system" && systemDark)
    }

    private fun filterChip(
        activity: Activity,
        label: String,
        selected: Boolean,
        dark: Boolean,
        text: Int,
        card: Int,
        action: (View) -> Unit
    ): TextView = TextView(activity).apply {
        setText(label)
        textSize = 12f
        gravity = Gravity.CENTER
        setPadding(activity.dp(12), activity.dp(8), activity.dp(12), activity.dp(8))
        setTextColor(if (selected) Color.WHITE else text)
        background = GradientDrawable().apply {
            setColor(if (selected) Color.rgb(73, 73, 73) else card)
            cornerRadius = activity.dp(17).toFloat()
        }
        setOnClickListener { action(it) }
    }

    private fun row(
        activity: Activity,
        index: Int,
        device: JSONObject,
        card: Int,
        dark: Boolean,
        text: Int,
        onEdit: (Int) -> Unit,
        onWake: (List<JSONObject>) -> Unit
    ) = LinearLayout(activity).apply {
        setPadding(activity.dp(12), activity.dp(10), activity.dp(8), activity.dp(10))
        gravity = Gravity.CENTER_VERTICAL
        background = GradientDrawable().apply {
            setColor(card)
            cornerRadius = activity.dp(8).toFloat()
        }

        val iconId = if (device.optString("icon", "PC") == "Laptop") {
            R.drawable.ic_laptop
        } else {
            R.drawable.ic_pc
        }
        addView(ImageView(activity).apply {
            setImageResource(iconId)
            setColorFilter(text, PorterDuff.Mode.SRC_IN)
            setPadding(activity.dp(8), activity.dp(8), activity.dp(8), activity.dp(8))
            background = GradientDrawable().apply {
                setColor(if (index % 2 == 0) Color.rgb(50, 130, 160) else Color.rgb(90, 100, 130))
                shape = GradientDrawable.OVAL
            }
        }, LinearLayout.LayoutParams(activity.dp(38), activity.dp(38)).apply {
            rightMargin = activity.dp(10)
        })

        val info = activity.column()
        info.addView(TextView(activity).apply {
            setText(device.getString("name"))
            textSize = 15f
            setTextColor(text)
            typeface = Typeface.DEFAULT_BOLD
        })
        info.addView(TextView(activity).apply {
            setText(if (device.optBoolean("online")) "Online" else "Offline")
            textSize = 12f
            setTextColor(if (device.optBoolean("online")) Color.rgb(80, 170, 110) else Color.rgb(150, 150, 150))
        })
        info.setOnClickListener { onEdit(index) }

        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        addView(TextView(activity).apply {
            setText("Wake")
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(text)
            setPadding(activity.dp(10), activity.dp(8), activity.dp(10), activity.dp(8))
            background = GradientDrawable().apply {
                setColor(if (dark) Color.rgb(55, 55, 55) else Color.rgb(225, 225, 225))
                cornerRadius = activity.dp(17).toFloat()
            }
            setOnClickListener { onWake(listOf(device)) }
        })
    }
}
