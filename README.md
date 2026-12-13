# app

手机端安卓开发练习项目（Kotlin + XML）。

## 日常循环

```bash
git add -A && git commit -m "feat: xxx" && git push
```

推上去后 GitHub Actions 自动编译，产物在 Actions 页面的 Artifacts 里，名字带 commit SHA。

## 本地只读检查

```bash
# 在 /root/workspace/app 下
gradle tasks        # 看任务
```

完整构建交给 CI，手机上不用跑 assembleDebug。
