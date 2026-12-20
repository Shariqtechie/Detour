<div align="center">

<!-- Animated Top Wave Banner -->
<img src="https://capsule-render.vercel.app/api?type=waving&color=0:5A4CF5,50:3D8AEC,100:20C6E3&height=110&section=header&animation=twinkling" width="100%" alt=""/>

<img src="./readme/hero.svg" alt="Detour: Your links. Your choice." width="100%"/>

<!-- Single-Line Animated Typing Tagline (Replaces itself cleanly in place) -->
<a href="https://github.com/Shariqtechie/Detour">
  <img src="https://readme-typing-svg.demolab.com?font=Fira+Code&weight=600&size=19&duration=2600&pause=900&color=3D8AEC&center=true&vCenter=true&multiline=false&width=720&height=42&lines=Your+links.+Your+choice.+Always.;Smart+domain+rules+%26+auto-download+detection.;Zero+ads.+Zero+telemetry.+100%25+Open+Source." alt="Typing Tagline" />
</a>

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

<!-- Animated Colored Line Divider -->
<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

</div>

## Why Detour?

Since Android 12, the system decides which app opens your links. Detour hands that power back to **you**.

Tap any link and a clean bottom sheet lets you choose where it opens: browser, native app, private tab, download manager, whatever you want. Set rules once and forget about it.

Detour is a **maintained, bug-fixed fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet)** (by 1fexd) with new features on top. It installs **side-by-side** with LinkSheet under its own app ID (`io.github.shariqtechie.detour`), so you can try it with zero risk.

| Highlight | Details |
|---|---|
| <img src="./readme/icons/block.svg" width="20" height="20" align="absmiddle" alt=""/> &nbsp;**No ads** | Not now, not ever. |
| <img src="./readme/icons/visibility_off.svg" width="20" height="20" align="absmiddle" alt=""/> &nbsp;**No telemetry** | No data-collection prompt on first install. Usage metrics are off by default. |
| <img src="./readme/icons/verified.svg" width="20" height="20" align="absmiddle" alt=""/> &nbsp;**Signed releases** | Versioned, signed APKs with notes taken from the [changelog](./CHANGELOG.md). |
| <img src="./readme/icons/layers.svg" width="20" height="20" align="absmiddle" alt=""/> &nbsp;**Side-by-side install** | Own app ID, so it never replaces LinkSheet. |

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Showcase

<div align="center">
<img src="./readme/screenshots.png" alt="Detour screenshots" width="100%"/>
</div>

> [!NOTE]
> Screenshots come from upstream LinkSheet and show its legacy UI, name and icon. Detour looks the same apart from the name, the icon, and the removed donation entries.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## How it works

<div align="center">
  <img src="https://readme-typing-svg.demolab.com?font=Fira+Code&weight=500&size=15&duration=2200&pause=800&color=20C6E3&center=true&vCenter=true&multiline=false&width=680&height=34&lines=%5B1%5D+Check+exact+'Always'+app+rules+first...;%5B2%5D+Match+custom+domain+%26+wildcard+rules...;%5B3%5D+Launch+smart+bottom+sheet+when+needed." alt="Routing Engine Steps" />
</div>

```mermaid
%%{init: {'theme': 'base', 'themeVariables': { 'primaryColor': '#1e293b', 'primaryTextColor': '#f8fafc', 'primaryBorderColor': '#3D8AEC', 'lineColor': '#20C6E3', 'secondaryColor': '#312e81', 'tertiaryColor': '#0f172a'}}}%%
flowchart LR
    A([You tap a link]) --> B{Detour}
    B --> C{"Saved 'Always'<br/>app choice?"}
    C -->|Yes| G([Opens that app])
    C -->|No| D{"Domain rule<br/>matches?"}
    D -->|Yes| G
    D -->|No| E[/"Bottom sheet:<br/>you pick"/]
    E --> G

    style A fill:#1e293b,stroke:#3D8AEC,stroke-width:2px,color:#fff
    style B fill:#312e81,stroke:#7F52FF,stroke-width:2px,color:#fff
    style C fill:#1e293b,stroke:#3D8AEC,stroke-width:2px,color:#fff
    style D fill:#1e293b,stroke:#3D8AEC,stroke-width:2px,color:#fff
    style E fill:#1e1b4b,stroke:#20C6E3,stroke-width:2px,color:#fff
    style G fill:#064e3b,stroke:#3DDC84,stroke-width:2px,color:#fff
```

Exact **"Always"** choices win first. Domain rules come next. If nothing matches, you get the sheet.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Features

### What's new in Detour (vs. upstream)

