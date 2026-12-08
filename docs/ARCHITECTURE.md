# Dwell — Architecture

Architecture, API reference and security model for the **headless desk dock** edition (`master`).
For setup, see the [README](../README.md). For the file map, see [DIRECTORY_LAYOUT.md](../DIRECTORY_LAYOUT.md).

## 1. Architecture

```
┌──────────────────────── Android phone (rooted) ────────────────────────┐
│  MainActivity (HOME launcher, kiosk)                                   │
│    └─ WebView ──► http://127.0.0.1:8000/dock/   (dock UI: sky, clock,  │
│                   + AndroidBridge (JS ↔ Kotlin)   alarms, focus, tasks) │
│  DockService (foreground)                                              │
│    ├─ DockServer (NanoHTTPD :8000) ── static assets + /api/*           │
│    ├─ Battery guard   (sysfs charge switch via `su`)                   │
│    ├─ AlarmEngine     (fixed / sunrise / sunset alarms)                │
│    ├─ HourlyWake, TimeSyncEngine, ProximityGestureEngine               │
│    └─ HardwareKeyStateMachine (volume keys → page/actions)             │
│  Store (SharedPreferences JSON: settings, tasks, timer, alarms, token) │
└────────────────────────────────────────────────────────────────────────┘
          ▲  LAN (HTTP, token)                     ▲  LAN (HTTP, token)
   Browser: /control/  (web hub)            tools/pc_agent.py (PC stats → /api/pc)
```

Design invariants:

- **Works with zero touch.** Everything on the dock is reachable through the volume keys or the web hub.
- **One process owns the state.** `Store` is the single source of truth; the dock UI and web hub poll `/api/state`.
- **Root use is narrow.** Only `Root.sh` runs `su`, and every value that reaches a shell command goes through `Security` (validated, single-quoted).
- **Safe charging by default.** The guard pauses at `pauseCap` (default 60 %) and resumes at `resumeCap` (default 50 %), or when the temperature passes `pauseTemp` / `resumeTemp`. The server keeps `resumeCap < pauseCap`.

## 2. HTTP API (port 8000)

Static files (`/dock/`, `/control/`, `/fonts/`, …) are public and hold no data. Every `/api/*` route except discovery needs the token, sent as the `X-Token` header or `?token=` (localhost is exempt).

| Route | Method | Purpose |
|---|---|---|
| `/discover`, `/api/discover` | GET | Device info. **No token** except for on-device callers. |
| `/api/state` | GET | Everything the UIs render: battery, tasks, timer, alarms, solar, settings, PC stats. On-device callers also get `token` and `pairUrl`. |
| `/api/settings` | POST | Patch settings; numeric values are clamped. |
| `/api/tasks`, `/api/tasks/{id}` | POST | Add (`text`, 1–500 chars), toggle `done`, or `delete`. |
| `/api/timer` | POST | `{action:"start", minutes (1–1440), label}` or stop. |
| `/api/alarms`, `/api/alarms/{id}` | POST | Add or patch (`time` HH:mm, `type` fixed/sunrise/sunset, `offsetMinutes` ±720, `sound`, `tag`, `days`, `enabled`) or `delete`. Ids are server-generated. |
| `/api/alarms/test`, `/stop`, `/dismiss`, `/sounds` | POST/GET | Preview, stop, list sounds. |
| `/api/screen/*` | GET/POST | `status`, `wake`, `sleep`, `timeout`, `rotate`, `proximity`, `snapshot`. |
| `/api/calibration/enter`, `/exit` | POST | Proximity calibration overlay. |
| `/api/system/time-sync` | POST | Set clock from client timestamp, or trigger an NTP sync. |
| `/api/system/logs`, `/logs/clear` | GET/POST | App log (`limit` ≤ 2000, `format=text|json`). |
| `/api/system/launchers*` | GET/POST | List, set default, restore stock, open. Package and activity names are validated. |
| `/api/system/adb-auth` | POST | Append one validated ADB public key. |
| `/api/pc` | POST | PC stats from `pc_agent.py` (scalar fields only). |

Errors are JSON: `{"error": "..."}` with 400 for bad input, 401 for a bad token, 403 for a bad Host header, and 404 / 500.

## 3. Security model

See [SECURITY.md](../SECURITY.md#security-model). In short:

- The dock is meant for a **trusted home LAN**. Traffic is unencrypted HTTP, protected by a 128-bit token that is never broadcast.
- Pairing: the dock's Telemetry page shows the pairing link. Without a screen, use `adb logcat -d -s Dock | grep token`, or `adb forward` to localhost.
- Requests from other `Host` names are rejected (DNS-rebinding guard). Allowed hosts are IP literals, `localhost` and `*.local`.
- Any app on the phone itself can call the API through localhost. This is by design for a single-purpose device.
- Release APKs are debug-signed on purpose (sideloaded niche tool).

## 4. Host tools

| Tool | Use |
|---|---|
| `tools/provision.sh` | One-shot install, root grant, lockscreen off, wireless ADB. |
| `tools/pc_agent.py` (+ `install_pc_agent.ps1/.sh`) | Push PC stats to the dock and run them at login. |
| `tools/preview_server.py` | Preview the dock UI in a desktop browser (binds 127.0.0.1). |
| `tools/telemetry_server.py` | Dev telemetry bridge (binds 127.0.0.1; `TELEMETRY_BIND` overrides). |
| `tools/test_*.py` | Manual device-level probes for keys and events. They are not run in CI. |

## 5. Tests

`android/app/src/test/` holds JVM unit tests (`./gradlew testDebugUnitTest`):

- `DockLogicTest`: timer, task and alarm data logic.
- `SecurityTest`: token, validators, Host guard and shell quoting.
