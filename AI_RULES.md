# AI_RULES — TriLink 项目硬规则（唯一事实源）

> **优先级：本文件 > 任何口头/当轮指令 > 模型先验知识。** 冲突时停止并询问。
> 适用对象：所有参与本仓库的 AI 助手与人类开发者。
> 最近核验日期：**2026-12-04**（核验来源见 `docs/references.md`）。
> 每次开发会话开始前必读：本文件 + `spec.md` 当前 Phase + `docs/error-contract.md`。

---

## R0 十条铁律（速查）

1. **版本只认 R1 表**。禁止凭记忆写版本号；表里没有的版本走"待锁定"流程。
2. **API 必须可溯源**：写任何平台 API 前，确认它存在于对应 API level 的官方文档；查不到就不写，把疑问记入 devlog。
3. **Rust 不碰 Android framework，Kotlin 不做协议解析/信道计算**（边界见 R2）。
4. **UI 只消费 `UiState`**，任何裸异常/错误字符串禁止直达 UI（契约见 `docs/error-contract.md`）。
5. **R3 禁用 API 清单**强制生效；豁免必须登记在 R3.2，且在指定封装类之外禁止调用。
6. **每次开发会话必产出：devlog 一篇 + 至少一个 commit**，二者缺一不算完成。
7. **FFI 调用禁止在主线程**；一律 `withContext(Dispatchers.IO)` 或 UniFFI async。
8. **不申请 `INTERNET` 权限、不接任何分析/广告 SDK**，数据只存本机（导出走 SAF）。
9. **新 UI 一律 Compose + Material 3**；禁止 Material 2、禁止新增 XML 布局。
10. **改动后必须过 R7 质量门禁**，不过不 commit；门禁失败原因写入 devlog。

---

## R1 环境版本锁定表（Single Source of Truth）

版本号的唯一事实源是本表：`gradle/libs.versions.toml` 与 `rust-toolchain.toml` 必须与本表一致；其他文档可以引用版本号用于叙述，但不得作为锁定依据，且必须与本表同步。

### R1.1 已核验锁定（核验日期 2026-12-04）

| 项 | 锁定值 | 依据 |
| --- | --- | --- |
| Android Gradle Plugin | **9.5.3**（内置 Kotlin；9.0.1 最高仅支持 API 36.1，无法满足 compileSdk 37.1；9.5 最高支持 API 37） | AGP 9.5.0 release notes 兼容表（2026-10）；AGP 9.0.1 兼容表（2026-01） |
| Gradle wrapper | **9.6.0**（AGP 9.5 最低/默认） | AGP 9.5.0 release notes 兼容表 |
| Kotlin | **2.4.20**（根工程声明 Compose 插件版本，AGP 内置 Kotlin 自动对齐 KGP；AGP 9.0–9.5 默认 2.2.10） | JetBrains 发布记录；AGP built-in Kotlin 迁移文档 |
| JDK | **21**（AGP 9 最低要求 17） | AGP 9.5.0 兼容性表 |
| compileSdk | **37，minor 1**（DSL：`compileSdk { version = release(37) { minorApiLevel = 1 } }`，需 AGP ≥ 8.13） | Compose BOM 2026.11.01 要求 compileSdk 37.1；minor DSL 见 Android 16 QPR2 setup-sdk 文档 |
| targetSdk | **36**（v1.0 决策：满足 Play 2026 政策；规避 Android 17 强制大屏自适应/CT 默认开启等行为变更，P7 评估升 37） | Android 17 行为变更文档 |
| minSdk | **29**（Android 10；`NetworkCapabilities.transportInfo` 等关键 API 的下限） | 项目决策 |
| Compose BOM | **2026.11.01**（Compose 1.13.x；要求 Kotlin ≥ 2.2） | Compose November '26 官方博客 |
| compose material3 | **1.5.0**（经 BOM；Expressive 组件已 stable） | BOM 映射表 |
| material3-adaptive | **1.3.0**（经 BOM） | BOM 映射表 |
| Navigation 3 | **1.2.2**（`navigation3-runtime` / `navigation3-ui`） | AndroidX release 页（2026-12-02 stable） |
| NDK | **28.2.13676358（r28c）**（AGP 9.0 默认；r28+ 默认 16KB 对齐） | AGP 9.0.1 兼容性表；16KB 官方指南 |
| Rust | **1.100.1**，edition **2024**（`rust-toolchain.toml` 锁定） | Rust 官方博客（2026-11-27） |
| UniFFI | **0.32.x**（`uniffi` runtime 与 `uniffi-bindgen` 必须同 minor） | lib.rs uniffi_build 0.32.2（2026-09） |
| ABI | **arm64-v8a + x86_64**（x86_64 供模拟器；不做 32 位） | 项目决策 |
| SDK Build-Tools | **36.0.0**（AGP 9.5 默认） | AGP 9.5.0 兼容性表 |
| cargo-ndk | **4.1.2** | crates.io index |
| kotlinx-coroutines | **1.11.0**（≥1.6，满足 UniFFI 要求） | Maven Central metadata |
| kotlinx-serialization-json | **1.13.0** | Maven Central metadata |
| JNA（UniFFI Kotlin 运行时依赖） | **5.19.1**（`@aar`） | Maven Central metadata |
| rusqlite / thiserror / serde | **0.43.0（bundled）/ 2.0.21 / 1.0.229** | crates.io index |
| androidx.lifecycle / activity-compose / core-ktx | **2.11.1 / 1.13.0 / 1.19.1** | Google Maven metadata（stable） |
| androidx.test ext-junit / espresso-core / runner | **1.3.0 / 3.7.0 / 1.7.0** | Google Maven metadata（stable） |
| ktlint（CI 门禁） | **1.8.0** | Maven Central metadata |

