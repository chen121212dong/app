# 开发过程笔记

> 记录 `com.yg.hello` 从零到可离线出包、再到升级到 2026 年底最新技术栈的完整过程。
> 环境细节见 [environment.md](environment.md)，现状速查见 [PROJECT.md](PROJECT.md)。
> 下文按时间顺序记录：第一、二阶段是历史（当时的 Kotlin+XML/AGP8 描述如实保留），第三阶段已完成全面升级，现状以 PROJECT.md / environment.md 为准。

## 总览

这是一套「手机上写代码、云端编译出 APK」的安卓练习工程。核心思路是把**写代码**（手机本地 proot 环境）和**编译**（GitHub Actions）拆开，不需要 Android Studio，也不需要本地配 SDK。后来（2026-12-15）又补上了本地离线构建作为保底。

学习路线按「构建 → 安装 → 看日志 → 改 → 再构建」的循环推进：早期先用 Kotlin + XML 打基础，第三阶段（2026-12-15 晚）已全面升级到 Compose + 现代架构。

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

## 第三阶段：升级到 2026 年底最新技术栈（2026-12-15 晚）

目标：从「Kotlin 1.9 + XML + AGP 8.5」全面对齐最新栈，并保留双通道出包。全程分阶段提交，每个小 CL 都能独立编译、好回滚。升级前打了本地 tag `pre-upgrade-20261215` 作回退点。

### 1. 核实真实版本（避免踩文档陷阱）
- 搜索结果里 AGP 9.6 的文档页已放出，但 Maven 实际最新稳定版是 **9.5.3**（9.6 产物 404）→ 按「取同系列最新稳定版」用 9.5.3。
- Gradle 9.9.3、Compose BOM 2026.12.00、Compose compiler 插件 2.5.0 均核实存在。
- platform 稳定包名是 `android-37.0`/`android-37.2`（不是 `android-37`）；build-tools 37.0.0。
- 装了 JDK 21（arm64 原生）。

### 2. 构建工具链（提交 `207d06f`）
- 引入 `gradle/libs.versions.toml` 版本目录统一管理。
- AGP 9 内置 Kotlin：删掉 `org.jetbrains.kotlin.android` 插件；compileSdk/targetSdk 37、Java 21。
- 保留 XML 先确保能出包——首次试编 `BUILD SUCCESSFUL`，内置 Kotlin 正常工作。

### 3. 本地构建适配（提交 `4289769`）
- 关键发现：AGP 9.5.3 仍用 `aapt2-8.5.2-11315950`，旧 override 继续有效。
- 包装 build-tools 37 的 x86-64 工具；脚本 JDK21/SDK37；清缓存后本地构建 32 秒成功。

### 4. UI 转 Compose（提交 `4351895`）
- BOM 2026.12.00 + Material3，`ComponentActivity` + `setContent`。
- 连踩两个坑：
  1. Compose 库要求 compileSdk ≥37.1 → 整数 37 被判为 37.0 失败；查到 AGP 9 的 `CompileSdkSpec`，改用 `release(37){minorApiLevel=2}` 指定 37.2。
  2. 删了 material 依赖后 Manifest 引用的 Material3 XML 主题找不到 → 换成 `android:Theme.Material.Light.NoActionBar`。
- APK 从 5.6 MB 涨到 13 MB；装机后 Compose 计数器递增正常。

### 5. 架构组件（四个提交）
- `26bd87a` ViewModel + StateFlow：计数状态移出 Composable。
- `9c4d327` Room + KSP：计数持久化。AGP 9 移除 kapt → KSP 2.3.15；踩坑：把 `room`/`ksp` 版本键误写进 `[libraries]` 段导致「无效依赖表示法」，移到 `[versions]` 段解决。
- `2d67a18` Hilt：`@HiltAndroidApp`/`@AndroidEntryPoint`/`@HiltViewModel`，注入 DAO 和 ViewModel。
- `ce62d04` Retrofit 3 + Repository + Gson + 协程；**同时修 CI**：`build.yml` 还是 JDK 17，Gradle 9 必失败，改成 21——这就是用户收到的「Build APK: All jobs have failed」邮件的根因。

### 6. 装机验证与清理
- 最终版 APK（14 MB）装机，逐项实测：Compose UI、计数器递增、Room、Hilt 注入、网络请求（显示 jsonplaceholder 的 title「delectus aut autem」）全部正常。
- 清理未用依赖条目、消掉 Room schema warning；重新编译 0 警告通过。

### 阶段成果
从旧栈全面升级到 2026 年底最新栈，双通道出包都验证通过，三份文档同步更新。共 8 个提交。

## 第四阶段：正式签名与测试（2026-12-15 深夜）

补齐最后三项待办：release 正式签名、keystore 不入库、ViewModel + Compose 测试。

### 1. 正式签名
- 在仓库外生成 keystore：`/root/keystore/release.jks`（PKCS12，别名 `yg-release`，RSA 2048，10000 天），签名属性放 `/root/keystore/signing.properties`（权限 600）。
- `app/build.gradle.kts` 读签名配置的顺序：环境变量 `KEYSTORE_FILE`/`KEYSTORE_PASSWORD`/`KEYSTORE_ALIAS`/`KEY_PASSWORD` → 本机 signing.properties；都没有则不签名，debug 仍能构建（对 CI/别人 clone 都友好）。
- 踩坑：Kotlin 脚本里 `signingConfigs.create` 需要对可空值做 `!!`，否则 `Argument type mismatch: actual type is 'String?'`。
- 验证：`assembleRelease` 成功（9.1 MB APK），检查到 `APK Sig Block 42`（v2/v3 签名方案）。

