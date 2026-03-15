#!/usr/bin/env bash
# AppForge backend setup
# Run this once before starting the server.
set -e

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
TEMPLATE_DIR="$SCRIPT_DIR/template"

echo "=== AppForge Backend Setup ==="

# ── Python virtual environment + dependencies ──────────────────────────────
echo "[1/3] Installing Python dependencies…"
if [ ! -d "$SCRIPT_DIR/.venv" ]; then
    python3 -m venv "$SCRIPT_DIR/.venv"
fi
source "$SCRIPT_DIR/.venv/bin/activate"
pip install -q -r "$SCRIPT_DIR/requirements.txt"

# ── Gradle wrapper in template ─────────────────────────────────────────────
echo "[2/3] Setting up Gradle wrapper in template project…"
cd "$TEMPLATE_DIR"

if [ -f "gradlew" ]; then
    echo "  gradlew already exists, skipping."
else
    if ! command -v gradle &>/dev/null; then
        echo "ERROR: 'gradle' not found on PATH."
        echo "  Install Gradle (e.g. 'brew install gradle') and re-run this script."
        exit 1
    fi
    gradle wrapper --gradle-version 8.5 2>&1
    echo "  gradlew created."
fi

chmod +x gradlew

# ── Verify Android SDK ─────────────────────────────────────────────────────
echo "[3/3] Checking Android SDK…"
ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
if [ ! -d "$ANDROID_HOME" ]; then
    echo "WARNING: ANDROID_HOME not found at $ANDROID_HOME"
    echo "  Set the ANDROID_HOME environment variable to your Android SDK path."
else
    echo "  Android SDK: $ANDROID_HOME"
fi

echo ""
echo "Setup complete! Start the server with:"
echo "  cd backend && python server.py"
