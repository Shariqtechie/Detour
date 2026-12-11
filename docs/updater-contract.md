# Updater contract

This document is the contract between the CI workflows and the in-app updater.
The workflows build, sign and publish. The app reads GitHub releases and installs
the APK that matches the device.

## Channels

| Channel | Tag | Release kind | Workflow |
| --- | --- | --- | --- |
| Stable | `vX.Y.Z` | normal release, marked latest | `release.yml` |
| Beta | `ci-<NNNNN>` | pre-release, not latest | `beta.yml` |

`N` is the GitHub run number of the beta workflow, zero-padded to five digits
(for example `ci-00012`). Only the 3 highest `ci-*` pre-releases by number are
kept; older ones and their tags are deleted after a new beta is published.
Beta assets are named `detour-<abi>-ci-<NNNNN>.apk`.

Beta releases are pre-releases. The stable endpoint `/releases/latest` skips
pre-releases, so a beta never shows up in the stable channel.

## Asset names

Stable: `detour-<abi>-vX.Y.Z.apk`
Beta: `detour-<abi>-ci-<N>.apk`

`<abi>` is one of: `arm64-v8a`, `armeabi-v7a`, `x86`, `x86_64`, `universal`.
All five assets are always uploaded, and all have the same version name and code.

## Version name and version code

`base(X.Y.Z) = X * 10000 + Y * 100 + Z`

- Stable `vX.Y.Z`: versionName = `X.Y.Z`, versionCode = `base * 100000 + 99999`
- Beta: let `lastStable` be the newest tag matching `vX.Y.Z`.
  versionName = `<lastStable without v>-ci.<N>`,
  versionCode = `(base(lastStable) + 1) * 100000 + N`

The app sees the version name in `name`/`tag_name` terms only for display.
It compares **version code**, which the APK carries.

### Worked examples

| Build | versionName | versionCode |
| --- | --- | --- |
| stable `v0.2.0` (already published) | `0.2.0` | `200 * 100000 + 99999` = 20099999 |
| beta `ci-1` after `v0.2.0` | `0.2.0-ci.1` | `201 * 100000 + 1` = 20100001 |
| stable `v0.2.1` | `0.2.1` | `201 * 100000 + 99999` = 20199999 |
| beta `ci-2` after `v0.2.1` | `0.2.1-ci.2` | `202 * 100000 + 2` = 20200002 |

### Invariants

- A stable version code is bigger than every beta built from the same base.
- A beta built after a stable tag is bigger than that stable code.
- Every code is bigger than 200, so every CI build upgrades over `v0.2.0`.
- Codes must fit in a signed 32-bit int. That holds up to `v2.14.73`
  (2147399999). A larger version fails the workflow with a clear message; the
  scheme must change before then. Near that limit a high run number can also
  overflow, and the workflow fails too.
- Both workflows fail if the computed code is out of range, if the run number
  is above 99999, or if no stable tag exists (beta only).

## API calls

Stable channel:

```
GET https://api.github.com/repos/Shariqtechie/Detour/releases/latest
```

Beta channel:

```
GET https://api.github.com/repos/Shariqtechie/Detour/releases?per_page=10
```

Then pick the newest entry with `prerelease: true` and `tag_name` matching
`ci-<N>`; parse `N` as a plain integer, so `ci-00012` means 12. If there is
none, the beta channel is empty.

Send `Accept: application/vnd.github+json` and a `User-Agent` header. An
unauthenticated request is limited to 60 per hour per IP.

## Fields the app reads

| Field | Use |
| --- | --- |
| `tag_name` | `vX.Y.Z` or `ci-<N>` |
| `name` | display name of the release |
| `body` | release notes, shown before install |
| `published_at` | date shown to the user |
| `prerelease` | true for beta releases |
| `assets[].name` | pick the APK by ABI |
| `assets[].browser_download_url` | download link |
| `assets[].size` | check the download length |
| `assets[].digest` | `sha256:<hex>`, check the download |

GitHub sends `digest` for release assets. Verify it after the download and
fail the update if it does not match.

## Picking the APK

Read the ABI list of the device (`Build.SUPPORTED_ABIS`). Take the first ABI in
this order that has a matching asset: `arm64-v8a`, `armeabi-v7a`, `x86_64`,
`x86`. If no ABI matches, use `universal`.

## Signing

Every APK from CI is signed with the Detour release key. The signing
certificate SHA-256 is:

```
66e0c4e86fa977aba6c3ff521f745874405e230429228b25c6a6ffa0328322c3
```

The certificate fingerprint is public. The workflows verify it for every APK
before publishing, together with the package name
`io.github.shariqtechie.detour` and the computed version code.

The app must check that the downloaded APK has the same signing certificate as
the running app before it installs. Otherwise the install fails, or a bad APK
gets a prompt.
