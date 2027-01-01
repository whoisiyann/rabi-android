# Clinical safety

This is a release checklist. It does not approve clinical rules, translations or patient use.

## Immediate help

For a possible exposure, show a persistent route to care immediately. For a skin wound, tell the user to wash it promptly with soap and water for **at least 15 minutes** and seek medical attention immediately. For eyes or other mucosa, use the separate water rinse instructions. Never put soap in the eyes or apply a skin timer to that route. See [WHO rabies guidance](https://www.who.int/news-room/fact-sheets/detail/rabies) and the [WHO protocol, §1.1.1](https://www.who.int/publications/i/item/B09018).

Keep help and Centers reachable during setup, offline, after a failed request and without location access. Never delay care for a chat, timer, queue, observation period or AI result. A timer cannot prove washing. Never diagnose, prescribe, calculate doses, give personal vaccine schedules, promise treatment or advise stopping care.

## Checker review

- Use [DOH AO 2026-0010, signed scan](https://www.pidsphil.org/home/wp-content/uploads/2026/09/ao2026-0010-1.pdf) p. 7 and Table 5, pp. 12–14, plus the [DOH clinical guideline](https://doh-gabay.telehealth.ph/view_guideline.php?id=91). The earlier research note misstated the skin-wash minimum. The scan says 15 minutes. Confirm effectivity, newer issuances and local ABTC protocol before release. Page 19 sets publication and filing provisions.
- A qualified reviewer must approve the DOH Category I, II and III decision cases and explanations in English and Filipino. Distinguish skin integrity, bleeding, saliva, mucosa, head or neck, multiple wounds and missing answers. Do not import a general international table as a Philippine rule.
- The three main inputs are animal, contact and body area. Ask for needed details. Unsupported animals, unknown or contradictory facts must lead to assessment without a category. Never infer Category I from omission. Keep classification disabled without current matching review.
- Keep observation reminders separate from the incident narrative. Confirm species, timing and escalation with clinical and veterinary reviewers. No automatic clearance based on a pet’s condition or elapsed days.

## Evidence for approval

For each proposed change, record the requirement, source edition and section, affected language, exact text or decision cases, reviewer and review date. Include one uncertain case, the expected fallback and the revision it replaces. A technical test can confirm which copy appears. A qualified reviewer must approve its meaning.

If guidance expires, conflicts with another source or loses approval, stop presenting the affected result. Keep the reviewed immediate-help path and clinic lookup reachable. Recheck both languages and the release build before restoring the feature.

## Content and AI

Record source, page or section, locale, reviewer, review date and revision. Use DRAFT → PUBLISHED → ARCHIVED. Check validity before display. Review changed sources and translations again. Keep a reviewed offline fallback for withdrawn or missing content.

Local demos only when authorized. Verify sources first. Mark sample items `is_sample`, start titles with `SAMPLE` and use `PENDING CLINICAL REVIEW` in title and reviewer field. Remove sample content before release.

A summary may restate supplied facts only. Preserve unknowns, original answers, editing and manual review. Reject invented details and treatment advice. [Ask Rabi](ASK_RABI.md) is separate. Neither model output nor prototype behavior can grant consent, dispatch a referral or change the queue.
