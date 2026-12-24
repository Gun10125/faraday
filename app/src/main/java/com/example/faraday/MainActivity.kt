package com.example.faraday

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import java.net.*
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val ink = Color.parseColor("#12343B")
    private val paper = Color.parseColor("#EEF3F1")
    private val copper = Color.parseColor("#9A4F1C")
    private val prefs by lazy { getSharedPreferences("faraday", MODE_PRIVATE) }
    private var devices = JSONArray()
    private var tab = 0
    private lateinit var content: LinearLayout
    private val tabs = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        devices = JSONArray(prefs.getString("devices", "[]"))
        tab = savedInstanceState?.getInt("tab") ?: 0
        val root = column().apply { setBackgroundColor(paper); fitsSystemWindows = true }
        val bar = LinearLayout(this)
        listOf("Computers", "Groups", "Settings").forEachIndexed { i, name ->
            val t = label(name, 16f).apply {
                setPadding(0, dp(16), 0, dp(16))
                textAlignment = TextView.TEXT_ALIGNMENT_CENTER
                setOnClickListener { tab = i; render() }
            }
            tabs.add(t)
            bar.addView(t, LinearLayout.LayoutParams(0, -2, 1f))
        }
        content = column().apply { setPadding(dp(20), dp(8), dp(20), dp(24)) }
        root.addView(label("faraday", 34f, true).apply { setPadding(dp(20), dp(20), dp(20), 0) })
        root.addView(bar)
        root.addView(ScrollView(this).apply { addView(content) })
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
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
    private fun label(s: String, size: Float, bold: Boolean = false) = TextView(this).apply {
        text = s; textSize = size; setTextColor(ink)
        if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun button(s: String, color: Int, action: () -> Unit) = Button(this).apply {
        text = s; isAllCaps = false; setTextColor(Color.WHITE)
        background = GradientDrawable().apply { setColor(color); cornerRadius = dp(6).toFloat() }
        setOnClickListener { action() }
    }
    private fun gap(top: Int = 12) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun render() {
        tabs.forEachIndexed { i, t ->
            t.typeface = if (i == tab) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            t.setTextColor(if (i == tab) copper else ink)
        }
        content.removeAllViews()
        when (tab) {
            0 -> {
                if (devices.length() == 0) content.addView(label("No computers yet. Add one to wake it.", 16f), gap())
                all().forEachIndexed { i, d -> content.addView(row(i, d), gap()) }
                content.addView(button("Add computer", ink) { edit(-1) }, gap(20))
            }
            1 -> {
                val groups = all().groupBy { it.optString("group").ifEmpty { "No group" } }
                if (groups.isEmpty()) content.addView(label("Give a computer a group name to see it here.", 16f), gap())
                groups.forEach { (name, list) ->
                    content.addView(label(name, 22f, true), gap(20))
                    content.addView(label(list.joinToString(", ") { it.getString("name") }, 15f))
                    content.addView(button("Wake group", copper) { wake(list) }, gap(8))
                }
            }
            else -> {
                content.addView(label("Packets per wake", 16f, true), gap())
                val counts = listOf(1, 3, 5)
                content.addView(RadioGroup(this).apply {
                    counts.forEach { n ->
                        addView(RadioButton(context).apply {
                            id = n; text = "$n"; setTextColor(ink)
                        })
                    }
                    check(prefs.getInt("count", 3))
                    setOnCheckedChangeListener { _, n -> prefs.edit().putInt("count", n).apply() }
                })
                content.addView(Switch(this).apply {
                    text = "Ask before waking"; textSize = 16f; setTextColor(ink)
                    isChecked = prefs.getBoolean("ask", false)
                    setOnCheckedChangeListener { _, on -> prefs.edit().putBoolean("ask", on).apply() }
                }, gap(20))
            }
        }
    }

    private fun row(i: Int, d: JSONObject) = LinearLayout(this).apply {
        setPadding(dp(16), dp(12), dp(12), dp(12))
        background = GradientDrawable().apply { setColor(Color.WHITE); cornerRadius = dp(6).toFloat() }
        val info = column()
        info.addView(label(d.getString("name"), 19f, true))
        info.addView(label(d.getString("mac"), 13f))
        info.addView(label("Tap to edit", 12f))
        info.setOnClickListener { edit(i) }
        addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        addView(button("Wake", copper) { wake(listOf(d)) })
    }

    private fun edit(i: Int) {
        val d = if (i < 0) JSONObject() else devices.getJSONObject(i)
        val form = column().apply { setPadding(dp(24), dp(8), dp(24), 0) }
        fun field(hint: String, value: String) = EditText(this).apply {
            this.hint = hint; setText(value); setSingleLine()
            form.addView(label(hint, 13f), gap(8))
            form.addView(this)
        }
        val name = field("Name", d.optString("name"))
        val mac = field("MAC address", d.optString("mac"))
        val ip = field("Broadcast IP", d.optString("ip", "192.168.1.255"))
        val port = field("Port", d.optString("port", "9"))
        val group = field("Group (optional)", d.optString("group"))
        val auto = CheckBox(this).apply {
            text = "Wake when the app opens"; isChecked = d.optBoolean("auto")
        }
        form.addView(auto, gap())

        val builder = AlertDialog.Builder(this)
            .setTitle(if (i < 0) "Add computer" else "Edit computer")
            .setView(ScrollView(this).apply { addView(form) })
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
        if (i >= 0) builder.setNeutralButton("Delete") { _, _ -> devices.remove(i); save() }
        val dialog = builder.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val m = mac.text.toString().trim().uppercase()
            val p = port.text.toString().toIntOrNull()
            if (name.text.isBlank()) name.error = "Enter a name"
            else if (!m.matches(Regex("([0-9A-F]{2}[-:]){5}[0-9A-F]{2}"))) mac.error = "Use AA-BB-CC-DD-EE-FF"
            else if (ip.text.isBlank()) ip.error = "Enter an IP"
            else if (p == null || p !in 1..65535) port.error = "1 to 65535"
            else {
                val item = JSONObject()
                    .put("name", name.text.toString().trim()).put("mac", m)
                    .put("ip", ip.text.toString().trim()).put("port", p)
                    .put("group", group.text.toString().trim()).put("auto", auto.isChecked)
                if (i < 0) devices.put(item) else devices.put(i, item)
                save()
                dialog.dismiss()
            }
        }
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
