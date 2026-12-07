<p align="center">
  <img src="docs/assets/frequentum-icon.png" width="128" height="128" alt="Frequentum app icon">
</p>

<h1 align="center">Frequentum</h1>

<p align="center">
  <a href="README.md">简体中文</a> · <strong>English</strong>
</p>

**Android wireless device inspector**: inspect Bluetooth (BLE / paired / connected), Wi-Fi (current connection + nearby access points), and NFC tag information, and write or erase NDEF records on NFC tags.

- App layer: Kotlin + Jetpack Compose (Material 3 Expressive, Monet dynamic color, Live Updates, interruptible animations)
- Core: Rust (protocol parsing / channel math / NDEF codec / local storage), exposed to Kotlin through UniFFI-generated bindings
- Privacy: no `INTERNET` permission; all data stays on the device

> Status: **P1–P6 features are implemented (design system, Bluetooth, Wi-Fi, NFC read/write/erase, Rust SQLite history and SAF export). Local gates are green (assembleDebug / lint / unit tests / ktlint / Rust clippy+test / 16 KB alignment / no INTERNET). Real-device matrix and P7 polish are still pending.** See `docs/devlog/2026-12-04-p1-p6-feature-complete.md`. All development follows `AI_RULES.md` and `spec.md` (project docs are currently in Chinese).

## Documentation

| File | Purpose |
| --- | --- |
| `AI_RULES.md` | Hard project rules (single source of truth): pinned versions, banned APIs, architecture boundaries, quality gates. **Read before any development work** |
| `spec.md` | Phased plan (Phase 0–7) with tasks / acceptance criteria / tests per phase |
| `docs/development-doc.md` | Main development doc: architecture, module design, permission matrix, UI guidelines, build & release |
| `docs/error-contract.md` | Error handling contract: error code → UI state → user-facing copy → recovery action |
| `docs/references.md` | Reference projects and official documentation (with verification status) |
| `docs/devlog/` | Development logs (one per session) + template |
| `AGENTS.md` | Entry point for AI assistants, pointing to `AI_RULES.md` |

## Repository layout (planned, lands with each Phase)

```
trilink/
├── AI_RULES.md / AGENTS.md / spec.md / README.md / README.en.md
├── docs/                    # development docs, error contract, references, devlogs
├── app/                     # Kotlin: Compose UI + platform adapters (BLE/Wi-Fi/NFC)
├── core-rust/               # Rust workspace (UniFFI exports)
│   ├── trilink-core/        # domain models, error contract, state machines
│   ├── trilink-radio/       # BLE advertising parsing, Wi-Fi channel math, OUI lookup
│   ├── trilink-ndef/        # NDEF codec, capacity calculation
│   └── trilink-store/       # SQLite history / favorites
├── gradle/libs.versions.toml  # Version catalog (kept in sync with AI_RULES R1)
└── rust-toolchain.toml      # Pinned Rust toolchain
```

## Getting started

Prerequisites: JDK 21, Android SDK `platforms;android-37.1` + `build-tools;36.0.0`, NDK `28.2.13676358`, Rust 1.100.1 (`rust-toolchain.toml` installs it on the first cargo command).

```bash
cp local.properties.example local.properties   # set sdk.dir
./gradlew assembleDebug                        # output: app/build/outputs/apk/debug/app-debug.apk
```

- Rust checks: `cd core-rust && cargo test`
- NDK resolution order: `ANDROID_NDK_HOME` → `sdk.dir/ndk/28.2.13676358` in `local.properties` → `ANDROID_HOME/ndk/28.2.13676358`
- Gradle tasks `cargoHostBuild` → `generateUniffiBindings` → `cargoNdkDebug` are wired into `preBuild`; no manual binding generation is needed.

## License

TBD (see the open issue in the devlog). Reference projects and their licenses are listed in `docs/references.md`; note that WiFiAnalyzer is GPLv3 — **use it for ideas only, never copy code**.
