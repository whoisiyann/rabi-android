> **Archive** · Historical reference only. Use the [current guides](../../../README.md) for decisions, safety rules and implementation status.

# RabiCheck data dictionary

14 application tables and 153 fields. The Supabase Auth service owns the login records. PK identifies a row. FK links it to another table. Required means the SQL column is declared NOT NULL. The generated ticket is always calculated from a required number. Clients must omit the label on writes.

The CSV includes the previous field names for migration review. The names of the API parameters and JSON properties can differ from the storage names. Refer to the [client guide](CLIENT_GUIDE.md) when writing application code.

## public.towns

PSGC municipality and city names used by the directory and the patient form.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | text | Yes | PSGC municipality or city |
| display_name |  | text | Yes | Public name |
| province |  | text | Yes | Province filter |
| is_published |  | boolean | Yes | Publication switch |

## private.provider_listings

One entry in an official PhilHealth list. The office can match it to a clinic after checking the evidence.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| list_date | PK | date | Yes | Date of the PhilHealth list |
| entry_number | PK | integer | Yes | Number printed on that list |
| facility_name |  | text | Yes | Facility name as listed |
| town_id | FK | text | Yes | Matched PSGC code, including its leading zero |
| accreditation_expires_on |  | date | Yes | Expiry printed on this list. Check for renewal before use |
| source_url |  | text | Yes | Source page for the listing |
| clinic_id | FK | uuid | No | Optional clinic match after independent review |

## private.clinics

One clinic whose details an authorized worker can verify. Public listing, participation and intake have separate controls.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Clinic record |
| name |  | text | Yes | Official public name |
| clinic_type |  | text | Yes | ABTC or RHU |
| town_id | FK | text | Yes | PSGC code of the town where the clinic is located |
| address |  | text | Yes | Public clinic address |
| latitude |  | numeric(9,6) | No | Clinic north coordinate in degrees |
| longitude |  | numeric(9,6) | No | Clinic east coordinate in degrees |
| map_pin_verified_at |  | timestamptz | No | Point verified for display |
| phone |  | text | No | Public contact with formatting |
| opening_hours |  | jsonb | No | Weekly Manila intervals by day |
| accreditation |  | text | No | ABTC accreditation evidence |
| registry_number |  | text | No | Stable registry identifier |
| verified_by | FK | uuid | No | User who checked the clinic information |
| verified_at |  | timestamptz | No | Directory approval time |
| contact_checked_at |  | timestamptz | No | Last contact confirmation |
| is_active |  | boolean | Yes | Whether the clinic is active |
| is_published |  | boolean | Yes | Directory release |
| is_participating |  | boolean | Yes | ABTC joins referral network |
| accepting_referrals |  | boolean | Yes | Intake switch |
| updated_at |  | timestamptz | Yes | Last write |
| version |  | integer | Yes | Edit number used to reject outdated changes |

## private.staff_accounts

One work assignment for a confirmed login. STAFF has one assigned clinic. ADMIN and HEALTH_OFFICE work across clinics.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| user_id | PK, FK | uuid | Yes | Confirmed Auth identity and primary key |
| display_name |  | text | Yes | Staff or oversight display name |
| role |  | text | Yes | STAFF, HEALTH_OFFICE or ADMIN |
| clinic_id | FK | uuid | No | Assigned ABTC |
| office |  | text | No | Name of the responsible office |
| is_active |  | boolean | Yes | Current access switch |
| verified_by | FK | uuid | No | Granting operator |
| verified_at |  | timestamptz | Yes | Assignment verification time |
| updated_at |  | timestamptz | Yes | Latest change |
| version |  | integer | Yes | Number checked to prevent conflicting assignment edits |

## private.vaccine_reports

