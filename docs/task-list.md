# Task list

Since 2026-11-21, **new work is tracked here instead of in new GitHub issues.** The original backlog stays
in GitHub issues (milestones M0–M6) and is completed by the commits (`Closes #<n>`) or PRs that close them;
nothing new is added there.

## How to use

- Add a task under its milestone as `- [ ] **T-<n>** Title`. `<n>` is the next number after the highest
  `T-<n>` on `main` **and in open PRs** (`gh pr list --search "T-"`); numbers are never reused. `ciCheck` fails on
  duplicate ids.
- Give it the **same bar as a backlog issue**: testable acceptance criteria as `- [ ]` sub-bullets, plus a
  `Test plan:` line for code tasks. The work must meet them.
- Optional `Blocked by: #<n>` / `T-<n>` sub-line; only unblocked items get picked.
- The maintainer just commits to `main`. Outside contributors claim a task with an early draft PR whose body
  says `Completes T-<n>`; check `gh pr list` first so nobody else has claimed it.
- Mark feature/UX tasks **`needs-approval`**: the plan goes to the user first (see `CLAUDE.md`). Record the
  user's OK under the task as soon as it's given (`Plan approved: …`).
- The commit (or PR) that completes a task ticks it here, moving it to *Done*.
- Follow-ups, tech debt and bugs reported by the user go here too.

## Open

### M0 – Foundation

*(none yet)*

### M1 – Modes & blocking core

*(none yet)*

### M7 – Short-form feeds (from Unreel)

- [ ] **T-8** Always-on Shorts and Reels blocking, outside sessions. `needs-approval`
  - Plan approved: 2026-12-08, an always-on switch in Settings, after T-7.
  - [ ] Settings has a switch per supported app; when on, its short-form feed is blocked with no session
  - [ ] The block screen says why and offers "Go back"; Settings explains how to turn it off
  - Blocked by: T-7
- [ ] **T-9** Instagram Reels rules.
  - [ ] Sanitised Instagram fixtures (Reels tab, a reel opened from a DM, DMs, search, feed) captured on a
    real phone, and rules that pass them
  - Blocked by: T-7, and fixtures from the user's phone

### M6 – Hardening & release

- [ ] **T-6** A blocked app stays visible behind a system permission dialog (found 2026-12-08). `needs-approval`
  - Seen on the API 37 emulator: during a session, opening YouTube for the first time showed its notification
    permission prompt on top of the YouTube home feed. The block screen only appeared after the prompt closed,
    because the prompt's window is the only application window the service sees.
  - [ ] Decide with the user: cover the app right away (the block screen hides the prompt), or keep waiting for
    the prompt to close
  - [ ] If covering: the service also checks the task under a translucent system activity, and the essentials
    allowlist still never blocks the permission controller on its own
  - Test plan: a `BlockDetection` test with a permission-controller window over a blocked app's task, and a
    device check with an app that asks for a permission on first launch

## Done

### M0 – Foundation

- [x] **T-1** Decide on Android Studio's local Gradle changes. The user chose to commit both (2026-11-23).
  - [x] `org.gradle.tooling.parallel=true` (`gradle.properties`) and `gradle/gradle-daemon-jvm.properties`
    (pins the Gradle daemon to Java 25) are either committed in a chore PR or discarded
  - [x] If committed: CI still green, and `CONTRIBUTING.md` names the JDK the daemon uses

### M3 – Automatic modes

- [x] **T-5** A new or edited schedule isn't armed until the app restarts (bug found 2026-11-28).
  - [x] Saving, deleting or reordering a mode reconciles the engine, so the schedule wake-up is armed right away
  - [x] The first mode list at start doesn't cause an extra reconcile (app start already reconciles)
  - Test plan: controller test saves a scheduled mode and expects a `ScheduleWake` at its next opening

### M7 – Short-form feeds (from Unreel)

- [x] **T-7** Block only YouTube Shorts inside a mode, and keep the rest of YouTube working. `needs-approval`
  - Plan approved: 2026-12-08, per-app option inside a mode; on detection, the block screen with "Go back"
    that leaves the feed. Unreel's detection engine is ported into Anchor.
  - [x] A mode can set a supported app to "Only Shorts" instead of the whole app; saved with the mode
  - [x] During that mode's session, the Shorts player shows the block screen; Home, search, subscriptions and
    normal videos keep working
  - [x] "Go back" leaves the feed (Back in the app), and the emergency unlock still works
  - [x] The service reads view IDs only in supported apps and only while feed blocking is in force; no text
  - [x] Onboarding disclosure, Play declaration notes and ADR updated (EN + HI)
  - Test plan: rule and engine tests on sanitised YouTube fixtures (home, search, regular, Shorts), blocker
    tests for the decision, screenshot tests for the editor and block screen, emulator check
  - Done 2026-12-08: emulator check on YouTube 1561317016 (Home, search, a regular video open; the Shorts tab
    and a Short from the Home shelf blocked; Go back and system Back land on Home; emergency unlock opens).
    Subscriptions is covered by the rule tests on its fixture, not on the emulator.

### M6 – Hardening & release

- [x] **T-2** Keep deleted screenshot goldens out of the source tree during verification.
  - [x] Two warm-cache `ciCheck` runs preserved the deletion of a Settings screenshot test and its four PNGs.
  - [x] Removing the remaining baselines made verification fail on all four variants. Explicit recording restored them.
- [x] **T-3** Isolate app lint analysis after K2 crashes resolving classes in app tests.
  - [x] The app uses a lint toolchain so AGP runs its analysis in separate worker processes.
  - [x] Ten consecutive `ciCheck` runs passed with lint analysis forced to execute each time, including unit
    and instrumentation test sources.
- [x] **T-4** Compile with Android SDK 37.1 and update the Compose BOM to 2026.11.01.
  - [x] The Android convention plugin sets the minor API level, and CI installs the matching platform.
  - [x] `ciCheck` and `assembleDebug` passed with the existing screenshot goldens.
