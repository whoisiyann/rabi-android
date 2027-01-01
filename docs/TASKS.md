# Shared decisions and integration tasks

Pick implementation work from [Android tasks](mobile/TASKS.md) or [web tasks](web/TASKS.md). This list owns only decisions and tests that cross those boundaries. The [delivery plan](PLAN.md) gives the order. The [PRD](PRD.md#feature-status) records current capability.

**Open** needs a decision or evidence. **Waiting** needs the listed dependency. **Blocked** keeps the affected behavior disabled. A role below identifies the reviewer needed.

| ID | State | Requirement and work | Completion evidence |
| --- | --- | --- | --- |
| S01 | Open | R02, R03, W01 · Clinical and language reviewers check the DOH revision, examples, fallback, reminders and both translations. | Dated approval per revision and locale. Include an ambiguous case that yields no category. |
| S02 | Open | R04, W01, W02 · Health Office and engineering agree how accreditation, hours, pins and listing types are checked. | A synthetic listing, a verified clinic and an eligible clinic have distinct public actions and readable labels. |
| S03 | Open | W01, W02 · Confirm the portal checkout and who can authorize staff. Keep current Admin-only assignment until resolved. | Record the target revision, role matrix, allowed action and denied counterpart for each role. |
| S04 | Open | R05–R07, W02 · Privacy and clinic leads settle guardian authority, consent, retention, loss of session and correction. | Approve the fields and [recovery boundary](SECURITY.md#release-gates) for both clients. No real intake before approval. |
| S05 | Waiting on S02–S04 | R06, R07, W02 · Pair the two clients against the same isolated test contract once M06, M07 and WQ2 are ready. | Capture one ticket, identical replay, changed position, verified arrival, closed case and a denied second clinic. |
| S06 | Open | R05 · Assess the separate summary processor and a facts-only evaluation set. | Record consent, retention and rejection criteria. Keep manual drafting available if declined or unavailable. |
| S07 | Blocked | R08 · Ask Rabi with Gemini remains **Blocked pending approval**. | Satisfy the [release decision](ASK_RABI.md#release-decision) before revisiting public access. Local education can proceed. |

## Ready for review

Link the task ID to its requirement, changed files and relevant tests. Include a failure or cancellation case. For shared behavior, identify what each client observed after refresh. List any missing environment or reviewer explicitly. Recheck [open questions](PRD.md#open-questions) before changing scope.
