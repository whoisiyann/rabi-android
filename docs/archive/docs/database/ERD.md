> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck ERD at cardinality

[Buksan sa Lucidchart](https://lucid.app/lucidchart/ec0eedec-4e79-48fe-9e41-2c4c2a418d7e/edit?page=4prZqDH-25eU) · [PNG](../../../../database/RabiCheck-ERD.png) · [Kahulugan ng mga field](DATA_DICTIONARY.md) · [SQL para sa mga relasyon](../../../../database/check_relationships.sql)

Iisang page ang ERD. Maaaring i-edit sa Lucidchart ang bawat table, field, key at linya. May 153 field sa 14 na table ng RabiCheck. Pitong piling field lang ang ipinapakita sa `auth.users`, ang table na pinamamahalaan ng Supabase Auth.

## Bakit hiwalay ang referral_limits?

Iisang row ang nagtatakda ng limit para sa lahat ng clinic. Binabasa ito ng `submit_referral` at binibilang ang mga referral ng kasalukuyang account sa lahat ng clinic. Sa kasalukuyang setting, hanggang **5 bagong referral sa nakaraang 60 minuto** at **3 sabay na bukas** ang pinapayagan bawat account. Kapag isinara ang isa, may puwang muli para sa aktibong referral pero kasama pa rin ito sa bilang sa loob ng 60 minuto.

Walang pinipiling settings row ang isang clinic o referral. Kaya walang foreign key (FK) na iguguhit. Ang `single_row` ay primary key (PK) na puwedeng maging `true` lang. Isang row lang ang puwedeng ilagay, pero puwedeng mawalan ng row ang table. Hihinto ang bagong submission kapag walang mabasang settings. Kasama na ang pagsusuring ito sa [readiness check](../../../../database/check_readiness.sql).

## Pagbasa sa mga susi at linya

- Nasa itaas ng guhit ang lahat ng bahagi ng PK. Kasunod ang mga FK at iba pang field. Kapag parehong PK at FK ang isang field, nasa itaas ito at may dalawang marka.
- Sa loob ng isang table, ang magkaparehong numero ng FK ay bahagi ng **iisang** key. Sa `referrals`, ang `clinic_id` ay FK3 sa `clinics` at bahagi rin ng FK4 kasama ang `queue_id`. Kaya hindi maipapareha ang referral sa pila ng ibang clinic.
- Ang bilog ay nangangahulugang puwedeng wala, ang dalawang guhit ay eksaktong isa, at ang sanga ay marami. Sa talaan, ang `1` ay eksaktong isa, `0..1` ay wala o isa, at `0..*` ay wala, isa o marami.
- Halimbawa, sa linyang **receives**, ang isang referral ay may eksaktong isang clinic. Ang isang clinic ay puwedeng walang referral o magkaroon ng marami.

![RabiCheck tables and relationships](../../../../database/RabiCheck-ERD.png)

## Lahat ng 23 relasyon sa Supabase

Ang unang bilang ay kung ilang parent ang puwede sa isang child. Ang pangalawa ay kung ilang child ang puwede sa isang parent. Nakalista ang mga bahagi ng bawat composite key ayon sa pagkakapares sa SQL. Sa Lucidchart, sa unang field ng pares nakakabit ang linya.

| Parent at field | Parent bawat child | Label | Child bawat parent | Child at field | FK sa child |
| --- | --- | --- | --- | --- | --- |
| `clinics.id` | `0..1` | logs | `0..*` | `activity_logs.clinic_id` | FK |
| `public.towns.id` | `1` | locates | `0..*` | `clinics.town_id` | FK1 |
| `auth.users.id` | `0..1` | verifies | `0..*` | `clinics.verified_by` | FK2 |
| `health_content.id` | `1` | has versions | `0..*` | `content_versions.content_id` | FK1 |
| `auth.users.id` | `0..1` | edits | `0..*` | `content_versions.edited_by` | FK2 |
| `clinics.id` | `1` | opens | `0..*` | `daily_queues.clinic_id` | FK |
| `health_content.id` | `0..1` | links | `0..*` | `health_content.guide_id` | FK |
| `clinics.id` | `0..1` | matches | `0..*` | `provider_listings.clinic_id` | FK2 |
| `public.towns.id` | `1` | lists | `0..*` | `provider_listings.town_id` | FK1 |
| `referrals.(id, clinic_id)` | `1` | records | `0..*` | `queue_history.(referral_id, clinic_id)` | FK1 |
| `content_versions.id` | `0..1` | explains | `0..*` | `referral_details.checker_version_id` | FK3 |
| `public.towns.id` | `1` | residence | `0..*` | `referral_details.home_town_id` | FK4 |
| `public.towns.id` | `0..1` | incident site | `0..*` | `referral_details.incident_town_id` | FK2 |
| `consent_notices.(notice_version, language_code, payload_version)` | `1` | authorizes | `0..*` | `referral_details.(notice_version, consent_language, payload_version)` | FK5 |
| `referrals.id` | `1` | preserves | `1` | `referral_details.referral_id` | FK1 |
| `clinics.id` | `1` | receives | `0..*` | `referrals.clinic_id` | FK3 |
| `daily_queues.(id, clinic_id)` | `1` | numbers | `0..*` | `referrals.(queue_id, clinic_id)` | FK4 |
| `auth.users.id` | `1` | submits | `0..*` | `referrals.submitted_by` | FK2 |
| `clinics.id` | `0..1` | assigns | `0..*` | `staff_accounts.clinic_id` | FK2 |
| `auth.users.id` | `1` | identifies | `0..1` | `staff_accounts.user_id` | FK1 |
| `auth.users.id` | `0..1` | authorizes | `0..*` | `staff_accounts.verified_by` | FK3 |
| `clinics.id` | `1` | tracks | `0..*` | `vaccine_reports.clinic_id` | FK1 |
| `auth.users.id` | `1` | reports | `0..*` | `vaccine_reports.reported_by` | FK2 |

## Mga detalyeng mahalaga sa defense

- **Bakit 24 FK pero 23 linya?** May FK mula sa `referral_details.referral_id` patungo sa `referrals.id` at may pabalik na FK mula sa `referrals.id` patungo sa `referral_details.referral_id`. Parehong PK ang dalawang field. Sa dulo ng transaction sinusuri ang pabalik na FK. Eksaktong isang pares ang kailangang ma-save. Iisa ang linya, **preserves**.
- **Bakit optional ang clinic ng account?** Kailangan ng eksaktong isang clinic kapag `STAFF` ang role. Walang naka-assign na clinic ang `ADMIN` at `HEALTH_OFFICE`. Bawat Auth account ay puwedeng magkaroon ng hanggang isang `staff_accounts` row.
- **Aling bayan ang kailangan?** Kailangan ang `home_town_id`. Puwedeng walang `incident_town_id` kung hindi alam ang lugar ng insidente.
- **Bakit zero ang minimum sa queue history?** Walang FK na nag-uutos na may history ang bawat referral. Sa normal na pag-submit, awtomatikong nagsusulat ng unang `ACCEPT` ang function. Magkaiba ang ipinapatupad ng FK at ang ginagawa ng function.
- **Bakit walang linya sa performed_by?** Iniimbak ng `activity_logs` at `queue_history` ang ID ng gumawa noong nangyari ang aksyon. Walang direktang FK sa Auth ang mga field na ito. Hindi sila patunay na may access pa ngayon ang account.

## Paano muling i-check

Sa Supabase SQL Editor, gamitin ang [check_relationships.sql](../../../../database/check_relationships.sql). Sa bersiyong ito, dapat may 24 na resulta at lahat ay `validated = true`. Ihambing ang mga column at bilang sa talaan sa itaas. Hiwalay ang [check_readiness.sql](../../../../database/check_readiness.sql) para sa aktibong clinic, account, settings at aprubadong content. Parehong read-only ang mga query.

Para sa [MySQL alternative](../../database/README.md#mysql-differences), 23 lang ang FK. Kailangang sabay na i-save ng backend ang referral at detalye sa iisang transaction. Para sa Supabase ang cardinality na nasa ERD.