### 2. CI 签名（提交 `da9d9d1`）
- `build.yml` 增加：解 `KEYSTORE_BASE64` 到 runner、有签名 Secrets 才 `assembleRelease`、上传并发布 release APK；没配置就跳过并给 notice。
- 需在仓库配置 4 个 Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEYSTORE_ALIAS`、`KEY_PASSWORD`。

### 3. ViewModel 单测（提交 `c9413b8`）
- 用 MockK mock `CounterRepository` + `kotlinx-coroutines-test`（`StandardTestDispatcher` + `Dispatchers.setMain`）。
- 3 个用例：increment 写库（saveCount(1)）、loadTodo 成功更新 title、失败显示「加载失败」。
- 踩坑：`advanceUntilIdle` 要显式 `import kotlinx.coroutines.test.advanceUntilIdle`。
- 结果：3/3 通过。

### 4. Compose UI 测试（提交 `d719600`）
- 本机没有设备/模拟器，androidTest 仪器测试跑不了 → 改用 **Robolectric 在 JVM 上跑** Compose UI 测试。
- 2 个用例：初始计数与按钮显示、点击「加载网络数据」后显示网络返回 title。
- 踩坑：首次报 `Unable to resolve activity for ComponentActivity` → 需要在 `testOptions.unitTests` 加 `isIncludeAndroidResources = true`，让 Robolectric 拿到合并清单和资源。
- 踩坑：依赖下载偶发 TLS 握手失败，重试（低并发/延长超时）后恢复。
- 结果：2/2 通过，加上 ViewModel 共 5 个测试全绿。

### 5. CI 加测试 + 文档
- `build.yml` 在构建前跑 `testDebugUnitTest`。
- PROJECT.md / environment.md / DEVELOPMENT_LOG.md 同步签名与测试说明；三条待办全部打勾。

## 提交历史

| 提交 | 日期 | 内容 |
|---|---|---|
| `32815d0` | 12-13 | init：最小 Kotlin+XML app + CI |
| `511d35b` | 12-13 | 忽略本地 `.ssh` 目录 |
| `62a4365` | 12-13 | CI 直接用 gradlew，chmod 失败即报错 |
| `d1226ed` | 12-13 | CI 发布 APK 到 Releases |
| `962e2fe` | 12-13 | 添加 PROJECT.md（现状与排障） |
| `a106dae` | 12-15 | 本地离线构建工具链 + APK 验证 |
| `ef0098b` | 12-15 | environment.md + 本开发日志 |
| `207d06f` | 12-15 | 构建链升级：Gradle 9.9.3 / AGP 9.5.3 / JDK 21 / SDK 37（内置 Kotlin） |
| `4289769` | 12-15 | 本地离线构建适配 AGP9 |
| `4351895` | 12-15 | UI 迁移到 Jetpack Compose + Material3 |
| `26bd87a` | 12-15 | ViewModel + StateFlow |
| `9c4d327` | 12-15 | Room 持久化（KSP） |
| `2d67a18` | 12-15 | Hilt 依赖注入 |
| `ce62d04` | 12-15 | Retrofit 网络层 + Repository + CI 修 JDK 21 |
| `3024d9d` | 12-15 | 全部文档更新到最新栈 |
| `f342595` | 12-15 | release 正式签名配置 |
| `da9d9d1` | 12-15 | CI 用 Secrets 构建并发布已签名 release |
| `c9413b8` | 12-15 | ViewModel 单元测试（3 个） |
| `d719600` | 12-15 | Compose UI 测试（Robolectric，2 个） |

## 经验与备忘

1. **把复杂环境拆开**：手机只写代码，编译交给云；后来云端加本地保底，两条腿走路。
2. **arm64 上的 x86-64 陷阱**：新版命令行工具、build-tools、AGP 自带的 aapt2 都可能是 x86-64，qemu 翻译要覆盖全部来源。
3. **配置分层**：SDK/local.properties 在项目内（被 gitignore），aapt2 override 等机器专属配置放全局 `~/.gradle`，这样 CI 不受污染。
4. **文档即记忆**：PROJECT.md 记录踩坑，environment.md 记录环境，脚本固化流程 —— 换手机或重装能快速恢复。
5. **文档日期不等于产物可用性**：AGP 9.6 文档先出但 Maven 未发布，按实际产物取 9.5.3。
6. **内置 Kotlin 是 AGP 9 大断点**：不再需要 kotlin android 插件，kapt 全面让位 KSP。
7. **CI 要跟本地一起升**：本地升了 JDK 21 但 CI 还留 17，直接导致 workflow 全红。
8. **签名材料分开存放**：keystore 和密码放仓库外，构建脚本支持「环境变量优先、本地文件兜底、都没有就不签」，既方便 CI 又不影响本地/他人构建。
9. **没有设备也能测 UI**：Robolectric 在 JVM 上跑 Compose 测试，CI 和本地都能跑；记得开 `isIncludeAndroidResources`。
10. **测试要跟进架构**：ViewModel 测逻辑用假 Repository，UI 测试只验证显示和交互，各司其职。

## 当前状态

所有待办已完成。主流程：写代码 → `sh gradlew testDebugUnitTest` → `sh scripts/build-local.sh` / push 触发 CI → 下载 APK。下一步可选方向：自定义正式包图标/主题、加入更多页面与导航、持续扩充测试覆盖率。
