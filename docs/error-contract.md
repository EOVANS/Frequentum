# TriLink 错误处理契约

> 本契约是错误处理的唯一规范（AI_RULES R5）。新增错误路径必须先登记本表再写代码。
> 三层模型：**Rust `CoreError` / Kotlin `PlatformError` → 统一 `TriLinkError` → `UiState` 状态组件 + 文案 + 恢复动作**。

---

## 1. 设计原则

1. 用户永远看到**状态**，不是异常：每个失败都有对应的可视化状态组件与下一步动作。
2. 错误码稳定：code 一经发布不改名（可新增、可标记 deprecated），埋点与测试都依赖它。
3. 可恢复性显式声明：`recoverable` + `action` 是契约字段，不是 UI 临时决定。
4. 禁止：裸 `e.message` 上屏、toast-only、静默吞错、用同一句"出错了"覆盖所有失败。

## 2. 错误模型

### 2.1 Rust 侧（UniFFI 扁平错误，跨 FFI 传播）

```rust
#[derive(Debug, thiserror::Error, uniffi::Error)]
pub enum CoreError {
    #[error("parse malformed: {detail}")]
    ParseMalformed { detail: String },
    #[error("ndef too large: need {need_bytes}, capacity {capacity_bytes}")]
    NdefTooLarge { need_bytes: u32, capacity_bytes: u32 },
    #[error("ndef invalid: {detail}")]
    NdefInvalid { detail: String },
    #[error("uri unsupported scheme: {scheme}")]
    UriUnsupported { scheme: String },
    #[error("storage failure: {op}")]
    Storage { op: String },
    #[error("invalid input: {field}")]
    InvalidInput { field: String },
}
```

**CoreError → 错误码映射（Kotlin 侧统一按此表翻译）**

| CoreError 变体 | code |
| --- | --- |
| `ParseMalformed` | `CORE_PARSE_MALFORMED` |
| `NdefTooLarge` | `NFC_TAG_TOO_SMALL`（`need`/`cap` 取变体字段） |
| `NdefInvalid` | `CORE_INVALID_INPUT` |
| `UriUnsupported` | `CORE_INVALID_INPUT` |
| `Storage` | `CORE_STORAGE_FAILED` |
| `InvalidInput` | `CORE_INVALID_INPUT` |
| 非上述类型（兜底） | `CORE_UNKNOWN` |

### 2.2 Kotlin 侧统一模型

```kotlin
data class TriLinkError(
    val code: String,          // 如 "NFC_TAG_LOST"，见 §3 表
    val domain: Domain,        // PERM / SYS / BLE / WIFI / NFC / CORE
    val recoverable: Boolean,
    val action: RecoveryAction,
    val debugDetail: String? = null, // 仅本地日志，绝不上屏
    val formatArgs: List<Any> = emptyList(), // 文案占位参数（如容量字节数），不承载调试堆栈
)

sealed interface RecoveryAction {
    data object None : RecoveryAction
    data object Retry : RecoveryAction
    data class RetryAfter(val cooldownSeconds: Int) : RecoveryAction // 对应表中 Retry(cooldown)
    data object RequestEnable : RecoveryAction                       // ACTION_REQUEST_ENABLE
    data class OpenSettings(val target: SettingsTarget) : RecoveryAction
    data class RequestPermission(val permission: String) : RecoveryAction
    data object Reformat : RecoveryAction
    data object EditPayload : RecoveryAction
}

enum class SettingsTarget { APP, LOCATION, NFC, INTERNET_PANEL, NOTIFICATIONS, PROMOTED }
```

映射规则：适配器 `catch` 具体平台异常（`SecurityException`、`IOException`、`TagLostException`、`FormatException`…）→ 查表映射；UniFFI 异常按类型映射；**映射不到 → `CORE_UNKNOWN` + 本地日志（含堆栈）**。

## 3. 错误码表（code → 触发 → UI 状态 → 文案 → 动作）

UI 状态组件定义见 §4。文案为 zh-CN 基准（en 随 P7 全量补齐，key 规则：`error_<code小写>`）。

### 3.1 PERM / SYS（跨模块）

