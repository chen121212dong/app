# 开发过程笔记

> 记录 `com.yg.hello` 从零到可离线出包的完整过程。
> 环境细节见 [environment.md](environment.md)，现状速查见 [PROJECT.md](PROJECT.md)。

## 总览

这是一套「手机上写代码、云端编译出 APK」的安卓练习工程。核心思路是把**写代码**（手机本地 proot 环境）和**编译**（GitHub Actions）拆开，不需要 Android Studio，也不需要本地配 SDK。后来（2026-12-15）又补上了本地离线构建作为保底。

学习路线按「构建 → 安装 → 看日志 → 改 → 再构建」的循环推进，先 Kotlin + XML 打基础，暂不上 Compose。

## 第一阶段：建工程 + 打通 CI（2026-12-13）

### 1. 初始化项目（`32815d0`）
搭起最小安卓工程：
- Kotlin + XML，`AppCompatActivity` + `ConstraintLayout`
- 一个计数器示例：`MainActivity.kt` 里 `count++` 刷新 TextView，用来验证链路
- 技术栈：Gradle 8.7 / AGP 8.5.2 / Kotlin 1.9.24 / JDK 17 / compileSdk 34 / minSdk 24
- 加了 GitHub Actions `build.yml`：push main/master → `assembleDebug` → 上传 Artifacts

### 2. 忽略 SSH 目录（`511d35b`）
`/sdcard` 是 FUSE，不接受私钥所需的 `chmod 600`（只能到 0660），所以私钥放 `/root/.ssh/id_ed25519`，项目里只留 `.ssh/config` 公钥配置。把 `.ssh/` 写进 `.gitignore`，并设 `git config core.fileMode false`（FUSE 不保留权限位）。

### 3. 修 CI（`62a4365`）
CI 里改为直接 `./gradlew`，chmod 失败要让构建失败（fail loudly），避免静默出问题。

### 4. 发布到 Releases（`d1226ed`）
加分 `softprops/action-gh-release`：每次构建发一个 `build-NN` prerelease，附带 `app-debug.apk`。这样下载不用登录 GitHub；Actions 里的 Artifacts 14 天就删，Releases 更持久。

前三次构建（#1 2m39s、#2 48s、#3 2m14s）全绿，缓存生效后约 1–2 分钟。

### 阶段成果
写了一份 337 行的 [PROJECT.md](PROJECT.md)（`962e2fe`），把现状、技术栈、CI 出包、拿 APK、踩坑、学习路线、排障速查全部记录下来。当时结论是「本地完全不能构建，CI 是单点」。

## 第二阶段：补本地构建保底（2026-12-15）

目标：GitHub Actions 挂了或断网也能出包。最终 `BUILD SUCCESSFUL`，APK 装机验证通过（`a106dae`）。

### 1. 探查环境
`aarch64` proot，初始状态：无 java、无 SDK、无 curl/wget/unzip，网络通，apt 源可用（arm64）。磁盘充足。确认 `gradlew` 在 FUSE 上无执行位。

### 2. 装 JDK 17
`apt install openjdk-17-jdk-headless`。踩坑：proot 缺 `/usr/share/man/man1`，`update-alternatives` 建符号链接失败导致 dpkg 配置报错 —— `mkdir -p` 补目录后 `dpkg --configure -a` 解决。得到 17.0.21.1。

### 3. 装 Android SDK
下载 commandline-tools 时连踩两个坑：
- **新版**（24.0）的 `android` 二进制是 x86-64，aarch64 上报 `Exec format error` → 换**旧版 9477386**，其 sdkmanager 是纯 Java，能跑。
- 用它装 `platforms;android-34` + `build-tools;34.0.0` + `platform-tools`，装在原生 `/root/android-sdk`（不放 `/sdcard`）。

### 4. 解决 aapt2 架构问题（最关键）
build-tools 里的 `aapt`/`aapt2`/`aidl`/`zipalign` 都是 x86-64，aarch64 直接跑报 `Exec format error`。方案：`qemu-user-static` 二进制翻译。
- 装 `qemu-user-static` + amd64 运行时库。arm64 的 `ports.ubuntu.com` 没有 amd64 包 → 单独加 `archive.ubuntu.com` 的 `[arch=amd64]` 源，装 `libc6:amd64` 等。
- 把每个 x86-64 工具改名 `*.x86_64`，原位置放 exec qemu 的包装脚本。

### 5. 第一次构建失败 → 找到 AGP 的隐藏坑
`assembleDebug` 报 `AAPT2 Daemon startup failed` / `Syntax error: "(" unexpected`。查日志发现 AGP 8.5.2 **不用 SDK 里的 aapt2**，而是从 Maven 缓存解压自己的 `aapt2-8.5.2-11315950-linux`（同样是 x86-64，且没被包装）。
解法：复制那份精确版本 aapt2，单独做 qemu 包装，用全局属性 `android.aapt2FromMavenOverride=/root/android-sdk/aapt2-agp/aapt2` 指过去。写在 `/root/.gradle/gradle.properties`（不入库、不影响 CI）。

### 6. 第二次构建成功
`BUILD SUCCESSFUL in 1m 26s`，产出 5.7 MB `app-debug.apk`。再封装两个脚本：
- `setup-local-build.sh` —— 一键装机/环境重建（含上述所有坑的处理）
- `build-local.sh` —— 日常出包（增量 22 秒）

### 7. 装机验证
adb 直连不可用（Shizuku 未开、无线调试端口随机），改走系统「文件管理」→ 安装包 → 系统安装器。中途要过 vivo 账号密码验证（用户自行完成）。`com.yg.hello` 安装成功，打开显示「点击了 1 次」，点「点我」递增到 5 —— 计数器运行正常，整条链路验证通过。

### 阶段成果
更新 PROJECT.md（+108/−27）、README.md，新增两个脚本并提交推送。清理了约 295 MB 临时下载与日志。

## 提交历史

| 提交 | 日期 | 内容 |
|---|---|---|
| `32815d0` | 12-13 | init：最小 Kotlin+XML app + CI |
| `511d35b` | 12-13 | 忽略本地 `.ssh` 目录 |
| `62a4365` | 12-13 | CI 直接用 gradlew，chmod 失败即报错 |
| `d1226ed` | 12-13 | CI 发布 APK 到 Releases |
| `962e2fe` | 12-13 | 添加 PROJECT.md（现状与排障） |
| `a106dae` | 12-15 | 本地离线构建工具链 + APK 验证 |

## 经验与备忘

1. **把复杂环境拆开**：手机只写代码，编译交给云；后来云端加本地保底，两条腿走路。
2. **arm64 上的 x86-64 陷阱**：新版命令行工具、build-tools、AGP 自带的 aapt2 都可能是 x86-64，qemu 翻译要覆盖全部来源。
3. **配置分层**：SDK/local.properties 在项目内（被 gitignore），aapt2 override 等机器专属配置放全局 `~/.gradle`，这样 CI 不受污染。
4. **文档即记忆**：PROJECT.md 记录踩坑，environment.md 记录环境，脚本固化流程 —— 换手机或重装能快速恢复。
5. **待办**：升级 AGP/Kotlin/compileSdk（升级后要同步 aapt2 override 版本号）、加 assembleRelease + 正式签名、确保 keystore 不入库。
