# Faraday — Remote PC Wake and Power Control

Faraday is a local-network and MQTT-based system for waking and controlling a PC from an Android device, Home Assistant, or the included desktop dashboard.

The project contains:

- An Android app for Wake-on-LAN, remote power actions, MQTT devices, widgets, and voice wake shortcuts.
- A Rust daemon for shutdown, reboot, sleep, hibernate, and lock commands.
- A Home Assistant custom integration for wake, power, and status entities.
- Optional desktop and Python listener helpers.

## Features

- Send Wake-on-LAN magic packets to a PC.
- Shut down, restart, sleep, hibernate, or lock a target computer.
- Use LAN, Tailscale, public IPv4/IPv6 endpoints, or MQTT.
- Control PCs from Android widgets and voice wake shortcuts.
- Run the desktop daemon in the background with automatic startup support.
- Use the local web dashboard on port `9878`.
- Integrate wake and power controls into Home Assistant.
- Support English and Thai in the Android app.
- Use signed commands for public-network deployments.

## Project Structure

| Path | Description |
| --- | --- |
| `app/` | Android app built with Kotlin and Jetpack Compose. |
| `computer/` | Rust `pc_onoff` daemon and desktop release assets. |
| `custom_components/pc_onoff/` | Home Assistant custom integration. |
| `computer/pc_onoff.py` | Simple Python UDP listener reference implementation. |

## Architecture

Faraday uses separate services for different network functions:

| Service | Default port | Purpose |
| --- | --- | --- |
| Android TCP helper | `9876` | Receives wake and control commands from a remote phone. |
| PC control daemon | UDP `9877` | Receives shutdown, reboot, sleep, hibernate, and lock commands. |
| PC web dashboard | HTTP `9878` | Provides a local loopback dashboard for daemon status and power actions. |
| Wake-on-LAN | UDP `9` | Sends the magic packet to the target PC; port `9` is the default and can be changed. |
| MQTT | Broker-dependent | Provides remote wake/control topics when direct network access is unavailable. |

The Android app can operate in a home-phone role or a remote-phone role. The home-phone mode hosts the local helper service and stores target PCs. The remote-phone mode is used to send wake and power commands to configured devices.

## Requirements

### Android

- Android 7.0 (API 24) or newer.
- Android Studio or Gradle with JDK 21 recommended.
- Local network permissions for LAN wake and control.
- An MQTT broker only when using MQTT mode.

### Desktop PC

- Windows, Linux, or macOS.
- Wake-on-LAN must be enabled in BIOS/UEFI and the network adapter settings.
- The target PC must be powered off or suspended for Wake-on-LAN to work.
- The `pc_onoff` daemon must be running for remote shutdown, reboot, sleep, hibernate, and lock actions.

### Home Assistant

- A working Home Assistant installation.
- The target PC must be reachable with ping, TCP, or a configured probe method.
- The `pc_onoff` daemon must be running for power actions.

## Quick Start

### 1. Run the PC daemon

Build or download `pc_onoff` and run it on the target computer.

#### Windows

```powershell
pc_onoff.exe
```

The executable listens on UDP port `9877` and may register user-level automatic startup.

#### Linux

```bash
chmod +x pc_onoff-linux-x86_64.AppImage
./pc_onoff-linux-x86_64.AppImage
```

To start the daemon as a system service before login:

```bash
sudo ./pc_onoff-linux-x86_64.AppImage --install-system
```

#### macOS

```bash
chmod +x pc_onoff-macos-universal
./pc_onoff-macos-universal
```

For the Rust development build:

```bash
cd computer
cargo run --release
```

### 2. Configure the Android app

1. Install and open the Android app.
2. Add a target PC.
3. Enter the PC name and its network adapter MAC address.
4. Enter the PC's LAN IPv4 address if power actions are needed.
5. Start the local helper service or MQTT service when required.
6. Use the wake button, widget, or voice shortcut to send a magic packet.

The Android app also supports home-screen widgets and `faraday://wake` voice wake links.

### 3. Add the Home Assistant integration

Copy `custom_components/pc_onoff/` into your Home Assistant configuration directory:

```text
<config>/custom_components/pc_onoff/
```

Restart Home Assistant, open **Settings > Devices & services**, choose **Add integration**, and search for **Wake-on-LAN & PC Power (pc_onoff)**.

Enter:

