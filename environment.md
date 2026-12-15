# 环境记录

> 采集时间：2026-12-15（技术栈升级后更新）· 适用项目：`com.yg.hello`（本目录）

## 运行环境

| 项 | 值 |
|---|---|
| 系统 | Ubuntu 24.04.5 LTS (Noble)，proot，免 Root |
| 内核 | `6.6.127-android15-...` (Android 15 宿主) |
| 架构 | `aarch64`（arm64） |
| 内存 | 11 GiB（可用约 2.9 GiB） |
| 磁盘 | 221 GB，已用约 70%，可用约 68 GB |
| 工作目录 | `/sdcard/dsh/workspace/游戏/app`（FUSE 挂载） |
| SDK 目录 | `/root/android-sdk`（原生文件系统） |

## 开发工具（2026 年底最新栈）

| 工具 | 版本 | 位置 / 说明 |
|---|---|---|
| JDK | OpenJDK **21.0.13.1** | `/usr/lib/jvm/java-21-openjdk-arm64`，apt 安装（arm64 原生） |
| Gradle | **9.9.3** | wrapper 缓存于 `/root/.gradle/wrapper/dists/gradle-9.9.3-bin` |
| AGP | **9.5.3** | Maven 最新稳定版；9.6 文档已发布但产物未上 Maven |
| Kotlin | **内置于 AGP 9**（Compose compiler 插件 2.5.0） | 无需 `org.jetbrains.kotlin.android` 插件 |
| Android platform | **37.0 + 37.2** | 编译用 37.2（Compose 库要求 ≥37.1） |
| build-tools | **37.0.0** | `/root/android-sdk/build-tools/37.0.0`，x86-64，已 qemu 包装 |
| cmdline-tools | 旧版 9477386（sdkmanager 9.0） | `/root/android-sdk/cmdline-tools/latest`，纯 Java |
| aapt2 override | 2.19-11315950（AGP 9 仍用此版） | `/root/android-sdk/aapt2-agp/aapt2`，qemu 包装 |
| qemu | qemu-user-static 8.2.2 | `/usr/bin/qemu-x86_64-static`，翻译 x86-64 构建工具 |
| amd64 libc | glibc 2.39 | qemu 运行 x86-64 二进制所需的运行时库 |
| adb | 1.0.41 (34.0.4) | `/usr/bin/adb` |
| git | 2.43.0 | 用户 `YG` / `chen121212dong@users.noreply.github.com` |
| Node | v24.22.3 | `/usr/local/bin/node` |
| pnpm / npm | 已装 | 国内镜像 `registry.npmmirror.com` |
| Python | 3.12.15 | `/usr/local/bin/python3` |

## 项目技术栈

- **UI**：Jetpack Compose（BOM `2026.12.00`）+ Material3，`ComponentActivity` + `setContent`
- **架构**：ViewModel + StateFlow、Repository、Room（KSP）、Hilt、`Retrofit 3` + Gson + 协程
- **Kotlin/XML 已弃用**：XML 布局、`AppCompatActivity`、`findViewById` 全部移除
- 依赖统一在 `gradle/libs.versions.toml` 版本目录管理

## 关键配置

**项目内**（已入库）：
- `local.properties` → `sdk.dir=/root/android-sdk`（被 `.gitignore` 忽略，实际不入库）
- `gradle.properties` → JVM 2 GB、并行、缓存、AndroidX
- `app/build.gradle.kts` → `compileSdk { version = release(37) { minorApiLevel = 2 } }`、targetSdk 37、minSdk 24、Java 21
- `.github/workflows/build.yml` → `setup-java` 用 JDK **21**

**全局**（在 `/root`，不入库、不影响 CI）：
```properties
# /root/.gradle/gradle.properties
android.aapt2FromMavenOverride=/root/android-sdk/aapt2-agp/aapt2
org.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8
```

## 本地构建

```bash
cd "/sdcard/dsh/workspace/游戏/app"
sh scripts/build-local.sh        # → app/build/outputs/apk/debug/app-debug.apk
```

