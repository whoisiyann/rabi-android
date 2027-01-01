# RabiCheck architecture

## System boundaries

| Client | Identity and data path | Responsibility |
| --- | --- | --- |
| [Android](mobile/PLAN.md#folder-structure) | Local resources and public PostgREST reads. Patient Auth for intake is planned. | Help before setup, location choice, public directory and education. Keep question drafts separate from future submissions. |
| [Web portal](web/PLAN.md#folder-structure) | Supabase Auth → `my_portal` → role-limited RPCs in a separate checkout. | Staff access, clinic publication and assigned contact updates. The sample dashboard uses separate browser storage. |
| [Supabase](DATABASE.md) | Public projections and validated RPCs over protected tables. | Enforce role, ownership, eligibility and queue order. Both clients must refresh after a change. |
| [Ask Rabi](ASK_RABI.md#release-decision) | Proposed Edge Function only. No active public model path. | Keep patient help local. Never give chat access to referral operations. |

## Android architecture

The [app module](../app/build.gradle.kts) uses Kotlin, XML Views, View Binding, Material DayNight and AndroidX Navigation. The namespace is `com.rabicheck.app`. Keep the single module, SDK floor 26 and [version catalog](../gradle/libs.versions.toml).

## How a screen gets data

1. [MainActivity](../app/src/main/java/com/rabicheck/app/MainActivity.kt) hosts [the navigation graph](../app/src/main/res/navigation/onboarding.xml). Fragments bind controls, forward actions and collect state while the view is active. Keep navigation and Android permission prompts here.
2. ViewModels use coroutines and observable state. For example, [CenterListViewModel](../app/src/main/java/com/rabicheck/app/viewmodel/centers/CenterListViewModel.kt) filters a common directory for list and map. Preserve selection across display changes.
3. [CenterRepository](../app/src/main/java/com/rabicheck/app/data/repository/CenterRepository.kt) follows pages and checks records. Sources under [data/remote](../app/src/main/java/com/rabicheck/app/data/remote/) translate network formats. Keep business decisions out of adapters and XML.
4. [PublicClient](../app/src/main/java/com/rabicheck/app/data/remote/PublicClient.kt) installs PostgREST lazily. Missing configuration fails the read. Handle errors at the feature boundary. Keep domain logic testable with injected sources and clocks.

## Boundaries to preserve

| Area | In this checkout |
| --- | --- |
| Setup | Preferences store completion and selected town. AppCompat handles language. The [town factory](../app/src/main/java/com/rabicheck/app/di/TownDirectoryFactory.kt) uses a remote source. Continue without filtering if it is unavailable. |
| Guidance | [Main wound-care graph](../app/src/main/res/navigation/wound_care.xml) provides the first-aid fallback. [Debug](../app/src/debug/res/navigation/wound_care.xml) overrides it. The [release checker entry](../app/src/release/java/com/rabicheck/app/ui/checker/FirstAidFallback.kt) also opens first aid. |
| Maps | The bundled outline can render without street tiles. MapLibre handles streets. OSRM supplies driving routes. See [location boundaries](SECURITY.md#location-and-external-apps). |
| Drafts | [AskDraftViewModel](../app/src/main/java/com/rabicheck/app/viewmodel/home/AskDraftViewModel.kt) holds a question in memory. It has no incident or queue ownership. |

## When a clinic changes

1. An assigned staff member confirms a phone edit in the portal. The portal sends the clinic identity and expected version. The server checks the assignment and version.
2. A successful response allows the portal to refresh. A stale edit requires another read and review. Never silently overwrite a newer value.
3. Android picks up the published value through `list_centers` on refresh. The map, list and detail screen must refer to the same clinic ID. No push update is assumed.

## Proposed additions

Keep question, incident draft, confirmed summary and submission attempt separate. A draft can change. Confirmation freezes a revision. Consent binds it to one recipient. A receipt comes only from the server. Use a distinct repository per boundary, inject test doubles and avoid passing private fields through navigation. See [API](API.md) and [Ask Rabi](ASK_RABI.md).
