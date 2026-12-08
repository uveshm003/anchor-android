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
