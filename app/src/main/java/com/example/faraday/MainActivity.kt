package com.example.faraday

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.content.res.Configuration
import android.animation.ObjectAnimator
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private var ink = Color.parseColor("#12343B")
    private var paper = Color.parseColor("#EEF3F1")
    private val accent = Color.parseColor("#4A7C86")
    private val prefs by lazy { getSharedPreferences("faraday", MODE_PRIVATE) }
    private var devices = JSONArray()
    private var tab = 0
    private var editingIndex: Int? = null
    private lateinit var content: LinearLayout
    private val navLabels = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyTheme()
        devices = JSONArray(prefs.getString("devices", "[]"))
        tab = savedInstanceState?.getInt("tab") ?: 0
        val root = column().apply { setBackgroundColor(paper); fitsSystemWindows = true }
        content = column().apply { setPadding(dp(16), dp(8), dp(16), dp(24)) }
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(20), dp(18), dp(20), dp(10))
            id = 1003
        }
        header.addView(
            TextView(this).apply {
                text = if (tab == 0) "Devices" else "Setting"
                textSize = 24f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ink)
                id = 1001
            },
            LinearLayout.LayoutParams(0, -2, 1f)
        )
        header.addView(
            TextView(this).apply {
                text = "+"
                textSize = 26f
                gravity = Gravity.CENTER
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(ink)
                setPadding(dp(12), dp(4), dp(12), dp(4))
                id = 1002
                visibility = if (tab == 0) android.view.View.VISIBLE else android.view.View.GONE
                setOnClickListener { edit(-1) }
                background = GradientDrawable().apply {
                    setColor(Color.argb(24, 74, 124, 134))
                    shape = GradientDrawable.OVAL
                }
            },
            LinearLayout.LayoutParams(dp(44), dp(44))
        )
        root.addView(header)
        root.addView(
            ScrollView(this).apply {
                addView(content)
                layoutParams = LinearLayout.LayoutParams(-1, 0, 1f)
            }
        )
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(10), dp(6), dp(10), dp(10))
            elevation = dp(8).toFloat()
            background = GradientDrawable().apply {
                setColor(if (paper == Color.rgb(35, 35, 35)) Color.rgb(29, 29, 29) else Color.rgb(245, 245, 245))
                cornerRadii = floatArrayOf(0f, 0f, 0f, 0f, dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat())
            }
            id = 1004
        }
        listOf("⌂\nDevices", "⚙\nSetting").forEachIndexed { i, name ->
            val item = TextView(this).apply {
                text = name
                textSize = 12f
                textAlignment = TextView.TEXT_ALIGNMENT_CENTER
                setPadding(dp(8), dp(6), dp(8), dp(6))
                setOnClickListener { tab = i; render() }
            }
            navLabels.add(item)
            nav.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
        }
        root.addView(nav)
        setContentView(root)
        render()
        if (savedInstanceState == null) all().filter { it.optBoolean("auto") }.forEach { send(it) }
    }

    override fun onSaveInstanceState(out: Bundle) {
        super.onSaveInstanceState(out)
        out.putInt("tab", tab)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun all() = List(devices.length()) { devices.getJSONObject(it) }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()

    private fun render() {
        val header = findViewById<LinearLayout>(1003)
        val nav = findViewById<LinearLayout>(1004)
        header?.visibility = if (editingIndex == null) android.view.View.VISIBLE else android.view.View.GONE
        nav?.visibility = if (editingIndex == null) android.view.View.VISIBLE else android.view.View.GONE

        if (editingIndex != null) {
            val index = editingIndex!!
            val device = if (index >= 0) devices.getJSONObject(index) else null
            content.setPadding(0, 0, 0, 0)
            content.removeAllViews()
            AddDeviceScreen.render(
                this,
                content,
                index,
                device,
                onBack = { editingIndex = null; render() },
                onSave = { item -> saveDevice(index, item) },
                onDelete = {
                    if (index >= 0) {
                        devices.remove(index)
                        prefs.edit().putString("devices", devices.toString()).apply()
                    }
                    editingIndex = null
                    render()
                }
            )
            return
        }

        content.setPadding(dp(16), dp(8), dp(16), dp(24))
        navLabels.forEachIndexed { i, label ->
            label.typeface = if (i == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            label.setTextColor(if (i == tab) accent else ink)
            label.background = GradientDrawable().apply {
                setColor(if (i == tab) Color.argb(30, 74, 124, 134) else Color.TRANSPARENT)
                cornerRadius = dp(14).toFloat()
            }
            ObjectAnimator.ofFloat(label, "scaleX", 0.92f, 1f).apply {
                duration = 180
                start()
            }
            ObjectAnimator.ofFloat(label, "scaleY", 0.92f, 1f).apply {
                duration = 180
                start()
            }
        }
        val title = findViewById<TextView>(1001)
        title?.text = if (tab == 0) "Devices" else "Setting"
        title?.setTextColor(ink)
        val add = findViewById<TextView>(1002)
        add?.visibility = if (tab == 0) android.view.View.VISIBLE else android.view.View.GONE
        content.removeAllViews()
        when (tab) {
            0 -> DeviceScreen.render(this, content, devices, ::edit, ::wake)
            else -> SettingsScreen.render(this, content, prefs)
        }
    }

    private fun applyTheme() {
        val mode = prefs.getString("theme", "system")
        val systemDark =
            (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        val dark = mode == "dark" || (mode == "system" && systemDark)
        paper = if (dark) Color.rgb(35, 35, 35) else Color.rgb(235, 235, 235)
        ink = if (dark) Color.rgb(235, 235, 235) else Color.rgb(35, 35, 35)
    }

    private fun edit(i: Int) {
        editingIndex = i
        render()
    }

    private fun saveDevice(index: Int, item: JSONObject) {
        if (index < 0) devices.put(item) else devices.put(index, item)
        prefs.edit().putString("devices", devices.toString()).apply()
        editingIndex = null
        render()
    }

    private fun save() {
        prefs.edit().putString("devices", devices.toString()).apply()
        render()
    }

    private fun wake(list: List<JSONObject>) {
        if (!prefs.getBoolean("ask", false)) list.forEach { send(it) }
        else AlertDialog.Builder(this)
            .setMessage("Wake " + list.joinToString(", ") { it.getString("name") } + "?")
            .setPositiveButton("Wake") { _, _ -> list.forEach { send(it) } }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun send(d: JSONObject) {
        val count = prefs.getInt("count", 3)
        thread {
            val result = runCatching {
                val m = d.getString("mac").split("-", ":").map { it.toInt(16).toByte() }.toByteArray()
                var data = ByteArray(6) { 0xFF.toByte() }
                repeat(16) { data += m }
                DatagramSocket().use { s ->
                    s.broadcast = true
                    val to = InetAddress.getByName(d.getString("ip"))
                    repeat(count) { s.send(DatagramPacket(data, data.size, to, d.getInt("port"))) }
                }
            }
            runOnUiThread {
                toast((if (result.isSuccess) "Sent to " else "Failed to send to ") + d.getString("name"))
            }
        }
    }
}
