# 项目说明

手机端安卓开发练习项目的完整现状记录。写于 2026-12-13。

---

## 一、这是什么

一套**手机上写代码、云端编译出 APK**的开发链路。核心思路是把「写代码」和「编译」拆开：

- **写代码**：手机本地的 Ubuntu 环境里编辑
- **编译**：GitHub Actions 云端自动构建
- **安装**：从 Releases 直接下载 APK

不需要在手机上装 Android Studio，也不需要在本地配 Android SDK。

| 项 | 值 |
|---|---|
| 仓库 | https://github.com/chen121212dong/app |
| 可见性 | **公开（Public）** |
| 本地路径 | `/sdcard/dsh/workspace/游戏/app` |
| 包名 | `com.yg.hello` |
| 应用名 | Hello |

---

## 二、当前技术栈（2026-12-15 已升级到最新）

| 组件 | 版本 | 说明 |
|---|---|---|
| JDK | 21.0.13.1 | arm64 原生，CI 与本地统一 |
| Gradle | 9.9.3 | wrapper 锁定 |
| Android Gradle Plugin | 9.5.3 | Maven 最新稳定版（9.6 文档已出但产物未发布） |
| Kotlin | 内置于 AGP 9 | 无需 `org.jetbrains.kotlin.android` 插件；Compose compiler 插件 2.5.0 |
| compileSdk | 37.2 | `release(37){minorApiLevel=2}`；Compose 库要求 ≥37.1 |
| targetSdk | 37 | Android 17 |
| minSdk | 24 | Android 7.0 起 |
| UI | Jetpack Compose + Material3 | BOM `2026.12.00`，XML 布局已全部移除 |
| 架构 | ViewModel + StateFlow / Repository / Room(KSP) / Hilt / Retrofit 3 + 协程 | 依赖集中在 `libs.versions.toml` |

> 已从「Kotlin 1.9 + XML + AGP 8.5」全面升级到 2026 年底主流栈。升级过程见 [DEVELOPMENT_LOG.md](DEVELOPMENT_LOG.md)。

---

## 三、目录结构

```
app/                                ← 本地仓库根
├── .github/workflows/build.yml     CI 配置：测试 + 构建 + 发 Release
├── .gitignore                      忽略规则（含 .ssh/、.kotlin/）
├── .ssh/
│   ├── config                      SSH 配置，指向 /root/.ssh 的私钥
│   └── id_ed25519.pub              公钥（私钥不在仓库里）
├── gradle/wrapper/                 Gradle wrapper（jar + properties）
├── gradlew                         wrapper 启动脚本
├── build.gradle.kts                根构建脚本，声明插件版本
├── settings.gradle.kts             仓库源与模块声明
├── gradle/libs.versions.toml       版本目录（所有依赖/插件版本集中管理）
├── gradle.properties                JVM 内存、并行、缓存开关
├── PROJECT.md / environment.md / DEVELOPMENT_LOG.md   项目文档
├── scripts/
│   ├── setup-local-build.sh        本地工具链一次性装机
│   └── build-local.sh              本地出包
└── app/                             ← 应用模块
    ├── build.gradle.kts            模块配置：SDK 版本、依赖、插件
    ├── proguard-rules.pro          混淆规则（当前空）
    └── src/main/
        ├── AndroidManifest.xml     清单：Application + Activity + INTERNET 权限
        └── java/com/yg/hello/
            ├── CounterApplication.kt      @HiltAndroidApp
            ├── MainActivity.kt            @AndroidEntryPoint + Compose UI
            ├── CounterViewModel.kt        @HiltViewModel + StateFlow
            ├── data/                      Entity / Dao / Database / Repository / ApiService
            └── di/                        DatabaseModule / NetworkModule（Hilt Provider）
```

---

## 四、CI 出包流程

### 触发条件
- push 到 `main` 或 `master`
- 手动点 Actions 页面的「Run workflow」

### 执行步骤

1. Checkout 代码
2. 装 JDK 21
3. 配 Gradle（带缓存）
4. `chmod +x gradlew`
5. **跑单元测试**：`./gradlew testDebugUnitTest --no-daemon --stacktrace`
6. `./gradlew assembleDebug --no-daemon --stacktrace`
7. 上传 debug APK 到 Artifacts（保留 14 天）
8. 若配置了签名 Secrets：解 `KEYSTORE_BASE64`、跑 `./gradlew assembleRelease`、上传已签名 release APK
9. **发布到 Releases**（tag 名 `build-<序号>`，标记为 prerelease；有签名时同时含 `app-release.apk`）