### R1.2 待锁定（对应 Phase 首日核验后回填本表，回填前禁止引入）

| 项 | 约束 | 锁定时点 |
| --- | --- | --- |
| Nordic Kotlin BLE（`no.nordicsemi.kotlin.ble:client-android` 等） | Maven Central 可见版本均为 prerelease（最新 2.0.0-beta02，2025-11-29）；P2 首日决策：锁定具体版本并登记风险，或回落 Android BLE API，禁止按“最新 stable”假设引入 | P2 |

### R1.3 版本变更流程（防漂移）

1. 提案：在 devlog 写明变更项、理由、官方来源链接。
2. 同步修改：本表 + `libs.versions.toml` / `rust-toolchain.toml`（同一 commit）。
3. 全量过 R7 门禁；失败则回滚本表与两个配置文件。
4. 禁止"顺手升级"；禁止引入 R1 之外的新依赖而不在 devlog 登记。

### R1.4 已知过时认知（训练记忆纠偏，核验于 2026-12-04）

- AGP 9 起 **内置 Kotlin**：不再 apply `org.jetbrains.kotlin.android`。
- Compose Material 2 **已停止维护**，禁止使用。
- **btleplug 自 0.10.0 起支持 Android**（Rust/Java 混合构建）。本项目仍不采用（评估见开发文档 §2.3），但禁止再声称"btleplug 不支持 Android"。
- Android 17（API 37）已于 2026-06 发布；存在 minor SDK（36.1 / 37.1）。
- NFC：Android 16 起 http/https 标签分发改为 `ACTION_VIEW`；Android 17 起需用户在"打开链接"通知中确认。

---

## R2 架构边界（不可越界）

```
┌────────────────────────────────────────────┐
│ app (Kotlin)                               │
│  Compose UI ← ViewModel ← Repository       │
│                 │                          │
│  平台适配器层（唯一允许调系统服务的地方）      │
│  BleAdapter / WifiAdapter / NfcAdapter     │
│  权限控制器 / 通知(Live Updates) / SAF 导出  │
└───────────────┬────────────────────────────┘
                │ UniFFI 生成的 Kotlin 绑定（JNA）
┌───────────────▼────────────────────────────┐
│ core-rust (Rust workspace)                 │
│  trilink-core   领域模型/错误/状态机        │
│  trilink-radio  BLE AD 解析/Wi-Fi 信道/OUI  │
│  trilink-ndef   NDEF 编解码/容量计算        │
│  trilink-store  SQLite 历史/收藏            │
└────────────────────────────────────────────┘
```

| 职责 | 归属 | 说明 |
| --- | --- | --- |
| 射频 I/O（扫描、连接、读写标签、系统开关） | Kotlin 适配器 | Android BLE/Wi-Fi/NFC 均为 framework Binder 服务，NDK 无官方 API |
| 权限申请、生命周期、通知、Intent | Kotlin | 平台职责 |
| 字节级解析（BLE AD / NDEF / IE）、信道数学、OUI 查询、历史存储、错误码定义 | Rust | 可单测、可跨平台复用 |
| UI 状态与文案 | Kotlin | 只消费 `UiState` 与错误契约 |

