> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Data model and lifecycle

**Phase 2 contract** · Use these logical models to align Android, Staff and Admin. They are independent of Room, a server database and the transport library. See [API examples](API.md) for the wire format and [Security](Security.md) for storage limits.

## Identity and time

- Use opaque IDs. An `incidentId` identifies a local event. A `summaryId` and `revision` identify exactly what was reviewed. A `centerId` identifies a verified directory entry.
- A client `requestId` identifies one intended submission through retries. A server `referralId` identifies an accepted case. A display `reference` helps lookup at the clinic. A `ticket` is stable within its clinic queue. A `position` can change. None of these identifiers grants access.
- Use stable enum codes and localized labels. Keep `UNKNOWN` distinct from missing, `false` and zero. An unknown age cannot pass registration. An infant aged 0 requires a guardian.
- Use UTC instants with offsets in the API, local dates for the calendar and `Asia/Manila` for clinic time. Record approximate or unknown incident time explicitly. Never substitute creation time.
- A receipt revision increases whenever any patient-visible value changes, including position. Apply only newer snapshots for the same authorized referral. Distinguish `statusAt` from `updatedAt` and the time of the last successful fetch.

## Records and ownership

| Record | Essential fields | Authority and retention intent |
| --- | --- | --- |
| Preferences | tourComplete, locale, theme, optional townId, accent if enabled | Device. Persist preferences only. Store a selected town for convenience with a clear action. |
| Town | townId, displayName, province, device-derived search key | Verified directory. “All Pangasinan” is a filter, never a patient address. |
| Center | centerId, type ABTC/RHU, name, address, townId, optional verified point, phone, hours, accreditation, active, participating, acceptingReferrals, verifiedAt, version | Admin owns directory and eligibility. Assigned Staff may edit only their clinic phone, hours and vaccine availability. Admin verifies the registry with a verifier and timestamp. There is no automatic verification expiry. Exclude internal schedules. |
| Public listing | stable ID, source URL, date checked, ABTC/RHU/private ABC, address, optional phone, hours, schedule, facility coordinates and historical expiry | Research is read-only and separate from staff-managed clinics. Never assign a verification date, vaccine status, queue or referral. |
| Guide | guideId, topic, locale, title, content, sources, revision, reviewerName, reviewDate, publication state, optional validThrough | Health Office. Only published, unexpired content with source and review attribution enters the feed. Local demo exception in [Clinical Safety](ClinicalSafety.md). Preserve an approved local fallback. |
| Vaccine report | centerId, status, optional note code, reportedBy, reportedAt, expiresAt, centerVersion | Assigned Staff publish directly. Public readers see effective status, note and freshness only. Use UNKNOWN on expiry after 24 hours. |
| Health Office post | topic, linked guide, translated revision, review metadata and source | Same release workflow as guides. Hide when the matching current guide is unavailable. |
| IncidentDraft | incidentId, reporter relationship, animal, animal context, contact, skin clarification, affected areas, time and precision, actual washing, optional narrative | Current session. Missing details remain unknown. No auto-save of raw free text. |
| EducationalResult | incidentId, outcome, ruleVersion, reasonCode, guidanceVersion | Derived from reviewed rules. Clear when facts change. Keep separate from AI output and clinic findings. |
| ConfirmedSummary | summaryId, incidentId, revision, confirmedFacts, reviewedText, locale, confirmedAt | Immutable local snapshot on explicit save. A correction creates another revision. Preserve any already-submitted copy. |
| PetLog and Observation | logId, optional independent incident link, animal, incidentDate, state, observationDate, outcome | Local, separately clearable. Unique pair of logId and observationDate. No patient identity or automatic referral attachment. |
| RegistrationDraft | summaryId, revision, centerId, patient, guardian when applicable, contact and municipality | Sensitive, in memory until handoff. Never prefill from another patient. |
| ConsentEvidence | noticeVersion, language, action, actorRole, centerId, summaryId, revision, payload version, acceptedAt | Bound to the exact reviewed request. Server records receipt time and scope. Separate from local save and optional AI processing. |
| PendingRequest | requestId, intended centerId, opaque local association, dispatch time, reconciliation state | Protect the minimum handle before sending. Keep the full payload out of persistent retry jobs. Resolve even if local history was cleared. |
| Referral | referralId, requestId, selected center, immutable submitted snapshot, consent evidence, reference, queueId, ticket, state, version, timestamps | Server. Patient sees only own authorized projection. Assigned Staff see necessary submitted data. |
| QueueReceipt | referralId, centerId, reference, ticket, position or null, status, statusAt, updatedAt, version | Server projection. Local copy is protected, timestamped and clearly marked when stale. |
| QueueEvent | eventId, referralId, clinic, action, actorId, previousState, newState, serverTime, revision | Restricted server audit. Keep patient-facing milestones separate from internal reasons. |
| ChatTurn | role, content, response state, approved sources | Session only. Exclude from history, referral, pet log and analytics. |

