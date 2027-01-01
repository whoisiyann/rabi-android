# Android screens and navigation

Use the [mobile plan](PLAN.md), [shared design system](../DESIGN_SYSTEM.md) and [current graph](../../app/src/main/res/navigation/onboarding.xml) together.

## Screen table

This table defines intended behavior. See [PRD](../PRD.md#mobile-app) for what exists. **New** fills a missing screen. **Changed** fixes a gap in an existing surface. Each label includes the reason. Local screens render immediately and have no network spinner. Back closes the keyboard or top sheet first. Preserve non-sensitive state. Confirm before discarding private edits.

| Screen and purpose | Actions → destination | Back | Empty | Loading | Error | Offline |
| --- | --- | --- | --- | --- | --- | --- |
| Welcome and tour · reach help early | First aid → aid. Tour or Skip → town. Returning user → Home | Previous step or exit | Default language | Show local welcome | Skip tour | All local |
| Town · choose area | Manual picker or optional locate → confirm area → Getting Started | Prior step | All Pangasinan | Keep manual option | Denied → manual | Keep prior choice or continue without a filter |
| Getting Started · **Changed** replace pending shortcuts | Centers → directory. Guide → guide. First aid → aid. Finish → Home | Town before completion | Show shortcuts | Local | Offer Home | Keep local exits |
| Home and Quick actions · **Changed** separate report from chat | First aid, Centers, Guide, Ask, timer or emergency → named view. Start check → checker only when approved. Report → incident | Close sheet, then exit Home | Hide missing posts | Refresh card only | Hide failed teaser | Keep aid and timer |
| First aid and timer · **Changed** release lacks the full steps | Show reviewed steps. Skin timer → steps on stop. Centers → map | Caller, reuse existing Centers | Bundled care prompt | Local | Show safe fallback | Keep reviewed steps local |
| Checker · **Changed** avoid forced categories | Animal → contact → body area → clarification if needed → guidance | Previous answer | Ask next input | Local | Unclear → urgent help | Use reviewed local rules only |
| Guidance · **New** show reviewed explanation separately | Aid, Centers or optional incident → named view | Edit answers | No match → assessment | Show help first | Withhold result | No valid revision → aid |
| Guide, posts and reader · **Changed** handle missing reminders | Topic or post → reader. Source → browser. Reminders → reviewed guide | Return to list | Explain no publication | Keep aid visible | Retry or local aid | Local guide only |
| Centers list, map and filters · find a clinic | Search, area or filters → results. Row or pin → details | Close selection then caller | Clear filters | Keep prior rows | Retry, show stale status | Keep the outline and any in-memory rows. If none, offer Retry and First aid. |
| Details and directions · **Changed** separate care from intake | Confirm phone → dialer. Explain sharing → route or external Maps. Eligible ABTC → review or start report | Close route or sheet, restore list | Missing pin → address search | Keep contact visible | Retry or alternative | Show known contact, disable live route |
| Ask Rabi · **Changed** avoid false sends | Examples → draft. Reviewed topics → local answers. First aid or Centers → help | Clear draft on confirmed exit | Show topics | Keep help visible | Reviewed fallback | Local FAQ and help |
| Incident details · **New** collect facts separately | Enter event, opt into AI or write manually → summary | Confirm discard | Blank fields | Keep editing | Inline corrections | Manual draft in memory |
| Summary · **New** review before sharing | Correct and confirm → show nurse card or select ABTC → registration | Edit incident | Offer manual text | Cancel AI | Reject unsupported facts | Show manual summary |
| Registration · **New** consent for one recipient | Enter patient or guardian → inspect details and notice → explicit consent → send once → receipt | Edit, reset consent | Require clinic and notice | Lock duplicate taps | Unknown outcome → lookup | No send or background retry |
| Receipt · **New** track without delaying care | Refresh → same receipt. Contact → clinic. Continue → Home | Home without cancellation | No receipt → reconcile | Keep last status dated | Show unknown, offer contact | Stale status only |

## Back and interruption rules

- During setup, opening help, Guide or Centers must return to the launch step. Only finishing setup changes the next launch destination.
- From a route, close directions before closing clinic details. From a marker, clear the selection before leaving the map. Preserve filters and avoid stacking another Centers screen.
- In a checker, editing an earlier answer clears dependent answers and any stale result. Keep an immediate exit to help on every step.
- In registration, preserve editable inputs only in the approved memory scope. Cancelling before dispatch sends nothing. After sending, Back must never submit again or imply cancellation.
- Ask Rabi has no path to start or prefill a report. A queue status never tells someone to wait for care.
