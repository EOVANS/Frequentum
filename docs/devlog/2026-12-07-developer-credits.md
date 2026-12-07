# 2026-12-07 关于页长按入口与开发人员

## 元信息

- 日期：2026-12-07｜Phase：P7｜参与者：Codex

## 本次做了什么

- 「关于」的应用图标长按时提供一次系统触觉反馈，打开开发人员页；无障碍长按使用同一入口。
- 参考 INTENT 的头像与团队卡片布局。保留 Jayden 的头像及开发大王称号，团队卡片仅包含 Sol、Qwen 4.0 Max、Deepseek 4.1Flash。
- 沿用应用原生 Activity 返回机制，新增中文和英文资源。触觉反馈参考 [Compose 长按指南](https://developer.android.com/develop/ui/compose/touch-input/pointer-input/tap-and-press)。

## 验证

- 子代理静态复核确认名单和入口，随后将公司名也纳入字符串资源。APK 构建成功并覆盖安装，仍有原先的 Wi-Fi 未使用表达式警告。
- 按用户此前要求未执行测试和完整门禁，未提交。

## 遗留问题

- 真机长按手势与设备的触觉反馈待用户体验。

## 下一步

- 在设置 → 关于长按图标。
