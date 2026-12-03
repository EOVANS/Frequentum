# 参考项目与官方文档

> 核验日期：2026-12-04。`已核验` = 本次通过搜索/官方页面确认关键事实；`用户提供` = 链接来自需求原文（GitHub 反爬未能直接抓取 README，架构描述基于公开资料与生态信息，P0/P2 引入时须再核验）。
> **许可证警示：WiFiAnalyzer 为 GPLv3，只借鉴思路，禁止复制代码。**

## 一、用户指定参考项目

| 项目 | 链接 | 借鉴点 | 状态 |
| --- | --- | --- | --- |
| Nordic Kotlin-BLE-Library | https://github.com/nordicsemi/Kotlin-BLE-Library | BLE 扫描/GATT 连接管理、协程化 API；Maven 坐标 `no.nordicsemi.kotlin.ble:client-android`（另有 KMM 版 `no.nordicsemi.kmm:ble`） | 用户提供；artifact 存在性已核验（Maven Central 可见版本均为 prerelease，最新 2.0.0-beta02，2025-11-29）；P2 首日决策锁定版本 |
| WiFiAnalyzer | https://github.com/VREMSoftwareDevelopment/WiFiAnalyzer | 信道图/时间图/信道评分/OUI 查询/HT/VHT 宽度展示；扫描节流应对 | 用户提供；功能清单已核验（官方站 USER_MANUAL） |
| underwindfall/NFCAndroid | https://github.com/underwindfall/NFCAndroid | Reader Mode + NDEF 读写流程参考 | 用户提供；引入时核验 |

## 二、自行补充的参考项目（已核验）

| 项目 | 链接 | 借鉴点 |
| --- | --- | --- |
| Mozilla application-services | https://github.com/mozilla/application-services | Firefox Android 的 Rust core + Kotlin 绑定成熟范式；组件化 Rust workspace 组织 |
| UniFFI（uniffi-rs） | https://github.com/mozilla/uniffi-rs ｜ https://mozilla.github.io/uniffi-rs/latest/ | Kotlin 绑定生成、Gradle 集成模式、错误跨 FFI 传播、async 支持（需 kotlinx-coroutines ≥1.6） |
| uniffi-starter | https://github.com/ianthetechie/uniffi-starter | 最小完整 UniFFI 工程（Android 构建接线对照样本） |
| cargo-ndk | https://github.com/bbqsrc/cargo-ndk | Rust → Android `.so` 构建（`--platform 29 -t arm64-v8a`） |
| Gobley | https://github.com/gobley/gobley | UniFFI Kotlin Multiplatform 绑定（未来 KMP 化候选，v1 不用） |
| btleplug | https://crates.io/crates/btleplug | 自 0.10.0 起支持 Android（Rust/Java 混合构建）；已评估不采用（开发文档 §2.3） |

## 三、官方文档（关键事实依据）

| 主题 | 链接 | 支撑的规则/设计 |
| --- | --- | --- |
| Wi-Fi 权限（13+ NEARBY_WIFI_DEVICES；getScanResults/startScan 仍需 FINE_LOCATION） | https://developer.android.com/develop/connectivity/wifi/wifi-permissions | 权限矩阵 §4；R3 E1 |
| Live Updates（ProgressStyle / POST_PROMOTED_NOTIFICATIONS / 资格条件） | https://developer.android.com/develop/ui/views/notifications/live-update | §7.5；P5 |
| 16KB 页大小（NDK r28+ 默认对齐；Play **2027-02-01** 起强制） | https://developer.android.com/guide/practices/page-sizes | R7 门禁 |
| NFC 基础（NDEF/TNF/RTD；Android 16/17 URI 分发变化） | https://developer.android.com/develop/connectivity/nfc/nfc | §3.3 |
| minor SDK 设置（`compileSdk { version = release(N) { minorApiLevel = 1 } }`，AGP ≥8.13） | https://developer.android.com/about/versions/16/qpr2/setup-sdk | R1 compileSdk 37.1 |
| AGP 9.0.1 release notes（内置 Kotlin；NDK 默认 28.2.13676358；JDK ≥17） | https://developer.android.com/build/releases/agp-9-0-0-release-notes | R1 |
| Compose BOM 映射（2026.11.01 → material3 1.5.0 / compose 1.13） | https://developer.android.com/develop/ui/compose/bom/bom-mapping | R1 |
| M3 Expressive 动效（MotionScheme expressive/standard，spring token） | https://m3.material.io/styles/motion/ ｜ https://m3.material.io/blog/m3-expressive-motion-theming | R4；§7.4 |
| Navigation 3（1.2.2 stable，2026-12-02） | https://developer.android.com/jetpack/androidx/releases/navigation3 | R1；P1 |
| Android 17 行为变更（大屏强制自适应等，2026-06 发布） | https://developer.android.com/about/versions/17 | targetSdk 36 决策；P7 |
| Kotlin 发布记录（2.4.20 存在性） | https://kotlinlang.org/docs/releases.html | R1 |
| Rust 1.100.0/1.100.1 | https://blog.rust-lang.org/releases/ | R1 |
| UniFFI 版本（uniffi_build 0.32.2） | https://lib.rs/crates/uniffi_build | R1 |
| Nordic DevZone：neverForLocation 过滤信标案例 | https://devzone.nordicsemi.com/f/nordic-q-a/114424/kotlin-ble-library-scanner-does-not-find-my-device/500821 | P2 风险提示 |
| WiFiAnalyzer 用户手册（信道图/评分/OUI 功能基准） | https://vremsoftwaredevelopment.github.io/WiFiAnalyzer/USER_MANUAL.html | P3 对照验收 |

## 四、待核验清单（引入前必查）

- [ ] Nordic Kotlin BLE 具体版本号与模块 API（P2；当前可检索版本均为 prerelease）
- [ ] `ScanResult.informationElements` 公开可用性（P3）
- [ ] `POST_PROMOTED_NOTIFICATIONS` 保护级别与运行时申请要求（P5）
- [ ] Compose `LineBreak` CJK 策略实测（P1）

> P0 已核验并回填：Gradle wrapper 9.6.0、AGP 9.5.3、UniFFI 0.32.2、JNA 5.19.1、cargo-ndk 4.1.2、Kotlin/KotlinX 版本（见 AI_RULES R1.1）。

## 五、文档复核修正依据（2026-12-04）

| 事实 | 来源 |
| --- | --- |
| `FLAG_READER_NDEF` 不存在；Reader Mode flags 仅 NfcA/B/F/V/BARCODE 等 | https://developer.android.com/reference/android/nfc/NfcAdapter（`FLAG_READER_*` 常量表） |
| Google Play 16KB 强制日期为 2027-02-01 | https://developer.android.com/guide/practices/page-sizes |
| AGP 9.0 最高支持 API 36.1；AGP 9.5 最高支持 API 37，最低 Gradle 9.6.0 | https://developer.android.com/build/releases/agp-9-0-0-release-notes ｜ https://developer.android.com/build/releases/agp-9-5-0-release-notes |
| Nordic `client-android` 可检索版本均为 prerelease（最新 2.0.0-beta02） | https://javadoc.io/versions/no.nordicsemi.kotlin.ble/client-android |