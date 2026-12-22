---
name: task-execution
description: >-
  Execute one implementation task at a time from TASKS.md, verify build/tests,
  and update TASKS.md concisely. Use when working on planned tasks.
---

# Task Execution

## Steps
1. Read only the target task section in `TASKS.md` (use line ranges) and verify its `Dependencies` are `[x]`.
2. Identify the minimum files from `Files Expected` and inspect only those files and direct dependencies.
3. Implement the task cleanly without unrelated refactors or multi-task batching.
4. Run relevant unit tests and build checks (`:app:assembleDebug`, `:app:testDebugUnitTest`).
5. Update the task block in `TASKS.md`:
   - Mark `- [x]`
   - Set `Status: Completed`
   - Record concise `Changed Files`, `Tests Performed` (with counts), `Remaining Issues`, and `Next Available Tasks`.
6. Report only changed files, test results, and blockers, then stop and wait for the next task.
