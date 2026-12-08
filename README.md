<div align="center">

<img src="./readme/hero.svg" alt="Detour: Your links. Your choice." width="100%"/>

<p>
<a href="https://github.com/Shariqtechie/Detour/releases/latest"><img alt="Release" src="https://img.shields.io/github/v/release/Shariqtechie/Detour?style=flat-square&logo=github&label=release&color=3D8AEC&cacheSeconds=3600"/></a>
<a href="https://github.com/Shariqtechie/Detour/releases"><img alt="Downloads" src="https://img.shields.io/github/downloads/Shariqtechie/Detour/total?style=flat-square&logo=github&color=3D8AEC&cacheSeconds=3600"/></a>
<a href="https://github.com/Shariqtechie/Detour/stargazers"><img alt="Stars" src="https://img.shields.io/github/stars/Shariqtechie/Detour?style=flat-square&logo=github&color=3D8AEC&cacheSeconds=3600"/></a>
<a href="#license"><img alt="License" src="https://img.shields.io/badge/license-LPL%20%2B%20GPL--3.0-5A4CF5?style=flat-square"/></a>
<img alt="Platform" src="https://img.shields.io/badge/platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white"/>
<img alt="Built with Kotlin" src="https://img.shields.io/badge/built%20with-Kotlin-7F52FF?style=flat-square&logo=kotlin&logoColor=white"/>
<img alt="Jetpack Compose" src="https://img.shields.io/badge/UI-Jetpack%20Compose-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white"/>
<img alt="Material You" src="https://img.shields.io/badge/design-Material%20You-20C6E3?style=flat-square&logo=materialdesign&logoColor=white"/>
</p>

<p>
<a href="https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour"><img alt="Get it on Obtainium" src="./readme/badge_obtainium.png" height="54"/></a>
&nbsp;
<a href="https://github.com/Shariqtechie/Detour/releases/latest"><img alt="Get it on GitHub" src="./readme/badge_github.png" height="54"/></a>
</p>

<p>
<a href="#why-detour">Why</a> · <a href="#features">Features</a> · <a href="#how-it-works">How it works</a> · <a href="#download--install">Install</a> · <a href="#build-from-source">Build</a> · <a href="#faq">FAQ</a> · <a href="#credits">Credits</a>
</p>

</div>

---

## Why Detour?

Since Android 12, the system decides which app opens your links. Detour hands that power back to **you**.

Tap any link and a clean bottom sheet lets you choose where it opens: browser, native app, private tab, download manager, whatever you want. Set rules once and forget about it.

Detour is a **maintained, bug-fixed fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet)** (by 1fexd) with new features on top. It installs **side-by-side** with LinkSheet under its own app ID (`io.github.shariqtechie.detour`), so you can try it with zero risk.

| | | |
|:-:|---|---|
| <img src="./readme/icons/block.svg" width="24" height="24" alt=""/> | **No ads** | Not now, not ever. |
| <img src="./readme/icons/visibility_off.svg" width="24" height="24" alt=""/> | **No telemetry** | No data-collection prompt on first install. Usage metrics are off by default. |
| <img src="./readme/icons/verified.svg" width="24" height="24" alt=""/> | **Signed releases** | Versioned, signed APKs with notes taken from the [changelog](./CHANGELOG.md). |
| <img src="./readme/icons/layers.svg" width="24" height="24" alt=""/> | **Side-by-side install** | Own app ID, so it never replaces LinkSheet. |

## Showcase

<div align="center">
<img src="./readme/screenshots.png" alt="Detour screenshots" width="100%"/>
</div>

> [!NOTE]
> Screenshots come from upstream LinkSheet and show its legacy UI, name and icon. Detour looks the same apart from the name, the icon, and the removed donation entries.

## How it works

```mermaid
flowchart LR
    A([You tap a link]) --> B{Detour}
    B --> C{Saved 'Always'<br/>app choice?}
    C -- Yes --> G([Opens that app])
    C -- No --> D{Domain rule<br/>matches?}
    D -- Yes --> G
    D -- No --> E[/Bottom sheet:<br/>you pick/]
    E --> G
```

Exact **"Always"** choices win first. Domain rules come next. If nothing matches, you get the sheet.

## Features

### What's new in Detour (vs. upstream)

| | Feature | Description |
|:-:|---|---|
| <img src="./readme/icons/language.svg" width="24" height="24" alt=""/> | **Domain rules** | Route `example.com` (the domain and its subdomains) or `*.example.com` (subdomains only) to a chosen app. |
| <img src="./readme/icons/download.svg" width="24" height="24" alt=""/> | **Preferred download manager** | Instant file-extension detection plus a fast header check (`HEAD` / ranged `GET`, 2 s budget when enabled), with direct handoff to 1DM, ADM, AB DM and FDM. |
| <img src="./readme/icons/visibility_off.svg" width="24" height="24" alt=""/> | **Hidden apps** | Hide apps from the sheet with All / Installed / System filters, without losing saved defaults. |
| <img src="./readme/icons/tune.svg" width="24" height="24" alt=""/> | **Shizuku manager picker** | Choose which Shizuku manager app to use when several are installed. |
| <img src="./readme/icons/system_update.svg" width="24" height="24" alt=""/> | **Built-in manual updater** | Check for updates in *Settings → About*, with SHA-256 verification of the downloaded APK. F-Droid builds can disable it with `-PselfUpdate=false`. |
| <img src="./readme/icons/bug_report.svg" width="24" height="24" alt=""/> | **Grid layout fix** | The correct app is selected in grid layout when private-browsing entries are present. |

