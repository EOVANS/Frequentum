# TriLink 开发文档

版本：v0.1（文档基线）｜日期：2026-12-04｜配套：`AI_RULES.md`（硬规则）、`spec.md`（实施规划）、`docs/error-contract.md`（错误契约）

---

## 1. 产品定义与范围

**一句话**：本机无线环境透视工具——蓝牙、Wi-Fi、NFC 三合一查看器，NFC 额外支持 NDEF 写入与擦除。

### 1.1 功能范围（v1.0）

| 模块 | 功能 |
| --- | --- |
| 蓝牙 | 已配对设备列表；当前已连接设备（GATT/HEADSET/A2DP profile）；周边 BLE 扫描与广播解码；设备详情（地址/类型/别名/绑定态/RSSI 曲线/AD 逐条解析）；GATT 服务浏览（P2 尾，Nordic 库） |
| Wi-Fi | 当前连接详情（SSID/BSSID/RSSI/速率/频率/标准/安全）；周边 AP 扫描列表；信道图与信道评分；厂商 OUI 识别 |
| NFC | 贴卡读取（技术矩阵 + NDEF 全解码）；写入（文本/URI/MIME）；擦除（NDEF 层空消息）；容量/可写性诊断 |
| 通用 | 历史与收藏（本地 SQLite）；SAF 导出 JSON；深/浅色 + 莫奈取色；zh-CN / zh-TW / en |

### 1.2 明确非目标（防范围漂移）

- 不做 Wi-Fi 密码破解/钓鱼、蓝牙攻击、NFC 密钥爆破（MifareClassic 扇区认证）。
- 不做 HCE 卡模拟、NFC 门禁卡复制。
- 不做后台常驻扫描（v1 全部前台会话制，不引入前台服务）。
- 不做云同步、账号体系、任何网络请求（**manifest 不含 `INTERNET`**）。
- 不做"安全擦除"承诺：NDEF 擦除不保证底层存储不可恢复（UI 必须如实告知）。

---

## 2. 总体架构

### 2.1 分层与数据流

```
Compose UI ── UiState ── ViewModel ── Repository ──┬── Kotlin 平台适配器 ── Android framework
                                                   └── UniFFI 绑定(JNA) ── Rust core(.so)
```

- **Kotlin 适配器层**是唯一的系统服务出入口：`BleAdapter` / `WifiAdapter` / `NfcAdapter` / `PermissionController` / `LiveUpdateNotifier`。
- **Rust core** 负责一切"纯逻辑"：字节解析、信道数学、NDEF 编解码、OUI 查询、SQLite 存储、错误码定义。
- 单向数据流：适配器回调 → `channelFlow`（conflate 背压）→ Repository 组合 Rust 处理结果 → `StateFlow<UiState>` → Compose。

### 2.2 为什么射频 I/O 留在 Kotlin（关键架构决策）

Android 的 Bluetooth/Wi-Fi/NFC 栈都是 framework Binder 服务，**NDK 没有官方射频 API**；权限申请、Activity 生命周期（NFC Reader Mode）、系统设置跳转也都只能在 Kotlin 侧完成。因此"底层 Rust"的准确含义是：**协议与数据层 Rust 化，平台 I/O 层 Kotlin 化**——这也是 Mozilla application-services（Firefox Android）的成熟模式。

### 2.3 已评估的替代方案

| 方案 | 结论 | 理由 |
| --- | --- | --- |
| btleplug ≥ 0.10.0（Rust BLE，已支持 Android） | 不采用（v1） | 需要 Rust/Java 混合构建，配置复杂；权限/生命周期仍在 Kotlin；与 Wi-Fi/NFC 适配器模式不统一。保留为未来跨平台复用的候选 |
| 手写 JNI（jni crate） | 不采用 | 胶水代码易错；UniFFI 自动生成 + 类型安全错误传播更成熟 |
| Room + Kotlin 存储 | 不采用 | 存储下沉 Rust（rusqlite）以贯彻"底层 Rust"边界，且免 KSP 工具链 |
| Hilt/Koin DI | v1 不引入 | 模块少，手动 DI（AppContainer）足够；避免 KSP 版本耦合 |

### 2.4 模块清单

| 模块 | 语言 | 职责 | 关键依赖 |
| --- | --- | --- | --- |
| `app` | Kotlin | Compose UI、ViewModel、适配器、权限、通知 | Compose BOM 2026.11.01 / material3 1.5.0 / Nav3 1.2.2 |
| `core-rust/trilink-core` | Rust | 领域模型、`CoreError`、状态机、公共工具 | thiserror、uniffi 0.32 |
| `core-rust/trilink-radio` | Rust | BLE AD 解析、Wi-Fi 信道数学、OUI 表、RSSI 统计 | trilink-core |
| `core-rust/trilink-ndef` | Rust | NDEF 编解码、RTD 支持、容量计算 | trilink-core |
| `core-rust/trilink-store` | Rust | SQLite 历史/收藏/迁移 | rusqlite(bundled) |