环境丢失后重建：`sh scripts/setup-local-build.sh`（已更新为 JDK21/SDK37/build-tools37，细节见 PROJECT.md 第八节）。

因 `/sdcard` 是 FUSE（noexec、不保留权限位），所有 gradlew 调用都加 `sh` 前缀；
仓库已设 `git config core.fileMode false`。

## 已知约束 / 坑

1. **FUSE noexec**：`./gradlew` 报 Permission denied → 用 `sh gradlew`。
2. **aapt2 架构**：官方 aapt2/aapt/aidl/zipalign 是 x86-64 → qemu + amd64 libc 翻译；build-tools 37.0.0 已全部包装。
3. **AGP 自带 aapt2**：来自 Maven 缓存（9.5.3 仍用 `aapt2-8.5.2-11315950`）→ 靠全局 `android.aapt2FromMavenOverride`。
4. **新 cmdline-tools 的 `android` 也是 x86-64** → 用旧版 9477386 纯 Java sdkmanager。
5. **arm64 源没有 amd64 包** → 单独配 `archive.ubuntu.com` 的 `[arch=amd64]` 源。
6. **proot 缺 `/usr/share/man/man1`** → 不建目录则 apt 配不了 java。
7. **Compose BOM 要求 compileSdk ≥37.1** → 用 `release(37){minorApiLevel=2}` 指定 37.2，光写整数 37 会被判为 37.0 而失败。
8. **AGP 9 移除 kapt** → Room/Hilt 用 KSP（2.3.15，已与 Kotlin 版本解绑）；不再需要 `org.jetbrains.kotlin.android` 插件，kapt 已移除。
9. **版本目录别名冲突**：`[versions]` 里的版本键名不能与库/插件别名前缀混淆，曾把 `room`/`ksp` 版本写进 `[libraries]` 导致"无效依赖表示法"。
10. **仓库公开**：勿提交私钥；`.ssh/` 已忽略，私钥在 `/root/.ssh/id_ed25519`。
11. **Robolectric UI 测试**：需 `testOptions.unitTests.isIncludeAndroidResources = true`，否则报 `Unable to resolve activity for ComponentActivity`；测试用 `@Config(sdk = [35])`。
12. **依赖下载偶发 TLS 握手失败**：重试即可（加长超时或降低 `--max-workers`）。

## 正式签名（仓库外）

| 项 | 位置 |
|---|---|
| keystore | `/root/keystore/release.jks`（PKCS12，别名 `yg-release`，有效期 10000 天） |
| 签名属性 | `/root/keystore/signing.properties`（权限 600） |

`app/build.gradle.kts` 优先读 CI 环境变量 `KEYSTORE_FILE`/`KEYSTORE_PASSWORD`/`KEYSTORE_ALIAS`/`KEY_PASSWORD`，其次读本机 signing.properties；都没有则不签名。
CI 需配四个 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEYSTORE_ALIAS`、`KEY_PASSWORD`。
**备份 `/root/keystore/`**，丢了就无法签出同签名更新包。

## 测试

- `CounterViewModelTest` 3 个（MockK + coroutines-test）
- `CounterScreenTest` 2 个（Compose UI + Robolectric，JVM 上跑，无需真机）
- 运行：`sh gradlew testDebugUnitTest`（全部 5 个通过）

## CI / 发布

- GitHub Actions：push main/master 自动 **跑测试** + `assembleDebug`（JDK 21），上传 Artifacts（14 天）+ 发 Releases（tag `build-NN`）
- 配了签名 Secrets 时额外构建并发布已签名 `app-release.apk`；未配置则跳过
- Releases 直链：`https://github.com/chen121212dong/app/releases/download/build-NN/app-debug.apk`
- 已验证：升级后 APK 装机，Compose 计数器递增 + Room 持久化 + 网络请求（显示 jsonplaceholder 的 title）全部正常（2026-12-15）
