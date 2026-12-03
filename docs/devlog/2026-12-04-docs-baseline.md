# 2026-12-04 文档基线建立（Phase 0 前置）

## 元信息
- 日期：2026-12-04｜Phase：P0 前置（文档基线）｜参与者：Jayden + AI（包包）
- 关联 commit：见 git log（本篇与文档同 commit）

## 本次做了什么
- 建立仓库 `trilink/`，初始化 git。
- 完成需求调研与事实核验（3 个用户指定参考项目 + 6 个补充项目 + 14 项官方文档，见 `docs/references.md`）。
- 产出文档体系：
  - `AI_RULES.md`：版本锁定表（R1）、架构边界（R2）、禁用 API 与豁免（R3）、UI 规范（R4）、流程与门禁（R6/R7）、反幻觉条款（R8）。
  - `spec.md`：Phase 0–7 分步实施规划（任务/验收/测试/风险）。
  - `docs/development-doc.md`：架构决策（Rust 协议层 + Kotlin 平台层）、三模块设计、权限矩阵、M3 Expressive/CJK/Live Updates/可打断动画规范、构建发布。
  - `docs/error-contract.md`：37 个错误码 → UiState → 文案 → 恢复动作；NFC 写入状态机。
  - `docs/references.md`、devlog 模板、`AGENTS.md` 指针、`.gitignore`。
- 关键架构决策：射频 I/O 留 Kotlin（NDK 无官方射频 API），Rust 承担解析/计算/NDEF/存储；UniFFI 0.32 生成绑定；btleplug（≥0.10.0 已支持 Android）评估后 v1 不采用。

## 验证
- 门禁：本次纯文档，无代码门禁适用；文档内部一致性由独立子代理复核（结论见下方追加记录）。
- 事实核验：全部版本/行为类论断附官方来源（references.md）。

## 遗留问题
| 问题 | 影响 | 归属 Phase | 计划 |
| --- | --- | --- | --- |
| R1.2 待锁定版本（Gradle/cargo-ndk/coroutines/JNA/rusqlite 等） | P0 无法开工前需回填 | P0 | 首日核验官方兼容表后回填 R1 |
| 三个用户指定 GitHub 仓库 README 未直接抓取（robots 限制） | 架构借鉴描述基于公开生态资料 | P0/P2 | 引入依赖时以 Maven 源码/官方文档再核验 |
| git 提交身份为占位（Jayden <jayden@localhost>） | 后续推远端需改真实身份 | P0 | `git config user.email` 更新 |
| 许可证未定 | 发布阻塞项 | P7 | 建议 Apache-2.0（与 Rust 生态一致），待用户确认 |
| 品牌 seed 色未定稿 | P1 主题落地 | P1 | 设计定稿 |
| `ScanResult.informationElements` 可用性未核验 | IE 解析范围 | P3 | 查官方 API 文档后决定 |

## 事实核验记录（要点）
- AGP 9.0.1 内置 Kotlin、NDK 默认 28.2.13676358：developer.android.com/build/releases/agp-9-0-0-release-notes
- Compose BOM 2026.11.01（material3 1.5.0，需 compileSdk 37.1 + Kotlin ≥2.2）：Compose Nov '26 官方博客
- minor SDK DSL：developer.android.com/about/versions/16/qpr2/setup-sdk
- Live Updates 资格清单：developer.android.com/develop/ui/views/notifications/live-update
- Wi-Fi 扫描全版本需 FINE_LOCATION：developer.android.com/develop/connectivity/wifi/wifi-permissions
- 16KB（NDK r28+ 默认）：developer.android.com/guide/practices/page-sizes
- btleplug ≥0.10.0 支持 Android：crates.io/crates/btleplug
- Nav3 1.2.2 stable / Rust 1.100.1 / Kotlin 2.4.20 / UniFFI 0.32.2：见 references.md

## 下一步
- 启动 P0：Gradle 骨架 + Rust workspace + UniFFI hello world + CI；回填 R1.2。