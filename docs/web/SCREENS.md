# Portal screens and navigation

[W01 and W02](../PRD.md#web-dashboard) govern access. Use [Rabi design guidance](../DESIGN_SYSTEM.md) for appearance. The table describes the authenticated workspace. **New** means a portal screen is missing. **Changed** explains a gap to close. Browser Back must never restore private data after sign-out.

| Screen and purpose | Actions → destination | Back or cancel | Empty | Loading | Error | Offline |
| --- | --- | --- | --- | --- | --- | --- |
| Sign-in · establish access | Submit → resolve role → permitted workspace | Return to public site | Prompt for work account | Disable repeat submits | Generic sign-in failure, no role details | Disable sign-in, retry |
| Directory · Health Office and Admin | Search → select listing → clinic review | Restore filters | Clear search | Show pending list | Retry, keep publication controls locked | Disable changes |
| Clinic review · **Changed** distinguish intake from publication | Verify draft → publish or withdraw → refresh directory. Review intake separately | Confirm discard → list | Missing evidence blocks verification | Lock save | Explain stale or in-use state, reload | No optimistic publish |
| Staff access · Admin only | Pick published ABTC → assign confirmed account or change access → review result | Cancel → clinic | No assigned accounts | Disable duplicate change | Recheck role and clinic | No local changes |
| Guide library · **New** manage reviewed content | Filter language and topic → editor. Select published revision → withdrawal review | Return to workspace | Offer draft to permitted user | Keep filters | Retry read | Disable publication |
| Guide editor · **New** review both languages | Edit source and steps or tips → preview → submit approved revision → library | Confirm unsaved changes | Missing source blocks release | Lock publish | Reload version conflict | Do not queue save |
| Clinic profile · **Changed** add hours to phone review | Edit own contact → confirm → refresh. Supply update has a separate review | Cancel → last confirmed profile | Missing hours marked unknown | Lock changed action | Reload latest values | No cached success |
| Queue · **New** see assigned submissions | Select dated ticket → case | Close detail → queue | No waiting cases | Mask rows until access confirmed | Denied → clear workspace | Clear patient list, retry |
| Case · **New** verify arrival and progress | Review submitted facts → verify → permitted [event](../DATABASE.md#queue-invariants) → refreshed case or queue | Close and clear case | No case → refresh list | Lock event buttons | Conflict → reload. Mismatch → hold for review | Clear detail, no background action |

## Workflow details

- Keep role and assigned clinic visible. Admin tools must not expose patient narratives. Staff should see only enough information to select a case before opening details.
- Confirm the affected clinic, account or revision before a consequential change. After a dialog closes, return focus to the initiating control. On success, announce the resulting state.
- On narrow screens preserve ticket, clinic date, status and action labels. Move secondary columns into an accessible detail panel. Keep keyboard order consistent with visual order.
- Sign-out, expiry or revocation clears the session and private workspace and returns to sign-in. If a pending request returns later, ignore it. Never recover a case from a URL alone.
