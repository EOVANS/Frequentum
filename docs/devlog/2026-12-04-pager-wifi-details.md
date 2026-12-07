# 2026-12-04 导航滑动与 Wi-Fi 详情

## 范围

- Phase 7 交互调优，含本次要求的 Phase 3 Wi-Fi 信息字段。

## 改动

- Tab 改用 HorizontalPager。页面手势和底栏拖动共用滚动状态，底栏按槽宽换算位移和松手速度，指示器在绘制时读取 Pager 位置。常规页面过渡使用无过冲弹簧，预测式返回线性跟随系统手势进度。
- 只为打开过的详情标记匹配的共享标题。蓝牙附近设备按地址合并并按 150ms 发布，排序在后台执行。NFC 用一次生命周期绑定替代重复 reader-mode 启用，Wi-Fi 将设备和网络初始化读取移到 IO，并避免每次切回重复发起扫描。
- 当前连接卡显示 RSSI、连接速率、实际安全类型、本机 MAC、接入点 BSSID、IPv4、IPv6、Wi-Fi 标准和频率。IP 地址按相同 Network 的 LinkProperties 合并，优先使用系统默认网络对应的 Wi-Fi。设备信息卡显示系统设备名、品牌，以及系统提供的整机 SoC 和基带固件版本。未公开的通讯芯片与基带型号显示为不可读。
- 独立复核覆盖拖动换算、RTL、API 级别、位置权限、网络快照和 BLE 发布，发现的问题已处理。Android 10 的 SSID 脱敏值沿用系统约定常量，本机 MAC 仅读取用于当前连接卡片。

## 依据

- [Compose Pager](https://developer.android.com/develop/ui/compose/layouts/pager)
- [Nav3 转场](https://developer.android.com/guide/navigation/navigation-3/recipes/animations)
- [Android WifiInfo](https://developer.android.com/reference/android/net/wifi/WifiInfo)
- [Android NetworkCallback](https://developer.android.com/reference/android/net/ConnectivityManager.NetworkCallback)
- [Android Build](https://developer.android.com/reference/android/os/Build)
