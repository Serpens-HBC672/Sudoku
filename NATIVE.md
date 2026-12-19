# 数独 · Android 原生迁移

常规改动可直接在最新 `main` 开发并验证。高风险、复杂改动可另开主题分支，合并请求的目标选 `main`。原生迁移起点保留在 `Codex-Kotlin/android-native`。旧版定格在 [legacy/web-final](https://github.com/Serpens-HBC672/Sudoku/tree/legacy/web-final)（`1338524`），旧 APK 仍可从 [v3.23.3-rc.3](https://github.com/Serpens-HBC672/Sudoku/releases/tag/v3.23.3-rc.3) 下载。

## 运行与验证

需要 JDK 21、Android SDK 36、Build Tools 35.0.0、Platform Tools、NDK 27.2.12479018、rustup 和本机 C 链接器。Android Studio 的 Gradle JDK 选 21，确保启动 IDE 的环境能找到 Cargo。通过 SDK Manager 安装对应组件，设置 `ANDROID_HOME` 或在未跟踪的 `local.properties` 配置 `sdk.dir`。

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

调试 APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。支持 Android 7.0 起的 arm64-v8a、x86_64 设备。调试包名为 `io.github.serpenshbc672.sudoku.nativepreview`，可与原版共存。在有设备的环境中执行 `./gradlew :app:installDebug`，或在 Android Studio 中运行 app。

## 获取安装包

- [Android native](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/android-native.yml) 在 main、迁移分支的提交和指向它们的合并请求上运行。打开一次成功的运行，在 Artifacts 下载 `Sudoku-Android-Preview` 并解压，手机安装 `-android-test.apk`。GitHub 要求登录才能下载工作流产物，预览件保留 14 天。
- 测试包可与旧版并排安装。不同运行可能使用不同的临时测试签名，无法覆盖安装时先导出测试盘面，再只卸载测试版。`unsigned-internal` 是短期签名输入，不能直接安装。
- 正式签名包名仍为 `io.github.serpenshbc672.sudoku`。它会更新签名一致的旧版。**旧网页存档尚未迁移**，请先导出重要题面。原生版当前支持十种技巧，回退旧版本可能需要卸载。建议先试用独立测试版。

### 真机并排对照

| 桌面名称 | Android 应用 ID | 更新行为 |
| --- | --- | --- |
| 数独·原生 | `io.github.serpenshbc672.sudoku` | 正式包沿用旧签名和包名，会覆盖最初的 3.x 正式版 |
| 数独·测试 | `io.github.serpenshbc672.sudoku.nativepreview` | 单独的测试包，不同 CI 运行可能无法覆盖安装 |
| 数独·经典 | `io.github.serpenshbc672.sudoku.classic` | 一次性对照包，取自 `1338524` 的 WASM 入口，独立签名，与原生版互不覆盖 |

原始 3.x Release 的两个 APK 均使用正式包名。需要并排对照时请保留独立的 `-classic.apk`。三者不共享存档，比较同一道题时复制 81 位题面到另一应用的自建页。不要为了对照卸载正式版或降级。

## 正式签名与发布

在 [Android Release (Native)](https://github.com/Serpens-HBC672/Sudoku/actions/workflows/native-release.yml) 点击 Run workflow，选择 **main**。输入新版本标签，例如 `v4.0.0-alpha.1`。

| 操作 | 结果 |
| --- | --- |
| 保持 `publish` 关闭 | 构建并签名，生成有效期 30 天的 `Sudoku-Android-Signed`，不创建标签或公开版本 |
| 勾选 `publish` 和 `prerelease` | 创建新标签并公开预发布版。带后缀的版本始终为预发布版 |
| 勾选 `publish`，取消 `prerelease`，使用无后缀新版本 | 发布稳定版本 |

也可以在已经验证的最新 main 提交上直接推送新的 `v4.0.0-alpha.1` 这类版本标签，**推送版本标签会触发公开发布**。禁止给历史提交打发布标签，GitHub 会加载该提交中的历史工作流。归档用不以 v 开头的标签。发布流程不移动已有标签、不覆盖已有 Release。不要并行发布多个不同版本。

- `versionName` 取去掉 v 的标签值。`versionCode` 为 1,000,000 加上 native-release.yml 的运行编号，高于归档版的 4。保留工作流路径和编号策略。更新版本应新建运行，避免重新发布历史运行或复用旧编号。
- 构建阶段无签名密钥。独立签名作业只下载同次运行的产物，不检出仓库。沿用 `ANDROID_KEYSTORE_BASE64`、`ANDROID_KEYSTORE_PASSWORD`、`ANDROID_KEY_ALIAS`、`ANDROID_KEY_PASSWORD`。密钥缺失或证书不匹配即失败，禁止以测试包替代正式包。不要将密钥写入 Gradle、日志或仓库。
- 签名使用 apksigner 和 jarsigner。原版证书的 SHA-256 为 `df8ca672b00d3a77fc45f5920b44a405aeec689ce6c187b7ae29693991c2afc6`。正式包与测试包各有 APK 和 AAB，AAB 用于分发平台。解压后运行 `sha256sum -c SHA256SUMS.txt` 检查内容。公开发布后工作流还会从 Releases 回下载核验。
- 本机构建 `./gradlew :app:assembleRelease :app:bundleRelease` 生成未签名产物。正式密钥留在 GitHub 内。

## 如何分工

| 模块 | 责任与测试 |
| --- | --- |
| `app/` | Compose 页面、棋盘绘制、辅助功能、主题与中文讲解。GameViewModel 管理生命周期、异步操作和存档。Robolectric 覆盖自建到做题的交互。 |
| `engine/` | 纯 Kotlin/JVM 的 SudokuEngine 接口、不可变快照和 JNI 编解码。单测加载本机动态库，直接检查跨语言行为。 |
| `native/core/` | 棋盘、不变量、候选掩码、生成、搜索和逻辑技巧。无需 Android 即可运行 Rust 测试。 |
| `native/jni/` | 单一同步入口 NativeBridge.exchange，解析命令并映射结构化结果和错误码。 |
| `fixtures/` | 原始 57 组基准题面和答案，以及十种基础技巧在初始盘面上的预期结果。只参与测试。 |

### 状态与内存

- `givens` 是原始题面，`grid` 是当前填数。二者均按行编码为 81 位数字，空格为 0。导入也允许点号和空白分隔符。自建阶段的 givens 为空，校验唯一并开始挑战时才锁定已知数。
- 格号 0 至 80。单元编号先行、再列、再宫，每类 9 个。数字 d 对应掩码的第 d−1 位。Rust 从当前填数和 `excluded` 重算候选。替换或擦掉已有数字会清除依赖旧假设的排除记录，撤销可恢复整份快照。
- Kotlin 在后台调度 JNI，仅在主线程提交结果。切换页面取消旧请求，正在执行的同步 Rust 调用会运行到返回或搜索预算耗尽，取消后结果会被丢弃。JNI 不跨调用持有指针、全局盘面或 JVM 引用。Rust 通过所有权释放工作内存。
- 做题和自建各保留最近 200 次变更，包括盘面和已删候选。撤销后有实际改动才清空前进记录。重置本题可以撤销，生成、导入或清空开始新的历史。本机保存当前题面、候选排除、计时与设置。进程重启后重新计算候选，历史、提示预览和自动推理状态不持久化。

### 界面回归检查

- 冷启动显示空棋盘，有存档时可继续。切换预设只影响下一题，选择生成才替换盘面。进入题目后由玩家点「开始挑战」计时，查看答案时暂停，回到进度后恢复原计时状态。进入后台后暂停，回到应用需主动继续。
- 自建时字符串和盘面独立编辑，点「转为盘面」或「转为字符串」才同步。清空输入框保留棋盘，清空盘面保留输入框。修改盘面后重新校验才能挑战。导入前的文字草稿仅在当前会话中保留。
- 技巧排序从设置弹窗进入。手柄支持拖动或点按指定名次。复杂选项配套可展开的说明。新增技巧时检查中文名、较长名称换行、排序持久化和手动提示列表滚动。
- `ContrastTest` 检查两种主题中正文、数字和候选数对常用底色的对比度至少为 4.5∶1，网格线至少为 3∶1。它只覆盖指定颜色组合。真机仍要检查 TalkBack、焦点顺序、放大字体、触摸目标及横竖屏，不能据此声明完整符合 WCAG 2.2 AA。

### 交互与本地化

- 对照归档的 WASM 集成版。做题页仍将选档、生成与开始计时分开。自动推理一次只请求一步，暂停保留预览，接手后可自行操作。校验和测难度始终使用原题和默认顺序。
- `GameViewModel` 通过 `viewModelScope` 与 `Dispatchers.Default` 调 JNI，主线程提交状态。忙碌期间立即阻止重复请求，持续 220 毫秒才显示计算反馈。切页取消任务。不要从计时器重建盘面或用短请求切换整排按钮颜色。
- 手写标记只决定显示，求解器读取 Rust 候选掩码。手写标记可在自动候选关闭时保留。撤销和前进还原二者。橡皮会排除实际候选，不能删除最后一个。查看答案不改变存档。
- 点「浅色」或「深色」自动保存并同步系统启动模式。只想临时试用时关闭「下次启动也用此外观」，当前界面保持选择，下次冷启动跟随系统。选择「跟随系统」则立即恢复系统外观。额外按键可选择记住。清除偏好保留棋盘和历史。Android 12 起使用系统启动画面，启动背景使用昼夜资源。真机需检查从进程退出到首帧的明暗一致性。额外快捷键使用字母，固定方向、数字、删除键保留。文本框编辑时不截获按键。
- 翻译在 `app/src/main/res/values-语言代码/` 中提供同名资源，参照默认目录的 `strings.xml`、`guidance.xml`、`app.xml` 中的字符串。保留参数编号和类型。稳定键、JNI 枚举、存档字段和 81 位盘面不翻译。检查长文案、字号、RTL 与读屏。坐标采用数独的 R1C1 记法。
- `Finding` 传输格号、数字、单元、填数或删除动作及可选对称信息。`Reasoning.kt` 负责讲解，`Highlights.kt` 生成绘制图层，`MessagePanel.kt` 选择当前反馈。它们不从自然语言中反推事实。注册新技巧时同时补权重、中文名、模板和标记测试。

### 与归档版逐项核对

行为基线是 [WASM 集成版](https://github.com/Serpens-HBC672/Sudoku/blob/legacy/web-final/wasm-migration/oracle/sudoku.html)。改动交互时，用一份固定题面依次走完下面三条路径。核对棋盘上的值、按钮能否操作和消息，三者必须一致。

| 页面 | 操作和预期 |
| --- | --- |
| 做题 | 冷启动看到 81 个空格。生成后选中已知数或已填数，开启候选时同数候选画实心圆。提示先解释依据，单击后续操作才提交。排除预览用带斜线的方块表示待删候选。自动推理暂停后接手，撤销应回到上一步。 |
| 自建 | 用混合 0、点号和换行的题面导入。轻点空白应退出编辑，空盘不能转为字符串。多解时查看两个解的差异，唯一解进入挑战后原题的已知数应锁定。切回来仍可编辑草稿。 |
| 设置 | 检查外观及记忆、五项键位及记忆、自动推理间隔、耗时、列出技巧和高级优先。最后两项互斥。只有复杂选项附展开说明。链详情开关等到可以展示推理链时再接入。 |

在真机上交叉检查系统浅色和深色、应用跟随系统和手动指定。手动选定外观后结束进程再启动，检查系统启动画面、首帧和状态栏。关闭记忆时下次冷启动应跟随系统。检查快速填数、连续撤销、滚动和切页，留意按钮是否短暂变灰或显示上一页的盘面。

### 如何添加技巧

1. 在 `native/core/src/techniques/` 里新增只读查找函数，签名为 `fn(&Board) -> Option<Deduction>`。参照 `singles.rs` 返回填数，或参照 `locked.rs` 返回完整的模式格与删候选列表。按原版遍历次序返回首个有效结果。
2. 在 `mod.rs` 声明模块并将稳定的技巧键和函数加入 `REGISTRY`。提示、可用技巧列表、自动推理共用此注册表。使用默认顺序的用户跟随新版注册表，用户调整过的排序会保留，新键自动补在末尾。保持查找函数无副作用，禁止直接修改棋盘。
3. 调度器使用原始题面的唯一解检查错误填数、误删正确候选和空格零候选，并返回预览及应用后的快照。唯一解只做校验。没有匹配时自动推理会停止。
4. 在 `Labels.kt` 关联技巧名资源，在 `Reasoning.kt` 选择讲解模板。把可见文字放到默认语言资源，再检查 `Highlights.kt` 与读屏说明。沿用已有填数或排除模型时可复用 JNI 协议。需要新字段时同步更新 Rust 输出、Kotlin 模型及往返测试。
5. 贡献命中、未命中、顺序冲突和连续应用用例。基准数据 `first-findings.json` 按 `benchmark.txt` 区块顺序排列，每组仅列出命中的结果，缺失表示未命中。数据源是 `1338524` 的 `findTechniqueFromMasks`，保留技巧键、单元、模式格、数字和有序动作。为新技巧增加独立的对照数据，避免重写旧预期。

## 第一阶段范围

已接入唯一余数法、排除法、锁定候选（宫指向行列及反向）、GSP、显式与隐式数对、三数组、四数组。可做题、导入导出、自建校验并挑战、查看答案、编辑候选、撤销与前进、调整提示顺序和切换主题。点「提示」预览，再点「揭晓数字」或「应用排除」提交。

随机生成使用最少候选优先回溯，简单、中等、困难分别尝试挖去 40、51、57 格，优先保证唯一解，实际空格可能更少。独立的精确覆盖 DLX 负责校验和解答，找到第二解即停止。搜索超限会单独报错。

后续工作包括鱼形、复杂链与其图形讲解、完整 SE 评级及真机性能评测。当前难度档只代表生成目标，不能据此推断 SE 分数。基准盘面中的历史耗时只供查阅。

自定义出题使用 17 至 45 个已知数。22 格以上先试最多 15 次挖空。低线索或达不到目标时，使用 `legacy/web-final` 集成版的 Gordon Royle 17 线索样本（`native/core/src/seeds17.txt`），随机做保解变换，再补到指定数量。该数据参与运行。基准和差分样本仍只参与测试。

新增技巧的 [首步样本](fixtures/subset-findings.json) 来自同一归档下的只读算法 Oracle。GSP 顺序为中心、主对角线、副对角线，每种先尝试配对填数，再检查不动点与镜像候选。显隐子集以 9 位掩码统一处理，隐式模式按数字和首次出现位置排序。评估沿原程序权重，用十分之一分的整数累计。技巧不足时只报告进度，不能把未完成的轨迹标成最终评分。
