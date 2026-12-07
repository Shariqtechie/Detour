# Changelog

All notable changes to Detour are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

## [Unreleased]

### Added

- In-app update check: Settings → About → "Check for updates" shows the latest release with its release notes and can download and install it.
- Release notes of every GitHub release are taken from this changelog.
- The Shizuku settings can use a renamed Shizuku manager, such as Shevery or Shizuku's stealth mode, without the compatibility stub (upstream LinkSheet#774).
- Apps can be hidden from the bottom sheet in Settings → Bottom sheet → Hidden apps, where the list can be filtered to installed or system apps and already-hidden apps are listed first (upstream LinkSheet#606).
- A new switch in Settings → Verified link handlers makes a preferred app saved for a domain also apply to its subdomains (upstream LinkSheet#591).

### Changed

- Renamed the app to Detour and changed the application ID to `io.github.shariqtechie.detour`. Detour installs alongside LinkSheet and does not replace it.
- New launcher icon, themed (monochrome) icon and in-app logo.
- The GitHub link in Settings → About now points to this repository.

### Fixed

- The wrong app was selected in the grid layout when private browsing entries were shown (upstream LinkSheet#690).

### Removed

- The donation card, the "Thank you for donating" message and the Discord link.