**硬性禁止：**
- `core-rust` 内禁止出现 `android.*`、JNI 手写胶水、`jni` crate 直接依赖（UniFFI 脚手架除外）。
- `app` 内禁止手写字节解析/信道换算算法；发现即重构下沉到 Rust。
- UniFFI 生成代码（Kotlin 绑定、scaffolding）**禁止手改**；只能改 Rust 接口定义后重新生成。
- 依赖方向单向：UI → ViewModel → Repository → (适配器 | Rust 绑定)。禁止反向引用、禁止 UI 直连适配器。
- 平台原始类型（`ScanResult`、`Tag`、`WifiInfo`）不得穿透到 ViewModel 以上；在适配器边界转换为 Rust 领域模型或 Kotlin DTO。

---

## R3 禁用 API 与豁免机制

### R3.1 禁用清单（新代码一律不得出现）

| 禁用项 | 原因 | 替代 |
| --- | --- | --- |
| `WifiManager.getConnectionInfo()` | API 31 废弃 | `ConnectivityManager.NetworkCallback` + `NetworkCapabilities.transportInfo`（API 29+） |
| `WifiManager.setWifiEnabled()` | API 29 起对三方应用无效 | `Settings.Panel.ACTION_INTERNET_CONNECTIVITY` |
| `BluetoothAdapter.enable()/disable()` | API 33 废弃 | `BluetoothAdapter.ACTION_REQUEST_ENABLE` |
| `NfcAdapter.enableForegroundDispatch()` | 旧分发模型 | `enableReaderMode()`（全项目统一 Reader Mode） |
| `startActivityForResult` / `onRequestPermissionsResult` | 废弃 | Activity Result API（`registerForActivityResult`） |
| `AsyncTask` / `IntentService` / `LocalBroadcastManager` | 废弃 | 协程 / `WorkManager` / `Flow` |
| `android.support.*` | 已淘汰 | AndroidX |
| `androidx.compose.material:material`（M2） | 已停止维护 | material3 |
| Accompanist Permissions | 已废弃 | Activity Result API |
| Gson / Moshi（新代码） | 统一序列化栈 | kotlinx.serialization |
| LiveData（新代码） | 统一流栈 | StateFlow / SharedFlow |
| `Notification.Builder.setProgress()` 旧进度样式（API 36+ 设备） | 过时体验 | `Notification.ProgressStyle`（Live Updates），低版本回落普通 ongoing 通知 |
| 新增 XML 布局 / View 体系 UI | 项目 UI 栈 | Compose |
| `kotlinx.android.synthetic` | 已移除 | Compose |
| 反射访问 `@hide` / 非 SDK 接口 | 平台封禁 + 不可维护 | 公开 API；没有公开 API 的功能记入 devlog 而不是绕过 |
| 手写 `BluetoothGatt` 连接队列管理 | 易错、重复造轮子 | Nordic Kotlin BLE Library（P2 引入） |
| `screenOrientation` 锁定 / `resizeableActivity=false` | Android 17 大屏强制自适应 | 自适应布局（WindowSizeClass + material3-adaptive） |
| `includeFontPadding=true` | 过时排版 | 默认 false，行高用 `lineHeight` 显式控制 |

### R3.2 豁免登记表（唯一允许使用废弃 API 的位置）

| 编号 | API | 理由 | 约束 |
| --- | --- | --- | --- |
| E1 | `WifiManager.startScan()`（API 28 标记废弃） | 官方无公开替代；WiFiAnalyzer 等同类应用同样使用 | 只允许在 `WifiScanScheduler` 一个类中调用；必须实现节流（前台 4 次/2 分钟）与指数退避；其余任何文件出现即违规 |

新增豁免流程：devlog 提案（理由 + 官方来源）→ 更新本表 → 封装类落地 → 子代理复核通过。

---

## R4 UI 与体验规范（Material 3 Expressive）

1. **主题**：根部 `MaterialExpressiveTheme`，`motionScheme = MotionScheme.expressive()`。禁止散落硬编码颜色/圆角/时长，一律走 theme token。
2. **莫奈取色**：API 31+ 用 `dynamicLightColorScheme/dynamicDarkColorScheme`；提供品牌 seed 色回落（API 29–30）；设置页提供"跟随系统/浅/深 + 动态取色开关"。
3. **字体排版 / CJK**：
   - 使用系统字体栈（中文即 Noto Sans CJK），**不打包 CJK 字体文件**；
   - 中文正文 `lineHeight ≥ 1.4 × fontSize`，`includeFontPadding = false`；
   - CJK 文本禁用英文连字符断词（`Hyphenation.None`），使用 Compose `LineBreak` API 的 CJK 友好策略；
   - 数值（RSSI、频率、容量）用等宽数字 `fontFeatureSettings = "tnum"`，单位与数值分离排版；
   - 文案一律走 `strings.xml`（zh-CN 默认，zh-TW / en 随 Phase 补齐），禁止硬编码用户可见字符串。
