# TriLink

**Android 无线设备透视工具**：查看蓝牙（BLE / 已配对 / 已连接）、Wi-Fi（当前连接 + 周边 AP）、NFC 标签信息，并支持 NFC 标签的 NDEF 写入与擦除。

- 上层：Kotlin + Jetpack Compose（Material 3 Expressive，莫奈动态取色，Live Updates，可打断动画）
- 底层：Rust（协议解析 / 信道计算 / NDEF 编解码 / 本地存储），经 UniFFI 生成 Kotlin 绑定
- 隐私：无 `INTERNET` 权限，数据只存本机

> 当前状态：**文档基线已建立，代码未开始（Phase 0 待启动）**。所有开发必须遵循 `AI_RULES.md` 与 `spec.md`。

## 文档导航

| 文件 | 用途 |
| --- | --- |
| `AI_RULES.md` | 项目硬规则（唯一事实源）：版本锁定、禁用 API、架构边界、流程门禁。**任何开发前先读** |
| `spec.md` | 分阶段实施规划（Phase 0–7），每阶段任务 / 验收 / 测试 |
| `docs/development-doc.md` | 主开发文档：架构、模块设计、权限矩阵、UI 规范、构建发布 |
| `docs/error-contract.md` | 错误处理契约：错误码 → UI 状态 → 用户文案 → 恢复动作 |
| `docs/references.md` | 参考项目与官方文档（含核验状态） |
| `docs/devlog/` | 开发日志（每次开发必写）+ 模板 |
| `AGENTS.md` | AI 助手入口指针，指向 `AI_RULES.md` |

## 仓库结构（规划，随 Phase 落地）

```
trilink/
├── AI_RULES.md / AGENTS.md / spec.md / README.md
├── docs/                    # 开发文档、错误契约、参考、devlog
├── app/                     # Kotlin：Compose UI + 平台适配器（BLE/WiFi/NFC）
├── core-rust/               # Rust workspace（UniFFI 导出）
│   ├── trilink-core/        # 领域模型、错误契约、状态机
│   ├── trilink-radio/       # BLE 广播解析、Wi-Fi 信道计算、OUI 查询
│   ├── trilink-ndef/        # NDEF 编解码、容量计算
│   └── trilink-store/       # SQLite 历史/收藏
├── gradle/libs.versions.toml  # 版本目录（与 AI_RULES R1 表同步）
└── rust-toolchain.toml      # Rust 工具链锁定
```

## 快速开始

Phase 0 完成后在此补充构建命令。预期流程：`rustup` 按 `rust-toolchain.toml` 安装工具链 → `cargo-ndk` 编译 `.so` → Gradle `assembleDebug`。

## 许可

待定（见 devlog 遗留问题）。参考项目许可证见 `docs/references.md`，注意 WiFiAnalyzer 为 GPLv3，**只参考思路，不复制代码**。