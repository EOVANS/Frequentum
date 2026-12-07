# 2026-12-04 蓝牙电量与芯片规格

## 本次做了什么

- 蓝牙详情可主动读取标准 BLE Battery Service。一次读取结束、取消或超时后关闭 GATT 连接。经典蓝牙及使用私有电量协议的设备无通用读取路径。
- 增加离线芯片规格入口。用户选择已确认的型号，规格卡区分芯片厂商与设备地址前缀厂商。初版收录 nRF52832 与 nRF52840，缺少来源的字段显示为暂无信息。
- 使用经校验的镜像补齐 SDK 37.1、NDK r28c、Rust 与 cargo-ndk，工具缓存保存在本机。

## 验证

- 蓝牙平台层使用本机 SDK 做了隔离编译，既有的三项设备合并测试通过。
- 最终 APK 与真机电量读取尚待验证。

## 资料

- [Android BluetoothGatt](https://developer.android.com/reference/android/bluetooth/BluetoothGatt)
- [Nordic nRF52832](https://www.nordicsemi.com/Products/nRF52832)
- [Nordic nRF52840 规格](https://infocenter.nordicsemi.com/pdf/nRF52840_PS_v1.0.pdf)