### Core features

| | Feature | Description |
|:-:|---|---|
| <img src="./readme/icons/view_agenda.svg" width="24" height="24" alt=""/> | **Smart bottom sheet** | Pick the app that opens a link. Single tap, optional grid layout, optional package names. |
| <img src="./readme/icons/call_split.svg" width="24" height="24" alt=""/> | **Redirect handling** | Follows redirects, including shortened links, with automatic/manual modes and a local cache. |
| <img src="./readme/icons/cleaning_services.svg" width="24" height="24" alt=""/> | **ClearURLs** | Removes tracking parameters from links. *(Experimental)* |
| <img src="./readme/icons/shuffle.svg" width="24" height="24" alt=""/> | **LibRedirect** | Redirects supported sites to privacy-friendly frontends. *(Experimental)* |
| <img src="./readme/icons/flash_on.svg" width="24" height="24" alt=""/> | **Amp2Html** | Redirects AMP pages to their normal web version. *(Experimental)* |
| <img src="./readme/icons/push_pin.svg" width="24" height="24" alt=""/> | **Per-app rules** | Preferred app per host, with "Always" and "Never" rules. |
| <img src="./readme/icons/security.svg" width="24" height="24" alt=""/> | **Private browsing** | Open links privately in supported browsers, with a configurable allowlist. |
| <img src="./readme/icons/work.svg" width="24" height="24" alt=""/> | **Work profile support** | Switch to another profile from the sheet when your device supports it. |

## Download & Install

**Obtainium (recommended).** Auto-updates straight from GitHub. Tap the badge at the top, or add this link in [Obtainium](https://github.com/ImranR98/Obtainium):

```text
https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour
```

**Manual APK.** Grab the latest signed APK from [GitHub Releases](https://github.com/Shariqtechie/Detour/releases/latest) and install it.

> [!TIP]
> Detour has a different application ID from LinkSheet, so it installs **next to** it and never replaces it.

## Build from source

Requirements: **JDK 21** and the **Android SDK**.

```bash
git clone https://github.com/Shariqtechie/Detour.git
cd Detour
./gradlew assembleFossRelease
```

The APK is written to `app/build/outputs/apk/foss/release/`. To build without the built-in updater (for example for F-Droid), add `-PselfUpdate=false`.

## FAQ

<details>
<summary><b>Will this replace my LinkSheet install?</b></summary>

No. Detour uses its own application ID (`io.github.shariqtechie.detour`), so both can live on your phone at the same time.
</details>

<details>
<summary><b>Does Detour collect any data?</b></summary>

No. There are no ads, no telemetry, and no data-collection prompt on first install. Usage metrics are off by default. See [PRIVACY.md](./PRIVACY.md).
</details>

<details>
<summary><b>What's the difference between "Always" choices and domain rules?</b></summary>

An "Always" choice is tied to one exact link host. A domain rule covers a whole domain (`example.com` plus subdomains) or only subdomains (`*.example.com`). If both apply, the exact "Always" choice wins.
</details>

<details>
<summary><b>How do I update?</b></summary>

Use Obtainium for automatic updates, or open *Settings → About* to check manually. Downloaded APKs are verified with SHA-256.
</details>

<details>
<summary><b>Found a bug or want a feature?</b></summary>

Open an [issue](https://github.com/Shariqtechie/Detour/issues). Reproducible bug reports get fixed fastest.
</details>

## Contributing

PRs are welcome. Read [CONTRIBUTING.md](./CONTRIBUTING.md) first, then fork, branch and open a pull request. If Detour saved you from one wrong-app link today, a star on the repo helps others find it.

## Credits

- [LinkSheet](https://github.com/LinkSheet/LinkSheet) by [1fexd](https://github.com/1fexd), the project Detour is forked from.
- LinkSheet was initially based on [OpenLinkWith](https://github.com/tasomaniac/OpenLinkWith).
- [MastodonRedirect](https://github.com/zacharee/MastodonRedirect), reference for the Shizuku implementation.
- Design inspired by [Seal](https://github.com/JunkFood02/Seal) and [GMS-Flags](https://github.com/polodarb/GMS-Flags).

[![Contributors](https://contrib.rocks/image?repo=Shariqtechie/Detour)](https://github.com/Shariqtechie/Detour/graphs/contributors)

## License

- Detour code is licensed under the **LinkSheet Public License (LPL)**, see [LICENSE](./LICENSE). The LPL is based on the Mozilla Public License 2.0.
- All `strings.xml` resource files, including their `<plurals>` entries, are licensed under **GPL-3.0**, see [LICENSE_STRINGS](./LICENSE_STRINGS).

Detour is an independent fork and is not affiliated with LinkSheet or its maintainers.

## Star History

<div align="center">
<a href="https://www.star-history.com/#Shariqtechie/Detour&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&legend=top-left" />
  </picture>
</a>
</div>
