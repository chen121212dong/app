#!/bin/sh
# 本地构建保底：在手机 Ubuntu(proot, aarch64) 上装齐 JDK/SDK，
# 并用 qemu-user-static 翻译 AGP 自带的 x86-64 aapt2。
# 只在「首次配置」或「环境被清空后」跑一次；日常构建用 build-local.sh。
set -e

SDK=/root/android-sdk
JDK=/usr/lib/jvm/java-21-openjdk-arm64
PLATFORM="platforms;android-37.0"
BUILD_TOOLS="build-tools;37.0.0"
AGP_AAPT2_REL=aapt2-8.5.2-11315950-linux   # AGP9.5.3 实测仍用这版；升级后按 find 结果核对

echo "== 1. 基础工具 =="
export DEBIAN_FRONTEND=noninteractive
mkdir -p /usr/share/man/man1 /usr/share/man/man3   # proot 里常缺，缺了 dpkg 配不了 java
apt-get update -qq
apt-get install -y -qq \
  openjdk-21-jdk-headless unzip curl wget ca-certificates qemu-user-static

echo "== 2. amd64 运行时（qemu 翻译 x86-64 工具需要）=="
dpkg --add-architecture amd64
cat > /etc/apt/sources.list.d/amd64.list <<'EOF'
deb [arch=amd64] http://archive.ubuntu.com/ubuntu/ noble main universe
deb [arch=amd64] http://archive.ubuntu.com/ubuntu/ noble-updates main universe
deb [arch=amd64] http://archive.ubuntu.com/ubuntu/ noble-security main universe
EOF
apt-get update -qq
apt-get install -y -qq libc6:amd64 libstdc++6:amd64 zlib1g:amd64 libgcc-s1:amd64

echo "== 3. Android SDK（旧版纯 Java sdkmanager 才能在 aarch64 跑）=="
mkdir -p "$SDK/cmdline-tools"
if [ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]; then
  curl -fL -o /tmp/cmdline-tools.zip \
    https://dl.google.com/android/repository/commandlinetools-linux-9477386_latest.zip
  rm -rf /tmp/cmdline-tools && mkdir -p /tmp/cmdline-tools
  unzip -q -o /tmp/cmdline-tools.zip -d /tmp/cmdline-tools
  rm -rf "$SDK/cmdline-tools/latest"
  mv /tmp/cmdline-tools/cmdline-tools "$SDK/cmdline-tools/latest"
fi
export JAVA_HOME=$JDK
yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --licenses --sdk_root="$SDK" >/dev/null 2>&1 || true
"$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --install \
  "$PLATFORM" "$BUILD_TOOLS" "platform-tools"

echo "== 4. 包装 build-tools 里的 x86-64 二进制 =="
python3 - <<'PY'
import os, struct
BT = "/root/android-sdk/build-tools/37.0.0"
for f in sorted(os.listdir(BT)):
    p = os.path.join(BT, f)
    if not os.path.isfile(p) or os.path.islink(p):
        continue
    h = open(p, "rb").read(20)
    if h[:4] != b"\x7fELF" or struct.unpack("<H", h[18:20])[0] != 62:
        continue
    orig = p + ".x86_64"
    if not os.path.exists(orig):
        os.rename(p, orig)
    open(p, "w").write('#!/bin/sh\nexec /usr/bin/qemu-x86_64-static %s "$@"\n' % orig)
    os.chmod(p, 0o755)
PY

echo "== 5. aapt2 override（AGP 从 Maven 缓存取自己的 aapt2，需单独包装）=="
SRC=$(find /root/.gradle/caches -path "*/transformed/$AGP_AAPT2_REL/aapt2" -type f | head -1)
DEST="$SDK/aapt2-agp"
mkdir -p "$DEST"
if [ -n "$SRC" ]; then
  cp "$SRC" "$DEST/aapt2.x86_64"
else
  echo "!! 没找到 AGP 的 aapt2 缓存，先跑一次 gradle 让它下载，再重跑本脚本第 5 步"
fi
cat > "$DEST/aapt2" <<EOF
#!/bin/sh
exec /usr/bin/qemu-x86_64-static $DEST/aapt2.x86_64 "\$@"
EOF
chmod +x "$DEST/aapt2"
mkdir -p /root/.gradle
# 保留已有全局配置，仅确保 override 存在
grep -q '^android.aapt2FromMavenOverride=' /root/.gradle/gradle.properties 2>/dev/null || \
  echo "android.aapt2FromMavenOverride=$DEST/aapt2" >> /root/.gradle/gradle.properties

echo "== 完成 =="
"$SDK/aapt2-agp/aapt2" version 2>&1 | head -1
java -version 2>&1 | head -1
echo "接下来跑：sh scripts/build-local.sh"
