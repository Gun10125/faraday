package com.example.faraday

import android.app.Activity
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.PorterDuff
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import org.json.JSONObject

object AddDeviceScreen {
    fun render(
        activity: Activity,
        content: LinearLayout,
        index: Int,
        device: JSONObject?,
        onBack: () -> Unit,
        onSave: (JSONObject) -> Unit,
        onDelete: () -> Unit
    ) {
        val prefs = activity.getSharedPreferences("faraday", Activity.MODE_PRIVATE)
        val mode = prefs.getString("theme", "system")
        val systemDark =
            (activity.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val dark = mode == "dark" || (mode == "system" && systemDark)
        val backgroundColor = if (dark) Color.rgb(35, 35, 35) else Color.rgb(235, 235, 235)
        val card = if (dark) Color.rgb(43, 43, 43) else Color.WHITE
        val field = if (dark) Color.rgb(53, 53, 53) else Color.rgb(245, 245, 245)
        val textColor = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
        val muted = if (dark) Color.rgb(170, 170, 170) else Color.rgb(105, 105, 105)
        val accent = Color.rgb(74, 124, 134)

        content.setBackgroundColor(backgroundColor)
        content.setPadding(activity.dp(16), activity.dp(12), activity.dp(16), activity.dp(24))

        val header = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(activity).apply {
            text = "\u2190"
            textSize = 24f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                setColor(card)
                cornerRadius = activity.dp(22).toFloat()
            }
            setOnClickListener { onBack() }
        }, LinearLayout.LayoutParams(activity.dp(44), activity.dp(44)).apply {
            rightMargin = activity.dp(12)
        })
        header.addView(TextView(activity).apply {
            text = if (index < 0) "Add device" else "Edit device"
            textSize = 22f
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
        })

        val deviceCard = sectionCard(activity, card)
        val networkCard = sectionCard(activity, card)

        deviceCard.addView(sectionTitle(activity, "Device information", textColor))

        val iconValues = listOf("PC", "Laptop")
        val iconValue = device?.optString("icon", "PC").orEmpty().let {
            if (it in iconValues) it else "PC"
        }
        val iconSpinner = inputSpinner(activity, "Icon", iconValues, iconValue, field, textColor)
        deviceCard.addView(fieldBlock(activity, iconSpinner.first, iconSpinner.second), activity.gap(12))

        val nameField = inputField(activity, "Name", device?.optString("name").orEmpty(), field, textColor, muted)
        deviceCard.addView(fieldBlock(activity, nameField), activity.gap(12))

        val r = device?.optInt("r", 74) ?: 74
        val g = device?.optInt("g", 124) ?: 124
        val b = device?.optInt("b", 134) ?: 134
        val colorRow = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        val rField = inputField(activity, "Red", r.toString(), field, textColor, muted).second
        val gField = inputField(activity, "Green", g.toString(), field, textColor, muted).second
        val bField = inputField(activity, "Blue", b.toString(), field, textColor, muted).second
        colorRow.addView(inputField(activity, "Red", r.toString(), field, textColor, muted).first)
        colorRow.addView(inputField(activity, "Green", g.toString(), field, textColor, muted).first)
        colorRow.addView(inputField(activity, "Blue", b.toString(), field, textColor, muted).first)

