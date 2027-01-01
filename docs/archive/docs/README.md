> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# RabiCheck documentation

Read the [PRD](PRD.md) for the requirements, the [plan](PLAN.md) for build order
and the [roadmap](Roadmap.md) for implementation status and open reviews.
Use requirement IDs such as R04 to follow a feature into the [test plan](Testing.md).

| Task | Where to start |
| --- | --- |
| Set up the app | [Repository overview](../README.md), [Supabase](SUPABASE.md), [CLI](SUPABASE_CLI.md) |
| Make a change | [Contributor workflow](AGENT.md), [Android architecture](ARCHITECTURE.md), [file map](../../project-memory/project/task-file-map.md) |
| Work on screens | [Design system](DESIGN_SYSTEM.md), [UI notes](reference/UI_NOTES.md), [Centers screen comparison](CENTERS_PARITY.md) |
| Review clinic information | [Directory sources](CENTERS_DATA.md), [call checklist](CENTERS_CALL_LIST.md), [Google Maps](GoogleMaps.md) |
| Check clinical content | [Review policy](ClinicalSafety.md), [source list](reference/SOURCES.md), [review matrix](reference/CONTENT_REVIEW.md) |
| Trace data and permissions | [Data](Data.md), [security](Security.md), [proposed API](API.md), [client guide](database/CLIENT_GUIDE.md) |
| Explore the database | [Setup](database/SETUP.md), [ERD](database/ERD.md), [data dictionary](database/DATA_DICTIONARY.md), [verification](database/VERIFICATION.md) |
| Look up earlier feature work | [Design specs](superpowers/specs), [implementation plans](superpowers/plans) |

Dated plans describe the work proposed at the time. Check the current source,
[migrations](../../../supabase/migrations) and tests before relying on a feature.
Some review notes refer to local screenshots or PDFs that are outside this repository.
Keep private working notes in files ending in `.private.md` or `.local.md`.
