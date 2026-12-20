# Changelog

All notable changes to Detour will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

- Link editing: tap the pencil or the URL in the sheet to edit the link in a popup. Works in portrait and landscape.
- Fixed: Undo now appears for links shared into Detour from another app's share sheet, because the original shared link is read from the shared text as well as the data URI.
- Fixed: on tablets, the bottom sheet no longer stays at its old height or stops responding to taps after its content grows (for example when the link preview or download check loads). The sheet now moves to the new height and keeps taps working.
- Fixed: the Instagram share-link cleaner now stops after 5 seconds and does not run twice, so a slow Instagram redirect no longer blocks the sheet for 10-15 seconds.
- Changed: the ClearURLs settings page now separates "Use ClearURLs" and "Clean Instagram share links" with an Options header.
- Changed: the Undo features page labels and descriptions now describe the undo switch (for example "Undo ClearURLs") instead of repeating the feature names.
- Instagram share-link cleaner (off by default in the ClearURLs page) resolves share links to their canonical post or reel. The "Show undo button" master switch and per-feature undo controls now live in Settings > Bottom sheet, and Undo restores the original link.
- Downloader settings: all items now grey out when the main downloader toggle is off.
- In-app updater: stable and beta channels, background check, notification, update sheet, resumable downloads, and checksum plus signature checks.
- Beta builds are published as pre-releases; at most 3 are kept.
- New setting: show or hide the "Open with" header in the bottom sheet.
- New setting "Close with one back gesture": a single back press closes the sheet at any height. Off by default, so back still shrinks the sheet first.
- Fixed: taps on the sheet are no longer swallowed while it animates. The "ignore accidental taps" experiment is now off by default.
- Fixed: apps that other apps are not allowed to launch are no longer listed, which removes the duplicate entry that crashed when tapped.
- Fixed: a crash when opening Settings > About.
- Fixed: crash reports now keep the stack trace, so a shared log shows what actually went wrong.
- New: every action bar button can hide its label under Settings > Bottom sheet > Action bar > Button labels, leaving just the icon. Labels stay on by default and screen readers still announce each button.
- Fixed: links opened from an in-app browser tab keep the calling app's extras when Detour hands them to a browser, so sign-in links like Samsung Account's are no longer stripped of their parameters.
- Faster: the sheet now shows the app list immediately and fills in the link preview and download button in the background, instead of making you wait for those network checks.
- Fixed: the Download button now shows up as soon as the check is done, instead of waiting for the link preview to finish as well.
- Fixed: opening the same link again does not ask the server a second time whether it is a download; the answer is remembered for five minutes, and a failed check is tried again.
- New: while the download check is still running, the Download button shows a spinner.
- Fixed: opening a link a second time no longer leaves the Download button spinning forever, and the answer of the check is shown right away.
- Internal: the log is now written to disk while the app runs, so it survives a crash or a restart of the phone. Turn off "Disable log persistence" in Settings > Privacy to keep it.
- Internal: cached resolve responses are now size-bounded and expire after two minutes.
- Fixed: apps showing twice in the sheet for downloadable links.
- Fixed: Detour could appear twice in the Android chooser for the same link. The two overlapping link handlers are now one.
- Fixed: a crash when an app was installed or removed while Detour was running on Android 14 and newer.
- Routing rules are experimental for now. Turn on "Enable new domain rules" in Settings > Advanced > Experiments to show the Domain rules screen.
- Routing rules: per-host domain rules now apply reliably even when a specific default browser is selected (they could be silently ignored before), and a matching rule still opens its app directly. Rules now also carry a kind, an optional source app and optional named targets that several hosts can share, and existing rules are read exactly as before. A fallback browser can be set for the case where the app of a matching rule is gone or cannot open the link. A rule can also use a regex to match the host of a link, for example ^(.+\.)?example\.com$; only patterns that are safe to match are accepted. Named targets can be added, renamed, re-pointed and deleted from the rules screen, and every host using one follows its current app. Rules can be scoped to the app that sent the link; links from an unknown app match only unscoped rules. A new setting opens links that no rule matches straight in the fallback browser instead of the app sheet; it is off by default, and the sheet is shown whenever the link cannot be opened safely. The duplicate Downloader entry was removed from Bottom sheet > Action bar, so the downloader now lives only in Settings > Links.
- Fixed: the domain rules screen uses the same cards as the other settings screens again, so the fallback browser, its explanation and the switch for unruled links are no longer glued together and the explanation stays inside its card.
- Changed: adding a domain rule now opens a page of its own instead of a small dialog, so the pattern, the rule type, the target and the app the rule is for have room to be read on a narrow screen.

## [0.2.0] - 2026-12-09

- Privacy: log persistence is now disabled by default (logs stay in memory), and Debug settings has a "Delete all stored logs" action to clear existing logs.
- Fixed the bottom sheet not being clickable in grid layout (upstream LinkSheet #782).
- Added a "Hide from browser chooser" toggle in Apps & Browsers.
- Added a "Close sheet after starting download" option in Downloader settings, enabled by default.
- Added a two-stage download picker: tapping Download now shows a sheet with the detected download managers (1DM, ADM, FDM, etc.) instead of launching one immediately. It can be disabled in Downloader settings.
- Fixed the Search and Try again buttons on the "link could not be parsed" sheet. Search now runs a web search through the normal chooser, and Try again re-parses the shared text.
- Download manager discovery now queries the actual download link and content type (the way Firefox does), so only apps which can really handle that download are offered and known browsers are excluded.
- Added an "Open unruled links directly" option in Apps & Browsers. When enabled, links without a matching rule open straight in the default browser, skipping the bottom sheet (emulates "open all links in the default browser unless a rule matches").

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