| code | 触发 | UI 状态 | zh-CN 文案 | 动作 |
| --- | --- | --- | --- | --- |
| `PERM_BLE_DENIED` | 31+ 蓝牙权限被拒 | PermissionRequired（功能卡） | 需要"附近的设备"权限才能查看蓝牙设备 | RequestPermission |
| `PERM_BLE_PERMANENT` | 永久拒绝 | PermissionRequired | 蓝牙权限已被拒绝，请在系统设置中开启 | OpenSettings(app) |
| `PERM_WIFI_DENIED` | NEARBY_WIFI_DEVICES 被拒 | PermissionRequired | 需要"附近的设备"权限才能读取 Wi-Fi 信息 | RequestPermission |
| `PERM_LOCATION_DENIED` | FINE_LOCATION 被拒 | PermissionRequired | 扫描 Wi-Fi/蓝牙需要定位权限（系统要求，本应用不获取位置） | RequestPermission |
| `PERM_LOCATION_PERMANENT` | 永久拒绝 | PermissionRequired | 定位权限已被拒绝，请在系统设置中开启 | OpenSettings(app) |
| `PERM_NOTIFY_DENIED` | POST_NOTIFICATIONS 被拒 | InlineBanner | 通知权限未开启，进度将仅在页面内显示 | OpenSettings(app) |
| `SYS_LOCATION_OFF` | 定位服务开关关闭 | FeatureUnavailable（功能卡） | 系统定位服务已关闭，扫描不可用（Android 限制） | OpenSettings(location) |
| `SYS_PROMOTED_OFF` | Live Updates 被用户关闭 | InlineBanner | 实时活动已关闭，进度仅在通知栏普通显示 | OpenSettings(promoted) |
| `SYS_NO_HARDWARE_BLE` | 无蓝牙硬件 | FeatureUnavailable | 此设备不支持蓝牙 | None |
| `SYS_NO_HARDWARE_WIFI` | 无 Wi-Fi 硬件 | FeatureUnavailable | 此设备不支持 Wi-Fi | None |
| `SYS_NO_HARDWARE_NFC` | 无 NFC 硬件 | FeatureUnavailable | 此设备不支持 NFC | None |

### 3.2 BLE

| code | 触发 | UI 状态 | zh-CN 文案 | 动作 |
| --- | --- | --- | --- | --- |
| `BLE_DISABLED` | 适配器关闭 | FeatureUnavailable | 蓝牙已关闭 | RequestEnable(ACTION_REQUEST_ENABLE) |
| `BLE_SCAN_FAILED` | startScan 返回错误码/异常 | RecoverableError | 扫描启动失败（错误 {n}），请稍后重试 | Retry |
| `BLE_SCAN_THROTTLED` | 系统扫描限流 | InlineBanner | 扫描过于频繁，系统已限流，{s} 秒后可重试 | Retry(cooldown) |
| `BLE_CONNECT_FAILED` | GATT 连接失败/133 | RecoverableError | 连接失败，设备可能不在范围内 | Retry |
| `BLE_BOND_REQUIRED` | 需要配对的操作 | RecoverableError | 此操作需要先配对该设备 | None(引导系统配对) |
| `BLE_RSSI_UNAVAILABLE` | 已配对/已连接的经典蓝牙设备无公开实时 RSSI API（发现广播的 `EXTRA_RSSI` 仅在扫描期间可得） | InlineBadge | 信号强度不可用（系统未提供实时值） | None |

### 3.3 WIFI

| code | 触发 | UI 状态 | zh-CN 文案 | 动作 |
| --- | --- | --- | --- | --- |
| `WIFI_DISABLED` | Wi-Fi 关闭 | FeatureUnavailable | Wi-Fi 已关闭 | OpenSettings(panel internet) |
| `WIFI_NOT_CONNECTED` | 无 Wi-Fi 网络 | Empty（连接卡） | 当前未连接 Wi-Fi | None |
| `WIFI_SCAN_THROTTLED` | 4 次/2 分钟命中 | InlineBanner | 系统限制扫描频率，{s} 秒后自动刷新 | Retry(cooldown) |
| `WIFI_SCAN_EMPTY` | 有权限但结果为空 | Empty | 未发现附近网络，换个位置或稍后重试 | Retry |
| `WIFI_SSID_REDACTED` | 权限/开关不足致脱敏 | InlineBadge | 名称不可见（需定位权限与开关） | RequestPermission |
| `WIFI_INFO_UNAVAILABLE` | transportInfo 为空/旧设备字段缺失 | InlineBadge | 部分信息此系统版本不可用 | None |

### 3.4 NFC

