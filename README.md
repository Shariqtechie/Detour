# Detour

[![Latest release](https://img.shields.io/github/v/release/Shariqtechie/Detour)](https://github.com/Shariqtechie/Detour/releases/latest)
[![License](https://img.shields.io/badge/license-LPL%20%2B%20GPL--3.0-blue)](#license)

**Choose which app opens every link.**

Detour is an Android app that brings back the link handling Android had before version 12: when you tap a link, you pick the app it opens in, instead of the system deciding for you.

> Detour is a fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet) by 1fexd and is not affiliated with it. LinkSheet's active builds are nightlies and its last tagged release is 0.0.33 (July 2023). Detour ships versioned, signed releases with a changelog.

![Screenshots](readme/screenshots.png)

*These screenshots come from upstream LinkSheet and show its original name and icon. Detour looks the same apart from the name, the icon and the removed donation entries.*

## Download

Get the latest APK from the [Releases page](https://github.com/Shariqtechie/Detour/releases/latest).

Or add it to [Obtainium](https://github.com/ImranR98/Obtainium) with this link: <https://apps.obtainium.imranr.dev/redirect.html?r=obtainium://add/https://github.com/Shariqtechie/Detour>

Detour installs next to LinkSheet and does not replace it (different application ID).

## What is different from LinkSheet

- Versioned, signed releases, each with release notes taken from the [changelog](CHANGELOG.md)
- Built-in update check (Settings → About → Check for updates) that shows the release notes before you install
- No donation card and no Discord link in the app
- Bug fixes on top of the current LinkSheet code (see the changelog)

## Features (inherited from LinkSheet)

- Set a preferred browser: always list all browsers, only native apps, always the selected browser, or only whitelisted browsers
- Preferred app per host: always open a chosen app for a given host
- List apps with verified links so you can disable them and let Detour work
- Sorting that takes usage stats and "last app used" into account
- Copy URL and Share To buttons in the bottom sheet
- Single tap to open an app, optional grid layout, optional package names
- *Experimental:* ClearURLs integration (removes tracking parameters)
- *Experimental:* FastForward rule integration (extracts redirects from URL parameters)
- *Experimental:* LibRedirect integration (redirects to privacy-friendly frontends)

## Roadmap

1. First signed release (in progress)
2. Fix the most-reported bugs (unresponsive menus, bottom sheet not appearing, link handler reset)
3. Most-requested features (hide chosen apps from the sheet, default browser per domain)

## Contributing

Issues and pull requests are welcome, see [CONTRIBUTING.md](CONTRIBUTING.md). Every user-visible change goes into the [changelog](CHANGELOG.md).

## Building

Not documented yet. The project uses Gradle and needs the Android SDK.

## License

- Detour, excluding all `strings.xml` and `plural.xml` files, is licensed under the LinkSheet Public License (LPL), see [LICENSE](LICENSE). The LPL is based on the Mozilla Public License 2.0.
- All `strings.xml` and `plural.xml` files are licensed under GPL-3.0, see [LICENSE_STRINGS](LICENSE_STRINGS).

## Credits

- [LinkSheet](https://github.com/LinkSheet/LinkSheet) by 1fexd, the project Detour is forked from
- LinkSheet itself was initially based on [OpenLinkWith](https://github.com/tasomaniac/OpenLinkWith)
- [MastodonRedirect](https://github.com/zacharee/MastodonRedirect): reference for the Shizuku implementation
- Design inspired by [Seal](https://github.com/JunkFood02/Seal) and [GMS-Flags](https://github.com/polodarb/GMS-Flags)
