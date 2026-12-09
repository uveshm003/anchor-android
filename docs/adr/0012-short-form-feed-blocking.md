# 12. Short-form feed blocking reads view IDs in supported apps only

Date: 2026-12-08 · Status: Accepted · Tasks: T-7, T-8 (T-9 builds on it)

## Context

A mode can block YouTube Shorts while the rest of YouTube keeps working (T-7, the feature of the user's Unreel
app, now moving into Anchor), or all the time from Settings (T-8). Shorts runs in the same activity as YouTube Home (`Shell$HomeActivity`), so the
package name that ADR 0006 relies on isn't enough. The service has to look at the layout.

Docs checked 2026-12-08:
- `AccessibilityService.setServiceInfo()`: "this method can be called any time to dynamically change the service
  configuration", event types and flags included
  (https://developer.android.com/reference/android/accessibilityservice/AccessibilityService).
- `FLAG_REPORT_VIEW_IDS` "requests that the `AccessibilityNodeInfo`s obtained by an `AccessibilityService`
  contain the id of the source view"; it is not set by default
  (https://developer.android.com/reference/android/accessibilityservice/AccessibilityServiceInfo).
- `GLOBAL_ACTION_BACK`: "Action to go back."
- Play's AccessibilityService API policy: an app that isn't an accessibility tool needs a prominent in-app
  disclosure with affirmative consent, and a Play Console declaration with a video of that disclosure.
  Deterministic, rule-based automation is allowed; autonomous actions are not
  (https://support.google.com/googleplay/android-developer/answer/10964491).

## Decision

- **Rules, not guesses.** `core:feeds` (pure Kotlin) holds Unreel's detection engine and bundled JSON rules per
  app and app version: matchers on view ID, class name and node flags, searched within 512 nodes and 32 levels.
  A version without its own rules falls back to the newest rule marked `stableAcrossVersions`, so a YouTube
  update doesn't quietly switch blocking off. Rules are tested against sanitised fixtures from real versions.
- **Per mode.** `AppPolicy.feeds` lists the apps whose feed a mode blocks. An app the mode blocks whole ignores
  it. The mode editor shows a switch for each supported app that is installed.
- **Or all the time.** Settings has an "Always block" switch per supported app that is installed. The setting
  reaches the blocker the way a policy does, so the blocker never reads `core:data` (ADR 0003):
  `Environment.alwaysBlockedFeeds`, then a `GuardFeeds` command on every reconcile, and a settings change
  reconciles at once. Outside a session the block screen has no exit rule and no emergency unlock: it says to
  turn the switch off in Settings, and Go back works the same. Block attempts are only counted in sessions.
- **Read as little as possible, and only when needed.**
  - The service asks for layout events (`TYPE_WINDOW_CONTENT_CHANGED`, `TYPE_VIEW_SCROLLED`) and
    `FLAG_REPORT_VIEW_IDS` through `setServiceInfo` only while a feed is blocked, by the session's mode or by
    the always-on setting. Otherwise it is back to window changes only, as declared in its XML config.
  - It reads the node tree only of a visible app whose feed is blocked. It copies view IDs, class names,
    visibility, scroll and selection state and bounds: never text or content descriptions. It gives up past
    512 nodes, 40 levels, or a child from another app.
  - Layout events reuse the last result for 400 ms per app; a window change always checks again.
  - Nothing is stored beyond the existing block-attempt count, and nothing leaves the phone.
- **On detection** the block screen (ADR 0006) says the feed is blocked and offers **Go back** instead of
  Go home. Go back, or system Back, closes it and leaves a request, valid for 3 s, that makes the service press
  Back once in that app (`GLOBAL_ACTION_BACK`) instead of covering it again. Emergency unlock stays.
- **Package visibility:** `service:blocker` declares `<queries>` for the supported packages only, to read
  their version code. No `QUERY_ALL_PACKAGES`.

## Consequences

- The onboarding disclosure and the service description say that, while Shorts are blocked (in a mode or all
  the time), the service also reads the layout IDs of YouTube's screen, never its text (English and Hindi).
- Battery: on the API 37 emulator, Anchor's debug build used about 1.3 % CPU while a regular video played in a
  session that blocks Shorts. Sessions without feed blocking get the same events as before.
- Detection fails open. If a YouTube redesign breaks both the version rule and the stable fallback, Shorts stays
  visible until the rules are updated; the rest of YouTube is never blocked by mistake.
- With the always-on switch on, the service reads YouTube's layout whenever YouTube is on screen, not only
  during sessions. T-9 adds Instagram Reels rules and its package to `<queries>`.

## Play declaration notes

For the Accessibility API declaration in Play Console (M6, Play readiness):
- **Purpose:** digital wellbeing. During a focus session the user starts, cover the apps they chose to block;
  when a mode or the user's always-on setting blocks a short-form feed, detect that feed in the supported app
  and cover it.
- **Data accessed:** which app each window shows; for a supported app with feed blocking on, the view IDs and
  class names in that app's window. No text, no content descriptions, no input.
- **Collected or shared:** nothing. No `INTERNET` permission; everything stays on the device.
- **Actions:** show Anchor's block screen; press Back once after the user taps "Go back". Both are
  deterministic and follow the user's own settings.
- **Disclosure video:** onboarding's disclosure and consent, then the YouTube Shorts switches in the mode
  editor and in Settings.
- Once Anchor is on Play, a change to what the service reads needs the new disclosure shown to existing users
  before the service reads it.
