#!/usr/bin/env bash
# Launch DarkBot on Linux or macOS.
# Requires a 64-bit JDK/JRE 11, 17 or 21 and a DarkBot.jar next to this script
# (or in ./build/ after ./gradlew build proguard).

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SCRIPT_DIR"

find_java() {
  if [[ -n "${JAVA_HOME:-}" && -x "${JAVA_HOME}/bin/java" ]]; then
    echo "${JAVA_HOME}/bin/java"
    return
  fi
  if command -v java >/dev/null 2>&1; then
    command -v java
    return
  fi
  if [[ "$(uname -s)" == "Darwin" ]] && /usr/libexec/java_home >/dev/null 2>&1; then
    local mac_home
    mac_home="$(/usr/libexec/java_home 2>/dev/null || true)"
    if [[ -n "$mac_home" && -x "$mac_home/bin/java" ]]; then
      echo "$mac_home/bin/java"
      return
    fi
  fi
  return 1
}

java_major_version() {
  local version_line
  version_line="$("$1" -version 2>&1 | head -n 1)"
  if [[ "$version_line" =~ \"1\.([0-9]+) ]]; then
    echo "${BASH_REMATCH[1]}"
  elif [[ "$version_line" =~ \"([0-9]+) ]]; then
    echo "${BASH_REMATCH[1]}"
  else
    echo "0"
  fi
}

JAVA_BIN="$(find_java || true)"
if [[ -z "${JAVA_BIN}" ]]; then
  echo "Java was not found. Install a 64-bit JDK 11, 17 or 21 and retry." >&2
  exit 1
fi

JAVA_MAJOR="$(java_major_version "$JAVA_BIN")"
case "$JAVA_MAJOR" in
  11|17|21) ;;
  *)
    echo "DarkBot needs Java 11, 17 or 21. Found Java ${JAVA_MAJOR} at ${JAVA_BIN}." >&2
    exit 1
    ;;
esac

ARCH="$("$JAVA_BIN" -XshowSettings:properties -version 2>&1 | awk -F'= ' '/os.arch/ {print $2; exit}')"
if [[ "$ARCH" != "amd64" && "$ARCH" != "x86_64" && "$ARCH" != "aarch64" && "$ARCH" != "arm64" ]]; then
  echo "DarkBot needs a 64-bit JVM. Detected os.arch=${ARCH:-unknown}." >&2
  exit 1
fi

JAR_PATH=""
for candidate in "$SCRIPT_DIR/DarkBot.jar" "$SCRIPT_DIR/build/DarkBot.jar" "$SCRIPT_DIR/build/libs/DarkBot.jar"; do
  if [[ -f "$candidate" ]]; then
    JAR_PATH="$candidate"
    break
  fi
done

if [[ -z "$JAR_PATH" ]]; then
  echo "DarkBot.jar was not found. Build it with ./gradlew build proguard or copy the full-release JAR here." >&2
  exit 1
fi

JAVA_OPTS=(
  -Xms256m
  -Xmx1024m
  -Dfile.encoding=UTF-8
  -Djava.awt.headless=false
)

OS_NAME="$(uname -s)"
if [[ "$OS_NAME" == "Linux" ]]; then
  # DarkTanos / Electron expect an X11 display. On Wayland, prefer XWayland.
  if [[ -n "${WAYLAND_DISPLAY:-}" && -z "${DISPLAY:-}" ]]; then
    echo "Wayland session without DISPLAY. DarkTanos needs X11/XWayland; Swing may still start." >&2
  fi
  if [[ -n "${WAYLAND_DISPLAY:-}" ]]; then
    export GDK_BACKEND="${GDK_BACKEND:-x11}"
    JAVA_OPTS+=(-Dawt.toolkit.name=XToolkit)
  fi
  export _JAVA_AWT_WM_NONREPARENTING="${_JAVA_AWT_WM_NONREPARENTING:-1}"
fi

if [[ "$OS_NAME" == "Darwin" ]]; then
  JAVA_OPTS+=(-Xdock:name=DarkBot)
  if [[ "$ARCH" == "aarch64" || "$ARCH" == "arm64" ]]; then
    echo "Apple Silicon: native game libraries are not published for macOS. Default API is BACKPAGE_ONLY."
    echo "For the full bot with DarkTanos.so + libdo_lib.so use Docker linux/amd64 (see README-MACOS-LINUX.md)."
  fi
fi

exec "$JAVA_BIN" "${JAVA_OPTS[@]}" -jar "$JAR_PATH" "$@"
