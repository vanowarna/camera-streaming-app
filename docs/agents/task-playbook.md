# Task playbook: executing one backlog task

A repeatable recipe. Follow it top to bottom for every task in doc 16.

## Step 1 — Orient (5 min)

- [ ] Read `context.md`, `status.md`, the log tail and the relevant `lessons.md` entries.
- [ ] Confirm that the task's phase is the **current** phase in `status.md` (AGENTS.md H4).
- [ ] Read the task row/section in `docs/16-roadmap-backlog.md` and its input docs.

## Step 2 — Branch

```bash
git fetch origin develop
# first task of a phase:
git switch -c phase/p<N>-<slug> origin/develop
# later tasks of the same phase: continue on the same branch
```

## Step 3 — Plan (write it in the draft PR description)

- Goal (1 line), acceptance criteria (copied), files to touch, test plan, risks.

## Step 4 — Implement in small loops

Edit → build → test → commit (`git commit -s -m "feat(scope): ..."`). Repeat.

## Step 5 — Verify

- [ ] Standard checks (AGENTS.md §2) pass locally
- [ ] Each acceptance criterion has evidence (test name / command output)
- [ ] Self-review of the diff: lifecycle leaks? threads? secrets? hard-coded strings? new permissions?

## Step 6 — Update the agent docs (same PR)

- [ ] `status.md`: active task, PR link, phase progress, blockers
- [ ] `log.md`: append an entry (template inside the file)
- [ ] `lessons.md`: if anything surprised you
- [ ] Design docs / doc 17 if behaviour or decisions changed

## Step 7 — PR into `develop`

```bash
git push -u origin <branch>
```

Open a **draft PR into `develop`** with this body:

```markdown
## What & why
Task <ID>: <goal>

## Changes
- ...

## How to test
1. CI: <which checks prove it>
2. On your phone/computer: <beginner steps>

## Docs
- Updated: <docs>  · ADR: <none / link>

## Checklist
- [ ] CI green  - [ ] Tests added  - [ ] Agent docs updated  - [ ] DCO sign-off
```

## Step 8 — Drive to green

Fix CI failures (reproduce locally first). When green: mark ready for review and post a 3-line summary to the owner.

## Step 9 — After the merge

The next session starts from Step 1 with the next task. When the phase's last task merges: ask the owner to run the **phase exit test**. After they confirm, tag `v0.<N>.0-dev` on `develop`, write `docs/reports/phase-N.md`, and update `status.md` to the next phase.

## Phase report template (`docs/reports/phase-N.md`)

```markdown
# Phase N report — <name>
- Dates: start … end
- Tasks merged: <IDs with PR links>
- Exit test: <what the owner did, result>
- Metrics: <test counts, CI time, APK size, etc.>
- Deviations from plan + why
- Lessons (link to lessons.md entries)
- Ready for: Phase N+1
```
