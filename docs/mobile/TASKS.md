# Android work list

[Plan and files](PLAN.md) · [Screens](SCREENS.md) · [Shared decisions](../TASKS.md) · [Verification](TESTING.md)

These are proposed implementation tasks. **Ready** permits work with local fixtures. **Gated** identifies a dependency for the specified step. Status of delivered features belongs in the [PRD](../PRD.md#mobile-app).

## First pass

| Task | Where to work | How to accept |
| --- | --- | --- |
| M01 · R01, R04 · Ready | Replace pending Centers and Guide actions in `GettingStartedFragment`. Use existing destinations. | Open either before finishing setup, press Back, then finish. Reopening lands on Home only after completion. |
| M02 · R03 · Gated by S01 for release copy | Pair `FirstAidFragment`, the main aid layout and approved bilingual resources. Keep the timer optional. | First aid works from a clean offline install. Stopping the timer leaves steps visible. Release exposes no debug route. |
| M03 · R02 · Gated by S01 | Map reviewed cases to debug checker state. Include unknown answers, corrections and unsupported inputs. | Exercise every approved case and ambiguous branch. Back changes an answer and removes any stale result. No classification without approval. |
| M04 · R04 · Ready for failure states | Check `CenterRepository`, `CenterListViewModel` and `ClinicDetailsFragment` with S02 fixtures. | Search without GPS. Missing phone hides Call. Missing pin retains address. Back from a failed route restores the selected result. |

## Intake and education

| Task | Dependency and scope | How to accept |
| --- | --- | --- |
| M05 · R05 · Ready for synthetic manual drafts | Design incident entry, correction and nurse view. Keep drafting local until S04 and S06 are approved. | Decline AI, edit an answer, confirm and show the summary. No transmission or private restore after discard. |
| M06 · R06 · Gated by M05, S02, S04 | Bind notice and consent to one eligible clinic. Implement an immutable request, protected recovery and lookup. | Changing clinic clears consent. Double tap or lost reply yields one server receipt. Ineligible clinics keep their public contact actions. |
| M07 · R07 · Gated by M06 for integration | Replace the information-only queue experience with an owner receipt and refresh. Test with WQ2. | An earlier patient leaving changes position even when this ticket’s status is unchanged. Offline shows a dated snapshot. |
| M08 · R08 · Ready for local UI | Add reviewed topics, source details and immediate help. S01 gates new clinical copy. S07 blocks Gemini. | Ask a general question or indicate possible exposure. Verify local help, no incident, no retained text on discard and zero provider traffic. |

For each task, attach the affected locale, variant, test and remaining gap. A completed M05 manual path alone leaves AI drafting incomplete.
