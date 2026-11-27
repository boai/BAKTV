#!/usr/bin/env bash
# 构建并安装 BAKTV 到当前唯一 adb 设备；可用 ADB_DEVICE 指定设备。
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if command -v adb >/dev/null 2>&1; then
  ADB="$(command -v adb)"
elif [ -n "${ANDROID_HOME:-}" ] && [ -x "$ANDROID_HOME/platform-tools/adb" ]; then
  ADB="$ANDROID_HOME/platform-tools/adb"
else
  ADB="$HOME/Library/Android/sdk/platform-tools/adb"
fi

if [ ! -x "$ADB" ]; then
  echo "找不到 adb，请安装 Android platform-tools 或设置 ANDROID_HOME" >&2
  exit 1
fi

DEVICE="${ADB_DEVICE:-$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1; exit}')}"
if [ -z "$DEVICE" ]; then
  echo "没有已授权的 adb 设备，请先在电视上允许 USB/网络调试" >&2
  exit 1
fi

echo "目标设备：$DEVICE"
./gradlew testDebugUnitTest assembleDebug
"$ADB" -s "$DEVICE" install -r app/build/outputs/apk/debug/app-debug.apk
"$ADB" -s "$DEVICE" shell am start -n com.boai.baktv/.MainActivity
echo "已安装并启动 BAKTV"
