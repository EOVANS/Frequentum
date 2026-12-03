# 2026-12-04 App 名称改为 Frequentum

## 元信息
- 日期：2026-12-04｜Phase：P0｜参与者：Jayden + AI

## 本次做了什么
- 用户可见名称由 TriLink 改为 **Frequentum**：`app_name`、`p0_title`。
- Gradle `rootProject.name` 同步改为 `Frequentum`。
- 内部标识保持不变：`applicationId` / 包名仍为 `com.trilink.app`，Rust crate、Kotlin 类型名与既有文档中的工程代号不变，避免无必要的全仓重命名。

## 验证
- `./gradlew assembleDebug lintDebug`：通过，lint 无 issue。
- `aapt2 dump badging`：`application-label:'Frequentum'`。

## 遗留问题
- 无新增；P0 真机与远端 CI 验收仍待执行。

## 下一步
- 继续 P1 或先完成真机/CI 验收。