4. **可打断动画**：交互动画一律 spring（取 `MotionScheme` token），用 `animate*AsState` / `Animatable` / `updateTransition` 保证可重定向；禁止对交互中的元素使用不可打断的固定时长 tween；列表用 `animateItem`；列表→详情用共享元素过渡。
5. **Live Updates（实时活动）**：NFC 写入等用户等待型任务用 `Notification.ProgressStyle` + `setRequestPromotedOngoing(true)`；manifest 声明 `POST_PROMOTED_NOTIFICATIONS`；发布前检查 `canPostPromotedNotifications()`；不满足资格（< API 36 / 用户关闭）时回落普通 ongoing 通知。细则见开发文档 §7.5。
6. **Edge-to-edge**：target 35+ 强制，所有屏幕必须正确处理 `WindowInsets`。
7. **自适应**：≥ 600dp 用 list-detail（material3-adaptive）；不锁方向。
8. **预测式返回**：接入 Nav3 返回预览；`enableOnBackInvokedCallback` 显式声明并真机回归。
9. **无障碍**：所有可交互元素有语义描述；触达目标 ≥ 48dp；TalkBack 走查列入 P7 验收。

---

## R5 错误处理契约（摘要）

完整契约见 `docs/error-contract.md`，硬要求：

- 错误码唯一来源：Rust `CoreError`（UniFFI 导出）+ Kotlin 适配器 `PlatformError`，统一映射为 `TriLinkError(code, domain, recoverable, action)`。
- 每个 `catch` 必须映射到契约中的已知 code；映射不了的记 `CORE_UNKNOWN` 并打本地日志，**禁止把 `e.message` 直接展示给用户**。
- 每个错误 code 必须有：zh-CN / en 文案 + 明确的 UI 状态组件 + 恢复动作（或明确"无恢复动作"）。
- 禁止 toast-only 错误处理；禁止静默吞错。

---

## R6 开发流程

1. **Phase 门禁**：只做 `spec.md` 当前 Phase 的任务；跨 Phase 提前实现需在 devlog 说明理由。Phase 验收标准全过才能进入下一 Phase。
2. **开发日志**：每次开发会话在 `docs/devlog/YYYY-MM-DD-<主题>.md` 按 `TEMPLATE.md` 写日志：本次做了什么、验证结果、**遗留问题**、下一步。
3. **Commit 规范**：Conventional Commits（`feat|fix|docs|refactor|test|chore|build(scope): ...`）；一个逻辑变更一个 commit；devlog 与代码同 commit 或紧随其后；commit message 末尾标注 Phase（如 `[P2]`）。
4. **子代理验证**：代码类任务完成后，派独立子代理复核（边界违规 / 禁用 API / 契约一致性 / 版本漂移），结论记入 devlog。复核不通过不得宣告完成。
5. **不确定即查证**：任何拿不准的 API / 版本 / 行为，先查官方文档并把链接记入 devlog 或 `docs/references.md`；查不到就降级方案或询问，禁止编造。

---

## R7 质量门禁（commit 前全过）

| 层 | 命令/检查 | 标准 |
| --- | --- | --- |
| Rust | `cargo fmt --check` / `cargo clippy -- -D warnings` / `cargo test` | 0 警告 0 失败 |
| Kotlin | `ktlint`（或 spotless）/ Android Lint | 0 error；新代码 0 warning（豁免需注释理由） |
| 构建 | `./gradlew assembleDebug` | 成功 |
| 16KB 对齐 | `llvm-readelf -l` 检查所有 `.so` 的 LOAD 段对齐 = `0x4000` | 全部通过（NDK r28 默认满足，CI 兜底） |
| 单测 | 新增逻辑必须有对应单测（Rust 解析类必须有边界用例；错误映射每 code 至少 1 例） | 通过 |
| 契约 | 新增错误路径必须登记 `docs/error-contract.md` | 已登记 |

---

## R8 反幻觉条款

- 禁止虚构：依赖坐标、API 签名、Gradle DSL、系统行为、版本号。写出来之前要么在官方文档见过，要么在本仓库验证过。
- 训练记忆可能过时（见 R1.4 纠偏清单）；与本文件冲突时，**以本文件为准**。
- 禁止提交"应该能跑"但未过门禁的代码；禁止用注释掉的死代码占位。
- 参考项目只借鉴架构与思路；**GPL 代码（WiFiAnalyzer）禁止复制进本仓库**。
- 本文件的修改本身也要走 devlog + commit，并说明动机。