One vaccine status report. Older entries stay in history. An expired report is displayed as unknown.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Report identity |
| clinic_id | FK | uuid | Yes | Reporting clinic |
| status |  | text | Yes | AVAILABLE, LIMITED, OUT_OF_STOCK or UNKNOWN |
| note |  | text | No | Controlled public message code |
| reported_by | FK | uuid | Yes | Assigned Staff identity, private |
| reported_at |  | timestamptz | Yes | Submission time |
| expires_at |  | timestamptz | Yes | 24 hours after submission |
| clinic_version |  | integer | Yes | Resulting directory version |

## private.activity_logs

One protected portal action, such as accessing a case or changing a clinic. Patient narratives are excluded.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Event identity |
| performed_by |  | uuid | Yes | Acting account ID at action time |
| performed_by_role |  | text | Yes | Role at action time |
| action |  | text | Yes | Allowlisted operation |
| clinic_id | FK | uuid | No | Clinic context when needed |
| occurred_at |  | timestamptz | Yes | Server event time |
| outcome |  | text | Yes | OK or MISMATCH |

## private.health_content

One topic or post shared across languages and revisions. A post can link to a guide.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Stable content identity |
| content_type |  | text | Yes | GUIDE, RULE_SET or POST |
| topic |  | text | Yes | Uppercase topic code |
| guide_id | FK | uuid | No | Target of a post |
| version |  | integer | Yes | Current edit number used to check changes and assign revisions |
| updated_at |  | timestamptz | Yes | Latest edit or state change |

## private.content_versions

One language and revision of a guide, post or set of checker rules. Old submissions can refer to the exact version.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Specific release or draft |
| content_id | FK | uuid | Yes | Parent across translations |
| revision |  | integer | Yes | Content revision, may have gaps |
| language_code |  | text | Yes | en or fil |
| title |  | text | Yes | Public headline |
| body |  | jsonb | Yes | Guide items, checker rules or post text |
| sources |  | jsonb | Yes | Array of title, url and section objects |
| state |  | text | Yes | DRAFT, PUBLISHED or ARCHIVED |
| edited_by | FK | uuid | No | User who edited the content |
| updated_at |  | timestamptz | Yes | Last state change |
| version |  | integer | Yes | Number checked to prevent conflicting version edits |
| reviewer_name |  | text | No | Reviewer name |
| review_date |  | date | No | Manila review day |
| valid_through |  | timestamptz | No | Exclusive expiry |
| published_at |  | timestamptz | No | First publication time |
| withdrawn_at |  | timestamptz | No | Archive time |

## private.consent_notices

One approved version of the notice in one language. The original wording remains available when the notice is retired.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Notice identity |
| notice_version |  | text | Yes | Immutable notice code |
| language_code |  | text | Yes | en or fil |
| body |  | text | Yes | Exact disclosure displayed |
| purpose |  | text | Yes | SHARE_WITH_CENTER |
| payload_version |  | integer | Yes | Supported payload format |
| approved_by |  | text | Yes | Name of the person who approved the notice |
| approved_at |  | timestamptz | Yes | Approval instant |
| effective_at |  | timestamptz | Yes | Start inclusive |
| valid_through |  | timestamptz | Yes | End exclusive |
| retired_at |  | timestamptz | No | Manual retirement |

## private.referral_limits

One shared settings row. It controls submission frequency and the number of open referrals per patient account.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| single_row | PK | boolean | Yes | Must be true |
| max_per_hour |  | integer | Yes | New acceptances per rolling hour, default 5 |
| max_active_referrals |  | integer | Yes | Maximum open referrals at a time, initially 3 |

## private.daily_queues

One counter per clinic and Manila calendar day. Concurrent submissions must get different tickets.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Queue identity |
| clinic_id | FK | uuid | Yes | Receiving ABTC |
| clinic_date |  | date | Yes | Asia/Manila issue date |
| last_ticket_number |  | integer | Yes | Last assigned positive number or initial zero |

## private.referrals

