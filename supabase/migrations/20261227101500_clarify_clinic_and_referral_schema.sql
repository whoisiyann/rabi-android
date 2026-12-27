-- Preserve existing keys, grants, RLS, contracts and recorded referrals.
-- Stop on any fixture or unexpected dependency.
begin;
set local lock_timeout = '5s';
lock table private.centers,private.content_items,private.referrals in access exclusive mode;
do $guard$
begin
  if exists(select from private.centers where is_sample)
    or exists(select from private.referrals where is_sample)
    or exists(select from private.content_items where is_sample)
    or exists(select from private.consent_notices where notice_version ilike 'sample%') then
    raise exception 'Fixture data exists. Review and separate those records before upgrading.';
  end if;
end $guard$;
drop view private.directory,private.releases,private.staff_rows;
alter table private.centers drop column is_sample;
alter table private.content_items drop column is_sample;
alter table private.referrals drop column is_sample;
alter table private.centers add constraint verified_clinic_details check
  (verified_at is null or (registry_ref is not null and verified_by is not null
    and (type='RHU' or coalesce(btrim(accreditation),'')<>'')));

alter table private.centers rename to clinics;
alter table private.portal_accounts rename to staff_accounts;
alter table private.audit_log rename to activity_logs;
alter table private.content_items rename to health_content;
alter table private.submission_limits rename to referral_limits;
alter table private.clinic_queues rename to daily_queues;
alter table private.submission_snapshots rename to referral_details;
alter table private.queue_events rename to queue_history;

alter table private.activity_logs rename column actor_id to performed_by;
alter table private.activity_logs rename column actor_role to performed_by_role;
alter table private.activity_logs rename column center_id to clinic_id;
alter table private.clinics rename column type to clinic_type;
alter table private.clinics rename column point_verified_at to map_pin_verified_at;
alter table private.clinics rename column hours to opening_hours;
alter table private.clinics rename column registry_ref to registry_number;
alter table private.clinics rename column active to is_active;
alter table private.clinics rename column published to is_published;
alter table private.clinics rename column participating to is_participating;
alter table private.daily_queues rename column center_id to clinic_id;
alter table private.daily_queues rename column last_number to last_ticket_number;
alter table private.consent_notices rename column locale to language_code;
alter table private.health_content rename column kind to content_type;
alter table private.content_versions rename column item_id to content_id;
alter table private.content_versions rename column locale to language_code;
alter table private.staff_accounts rename column center_id to clinic_id;
alter table private.staff_accounts rename column active to is_active;
alter table private.queue_history rename column center_id to clinic_id;
alter table private.queue_history rename column actor_id to performed_by;
alter table private.queue_history rename column server_time to action_time;
alter table private.queue_history rename column action_digest to action_hash;
alter table private.referrals rename column owner_id to submitted_by;
alter table private.referrals rename column center_id to clinic_id;
alter table private.referrals rename column center_name_at_send to clinic_name_at_submission;
alter table private.referrals rename column status_at to status_changed_at;
alter table private.referrals rename column terminal_at to ended_at;
alter table private.referral_limits rename column singleton to single_row;
alter table private.referral_limits rename column hourly_cap to max_per_hour;
alter table private.referral_limits rename column active_cap to max_active_referrals;
alter table private.referral_details rename column locale to language_code;
alter table private.referral_details rename column confirmed_facts to incident_details;
alter table private.referral_details rename column reviewed_text to incident_summary;
alter table private.referral_details rename column reported_category to reported_exposure_category;
alter table private.referral_details rename column rule_version_id to checker_version_id;
alter table private.referral_details rename column age_years to patient_age;
alter table private.referral_details rename column mobile to mobile_number;
alter table private.referral_details rename column patient_town_id to home_town_id;
alter table private.referral_details rename column payload_digest to submission_hash;
alter table private.referral_details rename column actor_role to performed_by_role;
alter table private.vaccine_reports rename column center_id to clinic_id;
alter table private.vaccine_reports rename column center_version to clinic_version;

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

create view private.directory with (security_invoker=true) as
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

create view private.staff_rows with (security_invoker=true) as
select r.clinic_id as center_id, r.id as "referralId", r.reference,r.ticket,q.clinic_date as "clinicDate",
  r.ticket_number, p.position,r.state,r.version,r.updated_at as "updatedAt",r.submitted_at as "submittedAt",
  s.patient_name as "fullName",s.patient_age as "ageYears",s.reported_exposure_category as "reportedCategory",
  s.incident_details->>'animal' as animal,s.incident_details->>'contact' as contact
from private.referrals r join private.daily_queues q on r.queue_id=q.id
join private.referral_details s on s.referral_id=r.id left join private.ranked p on p.id=r.id;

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
grant select on private.directory,private.releases,private.staff_rows to rabi_runtime;

