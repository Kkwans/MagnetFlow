<div align="center">

# MagnetFlow

**A native Android magnet search and media streaming app built with Kotlin and Jetpack Compose.**

Built-in multi-source search, embedded BitTorrent engine, dual video players, and adaptive tablet split workspaces — ready to install and use.

[v1.0.0-rc.4 Prerelease](https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.4) · [Download APK](https://github.com/Kkwans/MagnetFlow/releases/download/v1.0.0-rc.4/MagnetFlow-v1.0.0-rc.4-arm64-x86_64.apk) · [Quick Start](#quick-start) · [Build from Source](#build-from-source) · [简体中文](README.md)

</div>

## Screenshots

| Search Results (Dark) | Magnet Detail & File Tree | Settings (Light) |
| --- | --- | --- |
| <img src="docs/images/phone-search.png" alt="Search Results" width="240"> | <img src="docs/images/phone-detail.png" alt="Magnet Detail" width="240"> | <img src="docs/images/phone-settings-light.png" alt="Settings" width="240"> |

| Tablet Landscape · Collapsible Sidebar + Live Search + Embedded Detail |
| --- |
| ![Tablet split workspace](docs/images/tablet-split-workspace.png) |

> Screenshots were captured on an Android 15 emulator (`1080×2400` phone and `2560×1600 @ 360dpi` tablet) using public sample queries.

## Features

- **Concurrent Multi-Source Search (V3 Engine)**: Ships with **45** cleaned built-in sources (**CN Direct: 32** / **Proxy Required: 13**), featuring 3-stage JS obfuscation unwrapping (`Base64.decode` / `decodeURIComponent(window.atob(...))`), `HtmlCleaner + standard XPath`, two-hop detail extraction, anti-jump streaming append, and infinite pagination.
- **Metadata Orchestration & Ad Filtering**: Four-tier resolution pipeline (Room cache → BT engine → public preview API → optional custom cloud), viewport scroll-idle lazy enrichment (300ms debounce), and a three-layer deterministic ad file filter with single-file restore.
- **Embedded BT Engine & HTTP 206 Streaming**: Integrates `jlibtorrent-android` with a local Ktor CIO HTTP 206 range proxy, selective file downloads, foreground service persistence, pause/resume controls, and optional remote TorrServer support.
- **Dual Video Players & Image Viewer**: Abstracts `libmpv` (compatibility-first) and `Media3 ExoPlayer` (battery-first) with landscape fullscreen, screen lock, upward-anchored frosted speed menu, track/subtitle sheets, intro skipping, 16-frame progressive preview strips, and floating episode drawer. The image viewer uses dual-layer crossfade blurred backdrops and gesture zoom with gallery save.
- **Restrained Visual & Material System**: 4 theme skins (`Darkroom`, `OLED`, `Editorial`, `Sage`) × 3 Haze 2.0 glass tiers (`Liquid`, `Soft`, `Solid`), Android 15 `enableEdgeToEdge()` immersion, and `20dp` dual-axis optical alignment.
- **Adaptive Tablet Workspaces**: Keeps the floating frosted bottom bar on phones (`< 600dp`), switches to an `80dp` side navigation rail on medium tablets (`600–839dp`), and unlocks a collapsible `232dp` sidebar, 2-column sources grid, bounded `520dp` modal sheets, and a resizable master-detail split workspace with magnetic snap anchors on `≥ 840dp` screens.
- **In-App Updater**: Checks both stable and prerelease channels on GitHub Releases using SemVer ordering, downloads via proxy-aware OkHttp with live progress/speed/cancel, verifies package identity and versionCode against downgrades, and installs via a non-exported `FileProvider`.

## Quick Start

### 1. Install the APK

Download `MagnetFlow-v1.0.0-rc.4-arm64-x86_64.apk` from the [v1.0.0-rc.4 prerelease](https://github.com/Kkwans/MagnetFlow/releases/tag/v1.0.0-rc.4).

- **Requirements**: Android **14 (API 34)+**; universal package includes **`arm64-v8a`** and **`x86_64`**.
- **Works out of the box**: All 45 sources are seeded on first launch. If you are connecting without a proxy from mainland China, use **Sources → 仅开国内直连** for faster results.

<details>
<summary>How to verify the APK checksum</summary>

Download the matching `.sha256` file from the release page and compare it against:

```powershell
Get-FileHash -Algorithm SHA256 -LiteralPath "MagnetFlow-v1.0.0-rc.4-arm64-x86_64.apk"
```

</details>

### 2. Proxy Settings (Optional)

To query `Proxy Required` international sources or speed up GitHub update downloads, open **Settings → 网络代理**, enable the switch, and enter your HTTP or SOCKS5 endpoint (for example `127.0.0.1:7890`).

### 3. In-App Updates

Open **Settings → 检查更新** to check for new versions, pick between stable and prerelease channels when both exist, review release notes, download with live progress, and launch the system installer directly from the frosted sheet.

> **Signing note**: `v1.0.0-rc.1` is signed with a local debug keystore for early device acceptance testing. Upgrading later to a release-signed build will require uninstalling the debug-signed package first.

## Documentation & Architecture

MagnetFlow is organized into 18 Gradle modules (`:app`, 9 `:core:*`, 8 `:feature:*`):

| Document | Description |
| --- | --- |
| [00 · Roadmap](docs/00_README_AND_ROADMAP.md) | Scope, milestones, and design principles |
| [01 · Architecture & Deps](docs/01_ARCHITECTURE_AND_DEPS.md) | Module boundaries, data flow, and dependency matrix |
| [02 · Data Layer](docs/02_DATA_LAYER.md) | Room schema, DataStore preferences, and built-in seeding |
| [03 · Core Engines](docs/03_CORE_ENGINES.md) | Search parsers, metadata tiers, ad filtering, BT, and players |
| [04 · UI Design & Tokens](docs/04_UI_DESIGN_AND_TOKENS.md) | Skins, Haze glass materials, typography, and motion |
| [05 · Task Plan](docs/05_ANTIGRAVITY_TASK_PLAN.md) | Phased delivery checklist and test gates |
| [Interactive Prototype](docs/prototype/MagnetFlow_UI_Prototype.html) | v8 visual and interaction reference |
| [Releases](https://github.com/Kkwans/MagnetFlow/releases) | Published APKs and checksums |

## Build from Source

Requirements: **JDK 17** and **Android SDK** (`compileSdk 37` / `buildTools 36.0.0`).

```powershell
git clone https://github.com/Kkwans/MagnetFlow.git
cd MagnetFlow
.\gradlew.bat assembleDebug testDebugUnitTest
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Pushing a `v*` tag triggers [release.yml](.github/workflows/release.yml) to run unit tests, assemble the APK, and publish a GitHub Release automatically.

## License & Credits

Released under the [MIT License](LICENSE). MagnetFlow is a general-purpose search parser, metadata viewer, and media player; it does not host, store, or distribute copyrighted content.

Built with [jlibtorrent](https://github.com/frostwire/frostwire-jlibtorrent), [libmpv](https://github.com/jarnedemeulemeester/libmpv-android), AndroidX Media3, [Haze](https://github.com/chrisbanes/haze), [Ktor](https://ktor.io/), [Coil](https://coil-kt.github.io/coil/), [Telephoto](https://github.com/saket/telephoto), and [JsoupXpath](https://github.com/zhegexiaohuozi/JsoupXpath).
