# Changelog

All notable changes to Detour will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

- Privacy: log persistence is now disabled by default (logs stay in memory), and Debug settings has a "Delete all stored logs" action to clear existing logs.
- Fixed the bottom sheet not being clickable in grid layout (upstream LinkSheet #782).
- Added a "Hide from browser chooser" toggle in Apps & Browsers.
- Added a "Close sheet after starting download" option in Downloader settings, enabled by default.
- Added a two-stage download picker: tapping Download now shows a sheet with the detected download managers (1DM, ADM, FDM, etc.) instead of launching one immediately. It can be disabled in Downloader settings.
- Fixed the Search and Try again buttons on the "link could not be parsed" sheet. Search now runs a web search through the normal chooser, and Try again re-parses the shared text.
- Download manager discovery is now stricter: only apps which handle generic binary downloads and common download file types are offered, and media players are no longer listed unless they are known download managers.
- Added a "Use fallback browser" option in Apps & Browsers. When enabled, links without a domain rule open directly in the chosen fallback browser, skipping the bottom sheet (emulates "open all links in the default browser unless a rule matches").

### Changed
- Release and CI workflows now ship signed release APKs split per ABI (arm64-v8a, armeabi-v7a, x86, x86_64, universal) with clean filenames. Debug APKs are no longer produced.

## [0.1.0] - 2026-12-08

First public release of **Detour** — a maintained, bug-fixed fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet) by 1fexd. Installs side-by-side with LinkSheet.

### Highlights
- **Domain rules:** Route any domain (`example.com` for domain + subdomains, or `*.example.com` for subdomains only) to a chosen app. Exact "Always" app choices still take priority.
- **Preferred download manager & smarter download detection:** Instant file-extension detection, fast header checks (`HEAD` / ranged `GET` within a 2 s budget when Downloader is enabled), and a Preferred download manager picker that hands downloads directly to apps like 1DM, ADM, AB DM, and FDM.
- **Hidden apps:** Hide apps from the bottom sheet without losing saved defaults, with All / Installed / System filters.
- **Shizuku manager picker:** Choose which Shizuku manager app to use when multiple are installed.
- **Built-in updater:** Manual "Check for updates" in Settings → About (with SHA-256 verification).

### Fixes & Polish
- Fixed wrong app selection in grid layout when private-browsing entries are present.
- Rebranded as Detour with adaptive/monochrome icons, removed donation/Discord prompts, and disabled the first-install data collection prompt.

[Unreleased]: https://github.com/Shariqtechie/Detour/compare/v0.1.0...HEAD
[0.1.0]: https://github.com/Shariqtechie/Detour/releases/tag/v0.1.0
