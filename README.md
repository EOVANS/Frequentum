<p align="center">
  <img src="docs/assets/frequentum-icon.png" width="128" height="128" alt="Frequentum 应用图标">
</p>

<h1 align="center">Frequentum</h1>

<p align="center">
  <strong>简体中文</strong> · <a href="README.en.md">English</a>
</p>

**Android 无线设备透视工具**：查看蓝牙（BLE / 已配对 / 已连接）、Wi-Fi（当前连接 + 周边 AP）、NFC 标签信息，并支持 NFC 标签的 NDEF 写入与擦除。

- 上层：Kotlin + Jetpack Compose（Material 3 Expressive，莫奈动态取色，Live Updates，可打断动画）
- 底层：Rust（协议解析 / 信道计算 / NDEF 编解码 / 本地存储），经 UniFFI 生成 Kotlin 绑定
- 隐私：无 `INTERNET` 权限，数据只存本机

> 当前状态：**P1–P6 功能已落地（设计系统、蓝牙、Wi-Fi、NFC 读/写/擦除、Rust SQLite 历史与 SAF 导出），本地门禁全绿（assembleDebug / lint / 单测 / ktlint / Rust clippy+test / 16KB / 无 INTERNET），待真机矩阵与 P7 打磨验收**。详见 `docs/devlog/2026-12-04-p1-p6-feature-complete.md`。所有开发必须遵循 `AI_RULES.md` 与 `spec.md`。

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
├── AI_RULES.md / AGENTS.md / spec.md / README.md / README.en.md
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

前置：JDK 21、Android SDK `platforms;android-37.1` + `build-tools;36.0.0`、NDK `28.2.13676358`、Rust 1.100.1（`rust-toolchain.toml` 会在首次 cargo 命令时安装）。

```bash
cp local.properties.example local.properties   # 填入 sdk.dir
./gradlew assembleDebug                        # 产物：app/build/outputs/apk/debug/app-debug.apk
```

- Rust 侧独立验证：`cd core-rust && cargo test`
- NDK 路径解析顺序：`ANDROID_NDK_HOME` → `local.properties` 的 `sdk.dir/ndk/28.2.13676358` → `ANDROID_HOME/ndk/28.2.13676358`
- Gradle 任务 `cargoHostBuild` → `generateUniffiBindings` → `cargoNdkDebug` 已接入 `preBuild`，无需手动生成绑定。

## 许可

待定（见 devlog 遗留问题）。参考项目许可证见 `docs/references.md`，注意 WiFiAnalyzer 为 GPLv3，**只参考思路，不复制代码**。