缓存生效后单次构建约 1–2 分钟。

---

## 五、怎么拿到 APK

### 方式一：Releases（推荐）

打开 https://github.com/chen121212dong/app/releases

点最新的 `build-NN`，下载 `app-debug.apk`。

- **不用登录**
- **直接是 apk，不用解压**

也可以直接用固定格式的直链：

```
https://github.com/chen121212dong/app/releases/download/build-4/app-debug.apk
```

把 `build-4` 换成你要的版本号。

### 方式二：Actions Artifacts

Actions 页面点进某次运行 → 滑到页面底部 → Artifacts 区块 → 下载 zip → 解压。

- **必须登录 GitHub**
- 产物是 zip，要解压
- 14 天后自动删除

### 方式三：本地构建（离线保底）

不依赖 GitHub，断网也能出包：

```bash
cd "/sdcard/dsh/workspace/游戏/app"
sh scripts/build-local.sh
```

产物在 `app/build/outputs/apk/debug/app-debug.apk`。首次/环境重建先跑
`sh scripts/setup-local-build.sh`，详见第八节。

---

## 六、日常开发循环

```bash
cd "/sdcard/dsh/workspace/游戏/app"

# 改代码后
git add -A
git commit -m "feat: 你的改动"
git push
```

CI 跑完（约 1–2 分钟）后 Releases 里就有新的 APK。

---

## 七、必须注意的事项

### ⚠️ 1. `/sdcard` 是 FUSE 挂载，有三个限制

这是踩过的坑，务必记住：

| 限制 | 现象 | 应对 |
|---|---|---|
| **noexec** | `./gradlew` 报 Permission denied | 用 `sh gradlew` 或换到 `/root` 下构建 |
| **不保留权限位** | gradlew 的 755 存不住 | 已设 `git config core.fileMode false` |
| **不接受 chmod 600** | 私钥权限只能到 0660，SSH 拒绝使用 | 私钥必须放 `/root/.ssh` |

**第 3 条是硬性的**：SSH 要求私钥权限严格到 600，FUSE 做不到。所以私钥放在 `/root/.ssh/id_ed25519`，项目里的 `.ssh/config` 指过去。

### ⚠️ 2. 仓库是公开的

- 代码谁都能看
- 别人可以 fork 和提 PR
- **不要随意批准陌生人的 workflow 运行**，那是往 CI 里塞代码的路径
- 将来接商业项目**必须先转私有**

### ⚠️ 3. 私钥安全

当前状态：**没有泄露**。已做过全历史扫描，确认：

- 全部提交历史里从未出现 `.ssh/` 或私钥文件
- 全部 git 对象里 0 命中 `BEGIN OPENSSH PRIVATE KEY`
- `.ssh/` 已被 `.gitignore` 挡住

**但要记住两条：**

1. **不要直接打包发送整个项目目录**，`.ssh/` 会跟着走。分享用 `git clone`
2. 换手机或重装环境时，要自己备份 `/root/.ssh/id_ed25519`

### ✅ 4. 本地构建已打通（2026-12-15 补齐）

不再是 CI 单点，GitHub Actions 挂了也能本地出包。四项全部就位：

| 项 | 状态 | 位置 |
|---|---|---|
| JDK 21 | ✅ | apt `openjdk-21-jdk-headless` 21.0.13.1（系统） |
| Android platform 37.0 + 37.2 | ✅ | `/root/android-sdk/platforms/android-37.0`、`android-37.2` |
| build-tools 37.0.0 | ✅ | `/root/android-sdk/build-tools/37.0.0`，x86-64，已 qemu 包装 |
| gradlew 可执行 | ✅ 绕过 | FUSE noexec，用 `sh gradlew`（脚本已封装） |

SDK 装在原生 `/root/android-sdk`（不放 `/sdcard`，那边 noexec 跑不动二进制）。
`local.properties` 指向它；因为已被 `.gitignore` 忽略，不影响 CI。

日常出包只需一条命令：

```bash
cd "/sdcard/dsh/workspace/游戏/app"
sh scripts/build-local.sh
```

