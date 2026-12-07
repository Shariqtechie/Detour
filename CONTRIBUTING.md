# Contributing to Detour

Detour is a fork of [LinkSheet](https://github.com/LinkSheet/LinkSheet). Bug reports, fixes and feature ideas are welcome.

## Changelog rules

Every change a user can notice must be recorded in [CHANGELOG.md](CHANGELOG.md) in the same pull request.

- Add the entry under `## [Unreleased]`, in the matching group: `Added`, `Changed`, `Deprecated`, `Removed`, `Fixed` or `Security`.
- Write for users, not for developers: say what changed and what the effect is, in one sentence, starting with a capital letter and ending with a full stop.
- Mention the issue or upstream reference in parentheses when there is one, for example `(#12)` or `(upstream LinkSheet#690)`.
- Do not list refactors, dependency bumps, CI changes or test changes unless users are affected.
- Never write an entry for something that is not actually in the code.
- When a release is made, `## [Unreleased]` is renamed to `## [X.Y.Z] - YYYY-MM-DD`, a new empty `## [Unreleased]` is added above it, and the link references at the bottom are updated. The release workflow fails if the section for the tag is missing or empty.

## Commits

Use short conventional prefixes: `feat:`, `fix:`, `docs:`, `chore:`, `ci:`.

## Licenses

Code is under the LinkSheet Public License (see `LICENSE`). All `strings.xml` and `plural.xml` files are under GPL-3.0 (see `LICENSE_STRINGS`).
