# AGENTS.md — Rules for AI coding agents (source of truth)

This file applies to every AI agent working in this repo (Claude Code, Copilot, Codex, others). `CLAUDE.md` points here. If anything here conflicts with a doc in `docs/`, **this file wins for process**; `docs/` wins for product/technical behaviour.

## 0. Start of every session (mandatory, in this order)

1. Read `docs/agents/context.md`: the project in one page.
2. Read `docs/agents/status.md`: the current phase, the active task and blockers.
3. Read the last ~5 entries of `docs/agents/log.md`.
4. Skim `docs/agents/lessons.md` for gotchas related to your task.
5. Open your task in `docs/16-roadmap-backlog.md` and read only the docs it lists as inputs.

If the owner's request isn't a backlog task, say so, then do it the same way (branch, checks, log).

## 1. Hard rules

| # | Rule |
|---|---|
| H1 | **One phase = one branch = one PR into `develop`** (D-72). Branch: `phase/p<N>-<slug>`. Inside it, **one commit (or a small series) per task**, with the task ID in the message, e.g. `feat(server): add RTSP adapter (P2-T03)`. Fixes outside a phase use `fix/`, `docs/`, `ci/` or `chore/` branches, also PR'd into `develop`. |
| H2 | **Never open a PR to `main`.** The only PR to `main` is the tested v1.0.0 release (`release/1.0.0`), opened when the owner explicitly asks. (D-70) |
| H3 | Never push directly to `develop` or `main` unless the owner explicitly says so for that change. |
| H4 | Do not start the next **phase** until the owner confirms the current phase's exit test passed. |
| H5 | No new dependency, permission, network call, port, or protocol default without an ADR in `docs/adr/` (doc 10 §7). |
| H6 | No telemetry, analytics, ads, Google Play services, Firebase or cloud calls. Ever. (D-25, D-34) |
| H7 | No stealth features (hidden notification, hidden icon, fake screen-off). (D-26) |
| H8 | Never commit secrets, keystores (`*.jks`, `*.keystore`), `local.properties`, `.env`, or credentials in logs/tests. |
| H9 | Never disable, skip or weaken a test, lint rule or CI check to get green. Fix the cause or explain in the PR. |
| H10 | Commits: Conventional Commits + DCO sign-off (`git commit -s`). PR title = Conventional Commit. |
| H11 | Every PR updates `docs/agents/status.md` and appends to `docs/agents/log.md`. Add to `lessons.md` when you learned something non-obvious. |
| H12 | Mark anything you could not verify with `[VERIFY]`. Never present a guess as a fact. |

## 2. Task workflow

```text
git switch develop && git pull origin develop
git switch -c phase/p2-streaming-core   # once per phase
# implement in small commits (git commit -s)
# run the task's Verify commands + the standard checks (below)
# update docs/agents/status.md + log.md (+ lessons.md, + any doc whose behaviour changed)
git push -u origin phase/p2-streaming-core
# open ONE DRAFT PR per phase into develop (.github/pull_request_template.md), list every task ID
# push each task's commits to the same branch; fix CI until green
# when all tasks are green: mark ready; merge (squash) only if the owner authorized the phase, else wait for the owner
```

### Standard checks before every push

| Area | Command |
|---|---|
| Android format + lint | `cd android && ./gradlew spotlessCheck detekt lintDebug` |
| Android unit tests | `cd android && ./gradlew testDebugUnitTest` |
| Android build | `cd android && ./gradlew :app:assembleDebug` |
| Conformance (when server/stream code changes) | `cd android && ./gradlew :core:server:integrationTest` |
| iOS (when `ios/` changes) | `cd ios && swiftlint --strict` (build/test runs in CI on macOS) |
| Docs | Links and Markdown render; tables aligned |

Commands that don't exist yet (early phases) are skipped. Say so in the PR.

**Sandbox without Google/JitPack access?** Android modules can't build locally. Run `tools/dev/local-check.sh apply` (Spotless + pure-Kotlin unit tests) and let GitHub Actions build the Android modules. Read CI logs with the GitHub tools. See `docs/agents/lessons.md` L-006.

## 3. PR description must contain

1. Task ID and goal.
2. What changed (short bullets).
3. **How to test**: steps a beginner can follow on a phone/computer, and which CI checks prove it.
4. Docs updated (list) and ADRs added.
5. Risks / follow-ups.

## 4. Definition of done (task)

- [ ] Acceptance criteria from doc 16 all met, each one with evidence (test name, command output or screenshot)
- [ ] CI green on the PR
- [ ] Tests added for new logic; a regression test for every bug fix
- [ ] `docs/agents/status.md` + `log.md` updated
- [ ] Affected design docs updated (behaviour changes, new decisions → doc 17)
- [ ] No H-rule violated

## 5. Architecture guard-rails (short form of doc 10 §6)

- Features talk to `:core:*` interfaces only; never import RootEncoder, Camera2 or MediaCodec in `:feature:*`.
- Only `StreamController` mutates the stream state; everything else sends events.
- No `GlobalScope`; no blocking on Main; coroutines are bound to lifecycle scopes.
- User-visible strings go in resources. Colours and sizes come from `:core:designsystem` tokens.
- The streaming engine lives in the foreground service, not the Activity.

## 6. Where things are

| Need | Look in |
|---|---|
| What to build next | `docs/agents/status.md` → `docs/16-roadmap-backlog.md` |
| Feature behaviour / acceptance | `docs/02-feature-spec.md` |
| Module boundaries, threads, states | `docs/03-system-architecture.md` |
| Android specifics | `docs/08-android-design.md` |
| CI YAML references | `docs/12-ci-cd-spec.md` |
| Decisions (D-xx) and ADRs | `docs/17-risks-decisions.md`, `docs/adr/` |
| Agent best practices | `docs/agents/best-practices.md` |
| Gotchas | `docs/agents/lessons.md` |

## 7. When stuck

- If you are blocked by something only the owner can do (GitHub settings, a phone test, an account), stop and write exactly what is needed in `status.md` → Blockers and in the PR.
- If a spec is wrong or contradictory: propose the fix in the PR, update the doc, and record the decision in doc 17.
- After two failed approaches to the same CI failure, stop, record both attempts in the log, and ask.
