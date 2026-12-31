# Changelog

All notable changes to Detour will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added
- Bottom sheet: an app that has an activity label, such as the current tab name, now shows it as "App (Label)" in the list and grid. (From upstream LinkSheet)
- Shizuku (experimental, behind "Enable Shizuku" in Settings > Advanced > Experiments): new "App link handling" screen. It lists the apps that can open supported links, with one switch per app. These switches do the same as Android Settings > Apps > [app] > Open supported links. The screen also has a "Reset link verification" action with a confirmation dialog.
- Shizuku logs (experimental, behind "Enable Shizuku logs screen" in Settings > Advanced > Experiments): a new screen shows the Shizuku logs for each session, with a viewer and a delete action.
- New experiment: extract a URL from clipboard content instead of requiring the clipboard content to be a URL. Off by default. (From upstream LinkSheet)
- The new verified link handlers page and Shizuku integration are now on by default.

### Improved
- App link handling screen now has search, All on and All off buttons, and pull to refresh. While the app list loads, only the loading circle is shown.
- Shizuku settings now always shows the status card, with a clear message when Shizuku is off or no Shizuku manager is selected.
- Small settings layout cleanup: the privacy settings page now uses the shared spacer and divider items. (From upstream LinkSheet)
- The log sessions screen now shows the session info as the title and the number of entries below it. A new "Delete all logs" action deletes all saved sessions after a confirmation dialog.
- Download detection now recognizes links where the file name is in a query parameter, such as `download?file=a.zip`.
- Shizuku integration UI is more consistent. (From upstream LinkSheet)
- Default browser state is kept when returning to the home page. (From upstream LinkSheet)
- Red buttons now use matching text color. (From upstream LinkSheet)
- The large app bar no longer flashes grey while collapsing. (From upstream LinkSheet)
- LibRedirect now shows "Invalid URL!" for invalid instance URLs. (From upstream LinkSheet)
- Translations updated from upstream LinkSheet.

### Fixed
- Settings screens now keep their lists and buttons above the Android navigation bar. Before, the last items and the save buttons were drawn under the navigation bar. The screens also keep a bottom space when the navigation bar is hidden, so the last item is not cut off.
- The "Check for updates" sheet now opens fully. Before, it opened halfway and its content sat behind the navigation buttons.
- Domain rules now open the app you picked when that app is a browser. Before, a rule that pointed at a browser was ignored and the bottom sheet opened instead. "Fallback browser" and "Open unruled links directly" also work now.
- A crash when an app icon reported an invalid size, for example in the app list or the app link handling screen. The icon is now drawn at the smallest valid size.
- Reset link verification now also resets the current user's app links and verifies them again, so the reset takes effect.
- Bottom sheet now closes after opening an app, and the refusal toast no longer repeats. (From upstream LinkSheet)
- App link verification is disabled when Shizuku integration is turned off. (From upstream LinkSheet)
- Downloader now respects the configured request timeout. (From upstream LinkSheet)
- Shizuku status now opens setup or install guidance instead of showing as enabled.

## [0.2.5] - 2026-12-20

### Added
- Link editing: tap the pencil or the URL in the sheet to edit the link in a popup. Works in portrait and landscape.
- Undo for link changes: the "Show undo button" master switch and the undo controls for each feature are in Settings > Bottom sheet. Undo restores the original link.
- Instagram share-link cleaner: off by default in ClearURLs settings. It resolves share links to their canonical post or reel.
- In-app updater: stable and beta channels, background check, notifications, an update sheet, resumable downloads, and checksum and signature checks.
- Beta builds are published as pre-releases. At most 3 beta builds are kept.
- New setting: show or hide the "Open with" header in the bottom sheet.
- New setting "Close with one back gesture": one back press closes the sheet at any height. Off by default, so back still shrinks the sheet first.
- New setting: every action bar button can hide its label under Settings > Bottom sheet > Action bar > Button labels. Labels stay on by default, and screen readers still announce each button.
- Routing rules (experimental): turn on "Enable new domain rules" in Settings > Advanced > Experiments to show the Domain rules screen.
  - Per-host rules apply reliably even when a default browser is selected. A matching rule still opens its app directly.
  - Rules have a kind, an optional source app, and optional named targets that several hosts can share. Existing rules are read as before.
  - A fallback browser can be set for a rule whose app is gone or cannot open the link.
  - A rule can match the host with a regex, for example `^(.+\.)?example\.com$`. Only patterns that are safe to match are accepted.
  - Named targets can be added, renamed, re-pointed, and deleted from the rules screen. Every host that uses a target follows its current app.
  - Rules can be scoped to the app that sent the link. Links from an unknown app match only unscoped rules.

### Improved
- The sheet shows the app list at once. The link preview and the Download button fill in the background.
- The Download button shows a spinner while the download check runs, and shows up as soon as the check is done.
- A download check for the same link is remembered for five minutes, so the server is not asked again. A failed check is tried again.
- The "Open unruled links directly" setting now uses the fallback browser for links that no rule matches.
- The ClearURLs settings page now separates "Use ClearURLs" and "Clean Instagram share links" with an Options header.
- Downloader settings grey out when the main downloader toggle is off.
- The "ignore accidental taps" experiment is now off by default.
- The log is written to disk while the app runs, so it survives a crash or a restart. "Disable log persistence" in Settings > Privacy stops this.
- The duplicate Downloader entry was removed from Bottom sheet > Action bar. The downloader now lives only in Settings > Links.

### Fixed
- On tablets, the bottom sheet no longer keeps its old height or stops responding to taps after its content grows, for example when the link preview or download check loads.
- Taps on the sheet are no longer swallowed while it animates.
- Apps that other apps are not allowed to launch are no longer listed. This removes the duplicate entry that crashed when tapped.
- A crash when opening Settings > About.
- Crash reports now keep the stack trace, so a shared log shows what actually went wrong.
- Links opened from an in-app browser tab keep the calling app's extras when Detour hands them to a browser. Sign-in links like Samsung Account's are no longer stripped of their parameters.
- Apps no longer show twice in the sheet for downloadable links.
- Detour no longer appears twice in the Android chooser for the same link. The two overlapping link handlers are now one.
- A crash when an app was installed or removed while Detour was running on Android 14 and newer.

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

[Unreleased]: https://github.com/Shariqtechie/Detour/compare/v0.2.5...HEAD
[0.2.5]: https://github.com/Shariqtechie/Detour/releases/tag/v0.2.5
[0.2.0]: https://github.com/Shariqtechie/Detour/releases/tag/v0.2.0
[0.1.0]: https://github.com/Shariqtechie/Detour/releases/tag/v0.1.0
