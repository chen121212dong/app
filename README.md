# app

手机端安卓开发练习项目（Kotlin + XML）。

## 日常循环

```bash
git add -A && git commit -m "feat: xxx" && git push
```

推上去后 GitHub Actions 自动编译，产物在 Actions 页面的 Artifacts 里，名字带 commit SHA。

## 本地出包（离线保底）

SDK/JDK/qemu 已装在原生 `/root/android-sdk`，断网也能出包：

```bash
cd "/sdcard/dsh/workspace/游戏/app"
sh scripts/build-local.sh        # → app/build/outputs/apk/debug/app-debug.apk
```

环境被清空后一次性装机：`sh scripts/setup-local-build.sh`。
细节与坑见 [PROJECT.md](PROJECT.md) 第八节。

## 本地只读检查

```bash
sh gradlew tasks        # FUSE noexec，要加 sh
```
