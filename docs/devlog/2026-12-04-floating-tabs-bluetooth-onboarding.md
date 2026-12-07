# 2026-12-04 悬浮导航、首次引导与蓝牙详情

## 元信息

- 日期：2026-12-04｜Phase：P1、P2、P7｜范围：按本次需求补齐已落地页面的交互、蓝牙详情和 P7 的导航回归项。

## 本次做了什么

- 蓝牙、Wi-Fi 和 NFC 主入口改用悬浮胶囊导航。顶部标题区跟随状态栏和刘海安全区，底边渐隐。列表、详情和设置在固定标题下滚动，并避让输入法与系统导航区。
- 将附件的分段按压规则用于蓝牙和 Wi-Fi 列表。内侧圆角从 4dp 扩到 16dp，首尾外侧固定 16dp，单条组保持固定形状。按下和释放使用 Material 3 Expressive 的快、常规空间弹簧。
- 接入锁定版本的 Navigation 3。设置和设备详情成为独立目的地，列表标题与详情标题共享过渡。前进、普通返回、左右边缘预测式返回分别配置过渡。主 Tab 横向切换并保留各自的列表位置。
- 第一次启动显示功能和本地数据说明，完成状态保存在本机。旧版安装升级后也会显示一次。进入功能页后沿用对应的系统权限流程。
- 蓝牙详情显示设备上报名称和不同的系统别名，沿用离线地址前缀厂商表，仅在可确认的公开地址上查询。通过 A2DP、Headset 和 LE Audio profile proxy 获取连接状态，并在公开 API 能确认时显示音频传输状态。LE Audio 通过 API 33 起公开的 profile ID 读取连接状态。

## 验证

- 使用本机 Android 37.0 公开 SDK 与缓存的 Kotlin、AndroidX 编译蓝牙适配器、ViewModel 和设置存储。隔离检查用占位类型替代项目容器与生成的 UniFFI 接口。三项蓝牙状态合并 JUnit 回归测试通过。
- 已改 Kotlin 源文件语法检查通过。中英文字符串键一致，diff 空白检查通过，manifest 无 INTERNET 权限。
- 完整 Gradle 门禁尚未通过。在线解析未完成，离线构建在根项目配置阶段报告 AGP 和 Kotlin 的传递依赖未缓存。当前机器缺少锁定的 API 37.1 SDK、NDK 和 Rust 工具链，ktlint 分发包下载也超时。本轮保留工作区改动，未提交。
- 独立复核检查了 Nav3 API、离场页面生命周期、蓝牙权限和信息来源，已处理快速切换后的点击、扫描回调线程、LE Audio API 级别以及别名清除时的合并问题。

## 遗留问题

| 问题 | 影响 | 归属 Phase | 计划 |
| --- | --- | --- | --- |
| 已协商的编解码器和实际码率 | Android 在项目锁定的 SDK 范围内没有向普通应用提供可靠读取方式。页面显示系统接口不可读取。 | P2 | SDK 升级时重新评估 HFP 的 API 37.2 接口。 |
| APK、手势和耳机真机验证 | 尚未验证双边预测式返回的取消、系统减少动画、刘海与横屏安全区，及不同耳机的实时状态更新。 | P7 | 在具备锁定工具链的环境跑完整门禁，再执行真机矩阵。 |

## 依据

- [Nav3 转场](https://developer.android.com/guide/navigation/navigation-3/recipes/animations)
- [BluetoothDevice 设备名称与别名](https://developer.android.com/reference/android/bluetooth/BluetoothDevice)
- [BluetoothA2dp 公开 API](https://developer.android.com/reference/android/bluetooth/BluetoothA2dp)
- [AOSP 的 A2DP codec 状态接口](https://android.googlesource.com/platform/packages/modules/Bluetooth/+/refs/heads/main/framework/java/android/bluetooth/BluetoothA2dp.java)
- [BluetoothHeadset 通话 API](https://developer.android.com/reference/android/bluetooth/BluetoothHeadset)
- [BluetoothLeAudio 公开 API](https://developer.android.com/reference/android/bluetooth/BluetoothLeAudio)
