<div align="center">

<img src="app/src/main/res/play_store_512.png" width="120" alt="Detour icon" />

# Detour

**A maintained, bug-fixed fork of LinkSheet — Android's smart link chooser & domain router.**

[![GitHub Release](https://img.shields.io/github/v/release/Shariqtechie/Detour?style=flat-square&label=release&color=3DDC84)](https://github.com/Shariqtechie/Detour/releases/latest)
[![GitHub Downloads](https://img.shields.io/github/downloads/Shariqtechie/Detour/total?style=flat-square&label=downloads&color=3DDC84)](https://github.com/Shariqtechie/Detour/releases)
[![License: LPL + GPL-3.0](https://img.shields.io/badge/license-LPL%20%2B%20GPL--3.0-blue?style=flat-square)](#credits--license)
[![Platform: Android](https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white)](https://github.com/Shariqtechie/Detour)

[Features](#core-features) • [What's Different](#whats-new-in-detour) • [Download](#download--install) • [Build](#building-from-source) • [Credits](#credits--license)

</div>

---

## What is Detour?

Detour brings back the link handling Android had before version 12: when you tap a link, **you choose which app opens it** instead of letting the system decide.

It is a **maintained fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet) by 1fexd** and is not affiliated with it. Detour installs **side-by-side with LinkSheet** under its own application ID (`io.github.shariqtechie.detour`), so you can try it without replacing the original.

- **No ads.**
- **No telemetry and no data-collection prompt on first install** — usage metrics are off by default.
- Versioned, signed releases with notes taken from the [changelog](CHANGELOG.md).

## What's New in Detour

- **Domain rules** — Route `example.com` (the domain and its subdomains) or `*.example.com` (subdomains only) to a chosen app. Exact "Always" app choices still take priority.
- **Preferred download manager & smarter detection** — Instant file-extension detection, a fast header check (`HEAD` / ranged `GET`, with a 2 s budget when enabled), and direct handoff to download managers such as 1DM, ADM, AB DM, and FDM.
- **Hidden apps** — Hide apps from the bottom sheet with All / Installed / System filters, without losing saved defaults.
- **Shizuku manager picker** — Choose which Shizuku manager app to use when multiple are installed.
- **Built-in manual updater** — Check for updates in Settings → About, with SHA-256 verification of the downloaded APK. F-Droid builds can disable it with `-PselfUpdate=false`.
- **Grid layout selection fix** — The correct app is selected in grid layout when private-browsing entries are present.

## Core Features

| Feature | Details |
|---|---|
| **Smart bottom sheet** | Pick the app that opens a link, with single-tap, optional grid layout, and optional package names. |
| **Redirect handling** | Follow redirects, including shortened links, with automatic/manual modes and a local cache. |
| **ClearURLs** | Remove tracking parameters from links. *(Experimental)* |
| **LibRedirect** | Redirect supported sites to privacy-friendly frontends. *(Experimental)* |
| **Amp2Html** | Redirect AMP pages to their normal web version. *(Experimental)* |
| **Per-app rules** | Choose a preferred app per host, with "Always" and "Never" rules. |
| **Private browsing** | Open links privately in supported browsers, with a configurable allowlist of private-browsing browsers. |
| **Work profile support** | Switch to another profile from the bottom sheet when the device supports it. |

## Screenshots

![Detour screenshots](readme/screenshots.png)

> These screenshots come from upstream LinkSheet and show its legacy UI, original name, and icon. Detour looks the same apart from the name, the icon, and the removed donation entries.

## Download & Install

Get the latest signed APK from **[GitHub Releases](https://github.com/Shariqtechie/Detour/releases/latest)**.

<a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour">
  <img src="readme/badge_obtainium.png" width="220" alt="Get it on Obtainium" />
</a>

Or add this link to [Obtainium](https://github.com/ImranR98/Obtainium) manually:

`https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour`

Detour installs next to LinkSheet and does not replace it (different application ID).

## Building from Source

Requirements: **JDK 21** and the **Android SDK**.

```bash
git clone https://github.com/Shariqtechie/Detour.git
cd Detour
./gradlew assembleFossRelease
```

The APK is written to `app/build/outputs/apk/foss/release/`. To build without the built-in updater (for example, for F-Droid), pass `-PselfUpdate=false`.

## Credits & License

### Credits

- [LinkSheet](https://github.com/LinkSheet/LinkSheet) by [1fexd](https://github.com/1fexd) — the project Detour is forked from.
- LinkSheet was initially based on [OpenLinkWith](https://github.com/tasomaniac/OpenLinkWith).
- [MastodonRedirect](https://github.com/zacharee/MastodonRedirect) — reference for the Shizuku implementation.
- Design inspired by [Seal](https://github.com/JunkFood02/Seal) and [GMS-Flags](https://github.com/polodarb/GMS-Flags).

### License

- Detour code is licensed under the **LinkSheet Public License (LPL)**, see [LICENSE](LICENSE). The LPL is based on the Mozilla Public License 2.0.
- All `strings.xml` resource files, including their `<plurals>` entries, are licensed under **GPL-3.0**, see [LICENSE_STRINGS](LICENSE_STRINGS).

Detour is an independent fork and is not affiliated with LinkSheet or its maintainers.
