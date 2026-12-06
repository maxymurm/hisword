#!/usr/bin/env bash
# HisWord Autonomous iOS Simulator Visual + Deep-Link QA Runner (macOS + Xcode)
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT_DIR="$(cd "$SCRIPT_DIR/../../.." && pwd)"
OUT_DIR="$ROOT_DIR/docs/screenshots/ios"
BUNDLE_ID="com.adventdigital.hisword"
mkdir -p "$OUT_DIR"

echo "=== HisWord iOS Autonomous QA ==="

# 1. Pick booted simulator or first available iPhone
SIM_ID="${SIMULATOR_ID:-$(xcrun simctl list devices booted -j | python3 -c "import sys,json; d=json.load(sys.stdin)['devices']; print(next((dev['udid'] for devs in d.values() for dev in devs if dev.get('state')=='Booted'), ''))")}"
if [ -z "$SIM_ID" ]; then
  SIM_ID="$(xcrun simctl list devices available -j | python3 -c "import sys,json; d=json.load(sys.stdin)['devices']; print(next((dev['udid'] for devs in d.values() for dev in devs if 'iPhone' in dev.get('name','')), ''))")"
  xcrun simctl boot "$SIM_ID" || true
fi
echo "Using iOS Simulator: $SIM_ID"

# 2. Build ComposeApp iOS framework + iosApp
cd "$ROOT_DIR/mobile"
./gradlew :composeApp:compileKotlinIosSimulatorArm64
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp \
  -destination "platform=iOS Simulator,id=$SIM_ID" \
  -configuration Debug build

APP_PATH="$(find ~/Library/Developer/Xcode/DerivedData -name "iosApp.app" -type d 2>/dev/null | head -n 1)"
if [ -z "$APP_PATH" ]; then
  echo "ERROR: Built iosApp.app not found in DerivedData"
  exit 1
fi

# 3. Clean install, launch & capture screenshots
xcrun simctl terminate "$SIM_ID" "$BUNDLE_ID" 2>/dev/null || true
xcrun simctl uninstall "$SIM_ID" "$BUNDLE_ID" 2>/dev/null || true
xcrun simctl install "$SIM_ID" "$APP_PATH"

xcrun simctl launch "$SIM_ID" "$BUNDLE_ID"
sleep 5
xcrun simctl io "$SIM_ID" screenshot "$OUT_DIR/01_ios_launch.png"

# 4. Deep-link tests (sword://, bible://, hisword://)
xcrun simctl openurl "$SIM_ID" "sword://KJV/John.3.16"
sleep 3
xcrun simctl io "$SIM_ID" screenshot "$OUT_DIR/02_ios_reader_john316.png"

xcrun simctl openurl "$SIM_ID" "bible://Ps.23.1"
sleep 3
xcrun simctl io "$SIM_ID" screenshot "$OUT_DIR/03_ios_reader_psalm23.png"

xcrun simctl openurl "$SIM_ID" "hisword://search?q=grace"
sleep 3
xcrun simctl io "$SIM_ID" screenshot "$OUT_DIR/04_ios_search_grace.png"

# 5. Validate screenshots against baselines (or initialize on first run)
if [ -d "$OUT_DIR/baseline" ]; then
  python3 "$SCRIPT_DIR/compare_screenshots.py" --verify-dir "$OUT_DIR" --threshold 0.015
else
  python3 "$SCRIPT_DIR/compare_screenshots.py" --init-baselines --dir "$OUT_DIR"
fi

echo "=== HisWord iOS Autonomous QA Complete ==="