<table>
  <thead>
    <tr>
      <th width="44"></th>
      <th align="left">Feature</th>
      <th align="left">Description</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/language.svg" width="24" height="24" alt=""/></td>
      <td><strong>Routing rules</strong> <em>(Experimental)</em></td>
      <td>Route <code>example.com</code> (the domain and its subdomains) or <code>*.example.com</code> (subdomains only) to a chosen app. Turn on <strong>Settings &rarr; Advanced &rarr; Experiments &rarr; Enable new domain rules</strong>, then open <strong>Settings &rarr; Apps &amp; Browsers &rarr; Domain rules</strong>.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/tune.svg" width="24" height="24" alt=""/></td>
      <td><strong>Link editing</strong></td>
      <td>Tap the pencil or the URL in the sheet to edit the link in a popup. Works in portrait and landscape.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/shuffle.svg" width="24" height="24" alt=""/></td>
      <td><strong>Undo link changes</strong></td>
      <td>Undo ClearURLs, redirect and other link changes with one tap. The "Show undo button" switch is in <strong>Settings &rarr; Bottom sheet</strong>.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/download.svg" width="24" height="24" alt=""/></td>
      <td><strong>Preferred download manager</strong></td>
      <td>Instant file-extension detection plus a fast header check (<code>HEAD</code> / ranged <code>GET</code>, 2 s budget when enabled), with direct handoff to 1DM, ADM, AB DM and FDM. The Download button shows a spinner while it checks.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/system_update.svg" width="24" height="24" alt=""/></td>
      <td><strong>In-app updater</strong></td>
      <td>Stable and beta channels, background checks, notifications, an update sheet, resumable downloads, and SHA-256 plus signature checks. F-Droid builds can disable it with <code>-PselfUpdate=false</code>.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/tune.svg" width="24" height="24" alt=""/></td>
      <td><strong>Sheet options</strong></td>
      <td>Hide the "Open with" header, close the sheet with one back gesture, hide action bar button labels, and pick what the sheet shows.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/visibility_off.svg" width="24" height="24" alt=""/></td>
      <td><strong>Hidden apps</strong></td>
      <td>Hide apps from the sheet with All / Installed / System filters, without losing saved defaults.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/cleaning_services.svg" width="24" height="24" alt=""/></td>
      <td><strong>Instagram share-link cleaner</strong></td>
      <td>Resolves Instagram share links to the canonical post or reel. Off by default in ClearURLs settings.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/tune.svg" width="24" height="24" alt=""/></td>
      <td><strong>Shizuku manager picker</strong></td>
      <td>Choose which Shizuku manager app to use when several are installed.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/bug_report.svg" width="24" height="24" alt=""/></td>
      <td><strong>Grid layout fix</strong></td>
      <td>The correct app is selected in grid layout when private-browsing entries are present.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/bug_report.svg" width="24" height="24" alt=""/></td>
      <td><strong>Faster sheet</strong></td>
      <td>The app list shows at once. The link preview and the Download button fill in the background.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/security.svg" width="24" height="24" alt=""/></td>
      <td><strong>Fallback browser</strong></td>
      <td>A rule can use a fallback browser when its app is gone or cannot open the link. "Open unruled links directly" also uses it.</td>
    </tr>
  </tbody>
</table>

### Core features

<table>
  <thead>
    <tr>
      <th width="44"></th>
      <th align="left">Feature</th>
      <th align="left">Description</th>
    </tr>
  </thead>
  <tbody>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/view_agenda.svg" width="24" height="24" alt=""/></td>
      <td><strong>Smart bottom sheet</strong></td>
      <td>Pick the app that opens a link. Single tap, optional grid layout, optional package names.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/call_split.svg" width="24" height="24" alt=""/></td>
      <td><strong>Redirect handling</strong></td>
      <td>Follows redirects, including shortened links, with automatic/manual modes and a local cache.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/cleaning_services.svg" width="24" height="24" alt=""/></td>
      <td><strong>ClearURLs</strong></td>
      <td>Removes tracking parameters from links. <em>(Experimental)</em></td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/shuffle.svg" width="24" height="24" alt=""/></td>
      <td><strong>LibRedirect</strong></td>
      <td>Redirects supported sites to privacy-friendly frontends. <em>(Experimental)</em></td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/flash_on.svg" width="24" height="24" alt=""/></td>
      <td><strong>Amp2Html</strong></td>
      <td>Redirects AMP pages to their normal web version. <em>(Experimental)</em></td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/push_pin.svg" width="24" height="24" alt=""/></td>
      <td><strong>Per-app rules</strong></td>
      <td>Preferred app per host, with "Always" and "Never" rules.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/security.svg" width="24" height="24" alt=""/></td>
      <td><strong>Private browsing</strong></td>
      <td>Open links privately in supported browsers, with a configurable allowlist.</td>
    </tr>
    <tr>
      <td align="center" width="44"><img src="./readme/icons/work.svg" width="24" height="24" alt=""/></td>
      <td><strong>Work profile support</strong></td>
      <td>Switch to another profile from the sheet when your device supports it.</td>
    </tr>
  </tbody>
