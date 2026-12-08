#!/usr/bin/env python3
"""Pushes PC stats to the desk dock every 2s. pip install psutil requests
Run at login: Windows -> shortcut in shell:startup with pythonw; Linux -> systemd --user / autostart."""
import argparse, os, platform, socket, sys, time
import psutil, requests

def active_window():
    try:
        if platform.system() == "Windows":
            import ctypes
            h = ctypes.windll.user32.GetForegroundWindow()
            buf = ctypes.create_unicode_buffer(512)
            ctypes.windll.user32.GetWindowTextW(h, buf, 512)
            return buf.value
        import subprocess
        return subprocess.run(["xdotool", "getactivewindow", "getwindowname"], capture_output=True, text=True, timeout=1).stdout.strip()
    except Exception:
        return None

def cpu_temp():
    try:
        temps = psutil.sensors_temperatures()
        for key in ("coretemp", "k10temp", "zenpower", "cpu_thermal"):
            if temps.get(key):
                return max(t.current for t in temps[key])
    except Exception:
        pass
    return None  # Windows: psutil can't read temps; use LibreHardwareMonitor if you want this

def main():
    ap = argparse.ArgumentParser()
    # Token/phone can come from env so the token doesn't show up in the process list.
    ap.add_argument("--phone", default=os.environ.get("DWELL_PHONE"))
    ap.add_argument("--token", default=os.environ.get("DWELL_TOKEN"))
    ap.add_argument("--port", type=int, default=int(os.environ.get("DWELL_PORT", "8000")))
    ap.add_argument("--interval", type=float, default=2.0)
    a = ap.parse_args()
    if not a.phone or not a.token:
        ap.error("--phone and --token (or DWELL_PHONE / DWELL_TOKEN env vars) are required")
    url = f"http://{a.phone}:{a.port}/api/pc"
    warned = False
    last = psutil.net_io_counters(); last_t = time.time()
    psutil.cpu_percent()
    while True:
        time.sleep(a.interval)
        now = psutil.net_io_counters(); t = time.time(); dt = t - last_t
        stats = {
            "host": socket.gethostname(),
            "cpu": psutil.cpu_percent(),
            "ram": psutil.virtual_memory().percent,
            "cpu_temp": cpu_temp(),
            "net_down": (now.bytes_recv - last.bytes_recv) / 1024 / dt,
            "net_up": (now.bytes_sent - last.bytes_sent) / 1024 / dt,
            "window": active_window(),
        }
        last, last_t = now, t
        try:
            r = requests.post(url, json=stats, headers={"X-Token": a.token}, timeout=2)
            if r.status_code == 401 and not warned:
                print("dock rejected the token (401); re-pair: the token is shown on the dock's Telemetry page", file=sys.stderr)
                warned = True
        except requests.RequestException:
            pass  # phone asleep/offline: keep trying

if __name__ == "__main__":
    main()
