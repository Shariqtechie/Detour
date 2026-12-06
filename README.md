# Detour

**Choose which app opens every link.**

Detour is an Android app that brings back the link handling Android had before version 12: when you tap a link, you pick the app it opens in, instead of the system deciding for you.

> **Status: early fork, no release yet.** Detour is a fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet) by 1fexd. The first goals are stable, signed releases and fixes for long-standing bugs. Nothing here has been published as an APK yet.

Detour is not affiliated with LinkSheet or its author.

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

1. Rename, new icon, and clean-up of upstream-specific links (in progress)
2. First signed build and tagged release
3. Fix the most-reported bugs (unresponsive menus, bottom sheet not appearing, link handler reset)
4. Most-requested features (hide chosen apps from the sheet, default browser per domain)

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
