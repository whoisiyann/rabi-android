> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Clinical content and AI review

This is a development and review policy. It does not authorize a deployed decision table. Rabi provides educational information, urgent actions and a route to care. Assessment and treatment belong to qualified health professionals.

## Patient safety across the app

- For possible exposure, make prompt care and a treatment center easy to reach. A queue ticket, observation log, chat or timer must never suggest waiting for care.
- The [WHO rabies fact sheet](https://www.who.int/news-room/fact-sheets/detail/rabies) supports immediate washing of skin wounds with soap and water for at least 15 minutes and seeking medical attention. Keep skin-wound and mucous-membrane instructions separate. Never reuse the skin-soap instruction for eyes or mouth.
- Provide a reviewed urgent fallback even during setup, loss of signal, AI failure or an unavailable clinic. A safety message stays visible until the user can act. Do not hide it in a temporary toast.
- Do not prescribe, calculate doses, diagnose rabies, promise available treatment or tell anyone to delay or stop treatment. Completing a timer is not proof of washing. Closing a queue case is an administrative event.

## Checker and observation review

A clinician should compare the current Philippine DOH guidance, local ABTC protocol and WHO references before enabling classification. The Figma examples are test inputs. Record the approved outcomes separately from the drawings. Do not derive clinical policy from frame order, button copy or an AI answer.

| Case to review | Required engineering behavior |
| --- | --- |
| Dog or cat, lick, intact or broken skin | Ask the needed clarification. Preserve uncertainty. |
| Scratch with or without bleeding, penetrating contact | Store the stated contact precisely. Never downgrade risk from missing details. |
| Face, head, neck, multiple areas or multiple wounds | Route to reviewed rules. Hold local exceptions for clinical confirmation. |
| Eyes, nose or mouth | Use the distinct urgent route and reviewed wording. |
| Unknown animal or facts outside the supported checker | Offer assessment without inventing a category. |
| Known pet, missed day, unusual behavior or animal no longer available | Offer the reviewed escalation and Centers. No automatic clearance at day 14. |

The 14-day feature is a diary from the product design. Confirm species eligibility, first-day calculation, action on change and completion language with local clinical and veterinary reviewers. If unresolved, keep the diary out of release without blocking first aid.

## Separate AI tasks

| Task | Allowed | Reject or fall back |
| --- | --- | --- |
| Incident summary | Draft a concise account in the chosen language using confirmed or explicitly supplied facts. Let the author edit it. | Invented time, animal, wound, identity, clinical result or instructions. Preserve original answers and allow manual review. |
| Ask Rabi | General rabies education based on approved sources, citations and links to care. | Diagnosis, personalized dosing, unsupported reassurance, out-of-scope or unsafe content. Provide reviewed help instead. |
| Translation | Prepare a draft from one source guide for language review. | Publishing unchecked clinical translations or changing the source version silently. |

Treat prompts, documents and model outputs as untrusted content. Use a server-mediated service. Restrict allowed actions to reviewed screen destinations. Do not give the model tools to submit a referral, confirm consent or alter the queue. Reject invalid output and handle timeout, missing source, unsafe text and mixed English/Filipino input. Keep the text editable before confirmation.

## Phase 2 publication requirements

Use DRAFT, PUBLISHED and ARCHIVED per revision and locale (en or fil). Each publication requires source attribution with a verifiable page or section, a reviewer name and a review date. Expiry is optional. A changed source or translation needs a new review. A qualified reviewer should check clinical accuracy and language quality before real use. No separate reviewer fields or evidence workflow. Never publish an unchecked automatic translation.

The only exception is the explicitly authorized **local demo**. Even then, verify the official text before writing a rule or guide. Mark the content item `is_sample`, begin each title with `SAMPLE`, include `PENDING CLINICAL REVIEW` in the title and use that exact reviewer label. Remove these rows before real use. Omit doses and vaccine schedules. When official text is unavailable, stop before seeding and request the file.

Check source dates and authority in [the reference directory](reference). Keep English and Filipino text and rule mappings together for professional review. The patient app must withhold category output when no matching current reviewed revision exists.

## Phase 2 local review boundary

See [sources and legal-status caveat](reference/SOURCES.md) and [EN/FIL review by item](reference/CONTENT_REVIEW.md). The sample checker covers only explicit dog and cat cases supported by the cited table. The Philippine head and neck exception and broken-skin and mucosal routes require distinct inputs. Never collapse a generic bite or scratch into a clinical category. Treat unknown, conflicting, multiple or insufficient answers as requiring clarification and a route to care. The sample never infers Category I. Pending content has no production approval.