CREATE OR REPLACE FUNCTION internal.admin_activity(p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by occurred_at desc),'[]')
    from (select performed_by_role as actor_role,action,clinic_id as center_id,occurred_at,outcome from private.activity_logs
      where action in ('SAVE_CENTER','VERIFY_CENTER','CENTER_ACCESS','MANAGE_STAFF','UPDATE_CONTACT',
        'REPORT_VACCINE','SAVE_CONTENT','PUBLISH_CONTENT','ARCHIVE_CONTENT')
      order by occurred_at desc,id limit 50 offset greatest(0,p_cursor)) x);
end;
$function$;

CREATE OR REPLACE FUNCTION internal.archive_content(p_version_id uuid, p_expected_version integer, p_item_version integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.content_admin(p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.updated_at desc,x.id),'[]')
    from (select v.id,v.content_id as item_id,v.revision,v.language_code as locale,v.title,v.body,v.sources,v.state,v.edited_by,v.updated_at,v.version,v.reviewer_name,v.review_date,v.valid_through,v.published_at,v.withdrawn_at,i.content_type as kind,i.topic,i.guide_id,i.version as item_version
       from private.content_versions v join private.health_content i on i.id=v.content_id
       order by v.updated_at desc,v.id limit 50 offset greatest(p_cursor,0)) x);
end;
$function$;

CREATE OR REPLACE FUNCTION internal.directory_admin(p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.name,x.id),'[]')
    from (select c.id,c.name,c.clinic_type as type,c.town_id,c.address,c.latitude,c.longitude,c.map_pin_verified_at as point_verified_at,c.phone,c.opening_hours as hours,c.accreditation,c.registry_number as registry_ref,c.verified_by,c.verified_at,c.contact_checked_at,c.is_active as active,c.is_published as published,c.is_participating as participating,c.accepting_referrals,c.updated_at,c.version,d.vaccine,coalesce(d.eligible,false) as eligible,
      (select count(*) from private.staff_accounts a where a.clinic_id=c.id and a.is_active
        and private.verified_worker(a.user_id)) as staff_count
      from private.clinics c left join private.directory d on d.id=c.id
      order by c.name,c.id limit 50 offset greatest(p_cursor,0)) x);
end;
$function$;

CREATE OR REPLACE FUNCTION internal.get_notice(p_locale text, p_payload_version integer DEFAULT 1)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  return (select jsonb_build_object('noticeVersion',notice_version,'body',body,'language',language_code,
     'purpose',purpose,'payloadVersion',payload_version,'validThrough',valid_through)
     from private.consent_notices where language_code=p_locale and payload_version=p_payload_version
       and retired_at is null and effective_at<=now() and valid_through>now());
end;
$function$;

