<p align="center">
  <img src="docs/assets/frequentum-icon.png" width="120" height="120" alt="Frequentum 应用图标">
</p>

<h1 align="center">Frequentum</h1>

<p align="center"><strong>简体中文</strong> · <a href="README.en.md">English</a></p>

Frequentum 是一个 Android 无线工具，用来查看附近的蓝牙设备、Wi‑Fi 接入点和 NFC 标签。

- **蓝牙** · 手动扫描附近设备，查看已连接和已配对的设备，以及信号强度、广播数据和部分耳机的主控芯片资料。
- **Wi‑Fi** · 查看当前连接和周边接入点的信号、频段、信道与安全类型。
- **NFC** · 读取标签，写入或擦除 NDEF 记录。

扫描结果和历史记录保存在设备上。应用不申请联网权限。

## 下载

从 [GitHub Releases](https://github.com/EOVANS/frequentum/releases/latest) 下载 APK。支持 Android 10 及以上版本。

1.0 更换了签名，无法覆盖安装旧版 Beta。请先导出需要保留的数据，再卸载 Beta 并安装 1.0。

## 从源码构建

准备 JDK 21、Android SDK 37.1、Build Tools 36.0.0、NDK 28.2.13676358、Rust 1.100.1 和 `cargo-ndk`。在 `local.properties` 中配置 `sdk.dir`，然后运行 `./gradlew assembleDebug`。Windows 上使用 `.\gradlew.bat assembleDebug`。

界面由 Kotlin 和 Jetpack Compose 编写，协议解析和本地存储由 Rust 实现。

## 许可

Frequentum 采用 [MIT 许可证](LICENSE)。主要第三方组件的许可可在应用的「设置 → Open Source Licenses」中查看。