### 2.5 FFI 约定（UniFFI 0.32）

- 接口用 proc-macro（`#[uniffi::export]`）声明；错误用 `#[derive(uniffi::Error)]` 扁平枚举（见契约 §2）。
- 生成方式：Gradle `Exec` 任务调 `uniffi-bindgen generate --language kotlin`（官方 Gradle 集成模式；参考 uniffi-starter）。生成物不入库、不手改。
- v1 全部**同步 FFI**，Kotlin 侧 `withContext(Dispatchers.IO)` 包装；UniFFI async（tokio）列为后续优化，不在 v1 引入。
- Kotlin 运行时依赖 JNA；R8 需 keep JNA 与生成绑定（consumer rules 随 P0 落地）。
- `.so` 命名 `libtrilink_core.so`；加载失败映射 `CORE_LIBRARY_LOAD_FAILED`（致命态，含 ABI 信息）。

接口草案（P0 落地时细化）：

```rust
#[uniffi::export]
pub fn core_version() -> String;

#[uniffi::export]
pub fn parse_ble_advertisement(raw: Vec<u8>) -> Result<AdPayload, CoreError>;

#[uniffi::export]
pub fn wifi_channel_info(freq_mhz: u32, width: ChannelWidth) -> Result<ChannelInfo, CoreError>;

#[uniffi::export]
pub fn ndef_decode(raw: Vec<u8>) -> Result<NdefMessage, CoreError>;

#[uniffi::export]
pub fn ndef_encode_text(text: String, lang: String, utf16: bool) -> Result<Vec<u8>, CoreError>;

#[uniffi::export]
pub fn ndef_encode_uri(uri: String) -> Result<Vec<u8>, CoreError>;
```

---

## 3. 功能模块设计

### 3.1 蓝牙

**数据源与 API：**

| 数据 | API | 权限 |
| --- | --- | --- |
| 已配对 | `BluetoothAdapter.bondedDevices` | 31+：`BLUETOOTH_CONNECT` |
| 已连接 | `BluetoothManager.getConnectedDevices(GATT / HEADSET / A2DP)` | 31+：`BLUETOOTH_CONNECT` |
| 周边扫描 | `BluetoothLeScanner.startScan(ScanCallback)` | 31+：`BLUETOOTH_SCAN`（neverForLocation）；29–30：`ACCESS_FINE_LOCATION` + 定位开关 |
| 连接态 RSSI | GATT `readRemoteRssi`（Nordic 库）；已配对/已连接经典蓝牙设备无公开实时 RSSI API（发现广播期间可读 `BluetoothDevice.EXTRA_RSSI`）→ 如实显示"不可用" | `BLUETOOTH_CONNECT` |

**Rust 侧**：AD structure 逐条解析（TLV），输出 `AdPayload { flags, name, uuids, manufacturer_data, service_data, tx_power, unknown_chunks }`；畸形数据不 panic，落 `CORE_PARSE_MALFORMED` 并保留原始 hex 供 UI 展示。RSSI 用 EWMA 平滑 + 滑动窗口稳定度。

**已知坑（写入实现约束）：**
- `neverForLocation` 声明后系统会过滤部分可用于定位的广播结果（Nordic DevZone 实证案例）——扫描页需提示"部分信标类设备可能不显示"。
- 扫描必须带 `ScanFilter` 可选 + 前台会话制；停止时机绑定 lifecycle，杜绝后台耗电。
- 蓝牙开关请求走 `ACTION_REQUEST_ENABLE`（禁用 `enable()`）。

**UI**：列表项 = 名称/地址 + RSSI 徽标 + 类型徽标（BLE/Classic/Dual）+ 厂商；详情 = 分组卡片（概览 / 广播解码 / GATT / 原始数据）。列表→详情共享元素过渡；RSSI 变化用 spring 驱动的可打断 sparkline。

### 3.2 Wi-Fi

**当前连接**：`ConnectivityManager.registerNetworkCallback` → `NetworkCapabilities.transportInfo as WifiInfo`（API 29+）。禁用 `getConnectionInfo()`。SSID/BSSID 的可见性受定位权限与定位开关约束：需要 `ACCESS_FINE_LOCATION`，且 Android 12+ 还需系统位置服务开启；任一缺失时系统返回脱敏值，UI 显示"需要定位权限/定位开关"内联提示而非假数据。

