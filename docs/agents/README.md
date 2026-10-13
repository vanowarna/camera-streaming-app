# Agent handbook (`docs/agents/`)

Working memory for AI agents. Agents start each session cold, so these files hold what a new session needs: the project in one page, where work stands, what happened, and what we learned.

| File | Purpose | Update rule |
|---|---|---|
| [context.md](context.md) | The project summarized: goals, key decisions, repo map, glossary pointers | When a key decision or the repo layout changes |
| [status.md](status.md) | **Current state**: phase, active/next task, open PRs, blockers, waiting-on-owner | Every task PR, and at every phase start/end |
| [log.md](log.md) | Append-only chronological work log (one entry per session/task) | Every task PR (append, never rewrite history) |
| [best-practices.md](best-practices.md) | How to work well here: process, coding, testing, git, communication | When a practice proves itself or fails |
| [lessons.md](lessons.md) | Gotchas and surprises (build issues, device quirks, CI traps) with fixes | Whenever something cost more than ~15 minutes |
| [task-playbook.md](task-playbook.md) | Step-by-step recipe for executing one backlog task, with templates | When the workflow changes |

Rules: keep files short and factual; link to the design docs instead of copying them; newest log entries at the **bottom**; dates in ISO format (YYYY-MM-DD).
