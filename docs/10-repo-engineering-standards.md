# 10 — Repository & Engineering Standards

| Field | Value |
|---|---|
| Purpose | Monorepo layout, branching, commits, code style, review rules, ADRs and how AI agents work here |
| Status | Approved |
| Version | 1.0.0 |

## Decisions

| ID | Decision |
|---|---|
| D-40 | **Monorepo**: `android/`, `ios/`, `docs/`, `tools/`, `.github/`. |
| D-41 | **Branching: `main` (released) ← `develop` (integration) ← `feature/*`, `fix/*`, `docs/*`, `chore/*`, `ci/*`.** Every task gets its own branch from `develop` and a PR back into `develop`. **`main` receives a PR only when development is genuinely finished and tested** (the v1.0.0 release, after the P10 exit test). Until then all work, phase tags and pre-releases (`v0.x`) live on `develop`. After v1.0, each stable release goes `release/x.y.z` → `main` with a tag, then is merged back into `develop`. |
| D-42 | **Conventional Commits**, enforced in CI on PR titles (squash merge uses the PR title). |
| D-43 | Squash-merge into `develop`; merge commit (no squash) for `release/*` → `main`. |
| D-44 | SemVer `MAJOR.MINOR.PATCH`; Android `versionCode = MAJOR*10000 + MINOR*100 + PATCH`. |
| D-45 | DCO sign-off (`git commit -s`) is required; checked by a CI job. |

## 1. Repository layout

```text
.
├── android/                 # Gradle project (doc 08)
├── ios/                     # XcodeGen project (doc 09)
├── docs/                    # these documents + adr/
│   └── adr/0001-*.md
├── tools/
│   ├── conformance/         # RTSP conformance scripts (ffprobe/ffmpeg), test clips
│   └── fuzz/                # fuzz corpora
├── fastlane/                # (Phase 10+)
├── .github/
│   ├── workflows/
│   ├── ISSUE_TEMPLATE/
│   ├── pull_request_template.md
│   ├── CODEOWNERS
│   └── dependabot.yml / renovate.json
├── AGENTS.md  CLAUDE.md
├── README.md  LICENSE  NOTICE  CONTRIBUTING.md  SECURITY.md  CODE_OF_CONDUCT.md
└── CHANGELOG.md
```

## 2. Branch workflow (step by step)

```mermaid
gitGraph
  commit id: "init"
  branch develop
  commit id: "docs"
  branch feature/p1-t01-gradle-skeleton
  commit id: "feat: skeleton"
  checkout develop
  merge feature/p1-t01-gradle-skeleton
  branch feature/p1-t02-ci
  commit id: "ci: android"
  checkout develop
  merge feature/p1-t02-ci
  branch release/0.1.0
  checkout main
  merge release/0.1.0 tag: "v0.1.0"
```

1. `git switch develop && git pull`
2. `git switch -c phase/p<N>-<slug>`, e.g. `phase/p2-streaming-core` (one branch per phase, D-72; one commit per task with the task ID)
3. Commit small, signed-off Conventional Commits.
4. Push and open a PR into `develop` (draft until CI is green).
5. CI green + review → squash-merge → delete the branch.
6. When a phase is complete: tag `develop` as `v0.N.0-dev` (a restore point) and update `docs/agents/status.md` + `log.md`.
7. **No PRs to `main` during development.** The first PR to `main` is `release/1.0.0`, opened only after the P10 exit test passes on real phones. Pre-releases (e.g. MVP `v0.1.0`) are tagged on `develop`.

Branch names: `feature/`, `fix/`, `docs/`, `chore/`, `ci/`, `refactor/`, `test/`, `release/`, `hotfix/` (from `main`).

## 3. Branch protection (set in GitHub Settings → Branches → Rulesets)

| Rule | `main` | `develop` |
|---|---|---|
| Require PR | ✅ | ✅ |
| Required approvals | 1 (the owner) | 0 at first (solo), 1 once there are contributors |
| Required status checks | all CI jobs | all CI jobs |
| Require branch up to date | ✅ | ✅ |
| Block force-push / deletion | ✅ | ✅ |
| Require linear history | ❌ (release merges) | ✅ (squash) |
| Require signed commits | Optional (v1) | Optional |

## 4. Commits

`<type>(<scope>): <summary>`. Types: feat, fix, docs, test, refactor, perf, build, ci, chore, revert. Scopes: `android`, `ios`, `server`, `camera`, `stream`, `ui`, `docs`, `ci`, `deps`.
Example: `feat(server): add RTSP digest authentication`.

## 5. Code style and static analysis

| Area | Tool | Gate |
|---|---|---|
| Kotlin format | ktlint via Spotless (`./gradlew spotlessCheck`) | CI fails on diff |
| Kotlin smells | detekt with `config/detekt/detekt.yml`, baseline only for generated code | CI fails on new issues |
| Android | Android Lint (`lintDebug`), `warningsAsErrors` for security categories | CI |
| Swift | SwiftLint (strict) + `swift-format` | CI |
| Markdown | markdownlint-cli2 + lychee link check | CI |
| YAML / Actions | actionlint | CI |

## 6. Architecture rules (enforced by review + tests)

1. Features never import RootEncoder, Camera2 or MediaCodec classes; only `:core:*` interfaces.
2. Only `StreamController` mutates the stream state.
3. No `GlobalScope`; coroutines are tied to service/ViewModel scopes.
4. No blocking calls on Main (StrictMode on in debug).
5. Public APIs in `:core:*` have KDoc.
6. Every bug fix comes with a regression test.
7. User-visible strings live in `strings.xml` / `Localizable.xcstrings`.

## 7. ADR process

Use `docs/adr/NNNN-title.md` (MADR format: context, decision, consequences, status). An ADR is needed for: a new dependency, a protocol/default change, a min-SDK change, or a security-relevant change. The ADR index lives in doc 17.

## 8. PR template (`.github/pull_request_template.md`)

```markdown
## What & why
<!-- Task ID (e.g. P2-T03) and a short description -->

## How to test
<!-- Commands, or steps on a phone -->

## Checklist
- [ ] CI green
- [ ] Tests added/updated
- [ ] Docs updated (which doc?) / ADR added if needed
- [ ] No secrets, no telemetry, no new permissions (or justified)
- [ ] Commits signed off (DCO)
```

## 9. CODEOWNERS

```text
*              @vanowarna
/docs/07-*     @vanowarna
/.github/      @vanowarna
```

## 10. AGENTS.md / CLAUDE.md

These files are checked in at the repository root (`AGENTS.md` is the source of truth; `CLAUDE.md` points to it). Agent working memory lives in `docs/agents/` (context, status, log, best practices, lessons, task playbook). Summary of the rules:

- Read `docs/16-roadmap-backlog.md` and work on **exactly one task ID** per branch/PR.
- Branch from `develop` with the naming convention; never push to `main` or `develop` directly.
- Before pushing: run the task's verification commands (format, lint, unit tests, build).
- Don't add dependencies, permissions or network calls without an ADR.
- Update docs when behaviour changes; mark unknowns `[VERIFY]`.
- Never commit secrets, keystores or `local.properties`.
- Write PR descriptions with the template, including "How to test" steps a beginner can follow on a phone.