| code | 触发 | UI 状态 | zh-CN 文案 | 动作 |
| --- | --- | --- | --- | --- |
| `NFC_DISABLED` | 适配器关闭 | FeatureUnavailable | NFC 已关闭 | OpenSettings(nfc) |
| `NFC_TAG_LOST` | TagLostException（读/写/校验任一阶段） | RecoverableError（写入向导内保留 payload） | 标签连接中断，请保持贴卡后重试 | Retry |
| `NFC_TAG_READ_ONLY` | isWritable=false | RecoverableError | 此标签为只读，无法写入或擦除 | None |
| `NFC_TAG_TOO_SMALL` | 容量不足 | RecoverableError（编辑页内联） | 标签容量不足：需要 {need} 字节，仅有 {cap} 字节 | EditPayload |
| `NFC_NOT_NDEF` | 无 Ndef 且无 NdefFormatable | FeatureUnavailable（标签卡） | 此标签不支持 NDEF，无法读写内容（仍可查看技术信息） | None |
| `NFC_FORMAT_REQUIRED` | 仅 NdefFormatable | RecoverableError | 标签未格式化，写入将先执行格式化（会清空现有 NDEF 内容；格式化后标签仍可读写） | Reformat(确认后继续) |
| `NFC_WRITE_FAILED` | writeNdefMessage IOException（非 lost） | RecoverableError | 写入失败，标签可能受损或兼容性异常 | Retry |
| `NFC_VERIFY_MISMATCH` | 回读与 payload 不一致 | RecoverableError | 校验失败：写入内容与预期不一致，建议重试 | Retry |
| `NFC_UNSUPPORTED_TECH` | 未知/不支持技术 | InlineBadge | 此标签技术暂不支持深度读取 | None |

### 3.5 CORE

| code | 触发 | UI 状态 | zh-CN 文案 | 动作 |
| --- | --- | --- | --- | --- |
| `CORE_LIBRARY_LOAD_FAILED` | System.loadLibrary 失败 | FatalError（全屏） | 核心组件加载失败（{abi}），请重装应用 | None |
| `CORE_PARSE_MALFORMED` | Rust 解析畸形数据 | InlineBanner + 原始 hex 展示 | 数据格式异常，已展示原始内容 | None |
| `CORE_STORAGE_FAILED` | SQLite 失败 | InlineBanner | 本地存储异常，历史可能未保存 | Retry |
| `CORE_INVALID_INPUT` | 输入校验失败 | InlineFieldError | {field} 不合法 | EditPayload |
| `CORE_UNKNOWN` | 未映射异常兜底 | RecoverableError | 发生未知问题，已记录日志 | Retry |

## 4. UiState 状态组件契约

```kotlin
sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>          // LoadingIndicator（expressive），>300ms 才显示
    data object Empty : UiState<Nothing>            // 插画 + 一句原因 + 主动作
    data class Content<T>(val data: T) : UiState<T>
    data class PermissionRequired(val e: TriLinkError) : UiState<Nothing> // 功能卡：图标+文案+授权按钮
    data class FeatureUnavailable(val e: TriLinkError) : UiState<Nothing> // 功能卡：原因+开关引导（可禁用）
    data class RecoverableError(val e: TriLinkError) : UiState<Nothing>   // 错误面板：文案+重试/替代动作
    data class FatalError(val e: TriLinkError) : UiState<Nothing>         // 全屏：不可继续，仅重装/反馈引导
}
```

规则：
- **功能级失败用功能卡，不阻断整页**（蓝牙没权限不影响 Wi-Fi tab）。
- `InlineBanner/InlineBadge/InlineFieldError` 是 Content 内的附属状态，不替换 Content。
- 每个组件必须有无障碍语义（状态角色 + 动作描述）。
- 恢复动作执行后必须回到 Loading 或 Content，禁止停留在错误态假死。

## 5. NFC 写入状态机（P5 实现依据）

```
Idle → Editing(实时容量预检) → Confirming(擦除/格式化必须二次确认)
     → WaitingForTag(可取消) → Writing(锁定导航, Live Updates)
     → Verifying(回读比对) → Success
任意阶段 → Failed(code)：
  Writing/Verifying + TagLost → NFC_TAG_LOST(payload 保留, 一键重试回 WaitingForTag)
  WaitingForTag 超时(默认 30s 可取消) → 回 Editing(不报错)
  容量/只读/非 NDEF → 对应 code，回 Editing 或标签卡
```

- Writing 阶段预测式返回手势 → 拦截 + "写入中，确认放弃？"对话框。
- 进程死亡：payload 经 SavedStateHandle 恢复，状态回 Editing（不自动续写）。
- 写入超时阈值默认 5s（真机标定后回填 devlog）。

## 6. 日志与测试要求

- 本地日志：`TriLinkError.code + domain + debugDetail + 时间戳`，环形文件上限 1MB，可随 SAF 导出；**不含 MAC/UID 明文**（哈希后 8 位）。
- 单测：每个 code 的映射至少 1 例（构造平台异常 → 断言 code/action）；状态机全路径覆盖。
- UI：状态组件 Compose Preview 全集 + 快照测试（P1 建立）。
- 契约变更：新增/修改行必须与代码同 commit，devlog 登记。