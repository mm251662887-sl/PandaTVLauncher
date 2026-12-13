#!/usr/bin/env bash
# 熊猫TV桌面 一键打包脚本
# 用法：./build.sh [release|debug]
set -e

TASK="${1:-release}"
cd "$(dirname "$0")"

if [ -z "$JAVA_HOME" ]; then
  echo "请先设置 JAVA_HOME 指向 JDK 17"
  exit 1
fi
if [ -z "$ANDROID_HOME" ]; then
  echo "请先设置 ANDROID_HOME 指向 Android SDK"
  exit 1
fi

if [ -f gradlew ]; then
  GRADLE="./gradlew"
else
  GRADLE="gradle"
fi

if [ "$TASK" = "release" ]; then
  $GRADLE assembleRelease
  OUT="app/build/outputs/apk/release/app-release.apk"
else
  $GRADLE assembleDebug
  OUT="app/build/outputs/apk/debug/app-debug.apk"
fi

VER=$(grep -o 'versionName "[^"]*"' app/build.gradle | head -1 | sed 's/versionName "//;s/"//')
NAME="PandaTVLauncher-${VER}-${TASK}.apk"
cp "$OUT" "./$NAME"
echo "打包完成：$NAME"