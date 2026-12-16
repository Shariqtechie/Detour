# Detour Routing Rules Beta Test Guide

This guide covers the routing-rules beta: per-domain rules, safe host regex rules, named targets,
source-app scoping, fallback-browser behavior, and the opt-in **Open unruled links directly** switch.

The goal is to confirm that Detour reliably opens the intended app without producing a blank sheet,
a dead end, or a resolver hang.

## 1. Before you start

### Recommended device setup

- A physical Android phone with at least two browsers installed.
- One non-browser app that can open ordinary web links, if available.
- One messaging or browser app that can be used as a link sender.
- A stable connection for the first launch after installation.

Record the following before testing:

```text
Device model:
Android version:
Detour version / beta tag:
Default browser:
Fallback browser:
Rule target app:
Source app used for scoped-rule test:
```

### Back up your current settings

The beta must use the same signing certificate as the installed Detour, so it should install as an
update and preserve your settings. Still, export a backup first:

1. Open **Detour > Settings > Advanced**.
2. Under **Backup & Restore**, choose the export action.
3. Keep the exported file somewhere you can access it later.

Do not uninstall Detour before installing the beta. Uninstalling can remove app data and make later
comparison harder.

## 2. Install the beta

1. Open the **Beta** pre-release linked from the Pull Request or GitHub Releases page.
2. Download the APK for your phone:
   - Most modern phones: `arm64-v8a`.
   - Older 32-bit phones: `armeabi-v7a`.
   - Unsure: use `universal`.
3. Install the APK and allow installation from the downloaded file if Android asks.
4. Open Detour once and confirm it starts normally.
5. Confirm the installed version contains the expected `ci-XXXXX` version name.

If Android refuses the update, do not uninstall the current app. Report the exact error and keep
both APKs available.

## 3. Where the features are

### Domain rules

Open:

**Detour > Settings > Apps & Browsers > Domain rules**

The screen contains:

- **Fallback browser**
- **Open unruled links directly**
- **Named targets**
- The list of domain and regex rules
- **Add rule**

### LinkEngine experiment

Open:

**Detour > Settings > Advanced > Experiments > Link engine**

Enable **Use LinkEngine** only for the parity test. The experiment is off by default and is not
required for normal rule use.

### Logs

Open:

**Detour > Settings > Debug > Logs**

Use **Redact log** when sharing logs. It is safer because app names and URLs can be redacted.

### Backup and restore

Open:

**Detour > Settings > Advanced > Backup & Restore**

## 4. Important behavior to remember

- A normal domain rule such as `example.com` matches that domain and its subdomains.
- `*.example.com` matches subdomains only.
- A regex rule matches the normalized host only, not the full URL.
- An exact **Always** choice for a URL is stronger than a domain rule.
- The fallback browser is used only for matching web-link rules whose target app is unavailable.
- **Open unruled links directly** is off by default.
- Keep the downloader feature off while testing the direct-open switch. With the downloader enabled,
  the first uncached link can still show the sheet while its download check is pending.
- The direct-open switch is disabled until a fallback browser is selected.

## 5. Test data

Use hosts that you can open without signing in. `example.com` is suitable for most tests. Use a
second harmless host if you want to prove that unrelated links are not affected.

Example rule values:

```text
Domain rule: example.com
Wildcard domain rule: *.example.com
Safe regex rule: ^(.+\.)?example\.com$
```

Do not use a regex with nested repetitions as a valid test. It should be rejected. One rejection
example is:

```text
(.+)+$
```

## 6. Test cases

### T01 — Basic domain rule

1. In **Apps & Browsers > Domain rules**, tap **Add rule**.
2. Enter `example.com`.
3. Keep **Rule type** set to **Domain**.
4. Tap **Choose app** and select a test app.
5. Save the rule.
6. Open `https://example.com/` from a chat app or browser.

Expected:

- The selected rule app is used even if another browser is the default.
- If the rule wins automatically, Detour may close the sheet after opening it.
- The rule remains visible in the rules list.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T02 — Domain and wildcard scope

Keep the T01 rule, then add a separate rule for `*.example.com`.

