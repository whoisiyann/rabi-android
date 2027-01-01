# RabiCheck product requirements

[Project proposal, sections 2–7](proposal/Y2S2_Project_Proposal.pdf) · [Delivery plan](PLAN.md) · [Tasks](TASKS.md)

## Problem statement

After a dog or cat bite or scratch, people in Pangasinan may panic, delay washing or try unsafe remedies. They may struggle to judge exposure or find an accredited clinic. Without a summary, staff may have to ask the same questions again.

## Objectives

1. Help people start first aid immediately, understand Department of Health (DOH) exposure categories and find nearby care.
2. Let patients check the facts in their summary, choose whether to share it and follow their place in line.
3. Give clinic staff one intake record to verify. Let authorized offices maintain trustworthy guidance and clinic information.
4. Answer general rabies questions separately from incident reporting.

## User roles

| User | Access and responsibility |
| --- | --- |
| Patient or guardian | Android. Residents, students, commuters and parents helping a child can get help without submitting a report. |
| Municipal or city Health Office / System Admin | Web. Maintain guides and the directory. The current access rules reserve staff account changes for Admin. |
| Assigned ABTC staff | Web. Review submissions, check arrivals, manage the queue and update contact details for their own clinic. |

## Scope and limitations

Cover dog and cat bites and scratches in Pangasinan. Locate accredited Animal Bite Treatment Centers (ABTCs) and Rural Health Units (RHUs). Only participating, eligible ABTCs accept online submissions. The proposal assumes internet access. Keep first aid available offline. Manual town selection needs no GPS. Loading the town list for the first time needs a connection.

Guidance is educational. RabiCheck cannot diagnose, calculate vaccine doses or replace medical assessment. Registration is optional. Never delay care for a queue position, AI response or pet observation.

## Feature status

**Done** means implemented in source. **Partial** means some steps exist. **Planned** means the client lacks the workflow. Criteria describe the target. These labels do not certify deployment, testing or clinical approval.

### Mobile app

| ID and requirement | Status | Current evidence | Acceptance criteria |
| --- | --- | --- | --- |
| R01 · Immediate access | Done | Welcome, Tour and Home offer First aid. | Open help offline before setup without login or GPS. Skip the tour. Continue without a town or choose one from a loaded list. |
| R02 · 3-Tap Checker | Partial | [Debug only](../app/src/debug/java/com/rabicheck/app/viewmodel/checker/CheckerViewModel.kt). No released category result. | Select dog/cat, contact and body area. Clarify missing facts. Explain reviewed DOH Category I, II or III when supported. Otherwise direct to assessment without guessing. |
| R03 · First aid | Partial | [Main](../app/src/main/res/layout/view_aid_steps.xml) prompts care. Quick actions has a timer. Full steps are a [preview](../app/src/debug/res/layout/view_aid_steps.xml). | Follow approved washing steps offline in either language. Reach care immediately. See pet observation reminders separately. |
| R04 · ABTC/RHU locator | Partial | List, map and directions exist. Listing quality varies. | Find accredited facilities by area without GPS. Show address and hours. Offer calling and directions when available. Flag missing data. |
| R05 · AI Incident Summary | Planned | No editor or generator. | Describe the incident, review an AI draft, correct and confirm only supplied facts. Allow manual entry. Showing the nurse a summary sends nothing. |
| R06 · Pre-registration | Planned | [Submission RPC](API.md#sql-available-for-future-clients) only. | Review patient and guardian details, summary, ABTC and notice. Require explicit consent before sending and again after edits. Issue one ticket per submission. |
| R07 · Queue tracking | Planned | [Information dialog](../app/src/main/java/com/rabicheck/app/ui/onboarding/QueueDialogFragment.kt) only. | See clinic, dated number, current position and status before arrival. Reflect staff changes and label stale information. Never advise waiting for care. |
| R08 · Ask Rabi | Partial | Local question draft only. [Gemini integration](ASK_RABI.md#release-decision) is **Blocked pending approval**. | Use reviewed DOH and WHO sources for general answers on transmission, prevention, first aid and vaccination. For possible exposure, direct the user to [appropriate washing or rinsing](CLINICAL_SAFETY.md#immediate-help) and to seek care immediately. Never create an incident. |

### Web dashboard

Evidence comes from the [separate portal checkout](web/PLAN.md) and [database contracts](DATABASE.md). Demo screens do not count as working features.

| ID and requirement | Status | Current evidence | Acceptance criteria |
| --- | --- | --- | --- |
| W01 · Health Office / Admin | Partial | Clinic publication and Admin account controls exist. Guide editing has SQL support only. | Add, review, publish and withdraw DOH guides, observation tips and verified listings. Mobile reflects changes. Authorized admins can assign and revoke clinic staff. |
| W02 · ABTC staff | Partial | Staff can update phone and supply. Hours and case management lack portal controls. | Update only the assigned clinic’s hours and phone. Review submitted facts, verify arrival and advance the queue without retyping. Patients see updates. Deny access across clinics. |

## Open questions

- Which DOH revision, bilingual steps and extra clarification questions may ship? Earlier notes overstated release coverage. See [clinical review](CLINICAL_SAFETY.md#checker-review).
- Beyond immediate help and continuing setup, what must work offline despite the proposal’s connectivity assumption?
- Can the directory include unverified or private listings? Who validates accreditation, contacts and pins?
- May Health Office users authorize staff as the proposal suggests? SQL restricts this to Admin. Which portal revision is the deployment target?
- Can guardians submit for adults? SQL currently expects adults to act for themselves. Who approves authority, retention and recovery?
- Are the old R09 pet diary, R10 history, supply reports and push alerts approved extensions? Observation reminders alone do not imply a diary.
- Can any Gemini design meet the [provider restrictions](ASK_RABI.md#release-decision) for this audience? Which processor, if any, may draft incident summaries?
