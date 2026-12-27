-- RabiCheck data stays outside the schemas exposed by PostgREST.
create schema if not exists private;
create schema if not exists internal;
revoke all on schema internal, private from public, anon, authenticated;
create extension if not exists pgcrypto with schema extensions;

create table private.centers (
  id uuid primary key default gen_random_uuid(),
  is_sample boolean not null default false,
  name text not null check (length(btrim(name)) between 1 and 180),
  type text not null check (type in ('ABTC','RHU')),
  town_id text not null references public.towns(id),
  address text not null check (length(btrim(address)) between 1 and 300),
  latitude numeric(9,6) check (latitude between -90 and 90),
  longitude numeric(9,6) check (longitude between -180 and 180),
  point_verified_at timestamptz,
  phone text check (phone ~ '^[+0-9() -]{5,40}$' and phone ~ '[0-9]'),
  hours jsonb check (jsonb_typeof(hours) = 'object'),
  accreditation text,
  registry_ref text unique check (btrim(registry_ref) <> ''),
  verified_by uuid references auth.users(id),
  verified_at timestamptz,
  contact_checked_at timestamptz,
  active boolean not null default false,
  published boolean not null default false,
  participating boolean not null default false,
  accepting_referrals boolean not null default false,
  updated_at timestamptz not null default now(),
  version integer not null default 1 check (version > 0),
  check (not is_sample or name like 'SAMPLE %'),
  check ((latitude is null) = (longitude is null)),
  check (point_verified_at is null or (latitude is not null and verified_at is not null)),
  check (verified_at is null or (registry_ref is not null and (verified_by is not null or is_sample)
    and (type = 'RHU' or coalesce(btrim(accreditation),'') <> ''))),
  check (not published or verified_at is not null),
  check (not participating or type = 'ABTC'),
  check (not accepting_referrals or (participating and active and published and phone is not null
    and hours is not null and contact_checked_at is not null))
);
create index centers_directory on private.centers(town_id, type, name, id) where published and active;

create table private.portal_accounts (
  user_id uuid primary key references auth.users(id),
  display_name text not null check (length(btrim(display_name)) between 1 and 150),
  role text not null check (role in ('ADMIN','HEALTH_OFFICE','STAFF')),
  center_id uuid references private.centers(id),
  office text,
  active boolean not null default true,
  verified_by uuid references auth.users(id),
  verified_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  version integer not null default 1 check (version > 0),
  check ((role='STAFF') = (center_id is not null))
);
create index staff_coverage on private.portal_accounts(center_id) where active and role='STAFF';

create table private.vaccine_reports (
  id uuid primary key default gen_random_uuid(),
  center_id uuid not null references private.centers(id),
  status text not null check (status in ('AVAILABLE','LIMITED','OUT_OF_STOCK','UNKNOWN')),
  note text check (note in ('SUPPLY_CONFIRMED','CALL_FIRST','CHECK_ALTERNATIVES','NO_CURRENT_REPORT')),
  reported_by uuid not null references auth.users(id),
  reported_at timestamptz not null,
  expires_at timestamptz not null check (expires_at > reported_at),
  center_version integer not null check (center_version > 0),
  unique(center_id, center_version)
);

create table private.audit_log (
  id uuid primary key default gen_random_uuid(),
  actor_id uuid not null,
  actor_role text not null check (actor_role in ('STAFF','ADMIN','HEALTH_OFFICE')),
  action text not null check (action in ('SAVE_CENTER','VERIFY_CENTER','CENTER_ACCESS','MANAGE_STAFF',
    'UPDATE_CONTACT','REPORT_VACCINE','SAVE_CONTENT','PUBLISH_CONTENT','ARCHIVE_CONTENT',
    'QUEUE_READ','CASE_READ','ACTIVITY_READ','CONTACT','PRINT','MISMATCH','REPORT_READ')),
  center_id uuid references private.centers(id),
  occurred_at timestamptz not null default clock_timestamp(),
  outcome text not null default 'OK' check (outcome in ('OK','MISMATCH'))
);
create index audit_recent on private.audit_log(occurred_at desc);

