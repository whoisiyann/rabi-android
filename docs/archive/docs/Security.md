> **Archive** · Historical reference only. Use the [current guides](../../README.md) for decisions, safety rules and implementation status.

# Privacy and security requirements

**Current status** · Android declares INTERNET for the public directory and ACCESS_COARSE_LOCATION plus ACCESS_FINE_LOCATION for an explicit foreground request. Raw coordinates remain transient. Android Geocoder may use a network service. Only a matched or chosen directory ID and name are kept in town_selection, excluded from cloud backup and device transfer. All of Pangasinan clears both fields. Onboarding completion stays on the device. The [Supabase setup](SUPABASE.md) describes the app key and row and column restrictions. Patient storage, account authentication and private backend access remain pending. Review backup rules again before private records are stored.

## Data boundaries

Treat identity, contact, age, guardian details, incident reports, location, chat text, receipts and identifiers linked to a person as restricted. The Philippine [Data Privacy Act](https://privacy.gov.ph/data-privacy-act/) covers sensitive information including health data. Have the responsible privacy lead review the applicable basis, guardian authority, recipients, notice, retention, processors and deletion workflow before collecting real records. This checklist cannot certify compliance.

| Boundary | Required behavior | Evidence before using real data |
| --- | --- | --- |
| Shared device | Keep unsaved identifiable drafts in memory. Provide Cancel and clear sensitive UI on exit. Protect the history, receipt and nurse card on return according to the agreed access policy. | Rotate, background, lock, relaunch and inspect Recents with synthetic records. Public first aid remains reachable. |
| Local files | Use private app storage, reviewed encryption for persisted sensitive fields and protected keys. Store only the minimum recovery handle. | Inspect test database, journals, preferences, cached files and backups. Test unavailable or invalidated key recovery. |
| Patient → clinic | Display exact recipient and confirmed payload before explicit consent. Submit only the current version. | Inspect sanitized test requests. Change recipient or patient and confirm consent resets. |
| Mobile → AI | Separate opt-in and notice for remote drafting. Minimize or redact identifiers. Keep chat separate. | Verify no names, phone numbers, guardian IDs, precise location or full history included by default. Test decline and timeout. |
| Mobile → routing and dialer | Ask before sending location and clinic coordinates to OSRM. Use only the public destination for Google Maps. Open the dialer on request. | Deny access, allow approximate only, disable location, clear a route and test the external fallback. |
| Web services | Authenticate calls containing private data and authorize each object and action on the server. | Cross-clinic, cross-patient and revoked-access tests fail safely. |
| Diagnostics | Log operation category, safe error code and timing only. | Check Logcat, analytics, crash reports, network interceptors and notifications for leaks. |

## Before the first persistent health record

1. Decide whether any sensitive storage is necessary for the feature. Document the purpose, deletion event and retention policy in [Data](Data.md). Keep patient drafts, consent tokens and AI responses out of saved instance state, navigation arguments, clipboard and analytics.
2. Review `android:allowBackup`. Default to disabling backup for sensitive builds and explicitly protect sensitive stores in both [legacy backup rules](../../../app/src/main/res/xml/backup_rules.xml) and [data extraction rules](../../../app/src/main/res/xml/data_extraction_rules.xml). Cover cloud and device transfer. Test both paths. On some Android 12+ devices the manifest flag alone does not stop device transfer. See [Android backup guidance](https://developer.android.com/identity/data/autobackup).
3. Select a maintained encrypted storage approach. Use [Android Keystore](https://developer.android.com/privacy-and-security/keystore) for supported key protection. Plan encryption separately from the choice of Room or DataStore. Do not implement custom cryptography. Handle device lock, key loss and corruption without a plaintext fallback or silent deletion.
4. Review sensitive EditTexts for automatic state saving, autofill and keyboard learning. Evaluate screenshot protection on private review screens, including the nurse card, and test accessibility. Keep notification previews generic, for example “Your referral has an update.”
5. Verify separate removal of history, observation logs and local access credentials. Explain how to request help with an already-submitted clinic record. Explicitly document the effect of uninstall, shared phones and lost devices.

## Network and authorization

- Use HTTPS with platform certificate and hostname verification. Reject cleartext production traffic, trust-all clients and debug trust settings in release. Use bounded timeouts. Prevent shared caching of private responses.
- Keep AI provider credentials, database credentials and signing material out of Android resources, BuildConfig, source control and the APK. Route secret-backed services through the backend. Restrict any required public client map key to the approved app, signing identity and APIs.
- Agree on patient or guardian proof of access before integrating referrals. Support expiry and revocation. Public guidance stays available without login. Never authorize a read with only name, phone, reference, ticket or an opaque ID.
- Derive role and clinic assignment from the authenticated server session. Check ownership and fields for every read and update. A different ABTC cannot see or modify the case. Admin receives aggregate reporting. Reject client-supplied staff roles, categories as clinical findings, queue position and ticket creation.
- Apply rate limits, payload size limits, validated fields, idempotency and conflict checks. Record server actor, operation, time and outcome in restricted audit logs. Keep raw patient content and secrets out of diagnostics. See [OWASP object authorization](https://owasp.org/API-Security/editions/2023/en/0xa1-broken-object-level-authorization/).

## Android entry points and release

- Keep the launcher externally reachable. Default private components to non-exported. Treat incoming intents and external links as untrusted. Validate scheme, host and allowed route. Re-authorize before displaying a private record.
- Ask only when the user selects a feature. No background location or contacts access. Prefer `ACTION_DIAL`, with a validated public number and its source visible. Handle missing apps. Notifications, if adopted, remain optional.
- Use synthetic fixtures in local and integration tests. Keep debug endpoints, verbose networking, sample providers and test actions out of release. Review the merged manifest and release artifact. Check dependency provenance, signing and the official distribution URL.
- If exposure is suspected, stop affected data flows, restrict access, notify the project’s privacy/security lead, retain only authorized evidence and follow the approved incident plan. Do not paste real patient records into issues, AI chats or screenshots.

Use the [Android security guide](https://developer.android.com/privacy-and-security/security-best-practices) for implementation review. Record unresolved decisions in the [roadmap](Roadmap.md).

## B1.02 street map

MapLibre renders a local style. No map credential, billing account or Play services are needed. ACCESS_NETWORK_STATE detects validated connectivity. Browsing the map requires no location permission. Approximate location is optional during onboarding and in Centers → Search area. Search area requests coarse access only when the user taps the crosshair and accepts the rationale. With permission already granted, the crosshair starts a single lookup. The Android location and geocoding providers handle the estimate. The app matches the town against the public directory and never submits coordinates to the clinic API or writes this choice to Home. Manual choice cancels any pending lookup.

### Driving routes and unconfirmed listings

Opening Map or choosing Nearest, Open now or recenter checks location providers and foreground permission. Explain the need before starting the platform prompt. Manual browsing stays available. Recheck access when returning from Settings. Approximate fixes are for local distances only. A driving route needs a separate explicit choice after a notice naming the server and explaining automatic updates when off route. No background access. Position, destination pairing and returned road stay in memory. Do not include them in analytics, crash reports, local files or saved state. Leaving Centers or clearing the trip stops sharing.

HTTPS protects the request in transit. The configured OSRM operator can see the originating IP and the two coordinates, including on reroutes. The public demo has no uptime commitment. Assess retention and service terms before wider use. The app sends no patient identity or search history. Only the public destination enters the external Google Maps link.

Research never authorizes care intake. Anonymous and authenticated clients have no access to the listing table. The existing read-only RPC returns only published listings in published towns. The app ignores eligibility, live status and any verification date on LISTED rows.

OpenFreeMap provides the OpenStreetMap vector tiles and map fonts. Requests reveal an IP address, Rabi app identifier, viewed area and zoom. Keep patient information, search terms and clinic names out of URLs. Keep attribution visible and linked, respect origin caching headers and disable prefetch. Review [OpenFreeMap](https://openfreemap.org/) service availability and app disclosures before distribution.