**扫描**：`WifiManager.scanResults` + `startScan()`（E1 豁免，仅 `WifiScanScheduler` 封装）。系统节流：前台 4 次/2 分钟（Android 9+），命中后进入冷却倒计时 banner；`SCAN_RESULTS_AVAILABLE_ACTION` 广播驱动刷新。权限：**全版本** `ACCESS_FINE_LOCATION` + 定位开关；33+ 另需 `NEARBY_WIFI_DEVICES`（neverForLocation）。

**Rust 侧**：
- 信道↔频率：2.4GHz（ch1–14）、5GHz（UNII 各段）、6GHz（含 PSC）；宽度 20/40/80/160/320MHz 的重叠区间计算。
- 信道评分：同频/邻频加权干扰模型（参考 WiFiAnalyzer 思路，自研实现，不复制 GPL 代码）。
- OUI：内嵌压缩厂商表（构建期从 IEEE 公开数据生成，来源与生成脚本入库）。
- `ScanResult.getWifiStandard`（API 30+）映射 Wi-Fi 4/5/6/6E/7 徽标；API 29 显示"未知"。

**UI**：当前连接卡片（置顶）+ AP 列表 + 信道图 tab。信道图 Compose Canvas 绘制，缩放/平移手势中断可重定向；每个 AP 曲线宽度=信道宽度，颜色取 theme 色槽。

### 3.3 NFC

**读取**：统一 `enableReaderMode`（不用 foreground dispatch）。flags 仅用 `FLAG_READER_NFC_A/B/F/V`（**不存在 `FLAG_READER_NDEF`**，NDEF 能力经 `Tag.getTechList()` 判断）；回调在 binder 线程 → 立即切 IO。`Tag` → tech 列表 + UID + 公开属性（NfcA ATQA/SAK、NfcB 协议信息、IsoDep 历史字节等）；`Ndef.getCachedNdefMessage` 优先，miss 时 `connect()+getNdefMessage`；原始字节交 Rust 解码。

**标签技术矩阵（v1 支持度）：**

| Tech | 读信息 | NDEF 读 | NDEF 写 | 擦除 | 备注 |
| --- | --- | --- | --- | --- | --- |
| Ndef（Type 1/2/3/4/5） | ✅ | ✅ | ✅（isWritable 时） | ✅ 空消息 | 主力路径 |
| NdefFormatable | ✅ | — | ✅ `format(msg)` | ✅ `format(空消息)` | 格式化会清空现有 NDEF 内容（官方语义格式化后仍可读写），确认文案明示 |
| MifareClassic | 仅公开属性 | 经 Ndef | 经 Ndef | 经 Ndef | **不做扇区认证/块读写** |
| MifareUltralight | 仅公开属性 | 经 Ndef | 经 Ndef | 经 Ndef | 页级操作不做 |
| IsoDep / NfcF 等 | 仅技术信息 | 经 Ndef | — | — | 展示为主 |

**写入流程**（状态机见契约 §5）：
1. 编辑期：Rust 实时编码 + 容量预检（未贴卡即可算出字节数）。
2. 贴卡：`Ndef.getMaxSize` 实测容量二次校验 → 不足报 `NFC_TAG_TOO_SMALL`（含差额）。
3. 写入：`writeNdefMessage`；期间 UI 锁定 + Live Updates 进度；提示"保持贴卡"。
4. 校验：回读比对（Rust `ndef_decode` 后与 payload 摘要一致）。
5. 失败：`NFC_TAG_LOST` 保留 payload 一键重试；其余按契约。

**擦除**：写 `NdefMessage(arrayOf(NdefRecord(TNF_EMPTY, …)))`（NFC Forum 常见实践，Android 文档未强制此写法）；二次确认 + "非安全擦除"告知。**不做**密钥级/扇区级/页级清零（非目标）。

**平台行为差异**：Android 16 起 http/https 标签系统分发改 `ACTION_VIEW`，Android 17 起需用户确认通知——本 App 用 Reader Mode 前台直读不受影响，但帮助页需解释"为什么别的 App 会弹链接"。

---

## 4. 权限矩阵（Manifest 与运行时）