create table private.content_items (
  id uuid primary key default gen_random_uuid(),
  is_sample boolean not null default false,
  kind text not null check (kind in ('GUIDE','RULE_SET','POST')),
  topic text not null check (topic ~ '^[A-Z][A-Z0-9_]{0,59}$'),
  guide_id uuid references private.content_items(id),
  version integer not null default 1 check (version > 0),
  updated_at timestamptz not null default now(),
  check ((kind = 'POST') = (guide_id is not null)),
  check (guide_id <> id)
);
create table private.content_versions (
  id uuid primary key default gen_random_uuid(),
  item_id uuid not null references private.content_items(id),
  revision integer not null check (revision > 0),
  locale text not null check (locale in ('en','fil')),
  title text not null check (length(btrim(title)) between 1 and 200),
  body jsonb not null check (jsonb_typeof(body)='object' and octet_length(body::text) <= 131072),
  sources jsonb not null default '[]' check (jsonb_typeof(sources)='array'),
  state text not null default 'DRAFT' check (state in ('DRAFT','PUBLISHED','ARCHIVED')),
  edited_by uuid references auth.users(id),
  updated_at timestamptz not null default now(),
  version integer not null default 1 check (version > 0),
  reviewer_name text check (length(btrim(reviewer_name)) between 1 and 150),
  review_date date,
  valid_through timestamptz,
  published_at timestamptz,
  withdrawn_at timestamptz,
  unique(item_id,locale,revision),
  check (state <> 'PUBLISHED' or (
    published_at is not null and review_date is not null and reviewer_name is not null
    and jsonb_array_length(sources)>0 and (valid_through is null or valid_through>published_at)
    and withdrawn_at is null and body <> '{}'::jsonb))
);
create unique index content_one_release on private.content_versions(item_id,locale) where state='PUBLISHED';
create index content_feed on private.content_versions(locale,published_at desc,id) where state='PUBLISHED';

create table private.consent_notices (
  id uuid primary key default gen_random_uuid(),
  notice_version text not null check (btrim(notice_version)<>''),
  locale text not null check (locale in ('en','fil')),
  body text not null check (btrim(body)<>''),
  purpose text not null check (purpose='SHARE_WITH_CENTER'),
  payload_version integer not null check (payload_version > 0),
  approved_by text not null check (btrim(approved_by)<>''),
  approved_at timestamptz not null,
  effective_at timestamptz not null check (effective_at>=approved_at),
  valid_through timestamptz not null check (valid_through>effective_at),
  retired_at timestamptz,
  unique(notice_version,locale,payload_version)
);
create unique index one_active_notice on private.consent_notices(locale,payload_version) where retired_at is null;

create table private.submission_limits (
  singleton boolean primary key default true check(singleton),
  hourly_cap integer not null check (hourly_cap>0),
  active_cap integer not null check (active_cap>0)
);
insert into private.submission_limits(hourly_cap,active_cap) values (5,3);

create table private.clinic_queues (
  id uuid primary key default gen_random_uuid(),
  center_id uuid not null references private.centers(id),
  clinic_date date not null,
  last_number integer not null default 0 check (last_number>=0),
  unique(center_id,clinic_date),
  unique(id,center_id)
);

create table private.referrals (
  id uuid primary key default gen_random_uuid(),
  owner_id uuid not null references auth.users(id),
  is_sample boolean not null default false,
  request_id uuid not null,
  incident_id uuid not null,
  center_id uuid not null references private.centers(id),
  center_name_at_send text not null check (btrim(center_name_at_send)<>''),
  queue_id uuid not null,
  ticket_number integer not null check (ticket_number>0),
  ticket text generated always as ('A-' || case when ticket_number<10 then '0' else '' end || ticket_number::text) stored,
  reference text not null unique check (reference ~ '^RB-[0-9]{4}-[A-Z0-9]{8}$'),
  state text not null default 'NEW' check (state in ('NEW','RECEIVED','ARRIVED','CALLED','SERVING','CLOSED','NOT_CONFIRMED')),
  version integer not null default 1 check (version>0),
  submitted_at timestamptz not null,
  status_at timestamptz not null,
  updated_at timestamptz not null,
  terminal_at timestamptz,
  unique(owner_id, request_id),
  unique(queue_id,ticket_number),
  unique(id,center_id),
  foreign key (queue_id,center_id) references private.clinic_queues(id,center_id),
  check ((state in ('CLOSED','NOT_CONFIRMED')) = (terminal_at is not null)),
  check (submitted_at<=status_at and status_at<=updated_at)
);
create unique index one_active_incident on private.referrals(owner_id,incident_id) where terminal_at is null;
create index owner_sends on private.referrals(owner_id,submitted_at desc);
create index active_queue on private.referrals(center_id,queue_id,ticket_number) where terminal_at is null;
create index clinic_history on private.referrals(center_id,submitted_at desc);

