#!/bin/sh
# 本地出包：装配环境后调用 gradlew assembleDebug。
# 在项目根目录运行：sh scripts/build-local.sh
set -e
cd "$(dirname "$0")/.."

export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-arm64
export ANDROID_HOME=/root/android-sdk
export ANDROID_SDK_ROOT=/root/android-sdk
export GRADLE_USER_HOME=/root/.gradle

# FUSE(/sdcard) 无执行位，gradlew 必须加 sh
sh gradlew assembleDebug --no-daemon "$@"

APK=app/build/outputs/apk/debug/app-debug.apk
echo ""
echo "APK: $(pwd)/$APK"
ls -lh "$APK"