1. Open `https://example.com/`.
2. Open `https://www.example.com/`.

Expected:

- The plain `example.com` rule matches both the root host and subdomains.
- A wildcard-only rule matches the subdomain but not the root host.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T03 — Exact Always choice still wins

1. Open a specific URL that does not match another saved rule.
2. Choose **Always** for an app.
3. Open that exact URL again.
4. Also open a different URL on the same host.

Expected:

- The exact **Always** choice wins for the exact URL.
- Rules are not consulted when an exact Always choice exists.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T04 — Safe regex rule

1. Add a rule with **Rule type** set to **Regex**.
2. Enter `^(.+\.)?example\.com$`.
3. Select a test app and save.
4. Open `https://example.com/` and `https://www.example.com/`.

Expected:

- The safe pattern is accepted.
- The selected app handles matching links.
- The sheet never freezes while the pattern is checked.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T05 — Unsafe regex rejection

1. Add a rule with **Rule type** set to **Regex**.
2. Enter `(.+)+$`.
3. Try to save.

Expected:

- The pattern is rejected with a validation message.
- No unsafe rule is stored.
- Opening an unrelated link afterward still responds normally; the sheet never hangs.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T06 — Named target shared by two rules

1. In **Named targets**, tap **Add target**.
2. Give it a recognizable label, such as `Example target`.
3. Choose app A and save it.
4. Add two rules, for example `example.com` and `test.example.com`.
5. In each rule, choose **Choose named target > Example target**.
6. Open links for both hosts.

Expected:

- Both rules use app A.
- The rules list shows the named target where appropriate.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T07 — Re-point a named target

1. Edit **Example target**.
2. Change its app from app A to app B.
3. Save the change.
4. Open links for both hosts again.

Expected:

- Both rules now use app B.
- Neither rule remains pinned to app A.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T08 — Delete a named target

1. Delete **Example target** and confirm the deletion.
2. Open links for both hosts again.
3. Inspect the two rule rows.

Expected:

- Both rules still open app B, the app to which the target last pointed.
- The deleted target's old label does not remain as a stale name in the rule rows.
- The rules are not silently reverted to app A.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T09 — Scope a rule to the sending app

1. Add or edit a rule for `example.com`.
2. Tap **From app**.
3. Select the chat or browser app you will use to send the link.
4. Save the rule.
5. Open `https://example.com/` from that app.
6. Open the same URL from a different app, or through the Android share sheet with no known sender.

Expected:

- The scoped rule applies to links sent by the selected source app.
- Links from another sender do not use that scoped rule.
- If Android does not expose a sender referrer, the source is treated as unknown and only unscoped
  rules can match. Record which behavior the phone produced.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T10 — Fallback browser when the target is unavailable

Prefer disabling a disposable test app over uninstalling an app you need.

1. Create a rule for `example.com` targeting a disposable app.
2. Set **Fallback browser** to a different browser.
3. Disable or uninstall the rule's target app.
4. Open `https://example.com/`.

Expected:

- The fallback browser opens the link.
- Detour does not show a blank sheet or fail to open anything.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T11 — No fallback means the normal app list

1. Clear **Fallback browser** by setting it to **None**.
2. Keep the rule target unavailable.
3. Open `https://example.com/` again.

Expected:

- Detour shows the ordinary app list.
- Detour does not show a blank sheet and does not silently choose the unavailable target.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T12 — Open unruled links directly

1. Keep the downloader feature off.
2. Set **Fallback browser** to your test browser.
3. Turn on **Open unruled links directly**.
4. Open a web URL that no rule matches.
5. Open a web URL that a rule does match.

Expected:

- The unruled URL opens directly in the fallback browser without showing the app sheet.
- The ruled URL still follows its rule.
- No blank screen or dead end appears.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T13 — Direct-open switch remains opt-in

1. Turn **Open unruled links directly** off.
2. Open an unruled web URL.

Expected:

- The normal app sheet appears.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T14 — LinkEngine parity

1. Leave the T01 domain rule in place.
2. Open **Advanced > Experiments > Link engine**.
3. Enable **Use LinkEngine**.
4. Open `https://example.com/`.
5. Repeat T10 with the fallback browser if practical.
6. Turn **Use LinkEngine** off again.