## Validation at review and on the server

| Input | Rule |
| --- | --- |
| Patient | Trim name, support meaningful Unicode names and punctuation. Require a whole age in years including 0. Require 0–120 inclusive. Reject negative, fractional or malformed input. |
| Guardian | Require guardian name and relationship for age under 18. Verify the person’s authority under the approved policy. Re-evaluate when age changes. |
| Mobile | Preserve leading zero. For the current PH mobile UI accept 11 digits starting with 09 after formatting cleanup. Confirm international input policy before integration. Store as text. Omit from receipts. Mask in Staff detail until the audited contact action. |
| Residence | Require barangay and a real city or town selection for referral. A denied GPS request does not block manual entry. Confirm out-of-area handling. |
| Summary | Require the current confirmed revision. Never infer missing clinical facts from placeholders or an AI suggestion. |
| Destination | Require a verified active participating ABTC accepting submissions. Recheck server-side at send. Open-now and participation are distinct. |
| Consent | Initially unchecked. Any change to recipient, patient, guardian, summary, notice or submission fields invalidates it. Require fresh review before sending. |

## Submission and queue

Local states are `DRAFT → REVIEW → READY → SENDING`. If acceptance is uncertain, enter `RECONCILING` and offer **Check existing request**. An authoritative refusal before acceptance returns to correction or walk-in with no ticket. Only a confirmed server response can open the receipt. A transport error never means `NOT_CONFIRMED`.

| Accepted state | Staff action to enter | Patient status | Permitted next step |
| --- | --- | --- | --- |
| `NEW` | Server accepts and allocates once | Sent | Acknowledge or decline |
| `RECEIVED` | Staff acknowledge | Received | Verify and mark arrived, or decline |
| `ARRIVED` | Check reference, name, age and guardian if needed | Arrived | Call ticket |
| `CALLED` | Staff call verified patient | Arrived | Begin serving |
| `SERVING` | Staff start service | Arrived | Confirm closure |
| `CLOSED` | Staff confirm the intake handoff | Closed | Terminal |
| `NOT_CONFIRMED` | Staff explicitly decline NEW or RECEIVED for unverified identity, duplicate or prior-day NO_SHOW | Not confirmed | Terminal, offer in-person help |

- A mismatch alone leaves the case Received. Decline is a separate, explicit Staff action. Internal reasons stay private. Closed says nothing about treatment completion.
- Staff actions are clinic-scoped, version-checked and audited. The server calculates position. Mobile refresh and notifications cannot advance a state. Terminal records have no active position. Show an unavailable position honestly.
- Reconcile an existing request before creating another. Make retries idempotent. Prevent simultaneous active submissions of the same incident even across different keys. Never block a guardian’s unrelated case just because the phone matches.
- If Staff close ticket A-01, another active ticket A-02 can move from position 2 to 1. Preserve A-02, the reference and referral ID. This is a deterministic test scenario, never a scheduling promise.

## Phase 2 changes

- The anonymous Auth user owns the receipt. Portal permissions depend on the current active role and assigned ABTC. Only Admin assigns existing dashboard-created accounts or disables them.
- A UUID and digest protect retries per owner. Lookup returns only `FOUND` or `NOT_FOUND`. The same request may be resent. One active case per owner and incident applies across clinics. Set caps once in `private.submission_limits`.
- Allocate daily tickets by clinic in Asia/Manila. Carry active cases forward until explicitly resolved. Only assigned Staff may choose `NO_SHOW` for an earlier clinic date before arrival. Patients see `NOT_CONFIRMED`. Never automatically expire a ticket.
- Keep transition details in `queue_events` and nonclinical action metadata in `audit_log`. Report exact aggregate totals for demonstration. Review small-cell suppression before real use.
- Use `is_sample` only on centers, referrals and content. SAMPLE names and titles remain visible under ordinary access rules. Remove demos before real use. Retention is a proposal only, with no scheduler.
- See [the approved schema](database/DESIGN.md) for the submitted recipient name, optional educational result, translated content, immutable consent record and Health Office posts.

## Deletion and recovery

Cancel preserves all records. Confirming deletion of an incident removes its local summaries and associated local presentation data. Detach links to separately saved logs and tracking handles. Clearing a pet log affects only that log. Removing local data cannot retract consented clinic records. Explain the separate request process. A new install starts empty and must never regain access from a display reference alone.

Do not pick indefinite retention or a three-record cap from the prototype. Decide patient, clinic, recovery, backup and audit retention periods before real use. Test migrations with synthetic data and prohibit destructive fallback for confirmed records.
