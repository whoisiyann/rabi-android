# Security and privacy

## Release gates

Treat identity, phone, age, guardian details, incidents, coordinates, chats, tokens and receipts as restricted. Before real collection, the privacy lead must approve the purpose, lawful basis, guardian authority, recipients, processors, retention, deletion, recovery and breach response. Review the [Philippine Data Privacy Act](https://lawphil.net/statutes/repacts/ra2012/ra_10173_2012.html). This document grants no clearance.

- Separate opt-in for remote drafting, confirmation of facts, optional local saving and consent to send. Show the exact payload, named clinic and current notice. Reset consent after edits. Exclude chat, GPS, pet logs, old drafts and AI prompts from referrals.
- Keep private drafts in memory. Exclude sensitive fields from saved state, navigation arguments, clipboard, keyboard learning, autofill, screenshots, Recents and notification previews. Clear on discard. Review accessibility and re-entry on shared devices.
- [The manifest](../app/src/main/AndroidManifest.xml) allows backups. [Legacy rules](../app/src/main/res/xml/backup_rules.xml) and [transfer rules](../app/src/main/res/xml/data_extraction_rules.xml) exclude town preferences. Revisit both before storing private data. Test cloud restore and device transfer. Prefer no sensitive backup. Use reviewed encrypted private storage and [Keystore](https://developer.android.com/privacy-and-security/keystore) for necessary recovery handles. No plaintext fallback, destructive migration or silent loss.
- Explain local deletion separately from withdrawal or correction at the clinic. Confirm before deletion. Cancel changes nothing. Protect submitted records from recovery by ticket, reference or phone alone. Do not assume a retention period.

## Access and secrets

- Allow public first aid without sign-in. For private calls, validate session, owner, current role, clinic assignment and permitted fields server-side. Deny revoked, banned and unconfirmed staff. Keep patient and portal sessions separate. Report aggregates only to oversight users. Review small-group disclosure.
- Retain RLS, version checks, payload limits, rate limits, replay protection and restricted audit trails. Never trust client role, ticket or queue position. Prevent private response caching.
- Use HTTPS with standard certificate checks and bounded timeouts. Validate incoming links, schemes, hosts and destinations. Keep private components unexported. Reauthorize private screens. No background location or contacts permission.
- Only the Supabase publishable key belongs in the app. Keep Gemini, database, privileged Supabase and signing secrets out of Git, APKs, resources and BuildConfig. See [Edge secrets](ASK_RABI.md#trust-boundary).
- Use synthetic fixtures. Keep diagnostic data to operation, safe code and timing. Inspect logs, crash reports and interceptors. Stop affected flows on suspected disclosure, restrict access and notify the privacy lead under the incident plan.

## Portal and shared devices

Use the [authenticated portal](web/PLAN.md) for staff work. Keep the token in page memory. Never copy the demo’s browser storage pattern into a staff view. Treat the server’s current assignment as authoritative, including after a tab is resumed.

| Situation | Required response |
| --- | --- |
| Sign-out, session expiry or denied access | Clear dialogs, case data and identifiers. Ignore late replies. Back must not reveal a prior case. |
| Network loss during a write | Suppress private data. Recheck access and reconcile the confirmed state before another action. |
| Two staff members edit one case | Reject the stale version. Fetch the current state and ask for a fresh decision. |
| User opens a case outside their assignment | Return no private fields or confirmation of identity. Record only an approved audit event. |

Review screenshots and test traces before sharing. A visible ticket or browser address can identify a patient even if the name is hidden.

## Location and external apps

Manual browsing must work without permission. Explain optional foreground access when requested. Support denial, approximate location and revoked permission. Geocoding may use a network service. Keep raw fixes transient and out of clinic queries.

OpenFreeMap tile requests can reveal IP, viewed area and zoom. Preserve attribution. Explain OSRM before sharing origin and destination, including reroutes. Clear the trip and stop updates on exit. Review provider terms before distribution. Open external Maps with the public destination only. Confirm published phone information and use the dialer. Handle missing apps safely.
