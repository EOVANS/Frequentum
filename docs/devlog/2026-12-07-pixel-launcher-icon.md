# 2026-12-07 Google Pixel 桌面图标

## 元信息

- 日期：2026-12-07｜Phase：P7｜参与者：Codex

## 本次做了什么

- 增加浅绿底、深绿 F 与无线信号图形的自适应图标，包含单色主题层。
- 通过 Android 的厂商与型号字段识别 Google Pixel。两个启动器别名指向同一个 HomeActivity，保留原 MainActivity 组件名作为默认入口。Android 13 起原子切换，旧版本先启用选中的别名。
- 设置 → 关于按相同设备判断加载相同自适应图标资源，以系统 Drawable 绘制；桌面主题着色仍由启动器决定。
- 官方依据：[Activity alias](https://developer.android.com/guide/topics/manifest/activity-alias-element) · [PackageManager](https://developer.android.com/reference/android/content/pm/PackageManager#setComponentEnabledSettings(java.util.List))。

## 验证

- 子代理静态复核通过。APK 构建成功并覆盖安装到 OPPO PLJ110，按识别规则应使用默认图标。
- 按用户此前要求未运行测试。完整质量门禁未执行，未提交。

## 遗留问题

| 问题 | 影响 | 归属 Phase | 计划 |
| --- | --- | --- | --- |
| Pixel 真机显示待确认 | 首次打开后由启动器刷新图标，旧桌面快捷方式可能需要重新添加 | P7 | 在 Pixel 上确认 |

## 下一步

- 在 Google Pixel 上打开应用一次，再查看启动器图标。
