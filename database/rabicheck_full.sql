-- RabiCheck | Fresh Supabase project only. Run as postgres once in an empty project.
-- Includes official reference data. Do not run on a linked installation or combine with CLI migrations.
begin;

-- Town directory
create table public.towns (
    id text primary key check (id = btrim(id) and id <> ''),
    display_name text not null check (btrim(display_name) <> ''),
    province text not null default 'Pangasinan' check (btrim(province) <> ''),
    is_published boolean not null default false
);

alter table public.towns enable row level security;

revoke all on table public.towns from public, anon, authenticated;
grant select (id, display_name) on table public.towns to anon, authenticated;

create policy "Read published Pangasinan towns"
    on public.towns for select
    to anon, authenticated
    using (is_published and province = 'Pangasinan');

-- Tables and constraints
-- RabiCheck data stays outside the schemas exposed by PostgREST.
create schema if not exists private;
create schema if not exists internal;
revoke all on schema internal, private from public, anon, authenticated;
create extension if not exists pgcrypto with schema extensions;

create table private.clinics (
  id uuid primary key default gen_random_uuid(),
  name text not null check (length(btrim(name)) between 1 and 180),
  clinic_type text not null check (clinic_type in ('ABTC','RHU')),
  town_id text not null references public.towns(id),
  address text not null check (length(btrim(address)) between 1 and 300),
  latitude numeric(9,6) check (latitude between -90 and 90),
  longitude numeric(9,6) check (longitude between -180 and 180),
  map_pin_verified_at timestamptz,
  phone text check (phone ~ '^[+0-9() -]{5,40}$' and phone ~ '[0-9]'),
  opening_hours jsonb check (jsonb_typeof(opening_hours) = 'object'),
  accreditation text,
  registry_number text unique check (btrim(registry_number) <> ''),
  verified_by uuid references auth.users(id),
  verified_at timestamptz,
  contact_checked_at timestamptz,
  is_active boolean not null default false,
  is_published boolean not null default false,
  is_participating boolean not null default false,
  accepting_referrals boolean not null default false,
  updated_at timestamptz not null default now(),
  version integer not null default 1 check (version > 0),
  check ((latitude is null) = (longitude is null)),
  check (map_pin_verified_at is null or (latitude is not null and verified_at is not null)),
  check (verified_at is null or (registry_number is not null and verified_by is not null
    and (clinic_type = 'RHU' or coalesce(btrim(accreditation),'') <> ''))),
  check (not is_published or verified_at is not null),
  check (not is_participating or clinic_type = 'ABTC'),
  check (not accepting_referrals or (is_participating and is_active and is_published and phone is not null
    and opening_hours is not null and contact_checked_at is not null))
);
create index centers_directory on private.clinics(town_id, clinic_type, name, id) where is_published and is_active;

create table private.staff_accounts (
  user_id uuid primary key references auth.users(id),
  display_name text not null check (length(btrim(display_name)) between 1 and 150),
  role text not null check (role in ('ADMIN','HEALTH_OFFICE','STAFF')),
  clinic_id uuid references private.clinics(id),
  office text,
  is_active boolean not null default true,
  verified_by uuid references auth.users(id),
  verified_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  version integer not null default 1 check (version > 0),
  check ((role='STAFF') = (clinic_id is not null))
);
create index staff_coverage on private.staff_accounts(clinic_id) where is_active and role='STAFF';

create table private.vaccine_reports (
  id uuid primary key default gen_random_uuid(),
  clinic_id uuid not null references private.clinics(id),
  status text not null check (status in ('AVAILABLE','LIMITED','OUT_OF_STOCK','UNKNOWN')),
  note text check (note in ('SUPPLY_CONFIRMED','CALL_FIRST','CHECK_ALTERNATIVES','NO_CURRENT_REPORT')),
  reported_by uuid not null references auth.users(id),
  reported_at timestamptz not null,
  expires_at timestamptz not null check (expires_at > reported_at),
  clinic_version integer not null check (clinic_version > 0),
  unique(clinic_id, clinic_version)
);

create table private.activity_logs (
  id uuid primary key default gen_random_uuid(),
  performed_by uuid not null,
  performed_by_role text not null check (performed_by_role in ('STAFF','ADMIN','HEALTH_OFFICE')),
  action text not null check (action in ('SAVE_CENTER','VERIFY_CENTER','CENTER_ACCESS','MANAGE_STAFF',
    'UPDATE_CONTACT','REPORT_VACCINE','SAVE_CONTENT','PUBLISH_CONTENT','ARCHIVE_CONTENT',
    'QUEUE_READ','CASE_READ','ACTIVITY_READ','CONTACT','PRINT','MISMATCH','REPORT_READ')),
  clinic_id uuid references private.clinics(id),
  occurred_at timestamptz not null default clock_timestamp(),
  outcome text not null default 'OK' check (outcome in ('OK','MISMATCH'))
);
create index audit_recent on private.activity_logs(occurred_at desc);

create table private.health_content (
  id uuid primary key default gen_random_uuid(),
  content_type text not null check (content_type in ('GUIDE','RULE_SET','POST')),
  topic text not null check (topic ~ '^[A-Z][A-Z0-9_]{0,59}$'),
  guide_id uuid references private.health_content(id),
  version integer not null default 1 check (version > 0),
  updated_at timestamptz not null default now(),
  check ((content_type = 'POST') = (guide_id is not null)),
  check (guide_id <> id)
);
create table private.content_versions (
  id uuid primary key default gen_random_uuid(),
  content_id uuid not null references private.health_content(id),
  revision integer not null check (revision > 0),
  language_code text not null check (language_code in ('en','fil')),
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
  unique(content_id,language_code,revision),
  check (state <> 'PUBLISHED' or (
    published_at is not null and review_date is not null and reviewer_name is not null
    and jsonb_array_length(sources)>0 and (valid_through is null or valid_through>published_at)
    and withdrawn_at is null and body <> '{}'::jsonb))
);
create unique index content_one_release on private.content_versions(content_id,language_code) where state='PUBLISHED';
create index content_feed on private.content_versions(language_code,published_at desc,id) where state='PUBLISHED';

create table private.consent_notices (
  id uuid primary key default gen_random_uuid(),
  notice_version text not null check (btrim(notice_version)<>''),
  language_code text not null check (language_code in ('en','fil')),
  body text not null check (btrim(body)<>''),
  purpose text not null check (purpose='SHARE_WITH_CENTER'),
  payload_version integer not null check (payload_version > 0),
  approved_by text not null check (btrim(approved_by)<>''),
  approved_at timestamptz not null,
  effective_at timestamptz not null check (effective_at>=approved_at),
  valid_through timestamptz not null check (valid_through>effective_at),
  retired_at timestamptz,
  unique(notice_version,language_code,payload_version)
);
create unique index one_active_notice on private.consent_notices(language_code,payload_version) where retired_at is null;

create table private.referral_limits (
  single_row boolean primary key default true check(single_row),
  max_per_hour integer not null check (max_per_hour>0),
  max_active_referrals integer not null check (max_active_referrals>0)
);
insert into private.referral_limits(max_per_hour,max_active_referrals) values (5,3);

create table private.daily_queues (
  id uuid primary key default gen_random_uuid(),
  clinic_id uuid not null references private.clinics(id),
  clinic_date date not null,
  last_ticket_number integer not null default 0 check (last_ticket_number>=0),
  unique(clinic_id,clinic_date),
  unique(id,clinic_id)
);

create table private.referrals (
  id uuid primary key default gen_random_uuid(),
  submitted_by uuid not null references auth.users(id),
  request_id uuid not null,
  incident_id uuid not null,
  clinic_id uuid not null references private.clinics(id),
  clinic_name_at_submission text not null check (btrim(clinic_name_at_submission)<>''),
  queue_id uuid not null,
  ticket_number integer not null check (ticket_number>0),
  ticket text generated always as ('A-' || case when ticket_number<10 then '0' else '' end || ticket_number::text) stored,
  reference text not null unique check (reference ~ '^RB-[0-9]{4}-[A-Z0-9]{8}$'),
  state text not null default 'NEW' check (state in ('NEW','RECEIVED','ARRIVED','CALLED','SERVING','CLOSED','NOT_CONFIRMED')),
  version integer not null default 1 check (version>0),
  submitted_at timestamptz not null,
  status_changed_at timestamptz not null,
  updated_at timestamptz not null,
  ended_at timestamptz,
  unique(submitted_by, request_id),
  unique(queue_id,ticket_number),
  unique(id,clinic_id),
  foreign key (queue_id,clinic_id) references private.daily_queues(id,clinic_id),
  check ((state in ('CLOSED','NOT_CONFIRMED')) = (ended_at is not null)),
  check (submitted_at<=status_changed_at and status_changed_at<=updated_at)
);
create unique index one_active_incident on private.referrals(submitted_by,incident_id) where ended_at is null;
create index owner_sends on private.referrals(submitted_by,submitted_at desc);
create index active_queue on private.referrals(clinic_id,queue_id,ticket_number) where ended_at is null;
create index clinic_history on private.referrals(clinic_id,submitted_at desc);

create table private.referral_details (
  referral_id uuid primary key references private.referrals(id),
  summary_id uuid not null,
  revision integer not null check (revision>0),
  language_code text not null check(language_code in ('en','fil')),
  confirmed_at timestamptz not null,
  incident_details jsonb not null check (jsonb_typeof(incident_details)='object'),
  incident_summary text not null check (length(btrim(incident_summary)) between 1 and 4000),
  incident_town_id text references public.towns(id),
  reported_exposure_category text check (reported_exposure_category in ('I','II','III')),
  checker_version_id uuid references private.content_versions(id),
  patient_name text not null check (length(btrim(patient_name)) between 1 and 150 and patient_name ~ '[[:alpha:]]'),
  patient_age integer not null check (patient_age between 0 and 120),
  mobile_number text not null check (mobile_number ~ '^09[0-9]{9}$'),
  barangay text not null check (length(btrim(barangay)) between 1 and 100),
  home_town_id text not null references public.towns(id),
  guardian_name text check (length(btrim(guardian_name)) between 1 and 150 and guardian_name ~ '[[:alpha:]]'),
  guardian_relationship text check (length(btrim(guardian_relationship)) between 1 and 100),
  payload_version integer not null check (payload_version=1),
  submission_hash bytea not null check(octet_length(submission_hash)=32),
  notice_version text not null,
  consent_language text not null,
  consent_action text not null check (consent_action='SHARE_WITH_CENTER'),
  performed_by_role text not null check(performed_by_role in ('SELF','GUARDIAN')),
  accepted_at timestamptz not null check(accepted_at>=confirmed_at),
  recorded_at timestamptz not null,
  foreign key (notice_version,consent_language,payload_version)
    references private.consent_notices(notice_version,language_code,payload_version),
  check ((reported_exposure_category is null)=(checker_version_id is null)),
  check ((patient_age<18 and performed_by_role='GUARDIAN' and guardian_name is not null and guardian_relationship is not null)
      or (patient_age>=18 and performed_by_role='SELF' and guardian_name is null and guardian_relationship is null))
);
-- An intake cannot commit without the exact reviewed snapshot.
alter table private.referrals add constraint requires_snapshot foreign key(id)
  references private.referral_details(referral_id) deferrable initially deferred;

create table private.queue_history (
  id uuid primary key default gen_random_uuid(),
  referral_id uuid not null,
  clinic_id uuid not null,
  action_id uuid not null,
  performed_by uuid not null,
  action text not null,
  previous_state text,
  new_state text not null,
  action_time timestamptz not null,
  revision integer not null check (revision>0),
  expected_version integer,
  reason_code text check (reason_code in ('DUPLICATE','IDENTITY_UNVERIFIED','NO_SHOW')),
  identity_checked boolean,
  guardian_checked boolean,
  action_hash bytea not null check(octet_length(action_hash)=32),
  unique(performed_by,action_id),
  unique(referral_id,revision),
  foreign key(referral_id,clinic_id) references private.referrals(id,clinic_id),
  check ((action='DECLINE')=(reason_code is not null)),
  check ((action='ACCEPT' and previous_state is null and new_state='NEW' and expected_version is null and revision=1)
      or (previous_state is not null and expected_version is not null and revision=expected_version+1 and
      (action,previous_state,new_state) in (('RECEIVE','NEW','RECEIVED'),('ARRIVE','RECEIVED','ARRIVED'),
      ('CALL','ARRIVED','CALLED'),('START_SERVICE','CALLED','SERVING'),('CLOSE','SERVING','CLOSED'),
      ('DECLINE','NEW','NOT_CONFIRMED'),('DECLINE','RECEIVED','NOT_CONFIRMED'))))
);
create index clinic_events on private.queue_history(clinic_id,action_time desc);

-- Private storage has no client policies. Only narrowly scoped RPC owners get access later.
do $securing$
declare rel text;
begin
  foreach rel in array array['clinics','staff_accounts','vaccine_reports','activity_logs',
    'health_content','content_versions','consent_notices','referral_limits','daily_queues',
    'referrals','referral_details','queue_history']
  loop
    execute format('alter table private.%I enable row level security', rel);
    execute format('revoke all on private.%I from public, anon, authenticated', rel);
  end loop;
end
$securing$;

-- Row security and API
-- Invoker wrappers in public, checked implementations in internal, no exposed definer.
create role rabi_runtime nologin noinherit;
create role rabi_counts nologin noinherit;
grant rabi_runtime, rabi_counts to postgres;
grant usage on schema private, internal, public to rabi_runtime, rabi_counts;
grant create on schema internal to rabi_runtime, rabi_counts;
grant usage on schema internal to anon, authenticated;
-- Supabase owns auth and does not delegate schema grants to the migration role.
-- Resolve only signed caller claims here. No user or session table lookup.
create function private.subject() returns uuid
language sql stable security definer set search_path='' as $$ select auth.uid() $$;
create function private.anonymous_flag() returns text
language sql stable security definer set search_path='' as $$ select auth.jwt()->>'is_anonymous' $$;
revoke all on function private.subject(), private.anonymous_flag() from public, anon, authenticated;
grant execute on function private.subject(), private.anonymous_flag() to rabi_runtime, rabi_counts;
grant select on public.towns to rabi_runtime;
create policy rabi_read_published_towns on public.towns for select to rabi_runtime
  using (is_published and province='Pangasinan');

