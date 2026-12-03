# spec.md — TriLink 分阶段实施规划

> 执行规则见 `AI_RULES.md`（R6）。每个 Phase 完成的定义：**任务清单全勾 + 验收标准全过 + devlog 一篇 + commit（含 Phase 标注）+ 子代理复核结论**。
> 依赖关系：P0 → P1 → {P2, P3, P4}（可并行）→ P5（依赖 P4）→ P6 → P7。

---

## Phase 0 — 仓库骨架与工具链（预计 1 个开发会话）

**目标**：空壳 App 能在真机跑起来，Rust↔Kotlin 链路打通，CI 与门禁就位。

任务：
- [x] Gradle 多模块骨架：`app` + version catalog（`gradle/libs.versions.toml`，与 AI_RULES R1 同步）；AGP 9 内置 Kotlin（不 apply kotlin-android）。
- [x] `compileSdk { version = release(37) { minorApiLevel = 1 } }`；targetSdk 36；minSdk 29。
- [x] Rust workspace：`core-rust/{trilink-core,trilink-radio,trilink-ndef,trilink-store}`；`rust-toolchain.toml` 锁 1.100.1 / edition 2024。
- [x] UniFFI 0.32 hello world：Rust 导出 `coreVersion(): string` 与一个故意抛错的 `demoError()`；Gradle Exec 任务调 `uniffi-bindgen` 生成 Kotlin 绑定（模式参考 UniFFI 官方 Gradle 集成文档）。
- [x] `cargo-ndk` 构建 `arm64-v8a` + `x86_64`，产物进 `jniLibs`；R8 keep 规则（JNA + 生成绑定）。
- [x] 16KB 对齐检查脚本（`llvm-readelf`）接入构建。
- [x] CI（GitHub Actions）：R7 门禁全量。
- [x] 回填 AI_RULES R1.2 全部"待锁定"版本。
- [x] `Application` 中 `System.loadLibrary` 封装 + 加载失败 → `CORE_LIBRARY_LOAD_FAILED` 错误态（契约先行）。

验收：`assembleDebug` 产出 APK ✅；`demoError()` 走契约映射显示错误卡片 ✅（代码与单测）；真机显示 Rust 返回的版本号 ⏳（待真机）；CI 绿 ⏳（workflow 已落地，待远端首次运行）。
测试：Rust 单测跑通；FFI 往返 instrumentation 冒烟。
风险：AGP 9 + UniFFI 生成任务接线（参考 uniffi-starter）；Gradle 兼容版本以官方表为准。

## Phase 1 — 设计系统与 App 壳（预计 1–2 个会话）

**目标**：M3 Expressive 主题、导航、错误状态组件库全部就位，后续 Phase 只填业务。

任务：
- [ ] `MaterialExpressiveTheme` + `MotionScheme.expressive()`；莫奈动态取色（31+）+ 品牌 seed 回落；主题设置（系统/浅/深 + 动态开关，DataStore 持久化）。
- [ ] 排版系统：CJK 行高/断行规则、`tnum` 数字样式（AI_RULES R4.3）。
- [ ] Nav3（1.2.2）骨架：底部导航 3 tab（蓝牙 / Wi-Fi / NFC）+ 设置；`NavDisplay` + 预测式返回。
- [ ] 状态组件库：`Loading / Empty / Content / PermissionRequired / FeatureUnavailable / RecoverableError / FatalError` + 内联 banner，全部按 `docs/error-contract.md` 实现。
- [ ] `TriLinkError` Kotlin 侧映射层 + 每 code 单测骨架。
- [ ] edge-to-edge + insets；≥600dp list-detail 骨架（material3-adaptive）。

验收：三 tab 空壳可导航；切换深/浅色与动态取色即时生效（可打断动画）；错误组件可预览（Compose Preview 全状态）；TalkBack 可遍历壳。
测试：主题快照测试；错误映射单测。

## Phase 2 — 蓝牙模块（预计 2–3 个会话）

**目标**：查看已配对/已连接/周边 BLE 设备信息。

