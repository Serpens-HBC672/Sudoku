# Sudoku · Android 原生数独求解工具

**协作者和 AI 编码助手请先读 [总需求和下一步的计划](总需求和下一步的计划.md)。** 现在可以并行开展两项工作，一项是完善原版交互，另一项是将更多数独技巧迁入 Rust。无需等待界面或全部测试工具完成。

应用使用 Kotlin 和 Jetpack Compose，计算由 Rust 通过 JNI 提供。支持 Android 7.0 及以上的 arm64-v8a、x86_64 设备，运行时可离线使用。

当前 `main` 已支持到隐式四数组，共 10 种技巧。启动时显示空棋盘，点「生成新题」或「继续上局」进入题目。点「开始挑战」才会计时。测试最新改动请下载 [主分支构建](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/android-native.yml?query=branch%3Amain) 中的 `Sudoku-Android-Preview`。

## 真机测试

[下载 v4.0.0-alpha.1 独立测试 APK](https://github.com/Serpens-HBC672/Sudoku/releases/download/v4.0.0-alpha.1/Sudoku-v4.0.0-alpha.1-android-test.apk) · [查看全部安装包、校验值和版本说明](https://github.com/Serpens-HBC672/Sudoku/releases/tag/v4.0.0-alpha.1)

建议先装 `-test.apk`，与旧版并排对照。原签名的 `-android.apk` 会更新同包名旧版，**网页存档尚未迁移，覆盖前请导出重要题面**。此预发布版已有五种基础技巧，自动推理停止不代表题目无解。

反馈时请附 Android 版本、设备型号、安装包名称、81 位题面和复现步骤。若涉及候选数，请写明修改过哪些格子。

## 开发入口

- 常规改动在最新 `main` 上开发，高风险变更可走主题分支和合并请求。阅读 [构建、测试与签名发布指南](NATIVE.md)。
- 在 [原生 CI](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/android-native.yml) 查看自动化测试和预览包。
- [旧版归档](https://github.com/Serpens-HBC672/Sudoku/tree/legacy/web-final) 用于对照。主工程中不引入旧前端、旧打包链或私下分享的测试工具。