| 权限 | 类型 | 声明策略 | 用途 |
| --- | --- | --- | --- |
| `BLUETOOTH_SCAN` | 运行时（31+） | `usesPermissionFlags="neverForLocation"` | BLE 扫描 |
| `BLUETOOTH_CONNECT` | 运行时（31+） | — | 已配对/已连接/GATT |
| `ACCESS_FINE_LOCATION` | 运行时 | **不设 maxSdkVersion**（Wi-Fi 扫描全版本需要；29–30 BLE 也需要） | Wi-Fi 扫描、旧版 BLE |
| `ACCESS_COARSE_LOCATION` | 运行时 | 与 FINE 同时声明（Android 12+ 系统要求成对申请，用户可仅授予 COARSE） | 定位权限申请兼容 |
| `NEARBY_WIFI_DEVICES` | 运行时（33+） | `neverForLocation` | Wi-Fi 连接信息 |
| `NFC` | 普通 | — | 全部 NFC 功能 |
| `POST_NOTIFICATIONS` | 运行时（33+） | — | 扫描会话/写入进度通知 |
| `POST_PROMOTED_NOTIFICATIONS` | 普通（36+） | — | Live Updates 资格 |
| `ACCESS_NETWORK_STATE` / `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE` | 普通 | CHANGE 仅为 `startScan` | Wi-Fi 状态与扫描 |
| `BLUETOOTH` / `BLUETOOTH_ADMIN` | 普通 | `maxSdkVersion="30"` | 旧版兼容 |
| `INTERNET` | **禁止声明** | CI 检查 manifest | 隐私承诺 |

运行时策略：按功能首次使用时申请（contextual）；拒绝 → 功能级 `PermissionRequired` 状态卡（非全屏阻断）；永久拒绝 → 引导系统设置。定位开关关闭是独立状态（`SYS_LOCATION_OFF`），与权限区分。

---

## 5. 线程与生命周期

- UI：主线程；ViewModel `viewModelScope`；适配器回调 → `callbackFlow/channelFlow`（`conflate`）。
- FFI：一律 IO dispatcher（R0.7）；Rust 内部无全局可变状态，句柄型对象（store）由 UniFFI Arc 管理。
- 扫描会话与 NFC Reader Mode 绑定 `Lifecycle.State.RESUMED`；离开页面即停（v1 无后台）。
- 写入进行中：导航拦截（预测式返回手势弹确认），进程死亡后 payload 从 SavedStateHandle 恢复。

## 6. 数据存储（Rust）

SQLite（rusqlite bundled），文件位于 `context.getDatabasePath` 传入 Rust 的路径。表草案：

```sql
device_snapshot(id, kind, addr, name, vendor, first_seen, last_seen, meta_json)
scan_session(id, kind, started_at, ended_at, device_count)
nfc_operation(id, tag_uid, op, payload_digest, result_code, created_at)
favorite(kind, addr, label, created_at)
```

迁移：`user_version` 递增 + Rust 迁移函数数组；每版迁移必须有单测。导出：Rust 产 JSON 字节 → Kotlin SAF 写文件。

---

## 7. UI 设计系统（Material 3 Expressive）

### 7.1 主题与莫奈取色
- `MaterialExpressiveTheme(colorScheme, typography, motionScheme = MotionScheme.expressive())`。
- 31+：`dynamicLightColorScheme/dynamicDarkColorScheme(context)`；29–30：品牌 seed（建议冷青 `#006A6A` 系，P1 定稿）生成的静态 scheme。
- 设置：跟随系统/浅/深 + 动态取色开关；切换即时生效且动画可打断。

### 7.2 组件选型（material3 1.5.0 stable）
- 导航：NavigationBar（3 tab）；≥600dp NavigationRail + list-detail。
- 表达性组件：`ToggleButtons`（过滤条）、`ButtonGroup`（操作组）、`LoadingIndicator` / `WavyProgressIndicators`（扫描中）、`FloatingActionButton`（开始扫描/贴卡）、`BasicAlertDialog`（擦除确认）。
- 状态组件库自研（契约 §4），基于 M3 token。

### 7.3 字体排版与 CJK
- 系统字体栈；不打包字体。Type scale 用 M3 默认 + 中文调优：正文 `bodyLarge` 16sp/lineHeight 24sp（1.5×），标题行高 ≥ 1.3×。
- `PlatformTextStyle(includeFontPadding = false)`；CJK `Hyphenation.None`；`LineBreak` 用 CJK 友好策略（P1 实测定稿）。
- 数值 `fontFeatureSettings = "tnum"`；单位小一号字重降级；负值 RSSI 用 `−`（U+2212）排版。
- 多语言：`values-zh-rCN`（默认）/`values-zh-rTW`/`values-en`；复数走 `plurals`；禁止拼接句子（用占位符）。