CREATE OR REPLACE FUNCTION internal.lookup_referral(p_request_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare owner_uid uuid:=private.patient(); v jsonb;
begin
  select private.receipt(id) into v from private.referrals where submitted_by=owner_uid and request_id=p_request_id;
  if v is null then return jsonb_build_object('result','NOT_FOUND'); end if;
  return jsonb_build_object('result','FOUND','receipt',v);
end;
$function$;

CREATE OR REPLACE FUNCTION internal.manage_staff(p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.my_portal()
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare a private.staff_accounts:=private.portal();
begin
  return (select to_jsonb(x) from (select a.user_id,a.display_name,a.role,a.clinic_id as center_id,a.office,a.is_active as active,a.updated_at,a.version) x) ||
    jsonb_build_object('clinic',(select (select to_jsonb(x) from (select c.id,c.name,c.clinic_type as type,c.town_id,c.address,c.latitude,c.longitude,c.map_pin_verified_at as point_verified_at,c.phone,c.opening_hours as hours,c.accreditation,c.verified_at,c.contact_checked_at,c.is_active as active,c.is_published as published,c.is_participating as participating,c.accepting_referrals,c.updated_at,c.version) x)
       from private.clinics c where c.id=a.clinic_id));
end;
$function$;

CREATE OR REPLACE FUNCTION internal.publish_content(p_version_id uuid, p_expected_version integer, p_item_version integer, p_reviewer_name text, p_review_date date, p_valid_through timestamp with time zone DEFAULT NULL::timestamp with time zone)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.referral_counts(p_day date, p_center_id uuid DEFAULT NULL::uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.save_center(p_center_id uuid, p_expected_version integer, p_name text, p_type text, p_town_id text, p_address text, p_phone text, p_hours jsonb, p_accreditation text, p_registry_ref text, p_latitude numeric DEFAULT NULL::numeric, p_longitude numeric DEFAULT NULL::numeric)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.save_content(p_item_id uuid, p_expected_version integer, p_kind text, p_topic text, p_locale text, p_title text, p_body jsonb, p_sources jsonb, p_guide_id uuid DEFAULT NULL::uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.set_center_access(p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean, p_participating boolean, p_accepting boolean)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_accounts(p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by display_name,user_id),'[]')
    from (select user_id,display_name,clinic_id as center_id,is_active as active,version,verified_at,role
      from private.staff_accounts where role='STAFF' order by display_name,user_id
      limit 50 offset greatest(0,p_cursor)) x);
end;
$function$;

CREATE OR REPLACE FUNCTION internal.staff_activity(p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_case(p_referral_id uuid)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare a private.staff_accounts:=private.portal('{STAFF}'); result jsonb;
begin
  result:=private.case_projection(p_referral_id,a.clinic_id);
  if result is null then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  perform private.audit('CASE_READ',a.clinic_id);
  return result;
end;
$function$;

CREATE OR REPLACE FUNCTION internal.staff_event(p_referral_id uuid, p_action_id uuid, p_expected_version integer, p_action text, p_evidence jsonb DEFAULT '{}'::jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_handoff(p_referral_id uuid, p_expected_version integer, p_purpose text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_queue(p_active_only boolean DEFAULT true, p_date date DEFAULT NULL::date, p_state text DEFAULT NULL::text, p_search text DEFAULT NULL::text, p_category text DEFAULT NULL::text, p_cursor integer DEFAULT 0)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_report_vaccine(p_center_id uuid, p_expected_version integer, p_status text, p_note text DEFAULT NULL::text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.staff_update_center(p_center_id uuid, p_expected_version integer, p_phone text DEFAULT NULL::text, p_hours jsonb DEFAULT NULL::jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.submit_referral(p_payload jsonb)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION internal.verify_center(p_center_id uuid, p_expected_version integer)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION private.audit(action_code text, clinic uuid DEFAULT NULL::uuid)
 RETURNS void
 LANGUAGE sql
 SET search_path TO ''
AS $function$
  insert into private.activity_logs(performed_by,performed_by_role,action,clinic_id,outcome)
  values(private.subject(),(private.portal()).role,action_code,clinic,
         case when action_code='MISMATCH' then 'MISMATCH' else 'OK' end);
$function$;

CREATE OR REPLACE FUNCTION private.case_projection(target uuid, clinic uuid)
 RETURNS jsonb
 LANGUAGE sql
 STABLE
 SET search_path TO ''
AS $function$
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
$function$;

CREATE OR REPLACE FUNCTION private.check_release_shape()
 RETURNS trigger
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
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
end $function$;

CREATE OR REPLACE FUNCTION private.guard_snapshot_insert()
 RETURNS trigger
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
end $function$;

CREATE OR REPLACE FUNCTION private.lock_staff_center(target uuid)
 RETURNS private.clinics
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
declare a private.staff_accounts; c private.clinics;
begin
  a:=private.portal('{STAFF}');
  if a.clinic_id is distinct from target then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  select * into strict c from private.clinics where id=target for update;
  perform from private.staff_accounts where user_id=private.subject() and is_active and role='STAFF' and clinic_id=target for share;
  if not found then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  return c;
end $function$;

CREATE OR REPLACE FUNCTION private.patient()
 RETURNS uuid
 LANGUAGE plpgsql
 STABLE
 SET search_path TO ''
AS $function$
begin
  if private.subject() is null or (private.anonymous_flag()) is distinct from 'true'
     or exists(select from private.staff_accounts where user_id=private.subject()) then
    raise sqlstate 'PT403' using message='PATIENT_REQUIRED';
  end if;
  return private.subject();
end $function$;

CREATE OR REPLACE FUNCTION private.portal(allowed text[] DEFAULT ARRAY['STAFF'::text, 'ADMIN'::text, 'HEALTH_OFFICE'::text])
 RETURNS private.staff_accounts
 LANGUAGE plpgsql
 STABLE
 SET search_path TO ''
AS $function$
declare a private.staff_accounts;
begin
  select * into a from private.staff_accounts where user_id=private.subject() and is_active and role=any(allowed);
  if not found or (private.anonymous_flag()) is distinct from 'false'
    or not private.verified_worker(private.subject()) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  return a;
end $function$;

CREATE OR REPLACE FUNCTION private.receipt(target uuid)
 RETURNS jsonb
 LANGUAGE sql
 STABLE
 SET search_path TO ''
AS $function$
  select jsonb_build_object('referralId',r.id,'centerId',r.clinic_id,'centerNameAtSend',r.clinic_name_at_submission,
    'reference',r.reference,'ticket',r.ticket,'clinicDate',q.clinic_date,'position',p.position,
    'status',private.mobile_status(r.state),'version',r.version,'updatedAt',r.updated_at,'statusAt',r.status_changed_at,
    'milestones',(select jsonb_agg(jsonb_build_object('status',private.mobile_status(e.new_state),
     'at',e.action_time) order by e.revision) from private.queue_history e
     where e.referral_id=r.id and e.new_state not in ('CALLED','SERVING')))
  from private.referrals r join private.daily_queues q on q.id=r.queue_id
  left join private.ranked p on p.id=r.id where r.id=target and r.submitted_by=private.patient()
$function$;

CREATE OR REPLACE FUNCTION private.referral_guard()
 RETURNS trigger
 LANGUAGE plpgsql
 SET search_path TO ''
AS $function$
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
end $function$;

CREATE OR REPLACE FUNCTION private.verified_account(work_email text)
 RETURNS uuid
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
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
end $function$;
notify pgrst, 'reload schema';
commit;
