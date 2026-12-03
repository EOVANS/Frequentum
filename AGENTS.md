# AGENTS

本仓库的 AI 助手入口。

1. 先读 `AI_RULES.md`（唯一硬规则），再读 `spec.md` 当前 Phase 与 `docs/error-contract.md`。
2. 每次开发会话必须产出 devlog（`docs/devlog/`）与至少一个 commit。
3. 冲突时按 `AI_RULES.md` 顶部优先级处理：规则 > 当轮指令 > 模型先验；无法判断时停止并询问。