任务：
- [ ] 权限流：31+ `BLUETOOTH_SCAN`（`neverForLocation`）/ `BLUETOOTH_CONNECT`；29–30 `ACCESS_FINE_LOCATION` + 定位开关检测；拒绝/永久拒绝 → 契约状态。
- [ ] `BleAdapter`：`bondedDevices`、`BluetoothManager.getConnectedDevices(GATT/HEADSET/A2DP)`、`BluetoothLeScanner` 扫描（channelFlow + conflate）。
- [ ] Rust `trilink-radio`：AD structure 解析（Flags / LocalName / 16&128bit UUID / ManufacturerData / ServiceData / TX Power），Rust 单测覆盖畸形广播。
- [ ] 设备列表 UI：RSSI 排序/过滤、信号 sparkline（EWMA 在 Rust）、厂商 OUI 查询；详情页（地址类型、bond 状态、alias、AD 逐条解码、原始 hex）。
- [ ] 扫描会话 Live Updates（可离开页面继续看进度）；蓝牙关闭 → `BLE_DISABLED` + 一键请求开启。
- [ ] （P2 尾或 P2.5）Nordic Kotlin BLE Library 接入：GATT 服务/特征浏览、DIS 读取、`readRemoteRssi`。
- [ ] 锁定 Nordic 库版本并回填 R1。

验收：真机三类数据源可见；飞行模式/关蓝牙/拒权限三态全部走契约；扫描 60s 无 ANR、无主线程 FFI。
测试：AD 解析 Rust 单测 ≥ 20 用例（含截断/超长/非法 length）；权限矩阵 instrumentation。
风险：`neverForLocation` 会过滤部分可定位广播（Nordic DevZone 已知案例）——UI 需提示"结果可能不含部分信标"；已配对/已连接的经典蓝牙设备无公开实时 RSSI API（发现广播期间可读 `EXTRA_RSSI`），如实标注"不可用"。

## Phase 3 — Wi-Fi 模块（预计 2–3 个会话）

**目标**：当前连接详情 + 周边 AP 分析。

任务：
- [ ] 当前连接：`NetworkCallback` + `transportInfo` 取 `WifiInfo`（SSID/BSSID/RSSI/linkSpeed/frequency/wifiStandard）；33+ `NEARBY_WIFI_DEVICES`（neverForLocation），29–32 FINE_LOCATION；SSID/BSSID 明文还需 FINE_LOCATION + 系统定位开关开启（Android 12+ 位置服务），否则按脱敏值处理。
- [ ] 扫描：`WifiScanScheduler`（E1 豁免封装：前台 4 次/2 分钟节流 + 退避 + 手动刷新按钮冷却态）；`getScanResults` 需 FINE_LOCATION + 定位开关（全版本），缺失 → `PERM_LOCATION_DENIED` / `SYS_LOCATION_OFF`。
- [ ] Rust：信道↔频率换算（2.4/5/6GHz）、信道宽度重叠图、信道评分、RSSI EWMA/稳定度、OUI 厂商库（内嵌压缩表）。
- [ ] UI：AP 列表（安全类型/标准/宽度徽标）、信道图（Compose Canvas，可打断缩放/平移）、当前连接卡片。
- [ ] 6GHz/WPA3/802.11ax/be 标识（`ScanResult.getWifiStandard`，API 30+；29 显示"未知"）。
- [ ] 节流命中 → `WIFI_SCAN_THROTTLED` 内联 banner（含倒计时），不弹错误页。

验收：信道图与 WiFiAnalyzer 同环境对照一致；节流提示准确；权限/定位开关矩阵全过。
测试：信道数学 Rust 单测（含 6GHz PSC、160/320MHz 边界）；扫描调度器 fake clock 单测。
风险：`ScanResult.informationElements` 可用性按 API 文档核验后再做 IE 解析；各 OEM 扫描行为差异记 devlog。

## Phase 4 — NFC 读取（预计 1–2 个会话）

**目标**：贴卡即读，完整展示标签与 NDEF 信息。

任务：
- [ ] `NfcAdapter.enableReaderMode`（flags 仅 NfcA/B/F/V；**不存在 `FLAG_READER_NDEF`**，NDEF 能力经 `Tag.getTechList()` 判断；`EXTRA_READER_PRESENCE_CHECK_DELAY`）；生命周期绑定（resume 开 / pause 关）。
- [ ] `NfcAdapter` 不可用/关闭 → `SYS_NO_HARDWARE_NFC` / `NFC_DISABLED`（设置页引导）。
- [ ] Rust `trilink-ndef`：NDEF 消息/记录解码（TNF、RTD_TEXT 语言码+编码、RTD_URI 前缀表、MIME、External、智能海报嵌套），容量/剩余计算。
- [ ] UI：标签概览（tech 列表、UID、ATQA/SAK、NDEF type、容量、可写性、只读原因）+ 记录列表（类型徽标 + 解码内容 + 原始 hex 折叠）。
- [ ] MifareClassic/Ultralight：仅展示技术存在与公开属性，**不做密钥认证/扇区读写**（范围锁定）。
- [ ] Android 16/17 URI 分发行为差异写入帮助文案（Reader Mode 不受系统分发影响，但"其他 App 抢标签"场景要解释）。

