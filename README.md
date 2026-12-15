# app

手机端安卓开发练习项目 —— 2026 年底最新栈：**Jetpack Compose + Material3 + ViewModel/StateFlow + Room + Hilt + Retrofit**，Kotlin（AGP 内置）、Gradle 9.9.3 / AGP 9.5.3 / JDK 21 / compileSdk 37.2。

文档：
- 现状与踩坑：[PROJECT.md](PROJECT.md)
- 环境快照：[environment.md](environment.md)
- 完整开发过程：[DEVELOPMENT_LOG.md](DEVELOPMENT_LOG.md)

## 日常循环

改代码 → 跑测试 → 提交推送：

```bash
sh gradlew testDebugUnitTest        # 5 个测试：ViewModel 3 + Compose UI 2（Robolectric）
git add -A && git commit -m "feat: xxx" && git push
```

推上去后 GitHub Actions 自动跑测试、编译 debug APK；配了签名 Secrets 时还会构建已签名的 release APK。产物在 Actions 的 Artifacts 和 Releases 里。

## 本地出包（离线保底）

SDK/JDK/qemu 已装在原生 `/root/android-sdk`，断网也能出包：

```bash
cd "/sdcard/dsh/workspace/游戏/app"
sh scripts/build-local.sh          # debug → app/build/outputs/apk/debug/app-debug.apk
sh gradlew assembleRelease         # 正式签名 → app/build/outputs/apk/release/app-release.apk
```

环境被清空后一次性装机：`sh scripts/setup-local-build.sh`。
细节与坑见 [PROJECT.md](PROJECT.md) 第八节。

## 签名

keystore 与签名属性在仓库外 `/root/keystore/`（`release.jks`、`signing.properties`），绝不入库。
本地 `assembleRelease` 自动读取；CI 需在仓库 Secrets 配 `KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEYSTORE_ALIAS`、`KEY_PASSWORD` 才会构建签名 release。换设备前记得备份 `/root/keystore/`。

## 本地检查

```bash
sh gradlew tasks        # FUSE noexec，要加 sh
```
