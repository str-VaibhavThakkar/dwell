# Dwell — Headless Desk Dock

<div align="center">

# Dwell

**Turn discarded Android phones into permanent 24/7 ambient desk clocks, astronomical workstations, and focus companions.**  
*100% hardware button remapped · Touchless air-wave gestures · Kernel battery swelling guard · LAN PC hub*

<br />

[![Build](https://img.shields.io/badge/build-passing-brightgreen.svg)](https://github.com/str-VaibhavThakkar/dwell/actions)
[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](LICENSE)
[![Android](https://img.shields.io/badge/Android-8.0%2B-3DDC84.svg?logo=android&logoColor=white)](https://developer.android.com)
[![Version](https://img.shields.io/badge/version-v1.0.1-blue.svg)](https://github.com/str-VaibhavThakkar/dwell/releases)
[![Edition](https://img.shields.io/badge/Edition-Headless%20Desk%20Dock%20(master)-orange)](#edition-overview-dedicated-headless-desk-dock)
[![Root](https://img.shields.io/badge/Root-Required%20(Magisk)-red.svg)](#prerequisites-and-installation)

<br />

**[Download v1.0.1 APK](https://github.com/str-VaibhavThakkar/dwell/releases/tag/v1.0.1)** · **[Headless Quickstart](#quickstart-headless-edition)** · **[Universal Edition](README.universal.md)** · **[PC Hub Guide](#step-3-access-the-pc-web-control-hub)** · **[Documentation Index](#documentation-index)**

</div>

---

> **Looking for the Universal Daily Driver edition?**  
> If you want to use Dwell on your everyday phone with standard touchscreen controls and zero root requirements, see the **[Universal Launcher Manual](README.universal.md)** or switch to the [`oss/universal`](https://github.com/str-VaibhavThakkar/dwell/tree/oss/universal) branch.

---

## What You Can Do

| Pillar | Capability | What Dwell Does |
| :--- | :--- | :--- |
| **Headless Hardware Rescue** | Broken Glass & Dead Digitizers | Rescues devices with shattered glass, dead digitizers, or non-functional displays via in-process physical volume keys and air-wave infrared gestures. Zero screen touches required. |
| **Astronomical Timepiece** | Procedural Living Sky | Real-time WebGL and Canvas 2D sky shaders calculating exact local solar elevation, celestial moon phases, and pure AMOLED `#000000` deep night mode with burn-in drift mitigation. |
| **Kernel Battery Guard** | 24/7 Plugged-In Safety | Directly switches Linux kernel battery sysfs nodes (`/sys/class/power_supply/battery/`) to halt charging at 60% and resume at 50% by default (configurable in the web hub), eliminating lithium-ion swelling hazards on permanent desk power. |
| **Productivity Suite** | Standalone Focus & Alarms | Dedicated Pomodoro focus timer with tactile depression ridges, study task checklists, and astronomical sunrise/sunset alarms with dynamic countdown badges ("Rings in Xh Ym"). |
| **LAN PC Control Hub** | Browser Remote & Live Mirror | Zero-cloud embedded HTTP server on port 8000 provides remote control, real-time hardware telemetry, live camera mirror, and task syncing directly from your desktop browser. |

---

## Edition Overview: Dedicated Headless Desk Dock

**Dwell (Headless Edition)** rescues old, discarded Android phones with **shattered screens, dead touch digitizers, or non-functional displays** and converts them into permanent 24/7 dedicated ambient desk clocks, astronomical workstations, and focus companions.

You do **not** need a functioning touchscreen to configure or operate Dwell:
- **100% Button-Operated**: Physical volume keys cycle pages, activate alarms, and start timers with zero screen touches.
- **Air Wave Sleep/Wake**: The phone's infrared proximity sensor detects hand waves to sleep or wake the display touchlessly.
- **24/7 Plugged-In Battery Guard**: Directly switches Linux kernel battery sysfs nodes (`/sys/class/power_supply/battery/`) to halt charging at 60% and resume at 50% by default (configurable), preventing battery swelling.
- **LAN PC Control Hub**: Embedded web server on port 8000 provides remote control, real-time hardware telemetry, live camera mirror, and task syncing directly from your desktop browser.
- **Hybrid Mode Support**: Have a working touchscreen and want the root battery guard? Simply turn off Kiosk Lock and Key Remapping in settings to use full touch.

---

## Visual Gallery

Dwell features dynamic Canvas 2D and WebGL procedural shaders that adapt to the real position of the sun, local weather, and celestial moon — all rendered on a pure AMOLED `#000000` canvas to eliminate night glare and backlight fatigue.

### 24-Hour Time Cycle: Dawn to OLED Night Mode
<div align="center">
  <img src="docs/screenshots/collage_times_of_day.png" width="900" alt="24-Hour Time Cycle Progression">
  <p><em>Variation across natural hours (06:00 AM Dawn, 09:00 AM Morning, 12:00 PM Solar Noon, 05:00 PM Golden Hour Dusk, 10:00 PM Celestial Starfield, and 02:00 AM OLED Standby Sleep Mode).</em></p>
</div>

### Ambient Art Themes
<div align="center">
  <img src="docs/screenshots/collage_themes.png" width="900" alt="Ambient Art Themes">
  <p><em>Hand-drawn Canvas 2D scenes layered over the sky engine: Desk Setup, Layered Mountains, Sakura Petals, Living Sky Shaders, OLED Deep Standby, and Celestial Starfield.</em></p>
</div>

### Procedural Weather Dynamics
<div align="center">
  <img src="docs/screenshots/collage_weather_dynamics.png" width="900" alt="Procedural Weather Dynamics">
  <p><em>Real-time simulation of atmospheric conditions: high-visibility clear sky, golden hour, overcast rain streaks, and winter snowfall.</em></p>
</div>

### Workstation Suite and PC Control Hub
<div align="center">
  <img src="docs/screenshots/collage_workstation_suite.png" width="900" alt="Workstation Suite and PC Control Hub">
  <p><em>Full productivity workstation: Astronomical Alarms, Pomodoro Focus Timer, Study Tasks, and Desktop PC LAN Web Hub.</em></p>
</div>

---

## Architecture and Deep Dive

### 1. In-Process Hardware Key Repurposing
Physical volume key events (`KEYCODE_VOLUME_UP`, `KEYCODE_VOLUME_DOWN`) are intercepted directly inside `MainActivity.dispatchKeyEvent` and fully consumed.
- **No System Volume Slider**: The Android system volume HUD is 100% suppressed.
- **Acoustic Feedback**: Taps and long presses trigger native chimes via `ToneGenerator`.
- **Contact Debounce and Lockout**: 15ms electrical contact debounce with a 650ms trailing tap lockout on long-press release prevents accidental duplicate inputs.

### 2. Battery Protection Daemon (24/7 Safe Charging)
Operating a phone on AC power 24/7 damages lithium-ion cells. Dwell uses root access to cycle charging switches:
- Cuts off charging at **60% capacity** by default via kernel sysfs switches (`charging_enabled = 0` / `battery_charging_enabled = 0` / `input_suspend = 1`).
- Automatically resumes charging at **50% capacity** (both thresholds and temperature limits are editable in the web hub), maintaining a perpetual safe float buffer.
- Tracks battery temperature every 30 seconds; if pack thermals exceed 42°C, charging halts unconditionally until cooled.

### 3. Air Wave Touchless Sleep/Wake
A proximity gesture engine queries the hardware infrared sensor (`Sensor.TYPE_PROXIMITY`):
- **Wave to Sleep**: Hovering your hand over the top bezel puts the screen to sleep instantly.
- **Sleep Immunity**: Spurious wakes are blocked while the display is asleep; waking requires a hardware button press or deliberate sensor wave.
- **Unconditional Reset to Clock**: Waking the device always resets the view to Page 0 (Clock & Weather), ensuring the device is always an immediate timepiece.

### 4. Hybrid Mode: Root Features with Working Touch
If your phone has a **working touchscreen** but you still want the 24/7 battery protection, kernel charging cutoff, and LAN PC Web Hub:
- Toggle **Kiosk Lock (Touch Suppression)** to OFF in the Web Control Hub -> Full normal touchscreen gestures are restored!
- Toggle **Hardware Volume Key Remapping** to OFF in the Web Control Hub -> Volume buttons control normal phone audio!
- The 24/7 root battery protection and screen sleep cycles still run quietly in the background.

---

## Hardware Key Controls

| Physical Button | Interaction | Headless Action |
| :--- | :--- | :--- |
| **Volume Up** | **Single Tap** | Cycle to Next Workstation Page (Dashboard → Alarms → Focus → Tasks → Telemetry → Mirror) |
| **Volume Down** | **Single Tap** | Primary Action (Toggle selected alarm / Start Pomodoro / Check off study task / Cycle sky scene) |
| **Volume Down** | **Double Tap** | Select Next Item in list / Switch Pomodoro focus duration |
| **Volume Down** | **Long Press (500ms)** | Reset Pomodoro / Clear list / Test alarm ring |
| **Vol Up + Vol Down** | **Simultaneous Hold (3s)** | Enter Virtual Bezel Calibration Mode |
| **Remote Trigger** | **ADB Command** | `adb shell am start -n dev.dwell.app/.MainActivity -a dev.dwell.app.ACTION_CALIBRATE` |

---

## Quickstart: Headless Edition

### Prerequisites
1. Any Android phone running Android 8.0+ (Oreo through Android 14).
2. Device rooted with **Magisk** or **KernelSU** (required for battery protection and silent key handling).
3. USB debugging enabled. (If the touchscreen is broken, connect a USB mouse via OTG or mirror with `scrcpy` once).

### Step 1: Install the Headless APK
Download `dwell-master-v1.0.1.apk` from [GitHub Releases](https://github.com/str-VaibhavThakkar/dwell/releases/tag/v1.0.1) or install via ADB:
```bash
# Direct ADB installation
adb install -r -g dwell-master-v1.0.1.apk
adb shell am start -n dev.dwell.app/.MainActivity
```

Or build from source:
```bash
git clone https://github.com/str-VaibhavThakkar/dwell.git
cd dwell/android
./gradlew assembleDebug
adb install -r -g app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.dwell.app/.MainActivity
```

### Step 2: Grant Root & System Privileges
Run these one-time ADB commands to enable full headless autonomy:
```bash
# Set Dwell as default home launcher
adb shell cmd package set-home-activity dev.dwell.app/.MainActivity

# Disable battery optimization & grant exact alarms
adb shell dumpsys deviceidle whitelist +dev.dwell.app
adb shell appops set dev.dwell.app SCHEDULE_EXACT_ALARM allow
adb shell appops set dev.dwell.app WRITE_SETTINGS allow
adb shell pm grant dev.dwell.app android.permission.POST_NOTIFICATIONS
adb shell pm grant dev.dwell.app android.permission.CAMERA

# Disable system lockscreen & ensure Wi-Fi stays awake
adb shell locksettings clear --old "" 2>/dev/null || true
adb shell settings put global wifi_sleep_policy 2
```

### Step 3: Access the PC Web Control Hub
Ensure your PC and phone are on the same local Wi-Fi network. Open your computer's browser and visit:
```
http://<PHONE-LOCAL-IP>:8000/control/
```

**Access token:** LAN requests need a random 128-bit token. It is never served to LAN clients (`/api/discover` returns it only to on-device callers). The easiest way to pair: open the dock's **Telemetry** page — it shows a ready-made `Remote: http://<ip>:8000/control/?token=…` link. Without a working screen, fetch it over USB/ADB instead:
```bash
adb logcat -d -s Dock | grep "LAN token"      # prints the token and a ready-made URL
# or, keep it off the LAN entirely:
adb forward tcp:8000 tcp:8000 && start http://localhost:8000/control/   # localhost needs no token
```
The panel stores the token in the browser after the first visit.
From this web panel you can:
- View live hardware temperature and battery charging status
- Toggle between Headless Kiosk Mode and Working Touchscreen Mode
- Add and edit astronomical or fixed alarms with dynamic countdown badges
- Manage study checklists with two-way real-time sync
- Stream live camera view (Mirror Mode)
- Edit the charge-guard thresholds (pause / resume %, temperature limits)

If the dock goes to sleep or drops off Wi-Fi, the panel shows a "Dock unreachable" banner and reconnects on its own.

### Step 4 (optional): PC Stats on the Dock
`tools/pc_agent.py` pushes your PC's CPU, RAM, temperature, network rate and active window to the dock every 2 s. Install it to run at login:
```bash
# Windows (per-user Startup shortcut, no admin):
powershell -ExecutionPolicy Bypass -File tools\install_pc_agent.ps1 -Phone <PHONE-IP> -Token <TOKEN>
# Linux (systemd --user service):
tools/install_pc_agent.sh <PHONE-IP> <TOKEN>
```
Both keep the token in a user-only env var / env file rather than on the command line. Pass `-Uninstall` / `--uninstall` to remove.

---

## Branch Comparison

| Feature | `master` (This Branch) | `oss/universal` |
| :--- | :---: | :---: |
| **Target Role** | Dedicated Headless Desk Dock | Universal Daily Driver Launcher |
| **Primary Controls** | Physical Hardware Volume Rockers | Interactive Touchscreen & Swipes |
| **Root Access** | Required (Magisk/KernelSU) | Not Required (100% Unrooted) |
| **Broken Digitizer Support** | 100% Usable with zero touch | Needs functioning touch |
| **Battery Kernel Guard** | Active sysfs 60%/50% cutoff (configurable) | Safe Mode framework monitor |
| **Home Launcher Integration** | Hardened Kiosk / Dedicated Home | Dual-Launcher Coexistence |
| **On-Device Settings GUI** | Controlled via Web Hub / Buttons | Full on-screen touch settings |

**Looking for the daily driver touch version?** Read the **[Universal Launcher Manual](README.universal.md)** or switch to the [`oss/universal`](https://github.com/str-VaibhavThakkar/dwell/tree/oss/universal) branch.

---

## Documentation Index

| Guide | Description | Target |
| :--- | :--- | :--- |
| **[README.universal.md](README.universal.md)** | Universal Daily Driver Manual (Touch gestures, zero-root safe mode) | General Users & Primary Devices |
| **[ARCHITECTURE.md](docs/ARCHITECTURE.md)** | Architecture overview, hardware requirements, and design invariants | Developers & Contributors |
| **[DIRECTORY_LAYOUT.md](DIRECTORY_LAYOUT.md)** | Complete codebase file map and module descriptions | Developers |
| **[CONTRIBUTING.md](CONTRIBUTING.md)** | Contribution standards, development guidelines, and PR protocol | Contributors |
| **[CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md)** | Community standards and engagement principles | All Participants |
| **[SECURITY.md](SECURITY.md)** | Security disclosure and vulnerability reporting | Security Researchers |
| **[LICENSE](LICENSE)** | Apache License 2.0 terms and copyright notice | All Users |

---

## Contributing and Community

Dwell is shaped by real users. Having been users before builders, we believe open discussion, user criticism, and shared ideas are what build a great tool.

- Read our [Contributing Guidelines](CONTRIBUTING.md).
- View our [Code of Conduct](CODE_OF_CONDUCT.md).
- Report bugs via [GitHub Issues](https://github.com/str-VaibhavThakkar/dwell/issues).
- Discuss ideas in [GitHub Discussions](https://github.com/str-VaibhavThakkar/dwell/discussions).

---

## License

Dwell is open-source software licensed under the **Apache License, Version 2.0**.  
See the [LICENSE](LICENSE) file for complete details.

Copyright © 2026 **Vaibhav Thakkar** ([@str-VaibhavThakkar](https://github.com/str-VaibhavThakkar)).
