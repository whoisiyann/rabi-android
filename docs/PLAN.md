# RabiCheck delivery plan

Read the [PRD](PRD.md) for scope and status. Use [shared tasks](TASKS.md) for decisions that affect both clients. Each team can work independently until a step needs the other client.

## Folder structure

```text
Rabi/
  app/src/                 Android client, build variants and tests
  gradle/                  Wrapper and version catalog
  supabase/
    migrations/            Ordered schema, access rules and RPCs
    tests/database/        Local database tests
  database/                Generated types, review tools and field guide
  docs/
    proposal/              Approved scope reference
    mobile/                Android plan, screens, tasks and checks
    web/                   Portal plan, screens, tasks and checks
    project-memory/        Dated handoff and decisions
    archive/               Superseded plans and research
```

The portal source lives in a separate `rabicheck-site` checkout. Keep platform changes in their owning repository. See the [Android tree](mobile/PLAN.md#folder-structure) and [web tree](web/PLAN.md#folder-structure) for entry points.

## Delivery order

| Milestone | Parallel work | Ready to move on when |
| --- | --- | --- |
| 1. Immediate help | Mobile fixes setup exits and prepares offline steps. Reviewers check both languages and uncertain answers. | A fresh install with no signal or permissions reaches safe help. Unapproved rules stay disabled. |
| 2. Trusted directory and guides | Web manages a synthetic clinic and content revision. Mobile handles missing fields, manual search and withdrawal. | A published change appears after refresh. Withdrawn data loses its public action. Listings alone do not enable intake. |
| 3. Reviewable incident | Mobile builds manual entry, correction and a nurse view. Privacy reviewers settle recipient, guardian and recovery rules. | A user can finish without uploading anything. Editing invalidates prior confirmation. AI is independently gated. |
| 4. One clinic intake | Connect a local eligible ABTC, patient submission, staff arrival and receipt refresh. | One synthetic case survives a lost response, a second staff action and a day change without duplicates or cross-clinic disclosure. |
| 5. Release review | Repeat the affected paths on release Android and the intended portal revision. Review clinical sources, privacy, access and failure states. | Record evidence and unresolved exclusions for each requirement. Keep unapproved actions unavailable. |

R08 local education can proceed alongside milestone 1. [Gemini is blocked](ASK_RABI.md#release-decision). Neither AI feature is a dependency for immediate care, manual drafting or clinic lookup.

## How changes travel

- For a shared field, agree on meaning, allowed roles, null handling and failure behavior in [API](API.md). Verify the effective [database contract](DATABASE.md) with local tests before either client depends on it.
- For a visible change, agree on the [screen behavior](DESIGN_SYSTEM.md#target-flow) and link a task to a requirement. Use synthetic fixtures for development. Never use a prototype route to settle an access or clinical decision.
- At handoff, record the client revisions, migration used, actions taken, expected and observed results, and skipped checks. Update the status table only for behavior supported by source. Deployment needs separate evidence.
