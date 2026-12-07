# 2026-12-07 Tab 滑块吸附衔接

## 元信息

- 日期：2026-12-07｜Phase：P7｜参与者：Codex

## 本次做了什么

- Tab 栏拖动松手后，以当前页的分数位置作为动画起点，在同一滚动范围内用弹簧逐帧吸附到目标按钮。
- 轻放以最近按钮为目标，快速松手的方向影响目标选择。内容区滑动仍使用 Pager 自身的吸附机制。
- 官方依据：[PagerState 的自定义滚动与目标页](https://developer.android.com/reference/kotlin/androidx/compose/foundation/pager/PagerState)。

## 验证

- 子代理静态复核位移单位、RTL 方向、目标边界与动画取消。APK 构建成功并覆盖安装到手机。
- 未运行测试或完整质量门禁，未提交。

## 遗留问题

- 真机动画观感留待用户确认。

## 下一步

- 从 Wi-Fi 和 NFC 按钮之间松手，观察双向吸附过程。
