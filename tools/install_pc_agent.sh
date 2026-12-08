#!/usr/bin/env bash
# Installs the Dwell PC agent as a systemd --user service (Linux, no root needed).
# Usage:  tools/install_pc_agent.sh <dock-ip> <token> [port]
#         tools/install_pc_agent.sh --uninstall
set -euo pipefail
UNIT="$HOME/.config/systemd/user/dwell-pc-agent.service"
ENVF="$HOME/.config/dwell/pc-agent.env"

if [ "${1:-}" = "--uninstall" ]; then
  systemctl --user disable --now dwell-pc-agent.service 2>/dev/null || true
  rm -f "$UNIT" "$ENVF"
  systemctl --user daemon-reload
  echo "Uninstalled."; exit 0
fi

PHONE="${1:?usage: $0 <dock-ip> <token> [port]}"
TOKEN="${2:?usage: $0 <dock-ip> <token> [port]}"
PORT="${3:-8000}"
DIR="$(cd "$(dirname "$0")" && pwd)"
PY="$(command -v python3)"

"$PY" -m pip install --user -q -r "$DIR/requirements-pc-agent.txt"

mkdir -p "$(dirname "$UNIT")" "$(dirname "$ENVF")"
umask 077
printf 'DWELL_PHONE=%s\nDWELL_TOKEN=%s\nDWELL_PORT=%s\n' "$PHONE" "$TOKEN" "$PORT" > "$ENVF"

cat > "$UNIT" <<EOF
[Unit]
Description=Dwell PC agent (pushes PC stats to the desk dock)
After=graphical-session.target network-online.target

[Service]
EnvironmentFile=$ENVF
ExecStart=$PY $DIR/pc_agent.py
Restart=always
RestartSec=5

[Install]
WantedBy=default.target
EOF

systemctl --user daemon-reload
systemctl --user enable --now dwell-pc-agent.service
echo "Installed and started. Logs: journalctl --user -u dwell-pc-agent -f"
