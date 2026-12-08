<div align="center">

<img src="./readme/hero.svg" alt="Detour — Your links. Your choice." width="100%"/>

<br/>

**Tap a link. Pick the app. Done.**
*Android's smart link chooser & domain router. No ads. No telemetry. No nonsense.*

<br/>

[![Get it on Obtainium](./readme/badge_obtainium.png)](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour)

<br/>

[![Platform](https://img.shields.io/badge/Platform-Android-brightgreen.svg?logo=android&logoColor=white)](https://github.com/Shariqtechie/Detour)
[![License](https://img.shields.io/badge/License-LPL%20%2B%20GPL--3.0-blue.svg)](#-license)
[![Release](https://img.shields.io/github/v/release/Shariqtechie/Detour?logo=github&label=Release&color=3DDC84&cacheSeconds=3600)](https://github.com/Shariqtechie/Detour/releases/latest)
[![Downloads](https://img.shields.io/github/downloads/Shariqtechie/Detour/total?logo=github&color=3DDC84&cacheSeconds=3600)](https://github.com/Shariqtechie/Detour/releases)
[![Stars](https://img.shields.io/github/stars/Shariqtechie/Detour?logo=github&color=3DDC84&cacheSeconds=3600)](https://github.com/Shariqtechie/Detour/stargazers)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF.svg?logo=kotlin&logoColor=white)](https://github.com/Shariqtechie/Detour)

<br/>

[![Download](https://img.shields.io/badge/Download-Latest_Release-3DDC84?style=for-the-badge&logo=github&logoColor=black)](https://github.com/Shariqtechie/Detour/releases/latest)

<br/>

[✨ Why](#-why-detour) • [🚀 Features](#-features) • [🧭 How it works](#-how-it-works) • [📥 Install](#-download--install) • [🛠️ Build](#️-build-from-source) • [❓ FAQ](#-faq) • [🙏 Credits](#-credits)

</div>

---

## ✨ Why Detour?

Since Android 12, the system decides which app opens your links. Detour hands that power back to **you**.

Tap any link and a clean bottom sheet lets you choose where it opens. Browser, native app, private tab, download manager, whatever you want. Set rules once and never think about it again.

Detour is a **maintained, bug-fixed fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet)** (by 1fexd) with new features on top. It installs **side-by-side** with LinkSheet under its own app ID (`io.github.shariqtechie.detour`), so you can try it with zero risk.

| | |
|---|---|
| 🚫 **No ads** | Not now, not ever. |
| 🕵️ **No telemetry** | No data-collection prompt on first install. Usage metrics are off by default. |
| 🔏 **Signed releases** | Versioned, signed APKs with notes pulled straight from the [changelog](./CHANGELOG.md). |
| 🧩 **Side-by-side install** | Own app ID, so it never replaces LinkSheet. |

---

## 📸 Showcase

<div align="center">

<img src="./readme/screenshots.png" alt="Detour screenshots" width="100%"/>

</div>

> [!NOTE]
> Screenshots come from upstream LinkSheet and show its legacy UI, name and icon. Detour looks the same apart from the name, the icon, and the removed donation entries.

---

## 🧭 How it works

```mermaid
flowchart LR
    A([🔗 You tap a link]) --> B{{Detour}}
    B --> C{Saved 'Always'<br/>app choice?}
    C -- Yes --> G([📱 Opens that app])
    C -- No --> D{Domain rule<br/>matches?}
    D -- Yes --> G
    D -- No --> E[/Bottom sheet:<br/>you pick/]
    E --> G
```

Exact **"Always"** choices always win. Domain rules come next. If nothing matches, you get the sheet.

---

## 🚀 Features

### 🆕 What's new in Detour (vs. upstream)

| Feature | Description |
|---|---|
| **🌐 Domain rules** | Route `example.com` (the domain and its subdomains) or `*.example.com` (subdomains only) to a chosen app. |
| **⬇️ Preferred download manager** | Instant file-extension detection plus a fast header check (`HEAD` / ranged `GET`, 2 s budget when enabled) with direct handoff to **1DM, ADM, AB DM and FDM**. |
| **🙈 Hidden apps** | Hide apps from the sheet with All / Installed / System filters, without losing your saved defaults. |
| **🔧 Shizuku manager picker** | Pick which Shizuku manager app to use when several are installed. |
| **🔄 Built-in manual updater** | Check for updates in *Settings → About*, with SHA-256 verification of the downloaded APK. F-Droid builds can turn it off with `-PselfUpdate=false`. |
| **🐛 Grid layout fix** | The right app is now selected in grid layout when private-browsing entries are present. |

### 🧰 Core features

| Feature | Description |
|---|---|
| **📋 Smart bottom sheet** | Pick the app that opens a link. Single tap, optional grid layout, optional package names. |
| **↪️ Redirect handling** | Follows redirects, including shortened links, with automatic/manual modes and a local cache. |
| **🧹 ClearURLs** | Strips tracking parameters from links. *(Experimental)* |
| **🔀 LibRedirect** | Sends supported sites to privacy-friendly frontends. *(Experimental)* |
| **⚡ Amp2Html** | Redirects AMP pages to their normal web version. *(Experimental)* |
| **📌 Per-app rules** | Preferred app per host, with "Always" and "Never" rules. |
| **🕶️ Private browsing** | Open links privately in supported browsers, with a configurable allowlist. |
| **💼 Work profile support** | Jump to another profile from the sheet when your device supports it. |

---

## 📥 Download & Install

[![Get it on Obtainium](./readme/badge_obtainium.png)](https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour)

[![Stable Release](https://img.shields.io/badge/Download-Stable_Release-3DDC84?style=for-the-badge&logo=github&logoColor=black)](https://github.com/Shariqtechie/Detour/releases/latest)

**Option 1: Obtainium (recommended).** Auto-updates straight from GitHub. Tap the badge above, or add this link manually in [Obtainium](https://github.com/ImranR98/Obtainium):

```text
https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour
```

**Option 2: Manual APK.** Grab the latest signed APK from [GitHub Releases](https://github.com/Shariqtechie/Detour/releases/latest) and install it.

> [!TIP]
> Detour has a different application ID from LinkSheet, so it installs **next to** it and never replaces it. After installing, set Detour as your default link handler in Android settings.

---

## 🛠️ Build from source

**Requirements:** JDK 21 and the Android SDK.

```bash
git clone https://github.com/Shariqtechie/Detour.git
cd Detour
./gradlew assembleFossRelease
```

The APK lands in `app/build/outputs/apk/foss/release/`.

Building for F-Droid or anywhere else that shouldn't ship a self-updater? Add the flag:

```bash
./gradlew assembleFossRelease -PselfUpdate=false
```

---

## ❓ FAQ

<details>
<summary><b>Will this replace my LinkSheet install?</b></summary>
<br/>
No. Detour uses its own application ID (<code>io.github.shariqtechie.detour</code>), so both can live on your phone at the same time.
</details>

<details>
<summary><b>Does Detour collect any data?</b></summary>
<br/>
No. There are no ads, no telemetry, and no data-collection prompt on first install. Usage metrics are off by default. Read <a href="./PRIVACY.md">PRIVACY.md</a> for the full details.
</details>

<details>
<summary><b>What's the difference between "Always" choices and domain rules?</b></summary>
<br/>
An "Always" choice is tied to one exact link host. A domain rule covers a whole domain (<code>example.com</code> plus its subdomains) or just the subdomains (<code>*.example.com</code>). If both apply, the exact "Always" choice wins.
</details>

<details>
<summary><b>How do I update?</b></summary>
<br/>
Use Obtainium for automatic updates, or open <i>Settings → About</i> to check manually. Downloaded APKs are verified with SHA-256.
</details>

<details>
<summary><b>Found a bug or want a feature?</b></summary>
<br/>
Open an <a href="https://github.com/Shariqtechie/Detour/issues">issue</a>. Reproducible bug reports get fixed fastest.
</details>

---

## 🤝 Contributing

PRs are welcome. Read [CONTRIBUTING.md](./CONTRIBUTING.md) first, then fork, branch, and open a pull request.

If Detour saved you from one wrong-app link today, **drop a ⭐ on the repo.** It's the best way to help others find it.

---

## 🙏 Credits

- [**LinkSheet**](https://github.com/LinkSheet/LinkSheet) by [1fexd](https://github.com/1fexd), the project Detour is forked from.
- LinkSheet was initially based on [OpenLinkWith](https://github.com/tasomaniac/OpenLinkWith).
- [MastodonRedirect](https://github.com/zacharee/MastodonRedirect), reference for the Shizuku implementation.
- Design inspired by [Seal](https://github.com/JunkFood02/Seal) and [GMS-Flags](https://github.com/polodarb/GMS-Flags).

### Contributors

[![Detour contributors](https://contrib.rocks/image?repo=Shariqtechie/Detour)](https://github.com/Shariqtechie/Detour/graphs/contributors)

---

## 📜 License

- Detour code is licensed under the **LinkSheet Public License (LPL)**, see [LICENSE](./LICENSE). The LPL is based on the Mozilla Public License 2.0.
- All `strings.xml` resource files, including their `<plurals>` entries, are licensed under **GPL-3.0**, see [LICENSE_STRINGS](./LICENSE_STRINGS).

Detour is an independent fork and is not affiliated with LinkSheet or its maintainers.

---

## ⭐ Star History

<div align="center">

<a href="https://www.star-history.com/#Shariqtechie/Detour&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&legend=top-left" />
  </picture>
</a>

<br/><br/>

**Made with ☕ by [@Shariqtechie](https://github.com/Shariqtechie)**

</div>