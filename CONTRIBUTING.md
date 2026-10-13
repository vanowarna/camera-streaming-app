# Contributing to Afterlens

Thanks for helping! Afterlens is a small volunteer project. These rules keep it healthy.

## Before you start

1. Read the [documentation index](docs/README.md), especially the [feature spec](docs/02-feature-spec.md) and [architecture](docs/03-system-architecture.md).
2. Check the [roadmap](docs/16-roadmap-backlog.md) and open issues. For anything bigger than a small fix, open an issue first so we can agree on the approach.
3. Security problems: **do not open a public issue.** Follow [SECURITY.md](SECURITY.md).

## Branches and pull requests

- `main` holds released code only. **All PRs go to `develop`.**
- Branch from `develop`: `fix/<slug>`, `feature/<slug>`, `docs/<slug>`, `ci/<slug>`, `chore/<slug>`.
- The PR title must be a [Conventional Commit](https://www.conventionalcommits.org/), e.g. `fix(server): handle empty CSeq`. We squash-merge, so the title becomes the commit message.
- Fill in the PR template, especially **How to test**.
- CI must be green. Never disable tests or checks to get there.

## Sign your commits (DCO)

We use the [Developer Certificate of Origin](https://developercertificate.org/) instead of a CLA. Add a sign-off to every commit:

```bash
git commit -s -m "fix(server): handle empty CSeq"
```

This adds `Signed-off-by: Your Name <you@example.com>` and certifies that you have the right to submit the code under the project licence (Apache-2.0).

## Code standards

- Kotlin: formatted with ktlint (via Spotless) and checked with detekt and Android Lint. Run `cd android && ./gradlew spotlessApply detekt lintDebug testDebugUnitTest` before pushing.
- Follow the architecture rules in [doc 10 §6](docs/10-repo-engineering-standards.md): features use `:core:*` interfaces only; only `StreamController` changes stream state.
- Add tests for new logic and a regression test for every bug fix.
- No new dependencies, permissions or network calls without an [ADR](docs/adr/).
- **Never** add telemetry, ads, tracking, Google Play services or hidden-recording features.

## AI-assisted contributions

Allowed. You are responsible for every line: review it, test it, and make sure it follows these rules. AI agents working in this repo must follow [AGENTS.md](AGENTS.md).

## Reporting bugs

Use the **Bug report** issue form and attach the in-app diagnostics export when available. For device-specific camera problems, use the **Device report** form.
