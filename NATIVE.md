# 数独 · Android 原生迁移

第一阶段的协作基线是 `Codex-Kotlin/android-native`，源自 `main` 的 `1338524`。开发时从这条分支签出自己的主题分支，合并请求的目标也选这条迁移分支。原版仍可从基线提交查阅。

## 运行与验证

需要 JDK 21、Android SDK 35、Build Tools 35.0.0、Platform Tools、NDK 27.2.12479018、rustup 和本机 C 链接器。Android Studio 的 Gradle JDK 选 21，确保启动 IDE 的环境能找到 Cargo。通过 SDK Manager 安装对应组件，设置 `ANDROID_HOME` 或在未跟踪的 `local.properties` 配置 `sdk.dir`。

在项目根目录执行下列命令。rustup 会按 `rust-toolchain.toml` 安装 Rust 1.88.0 和两个 Android 目标，Gradle Wrapper 会校验 Gradle 分发包并调用 Cargo。首次构建需要联网，应用离线运行。

```sh
rustup show active-toolchain
./gradlew :app:assembleDebug
./gradlew :engine:test :app:testDebugUnitTest :app:lintDebug
cd native
cargo fmt --all --check
cargo clippy --workspace --all-targets --locked -- -D warnings
cargo test --workspace --locked
```

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。支持 Android 8.0 起的 arm64-v8a、x86_64 设备。调试包名为 `io.github.serpenshbc672.sudoku.nativepreview`，可与原版共存。在有设备的环境中执行 `./gradlew :app:installDebug`，或在 Android Studio 中运行 app。这里没有正式发布或签名流程。

## 如何分工

| 模块 | 责任与测试 |
| --- | --- |
| `app/` | Compose 页面、棋盘绘制、辅助功能、主题与中文讲解。GameViewModel 管理生命周期、异步操作和存档。Robolectric 覆盖自建到做题的交互。 |
| `engine/` | 纯 Kotlin/JVM 的 SudokuEngine 接口、不可变快照和 JNI 编解码。单测加载本机动态库，直接检查跨语言行为。 |
| `native/core/` | 棋盘、不变量、候选掩码、生成、搜索和逻辑技巧。无需 Android 即可运行 Rust 测试。 |
| `native/jni/` | 单一同步入口 NativeBridge.exchange，解析命令并映射结构化结果和错误码。 |
| `fixtures/` | 原始 57 组基准题面和答案，以及五种基础技巧在初始盘面上的预期结果。只参与测试。 |

### 状态与内存

- `givens` 是原始题面，`grid` 是当前填数。二者均按行编码为 81 位数字，空格为 0。导入也允许点号和空白分隔符。自建阶段的 givens 为空，校验唯一并开始挑战时才锁定已知数。
- 格号 0 至 80。单元编号先行、再列、再宫，每类 9 个。数字 d 对应掩码的第 d−1 位。Rust 从当前填数和 `excluded` 重算候选。替换或擦掉已有数字会清除依赖旧假设的排除记录，撤销可恢复整份快照。
- Kotlin 在后台调度 JNI，仅在主线程提交结果。切换页面取消旧请求，正在执行的同步 Rust 调用会运行到返回或搜索预算耗尽，取消后结果会被丢弃。JNI 不跨调用持有指针、全局盘面或 JVM 引用。Rust 通过所有权释放工作内存。
- 做题和自建分别保留最近 100 次变更。本机保存当前题面、候选排除、计时与设置。进程重启后重新计算候选，历史、提示预览和自动推理状态不持久化。

### 如何添加技巧

1. 在 `native/core/src/techniques/` 里新增只读查找函数，签名为 `fn(&Board) -> Option<Deduction>`。参照 `singles.rs` 返回填数，或参照 `locked.rs` 返回完整的模式格与删候选列表。按原版遍历次序返回首个有效结果。
2. 在 `mod.rs` 声明模块并将稳定的技巧键和函数加入 `REGISTRY`。提示、可用技巧列表、自动推理共用此注册表。用户调整的排序会保留，新键自动补在末尾。保持查找函数无副作用，禁止直接修改棋盘。
3. 调度器使用原始题面的唯一解检查错误填数、误删正确候选和空格零候选，并返回预览及应用后的快照。唯一解只做校验。没有匹配时自动推理会停止。
4. 在 `Labels.kt` 添加中文名称和讲解。沿用已有填数或排除模型时可复用 JNI 协议。需要新字段时同步更新 Rust 输出、Kotlin 模型及往返测试。
5. 贡献命中、未命中、顺序冲突和连续应用用例。基准数据 `first-findings.json` 按 `benchmark.txt` 区块顺序排列，每组仅列出命中的结果，缺失表示未命中。数据源是 `1338524` 的 `findTechniqueFromMasks`，保留技巧键、单元、模式格、数字和有序动作。为新技巧增加独立的对照数据，避免重写旧预期。

## 第一阶段范围

已接入唯一余数法、排除法、锁定候选（宫指向行列及反向）、显式数对、隐式数对。可做题、导入导出、自建校验并挑战、查看答案、编辑候选、撤销重做、调整提示顺序和切换主题。点「提示」预览，再点「揭晓数字」或「应用排除」提交。

随机生成使用最少候选优先回溯，简单、中等、困难分别尝试挖去 40、51、57 格，优先保证唯一解，实际空格可能更少。独立的精确覆盖 DLX 负责校验和解答，找到第二解即停止。搜索超限会单独报错。

后续工作包括 GSP、较大子集、鱼形、复杂链与其图形讲解、完整 SE 评级、快捷键及真机性能评测。当前难度档只代表生成目标，不能据此推断 SE 分数。基准盘面中的历史耗时只供查阅。
