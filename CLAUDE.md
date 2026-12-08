# Anchor: Claude Code guide

Android app (Kotlin + Jetpack Compose, minSdk 31, target 37). Tap the phone on an NFC sticker or QR
"anchor" to start a focus mode that blocks chosen apps; tap again to end it. On-device only.
**Source of truth: `docs/PROJECT_BRIEF.md`.** Architecture: `docs/architecture.md`. Decisions: `docs/adr/`
(UDF: [ADR 0002](docs/adr/0002-state-management-and-udf.md); engine: [ADR 0003](docs/adr/0003-engine-command-pattern.md)).

## Start / resume a session
1. Read this file and `docs/PROJECT_BRIEF.md`.
2. `git log --oneline -10 origin/main`, `docs/task-list.md`, `gh issue list --milestone "<current>" --state open`
   and `gh pr list --state open` (usually only Dependabot).
3. Continue with the next unblocked item. Work items are the task list plus the backlog issues still open.
4. The MVP is done (`v0.1.0`, [`docs/mvp.md`](docs/mvp.md)). Next: its deferred list, then M3–M6.

## Commands
- `./gradlew spotlessApply ciCheck`: local gate, identical to CI (format, detekt, lint, tests, screenshots, Kover, no-INTERNET check)
- `./gradlew assembleDebug` / `installDebug`
- `./gradlew recordRoborazziDebug`: re-record screenshot goldens after an intended UI change
- `./gradlew :core:engine:test`, `./gradlew :<module>:testDebugUnitTest`
- `python3 scripts/module-graph.py`: regenerate the module graph after changing module dependencies (`ciCheck`
  fails if it is stale)
- `./gradlew connectedDebugAndroidTest`: on device. If the phone is asleep:
  `adb shell input keyevent KEYCODE_WAKEUP && adb shell wm dismiss-keyguard`

## Architecture rules
- UI (Compose + ViewModel) → domain/engine → data (repositories) → sources. UDF: one
  `StateFlow<UiState>` per ViewModel, actions are functions, one-off effects via `Channel`.
- `core:engine` is pure Kotlin: `reduce(EngineState, Input, Environment) -> Transition(state, commands,
  outcome)`. Adapters only `submit` inputs and execute commands through the `core:engine` ports; they never
  depend on `core:data` (ADR 0003).
  No business logic in composables, services or receivers.
- Persist session state **before** running side effects. One active session. Automatic triggers
  never override a manual/anchor session. Essentials (dialer, emergency, launcher, system UI, Anchor)
  are never blocked. Emergency unlock and recovery are always reachable.
- Inject dispatchers, `Clock` and platform managers; prefer fakes over mocks.
- Features never depend on each other. Build config lives in `build-logic/` convention plugins.
- Verify platform APIs on developer.android.com before use; record decisions as ADRs.

## How work lands (since 2026-12-08)
**Commits straight to `main`, PRs only now and then.** The user stopped the issue → fix → PR routine on
2026-12-08.

- **Work items:** `docs/task-list.md` and the backlog issues still open (M0–M6). **Never create new GitHub
  issues**: new work, follow-ups, tech debt and bugs the user reports go into `docs/task-list.md`, with
  testable acceptance criteria.
- **Commit to `main`:** one feature or fix is one to a few meaningful Conventional Commits
  (`feat(modes): … (T-<n>)`, or `(#<n>)` for a backlog issue, with `Closes #<n>` in the body to close it).
  Every commit builds; no filler commits. Run `./gradlew spotlessApply ciCheck` before every push, then check
  `ci` on `main` (`gh run list --branch main -L 3`). A red `main` gets fixed before anything else.
- **PRs on occasion:** when the user asks for one, or for a change that deserves a CI run before it lands (a
  toolchain or major dependency upgrade, release signing, a `policy-risk` change). Merge with rebase. Merge
  Dependabot PRs once `ci` is green.
- **Features and UX need the user's OK first:** for any user-facing feature, screen, behaviour change or
  product/UX decision (including a fix, perf change or ADR that changes what the user sees or can do), post
  the plan in chat and wait for approval before writing code. Record the OK as a `Plan approved: …` line under
  the task in `docs/task-list.md`. While waiting, take the next item that doesn't need approval; if there is
  none, stop and report. Tests, build tooling, refactors and docs proceed without asking.
- **No review step:** no `/code-review`, no reviewer subagent, no review rounds (user decision, 2026-11-21).
  The local gate and CI are the quality bar.
- **End of a milestone:** tag `v0.<m>.0`, update the README roadmap, report to the user with device tests.

(This overrides the brief's process: §4.2's issue forms, §4.3's squash-only setup, §5's issue → branch → PR →
review → squash loop, §6's review subagent and issue-only inputs, "bugs I report become issues", "GitHub issues
are the source of truth", and §8's "keep working". The brief file stays unchanged; process overrides live here,
ADRs cover architecture and platform decisions.)

## Definition of done
Acceptance criteria met with tests; `ciCheck` green; screenshots for UI (light/dark, phone/tablet);
strings in English + Hindi; accessible (content descriptions, 48 dp, 200 % font); on `main` with `ci` green.

## Don'ts
- No `INTERNET` permission, analytics, crash SDKs, accounts or backend. Never strip a dependency's
  INTERNET with `tools:node="remove"`; stop and ask.
- No `QUERY_ALL_PACKAGES`, no polling, no always-on foreground service without an ADR.
- Never get green by deleting/skipping tests, lowering thresholds, lint/detekt baselines or `@Suppress`.
- No force-pushes or history rewrites on `main`; never create or commit a keystore.
- No new GitHub issues (use `docs/task-list.md`). Merge the occasional PR with **rebase**, never squash.
- No `Co-Authored-By` trailers or "Generated with Claude Code" lines in commits or PRs.
- Ask the user before: implementing any feature/UX work (plan first), merging strict-mode uninstall protection, any `policy-risk` trade-off, a
  dependency that adds INTERNET, release signing, or after 3 identical CI failures.