</table>

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Download & Install

**Obtainium (recommended).** Auto-updates straight from GitHub. Tap the badge at the top, or add this link in [Obtainium](https://github.com/ImranR98/Obtainium):

```text
https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour
```

**Manual APK.** Grab the latest signed APK from [GitHub Releases](https://github.com/Shariqtechie/Detour/releases/latest) and install it.

**Beta builds.** Pre-release builds are published on [GitHub Releases](https://github.com/Shariqtechie/Detour/releases) with the `ci-` tag, and you can switch to the beta channel in the in-app updater. At most 3 beta builds are kept.

> [!TIP]
> Detour has a different application ID from LinkSheet, so it installs **next to** it and never replaces it.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Build from source

Requirements: **JDK 21** and the **Android SDK**.

<div align="center">
  <img src="https://readme-typing-svg.demolab.com?font=Fira+Code&weight=500&size=15&duration=2200&pause=900&color=3DDC84&background=0D1117&center=true&vCenter=true&multiline=false&width=640&height=38&lines=%24+git+clone+https%3A%2F%2Fgithub.com%2FShariqtechie%2FDetour.git;%24+cd+Detour+%26%26+.%2Fgradlew+assembleFossRelease;%E2%9C%94+BUILD+SUCCESSFUL+%E2%86%92+app-foss-release.apk" alt="Terminal Build Preview" />
</div>

```bash
git clone https://github.com/Shariqtechie/Detour.git
cd Detour
./gradlew assembleFossRelease
```

The APK is written to `app/build/outputs/apk/foss/release/`. To build without the built-in updater (for example for F-Droid), add `-PselfUpdate=false`.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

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
<summary><b>How do I try routing rules?</b></summary>

Routing rules are in an experiment. Open **Settings → Advanced → Experiments**, turn on **Enable new domain rules**, then open **Settings → Apps & Browsers → Domain rules**. The feature is new: please report bugs on GitHub and share feedback in [issue #11](https://github.com/Shariqtechie/Detour/issues/11).
</details>

<details>
<summary><b>How do I update?</b></summary>

Use Obtainium for automatic updates, or open *Settings → About* to check manually. Choose stable or beta in the updater. Downloaded APKs are checked with SHA-256 and signature checks.
</details>

<details>
<summary><b>Found a bug or want a feature?</b></summary>

Open an [issue](https://github.com/Shariqtechie/Detour/issues). Reproducible bug reports get fixed fastest.
</details>

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Contributing

PRs are welcome. Read [CONTRIBUTING.md](./CONTRIBUTING.md) first, then fork, branch and open a pull request. If Detour saved you from one wrong-app link today, a star on the repo helps others find it.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Credits

- [LinkSheet](https://github.com/LinkSheet/LinkSheet) by [1fexd](https://github.com/1fexd), the project Detour is forked from.
- LinkSheet was initially based on [OpenLinkWith](https://github.com/tasomaniac/OpenLinkWith).
- [MastodonRedirect](https://github.com/zacharee/MastodonRedirect), reference for the Shizuku implementation.
- Design inspired by [Seal](https://github.com/JunkFood02/Seal) and [GMS-Flags](https://github.com/polodarb/GMS-Flags).

[![Contributors](https://contrib.rocks/image?repo=Shariqtechie/Detour)](https://github.com/Shariqtechie/Detour/graphs/contributors)

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## License

- Detour code is licensed under the **LinkSheet Public License (LPL)**, see [LICENSE](./LICENSE). The LPL is based on the Mozilla Public License 2.0.
- All `strings.xml` resource files, including their `<plurals>` entries, are licensed under **GPL-3.0**, see [LICENSE_STRINGS](./LICENSE_STRINGS).

Detour is an independent fork and is not affiliated with LinkSheet or its maintainers.

<img src="https://user-images.githubusercontent.com/73097560/115834477-dbab4500-a447-11eb-908a-139a6edaec5c.gif" width="100%" alt=""/>

## Star History

<div align="center">
<a href="https://www.star-history.com/#Shariqtechie/Detour&type=date&legend=top-left">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&theme=dark&legend=top-left" />
    <source media="(prefers-color-scheme: light)" srcset="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&theme=light&legend=top-left" />
    <img alt="Star History Chart" src="https://api.star-history.com/svg?repos=Shariqtechie/Detour&type=date&theme=dark&legend=top-left" />
  </picture>
</a>

<br/><br/>

<a href="#top">⬆️ Back to top</a>

<!-- Animated Bottom Wave Footer -->
<img src="https://capsule-render.vercel.app/api?type=waving&color=0:20C6E3,50:3D8AEC,100:5A4CF5&height=100&section=footer&animation=twinkling" width="100%" alt=""/>
</div>
