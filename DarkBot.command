#!/bin/bash
# Double-click launcher for macOS Finder. Runs darkbot.sh from this folder.
set -euo pipefail
cd "$(dirname "$0")"
exec ./darkbot.sh "$@"