        val colorLabels = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
        }
        colorLabels.addView(TextView(activity).apply {
            text = "Color"
            textSize = 15f
            setTextColor(muted)
            typeface = Typeface.DEFAULT_BOLD
        })
        val colorInputs = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        listOf(rField to "Red", gField to "Green", bField to "Blue").forEachIndexed { index, item ->
            colorInputs.addView(
                item.first,
                LinearLayout.LayoutParams(0, -2, 1f).apply {
                    if (index > 0) leftMargin = activity.dp(8)
                }
            )
        }
        deviceCard.addView(colorLabels, activity.gap(12))
        deviceCard.addView(colorInputs, activity.gap(6))

        val networkCardTitle = sectionTitle(activity, "Network setting", textColor)
        networkCard.addView(networkCardTitle)

        val requestTypes = listOf("Wake-on-LAN", "Unicast")
        val requestTypeValue = device?.optString("requestType", "Wake-on-LAN").orEmpty()
        val requestTypeSpinner = inputSpinner(
            activity,
            "Request Type",
            requestTypes,
            if (requestTypeValue in requestTypes) requestTypeValue else "Wake-on-LAN",
            field,
            textColor
        )
        networkCard.addView(fieldBlock(activity, requestTypeSpinner.first, requestTypeSpinner.second), activity.gap(12))

        val macField = inputField(activity, "MAC address", device?.optString("mac").orEmpty(), field, textColor, muted)
        val ipField = inputField(activity, "IP address", device?.optString("ip", "192.168.1.255").orEmpty(), field, textColor, muted)
        val subnetField = inputField(activity, "Subnet mask", device?.optString("subnet", "255.255.255.0").orEmpty(), field, textColor, muted)

        networkCard.addView(fieldBlock(activity, macField), activity.gap(12))
        networkCard.addView(fieldBlock(activity, ipField), activity.gap(12))
        networkCard.addView(fieldBlock(activity, subnetField), activity.gap(12))

        val saveButton = TextView(activity).apply {
            text = "Save"
            textSize = 16f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            setPadding(0, activity.dp(14), 0, activity.dp(14))
            background = GradientDrawable().apply {
                setColor(accent)
                cornerRadius = activity.dp(8).toFloat()
            }
            setOnClickListener {
                val name = nameField.second.text.toString().trim()
                val mac = macField.second.text.toString().trim().uppercase()
                val ip = ipField.second.text.toString().trim()
                val subnet = subnetField.second.text.toString().trim()
                val port = device?.optInt("port", 9) ?: 9
                val red = rField.text.toString().toIntOrNull()
                val green = gField.text.toString().toIntOrNull()
                val blue = bField.text.toString().toIntOrNull()

                if (name.isEmpty()) {
                    nameField.second.error = "Enter a name"
                } else if (!mac.matches(Regex("([0-9A-F]{2}[-:]){5}[0-9A-F]{2}"))) {
                    macField.second.error = "Use AA-BB-CC-DD-EE-FF"
                } else if (ip.isEmpty()) {
                    ipField.second.error = "Enter an IP"
                } else if (!subnet.matches(Regex("\\d{1,3}(\\.\\d{1,3}){3}"))) {
                    subnetField.second.error = "Use 255.255.255.0"
                } else if (listOf(red, green, blue).any { it == null || it !in 0..255 }) {
                    rField.error = "0 to 255"
                } else {
                    onSave(
                        JSONObject()
                            .put("name", name)
                            .put("icon", iconSpinner.second.selectedItem.toString())
                            .put("r", red)
                            .put("g", green)
                            .put("b", blue)
                            .put("requestType", requestTypeSpinner.second.selectedItem.toString())
                            .put("mac", mac)
                            .put("ip", ip)
                            .put("subnet", subnet)
                            .put("port", port)
                            .put("auto", device?.optBoolean("auto") ?: false)
                    )
                }
            }
        }

        if (index >= 0) {
            networkCard.addView(deleteButton(activity, textColor, dark, onDelete), activity.gap(12))
        }

        val formScroll = ScrollView(activity).apply {
            isVerticalScrollBarEnabled = false
            addView(
                LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(deviceCard)
                    addView(networkCard, activity.gap(12))
                    addView(saveButton, activity.gap(12))
                }
            )
        }

        content.addView(header)
        content.addView(formScroll, LinearLayout.LayoutParams(-1, 0, 1f))
    }

    private fun sectionCard(
        activity: Activity,
        card: Int
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(activity.dp(16), activity.dp(16), activity.dp(16), activity.dp(16))
        background = GradientDrawable().apply {
            setColor(card)
            cornerRadius = activity.dp(12).toFloat()
        }
    }

    private fun sectionTitle(
        activity: Activity,
        title: String,
        textColor: Int
    ): TextView = TextView(activity).apply {
        text = title
        textSize = 20f
        setTextColor(textColor)
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun inputSpinner(
        activity: Activity,
        label: String,
        values: List<String>,
        selected: String,
        fieldColor: Int,
        textColor: Int
    ): Pair<TextView, Spinner> {
        val labelView = TextView(activity).apply {
            text = label
            textSize = 15f
            setTextColor(textColor)
            typeface = Typeface.DEFAULT_BOLD
        }
        val spinner = Spinner(activity).apply {
            adapter = if (values == listOf("PC", "Laptop")) {
                IconSpinnerAdapter(activity, values, fieldColor, textColor)
            } else {
                GenericSpinnerAdapter(activity, values, fieldColor, textColor)
            }
            setSelection(values.indexOf(selected).coerceAtLeast(0))
            setPadding(activity.dp(10), activity.dp(8), activity.dp(10), activity.dp(8))
            background = GradientDrawable().apply {
                setColor(fieldColor)
                cornerRadius = activity.dp(8).toFloat()
                setStroke(activity.dp(1), Color.rgb(95, 95, 95))
            }
            setPopupBackgroundResource(android.R.color.transparent)
        }
        return labelView to spinner
    }

    private fun deleteButton(
        activity: Activity,
        textColor: Int,
        dark: Boolean,
        onDelete: () -> Unit
    ): TextView = TextView(activity).apply {
        text = "Delete device"
        textSize = 15f
        gravity = Gravity.CENTER
        setTextColor(textColor)
        setPadding(0, activity.dp(13), 0, activity.dp(13))
        background = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            cornerRadius = activity.dp(8).toFloat()
            setStroke(
                activity.dp(1),
                if (dark) Color.rgb(150, 150, 150) else Color.rgb(120, 120, 120)
            )
        }
        setOnClickListener { onDelete() }
    }

    private class IconSpinnerAdapter(
        private val activity: Activity,
        private val values: List<String>,
        private val fieldColor: Int,
        private val textColor: Int
    ) : BaseAdapter() {
        override fun getCount(): Int = values.size
        override fun getItem(position: Int): String = values[position]
        override fun getItemId(position: Int): Long = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View =
            createRow(position, false)

        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup?): View =
            createRow(position, true)

        private fun createRow(position: Int, dropdown: Boolean): TextView {
            val name = values[position]
            return TextView(activity).apply {
                text = name
                textSize = 16f
                setTextColor(textColor)
                typeface = Typeface.DEFAULT
                setPadding(activity.dp(10), activity.dp(10), activity.dp(10), activity.dp(10))
                val iconId = if (name == "PC") R.drawable.ic_pc else R.drawable.ic_laptop
                val iconDrawable = activity.getDrawable(iconId)?.mutate()
                iconDrawable?.setColorFilter(textColor, PorterDuff.Mode.SRC_IN)
                setCompoundDrawablesWithIntrinsicBounds(iconDrawable, null, null, null)
                compoundDrawablePadding = activity.dp(8)
                if (dropdown) {
                    background = GradientDrawable().apply {
                        setColor(fieldColor)
                        cornerRadius = activity.dp(6).toFloat()
                    }
                    setPadding(activity.dp(12), activity.dp(12), activity.dp(12), activity.dp(12))
                }
            }
        }

    }

    private class GenericSpinnerAdapter(
        private val activity: Activity,
        private val values: List<String>,
        private val fieldColor: Int,
        private val textColor: Int
    ) : BaseAdapter() {
        override fun getCount(): Int = values.size
        override fun getItem(position: Int): String = values[position]
        override fun getItemId(position: Int): Long = position.toLong()
        override fun getView(position: Int, convertView: View?, parent: ViewGroup?): View =
            createRow(position)
        override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup?): View =
            createRow(position)

        private fun createRow(position: Int): TextView = TextView(activity).apply {
            text = values[position]
            textSize = 16f
            setTextColor(textColor)
            setPadding(activity.dp(12), activity.dp(12), activity.dp(12), activity.dp(12))
            background = GradientDrawable().apply {
                setColor(fieldColor)
                cornerRadius = activity.dp(6).toFloat()
            }
        }
    }

    private fun inputField(
        activity: Activity,
        label: String,
        value: String,
        fieldColor: Int,
        textColor: Int,
        hintColor: Int
    ): Pair<TextView, EditText> {
        val labelView = TextView(activity).apply {
            text = label
            textSize = 15f
            setTextColor(hintColor)
            typeface = Typeface.DEFAULT_BOLD
        }
        val input = EditText(activity).apply {
            setText(value)
            hint = label
            setHintTextColor(hintColor)
            setTextColor(textColor)
            textSize = 16f
            setSingleLine()
            setPadding(activity.dp(14), activity.dp(12), activity.dp(14), activity.dp(12))
            background = GradientDrawable().apply {
                setColor(fieldColor)
                cornerRadius = activity.dp(8).toFloat()
                setStroke(activity.dp(1), Color.rgb(95, 95, 95))
            }
        }
        return labelView to input
    }

    private fun fieldBlock(
        activity: Activity,
        field: Pair<TextView, EditText>
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        addView(field.first)
        addView(field.second, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = activity.dp(6)
        })
    }

    private fun fieldBlock(
        activity: Activity,
        label: TextView,
        input: Spinner
    ): LinearLayout = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        addView(label)
        addView(input, LinearLayout.LayoutParams(-1, -2).apply {
            topMargin = activity.dp(6)
        })
    }
}
