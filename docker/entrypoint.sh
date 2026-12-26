#!/usr/bin/env bash
# Starts a virtual desktop (Xvfb + Openbox), VNC, noVNC and DarkBot.
set -euo pipefail

DARKBOT_HOME="${DARKBOT_HOME:-/data}"
DISPLAY="${DISPLAY:-:0}"
SCREEN_WIDTH="${SCREEN_WIDTH:-1280}"
SCREEN_HEIGHT="${SCREEN_HEIGHT:-800}"
SCREEN_DEPTH="${SCREEN_DEPTH:-24}"
NOVNC_PORT="${NOVNC_PORT:-6080}"
VNC_PORT="${VNC_PORT:-5900}"
JAR_PATH="${JAR_PATH:-/opt/darkbot/DarkBot.jar}"

mkdir -p "$DARKBOT_HOME/lib" "$DARKBOT_HOME/plugins" "$DARKBOT_HOME/logs" /tmp/.X11-unix
cd "$DARKBOT_HOME"

if [[ ! -f "$JAR_PATH" ]]; then
  echo "DarkBot.jar not found at $JAR_PATH" >&2
  exit 1
fi

if [[ ! -f "$DARKBOT_HOME/lib/DarkTanos.so" || ! -f "$DARKBOT_HOME/lib/libdo_lib.so" ]]; then
  echo "WARNING: lib/DarkTanos.so and/or lib/libdo_lib.so are missing in $DARKBOT_HOME/lib."
  echo "Copy the Linux x86_64 files from the DarkBot full-release. Closed binaries are not shipped in this image."
fi

if [[ -z "${VNC_PASSWORD:-}" ]]; then
  VNC_PASSWORD="$(openssl rand -hex 8)"
  echo "VNC_PASSWORD was empty; generated a session password: ${VNC_PASSWORD}"
fi

PASS_FILE="/tmp/darkbot-vnc.pass"
x11vnc -storepasswd "$VNC_PASSWORD" "$PASS_FILE" >/dev/null
chmod 600 "$PASS_FILE"

cleanup() {
  jobs -p | xargs -r kill >/dev/null 2>&1 || true
}
trap cleanup EXIT

echo "Starting Xvfb on ${DISPLAY} (${SCREEN_WIDTH}x${SCREEN_HEIGHT}x${SCREEN_DEPTH})"
Xvfb "$DISPLAY" -screen 0 "${SCREEN_WIDTH}x${SCREEN_HEIGHT}x${SCREEN_DEPTH}" -ac +extension GLX +render -noreset &
sleep 1

echo "Starting Openbox"
openbox >/tmp/openbox.log 2>&1 &

echo "Starting x11vnc on port ${VNC_PORT}"
x11vnc -display "$DISPLAY" -rfbauth "$PASS_FILE" -forever -shared -localhost -rfbport "$VNC_PORT" -xkb -ncache 10 >/tmp/x11vnc.log 2>&1 &

NOVNC_WEB="/usr/share/novnc"
if [[ ! -d "$NOVNC_WEB" ]]; then
  echo "noVNC web directory not found at $NOVNC_WEB" >&2
  exit 1
fi

echo "Starting noVNC on port ${NOVNC_PORT} -> http://127.0.0.1:${NOVNC_PORT}/vnc.html?resize=scale"
websockify --web "$NOVNC_WEB" "$NOVNC_PORT" "127.0.0.1:${VNC_PORT}" >/tmp/novnc.log 2>&1 &

export LIBGL_ALWAYS_SOFTWARE="${LIBGL_ALWAYS_SOFTWARE:-1}"
export ELECTRON_DISABLE_SANDBOX="${ELECTRON_DISABLE_SANDBOX:-1}"

echo "Starting DarkBot from $DARKBOT_HOME"
exec java -Xms256m -Xmx1024m -Dfile.encoding=UTF-8 -Djava.awt.headless=false -jar "$JAR_PATH" "$@"