One patient request, its ticket and current progress. Retrying the same request returns the original receipt.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK, FK | uuid | Yes | Accepted referral |
| submitted_by | FK | uuid | Yes | Submitting Auth identity |
| request_id |  | uuid | Yes | Owner-scoped retry UUID |
| incident_id |  | uuid | Yes | Client incident UUID |
| clinic_id | FK | uuid | Yes | Chosen ABTC |
| clinic_name_at_submission |  | text | Yes | Clinic name the patient saw when sending |
| queue_id | FK | uuid | Yes | Daily queue with same center |
| ticket_number |  | integer | Yes | Atomic counter value |
| ticket |  | text | Generated | The database builds this label from ticket_number. Omit it on writes. |
| reference |  | text | Yes | RB-year-eight uppercase characters |
| state |  | text | Yes | Internal seven-state workflow |
| version |  | integer | Yes | Includes position-only changes |
| submitted_at |  | timestamptz | Yes | Acceptance time |
| status_changed_at |  | timestamptz | Yes | Last public status change |
| updated_at |  | timestamptz | Yes | Latest revision including rank |
| ended_at |  | timestamptz | No | CLOSED or NOT_CONFIRMED time |

## private.referral_details

One fixed copy of the confirmed facts and consent for one referral. Patient and guardian details stay separate from the live queue.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| referral_id | PK, FK | uuid | Yes | Parent and shared key |
| summary_id |  | uuid | Yes | ID of the summary reviewed on the phone |
| revision |  | integer | Yes | Accepted summary revision |
| language_code |  | text | Yes | Summary language |
| confirmed_at |  | timestamptz | Yes | Explicit review time |
| incident_details |  | jsonb | Yes | Only submitted allowlisted facts |
| incident_summary |  | text | Yes | Patient-confirmed text, up to 4000 characters |
| incident_town_id | FK | text | No | Optional incident municipality |
| reported_exposure_category |  | text | No | Consented educational I, II or III |
| checker_version_id | FK | uuid | No | Matching checker revision |
| patient_name |  | text | Yes | Submitted patient name |
| patient_age |  | integer | Yes | Whole years 0 through 120 |
| mobile_number |  | text | Yes | Normalized 11-digit 09 number |
| barangay |  | text | Yes | Required barangay |
| home_town_id | FK | text | Yes | Patient residence |
| guardian_name |  | text | No | Adult acting for minor |
| guardian_relationship |  | text | No | Relationship to minor |
| payload_version | FK | integer | Yes | Format 1 |
| submission_hash |  | bytea | Yes | 32-byte SHA-256 of normalized JSONB |
| notice_version | FK | text | Yes | Accepted notice code |
| consent_language | FK | text | Yes | Notice locale |
| consent_action |  | text | Yes | SHARE_WITH_CENTER |
| performed_by_role |  | text | Yes | SELF or GUARDIAN |
| accepted_at |  | timestamptz | Yes | Consent action time |
| recorded_at |  | timestamptz | Yes | Server acceptance time |

## private.queue_history

One accepted action on a referral. Past actions cannot be silently edited when the current status changes.

| Field | Key | Type | Required | What it stores |
| --- | --- | --- | --- | --- |
| id | PK | uuid | Yes | Event identity |
| referral_id | FK | uuid | Yes | Subject referral |
| clinic_id | FK | uuid | Yes | Same center as referral |
| action_id |  | uuid | Yes | Request ID on acceptance or Staff retry ID |
| performed_by |  | uuid | Yes | Submitting identity or worker |
| action |  | text | Yes | ACCEPT or explicit Staff action |
| previous_state |  | text | No | Absent only on intake |
| new_state |  | text | Yes | Resulting state |
| action_time |  | timestamptz | Yes | Server event time |
| revision |  | integer | Yes | Resulting referral version |
| expected_version |  | integer | No | Previous version checked by Staff |
| reason_code |  | text | No | DUPLICATE, IDENTITY_UNVERIFIED or NO_SHOW |
| identity_checked |  | boolean | No | Arrival evidence |
| guardian_checked |  | boolean | No | Required for minor arrival |
| action_hash |  | bytea | Yes | 32-byte action fingerprint |