验收：NTAG213/215/216 与 Mifare Ultralight 实卡读取正确；空标签/非 NDEF 标签/只读标签三态正确；移卡过快 → `NFC_TAG_LOST` 可重试。
测试：NDEF 解码 Rust 单测 ≥ 25 用例（含 RTD_URI 全前缀、UTF-16、分块记录、非法 MB/ME 位）。

## Phase 5 — NFC 写入与擦除（预计 2–3 个会话，依赖 P4）

**目标**：安全的写入/擦除向导 + Live Updates 进度。

任务：
- [ ] 写入向导：类型选择（文本/URI/自定义 MIME）→ 编辑（Rust 实时编码+容量预检）→ 预览确认 → 贴卡写入 → 回读校验。
- [ ] 写入路径：`Ndef.writeNdefMessage`；未格式化标签 `NdefFormatable.format(message)`；容量不足 `NFC_TAG_TOO_SMALL`（差额字节数展示）；只读 `NFC_TAG_READ_ONLY`。
- [ ] 擦除：写空 NDEF 消息（`TNF_EMPTY` 记录；NFC Forum 常见实践，Android 文档未强制此写法）；`NdefFormatable` 走 `format(空消息)`；**二次确认对话框** + 明确告知"NDEF 层擦除≠安全擦除，底层存储可能可恢复"。
- [ ] 写入状态机（契约 §5）：WaitingForTag → Writing → Verifying → Success/Failed；移卡 `NFC_TAG_LOST` 保留 payload 一键重试；写入中禁止导航离开向导（预测式返回拦截 + 确认）。
- [ ] Live Updates：`ProgressStyle` 三段进度（准备/写入/校验）+ `shortCriticalText`（"保持贴卡"）；`canPostPromotedNotifications` 检查与设置引导；回落路径。
- [ ] 写入历史记录（Rust store，含 payload 摘要，不存完整敏感内容默认关闭）。

验收：三容量实卡写入/擦除/回读全过；写一半移卡 → 重试成功；只读/超容/非 NDEF 三态文案正确；Live Updates 在 36+ 真机可见、35 回落正常。
测试：状态机全路径单测；容量计算 Rust 单测；写入 instrumentation（真卡手工清单）。
风险：`format` 会清空标签现有 NDEF 内容（官方语义为格式化后仍可读写，但个别厂商标签行为可能不同）——确认文案必须明示；写入超时阈值真机标定（默认 5s，devlog 记录）。

## Phase 6 — 历史、收藏与导出（预计 1 个会话）

任务：
- [ ] Rust `trilink-store`：SQLite schema（device 快照 / scan 会话 / nfc 操作日志），迁移框架。
- [ ] 收藏设备/标签；历史页（按类型过滤、时间线）。
- [ ] SAF 导出 JSON（kotlinx.serialization 生成，Rust 提供数据）；无 INTERNET 权限自查。

验收：杀进程后历史保留；导出文件可被系统文件 App 打开；schema 迁移单测过。

## Phase 7 — 打磨与发布（预计 2 个会话）

任务：
- [ ] 可打断动画审计：所有交互路径 spring 化复查；共享元素过渡列表→详情。
- [ ] 预测式返回全路径回归；TalkBack 走查；触达目标审计。
- [ ] zh-TW / en 全量文案；per-app locales（API 33+ LocaleManager）评估。
- [ ] Baseline Profile + Macrobenchmark（启动/列表滚动）；16KB 模拟器镜像回归。
- [ ] targetSdk 37 评估（大屏强制自适应、CT 默认开启、通知自定义视图限制）→ 决策记 devlog。
- [ ] 发布清单：R8 隐私自查、许可确定、签名、版本策略。

验收：冷启动 < 1s（中端机基准）；无障碍 0 阻断问题；三语言无硬编码字符串残留。

---

## 全局约定

- 每个 Phase 结束：更新 README 状态行 + devlog 索引。
- 任何 Phase 中发现的跨 Phase 问题：记入当篇 devlog"遗留问题"，标注归属 Phase，禁止口头遗留。
- 真机测试矩阵（最低）：Android 10（minSdk）、Android 13（权限分水岭）、Android 16+（Live Updates / minor SDK）、一台 16KB 页大小设备或模拟器。