环境被清空后，用 `sh scripts/setup-local-build.sh` 一键重建，详见第八节。

### ✅ 5. AAPT2 架构问题（已解决）

Google 官方 build-tools 的 `aapt2`/`aapt`/`aidl`/`zipalign` 都是 x86-64 二进制，
aarch64 上直接跑报 `Exec format error`。已用 `qemu-user-static` 二进制翻译解决，
覆盖了两处来源：

1. **SDK build-tools**：每个 x86-64 工具改名成 `*.x86_64`，原位置换成 qemu 包装脚本。
2. **AGP 自带的 aapt2**：AGP 从 Maven 缓存取自己的 aapt2（8.5.2 与 9.5.3 实测都是
   `aapt2-8.5.2-11315950-linux`），不走 SDK 那份。用全局属性
   `android.aapt2FromMavenOverride` 指向包装好的副本（写在 `/root/.gradle/gradle.properties`，
   **不进仓库、不影响 CI**）。

前置条件：装 `qemu-user-static` + amd64 运行时库（`libc6:amd64` 等）。
代价是 aapt2 走翻译有性能损耗，但单次构建仍约 1–2 分钟，可接受。

> 升级到 AGP 9.5.3 后实测 aapt2 版本没变，旧 override 继续有效；将来若 AGP 换了 aapt2
> 版本（缓存里出现新目录），需重新包装并用 `find` 定位，更新 override。

---

## 八、SSH 与推送

### 配置位置

| 文件 | 内容 |
|---|---|
| `/root/.ssh/id_ed25519` | 私钥，权限 600 |
| `/sdcard/dsh/workspace/游戏/app/.ssh/config` | SSH 配置，指向上面那把私钥 |
| git 本地配置 | `core.sshCommand` 指向项目内 config |

### 为什么走 443 端口

22 端口在这台机器上连不通（`Connection closed by 198.18.0.20 port 22`），所以改用 GitHub 的 `ssh.github.com:443`。

`.ssh/config` 里写的是：

```
Host github.com
  HostName ssh.github.com
  Port 443
  User git
  IdentityFile /root/.ssh/id_ed25519
  IdentitiesOnly yes
  StrictHostKeyChecking accept-new
```

### 验证命令

```bash
cd "/sdcard/dsh/workspace/游戏/app"
git ls-remote origin          # 能返回 refs/heads/main 就正常
```

### 本地构建工具链详解（离线保底，2026-12-15）

SDK 装在原生文件系统 `/root/android-sdk`（`/sdcard` 是 FUSE，noexec，跑不了二进制）。
组件清单：

| 组件 | 位置 | 来源 |
|---|---|---|
| JDK 21 | 系统 `/usr/lib/jvm/java-21-openjdk-arm64` | apt（arm64 原生） |
| cmdline-tools | `/root/android-sdk/cmdline-tools/latest` | 旧版 9477386（纯 Java，新版 `android` 是 x86-64 跑不了） |
| platform 37.0 + 37.2 | `/root/android-sdk/platforms/android-37.0`、`android-37.2` | sdkmanager（编译用 37.2） |
| build-tools 37 | `/root/android-sdk/build-tools/37.0.0` | sdkmanager |
| aapt2 override | `/root/android-sdk/aapt2-agp/aapt2` | AGP Maven 缓存副本 + qemu 包装 |
| qemu 翻译 | `/usr/bin/qemu-x86_64-static` + amd64 libc | apt |

**两个脚本：**

- `scripts/setup-local-build.sh` —— 一次性装机：apt 装 JDK/qemu、加 amd64 源装 libc、
  下 SDK、包装 build-tools 的 x86-64 二进制、配置 aapt2 override。环境清空后重跑。
- `scripts/build-local.sh` —— 日常出包：设好环境变量，`sh gradlew assembleDebug`。

**关键坑（都已写进脚本）：**
1. `update-alternatives` 需要 `/usr/share/man/man1`，proot 里常缺 → 先 `mkdir -p`。
2. 新 cmdline-tools 的 `android` 是 x86-64 → 用旧版 9477386 的纯 Java sdkmanager。
3. arm64 仓库没有 amd64 包 → 单独加 `archive.ubuntu.com` 的 `[arch=amd64]` 源。
4. AGP 用的是 Maven 缓存里的 aapt2，不是 SDK 那份 → 必须走
   `android.aapt2FromMavenOverride`（写在 `/root/.gradle/gradle.properties`，不进仓库）。