grant select on private.clinics, private.staff_accounts, private.vaccine_reports, private.activity_logs,
  private.health_content, private.content_versions, private.consent_notices, private.referral_limits,
  private.daily_queues, private.referrals, private.referral_details, private.queue_history to rabi_runtime;
grant insert on private.clinics, private.staff_accounts, private.vaccine_reports, private.activity_logs,
  private.health_content, private.content_versions, private.daily_queues, private.referrals,
  private.referral_details, private.queue_history to rabi_runtime;
grant update on private.clinics, private.staff_accounts, private.health_content, private.content_versions to rabi_runtime;
grant update(last_ticket_number) on private.daily_queues to rabi_runtime;
grant update(state,version,status_changed_at,updated_at,ended_at) on private.referrals to rabi_runtime;
grant select(clinic_id,queue_id,state) on private.referrals to rabi_counts;
grant select(id,clinic_date) on private.daily_queues to rabi_counts;
grant select(user_id,role,is_active) on private.staff_accounts to rabi_counts;
grant insert on private.activity_logs to rabi_counts;

do $policies$
declare rel text;
begin
  foreach rel in array array['clinics','staff_accounts','vaccine_reports','activity_logs',
    'health_content','content_versions','consent_notices','referral_limits','daily_queues',
    'referrals','referral_details','queue_history']
  loop
    execute format('create policy runtime on private.%I to rabi_runtime using (true) with check (true)', rel);
  end loop;
end
$policies$;
create policy totals on private.referrals for select to rabi_counts using (true);
create policy totals on private.daily_queues for select to rabi_counts using (true);
create policy totals on private.staff_accounts for select to rabi_counts using (user_id=private.subject());
create policy totals on private.activity_logs for insert to rabi_counts with check (performed_by=private.subject());

-- Private helpers receive no direct client grants.
create function private.portal(allowed text[] default array['STAFF','ADMIN','HEALTH_OFFICE'])
returns private.staff_accounts language plpgsql stable set search_path='' as $$
declare a private.staff_accounts;
begin
  select * into a from private.staff_accounts where user_id=private.subject() and is_active and role=any(allowed);
  if not found or (private.anonymous_flag()) is distinct from 'false' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  return a;
end $$;

create function private.patient() returns uuid language plpgsql stable set search_path='' as $$
begin
  if private.subject() is null or (private.anonymous_flag()) is distinct from 'true'
     or exists(select from private.staff_accounts where user_id=private.subject()) then
    raise sqlstate 'PT403' using message='PATIENT_REQUIRED';
  end if;
  return private.subject();
end $$;

create function private.audit(action_code text, clinic uuid default null)
returns void language sql set search_path='' as $$
  insert into private.activity_logs(performed_by,performed_by_role,action,clinic_id,outcome)
  values(private.subject(),(private.portal()).role,action_code,clinic,
         case when action_code='MISMATCH' then 'MISMATCH' else 'OK' end);
$$;

create function private.check_version(actual integer, expected integer)
returns void language plpgsql set search_path='' as $$
begin
  if actual is null or actual is distinct from expected then
    raise sqlstate 'PT412' using message='STALE_VERSION';
  end if;
end $$;

create function private.named_fields(obj jsonb, allowed text[], required text[] default '{}')
returns boolean language sql immutable set search_path='' as $$
  select case when jsonb_typeof(obj)='object' then
    obj-allowed='{}'::jsonb and obj ?& required and not exists(
      select from jsonb_each(obj) x where x.value='null'::jsonb)
    else false end
$$;

create function private.require_text(obj jsonb, keys text[])
returns boolean language sql immutable set search_path='' as $$
  select not exists(select from unnest(keys) k
    where jsonb_typeof(obj->k) is distinct from 'string'
       or obj->>k !~ '[^[:space:]]')
$$;

create function private.validate_hours(hours jsonb)
returns void language plpgsql immutable set search_path='' as $$
declare day jsonb; slot jsonb; prev text;
begin
  if hours is null then return; end if;
  if not private.named_fields(hours,'{mon,tue,wed,thu,fri,sat,sun}','{mon,tue,wed,thu,fri,sat,sun}') then
    raise sqlstate 'PT422' using message='INVALID_HOURS';
  end if;
  for day in select value from jsonb_each(hours) loop
    if day='"UNKNOWN"'::jsonb then continue; end if;
    if jsonb_typeof(day)<>'array' or jsonb_array_length(day)>8 then
      raise sqlstate 'PT422' using message='INVALID_HOURS';
    end if;
    prev:='00:00';
    for slot in select value from jsonb_array_elements(day) loop
      if jsonb_typeof(slot)<>'array' or jsonb_array_length(slot)<>2
        or coalesce(slot->>0,'') !~ '^([01][0-9]|2[0-3]):[0-5][0-9]$'
        or coalesce(slot->>1,'') !~ '^(([01][0-9]|2[0-3]):[0-5][0-9]|24:00)$'
        or slot->>0 < prev or slot->>0 >= slot->>1 then
        raise sqlstate 'PT422' using message='INVALID_HOURS';
      end if;
      prev:=slot->>1;
    end loop;
  end loop;
exception when data_exception then raise sqlstate 'PT422' using message='INVALID_HOURS';
end $$;

create view private.directory with (security_invoker=true) as
select c.id,c.name,c.clinic_type as type,c.address,c.town_id as "townId",t.display_name as town,
  c.phone,c.opening_hours as hours,c.accreditation,c.verified_at as "verifiedAt",
  c.updated_at as "updatedAt",c.version,
  case when c.map_pin_verified_at is not null then c.latitude end as latitude,
  case when c.map_pin_verified_at is not null then c.longitude end as longitude,
  (c.clinic_type='ABTC' and c.is_participating and c.accepting_referrals and c.contact_checked_at is not null
   and exists(select from private.staff_accounts p where p.clinic_id=c.id and p.is_active and p.role='STAFF')) as eligible,
  jsonb_build_object('status',case when v.expires_at>statement_timestamp() then v.status else 'UNKNOWN' end,
    'reportedAt',v.reported_at,'expiresAt',v.expires_at,'isStale',coalesce(v.expires_at<=statement_timestamp(),true),
    'note',case when v.expires_at>statement_timestamp() then v.note end) as vaccine
from private.clinics c join public.towns t on t.id=c.town_id
left join lateral (select * from private.vaccine_reports r where r.clinic_id=c.id order by r.clinic_version desc limit 1) v on true
where c.is_published and c.is_active and c.verified_at is not null and t.is_published and t.province='Pangasinan';

create view private.releases with (security_invoker=true) as
select i.id, i.content_type as kind, i.topic, i.guide_id as "guideId",
  v.id as "versionId",v.revision,v.language_code as locale,v.title,v.body,v.sources,v.review_date as "reviewDate",
  v.valid_through as "validThrough",v.published_at as "publishedAt"
from private.health_content i join private.content_versions v on v.content_id=i.id
where v.state='PUBLISHED' and (v.valid_through is null or v.valid_through>statement_timestamp())
  and (i.content_type<>'POST' or exists (
    select from private.content_versions g where g.content_id=i.guide_id and g.language_code=v.language_code
      and g.state='PUBLISHED' and (g.valid_through is null or g.valid_through>statement_timestamp())
  ));

create view private.ranked with (security_invoker=true) as
select r.id, row_number() over(partition by r.clinic_id order by q.clinic_date,r.ticket_number) as position
from private.referrals r join private.daily_queues q on q.id=r.queue_id where r.ended_at is null;
grant select on private.ranked, private.directory, private.releases to rabi_runtime;

create function private.mobile_status(s text) returns text language sql immutable set search_path='' as $$
  select case s when 'NEW' then 'SENT' when 'CALLED' then 'ARRIVED' when 'SERVING' then 'ARRIVED' else s end
$$;

create function private.receipt(target uuid) returns jsonb language sql stable set search_path='' as $$
  select jsonb_build_object('referralId',r.id,'centerId',r.clinic_id,'centerNameAtSend',r.clinic_name_at_submission,
    'reference',r.reference,'ticket',r.ticket,'clinicDate',q.clinic_date,'position',p.position,
    'status',private.mobile_status(r.state),'version',r.version,'updatedAt',r.updated_at,'statusAt',r.status_changed_at,
    'milestones',(select jsonb_agg(jsonb_build_object('status',private.mobile_status(e.new_state),
     'at',e.action_time) order by e.revision) from private.queue_history e
     where e.referral_id=r.id and e.new_state not in ('CALLED','SERVING')))
  from private.referrals r join private.daily_queues q on q.id=r.queue_id
  left join private.ranked p on p.id=r.id where r.id=target and r.submitted_by=private.patient()
$$;

create function private.referral_guard() returns trigger language plpgsql set search_path='' as $$
begin
  if old.ended_at is not null or new.version<>old.version+1 or
    (to_jsonb(new)-'{state,status_changed_at,updated_at,ended_at,version,ticket}'::text[])
      is distinct from (to_jsonb(old)-'{state,status_changed_at,updated_at,ended_at,version,ticket}'::text[])
    or (new.state<>old.state and (old.state,new.state) not in (
      ('NEW','RECEIVED'),('NEW','NOT_CONFIRMED'),('RECEIVED','NOT_CONFIRMED'),('RECEIVED','ARRIVED'),
      ('ARRIVED','CALLED'),('CALLED','SERVING'),('SERVING','CLOSED'))) then
    raise sqlstate 'PT409' using message='INVALID_TRANSITION';
  end if;
  return new;
end $$;
create trigger guard_referral before update on private.referrals for each row execute function private.referral_guard();

create function private.immutable_row() returns trigger language plpgsql set search_path='' as $$
begin
  raise sqlstate 'PT409' using message='IMMUTABLE_RECORD';
end $$;
create trigger immutable_snapshot before update on private.referral_details for each row execute function private.immutable_row();
create trigger immutable_event before update on private.queue_history for each row execute function private.immutable_row();

