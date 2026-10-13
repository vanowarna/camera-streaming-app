# CLAUDE.md

**Read [`AGENTS.md`](AGENTS.md) first. It is the source of truth for how to work in this repo.**

Quick start for Claude Code sessions:

1. `docs/agents/context.md`: what Afterlens is, the key decisions, the repo map.
2. `docs/agents/status.md`: the current phase, the next task, blockers.
3. `docs/agents/log.md`: what happened recently (newest at the bottom).
4. `docs/agents/best-practices.md` and `docs/agents/lessons.md` before you write code.

Key reminders:

- One phase = one branch (`phase/p<N>-<slug>`) = one **draft PR into `develop`**; one commit per task with the task ID. **Never open a PR to `main`** (only the tested v1.0.0 release goes there, and only when the owner asks).
- Commit with `git commit -s` (DCO) and Conventional Commit messages.
- Update `docs/agents/status.md` and append to `docs/agents/log.md` in every task PR.
- The owner is new to mobile development. Write "How to test" steps a beginner can follow.