5. `/sdcard` noexec → gradlew 一律加 `sh` 前缀。
6. Compose BOM 要求 compileSdk ≥37.1 → AGP 9 用 `release(37){minorApiLevel=2}` 指定 37.2。
7. CI 也必须升 JDK 21（`build.yml` 的 `setup-java`），否则 Gradle 9 构建失败。

配置全部落在 `/root` 或 `~/.gradle`，**不进 git、不影响 GitHub Actions**。

---

## 九、当前示例应用

一个计数器 + 网络请求示例，用来验证整条现代安卓开发链路。

**架构分层：**
- `MainActivity`（`@AndroidEntryPoint`）→ `setContent { MaterialTheme { CounterScreen() } }`
- `CounterScreen`（`@Composable`）：`collectAsState` 观察 ViewModel 的 StateFlow，两个按钮「点我」「加载网络数据」
- `CounterViewModel`（`@HiltViewModel`）：`count: StateFlow<Int>` 来自 Room DAO，`increment()` 写库，`loadTodo()` 走网络
- `CounterRepository`：注入 `ApiService` + `CounterDao`，隔离数据源
- `data/`：Room（Entity/Dao/Database）+ Retrofit ApiService + Todo 模型
- `di/`：Hilt 提供 DAO（`DatabaseModule`）和 ApiService（`NetworkModule`）

**验证标准**：装上后点「点我」数字递增，点「加载网络数据」显示 `jsonplaceholder.typicode.com/todos/1` 的 title；都已实测通过。

---

## 九又二分之一、正式签名与测试

### 正式签名

- keystore：`/root/keystore/release.jks`（PKCS12，别名 `yg-release`），密码在 `/root/keystore/signing.properties`，**都在仓库外**
- `app/build.gradle.kts` 读签名配置的顺序：CI 环境变量 `KEYSTORE_FILE` / `KEYSTORE_PASSWORD` / `KEYSTORE_ALIAS` / `KEY_PASSWORD` → 本机 `/root/keystore/signing.properties`；都没有则不签名（debug 仍可构建）
- 本地出正式包：`sh gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`
- CI：仓库配好 `KEYSTORE_BASE64`（base64 的 keystore）、`KEYSTORE_PASSWORD`、`KEYSTORE_ALIAS`、`KEY_PASSWORD` 四个 Secrets 后自动构建并发布已签名 release；未配置则跳过
- 备份提醒：换手机或重装环境前要自己备份 `/root/keystore/`，丢了就无法再签出同签名的更新包

### 测试

```bash
sh gradlew testDebugUnitTest      # 跑全部 5 个测试
```

- `CounterViewModelTest`（3 个）：用 MockK mock Repository + `kotlinx-coroutines-test` 测 increment 写库、loadTodo 成功/失败态
- `CounterScreenTest`（2 个）：Compose UI 测试用 Robolectric 在 JVM 上跑（`@Config(sdk = [35])`），不需要真机/模拟器
- 关键配置：`testOptions.unitTests.isIncludeAndroidResources = true`（Robolectric 需要合并清单与资源，否则报 Activity 无法解析）
- CI 在构建前跑 `testDebugUnitTest`，挂掉即中止

---

## 十、待办与后续方向

### 可选补强

- [x] 装 APK 到手机验证一次——计数器递增 + 网络请求均正常
- [x] 补本地构建能力（JDK + SDK + build-tools + aapt2 兼容）——2026-12-15 完成
- [x] 升级到 2026 年底最新栈——Gradle 9.9.3 / AGP 9.5.3 / 内置 Kotlin / SDK 37.2 / Compose + ViewModel/Room/Hilt/Retrofit，2026-12-15 完成
- [x] 加 `assembleRelease` + 正式签名——2026-12-15 完成
- [x] 确保 keystore 不提交进仓库——keystore 与密码在 `/root/keystore/`（仓库外）
- [x] 写 Compose UI 测试与 ViewModel 单元测试——ViewModel 3 个单测 + Robolectric UI 2 个测试，全绿

### 学习路线建议

当前项目已经是 Compose + MVVM 架构，可按下面的顺序继续深入（每一步都可以在现有代码上扩展）：