create table private.submission_snapshots (
  referral_id uuid primary key references private.referrals(id),
  summary_id uuid not null,
  revision integer not null check (revision>0),
  locale text not null check(locale in ('en','fil')),
  confirmed_at timestamptz not null,
  confirmed_facts jsonb not null check (jsonb_typeof(confirmed_facts)='object'),
  reviewed_text text not null check (length(btrim(reviewed_text)) between 1 and 4000),
  incident_town_id text references public.towns(id),
  reported_category text check (reported_category in ('I','II','III')),
  rule_version_id uuid references private.content_versions(id),
  patient_name text not null check (length(btrim(patient_name)) between 1 and 150 and patient_name ~ '[[:alpha:]]'),
  age_years integer not null check (age_years between 0 and 120),
  mobile text not null check (mobile ~ '^09[0-9]{9}$'),
  barangay text not null check (length(btrim(barangay)) between 1 and 100),
  patient_town_id text not null references public.towns(id),
  guardian_name text check (length(btrim(guardian_name)) between 1 and 150 and guardian_name ~ '[[:alpha:]]'),
  guardian_relationship text check (length(btrim(guardian_relationship)) between 1 and 100),
  payload_version integer not null check (payload_version=1),
  payload_digest bytea not null check(octet_length(payload_digest)=32),
  notice_version text not null,
  consent_language text not null,
  consent_action text not null check (consent_action='SHARE_WITH_CENTER'),
  actor_role text not null check(actor_role in ('SELF','GUARDIAN')),
  accepted_at timestamptz not null check(accepted_at>=confirmed_at),
  recorded_at timestamptz not null,
  foreign key (notice_version,consent_language,payload_version)
    references private.consent_notices(notice_version,locale,payload_version),
  check ((reported_category is null)=(rule_version_id is null)),
  check ((age_years<18 and actor_role='GUARDIAN' and guardian_name is not null and guardian_relationship is not null)
      or (age_years>=18 and actor_role='SELF' and guardian_name is null and guardian_relationship is null))
);
-- An intake cannot commit without the exact reviewed snapshot.
alter table private.referrals add constraint requires_snapshot foreign key(id)
  references private.submission_snapshots(referral_id) deferrable initially deferred;

create table private.queue_events (
  id uuid primary key default gen_random_uuid(),
  referral_id uuid not null,
  center_id uuid not null,
  action_id uuid not null,
  actor_id uuid not null,
  action text not null,
  previous_state text,
  new_state text not null,
  server_time timestamptz not null,
  revision integer not null check (revision>0),
  expected_version integer,
  reason_code text check (reason_code in ('DUPLICATE','IDENTITY_UNVERIFIED','NO_SHOW')),
  identity_checked boolean,
  guardian_checked boolean,
  action_digest bytea not null check(octet_length(action_digest)=32),
  unique(actor_id,action_id),
  unique(referral_id,revision),
  foreign key(referral_id,center_id) references private.referrals(id,center_id),
  check ((action='DECLINE')=(reason_code is not null)),
  check ((action='ACCEPT' and previous_state is null and new_state='NEW' and expected_version is null and revision=1)
      or (previous_state is not null and expected_version is not null and revision=expected_version+1 and
      (action,previous_state,new_state) in (('RECEIVE','NEW','RECEIVED'),('ARRIVE','RECEIVED','ARRIVED'),
      ('CALL','ARRIVED','CALLED'),('START_SERVICE','CALLED','SERVING'),('CLOSE','SERVING','CLOSED'),
      ('DECLINE','NEW','NOT_CONFIRMED'),('DECLINE','RECEIVED','NOT_CONFIRMED'))))
);
create index clinic_events on private.queue_events(center_id,server_time desc);

-- Private storage has no client policies. Only narrowly scoped RPC owners get access later.
do $securing$
declare rel text;
begin
  foreach rel in array array['centers','portal_accounts','vaccine_reports','audit_log',
    'content_items','content_versions','consent_notices','submission_limits','clinic_queues',
    'referrals','submission_snapshots','queue_events']
  loop
    execute format('alter table private.%I enable row level security', rel);
    execute format('revoke all on private.%I from public, anon, authenticated', rel);
  end loop;
end
$securing$;
