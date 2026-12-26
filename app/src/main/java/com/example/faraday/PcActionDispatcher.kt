package com.example.faraday

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

sealed class PcActionResult {
    data class Success(val message: String) : PcActionResult()
    data class Failure(val error: String) : PcActionResult()

    val isSuccess: Boolean
        get() = this is Success

    fun toProtocolString(): String = when (this) {
        is Success -> "SUCCESS: $message"
        is Failure -> "ERROR: $error"
    }
}

class PcActionDispatcher(
    private val defaultMacProvider: () -> String = { "" },
    private val defaultBroadcastIp: String = "255.255.255.255",
    private val pcCommandPort: Int = 9877,
    private val wolPort: Int = 9,
    /**
     * Supplies the shared PC secret used to sign UDP 9877 power commands. Android callers wire
     * this to [MqttConfigManager]; the default is fail-closed for pure-JVM use and tests.
     */
    private val pcSecretProvider: () -> String = { "" },
    /**
     * Optional per-target override for the PC secret. Callers pass a resolver that looks up the
     * [DeviceProfile] matching the command's target IP, so each `pc_onoff` daemon can have its
     * own `secret=`. Returning null or a blank value falls back to [pcSecretProvider].
     */
    private val pcSecretResolver: ((String) -> String?)? = null
) {
    companion object {
        private const val TAG = "PcActionDispatcher"
        const val PC_SECRET_MISSING_ERROR = "Shared PC secret is not configured"
        private val MAC_COLON_REGEX = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")
        private val MAC_DASH_REGEX = Regex("^([0-9A-Fa-f]{2}-){5}[0-9A-Fa-f]{2}$")
        private val MAC_BARE_REGEX = Regex("^[0-9A-Fa-f]{12}$")
        private val KNOWN_POWER_ACTIONS = setOf("SHUTDOWN", "REBOOT", "SLEEP", "HIBERNATE", "LOCK")

        fun isValidMac(mac: String): Boolean {
            val trimmed = mac.trim()
            return MAC_COLON_REGEX.matches(trimmed) ||
                MAC_DASH_REGEX.matches(trimmed) ||
                MAC_BARE_REGEX.matches(trimmed)
        }

        fun isValidIpv4(ip: String): Boolean {
            val parts = ip.trim().split('.')
            if (parts.size != 4) return false

            return parts.all { part ->
                part.isNotEmpty() &&
                    part.length <= 3 &&
                    part.all { it.isDigit() } &&
                    (part.toIntOrNull() ?: -1) in 0..255
            }
        }

        fun normalizeMac(mac: String): String =
            mac.trim().replace("-", "").replace(":", "").uppercase()
                .chunked(2).joinToString(":")
    }

    suspend fun dispatch(rawCommand: String, source: String = "local"): PcActionResult = withContext(Dispatchers.IO) {
        val trimmed = rawCommand.trim()
        if (trimmed.isEmpty()) {
            return@withContext PcActionResult.Failure("Empty command received")
        }

        val (action, payload) = parseCommand(trimmed)
        AppLogger.log("[$source] Received [$action] with payload [$payload]")

        val result = when (action) {
            "WAKE", "ON", "MAC" -> handleWake(payload)
            in KNOWN_POWER_ACTIONS -> handlePowerCommand(action.lowercase(), payload)
            else -> PcActionResult.Failure("Unknown action '$action'")
        }

        when (result) {
            is PcActionResult.Success -> AppLogger.log("Action Success: ${result.message}")
            is PcActionResult.Failure -> AppLogger.log("Action Error: ${result.error}")
        }

        result
    }

    fun parseCommand(raw: String): Pair<String, String> {
        val trimmed = raw.trim()
        val firstColon = trimmed.indexOf(':')
        val firstComma = trimmed.indexOf(',')
        val delimiterIndex = when {
            firstColon != -1 && firstComma != -1 -> minOf(firstColon, firstComma)
            firstColon != -1 -> firstColon
            firstComma != -1 -> firstComma
            else -> -1
        }

        if (delimiterIndex != -1) {
            val potentialAction = trimmed.substring(0, delimiterIndex).trim().uppercase()
            val payload = trimmed.substring(delimiterIndex + 1).trim()
            return if (potentialAction in KNOWN_POWER_ACTIONS || potentialAction == "WAKE" || potentialAction == "ON" || potentialAction == "MAC") {
                potentialAction to payload
            } else if (isValidMac(trimmed)) {
                "WAKE" to trimmed
            } else {
                potentialAction to payload
            }
        }

        return when {
            isValidMac(trimmed) -> "WAKE" to trimmed
            trimmed.equals("WAKE", ignoreCase = true) || trimmed.equals("ON", ignoreCase = true) -> "WAKE" to ""
            else -> trimmed.uppercase() to ""
        }
    }

    private fun handleWake(payload: String): PcActionResult {
        val macToUse = when {
            payload.isNotEmpty() && isValidMac(payload) -> payload
            payload.isEmpty() -> defaultMacProvider().trim()
            else -> return PcActionResult.Failure("Invalid MAC address '$payload'")
        }

        if (macToUse.isEmpty()) {
            return PcActionResult.Failure("Target MAC is not configured")
        }
        if (!isValidMac(macToUse)) {
            return PcActionResult.Failure("Configured default MAC '$macToUse' is invalid")
        }

        val resultMsg = WolUtil.sendMagicPacket(macToUse, defaultBroadcastIp, wolPort)
        return if (resultMsg.startsWith("Send failed") || resultMsg.startsWith("Invalid MAC")) {
            PcActionResult.Failure(resultMsg)
        } else {
            PcActionResult.Success("WoL sent to $macToUse ($resultMsg)")
        }
    }

    private fun handlePowerCommand(command: String, targetIp: String): PcActionResult {
        if (!isValidIpv4(targetIp)) {
            return PcActionResult.Failure("Invalid target IP '$targetIp'")
        }

        val secret = try {
            (pcSecretResolver?.invoke(targetIp)?.takeIf { it.isNotBlank() } ?: pcSecretProvider()).trim()
        } catch (_: Exception) {
            // A broken resolver/provider must fail closed, exactly like an unconfigured secret.
            ""
        }
        val address = try {
            InetAddress.getByName(targetIp)
        } catch (e: Exception) {
            return PcActionResult.Failure("Invalid target IP '$targetIp': ${e.message}")
        }
        // Only a unicast host can run the daemon: 0.0.0.0, multicast and the limited
        // broadcast address would spray the command across the network (or loop it back).
        if (address.isAnyLocalAddress ||
            address.isMulticastAddress ||
            targetIp.trim() == "255.255.255.255"
        ) {
            return PcActionResult.Failure("Invalid target IP '$targetIp'")
        }
        if (secret.isEmpty() && !CommandAuth.isTrustedAddress(address)) {
            return PcActionResult.Failure(
                "PC secret is required for a public IP; set it once for port forwarding"
            )
        }
        // No secret on a trusted network: send the bare command. A public destination
        // requires a secret, and every command is then signed automatically.
        val wire = if (secret.isEmpty()) {
            command
        } else {
            CommandAuth.sign(command, secret) ?: return PcActionResult.Failure(PC_SECRET_MISSING_ERROR)
        }

        return try {
            val commandBytes = wire.toByteArray()
            val packet = DatagramPacket(commandBytes, commandBytes.size, address, pcCommandPort)
            DatagramSocket().use { socket ->
                socket.send(packet)
            }
            PcActionResult.Success("Command '$command' sent to $targetIp:$pcCommandPort")
        } catch (e: Exception) {
            AppLogger.log("Failed to send command to PC at $targetIp: ${e.message}")
            PcActionResult.Failure("Send failed: ${e.message}")
        }
    }

    fun isValidMac(mac: String): Boolean = Companion.isValidMac(mac)

    fun isValidIpv4(ip: String): Boolean = Companion.isValidIpv4(ip)
}