-- Submitted facts use stable input codes. Clinical decisions live in sourced revisions only.
create function private.check_facts(f jsonb) returns void language plpgsql set search_path='' as $$
declare t text; k text;
begin
  if not private.named_fields(f,
      '{animal,contact,affectedAreas,skin,animalContext,reporterRelationship,timePrecision,incidentAt,incidentDate,incidentTownId,washing}',
      '{animal,contact,affectedAreas,timePrecision,washing}')
    or not private.require_text(f,'{animal,contact,timePrecision,washing}')
    or f->>'animal' not in ('DOG','CAT','OTHER','UNKNOWN')
    or f->>'contact' not in ('BITE','DEEP_SCRATCH','SCRATCH','MINOR_SCRATCH','NIBBLE','LICK','SALIVA','UNKNOWN')
    or f->>'skin' not in ('INTACT','BROKEN','MUCOSAL','UNKNOWN')
    or f->>'animalContext' not in ('OWN_PET','OTHER_PET','STRAY','UNKNOWN')
    or f->>'reporterRelationship' not in ('SELF','GUARDIAN','UNKNOWN')
    or f->>'washing' not in ('UNKNOWN','NOT_YET','IN_PROGRESS','UNDER_15','AT_LEAST_15')
    or jsonb_typeof(f->'affectedAreas')<>'array'
    or jsonb_array_length(f->'affectedAreas') not between 1 and 20
    or exists(select from jsonb_array_elements(f->'affectedAreas') e
       where jsonb_typeof(e)<>'string' or (e#>>'{}') !~ '^[A-Z][A-Z_]{1,39}$')
    or (f ? 'incidentTownId' and not exists(select from public.towns where id=f->>'incidentTownId')) then
    raise sqlstate 'PT422' using message='INVALID_FACTS';
  end if;
  t:=f->>'timePrecision';
  if t not in ('UNKNOWN','DATE','APPROXIMATE','EXACT')
    or (f ? 'incidentAt')<>(t in ('APPROXIMATE','EXACT'))
    or (f ? 'incidentDate')<>(t='DATE')
    or (f ? 'incidentAt' and (f->>'incidentAt' !~ '(Z|[+-][0-9]{2}:[0-9]{2})$'
      or (f->>'incidentAt')::timestamptz>clock_timestamp()+interval '2 minutes'))
    or (f ? 'incidentDate' and (f->>'incidentDate' !~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
      or (f->>'incidentDate')::date>(now() at time zone 'Asia/Manila')::date)) then
    raise sqlstate 'PT422' using message='INVALID_INCIDENT_TIME';
  end if;
end $$;

create function private.check_education(f jsonb, result jsonb, lang text)
returns void language plpgsql set search_path='' as $$
declare matched integer; category text;
begin
  if result is null then return; end if;
  if not private.named_fields(result,'{category,ruleVersionId}','{category,ruleVersionId}')
     or result->>'category' not in ('I','II','III') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  select count(*), min(rule->>'category') into matched,category
  from private.releases v cross join lateral jsonb_array_elements(v.body->'rules') rule
  where v.kind='RULE_SET' and v."versionId"=(result->>'ruleVersionId')::uuid and v.locale=lang
    and jsonb_typeof(rule->'match')='object' and rule->'match'<>'{}'::jsonb and f @> (rule->'match');
  if matched<>1 or category is distinct from (result->>'category') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
end $$;

create function private.lock_staff_center(target uuid)
returns private.clinics language plpgsql set search_path='' as $$
declare a private.staff_accounts; c private.clinics;
begin
  a:=private.portal('{STAFF}');
  if a.clinic_id is distinct from target then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  select * into strict c from private.clinics where id=target for update;
  perform from private.staff_accounts where user_id=private.subject() and is_active and role='STAFF' and clinic_id=target for share;
  if not found then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  return c;
end $$;

create view private.staff_rows with (security_invoker=true) as
select r.clinic_id as center_id, r.id as "referralId", r.reference,r.ticket,q.clinic_date as "clinicDate",
  r.ticket_number, p.position,r.state,r.version,r.updated_at as "updatedAt",r.submitted_at as "submittedAt",
  s.patient_name as "fullName",s.patient_age as "ageYears",s.reported_exposure_category as "reportedCategory",
  s.incident_details->>'animal' as animal,s.incident_details->>'contact' as contact
from private.referrals r join private.daily_queues q on r.queue_id=q.id
join private.referral_details s on s.referral_id=r.id left join private.ranked p on p.id=r.id;
grant select on private.staff_rows to rabi_runtime;

create function private.case_projection(target uuid, clinic uuid) returns jsonb
language sql stable set search_path='' as $$
  select (to_jsonb(v)-'ticket_number') || jsonb_build_object(
    'mobile','09•••••'||right(b.mobile_number,4),'barangay',b.barangay,'townId',b.home_town_id,
    'guardianName',b.guardian_name,'guardianRelationship',b.guardian_relationship,
    'reviewedText',b.incident_summary,'confirmedFacts',b.incident_details,'confirmedAt',b.confirmed_at,
    'locale',b.language_code,'acceptedAt',b.accepted_at,'noticeVersion',b.notice_version,'actorRole',b.performed_by_role,
    'ruleVersionId',b.checker_version_id,'revision',b.revision,
    'events',(select jsonb_agg(jsonb_build_object('action',action,'at',action_time,
      'reason',reason_code,'state',new_state,'version',revision) order by revision)
      from private.queue_history e where e.referral_id=target))
  from private.staff_rows v join private.referral_details b on b.referral_id=v."referralId"
  where v."referralId"=target and v.center_id=clinic
$$;

-- Auth owns user records. This private lookup exposes no account listing and requires Admin.
create function private.verified_account(work_email text) returns uuid
language plpgsql security definer set search_path='' as $$
declare target uuid;
begin
  perform private.portal('{ADMIN}');
  select id into target from auth.users
    where (lower(email)=lower(btrim(work_email)) or
      (id::text=work_email and exists(select from private.staff_accounts p where p.user_id=auth.users.id and p.role='STAFF')))
      and not is_anonymous
      and deleted_at is null and email_confirmed_at is not null
      and (banned_until is null or banned_until<=now());
  if target is null or target=private.subject() then
    raise sqlstate 'PT422' using message='INVALID_ACCOUNT';
  end if;
  return target;
end $$;

revoke all on function private.subject,
  private.anonymous_flag,
  private.portal,
  private.patient,
  private.audit,
  private.check_version,
  private.named_fields,
  private.require_text,
  private.validate_hours,
  private.mobile_status,
  private.receipt,
  private.referral_guard,
  private.immutable_row,
  private.check_facts,
  private.check_education,
  private.lock_staff_center,
  private.case_projection,
  private.verified_account from public, anon, authenticated;
grant execute on function private.subject,
  private.anonymous_flag,
  private.portal,
  private.patient,
  private.audit,
  private.check_version,
  private.named_fields,
  private.require_text,
  private.validate_hours,
  private.mobile_status,
  private.receipt,
  private.referral_guard,
  private.immutable_row,
  private.check_facts,
  private.check_education,
  private.lock_staff_center,
  private.case_projection,
  private.verified_account to rabi_runtime;

create function internal.list_centers(p_town_id text default null, p_type text default null, p_search text default null, p_eligible_only boolean default false, p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select jsonb_build_object('items',coalesce(jsonb_agg(to_jsonb(x) order by x.name,x.id),'[]'),
    'nextCursor',case when count(*)=50 then p_cursor+50 end)
    from (select * from private.directory d where (p_town_id is null or d."townId"=p_town_id)
      and (p_type is null or d.type=p_type) and (not p_eligible_only or d.eligible)
      and (p_search is null or strpos(lower(d.name||' '||d.town),lower(left(p_search,100)))>0)
      order by d.name,d.id limit 50 offset greatest(p_cursor,0)) x);
end;
$$;
revoke all on function internal.list_centers(text, text, text, boolean, integer) from public, anon, authenticated;
grant execute on function internal.list_centers(text, text, text, boolean, integer) to anon, authenticated;
alter function internal.list_centers(text, text, text, boolean, integer) owner to rabi_runtime;

create function public.list_centers(p_town_id text default null, p_type text default null, p_search text default null, p_eligible_only boolean default false, p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.list_centers(p_town_id, p_type, p_search, p_eligible_only, p_cursor)
$$;
revoke all on function public.list_centers(text, text, text, boolean, integer) from public, anon, authenticated;
grant execute on function public.list_centers(text, text, text, boolean, integer) to anon, authenticated;

create function internal.get_center(p_center_id uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select to_jsonb(d) from private.directory d where id=p_center_id);
end;
$$;
revoke all on function internal.get_center(uuid) from public, anon, authenticated;
grant execute on function internal.get_center(uuid) to anon, authenticated;
alter function internal.get_center(uuid) owner to rabi_runtime;

create function public.get_center(p_center_id uuid)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.get_center(p_center_id)
$$;
revoke all on function public.get_center(uuid) from public, anon, authenticated;
grant execute on function public.get_center(uuid) to anon, authenticated;

create function internal.list_guides(p_locale text, p_topic text default null, p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select coalesce(jsonb_agg(to_jsonb(d) order by d."publishedAt" desc,d.id),'[]')
    from (select * from private.releases where kind='GUIDE' and locale=p_locale
      and (p_topic is null or topic=p_topic)
      order by "publishedAt" desc,id limit 50 offset greatest(p_cursor,0)) d);
end;
$$;
revoke all on function internal.list_guides(text, text, integer) from public, anon, authenticated;
grant execute on function internal.list_guides(text, text, integer) to anon, authenticated;
alter function internal.list_guides(text, text, integer) owner to rabi_runtime;

create function public.list_guides(p_locale text, p_topic text default null, p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.list_guides(p_locale, p_topic, p_cursor)
$$;
revoke all on function public.list_guides(text, text, integer) from public, anon, authenticated;
grant execute on function public.list_guides(text, text, integer) to anon, authenticated;

create function internal.list_posts(p_locale text, p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select coalesce(jsonb_agg(to_jsonb(d) order by d."publishedAt" desc,d.id),'[]')
    from (select * from private.releases where kind='POST' and locale=p_locale

      order by "publishedAt" desc,id limit 50 offset greatest(p_cursor,0)) d);
end;
$$;
revoke all on function internal.list_posts(text, integer) from public, anon, authenticated;
grant execute on function internal.list_posts(text, integer) to anon, authenticated;
alter function internal.list_posts(text, integer) owner to rabi_runtime;

create function public.list_posts(p_locale text, p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.list_posts(p_locale, p_cursor)
$$;
revoke all on function public.list_posts(text, integer) from public, anon, authenticated;
grant execute on function public.list_posts(text, integer) to anon, authenticated;

create function internal.get_checker(p_locale text)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select coalesce(jsonb_agg(to_jsonb(d) order by d."publishedAt" desc,d.id),'[]')
    from (select * from private.releases where kind='RULE_SET' and locale=p_locale

      order by "publishedAt" desc,id ) d);
end;
$$;
revoke all on function internal.get_checker(text) from public, anon, authenticated;
grant execute on function internal.get_checker(text) to anon, authenticated;
alter function internal.get_checker(text) owner to rabi_runtime;

create function public.get_checker(p_locale text)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.get_checker(p_locale)
$$;
revoke all on function public.get_checker(text) from public, anon, authenticated;
grant execute on function public.get_checker(text) to anon, authenticated;

create function internal.get_notice(p_locale text, p_payload_version integer default 1)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (select jsonb_build_object('noticeVersion',notice_version,'body',body,'language',language_code,
     'purpose',purpose,'payloadVersion',payload_version,'validThrough',valid_through)
     from private.consent_notices where language_code=p_locale and payload_version=p_payload_version
       and retired_at is null and effective_at<=now() and valid_through>now());
end;
$$;
revoke all on function internal.get_notice(text, integer) from public, anon, authenticated;
grant execute on function internal.get_notice(text, integer) to anon, authenticated;
alter function internal.get_notice(text, integer) owner to rabi_runtime;

create function public.get_notice(p_locale text, p_payload_version integer default 1)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.get_notice(p_locale, p_payload_version)
$$;
revoke all on function public.get_notice(text, integer) from public, anon, authenticated;
grant execute on function public.get_notice(text, integer) to anon, authenticated;

create function internal.get_receipt(p_referral_id uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare v jsonb;
begin
  perform private.patient();
  v:=private.receipt(p_referral_id);
  if v is null then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  return v;
end;
$$;
revoke all on function internal.get_receipt(uuid) from public, anon, authenticated;
grant execute on function internal.get_receipt(uuid) to authenticated;
alter function internal.get_receipt(uuid) owner to rabi_runtime;

create function public.get_receipt(p_referral_id uuid)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.get_receipt(p_referral_id)
$$;
revoke all on function public.get_receipt(uuid) from public, anon, authenticated;
grant execute on function public.get_receipt(uuid) to authenticated;

create function internal.lookup_referral(p_request_id uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare owner_uid uuid:=private.patient(); v jsonb;
begin
  select private.receipt(id) into v from private.referrals where submitted_by=owner_uid and request_id=p_request_id;
  if v is null then return jsonb_build_object('result','NOT_FOUND'); end if;
  return jsonb_build_object('result','FOUND','receipt',v);
end;
$$;
revoke all on function internal.lookup_referral(uuid) from public, anon, authenticated;
grant execute on function internal.lookup_referral(uuid) to authenticated;
alter function internal.lookup_referral(uuid) owner to rabi_runtime;

create function public.lookup_referral(p_request_id uuid)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.lookup_referral(p_request_id)
$$;
revoke all on function public.lookup_referral(uuid) from public, anon, authenticated;
grant execute on function public.lookup_referral(uuid) to authenticated;

create function internal.my_portal()
returns jsonb language plpgsql security definer set search_path='' as $$
declare a private.staff_accounts:=private.portal();
begin
  return (select to_jsonb(x) from (select a.user_id,a.display_name,a.role,a.clinic_id as center_id,a.office,a.is_active as active,a.updated_at,a.version) x) ||
    jsonb_build_object('clinic',(select (select to_jsonb(x) from (select c.id,c.name,c.clinic_type as type,c.town_id,c.address,c.latitude,c.longitude,c.map_pin_verified_at as point_verified_at,c.phone,c.opening_hours as hours,c.accreditation,c.verified_at,c.contact_checked_at,c.is_active as active,c.is_published as published,c.is_participating as participating,c.accepting_referrals,c.updated_at,c.version) x)
       from private.clinics c where c.id=a.clinic_id));
end;
$$;
revoke all on function internal.my_portal() from public, anon, authenticated;
grant execute on function internal.my_portal() to authenticated;
alter function internal.my_portal() owner to rabi_runtime;

create function public.my_portal()
returns jsonb language sql security invoker set search_path='' as $$
  select internal.my_portal()
$$;
revoke all on function public.my_portal() from public, anon, authenticated;
grant execute on function public.my_portal() to authenticated;

create function internal.submit_referral(p_payload jsonb)
returns jsonb language plpgsql security definer set search_path='' as $$
declare
  owner_uid uuid:=private.patient();
  req uuid; inc uuid; dest uuid; ref_id uuid:=gen_random_uuid(); fingerprint bytea;
  pat jsonb:=p_payload->'patient'; g jsonb:=p_payload->'guardian';
  s jsonb:=p_payload->'summary'; f jsonb:=s->'confirmedFacts'; consent jsonb:=p_payload->'consent';
  edu jsonb:=s->'educationalResult'; ages integer; phone_value text;
  confirmed timestamptz; agreed timestamptz; ts timestamptz; day_key date;
  clinic private.clinics; q private.daily_queues; caps private.referral_limits;
  prior record; code text; n int:=0;
begin
  if p_payload is null or octet_length(p_payload::text)>32768 then
    raise sqlstate 'PT422' using message='INVALID_PAYLOAD';
  end if;
  req:=(p_payload->>'requestId')::uuid;
  if req is null or (nullif(current_setting('request.headers',true),'')::jsonb->>'idempotency-key')
       is distinct from req::text then
    raise sqlstate 'PT422' using message='INVALID_REQUEST_ID';
  end if;
  fingerprint:=sha256(convert_to(p_payload::text,'UTF8'));
  perform pg_advisory_xact_lock(hashtextextended(owner_uid::text,0));
  select r.id,b.submission_hash into prior from private.referrals r
    join private.referral_details b on b.referral_id=r.id
    where r.submitted_by=owner_uid and r.request_id=req;
  if found then
    if prior.submission_hash<>fingerprint then raise sqlstate 'PT409' using message='REQUEST_CONFLICT'; end if;
    return jsonb_build_object('created',false,'receipt',private.receipt(prior.id));
  end if;
  select * into strict caps from private.referral_limits;
  if (select count(*) from private.referrals where submitted_by=owner_uid and ended_at is null)>=caps.max_active_referrals
    or (select count(*) from private.referrals where submitted_by=owner_uid and submitted_at>clock_timestamp()-interval '1 hour')>=caps.max_per_hour then
    raise sqlstate 'PT429' using message='SUBMISSION_LIMIT';
  end if;
  if not private.named_fields(p_payload,'{payloadVersion,requestId,incidentId,centerId,centerNameAtSend,summary,patient,guardian,consent}',
    '{payloadVersion,requestId,incidentId,centerId,centerNameAtSend,summary,patient,consent}')
    or p_payload->'payloadVersion'<>'1'::jsonb
    or not private.require_text(p_payload,'{requestId,incidentId,centerId,centerNameAtSend}') then
    raise sqlstate 'PT422' using message='INVALID_PAYLOAD';
  end if;
  inc:=(p_payload->>'incidentId')::uuid;
  dest:=(p_payload->>'centerId')::uuid;
  if not private.named_fields(pat,'{fullName,ageYears,mobile,barangay,townId}','{fullName,ageYears,mobile,barangay,townId}')
    or not private.require_text(pat,'{fullName,mobile,barangay,townId}')
    or jsonb_typeof(pat->'ageYears')<>'number' or pat->>'ageYears' !~ '^[0-9]{1,3}$'
    or (pat->>'ageYears')::int>120 or pat->>'fullName' !~ '[[:alpha:]]'
    or not exists(select from public.towns where id=pat->>'townId') then
    raise sqlstate 'PT422' using message='INVALID_PATIENT';
  end if;
  ages:=(pat->>'ageYears')::integer;
  phone_value:=regexp_replace(pat->>'mobile','[ ()-]','','g');
  if phone_value !~ '^09[0-9]{9}$' then raise sqlstate 'PT422' using message='INVALID_MOBILE'; end if;
  if (ages<18 and (not private.named_fields(g,'{fullName,relationship}','{fullName,relationship}')
      or not private.require_text(g,'{fullName,relationship}') or g->>'fullName' !~ '[[:alpha:]]'
      or consent->>'actorRole' is distinct from 'GUARDIAN'))
    or (ages>=18 and (g is not null or consent->>'actorRole' is distinct from 'SELF')) then
    raise sqlstate 'PT422' using message='INVALID_GUARDIAN';
  end if;
  if not private.named_fields(s,'{summaryId,revision,locale,confirmedAt,confirmedFacts,reviewedText,educationalResult}',
      '{summaryId,revision,locale,confirmedAt,confirmedFacts,reviewedText}')
    or not private.require_text(s,'{summaryId,locale,confirmedAt,reviewedText}')
    or s->>'locale' not in ('en','fil') or jsonb_typeof(s->'revision')<>'number'
    or s->>'revision' !~ '^[1-9][0-9]*$' or s->>'confirmedAt' !~ '(Z|[+-][0-9]{2}:[0-9]{2})$' then
    raise sqlstate 'PT422' using message='INVALID_SUMMARY';
  end if;
  perform private.check_facts(f);
  confirmed:=(s->>'confirmedAt')::timestamptz;
  if not private.named_fields(consent,'{noticeVersion,language,action,actorRole,acceptedAt}',
    '{noticeVersion,language,action,actorRole,acceptedAt}')
    or not private.require_text(consent,'{noticeVersion,language,action,actorRole,acceptedAt}')
    or consent->>'action'<>'SHARE_WITH_CENTER' or consent->>'acceptedAt' !~ '(Z|[+-][0-9]{2}:[0-9]{2})$' then
    raise sqlstate 'PT422' using message='CONSENT_REQUIRED';
  end if;
  agreed:=(consent->>'acceptedAt')::timestamptz;
  if agreed<confirmed or agreed>clock_timestamp()+interval '2 minutes' then
    raise sqlstate 'PT422' using message='INVALID_CONSENT_TIME';
  end if;
  if exists(select from private.referrals where submitted_by=owner_uid and incident_id=inc and ended_at is null) then
    raise sqlstate 'PT409' using message='ACTIVE_INCIDENT';
  end if;
  if exists(select from private.referral_details b join private.referrals r on b.referral_id=r.id
    where r.submitted_by=owner_uid and b.summary_id=(s->>'summaryId')::uuid and
      (r.incident_id<>inc or b.revision>(s->>'revision')::integer or (b.revision=(s->>'revision')::integer
      and (b.confirmed_at<>confirmed or b.incident_details<>f or b.incident_summary<>btrim(s->>'reviewedText')
       or b.language_code<>s->>'locale' or b.reported_exposure_category is distinct from (edu->>'category')
       or b.checker_version_id is distinct from (edu->>'ruleVersionId')::uuid)))) then
    raise sqlstate 'PT409' using message='SUMMARY_CONFLICT';
  end if;
  -- Serialize the counter, intake checks and queue changes on the same clinic.
  select * into clinic from private.clinics where id=dest for update;
  if not found or clinic.name<>p_payload->>'centerNameAtSend'
      or not exists(select from private.directory where id=dest and eligible) then
    raise sqlstate 'PT409' using message='CENTER_UNAVAILABLE';
  end if;
  -- Publishers take the exclusive side of this transaction lock.
  if edu is not null then perform pg_advisory_xact_lock_shared(305,1); end if;
  perform private.check_education(f,edu,s->>'locale');
  ts:=clock_timestamp();
  if not exists(select from private.consent_notices where notice_version=consent->>'noticeVersion'
    and language_code=consent->>'language' and payload_version=1 and retired_at is null
    and effective_at<=least(ts,agreed) and valid_through>greatest(ts,agreed)) then
    raise sqlstate 'PT409' using message='NOTICE_CHANGED';
  end if;
  day_key:=(ts at time zone 'Asia/Manila')::date;
  if exists(select from private.daily_queues where clinic_id=dest and clinic_date>day_key) then
    raise sqlstate 'PT409' using message='CLOCK_CONFLICT';
  end if;
  insert into private.daily_queues as counter(clinic_id,clinic_date,last_ticket_number)
    values(dest,day_key,1) on conflict(clinic_id,clinic_date)
    do update set last_ticket_number=counter.last_ticket_number+1 returning * into q;
  loop
    n:=n+1;
    code:='RB-'||to_char(day_key,'YYYY')||'-'||upper(left(replace(gen_random_uuid()::text,'-',''),8));
    insert into private.referrals(id,submitted_by,request_id,incident_id,clinic_id,clinic_name_at_submission,queue_id,
      ticket_number,reference,submitted_at,status_changed_at,updated_at)
    values(ref_id,owner_uid,req,inc,dest,clinic.name,q.id,q.last_ticket_number,code,ts,ts,ts)
      on conflict(reference) do nothing;
    exit when found;
    if n>=5 then raise sqlstate 'PT409' using message='REFERENCE_CONFLICT'; end if;
  end loop;
  insert into private.referral_details(referral_id,summary_id,revision,language_code,confirmed_at,incident_details,
    incident_summary,incident_town_id,reported_exposure_category,checker_version_id,patient_name,patient_age,mobile_number,barangay,
    home_town_id,guardian_name,guardian_relationship,payload_version,submission_hash,notice_version,
    consent_language,consent_action,performed_by_role,accepted_at,recorded_at)
  values(ref_id,(s->>'summaryId')::uuid,(s->>'revision')::integer,s->>'locale',confirmed,f,
    btrim(s->>'reviewedText'),f->>'incidentTownId',edu->>'category',(edu->>'ruleVersionId')::uuid,
    btrim(pat->>'fullName'),ages,phone_value,btrim(pat->>'barangay'),pat->>'townId',
    btrim(g->>'fullName'),btrim(g->>'relationship'),1,fingerprint,consent->>'noticeVersion',
    consent->>'language',consent->>'action',consent->>'actorRole',agreed,ts);
  insert into private.queue_history(referral_id,clinic_id,action_id,performed_by,action,new_state,action_time,revision,action_hash)
    values(ref_id,dest,req,owner_uid,'ACCEPT','NEW',ts,1,fingerprint);
  return jsonb_build_object('created',true,'receipt',private.receipt(ref_id));
exception
  when data_exception or check_violation or not_null_violation or foreign_key_violation then
    raise sqlstate 'PT422' using message='INVALID_PAYLOAD';
  when unique_violation then raise sqlstate 'PT409' using message='REQUEST_CONFLICT';
end;
$$;
revoke all on function internal.submit_referral(jsonb) from public, anon, authenticated;
grant execute on function internal.submit_referral(jsonb) to authenticated;
alter function internal.submit_referral(jsonb) owner to rabi_runtime;

create function public.submit_referral(p_payload jsonb)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.submit_referral(p_payload)
$$;
revoke all on function public.submit_referral(jsonb) from public, anon, authenticated;
grant execute on function public.submit_referral(jsonb) to authenticated;

create function internal.staff_event(p_referral_id uuid, p_action_id uuid, p_expected_version integer, p_action text, p_evidence jsonb default '{}')
returns jsonb language plpgsql security definer set search_path='' as $$
declare
  a private.staff_accounts:=private.portal('{STAFF}'); r private.referrals; e private.queue_history;
  ts timestamptz; next_state text; issue_date date; fingerprint bytea; reason text;
begin
  perform private.lock_staff_center(a.clinic_id);
  select * into r from private.referrals where id=p_referral_id and clinic_id=a.clinic_id for update;
  if not found then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  if p_action_id is null or p_action is null or p_evidence is null then
    raise sqlstate 'PT422' using message='INVALID_ACTION';
  end if;
  fingerprint:=sha256(convert_to(jsonb_build_array(p_referral_id,p_expected_version,p_action,p_evidence)::text,'UTF8'));
  select * into e from private.queue_history where action_id=p_action_id and performed_by=a.user_id;
  if found then
    if e.action_hash<>fingerprint then raise sqlstate 'PT409' using message='ACTION_CONFLICT'; end if;
    return jsonb_build_object('state',e.new_state,'version',e.revision,'replayed',true);
  end if;
  perform private.check_version(r.version,p_expected_version);
  next_state:=case
    when r.state='NEW' and p_action='RECEIVE' then 'RECEIVED'
    when r.state='RECEIVED' and p_action='ARRIVE' then 'ARRIVED'
    when r.state='ARRIVED' and p_action='CALL' then 'CALLED'
    when r.state='CALLED' and p_action='START_SERVICE' then 'SERVING'
    when r.state='SERVING' and p_action='CLOSE' then 'CLOSED'
    when r.state in ('NEW','RECEIVED') and p_action='DECLINE' then 'NOT_CONFIRMED' end;
  if next_state is null then raise sqlstate 'PT409' using message='INVALID_TRANSITION'; end if;
  select clinic_date into issue_date from private.daily_queues where id=r.queue_id;
  ts:=clock_timestamp();
  if p_action='ARRIVE' then
    if not private.named_fields(p_evidence,'{identityChecked,guardianChecked}','{identityChecked}')
      or p_evidence->'identityChecked' is distinct from 'true'::jsonb
      or (p_evidence ? 'guardianChecked' and jsonb_typeof(p_evidence->'guardianChecked')<>'boolean')
      or (exists(select from private.referral_details where referral_id=r.id and patient_age<18)
          and p_evidence->'guardianChecked' is distinct from 'true'::jsonb) then
      raise sqlstate 'PT422' using message='VERIFY_IDENTITY';
    end if;
  elsif p_action='DECLINE' then
    reason:=p_evidence->>'reason';
    if not private.named_fields(p_evidence,'{reason}','{reason}')
      or reason not in ('DUPLICATE','IDENTITY_UNVERIFIED','NO_SHOW') then
      raise sqlstate 'PT422' using message='INVALID_REASON';
    end if;
    if reason='NO_SHOW' and issue_date>=(ts at time zone 'Asia/Manila')::date then
      raise sqlstate 'PT409' using message='NO_SHOW_TOO_EARLY';
    end if;
  elsif p_evidence<>'{}'::jsonb then
    raise sqlstate 'PT422' using message='INVALID_EVIDENCE';
  end if;
  update private.referrals set state=next_state,version=version+1,updated_at=ts,
    status_changed_at=case when private.mobile_status(next_state)=private.mobile_status(state) then status_changed_at else ts end,
    ended_at=case when next_state in ('CLOSED','NOT_CONFIRMED') then ts end
    where id=r.id;
  insert into private.queue_history(referral_id,clinic_id,action_id,performed_by,action,previous_state,new_state,
    action_time,revision,expected_version,reason_code,identity_checked,guardian_checked,action_hash)
    values(r.id,r.clinic_id,p_action_id,a.user_id,p_action,r.state,next_state,ts,r.version+1,r.version,
      reason,(p_evidence->>'identityChecked')::boolean,(p_evidence->>'guardianChecked')::boolean,fingerprint);
  if next_state in ('CLOSED','NOT_CONFIRMED') then
    update private.referrals later set version=later.version+1, updated_at=ts
    from private.daily_queues q where later.queue_id=q.id and later.clinic_id=r.clinic_id
      and later.ended_at is null and (q.clinic_date,later.ticket_number)>(issue_date,r.ticket_number);
  end if;
  return jsonb_build_object('state',next_state,'version',r.version+1,'replayed',false);
end;
$$;
revoke all on function internal.staff_event(uuid, uuid, integer, text, jsonb) from public, anon, authenticated;
grant execute on function internal.staff_event(uuid, uuid, integer, text, jsonb) to authenticated;
alter function internal.staff_event(uuid, uuid, integer, text, jsonb) owner to rabi_runtime;

create function public.staff_event(p_referral_id uuid, p_action_id uuid, p_expected_version integer, p_action text, p_evidence jsonb default '{}')
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_event(p_referral_id, p_action_id, p_expected_version, p_action, p_evidence)
$$;
revoke all on function public.staff_event(uuid, uuid, integer, text, jsonb) from public, anon, authenticated;
grant execute on function public.staff_event(uuid, uuid, integer, text, jsonb) to authenticated;

create function internal.staff_queue(p_active_only boolean default true, p_date date default null, p_state text default null, p_search text default null, p_category text default null, p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
declare a private.staff_accounts:=private.portal('{STAFF}');
begin
  perform private.audit('QUEUE_READ',a.clinic_id);
  return (with filtered as (
    select * from private.staff_rows where center_id=a.clinic_id
      and (not p_active_only or position is not null)
      and (p_date is null or "clinicDate"=p_date) and (p_state is null or state=p_state)
      and (p_category is null or "reportedCategory"=p_category)
      and (p_search is null or reference=upper(p_search) or strpos(lower("fullName"),lower(left(p_search,150)))>0)
  ), page as (select * from filtered order by "clinicDate",ticket_number limit 50 offset greatest(0,p_cursor))
  select jsonb_build_object('items',coalesce((select jsonb_agg(to_jsonb(x)-'ticket_number' order by "clinicDate",ticket_number) from page x),'[]'),
    'total',count(*),'new',count(*) filter(where state='NEW'),
    'onSite',count(*) filter(where state in ('ARRIVED','CALLED','SERVING')),
    'awaiting',count(*) filter(where state='RECEIVED'),'closed',count(*) filter(where state='CLOSED'),
    'categoryIII',count(*) filter(where "reportedCategory"='III')) from filtered);
end;
$$;
revoke all on function internal.staff_queue(boolean, date, text, text, text, integer) from public, anon, authenticated;
grant execute on function internal.staff_queue(boolean, date, text, text, text, integer) to authenticated;
alter function internal.staff_queue(boolean, date, text, text, text, integer) owner to rabi_runtime;

create function public.staff_queue(p_active_only boolean default true, p_date date default null, p_state text default null, p_search text default null, p_category text default null, p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_queue(p_active_only, p_date, p_state, p_search, p_category, p_cursor)
$$;
revoke all on function public.staff_queue(boolean, date, text, text, text, integer) from public, anon, authenticated;
grant execute on function public.staff_queue(boolean, date, text, text, text, integer) to authenticated;

create function internal.staff_activity(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
declare a private.staff_accounts:=private.portal('{STAFF}');
begin
  perform private.audit('ACTIVITY_READ',a.clinic_id);
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.server_time desc),'[]')
    from (select e.referral_id,e.action,e.action_time as server_time,r.ticket,r.reference,r.version
       from private.queue_history e join private.referrals r on r.id=e.referral_id
       where e.clinic_id=a.clinic_id and not exists(select from private.queue_history z
         where z.referral_id=e.referral_id and z.revision>e.revision)
       order by e.action_time desc,e.id limit 50 offset greatest(0,p_cursor)) x);
end;
$$;
revoke all on function internal.staff_activity(integer) from public, anon, authenticated;
grant execute on function internal.staff_activity(integer) to authenticated;
alter function internal.staff_activity(integer) owner to rabi_runtime;

create function public.staff_activity(p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_activity(p_cursor)
$$;
revoke all on function public.staff_activity(integer) from public, anon, authenticated;
grant execute on function public.staff_activity(integer) to authenticated;

create function internal.staff_case(p_referral_id uuid)
returns jsonb language plpgsql security definer set search_path='' as $$
declare a private.staff_accounts:=private.portal('{STAFF}'); result jsonb;
begin
  result:=private.case_projection(p_referral_id,a.clinic_id);
  if result is null then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  perform private.audit('CASE_READ',a.clinic_id);
  return result;
end;
$$;
revoke all on function internal.staff_case(uuid) from public, anon, authenticated;
grant execute on function internal.staff_case(uuid) to authenticated;
alter function internal.staff_case(uuid) owner to rabi_runtime;

create function public.staff_case(p_referral_id uuid)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_case(p_referral_id)
$$;
revoke all on function public.staff_case(uuid) from public, anon, authenticated;
grant execute on function public.staff_case(uuid) to authenticated;

create function internal.staff_handoff(p_referral_id uuid, p_expected_version integer, p_purpose text)
returns jsonb language plpgsql security definer set search_path='' as $$
declare a private.staff_accounts:=private.portal('{STAFF}'); r private.referrals;
begin
  perform private.lock_staff_center(a.clinic_id);
  select * into r from private.referrals where id=p_referral_id and clinic_id=a.clinic_id;
  if not found then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  perform private.check_version(r.version,p_expected_version);
  if p_purpose is null or p_purpose not in ('CONTACT','PRINT','MISMATCH')
    or (p_purpose='MISMATCH' and r.state<>'RECEIVED') then
    raise sqlstate 'PT422' using message='INVALID_PURPOSE';
  end if;
  perform private.audit(p_purpose,a.clinic_id);
  if p_purpose='MISMATCH' then return jsonb_build_object('state',r.state); end if;
  if p_purpose='CONTACT' then return (select jsonb_build_object('mobile',mobile_number)
    from private.referral_details where referral_id=r.id); end if;
  return private.case_projection(r.id,a.clinic_id)-'{events,mobile,barangay,townId}'::text[];
end;
$$;
revoke all on function internal.staff_handoff(uuid, integer, text) from public, anon, authenticated;
grant execute on function internal.staff_handoff(uuid, integer, text) to authenticated;
alter function internal.staff_handoff(uuid, integer, text) owner to rabi_runtime;

create function public.staff_handoff(p_referral_id uuid, p_expected_version integer, p_purpose text)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_handoff(p_referral_id, p_expected_version, p_purpose)
$$;
revoke all on function public.staff_handoff(uuid, integer, text) from public, anon, authenticated;
grant execute on function public.staff_handoff(uuid, integer, text) to authenticated;

create function internal.staff_update_center(p_center_id uuid, p_expected_version integer, p_phone text default null, p_hours jsonb default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics:=private.lock_staff_center(p_center_id);
begin
  perform private.check_version(c.version,p_expected_version);
  if p_phone is null and p_hours is null then raise sqlstate 'PT422' using message='EMPTY_EDIT'; end if;
  perform private.validate_hours(p_hours);
  update private.clinics set phone=coalesce(btrim(p_phone),phone),opening_hours=coalesce(p_hours,opening_hours),
    contact_checked_at=clock_timestamp(),updated_at=clock_timestamp(),version=version+1 where id=c.id;
  perform private.audit('UPDATE_CONTACT',c.id);
  return jsonb_build_object('version',c.version+1);
exception when check_violation then raise sqlstate 'PT422' using message='INVALID_CONTACT';
end;
$$;
revoke all on function internal.staff_update_center(uuid, integer, text, jsonb) from public, anon, authenticated;
grant execute on function internal.staff_update_center(uuid, integer, text, jsonb) to authenticated;
alter function internal.staff_update_center(uuid, integer, text, jsonb) owner to rabi_runtime;

create function public.staff_update_center(p_center_id uuid, p_expected_version integer, p_phone text default null, p_hours jsonb default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_update_center(p_center_id, p_expected_version, p_phone, p_hours)
$$;
revoke all on function public.staff_update_center(uuid, integer, text, jsonb) from public, anon, authenticated;
grant execute on function public.staff_update_center(uuid, integer, text, jsonb) to authenticated;

create function internal.staff_report_vaccine(p_center_id uuid, p_expected_version integer, p_status text, p_note text default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics:=private.lock_staff_center(p_center_id); ts timestamptz:=clock_timestamp();
begin
  perform private.check_version(c.version,p_expected_version);
  if p_note='SUPPLY_CONFIRMED' and p_status<>'AVAILABLE' then
    raise sqlstate 'PT422' using message='INVALID_REPORT';
  end if;
  update private.clinics set version=version+1,updated_at=ts where id=c.id;
  insert into private.vaccine_reports(clinic_id,status,note,reported_by,reported_at,expires_at,clinic_version)
    values(c.id,p_status,p_note,private.subject(),ts,ts+interval '24 hours',c.version+1);
  perform private.audit('REPORT_VACCINE',c.id);
  return jsonb_build_object('version',c.version+1,'reportedAt',ts,'expiresAt',ts+interval '24 hours');
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_REPORT';
end;
$$;
revoke all on function internal.staff_report_vaccine(uuid, integer, text, text) from public, anon, authenticated;
grant execute on function internal.staff_report_vaccine(uuid, integer, text, text) to authenticated;
alter function internal.staff_report_vaccine(uuid, integer, text, text) owner to rabi_runtime;

create function public.staff_report_vaccine(p_center_id uuid, p_expected_version integer, p_status text, p_note text default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_report_vaccine(p_center_id, p_expected_version, p_status, p_note)
$$;
revoke all on function public.staff_report_vaccine(uuid, integer, text, text) from public, anon, authenticated;
grant execute on function public.staff_report_vaccine(uuid, integer, text, text) to authenticated;

create function internal.manage_staff(p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer)
returns jsonb language plpgsql security definer set search_path='' as $$
declare target uuid:=private.verified_account(p_email); old_account private.staff_accounts; c private.clinics;
begin
  perform pg_advisory_xact_lock(hashtextextended(target::text,1));
  select * into old_account from private.staff_accounts where user_id=target;
  if old_account.role in ('HEALTH_OFFICE','ADMIN') or p_active is null or
    (old_account.is_active and old_account.clinic_id<>p_center_id) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  perform private.check_version(coalesce(old_account.version,0),p_expected_version);
  perform from private.clinics where id in (p_center_id,old_account.clinic_id) order by id for update;
  select * into c from private.clinics where id=p_center_id;
  if not found or c.clinic_type<>'ABTC' or (p_active and (c.verified_at is null or not c.is_active))
    or (not p_active and (old_account.user_id is null or old_account.clinic_id<>p_center_id)) then
    raise sqlstate 'PT422' using message='INVALID_ASSIGNMENT';
  end if;
  insert into private.staff_accounts as accounts(user_id,display_name,role,clinic_id,is_active,verified_by)
    values(target,btrim(p_name),'STAFF',c.id,p_active,private.subject())
    on conflict(user_id) do update set display_name=excluded.display_name,clinic_id=excluded.clinic_id,
    is_active=p_active,verified_by=private.subject(),verified_at=now(),updated_at=now(),version=accounts.version+1
    where accounts.role='STAFF' and accounts.version=p_expected_version;
  if not found then raise sqlstate 'PT412' using message='STALE_VERSION'; end if;
  update private.clinics set version=version+1,updated_at=clock_timestamp(),
    accepting_referrals=accepting_referrals and exists(select from private.staff_accounts
        where role='STAFF' and clinic_id=c.id and is_active) where id=c.id;
  perform private.audit('MANAGE_STAFF',c.id);
  return jsonb_build_object('userId',target,'version',p_expected_version+1,'centerVersion',c.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_ACCOUNT';
end;
$$;
revoke all on function internal.manage_staff(text, text, uuid, boolean, integer) from public, anon, authenticated;
grant execute on function internal.manage_staff(text, text, uuid, boolean, integer) to authenticated;
alter function internal.manage_staff(text, text, uuid, boolean, integer) owner to rabi_runtime;

create function public.manage_staff(p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.manage_staff(p_email, p_name, p_center_id, p_active, p_expected_version)
$$;
revoke all on function public.manage_staff(text, text, uuid, boolean, integer) from public, anon, authenticated;
grant execute on function public.manage_staff(text, text, uuid, boolean, integer) to authenticated;

create function internal.staff_accounts(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by display_name,user_id),'[]')
    from (select user_id,display_name,clinic_id as center_id,is_active as active,version,verified_at,role
      from private.staff_accounts where role='STAFF' order by display_name,user_id
      limit 50 offset greatest(0,p_cursor)) x);
end;
$$;
revoke all on function internal.staff_accounts(integer) from public, anon, authenticated;
grant execute on function internal.staff_accounts(integer) to authenticated;
alter function internal.staff_accounts(integer) owner to rabi_runtime;

create function public.staff_accounts(p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.staff_accounts(p_cursor)
$$;
revoke all on function public.staff_accounts(integer) from public, anon, authenticated;
grant execute on function public.staff_accounts(integer) to authenticated;

create function internal.directory_admin(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.name,x.id),'[]')
    from (select c.id,c.name,c.clinic_type as type,c.town_id,c.address,c.latitude,c.longitude,c.map_pin_verified_at as point_verified_at,c.phone,c.opening_hours as hours,c.accreditation,c.registry_number as registry_ref,c.verified_by,c.verified_at,c.contact_checked_at,c.is_active as active,c.is_published as published,c.is_participating as participating,c.accepting_referrals,c.updated_at,c.version,d.vaccine,coalesce(d.eligible,false) as eligible,
      (select count(*) from private.staff_accounts a where a.clinic_id=c.id and a.is_active) as staff_count
      from private.clinics c left join private.directory d on d.id=c.id
      order by c.name,c.id limit 50 offset greatest(p_cursor,0)) x);
end;
$$;
revoke all on function internal.directory_admin(integer) from public, anon, authenticated;
grant execute on function internal.directory_admin(integer) to authenticated;
alter function internal.directory_admin(integer) owner to rabi_runtime;

create function public.directory_admin(p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.directory_admin(p_cursor)
$$;
revoke all on function public.directory_admin(integer) from public, anon, authenticated;
grant execute on function public.directory_admin(integer) to authenticated;

create function internal.save_center(p_center_id uuid, p_expected_version integer, p_name text, p_type text, p_town_id text, p_address text,
  p_phone text, p_hours jsonb, p_accreditation text, p_registry_ref text,
  p_latitude numeric default null, p_longitude numeric default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics; target uuid;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform private.validate_hours(p_hours);
  if not exists(select from public.towns where id=p_town_id) then
    raise sqlstate 'PT422' using message='INVALID_TOWN';
  end if;
  if p_center_id is null then
    perform private.check_version(0,p_expected_version);
    insert into private.clinics(name,clinic_type,town_id,address,phone,opening_hours,accreditation,registry_number,latitude,longitude)
      values(btrim(p_name),p_type,p_town_id,btrim(p_address),btrim(p_phone),p_hours,
        p_accreditation,p_registry_ref,p_latitude,p_longitude) returning id into target;
  else
    select * into c from private.clinics where id=p_center_id for update;
    perform private.check_version(c.version,p_expected_version);
    if c.clinic_type<>p_type or (c.registry_number is not null and c.registry_number is distinct from p_registry_ref) then
      raise sqlstate 'PT409' using message='IDENTITY_LOCKED';
    end if;
    update private.clinics set name=btrim(p_name),town_id=p_town_id,address=btrim(p_address),
      phone=btrim(p_phone),opening_hours=p_hours,accreditation=p_accreditation,registry_number=p_registry_ref,
      latitude=p_latitude,longitude=p_longitude,map_pin_verified_at=null,verified_by=null,verified_at=null,
      contact_checked_at=null,accepting_referrals=false,is_published=false,updated_at=clock_timestamp(),version=version+1
      where id=c.id returning id into target;
  end if;
  perform private.audit('SAVE_CENTER',target);
  return jsonb_build_object('id',target,'version',p_expected_version+1);
exception when unique_violation then raise sqlstate 'PT409' using message='DUPLICATE_CENTER';
  when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_CENTER';
end;
$$;
revoke all on function internal.save_center(uuid, integer, text, text, text, text, text, jsonb, text, text, numeric, numeric) from public, anon, authenticated;
grant execute on function internal.save_center(uuid, integer, text, text, text, text, text, jsonb, text, text, numeric, numeric) to authenticated;
alter function internal.save_center(uuid, integer, text, text, text, text, text, jsonb, text, text, numeric, numeric) owner to rabi_runtime;

create function public.save_center(p_center_id uuid, p_expected_version integer, p_name text, p_type text, p_town_id text, p_address text,
  p_phone text, p_hours jsonb, p_accreditation text, p_registry_ref text,
  p_latitude numeric default null, p_longitude numeric default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.save_center(p_center_id, p_expected_version, p_name, p_type, p_town_id, p_address, p_phone, p_hours, p_accreditation, p_registry_ref, p_latitude, p_longitude)
$$;
revoke all on function public.save_center(uuid, integer, text, text, text, text, text, jsonb, text, text, numeric, numeric) from public, anon, authenticated;
grant execute on function public.save_center(uuid, integer, text, text, text, text, text, jsonb, text, text, numeric, numeric) to authenticated;

create function internal.verify_center(p_center_id uuid, p_expected_version integer)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics; ts timestamptz:=clock_timestamp();
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.clinics where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  update private.clinics set verified_at=ts,verified_by=private.subject(),map_pin_verified_at=case when latitude is not null then ts end,
    contact_checked_at=case when phone is not null and opening_hours is not null then ts end,
    version=version+1,updated_at=ts where id=c.id;
  perform private.audit('VERIFY_CENTER',c.id);
  return jsonb_build_object('version',c.version+1);
exception when check_violation then raise sqlstate 'PT422' using message='INVALID_VERIFICATION';
end;
$$;
revoke all on function internal.verify_center(uuid, integer) from public, anon, authenticated;
grant execute on function internal.verify_center(uuid, integer) to authenticated;
alter function internal.verify_center(uuid, integer) owner to rabi_runtime;

create function public.verify_center(p_center_id uuid, p_expected_version integer)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.verify_center(p_center_id, p_expected_version)
$$;
revoke all on function public.verify_center(uuid, integer) from public, anon, authenticated;
grant execute on function public.verify_center(uuid, integer) to authenticated;

create function internal.set_center_access(p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean,
  p_participating boolean, p_accepting boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics; staffed boolean;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.clinics where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  staffed:=exists(select from private.staff_accounts where clinic_id=c.id and is_active and role='STAFF');
  if p_accepting and not staffed then raise sqlstate 'PT409' using message='STAFF_REQUIRED'; end if;
  if ((c.is_published and not p_published) or (c.is_active and not p_active)) and
    (staffed or exists(select from private.referrals where clinic_id=c.id and ended_at is null)) then
    raise sqlstate 'PT409' using message='CENTER_IN_USE';
  end if;
  update private.clinics set is_active=p_active,is_published=p_published,is_participating=p_participating,
    accepting_referrals=p_accepting,updated_at=clock_timestamp(),version=version+1 where id=c.id;
  perform private.audit('CENTER_ACCESS',c.id);
  return jsonb_build_object('version',c.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_ACCESS';
end;
$$;
revoke all on function internal.set_center_access(uuid, integer, boolean, boolean, boolean, boolean) from public, anon, authenticated;
grant execute on function internal.set_center_access(uuid, integer, boolean, boolean, boolean, boolean) to authenticated;
alter function internal.set_center_access(uuid, integer, boolean, boolean, boolean, boolean) owner to rabi_runtime;

create function public.set_center_access(p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean,
  p_participating boolean, p_accepting boolean)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.set_center_access(p_center_id, p_expected_version, p_active, p_published, p_participating, p_accepting)
$$;
revoke all on function public.set_center_access(uuid, integer, boolean, boolean, boolean, boolean) from public, anon, authenticated;
grant execute on function public.set_center_access(uuid, integer, boolean, boolean, boolean, boolean) to authenticated;

create function internal.town_coverage()
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select jsonb_agg(to_jsonb(x) order by display_name) from
    (select t.id,t.display_name,count(d.id) filter(where d.type='RHU') as rhu,
      count(d.id) filter(where d.type='ABTC') as abtc
      from public.towns t left join private.directory d on d."townId"=t.id group by t.id) x);
end;
$$;
revoke all on function internal.town_coverage() from public, anon, authenticated;
grant execute on function internal.town_coverage() to authenticated;
alter function internal.town_coverage() owner to rabi_runtime;

create function public.town_coverage()
returns jsonb language sql security invoker set search_path='' as $$
  select internal.town_coverage()
$$;
revoke all on function public.town_coverage() from public, anon, authenticated;
grant execute on function public.town_coverage() to authenticated;

create function internal.referral_counts(p_day date, p_center_id uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare actor text;
begin
  select role into actor from private.staff_accounts
    where user_id=private.subject() and is_active and role in ('ADMIN','HEALTH_OFFICE');
  if not found or (private.anonymous_flag()) is distinct from 'false' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  insert into private.activity_logs(performed_by,performed_by_role,action) values(private.subject(),actor,'REPORT_READ');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.center_id,x.status),'[]')
    from (select r.clinic_id as center_id,q.clinic_date,case when r.state='CALLED' then 'SERVING' else r.state end as status,
        count(*) as count from private.referrals r join private.daily_queues q on q.id=r.queue_id
        where q.clinic_date=p_day and (p_center_id is null or r.clinic_id=p_center_id)
        group by 1,2,3) x);
end;
$$;
revoke all on function internal.referral_counts(date, uuid) from public, anon, authenticated;
grant execute on function internal.referral_counts(date, uuid) to authenticated;
alter function internal.referral_counts(date, uuid) owner to rabi_counts;

create function public.referral_counts(p_day date, p_center_id uuid default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.referral_counts(p_day, p_center_id)
$$;
revoke all on function public.referral_counts(date, uuid) from public, anon, authenticated;
grant execute on function public.referral_counts(date, uuid) to authenticated;

create function internal.admin_activity(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by occurred_at desc),'[]')
    from (select performed_by_role as actor_role,action,clinic_id as center_id,occurred_at,outcome from private.activity_logs
      where action in ('SAVE_CENTER','VERIFY_CENTER','CENTER_ACCESS','MANAGE_STAFF','UPDATE_CONTACT',
        'REPORT_VACCINE','SAVE_CONTENT','PUBLISH_CONTENT','ARCHIVE_CONTENT')
      order by occurred_at desc,id limit 50 offset greatest(0,p_cursor)) x);
end;
$$;
revoke all on function internal.admin_activity(integer) from public, anon, authenticated;
grant execute on function internal.admin_activity(integer) to authenticated;
alter function internal.admin_activity(integer) owner to rabi_runtime;

create function public.admin_activity(p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.admin_activity(p_cursor)
$$;
revoke all on function public.admin_activity(integer) from public, anon, authenticated;
grant execute on function public.admin_activity(integer) to authenticated;

create function internal.content_admin(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.updated_at desc,x.id),'[]')
    from (select v.id,v.content_id as item_id,v.revision,v.language_code as locale,v.title,v.body,v.sources,v.state,v.edited_by,v.updated_at,v.version,v.reviewer_name,v.review_date,v.valid_through,v.published_at,v.withdrawn_at,i.content_type as kind,i.topic,i.guide_id,i.version as item_version
       from private.content_versions v join private.health_content i on i.id=v.content_id
       order by v.updated_at desc,v.id limit 50 offset greatest(p_cursor,0)) x);
end;
$$;
revoke all on function internal.content_admin(integer) from public, anon, authenticated;
grant execute on function internal.content_admin(integer) to authenticated;
alter function internal.content_admin(integer) owner to rabi_runtime;

create function public.content_admin(p_cursor integer default 0)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.content_admin(p_cursor)
$$;
revoke all on function public.content_admin(integer) from public, anon, authenticated;
grant execute on function public.content_admin(integer) to authenticated;

create function internal.save_content(p_item_id uuid, p_expected_version integer, p_kind text, p_topic text, p_locale text,
  p_title text, p_body jsonb, p_sources jsonb, p_guide_id uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare item private.health_content; rev uuid; label text:=btrim(p_title);
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  if p_item_id is null then
    perform private.check_version(0,p_expected_version);
    if p_kind='POST' and not exists(select from private.health_content where id=p_guide_id and content_type='GUIDE' and topic=p_topic) then
      raise sqlstate 'PT422' using message='INVALID_GUIDE';
    end if;
    insert into private.health_content(content_type,topic,guide_id)
      values(p_kind,p_topic,p_guide_id) returning * into item;
  else
    select * into item from private.health_content where id=p_item_id for update;
    perform private.check_version(item.version,p_expected_version);
    if (item.content_type,item.topic,item.guide_id) is distinct from (p_kind,p_topic,p_guide_id)
       then
      raise sqlstate 'PT422' using message='INVALID_CONTENT';
    end if;
    update private.health_content set version=version+1,updated_at=clock_timestamp()
      where id=item.id returning * into item;
  end if;
  insert into private.content_versions(content_id,revision,language_code,title,body,sources,edited_by)
    values(item.id,item.version,p_locale,label,p_body,p_sources,private.subject()) returning id into rev;
  perform private.audit('SAVE_CONTENT');
  return jsonb_build_object('itemId',item.id,'versionId',rev,'itemVersion',item.version,'version',1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_CONTENT';
end;
$$;
revoke all on function internal.save_content(uuid, integer, text, text, text, text, jsonb, jsonb, uuid) from public, anon, authenticated;
grant execute on function internal.save_content(uuid, integer, text, text, text, text, jsonb, jsonb, uuid) to authenticated;
alter function internal.save_content(uuid, integer, text, text, text, text, jsonb, jsonb, uuid) owner to rabi_runtime;

create function public.save_content(p_item_id uuid, p_expected_version integer, p_kind text, p_topic text, p_locale text,
  p_title text, p_body jsonb, p_sources jsonb, p_guide_id uuid default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.save_content(p_item_id, p_expected_version, p_kind, p_topic, p_locale, p_title, p_body, p_sources, p_guide_id)
$$;
revoke all on function public.save_content(uuid, integer, text, text, text, text, jsonb, jsonb, uuid) from public, anon, authenticated;
grant execute on function public.save_content(uuid, integer, text, text, text, text, jsonb, jsonb, uuid) to authenticated;

create function internal.publish_content(p_version_id uuid, p_expected_version integer, p_item_version integer,
  p_reviewer_name text, p_review_date date, p_valid_through timestamptz default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare v private.content_versions; item private.health_content; ts timestamptz;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform pg_advisory_xact_lock(305,1);
  select * into item from private.health_content where id=(select content_id from private.content_versions where id=p_version_id) for update;
  perform private.check_version(item.version,p_item_version);
  select * into v from private.content_versions where id=p_version_id for update;
  perform private.check_version(v.version,p_expected_version);
  ts:=clock_timestamp();
  if v.state<>'DRAFT' or v.title ilike '%PLACEHOLDER%' or v.body::text ilike '%PLACEHOLDER%'
    or p_review_date>(ts at time zone 'Asia/Manila')::date
    or coalesce(btrim(p_reviewer_name),'')='' or p_review_date is null
    or (upper(btrim(p_reviewer_name))='PENDING CLINICAL REVIEW'
        )
    or exists(select from jsonb_array_elements(v.sources) source
         where not private.require_text(source,'{title,url,section}') or source->>'url' !~ '^https://[^ ]+$')
    or (item.content_type='GUIDE' and (jsonb_typeof(v.body->'items') is distinct from 'array' or v.body->'items'='[]'::jsonb))
    or (item.content_type='RULE_SET' and (jsonb_typeof(v.body->'rules') is distinct from 'array' or v.body->'rules'='[]'::jsonb))
    or (item.content_type='POST' and (not private.require_text(v.body,'{text}') or not exists(
      select from private.releases where id=item.guide_id and locale=v.language_code))) then
    raise sqlstate 'PT422' using message='INVALID_RELEASE';
  end if;
  update private.content_versions set state='ARCHIVED',withdrawn_at=ts,updated_at=ts,version=version+1
    where content_id=item.id and language_code=v.language_code and state='PUBLISHED';
  update private.content_versions set state='PUBLISHED',published_at=ts,updated_at=ts,version=version+1,
    reviewer_name=btrim(p_reviewer_name),review_date=p_review_date,valid_through=p_valid_through
    where id=v.id;
  update private.health_content set version=version+1,updated_at=ts where id=item.id;
  perform private.audit('PUBLISH_CONTENT');
  return jsonb_build_object('version',v.version+1,'itemVersion',item.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_RELEASE';
end;
$$;
revoke all on function internal.publish_content(uuid, integer, integer, text, date, timestamptz) from public, anon, authenticated;
grant execute on function internal.publish_content(uuid, integer, integer, text, date, timestamptz) to authenticated;
alter function internal.publish_content(uuid, integer, integer, text, date, timestamptz) owner to rabi_runtime;

create function public.publish_content(p_version_id uuid, p_expected_version integer, p_item_version integer,
  p_reviewer_name text, p_review_date date, p_valid_through timestamptz default null)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.publish_content(p_version_id, p_expected_version, p_item_version, p_reviewer_name, p_review_date, p_valid_through)
$$;
revoke all on function public.publish_content(uuid, integer, integer, text, date, timestamptz) from public, anon, authenticated;
grant execute on function public.publish_content(uuid, integer, integer, text, date, timestamptz) to authenticated;

create function internal.archive_content(p_version_id uuid, p_expected_version integer, p_item_version integer)
returns jsonb language plpgsql security definer set search_path='' as $$
declare v private.content_versions; item private.health_content;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform pg_advisory_xact_lock(305,1);
  select * into item from private.health_content where id=(select content_id from private.content_versions where id=p_version_id) for update;
  perform private.check_version(item.version,p_item_version);
  select * into v from private.content_versions where id=p_version_id for update;
  perform private.check_version(v.version,p_expected_version);
  if v.state='ARCHIVED' then raise sqlstate 'PT409' using message='ALREADY_ARCHIVED'; end if;
  update private.content_versions set state='ARCHIVED',withdrawn_at=clock_timestamp(),updated_at=clock_timestamp(),
    version=version+1 where id=v.id;
  update private.health_content set version=version+1,updated_at=clock_timestamp() where id=item.id;
  perform private.audit('ARCHIVE_CONTENT');
  return jsonb_build_object('version',v.version+1,'itemVersion',item.version+1);
end;
$$;
revoke all on function internal.archive_content(uuid, integer, integer) from public, anon, authenticated;
grant execute on function internal.archive_content(uuid, integer, integer) to authenticated;
alter function internal.archive_content(uuid, integer, integer) owner to rabi_runtime;

create function public.archive_content(p_version_id uuid, p_expected_version integer, p_item_version integer)
returns jsonb language sql security invoker set search_path='' as $$
  select internal.archive_content(p_version_id, p_expected_version, p_item_version)
$$;
revoke all on function public.archive_content(uuid, integer, integer) from public, anon, authenticated;
grant execute on function public.archive_content(uuid, integer, integer) to authenticated;

revoke create on schema internal from rabi_runtime, rabi_counts;

-- Incident validation
-- Permit more precise self-reports without guessing a rule from an ambiguous answer.
-- Area-specific rules require an exact site set. JSON containment alone permits subsets.
-- Submitted facts use stable input codes. Clinical decisions live in sourced revisions only.
create or replace function private.check_facts(f jsonb) returns void language plpgsql set search_path='' as $$
declare t text;
begin
  if not private.named_fields(f,
      '{animal,contact,affectedAreas,skin,animalContext,reporterRelationship,timePrecision,incidentAt,incidentDate,incidentTownId,washing}',
      '{animal,contact,affectedAreas,timePrecision,washing}')
    or not private.require_text(f,'{animal,contact,timePrecision,washing}')
    or f->>'animal' not in ('DOG','CAT','OTHER','UNKNOWN')
    or f->>'contact' not in ('BITE','PUNCTURE_BITE','BLEEDING_SCRATCH','DEEP_SCRATCH','SCRATCH','MINOR_SCRATCH','NIBBLE','LICK','SALIVA','UNKNOWN')
    or f->>'skin' not in ('INTACT','BROKEN','MUCOSAL','UNKNOWN')
    or f->>'animalContext' not in ('OWN_PET','OTHER_PET','STRAY','UNKNOWN')
    or f->>'reporterRelationship' not in ('SELF','GUARDIAN','UNKNOWN')
    or f->>'washing' not in ('UNKNOWN','NOT_YET','IN_PROGRESS','UNDER_15','AT_LEAST_15')
    or jsonb_typeof(f->'affectedAreas')<>'array'
    or jsonb_array_length(f->'affectedAreas') not between 1 and 20
    or exists(select from jsonb_array_elements(f->'affectedAreas') e
       where jsonb_typeof(e)<>'string' or (e#>>'{}') not in ('HEAD_NECK','HAND_FOOT','ARM_LEG','TORSO_OTHER','RIGHT_FOREARM','LEFT_HAND','EYES','NOSE','MOUTH','OTHER_MUCOSA','UNKNOWN'))
    or (f ? 'incidentTownId' and not exists(select from public.towns where id=f->>'incidentTownId')) then
    raise sqlstate 'PT422' using message='INVALID_FACTS';
  end if;
  t:=f->>'timePrecision';
  if t not in ('UNKNOWN','DATE','APPROXIMATE','EXACT')
    or (f ? 'incidentAt')<>(t in ('APPROXIMATE','EXACT'))
    or (f ? 'incidentDate')<>(t='DATE')
    or (f ? 'incidentAt' and (f->>'incidentAt' !~ '(Z|[+-][0-9]{2}:[0-9]{2})$'
      or (f->>'incidentAt')::timestamptz>clock_timestamp()+interval '2 minutes'))
    or (f ? 'incidentDate' and (f->>'incidentDate' !~ '^[0-9]{4}-[0-9]{2}-[0-9]{2}$'
      or (f->>'incidentDate')::date>(now() at time zone 'Asia/Manila')::date)) then
    raise sqlstate 'PT422' using message='INVALID_INCIDENT_TIME';
  end if;
end $$;

create or replace function private.check_education(f jsonb, result jsonb, lang text)
returns void language plpgsql set search_path='' as $$
declare matched integer; category text;
begin
  if result is null then return; end if;
  if f->>'animal' not in ('DOG','CAT') or
     (f->>'contact' in ('MINOR_SCRATCH','NIBBLE') and
       (f->>'skin' in ('MUCOSAL','BROKEN') or jsonb_array_length(f->'affectedAreas')<>1)) or
     (f->>'contact' in ('BLEEDING_SCRATCH','PUNCTURE_BITE') and f->>'skin' in ('INTACT','MUCOSAL')) then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  if not private.named_fields(result,'{category,ruleVersionId}','{category,ruleVersionId}')
     or result->>'category' not in ('I','II','III') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  select count(*), min(rule->>'category') into matched,category
  from private.releases v cross join lateral jsonb_array_elements(v.body->'rules') rule
  where v.kind='RULE_SET' and v."versionId"=(result->>'ruleVersionId')::uuid and v.locale=lang and (v."validThrough" is null or v."validThrough">clock_timestamp())
    and jsonb_typeof(rule->'match')='object' and rule->'match'<>'{}'::jsonb and f @> (rule->'match')
    and (not ((rule->'match') ? 'affectedAreas') or f->'affectedAreas'=rule->'match'->'affectedAreas');
  if matched<>1 or category is distinct from (result->>'category') then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
end $$;

-- Consent and recall
-- A notice operator may retire a notice while a submission is in progress.
-- This trigger locks only the matched row, without granting runtime UPDATE
-- permission on any notice. It cannot be invoked as a client RPC.
create function private.guard_snapshot_insert() returns trigger
language plpgsql security definer set search_path='' as $$
declare
  notice private.consent_notices;
  facts jsonb:=new.incident_details;
  site text:=facts->'affectedAreas'->>0;
begin
  if tg_relid<>'private.referral_details'::regclass or tg_op<>'INSERT' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  if new.reported_exposure_category is not null and (
    jsonb_array_length(facts->'affectedAreas')<>1 or site='UNKNOWN'
    or ((site in ('EYES','NOSE','MOUTH','OTHER_MUCOSA')) is distinct from
          coalesce(facts->>'skin'='MUCOSAL',false))
  ) then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  select * into notice from private.consent_notices
    where notice_version=new.notice_version and language_code=new.consent_language
      and payload_version=new.payload_version and purpose=new.consent_action
    for share;
  if not found or notice.retired_at is not null
    or notice.effective_at>least(new.recorded_at,new.accepted_at)
    or notice.valid_through<=greatest(new.accepted_at,clock_timestamp()) then
    raise sqlstate 'PT409' using message='NOTICE_CHANGED';
  end if;
  return new;
end $$;
revoke all on function private.guard_snapshot_insert() from public, anon, authenticated;
create trigger validate_snapshot before insert on private.referral_details
  for each row execute function private.guard_snapshot_insert();

-- Preserve the exact wording approved for each locale. Retirement is one-way.
create function private.notice_retirement_only() returns trigger
language plpgsql set search_path='' as $$
begin
  if old.retired_at is not null or new.retired_at is null or
     (to_jsonb(old)-'retired_at') is distinct from (to_jsonb(new)-'retired_at') then
    raise sqlstate 'PT409' using message='IMMUTABLE_RECORD';
  end if;
  return new;
end $$;
revoke all on function private.notice_retirement_only() from public, anon, authenticated;
create trigger preserve_notice before update on private.consent_notices
  for each row execute function private.notice_retirement_only();

-- Publication and staff access
-- Keep the API and all existing columns. Only the definer can inspect Auth.
-- Read current account eligibility, never sessions or user-editable metadata.
create function private.verified_worker(target uuid) returns boolean
language sql stable security definer set search_path='' as $$
  select exists(select from auth.users u
    where u.id=target and not u.is_anonymous and u.deleted_at is null
      and u.email_confirmed_at is not null
      and (u.banned_until is null or u.banned_until<=statement_timestamp()))
$$;
revoke all on function private.verified_worker(uuid) from public, anon, authenticated;
grant execute on function private.verified_worker(uuid) to rabi_runtime, rabi_counts;

create or replace function private.portal(allowed text[] default array['STAFF','ADMIN','HEALTH_OFFICE'])
returns private.staff_accounts language plpgsql stable set search_path='' as $$
declare a private.staff_accounts;
begin
  select * into a from private.staff_accounts where user_id=private.subject() and is_active and role=any(allowed);
  if not found or (private.anonymous_flag()) is distinct from 'false'
    or not private.verified_worker(private.subject()) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  return a;
end $$;

create or replace function internal.referral_counts(p_day date, p_center_id uuid default null)
returns jsonb language plpgsql security definer set search_path='' as $$
declare actor text;
begin
  select role into actor from private.staff_accounts
    where user_id=private.subject() and is_active and role in ('ADMIN','HEALTH_OFFICE');
  if not found or (private.anonymous_flag()) is distinct from 'false'
    or not private.verified_worker(private.subject()) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  insert into private.activity_logs(performed_by,performed_by_role,action) values(private.subject(),actor,'REPORT_READ');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.center_id,x.status),'[]')
    from (select r.clinic_id as center_id,q.clinic_date,case when r.state='CALLED' then 'SERVING' else r.state end as status,
        count(*) as count from private.referrals r join private.daily_queues q on q.id=r.queue_id
        where q.clinic_date=p_day and (p_center_id is null or r.clinic_id=p_center_id)
        group by 1,2,3) x);
end;
$$;

create or replace view private.directory with (security_invoker=true) as
select c.id,c.name,c.clinic_type as type,c.address,c.town_id as "townId",t.display_name as town,
  c.phone,c.opening_hours as hours,c.accreditation,c.verified_at as "verifiedAt",
  c.updated_at as "updatedAt",c.version,
  case when c.map_pin_verified_at is not null then c.latitude end as latitude,
  case when c.map_pin_verified_at is not null then c.longitude end as longitude,
  (c.clinic_type='ABTC' and c.is_participating and c.accepting_referrals and c.contact_checked_at is not null
   and exists(select from private.staff_accounts p where p.clinic_id=c.id and p.is_active and p.role='STAFF'
     and private.verified_worker(p.user_id))) as eligible,
  jsonb_build_object('status',case when v.expires_at>statement_timestamp() then v.status else 'UNKNOWN' end,
    'reportedAt',v.reported_at,'expiresAt',v.expires_at,'isStale',coalesce(v.expires_at<=statement_timestamp(),true),
    'note',case when v.expires_at>statement_timestamp() then v.note end) as vaccine
from private.clinics c join public.towns t on t.id=c.town_id
left join lateral (select * from private.vaccine_reports r where r.clinic_id=c.id order by r.clinic_version desc limit 1) v on true
where c.is_published and c.is_active and c.verified_at is not null and t.is_published and t.province='Pangasinan';

create or replace function internal.manage_staff(p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer)
returns jsonb language plpgsql security definer set search_path='' as $$
declare target uuid; old_account private.staff_accounts; c private.clinics;
begin
  perform private.portal('{ADMIN}');
  -- Disabling uses the current assignment, even when Auth has already banned
  -- the account. A new assignment or reinstatement always needs full verification.
  if p_active is false then
    select user_id into target from private.staff_accounts
      where role='STAFF' and user_id::text=lower(btrim(p_email));
  end if;
  if target is null then target:=private.verified_account(p_email); end if;
  perform pg_advisory_xact_lock(hashtextextended(target::text,1));
  select * into old_account from private.staff_accounts where user_id=target;
  if old_account.role in ('HEALTH_OFFICE','ADMIN') or p_active is null or
    (old_account.is_active and old_account.clinic_id<>p_center_id) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  perform private.check_version(coalesce(old_account.version,0),p_expected_version);
  perform from private.clinics where id in (p_center_id,old_account.clinic_id) order by id for update;
  select * into c from private.clinics where id=p_center_id;
  if not found or c.clinic_type<>'ABTC' or (p_active and (c.verified_at is null or not c.is_active))
    or (not p_active and (old_account.user_id is null or old_account.clinic_id<>p_center_id)) then
    raise sqlstate 'PT422' using message='INVALID_ASSIGNMENT';
  end if;
  insert into private.staff_accounts as accounts(user_id,display_name,role,clinic_id,is_active,verified_by)
    values(target,btrim(p_name),'STAFF',c.id,p_active,private.subject())
    on conflict(user_id) do update set display_name=excluded.display_name,clinic_id=excluded.clinic_id,
    is_active=p_active,verified_by=private.subject(),verified_at=now(),updated_at=now(),version=accounts.version+1
    where accounts.role='STAFF' and accounts.version=p_expected_version;
  if not found then raise sqlstate 'PT412' using message='STALE_VERSION'; end if;
  update private.clinics set version=version+1,updated_at=clock_timestamp(),
    accepting_referrals=accepting_referrals and exists(select from private.staff_accounts
        where role='STAFF' and clinic_id=c.id and is_active and private.verified_worker(user_id)) where id=c.id;
  perform private.audit('MANAGE_STAFF',c.id);
  return jsonb_build_object('userId',target,'version',p_expected_version+1,'centerVersion',c.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_ACCOUNT';
end;
$$;

create or replace function internal.set_center_access(p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean,
  p_participating boolean, p_accepting boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.clinics; staffed boolean;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.clinics where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  staffed:=exists(select from private.staff_accounts where clinic_id=c.id and is_active and role='STAFF');
  if p_accepting and not exists(select from private.staff_accounts
      where clinic_id=c.id and is_active and role='STAFF' and private.verified_worker(user_id)) then raise sqlstate 'PT409' using message='STAFF_REQUIRED'; end if;
  if ((c.is_published and not p_published) or (c.is_active and not p_active)) and
    (staffed or exists(select from private.referrals where clinic_id=c.id and ended_at is null)) then
    raise sqlstate 'PT409' using message='CENTER_IN_USE';
  end if;
  update private.clinics set is_active=p_active,is_published=p_published,is_participating=p_participating,
    accepting_referrals=p_accepting,updated_at=clock_timestamp(),version=version+1 where id=c.id;
  perform private.audit('CENTER_ACCESS',c.id);
  return jsonb_build_object('version',c.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_ACCESS';
end;
$$;

create or replace function internal.directory_admin(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.name,x.id),'[]')
    from (select c.id,c.name,c.clinic_type as type,c.town_id,c.address,c.latitude,c.longitude,c.map_pin_verified_at as point_verified_at,c.phone,c.opening_hours as hours,c.accreditation,c.registry_number as registry_ref,c.verified_by,c.verified_at,c.contact_checked_at,c.is_active as active,c.is_published as published,c.is_participating as participating,c.accepting_referrals,c.updated_at,c.version,d.vaccine,coalesce(d.eligible,false) as eligible,
      (select count(*) from private.staff_accounts a where a.clinic_id=c.id and a.is_active
        and private.verified_worker(a.user_id)) as staff_count
      from private.clinics c left join private.directory d on d.id=c.id
      order by c.name,c.id limit 50 offset greatest(p_cursor,0)) x);
end;
$$;

-- A report may omit the note. If present it must agree with its public status.
alter table private.vaccine_reports add constraint vaccine_note_matches_status check (
  note is null or (status,note) in (('AVAILABLE','SUPPLY_CONFIRMED'),('LIMITED','CALL_FIRST'),
    ('OUT_OF_STOCK','CHECK_ALTERNATIVES'),('UNKNOWN','NO_CURRENT_REPORT'))
);

-- This field mirrors the fact for the town foreign key.
alter table private.referral_details add constraint incident_town_matches_facts
  check (incident_town_id is not distinct from (incident_details->>'incidentTownId'));

-- Reject unusable bodies at publication. Drafts may remain incomplete.
-- Valid structure cannot replace a review of the actual content.
create function private.check_release_shape() returns trigger
language plpgsql set search_path='' as $$
declare
  item_kind text;
  part jsonb;
  matcher jsonb;
  body jsonb:=new.body;
begin
  select content_type into strict item_kind from private.health_content where id=new.content_id;
  if not exists (select from jsonb_array_elements(new.sources))
    or exists(select from jsonb_array_elements(new.sources) s
      where not private.require_text(s,'{title,url,section}') or s->>'url' !~ '^https://[^[:space:]]+$') then
    raise sqlstate 'PT422' using message='INVALID_RELEASE';
  end if;
  if item_kind='GUIDE' then
    if jsonb_typeof(body->'items') is distinct from 'array' or body->'items'='[]'::jsonb then
      raise sqlstate 'PT422' using message='INVALID_RELEASE';
    end if;
    for part in select value from jsonb_array_elements(body->'items') loop
      if not private.require_text(part,'{kind,instruction}') or
        (part ? 'timerMinutes' and (jsonb_typeof(part->'timerMinutes') is distinct from 'number'
          or part->>'timerMinutes' !~ '^[1-9][0-9]*$')) then
        raise sqlstate 'PT422' using message='INVALID_RELEASE';
      end if;
    end loop;
  elsif item_kind='RULE_SET' then
    if jsonb_typeof(body->'rules') is distinct from 'array' or body->'rules'='[]'::jsonb
      or jsonb_typeof(body->'messages') is distinct from 'object'
      or not private.require_text(body->'messages','{UNKNOWN}')
      or not coalesce((body->'animals' @> '["DOG","CAT"]'::jsonb and
        body->'animals' <@ '["DOG","CAT"]'::jsonb),false) then
      raise sqlstate 'PT422' using message='INVALID_RELEASE';
    end if;
    for part in select value from jsonb_array_elements(body->'rules') loop
      matcher:=part->'match';
      if not private.require_text(part,'{category,reason}')
        or part->>'category' not in ('I','II','III')
        or not private.require_text(body->'messages',array[part->>'reason'])
        or not private.named_fields(matcher,'{contact,skin,affectedAreas,animal}','{contact}')
        or not private.require_text(matcher,'{contact}')
        or matcher->>'contact' in ('UNKNOWN','BITE','SCRATCH')
        or (matcher ? 'affectedAreas' and
          (jsonb_typeof(matcher->'affectedAreas') is distinct from 'array'
          or jsonb_array_length(matcher->'affectedAreas')<>1)) then
        raise sqlstate 'PT422' using message='INVALID_RELEASE';
      end if;
      -- Check matcher values against the submission contract without adding facts to the stored rule.
      perform private.check_facts('{"animal":"DOG","affectedAreas":["UNKNOWN"],
        "washing":"UNKNOWN","timePrecision":"UNKNOWN"}'::jsonb || matcher);
    end loop;
    if exists(select from jsonb_array_elements(body->'rules') r
      group by r->'match' having count(*)>1) then
      raise sqlstate 'PT422' using message='INVALID_RELEASE';
    end if;
  elsif not private.require_text(body,'{text}') then
    raise sqlstate 'PT422' using message='INVALID_RELEASE';
  end if;
  return new;
exception when data_exception or sqlstate 'PT422' then
  raise sqlstate 'PT422' using message='INVALID_RELEASE';
end $$;
revoke all on function private.check_release_shape() from public, anon, authenticated;
create trigger validate_release before insert or update on private.content_versions
  for each row when (new.state='PUBLISHED') execute function private.check_release_shape();

-- Preserve the published name and evidence separately from clinic approval.
create table private.provider_listings (
  list_date date not null,
  entry_number integer not null check (entry_number>0),
  facility_name text not null check (btrim(facility_name)<>''),
  town_id text not null references public.towns(id),
  accreditation_expires_on date not null,
  source_url text not null check (source_url like 'https://www.philhealth.gov.ph/%'),
  clinic_id uuid references private.clinics(id),
  primary key (list_date,entry_number)
);
alter table private.provider_listings enable row level security;
revoke all on private.provider_listings from public, anon, authenticated;
create index provider_town on private.provider_listings(town_id);
create index provider_clinic on private.provider_listings(clinic_id) where clinic_id is not null;

-- PSA PSGC: https://psa.gov.ph/classification/psgc/citimuni/0105500000
insert into public.towns (id, display_name, province, is_published)
values
    ('0105501000', 'Agno', 'Pangasinan', true),
    ('0105502000', 'Aguilar', 'Pangasinan', true),
    ('0105503000', 'Alaminos City', 'Pangasinan', true),
    ('0105504000', 'Alcala', 'Pangasinan', true),
    ('0105505000', 'Anda', 'Pangasinan', true),
    ('0105506000', 'Asingan', 'Pangasinan', true),
    ('0105507000', 'Balungao', 'Pangasinan', true),
    ('0105508000', 'Bani', 'Pangasinan', true),
    ('0105509000', 'Basista', 'Pangasinan', true),
    ('0105510000', 'Bautista', 'Pangasinan', true),
    ('0105511000', 'Bayambang', 'Pangasinan', true),
    ('0105512000', 'Binalonan', 'Pangasinan', true),
    ('0105513000', 'Binmaley', 'Pangasinan', true),
    ('0105514000', 'Bolinao', 'Pangasinan', true),
    ('0105515000', 'Bugallon', 'Pangasinan', true),
    ('0105516000', 'Burgos', 'Pangasinan', true),
    ('0105517000', 'Calasiao', 'Pangasinan', true),
    ('0105518000', 'Dagupan City', 'Pangasinan', true),
    ('0105519000', 'Dasol', 'Pangasinan', true),
    ('0105520000', 'Infanta', 'Pangasinan', true),
    ('0105521000', 'Labrador', 'Pangasinan', true),
    ('0105548000', 'Laoac', 'Pangasinan', true),
    ('0105522000', 'Lingayen', 'Pangasinan', true),
    ('0105523000', 'Mabini', 'Pangasinan', true),
    ('0105524000', 'Malasiqui', 'Pangasinan', true),
    ('0105525000', 'Manaoag', 'Pangasinan', true),
    ('0105526000', 'Mangaldan', 'Pangasinan', true),
    ('0105527000', 'Mangatarem', 'Pangasinan', true),
    ('0105528000', 'Mapandan', 'Pangasinan', true),
    ('0105529000', 'Natividad', 'Pangasinan', true),
    ('0105530000', 'Pozorrubio', 'Pangasinan', true),
    ('0105531000', 'Rosales', 'Pangasinan', true),
    ('0105532000', 'San Carlos City', 'Pangasinan', true),
    ('0105533000', 'San Fabian', 'Pangasinan', true),
    ('0105534000', 'San Jacinto', 'Pangasinan', true),
    ('0105535000', 'San Manuel', 'Pangasinan', true),
    ('0105536000', 'San Nicolas', 'Pangasinan', true),
    ('0105537000', 'San Quintin', 'Pangasinan', true),
    ('0105538000', 'Santa Barbara', 'Pangasinan', true),
    ('0105539000', 'Santa Maria', 'Pangasinan', true),
    ('0105540000', 'Santo Tomas', 'Pangasinan', true),
    ('0105541000', 'Sison', 'Pangasinan', true),
    ('0105542000', 'Sual', 'Pangasinan', true),
    ('0105543000', 'Tayug', 'Pangasinan', true),
    ('0105544000', 'Umingan', 'Pangasinan', true),
    ('0105545000', 'Urbiztondo', 'Pangasinan', true),
    ('0105546000', 'Urdaneta City', 'Pangasinan', true),
    ('0105547000', 'Villasis', 'Pangasinan', true)
on conflict (id) do nothing;

-- PhilHealth Animal Bite Package, 30 September 2026, Pangasinan, pp. 4-6.
-- Reference only. No automated verification, classification, publication or referral activation.
insert into private.provider_listings (list_date, entry_number, facility_name, town_id, accreditation_expires_on, source_url)
values
  ('2026-09-30', 99, 'AGNO RURAL HEALTH UNIT', '0105501000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4'),
  ('2026-09-30', 100, 'AGUILAR RURAL HEALTH UNIT II', '0105502000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4'),
  ('2026-09-30', 101, 'ALCALA RURAL HEALTH UNIT', '0105504000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4'),
  ('2026-09-30', 102, 'ANDA RURAL HEALTH UNIT', '0105505000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4'),
  ('2026-09-30', 103, 'ASINGAN COMMUNITY HOSPITAL', '0105506000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=4'),
  ('2026-09-30', 104, 'ASINGAN RURAL HEALTH UNIT I', '0105506000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 105, 'BANI RURAL HEALTH UNIT I', '0105508000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 106, 'BASISTA RURAL HEALTH UNIT', '0105509000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 107, 'BAYAMBANG DISTRICT HOSPITAL', '0105511000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 108, 'BAYAMBANG RURAL HEALTH UNIT I', '0105511000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 109, 'BAYAMBANG RURAL HEALTH UNIT II', '0105511000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 110, 'BAYAMBANG RURAL HEALTH UNIT III', '0105511000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 111, 'BOLINAO COMMUNITY HOSPITAL', '0105514000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 112, 'BOLINAO RURAL HEALTH UNIT', '0105514000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 113, 'BURGOS RURAL HEALTH UNIT', '0105516000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 114, 'CALASIAO RURAL HEALTH UNIT I', '0105517000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 115, 'CONRADO F. ESTRELLA REGIONAL MEDICAL AND TRAUMA CENTER', '0105531000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 116, 'DASOL COMMUNITY HOSPITAL', '0105519000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 117, 'DASOL RURAL HEALTH UNIT', '0105519000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 118, 'DR. LAUREANO S. PEREZ MEMORIAL CLINIC', '0105535000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 119, 'DR. NAGI ANIMAL BITE C ENTER', '0105515000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 120, 'EASTERN PANGASINAN DISTRICT HOSPITAL', '0105543000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 121, 'FINE LEGACY MEDICAL DIAGNOSTIC LABORATORY', '0105503000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 122, 'INFANTA RURAL HEALTH UNIT', '0105520000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 123, 'LINGAYEN DISTRICT HOSPITAL', '0105522000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 124, 'MALASIQUI RURAL HEALTH UNIT I', '0105524000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 125, 'MANAOAG COMMUNITY HOSPITAL', '0105525000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 126, 'MANGATAREM DISTRICT HOSPITAL', '0105527000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 127, 'MANGATAREM RURAL HEALTH UNIT I', '0105527000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 128, 'MAPANDAN COMMUNITY HOSPITAL', '0105528000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 129, 'MAPANDAN RURAL HEALTH UNIT', '0105528000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 130, 'MEDITEK MEDICAL CLINIC & LABORATORY', '0105525000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=5'),
  ('2026-09-30', 131, 'MEDITEK MEDICAL CLINIC & LABORATORY', '0105533000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 132, 'MEDITEK MEDICAL CLINIC AND LABORATORY', '0105528000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 133, 'MEDITEK MEDICAL CLINIC AND LABORATORY', '0105534000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 134, 'MLSQ MEDICAL CLINIC', '0105524000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 135, 'PANGASINAN PROVINCIAL HOSPITAL', '0105532000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 136, 'POZORRUBIO COMMUNITY HOSPITAL', '0105530000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 137, 'POZORRUBIO RURAL HEALTH UNIT', '0105530000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 138, 'SAN CARLOS CITY HEALTH OFFICE', '0105532000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 139, 'SAN FABIAN RURAL HEALTH UNIT II', '0105533000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 140, 'SAN QUINTIN RURAL HEALTH UNIT', '0105537000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 141, 'SAVIORS MEDICAL CENTER', '0105532000', '2027-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 142, 'SISON-SMF PRIMARY CARE FACILITY', '0105541000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 143, 'STA. BARBARA RURAL HEALTH UNIT', '0105538000', '2028-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 144, 'SUAL PRIMARY CARE FACILITY - INFIRMARY', '0105542000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 145, 'UMINGAN COMMUNITY HOSPITAL', '0105544000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 146, 'URBIZTONDO RURAL HEALTH UNIT', '0105545000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 147, 'URDANETA CITY HEALTH OFFICE', '0105546000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 148, 'URDANETA DISTRICT HOSPITAL', '0105546000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 149, 'VILLASIS MUNICIPAL HEALTH OFFICE', '0105547000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 150, 'WELL-CARE DIAGNOSTIC CENTER', '0105528000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6'),
  ('2026-09-30', 151, 'WESTERN PANGASINAN DISTRICT HOSPITAL', '0105503000', '2026-12-31', 'https://www.philhealth.gov.ph/partners/providers/facilities/accredited/ABPP_093026.pdf#page=6')
on conflict (list_date,entry_number) do nothing;
notify pgrst, 'reload schema';
commit;
