# Sudoku · Android 原生数独求解工具

**协作者和 AI 编码助手请先读 [总需求和下一步的计划](总需求和下一步的计划.md)。** 现在可以并行开展两项工作，一项是完善原版交互，另一项是将更多数独技巧迁入 Rust。无需等待界面或全部测试工具完成。

应用使用 Kotlin 和 Jetpack Compose，计算由 Rust 通过 JNI 提供。支持 Android 7.0 及以上的 arm64-v8a、x86_64 设备，运行时可离线使用。

当前 `main` 已迁移 14 种技巧，按归档版顺序推进到摩天楼和双线风筝。启动时显示空盘。点预设难度并确认「应用」就会生成新题，也可用「自定义」指定 17 到 45 个已知数。点「开始挑战」才计时。「继续上局」暂时停用。

## 真机测试

- 验证最新代码，请下载 [主分支构建](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/android-native.yml?query=branch%3Amain) 的 `Sudoku-Android-Preview`，登录 GitHub 后解压安装 `-android-test.apk`。它可与正式包并排使用，测试签名可能随构建变化。
- [v4.0.0-alpha.2 的安装包、校验值与说明](https://github.com/Serpens-HBC672/Sudoku/releases/tag/v4.0.0-alpha.2) 对应此前的预发布版本，不包含本轮迁移。原签名的 `-android.apk` 会更新同包名的 3.x 或 4.x 正式签名版。**网页存档尚未迁移，覆盖前请导出重要题面。** 已安装独立「数独·经典」的设备可以继续并排对照，详见[安装说明](NATIVE.md#真机并排对照)。

反馈时请附 Android 版本、设备型号、安装包名称、81 位题面和复现步骤。若涉及候选数，请写明修改过哪些格子。

## 开发入口

- 常规改动在最新 `main` 上开发，高风险变更可走主题分支和合并请求。阅读 [构建、测试与签名发布指南](NATIVE.md)。
- 在 [原生 CI](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/android-native.yml) 查看自动化测试和预览包。
- [旧版归档](https://github.com/Serpens-HBC672/Sudoku/tree/legacy/web-final) 用于对照。主工程中不引入旧前端、旧打包链或私下分享的测试工具。
