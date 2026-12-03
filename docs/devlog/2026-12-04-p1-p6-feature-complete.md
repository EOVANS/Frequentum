# 2026-12-04 — P1–P6 功能落地（不再空壳）

## 本次做了什么

**Rust（`core-rust`）**

- `trilink-radio`：BLE AD 结构逐条解析（Flags / 16/32/128-bit UUID / 本地名称 / TX Power / Service Data / Manufacturer Data / URI / 未知结构）、2.4/5/6 GHz 信道↔频率、信道宽度与重叠、信道干扰评分、OUI 厂商表、RSSI EWMA。21 个单测覆盖截断、填充、非法长度、PSC、6 GHz、OUI 输入等。
- `trilink-ndef`：NDEF 消息/记录解码（TNF、RTD_TEXT 语言码 + UTF-8/UTF-16、RTD_URI 全前缀表、MIME、External、Absolute URI、智能海报嵌套、分块记录重组）、TEXT/URI/MIME 编码、TNF_EMPTY 擦除消息。27 个单测。
- `trilink-store`：SQLite（rusqlite bundled）schema v1、迁移版本检查、历史 500 条上限、收藏切换、清空。6 个单测。
- `trilink-core`：把上述能力通过 UniFFI 0.32 导出为记录/函数，错误统一映射到 `CoreError` 契约；新增错误/容量/解码映射测试。

**Kotlin（`app`）**

- P1：`MaterialExpressiveTheme` + `MotionScheme.expressive()`、动态取色 + 品牌 seed 回落、CJK 行高排版、主题持久化（系统/浅/深 + 动态开关）、底部 3 Tab + 设置、统一状态组件（Loading / Empty / PermissionRequired / FeatureUnavailable / RecoverableError / FatalError / InlineBanner / InlineBadge）、完整错误码 → 文案映射与单测。
- P2：蓝牙已配对 / 已连接（GATT/HEADSET/A2DP）/ BLE 扫描（callbackFlow + conflate）、权限矩阵、RSSI EWMA 与 sparkline、OUI 厂商、AD 逐条详情 + 原始 hex、蓝牙关闭与权限拒绝走契约状态。
- P3：当前 Wi-Fi 连接（`NetworkCallback` + `transportInfo`，未使用禁用 API）、AP 扫描（`WifiScanScheduler` 是唯一 `startScan()` 调用点，E1 豁免；4 次/2 分钟节流 + 冷却提示）、信道/频段/宽度/标准/安全标识、Compose Canvas 信道图、SSID 脱敏提示、定位开关/权限状态。
- P4：NFC Reader Mode（A/B/F/V，无 FOREGROUND_DISPATCH；NDEF 能力由 tech list 判断）、UID/技术列表/NDEF 容量/可写性/Atqa/Sak/Mifare 公开属性、NDEF 记录展示（含原始 hex、嵌套记录）。
- P5：文本/URI/MIME 写入向导、Rust 预编码、容量二次校验、`writeNdefMessage` + 回读校验、`NdefFormatable.format`、NDEF 擦除二次确认、`NFC_TAG_LOST` 保留 payload 重试、写入期间 ongoing 通知（Live Updates 的回落路径）。
- P6：读写历史落 Rust SQLite；设置页历史列表、清空确认、SAF 导出 JSON（kotlinx.serialization `JsonObject`，无新序列化插件）。
- 全量 zh-CN + en 文案资源；所有新代码走 `strings.xml`（历史标题/载荷标签也已资源化）。

## 验证结果

- `cargo fmt --check` / `cargo clippy --workspace --all-targets -- -D warnings` / `cargo test --workspace`：通过（Rust 测试 21 + 27 + 6 + 6 等）。
- `./gradlew testDebugUnitTest lintDebug assembleDebug`：通过；lint 0 error（warningsAsErrors 生效）。
- ktlint 1.8.0：`app/src/**/*.kt` 0 问题。
- `scripts/check_16kb_alignment.sh`：arm64-v8a / x86_64 均 `0x4000` 对齐。
- `scripts/check_no_internet.sh`：manifest 无 `INTERNET`。

## 与 spec 的偏差 / 遗留问题

1. **导航未采用 Navigation 3**：为降低依赖与编译风险，当前用底部 Tab + `rememberSaveable` 状态实现；Nav3 1.2.2 接入列入 P7（不改变现有屏幕边界）。
2. **Live Updates 未使用 `Notification.ProgressStyle`**：写入进度暂用普通 ongoing 通知（契约允许的低版本回落）；API 36+ ProgressStyle 列入 P7。
3. **Nordic Kotlin BLE Library / GATT 服务浏览未接入**：P2 尾项，待 R1.2 版本决策后做。
4. **收藏仅能读列表，尚无 UI 切换入口**；`trilink-store` 的收藏 API 已就绪。
5. **通道评分 Rust 已导出，UI 暂未展示**（当前展示信道图与占用）。
6. **zh-TW 文案未补**（zh-CN + en 已全量）；Baseline Profile/Macrobenchmark、真机矩阵、16KB 模拟器回归未做。
7. 真机验收（Android 10 / 13 / 16+）尚未执行；权限自动申请与 OEM 扫描差异需真机确认。
8. NFC 写入超时阈值仍为平台默认，未做 5s 真机标定。

## 下一步

- P7：Nav3、Live Updates、zh-TW、Baseline Profile、真机矩阵与 release 验收。
- P2 尾：GATT 浏览与 Nordic 库版本锁定（需先走 R1.3 提案）。