Expected:

- The rule produces the same target as in the default resolver.
- Fallback behavior also matches the default resolver.
- No blank sheet, resolver hang, or different target appears.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T15 — Restore while the rules screen is open

This test checks the race between a saved rule and a background preference reload.

1. Export a settings backup before making a new rule change.
2. Open **Apps & Browsers > Domain rules** and leave that screen open.
3. Save a new rule so the screen contains a value newer than the backup.
4. Without leaving the rules screen, import the older backup from **Advanced > Backup & Restore**.
5. Wait several seconds, then inspect the rule list.

Expected:

- The list follows the restored backup.
- The newly saved rule does not silently reappear after the restore.
- The list does not flip back to the stale pre-restore value.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T16 — Downloader action cleanup

1. Open **Settings > Bottom sheet > Action bar**.
2. Inspect the available options.
3. Open **Settings > Links**.
4. Confirm the Downloader entry is still available there.
5. If the download-label option was previously visible, confirm it still exists in the action-bar
   settings.

Expected:

- Bottom sheet **Action bar** settings no longer contain the duplicate Downloader row.
- **Links > Downloader** still exists.
- The download-label option and the Downloader screen's own enable switch still exist.
- The actual Download action in the bottom sheet still works when a downloadable link is detected.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

### T17 — General sheet regression

1. Open an ordinary link with no matching rule.
2. Tap several apps in the sheet.
3. Try the sheet's back gesture and back button.

Expected:

- The sheet appears promptly.
- Every visible app can be selected.
- Back closes the sheet normally.
- No crash, freeze, or blank sheet occurs.

Result: **PASS / FAIL / BLOCKED**

Notes:

```text
```

## 7. Quick copy-and-paste report

```text
Detour version / beta tag:
Device model:
Android version:

Overall result: PASS / FAIL / BLOCKED

T01 Basic domain rule: PASS / FAIL / BLOCKED
T02 Domain and wildcard scope: PASS / FAIL / BLOCKED
T03 Exact Always choice still wins: PASS / FAIL / BLOCKED
T04 Safe regex rule: PASS / FAIL / BLOCKED
T05 Unsafe regex rejection: PASS / FAIL / BLOCKED
T06 Named target shared by two rules: PASS / FAIL / BLOCKED
T07 Re-point a named target: PASS / FAIL / BLOCKED
T08 Delete a named target: PASS / FAIL / BLOCKED
T09 Scope a rule to the sending app: PASS / FAIL / BLOCKED
T10 Fallback browser when target unavailable: PASS / FAIL / BLOCKED
T11 No fallback means normal app list: PASS / FAIL / BLOCKED
T12 Open unruled links directly: PASS / FAIL / BLOCKED
T13 Direct-open switch remains opt-in: PASS / FAIL / BLOCKED
T14 LinkEngine parity: PASS / FAIL / BLOCKED
T15 Restore while rules screen is open: PASS / FAIL / BLOCKED
T16 Downloader action cleanup: PASS / FAIL / BLOCKED
T17 General sheet regression: PASS / FAIL / BLOCKED

Failures or differences:
1.
2.

Screenshots or video:
Logs attached: YES / NO
```

## 8. What to include for every failure

For a failure, include:

1. The test ID, such as `T10`.
2. The exact app versions, device, and Android version.
3. The steps you performed.
4. What you expected.
5. What actually happened.
6. Whether the problem reproduced on a second attempt.
7. A screenshot or short screen recording when possible.
8. Redacted logs from **Settings > Debug > Logs** after reproducing the issue.

Please do not post an unredacted log unless you are comfortable sharing every URL and app name in it.
The **Redact log** option is recommended.

## 9. Cleanup after testing

- Turn off **Open unruled links directly** if you do not want it enabled.
- Turn off **Use LinkEngine** after the parity test.
- Remove temporary domain rules and named targets.
- Restore your original fallback browser choice.
- Restore or import the settings backup you made before testing if you want to return to your original
  configuration.
- Keep the beta installed until you have reported the results; it may be needed for follow-up tests.
