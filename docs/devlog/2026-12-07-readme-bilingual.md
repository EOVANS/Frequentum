# 2026-12-07 README 中英双语与应用图标

## 元信息
- 日期：2026-12-07｜Phase：P7（文档/发布打磨）｜参与者：Jayden + AI

## 本次做了什么
- `README.md` 顶部新增居中的应用图标（`docs/assets/frequentum-icon.png`），标题与语言切换行居中。
- 新增 `README.en.md`，完整英文翻译；中英文版顶部互链，支持切换。
- 图标按 adaptive icon 矢量源（`ic_frequentum_launcher_foreground.xml` + `launcher_colors.xml`）重绘并渲染为 512×512 PNG，四角透明。
- 仓库结构说明补充 `README.en.md`。

## 验证
- 图标：512×512，四角 alpha=0；背景 `#07543A`，笔画 `#E2FFC0` / `#A8F5AE`，与 launcher 矢量源一致。
- 链接：`README.md` ↔ `README.en.md` 相对路径均存在。
- 门禁：纯文档与图片资产改动，未涉及代码；R7 构建门禁不适用，未运行。
- 子代理复核：未执行（文档改动）。

## 遗留问题
| 问题 | 影响 | 归属 Phase | 计划 |
| --- | --- | --- | --- |
| `docs/` 开发文档仍为中文 | 海外贡献者阅读受限 | P7 | 按需翻译开发文档 |

## 下一步
- 继续准备 v1.0.0 发布：等待原签名密钥恢复后构建签名 APK。