1. **Kotlin 基础** —— 变量、函数、null 安全、类与接口、lambda、协程
2. **Activity 生命周期** —— onCreate / onStart / onResume / onPause / onStop / onDestroy
3. **Jetpack Compose** —— Composable、状态提升、`remember` / `collectAsState`、布局与列表（`LazyColumn`）
4. **ViewModel + StateFlow** —— UI 状态管理，已有计数器示例可对照
5. **数据持久化** —— Room（已有），可继续学关系表、迁移、DataStore
6. **异步与协程** —— `viewModelScope`、Flow 操作符、异常处理
7. **网络请求** —— Retrofit + 协程（已有），可继续学错误处理、分页、拦截器
8. **依赖注入** —— Hilt（已有），可继续学 Module、作用域、测试替身
9. **测试** —— ViewModel 单测 + Robolectric Compose 测试（已有），可继续学 UI 测试覆盖与 TDD
10. **架构深化** —— MVI、模块化、正式签名与发布流程

---

## 十一、排障速查

| 症状 | 排查 |
|---|---|
| CI 构建失败 | 看 Actions 日志，`--stacktrace` 有完整调用栈 |
| CI 成功但没 APK | 检查 `app/build/outputs/apk/debug/` 路径对不对 |
| Releases 里没有 | 看 `permissions: contents: write` 在不在 |
| `./gradlew` Permission denied | FUSE noexec，用 `sh gradlew` |
| SSH 报权限太开放 | 私钥不在 `/root/.ssh` 或被 chmod 改过 |
| CI 突然全失败（升级后） | 检查 `build.yml` 的 `java-version`：Gradle 9 必须 JDK 21 |
| `Exec format error`（本地构建） | x86-64 工具没包装，重跑 `setup-local-build.sh` |
| `AAPT2 Daemon startup failed` / `Syntax error: "(" unexpected` | AGP 的 aapt2 没走 override，检查 `/root/.gradle/gradle.properties` 的 `android.aapt2FromMavenOverride` |
| 升级 AGP 后 aapt2 又报架构错 | Maven 缓存 aapt2 版本号变了，更新 `setup-local-build.sh` 的 aapt2 定位并重配 override |
| `checkDebugAarMetadata` 要求 compileSdk ≥37.1 | Compose BOM 2026.12 的要求；用 `release(37){minorApiLevel=2}`，光写整数 37 不够 |
| resource style/Theme.Material3 not found | Compose 应用不需要 material XML 主题，用 `android:Theme.Material.Light.NoActionBar` |
| `Invalid version catalog dependency notation` | `libs.versions.toml` 里版本键不能和库/插件别名混淆；版本只能写在 `[versions]` 段 |
| `Could not determine SDK root` | sdkmanager 要用旧版 9477386，且带 `--sdk_root=/root/android-sdk` |
| git 一直显示 gradlew 改动 | `core.fileMode false` 没设 |
| adb 连不上手机 | 无线调试没开，或端口变了（Android 每次随机） |

### adb 无线调试说明

Shizuku 开的无线调试**不是常驻的**：手机重启、服务被系统清理、配对过期都会失效。Android 每次开启会分配随机端口，不固定 5555。

需要时：设置 → 开发者选项 → 无线调试 → 打开，看显示的 `IP:端口`，然后：

```bash
adb connect <IP>:<端口>
adb install -r app-debug.apk
adb logcat -s AndroidRuntime
```

---

## 十二、快速参考

```bash
# 进入项目
cd "/sdcard/dsh/workspace/游戏/app"

# 提交并触发构建
git add -A && git commit -m "feat: xxx" && git push

# 看远程状态
git ls-remote origin

# 看提交历史
git log --oneline

# 本地出包（离线保底，FUSE 下需 sh 前缀）
sh scripts/build-local.sh
sh gradlew assembleRelease    # 正式签名包（keystore 在 /root/keystore/）

# 跑测试（ViewModel 单测 + Robolectric UI 测试）
sh gradlew testDebugUnitTest

# 环境重建后一次性装机
sh scripts/setup-local-build.sh

# 手动跑一次 workflow（需要 gh 已登录）
gh workflow run build.yml
```

**仓库地址**：https://github.com/chen121212dong/app
**Releases**：https://github.com/chen121212dong/app/releases
**Actions**：https://github.com/chen121212dong/app/actions
