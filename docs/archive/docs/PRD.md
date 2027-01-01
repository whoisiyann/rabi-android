> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Rabi product requirements

**Product** · RabiCheck, branded Rabi on Android\
**Audience** · Pangasinan residents, including guardians helping a child\
**Goal** · A person can get first-aid guidance, find care and present an accurate account to a nurse even if they decline online registration.

The project proposal, sections 4–7, defines the core scope. The current [mobile design](https://www.figma.com/design/BIQ45n6GnmpoA6LMwiVu8a/Rabiiii?node-id=15-2) adds supporting journeys. IDs below connect requirements to [tests](Testing.md) and [milestones](Roadmap.md). They describe target behavior.

## People and boundaries

| Role | Owns | Boundary |
| --- | --- | --- |
| Patient or guardian · Android | Checker, care, local summary, clinic selection, consent, own status and questions | No Staff or Admin screens. No required account before help. |
| ABTC Staff · web | Intake, verification, arrival, queue, own clinic phone and hours | Assigned clinic only. No other clinic’s cases or accreditation changes. |
| Health Office / System Admin · web | Guide publishing, verified directory, clinic assignments and staff access | Aggregate reporting only for referrals. No routine case narratives or queue controls. |
| Public website | Android app information and approved release link when available | No patient intake, fake download, unsupported platform or premature availability claim. |

ABTC means Animal Bite Treatment Center. RHU means Rural Health Unit. An RHU may be listed for care. Only a verified, participating ABTC accepting referrals may receive an online submission.

## What a patient should be able to do

### R01 · Start, skip and find help

- Fresh install opens one branded splash and an interruptible introduction. Welcome offers English or Filipino. Four short steps cover checking, finding a center, preparing a summary and using shortcuts. Skip and Finish both lead to Location & disclaimer.
- Give direct first-aid access from the introduction, tour and Home. Let the user decline location and continue. Offer a searchable city or town picker, all Pangasinan, no-result feedback and Clear.
- A returning user lands on Home with saved preferences. Use the device date and time for the greeting. Only display active queue details from an authorized record. The four destinations are Home, Guide, Summary and Centers. The + control opens quick actions.
- Settings contains language, appearance, town, replay, privacy, clear history and About. A theme change keeps the current destination. A confirmed history clear must leave the pet log and submitted referrals intact.

### R02 · Check a bite or scratch

- Ask animal → contact → affected area. Request clarification when a lick, skin condition or other answer is ambiguous. Back retains valid previous choices. Changing a parent answer clears incompatible answers.
- Show educational categories I, II or III only through reviewed rules. Support uncertain answers, a separate mucous membrane route and other animals outside the checker. The user can move to urgent help and Centers at any step.
- The app never diagnoses, decides treatment or calculates vaccine doses. Follow [clinical safety](ClinicalSafety.md) before enabling category output.

### R03 · Get first aid and guidance

- Make approved instructions readable immediately. Show a skippable 15-minute skin-wound timer and let the user report their actual washing time separately. The timer cannot block getting help.
- Guide includes wound care, do’s and don’ts, myths vs facts, pet observation and published Health Office posts with sources. Open the matching guide from a post. Show published, reviewed translations only.
- The proposal assumes internet access. Provide a small reviewed local fallback for urgent instructions when service is unavailable. Label stale public information. The full service needs connectivity.

### R04 · Find a Pangasinan center

- A patient can search by clinic, town, barangay or address in either view, with type and town filters. Foreground location is optional. Offer straight-line sorting and a nearest marker. Manual selection works after denial. Keep clinics without a pin in List.
- Label researched listings with their source and check date. Reserve verification, intake and vaccine reports for authorized records. Ask before using a precise location for an in-app driving route. Show a provider notice, distance, time, clear action and Google Maps fallback.
- A published Staff edit to phone or hours appears after refresh. An inactive listing cannot accept a new referral. Keep an in-person route when online registration is unavailable.

### R05 · Prepare and show a nurse summary

- Start from a checker result, first aid or Summary. Collect account of the incident, relationship, animal, contact, area, time, pet details and washing history. Preserve uncertainty. Let the user correct structured answers and the draft.
- Offer optional AI assistance after explaining any transfer. If declined, unavailable or inaccurate, complete manually. Display reminders separately from patient facts.
- Confirm a reviewed version before saving it to history or preparing a referral. Show a compact in-person card without automatically sharing. Saving locally never sends to a clinic.

### R06 · Register with consent

- Begin with a confirmed summary. Choose one eligible clinic. Collect the minimum details in [Data.md](Data.md) including guardian for a minor. Show field errors beside the inputs.
- Show what will be sent, why and to whom. Separate privacy information, consent and the final **Send and join queue** action. A changed destination or payload requires fresh review and consent.
- Acceptance creates one receipt and one clinic ticket. A lost response opens **Check existing request**. Never claim success from a loading animation. Preserve the walk-in option for all outcomes.

### R07 · Track the same referral

- My Queue, Home, applicable notifications and the matching saved incident resolve to the same authorized record. Show clinic, reference, stable ticket, current position when available, last update and status.
- Patient refresh reads server state. Staff verify the patient and guardian at arrival. Staff-only actions stay internal. See the [state table](Data.md).
- Closing or declining a referral removes its active position and preserves the outcome. A network failure means status is unknown or stale. Never infer rejection, treatment completion or a waiting-time guarantee.

### R08 · Ask Rabi

- Open **+ → Ask Rabi** without creating an incident. Present a free-form composer, optional topics, help, response, failure and retry. Cover general rabies prevention, transmission, first aid and vaccination using reviewed sources.
- For possible exposure, give a direct route to care. Support English and Filipino. Keep the chat separate from patient records, the summary helper and queue actions. No automated submissions.

### R09 · Observe a known pet

- Optional 14-day diary for a known dog or cat. Select the incident date, record one entry per day, preserve missed days, and show the log for review. No future check-ins. Report a change opens urgent steps and Centers.
- Clearing this log has its own confirmation. Observation never determines whether to seek or stop care. Calendar details need clinical and veterinary review.

### R10 · Manage personal records

- Begin with empty history. Display confirmed saves newest first. Open the right nurse card by ID. Allow one-record deletion or clear all with a cancel path. Do not silently evict the fourth entry as a Figma demo might.
- Explain that local deletion cannot retract information already sent. Protect sensitive screens on shared devices. Keep chat and precise location out of incident history.

## Release scope and success checks

The proposal’s objectives 1–3 and 6–8 map to R02–R08. Objectives 4–5 and 7 require the web teams to publish content, manage clinics, authorize Staff and operate the queue. R01, R09 and R10 support the designed Android experience. Vaccine stock, voice input, custom accent editor, push notifications and cross-device recovery are separate decisions. Keep unapproved controls out of release builds.

A supervised acceptance run must show these results with synthetic data.

1. A first-time user can reach first aid with GPS denied and no registration. A service outage leaves an approved fallback.
2. A guardian can correct a draft, show the card in person or choose a participating ABTC and explicitly send.
3. A simulated lost response and repeated tap produce one server ticket. Two clients agree after refresh. A different clinic cannot read the record.
4. No test case produces an invented clinical answer, a real contact from mock data or a raw health record in logs.

Feature acceptance requires [device and integration evidence](Testing.md). Clinical approval and production readiness are tracked separately in [Roadmap](Roadmap.md).
