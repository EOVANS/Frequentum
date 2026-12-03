# 2026-12-04 文档复核修正（P0 开工前）

## 元信息
- 日期：2026-12-04｜Phase：P0 前置（文档修正）｜参与者：Jayden + AI
- 关联：独立复核报告（1 blocker + 5 major + 11 minor）

## 本次做了什么

### Blocker
- B1：`FLAG_READER_NDEF` 不存在。修正 `spec.md` P4 与 `docs/development-doc.md` §3.3：Reader Mode flags 仅用 NfcA/B/F/V，NDEF 能力经 `Tag.getTechList()` 判断。

### Major
- M1：`spec.md` P3 的 `WIFI_LOCATION_REQUIRED` → 契约已有 `PERM_LOCATION_DENIED`。
- M2：`spec.md` P4 的 `NFC_UNSUPPORTED` → 契约已有 `SYS_NO_HARDWARE_NFC`。
- M3：`docs/error-contract.md` §2.2 补齐 `RecoveryAction` 定义（`RetryAfter`、`RequestEnable`、`OpenSettings(SettingsTarget)`、`RequestPermission`、`Reformat`、`EditPayload`），与 §3 表用法对齐。
- M4：16KB 强制日期修正为 **2027-02-01**（Google Play 官方 page-sizes 页面 2026-12-04 核验），同步 dev-doc §9、references。
- M5：Nordic Kotlin BLE 不存在可锁定的 stable；R1.2 与 references 改为“可见版本均为 prerelease（最新 2.0.0-beta02），P2 首日决策”。

### Minor（本次已修）
- 错误码计数 34 → **37**（devlog 基线）。
- R1 “版本号只允许出现在三处”改为“本表是唯一事实源，其他文档可引用但必须同步”。
- `CoreError` → 错误码映射表补入契约 §2.1。
- btleplug Android 支持起点改为 **0.10.0**（AI_RULES R1.4、dev-doc §2.3、references、基线 devlog）。
- “经典蓝牙无 RSSI API”收窄为“已配对/已连接设备无实时 RSSI；发现广播可读 `EXTRA_RSSI`”（spec P2、dev-doc §3.1/§11、契约 BLE_RSSI_UNAVAILABLE）。
- `format` “不可逆”改为“会清空现有 NDEF 内容，格式化后仍可读写”（spec P5、dev-doc §3.3/§11、契约 NFC_FORMAT_REQUIRED）。
- `TNF_EMPTY` 擦除标注为 NFC Forum 常见实践、Android 文档未强制（spec P5、dev-doc §3.3）。
- `POST_PROMOTED_NOTIFICATIONS` 保护级别标记为 P5 首日核验（dev-doc §7.5、references 待核验清单）。
- SSID/BSSID 定位条件补全（FINE_LOCATION + 定位开关，Android 12+ 位置服务）（spec P3、dev-doc §3.2）。
- R8 `-processkotlinnullchecks` 措辞改为“以 AGP 9 release notes 为准，P7 复核”（dev-doc §9）。

### 复核中额外发现（R1 冲突，必须修正）
- **AGP 9.0.1 官方最高只支持 API 36.1**，与 R1 锁定的 compileSdk 37.1 不兼容；AGP 9.5 最高支持 API 37、最低 Gradle 9.6.0。
- R1.1 版本变更：AGP **9.0.1 → 9.5.3**，新增 Gradle wrapper **9.6.0** / Build-Tools **36.0.0**。理由与来源见 R1.1 注记。
- Kotlin 版本仍锁 2.4.20：AGP 内置 Kotlin 会与根工程声明的 Compose 插件版本自动对齐，无需 `kotlin-android` 插件。
- 按 R1.2 要求回填 P0 版本：cargo-ndk 4.1.2、coroutines 1.11.0、serialization 1.13.0、JNA 5.19.1、rusqlite 0.43.0、thiserror 2.0.21、serde 1.0.229、lifecycle 2.11.1、activity-compose 1.13.0、core-ktx 1.19.1、androidx.test 1.3.0/3.7.0/1.7.0、ktlint 1.8.0。

## 验证
- 文档一致性：全仓 grep 确认 `FLAG_READER_NDEF`、`WIFI_LOCATION_REQUIRED`、`NFC_UNSUPPORTED`、`2025-11 起强制` 已无残留（历史 devlog 说明性文字除外）。
- 错误码计数：按契约 §3 表统计为 37。
- 版本存在性：Google Maven metadata、Maven Central metadata、crates.io index 实测（2026-12-04）。
- 门禁：本次纯文档，R7 代码门禁不适用；随 P0 代码合并前统一跑全量门禁。
- 子代理复核：P0 代码完成后已独立审计并复审（见 `2026-12-04-p0-skeleton.md`）。

## 遗留问题
| 问题 | 影响 | 归属 Phase | 计划 |
| --- | --- | --- | --- |
| Nordic Kotlin BLE 无可锁定 stable | BLE GATT 库选型 | P2 | 首日决策：锁 prerelease + 风险登记，或回落 Android BLE API |
| `POST_PROMOTED_NOTIFICATIONS` 保护级别/申请要求未闭环 | Live Updates 资格 | P5 | 查官方 Live Updates 文档后回填 R1/契约 |
| `ScanResult.informationElements` 可用性 | Wi-Fi IE 解析范围 | P3 | 官方 API 文档核验 |

## 下一步
- 继续 P0：Gradle 骨架、Rust workspace、UniFFI hello world、native 构建、CI 与门禁。
