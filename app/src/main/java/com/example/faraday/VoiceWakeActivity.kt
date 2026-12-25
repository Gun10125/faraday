package com.example.faraday

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class VoiceWakeActivity : ComponentActivity() {
    companion object {
        const val ACTION_WAKE = "com.example.faraday.ACTION_VOICE_WAKE"
        const val EXTRA_ACTION = "com.example.faraday.extra.ACTION"
        const val EXTRA_DEVICE_ID = "com.example.faraday.extra.DEVICE_ID"
        const val EXTRA_ROUTE = "com.example.faraday.extra.ROUTE"

        const val ROUTE_LAN = "lan"
        const val ROUTE_MQTT = "mqtt"
        const val ROUTE_ALL = "all"
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocale.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val deviceId = intent?.getStringExtra(EXTRA_DEVICE_ID)
            ?.takeIf { it.isNotBlank() }
            ?: intent?.data?.getQueryParameter("device_id")?.takeIf { it.isNotBlank() }
        val route = intent?.getStringExtra(EXTRA_ROUTE)
            ?.lowercase()
            ?: intent?.data?.getQueryParameter("route")?.lowercase()
            ?: ROUTE_ALL
        val action = intent?.getStringExtra(EXTRA_ACTION)
            ?.uppercase()
            ?: intent?.data?.getQueryParameter("action")?.uppercase()
            ?: "WAKE"

        val profileManager = DeviceProfileManager(this)
        val profile = when {
            deviceId != null -> profileManager.getDevices().firstOrNull { it.id == deviceId }
            else -> profileManager.getSelectedDevice()
        } ?: profileManager.getDevices().firstOrNull()

        val mac = profile?.mac?.trim()
            ?: MqttConfigManager(this).getConfig().targetMac.trim()
        val mqttConfig = MqttConfigManager(this).getConfig()

        lifecycleScope.launch {
            var sentLan = false
            var lanError: String? = null

            if (route == ROUTE_LAN || route == ROUTE_ALL) {
                if (action == "WAKE" && mac.isNotEmpty()) {
                    val dispatcher = PcActionDispatcher(
                        defaultMacProvider = { mac },
                        pcSecretProvider = { mqttConfig.pcSecret }
                    )
                    val result = dispatcher.dispatch("WAKE:$mac", "Voice/Shortcut")
                    sentLan = result is PcActionResult.Success
                    if (result is PcActionResult.Failure) lanError = result.error
                }
            }

            var sentMqtt = false
            if (route == ROUTE_MQTT || route == ROUTE_ALL) {
                val topic = mqttConfig.topic.trim()
                if (mqttConfig.host.isNotBlank() && topic.isNotEmpty() && mac.isNotEmpty()) {
                    val publishIntent = Intent(this@VoiceWakeActivity, MqttWolService::class.java).apply {
                        this.action = MqttWolService.ACTION_PUBLISH
                        putExtra(MqttWolService.EXTRA_TOPIC, topic)
                        putExtra(MqttWolService.EXTRA_MESSAGE, "$action:$mac")
                    }
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        startForegroundService(publishIntent)
                    } else {
                        startService(publishIntent)
                    }
                    sentMqtt = true
                }
            }

            val message = when {
                sentLan && sentMqtt -> getString(R.string.toast_wake_broadcast, profile?.name ?: "PC", mac)
                sentLan -> getString(R.string.toast_wake_broadcast, profile?.name ?: "PC", mac)
                sentMqtt -> "Wake command sent via MQTT"
                lanError != null -> lanError!!
                else -> "Target or MQTT configuration is missing"
            }
            Toast.makeText(this@VoiceWakeActivity, message, Toast.LENGTH_LONG).show()
            finish()
        }
    }
}