- PC name
- MAC address
- IP address
- UDP control port, default `9877`
- Wake-on-LAN port, default `9`
- Optional broadcast address
- Optional PC secret
- Status probe and scan interval

The integration creates wake, shutdown, reboot, sleep, hibernate, lock, switch, and connectivity entities where supported.

## PC Daemon Commands

| Command | Effect |
| --- | --- |
| `shutdown` | Shut down the PC. |
| `reboot` | Restart the PC. |
| `sleep` | Suspend the PC to RAM. |
| `hibernate` | Suspend the PC to disk. |
| `lock` | Lock the current session. |

Common aliases such as `poweroff`, `restart`, and `suspend` are accepted. Commands are case-insensitive.

## Network and Security

LAN, Tailscale, and MQTT connections do not require a command secret.

- LAN sources include private IPv4, IPv6 link-local and unique-local networks.
- Tailscale networks are recognized for unauthenticated LAN-style commands.
- Public IPv4 and IPv6 sources require an HMAC command secret.
- The secret is generated and stored in the app or daemon; public deployments should use a unique secret for every trusted device.
- Tailscale or an authenticated MQTT broker is recommended over exposing UDP ports to the internet.

You can inspect the daemon state and command secret with:

```bash
pc_onoff --status
```

Do not publish the command secret or broker credentials.

## Daemon CLI

| Option | Description |
| --- | --- |
| `pc_onoff` | Start the daemon and configure automatic startup. |
| `pc_onoff --status` | Show listener status, local IP addresses, and configuration. |
| `pc_onoff --log` | Show the latest log entries. |
| `pc_onoff --stop` | Stop the running daemon. |
| `pc_onoff --install` | Enable automatic startup. |
| `pc_onoff --uninstall` | Disable automatic startup. |
| `pc_onoff --install-system` | Install a Linux system service (requires `sudo`). |
| `pc_onoff --uninstall-system` | Remove the Linux system service. |
| `pc_onoff --web-ui` | Open the local web dashboard. |
| `pc_onoff --help` | Print command-line help. |

The local dashboard is available at `http://127.0.0.1:9878`.

## Building the Android App

From the repository root:

```bash
./gradlew assembleDebug
```

On Windows, PowerShell can use:

```powershell
.\gradlew.bat assembleDebug
```

The debug APK is generated under:

```text
app/build/outputs/apk/debug/
```

Run unit tests with:

```bash
./gradlew test
```

## Building the Desktop Daemon

```bash
cd computer
cargo fmt --all -- --check
cargo clippy --all-targets -- -D warnings
cargo test
cargo build --release
```

The release binary is generated under `computer/target/release/`.

The Rust daemon has no third-party crate dependencies.

## Simple Python Listener

For testing or educational use, `computer/pc_onoff.py` provides a basic UDP listener:

```bash
python computer/pc_onoff.py
```

It listens on UDP port `9877` and supports the same basic power commands. The Rust daemon is the recommended implementation for normal use.

## Configuration

The daemon searches for `config.ini` in the following locations:

1. The directory set by `PC_ONOFF_DATA_DIR`.
2. The executable directory.
3. Windows local application data.
4. macOS application support.
5. Linux user configuration.

Example:

```ini
udp_port=9877
autostart=true
```

The Python listener is configured with constants at the top of `computer/pc_onoff.py`.

## Troubleshooting

### Wake packet does not turn on the PC

- Verify the MAC address.
- Enable Wake-on-LAN in BIOS/UEFI.
- Enable Wake-on-LAN or “Wake on magic packet” in the network adapter settings.
- Check that the PC is connected to the network by Ethernet or a supported Wi-Fi adapter.
- Use the correct IPv4 broadcast address for the network.
- Ensure router and firewall rules allow UDP traffic.

### Shutdown or restart does not work

- Confirm the Rust daemon is running.
- Confirm UDP `9877` is allowed by the firewall.
- Install the system service on Linux if power commands must work before login.
- Confirm the PC IP address has not changed.
- For public IP access, verify the command secret is configured in both sides.

### Home Assistant reports the PC offline

- Increase or change the probe mode.
- Use TCP mode for a known open port.
- Use ping mode if ICMP is allowed.
- Use `none` if the integration should track the last requested state only.
- Confirm the PC has a stable LAN or Tailscale address.

## License

This project is licensed under the MIT License. See [LICENSE-wake-on-lan-for-android](LICENSE-wake-on-lan-for-android).