### 7.4 动效（可打断）
- 全部交互动画 spring 化，参数取 `MotionScheme` token（expressive fast/default/slow × spatial/effects）。
- 列表增删 `animateItem`；tab 切换 crossfade+spring；详情共享元素；RSSI 实时曲线用 `Animatable` 重定向。
- 禁止：交互元素上的固定时长 tween、`delay()` 驱动的伪动画。

### 7.5 Live Updates（实时活动）
- 场景：NFC 写入（P5）、BLE 扫描会话（P2）。
- 实现：`NotificationCompat.Builder.setRequestPromotedOngoing(true)` + `Notification.ProgressStyle`（分段进度/追踪图标）+ `setShortCriticalText`（如"保持贴卡"）；ongoing + contentTitle；**不得** RemoteViews / colorized / IMPORTANCE_MIN / group summary。
- 资格：manifest `POST_PROMOTED_NOTIFICATIONS`（保护级别与运行时申请要求 P5 首日按官方 Live Updates 文档核验并回填）；运行时 `NotificationManager.canPostPromotedNotifications()`；被用户关闭 → `Settings.ACTION_MANAGE_APP_PROMOTED_NOTIFICATIONS` 引导；`FLAG_PROMOTED_ONGOING` 判断实际提升态。
- 回落：< API 36 或资格不满足 → 普通 ongoing 进度通知，功能不缺失。

### 7.6 自适应与系统集成
- edge-to-edge（target 35+ 强制）；`WindowInsets` 全屏幕处理。
- WindowSizeClass：compact 单列 / medium+ list-detail；不锁方向（Android 17 大屏新政前瞻）。
- 预测式返回：Nav3 返回预览；写入中拦截确认。

---

## 8. 测试策略

| 层 | 内容 | 工具 |
| --- | --- | --- |
| Rust 单测 | 解析边界（畸形/截断/超长）、信道数学、NDEF 全 RTD、容量、迁移、错误映射 | cargo test（P0 起 CI 必跑） |
| Kotlin 单测 | 错误映射每 code ≥1 例、调度器 fake clock、ViewModel 状态归约 | JUnit + Turbine |
| Instrumentation | 权限矩阵、FFI 冒烟、Reader Mode 生命周期 | AndroidX Test（真机为主，NFC/BLE 模拟器不可依赖） |
| 手工真卡清单 | NTAG213/215/216、Mifare Ultralight、只读卡、非 NDEF 卡 | P4/P5 验收附表 |
| 性能 | 启动/滚动基准、16KB 镜像回归 | Macrobenchmark + Baseline Profile（P7） |

## 9. 构建与发布

- Rust：`cargo ndk --platform 29 -t arm64-v8a -t x86_64 -o app/build/rustJniLibs build`（Gradle Exec `cargoNdkDebug` 接线，P0；构建目录不入库，经 `jniLibs.directories` 挂载）。
- 16KB：NDK r28c 默认对齐；CI `llvm-readelf -l` 校验 LOAD 段 `0x4000`（Google Play：**2027-02-01** 起，targetSdk 35+ 的 64 位应用更新必须支持 16KB 页）。
- R8：keep JNA / UniFFI 绑定 / native 方法宿主；`-processkotlinnullchecks` 的默认行为以 AGP 9 官方 release notes 为准，P7 发布前复核。
- 发布：AAB；签名与许可 P7 定；版本策略 `0.x` 至 P7 验收后转 `1.0`。

## 10. 隐私与合规

- 无网络权限、无三方 SDK、无遥测；崩溃日志仅本地（导出可选）。
- 扫描数据（MAC/SSID/UID）属个人信息周边数据：只存本机、可一键清空、导出需用户主动触发。
- 商店数据安全表单：不收集、不共享。
- GPL 参考项目（WiFiAnalyzer）仅借鉴思路，禁止代码复制（R8）。

## 11. 风险与开放问题

| 风险 | 影响 | 对策 |
| --- | --- | --- |
| OEM 扫描/节流行为差异 | Wi-Fi 刷新体验 | 真机矩阵 + devlog 记录机型行为 |
| neverForLocation 过滤信标 | BLE 结果不全 | UI 提示 + 帮助文档 |
| UniFFI + AGP 9 接线 | P0 阻塞 | uniffi-starter 对照；失败回落手写 Exec 模式（官方文档模式） |
| 格式化/写入清空标签现有内容（个别厂商行为差异） | 用户资产损失 | 二次确认 + 明确文案 + 不做扇区级操作 |
| minor SDK DSL 细节 | 编译失败 | P0 首日按官方 setup-sdk 文档核验回填 |
| 已配对/已连接经典蓝牙无实时 RSSI API | 功能预期落差 | 如实标注"不可用"，不造假数据（发现广播期间可用 `EXTRA_RSSI`） |