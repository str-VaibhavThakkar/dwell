# Security Policy

## Supported Versions

| Branch | Supported |
| --- | --- |
| `master` | :white_check_mark: |
| `oss/universal` | :white_check_mark: |

## Reporting a Vulnerability

If you discover a security vulnerability within Dwell, please do not disclose it publicly in open issues.

Instead, please report the vulnerability privately by:
1. Opening a **GitHub Private Vulnerability Report** via the **Security** tab of the repository.
2. Or contacting the project maintainer via [GitHub profile](https://github.com/str-VaibhavThakkar).

Please include:
- A description of the issue and potential impact
- Affected component or API endpoint
- Step-by-step reproduction instructions or proof of concept

We will acknowledge receipt of your report within 48 hours and work with you to address and resolve the vulnerability.

## Security Model

- The app serves an HTTP API on port 8000 over **cleartext, trusted-LAN only**. Do not expose it to the internet or untrusted Wi-Fi.
- LAN clients authenticate with a random 128-bit token (`X-Token` header or `?token=`). `/api/discover` and `/api/state` reveal the token only to on-device (localhost) callers; it is not advertised over mDNS. Obtain it via `adb logcat -d -s Dock | grep token`.
- Callers on `127.0.0.1` (including ADB port-forwards) are fully trusted, so any app on the phone can use the API. Treat the device as single-user.
- The API drives a root shell. Package, activity, sound-file and ADB-key inputs are strictly validated (`Security.kt`); keep it that way for new endpoints.
- `tools/` scripts are developer utilities for a USB/LAN-attached test device; `preview_server.py` and `telemetry_server.py` bind to localhost by default.
