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

grant select on private.centers, private.portal_accounts, private.vaccine_reports, private.audit_log,
  private.content_items, private.content_versions, private.consent_notices, private.submission_limits,
  private.clinic_queues, private.referrals, private.submission_snapshots, private.queue_events to rabi_runtime;
grant insert on private.centers, private.portal_accounts, private.vaccine_reports, private.audit_log,
  private.content_items, private.content_versions, private.clinic_queues, private.referrals,
  private.submission_snapshots, private.queue_events to rabi_runtime;
grant update on private.centers, private.portal_accounts, private.content_items, private.content_versions to rabi_runtime;
grant update(last_number) on private.clinic_queues to rabi_runtime;
grant update(state,version,status_at,updated_at,terminal_at) on private.referrals to rabi_runtime;
grant select(center_id,queue_id,state) on private.referrals to rabi_counts;
grant select(id,clinic_date) on private.clinic_queues to rabi_counts;
grant select(user_id,role,active) on private.portal_accounts to rabi_counts;
grant insert on private.audit_log to rabi_counts;

do $policies$
declare rel text;
begin
  foreach rel in array array['centers','portal_accounts','vaccine_reports','audit_log',
    'content_items','content_versions','consent_notices','submission_limits','clinic_queues',
    'referrals','submission_snapshots','queue_events']
  loop
    execute format('create policy runtime on private.%I to rabi_runtime using (true) with check (true)', rel);
  end loop;
end
$policies$;
create policy totals on private.referrals for select to rabi_counts using (true);
create policy totals on private.clinic_queues for select to rabi_counts using (true);
create policy totals on private.portal_accounts for select to rabi_counts using (user_id=private.subject());
create policy totals on private.audit_log for insert to rabi_counts with check (actor_id=private.subject());

-- Private helpers receive no direct client grants.
create function private.portal(allowed text[] default array['STAFF','ADMIN','HEALTH_OFFICE'])
returns private.portal_accounts language plpgsql stable set search_path='' as $$
declare a private.portal_accounts;
begin
  select * into a from private.portal_accounts where user_id=private.subject() and active and role=any(allowed);
  if not found or (private.anonymous_flag()) is distinct from 'false' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  return a;
end $$;

create function private.patient() returns uuid language plpgsql stable set search_path='' as $$
begin
  if private.subject() is null or (private.anonymous_flag()) is distinct from 'true'
     or exists(select from private.portal_accounts where user_id=private.subject()) then
    raise sqlstate 'PT403' using message='PATIENT_REQUIRED';
  end if;
  return private.subject();
end $$;

create function private.audit(action_code text, clinic uuid default null)
returns void language sql set search_path='' as $$
  insert into private.audit_log(actor_id,actor_role,action,center_id,outcome)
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
select c.id,c.name,c.type,c.address,c.town_id as "townId",t.display_name as town,
  c.phone,c.hours,c.accreditation,c.is_sample as "isSample",c.verified_at as "verifiedAt",
  c.updated_at as "updatedAt",c.version,
  case when c.point_verified_at is not null then c.latitude end as latitude,
  case when c.point_verified_at is not null then c.longitude end as longitude,
  (c.type='ABTC' and c.participating and c.accepting_referrals and c.contact_checked_at is not null
   and exists(select from private.portal_accounts p where p.center_id=c.id and p.active and p.role='STAFF')) as eligible,
  jsonb_build_object('status',case when v.expires_at>statement_timestamp() then v.status else 'UNKNOWN' end,
    'reportedAt',v.reported_at,'expiresAt',v.expires_at,'isStale',coalesce(v.expires_at<=statement_timestamp(),true),
    'note',case when v.expires_at>statement_timestamp() then v.note end) as vaccine
from private.centers c join public.towns t on t.id=c.town_id
left join lateral (select * from private.vaccine_reports r where r.center_id=c.id order by r.center_version desc limit 1) v on true
where c.published and c.active and c.verified_at is not null and t.is_published and t.province='Pangasinan';

create view private.releases with (security_invoker=true) as
select i.id, i.kind, i.topic, i.guide_id as "guideId", i.is_sample as "isSample",
  v.id as "versionId",v.revision,v.locale,v.title,v.body,v.sources,v.review_date as "reviewDate",
  v.valid_through as "validThrough",v.published_at as "publishedAt"
from private.content_items i join private.content_versions v on v.item_id=i.id
where v.state='PUBLISHED' and (v.valid_through is null or v.valid_through>statement_timestamp())
  and (i.kind<>'POST' or exists (
    select from private.content_versions g where g.item_id=i.guide_id and g.locale=v.locale
      and g.state='PUBLISHED' and (g.valid_through is null or g.valid_through>statement_timestamp())
  ));

create view private.ranked with (security_invoker=true) as
select r.id, row_number() over(partition by r.center_id order by q.clinic_date,r.ticket_number) as position
from private.referrals r join private.clinic_queues q on q.id=r.queue_id where r.terminal_at is null;
grant select on private.ranked, private.directory, private.releases to rabi_runtime;

create function private.mobile_status(s text) returns text language sql immutable set search_path='' as $$
  select case s when 'NEW' then 'SENT' when 'CALLED' then 'ARRIVED' when 'SERVING' then 'ARRIVED' else s end
$$;

create function private.receipt(target uuid) returns jsonb language sql stable set search_path='' as $$
  select jsonb_build_object('referralId',r.id,'centerId',r.center_id,'centerNameAtSend',r.center_name_at_send,
    'reference',r.reference,'ticket',r.ticket,'clinicDate',q.clinic_date,'position',p.position,
    'status',private.mobile_status(r.state),'version',r.version,'updatedAt',r.updated_at,'statusAt',r.status_at,
    'isSample',r.is_sample,'milestones',(select jsonb_agg(jsonb_build_object('status',private.mobile_status(e.new_state),
     'at',e.server_time) order by e.revision) from private.queue_events e
     where e.referral_id=r.id and e.new_state not in ('CALLED','SERVING')))
  from private.referrals r join private.clinic_queues q on q.id=r.queue_id
  left join private.ranked p on p.id=r.id where r.id=target and r.owner_id=private.patient()
$$;

create function private.referral_guard() returns trigger language plpgsql set search_path='' as $$
begin
  if old.terminal_at is not null or new.version<>old.version+1 or
    (to_jsonb(new)-'{state,status_at,updated_at,terminal_at,version,ticket}'::text[])
      is distinct from (to_jsonb(old)-'{state,status_at,updated_at,terminal_at,version,ticket}'::text[])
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
create trigger immutable_snapshot before update on private.submission_snapshots for each row execute function private.immutable_row();
create trigger immutable_event before update on private.queue_events for each row execute function private.immutable_row();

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
returns private.centers language plpgsql set search_path='' as $$
declare a private.portal_accounts; c private.centers;
begin
  a:=private.portal('{STAFF}');
  if a.center_id is distinct from target then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  select * into strict c from private.centers where id=target for update;
  perform from private.portal_accounts where user_id=private.subject() and active and role='STAFF' and center_id=target for share;
  if not found then raise sqlstate 'PT403' using message='FORBIDDEN'; end if;
  return c;
end $$;

create view private.staff_rows with (security_invoker=true) as
select r.center_id, r.id as "referralId", r.reference,r.ticket,q.clinic_date as "clinicDate",
  r.ticket_number, p.position,r.state,r.version,r.updated_at as "updatedAt",r.submitted_at as "submittedAt",
  r.is_sample as "isSample",s.patient_name as "fullName",s.age_years as "ageYears",s.reported_category as "reportedCategory",
  s.confirmed_facts->>'animal' as animal,s.confirmed_facts->>'contact' as contact
from private.referrals r join private.clinic_queues q on r.queue_id=q.id
join private.submission_snapshots s on s.referral_id=r.id left join private.ranked p on p.id=r.id;
grant select on private.staff_rows to rabi_runtime;

create function private.case_projection(target uuid, clinic uuid) returns jsonb
language sql stable set search_path='' as $$
  select (to_jsonb(v)-'ticket_number') || jsonb_build_object(
    'mobile','09•••••'||right(b.mobile,4),'barangay',b.barangay,'townId',b.patient_town_id,
    'guardianName',b.guardian_name,'guardianRelationship',b.guardian_relationship,
    'reviewedText',b.reviewed_text,'confirmedFacts',b.confirmed_facts,'confirmedAt',b.confirmed_at,
    'locale',b.locale,'acceptedAt',b.accepted_at,'noticeVersion',b.notice_version,'actorRole',b.actor_role,
    'ruleVersionId',b.rule_version_id,'revision',b.revision,
    'events',(select jsonb_agg(jsonb_build_object('action',action,'at',server_time,
      'reason',reason_code,'state',new_state,'version',revision) order by revision)
      from private.queue_events e where e.referral_id=target))
  from private.staff_rows v join private.submission_snapshots b on b.referral_id=v."referralId"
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
      (id::text=work_email and exists(select from private.portal_accounts p where p.user_id=auth.users.id and p.role='STAFF')))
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
  return (select jsonb_build_object('noticeVersion',notice_version,'body',body,'language',locale,
     'purpose',purpose,'payloadVersion',payload_version,'validThrough',valid_through)
     from private.consent_notices where locale=p_locale and payload_version=p_payload_version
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
  select private.receipt(id) into v from private.referrals where owner_id=owner_uid and request_id=p_request_id;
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
declare a private.portal_accounts:=private.portal();
begin
  return to_jsonb(a) - '{verified_by,verified_at}'::text[] ||
    jsonb_build_object('clinic',(select to_jsonb(c) - '{verified_by,registry_ref}'::text[]
       from private.centers c where c.id=a.center_id));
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
  clinic private.centers; q private.clinic_queues; caps private.submission_limits;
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
  select r.id,b.payload_digest into prior from private.referrals r
    join private.submission_snapshots b on b.referral_id=r.id
    where r.owner_id=owner_uid and r.request_id=req;
  if found then
    if prior.payload_digest<>fingerprint then raise sqlstate 'PT409' using message='REQUEST_CONFLICT'; end if;
    return jsonb_build_object('created',false,'receipt',private.receipt(prior.id));
  end if;
  select * into strict caps from private.submission_limits;
  if (select count(*) from private.referrals where owner_id=owner_uid and terminal_at is null)>=caps.active_cap
    or (select count(*) from private.referrals where owner_id=owner_uid and submitted_at>clock_timestamp()-interval '1 hour')>=caps.hourly_cap then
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
  if exists(select from private.referrals where owner_id=owner_uid and incident_id=inc and terminal_at is null) then
    raise sqlstate 'PT409' using message='ACTIVE_INCIDENT';
  end if;
  if exists(select from private.submission_snapshots b join private.referrals r on b.referral_id=r.id
    where r.owner_id=owner_uid and b.summary_id=(s->>'summaryId')::uuid and
      (r.incident_id<>inc or b.revision>(s->>'revision')::integer or (b.revision=(s->>'revision')::integer
      and (b.confirmed_at<>confirmed or b.confirmed_facts<>f or b.reviewed_text<>btrim(s->>'reviewedText')
       or b.locale<>s->>'locale' or b.reported_category is distinct from (edu->>'category')
       or b.rule_version_id is distinct from (edu->>'ruleVersionId')::uuid)))) then
    raise sqlstate 'PT409' using message='SUMMARY_CONFLICT';
  end if;
  -- Serialize the counter, intake checks and queue changes on the same clinic.
  select * into clinic from private.centers where id=dest for update;
  if not found or clinic.name<>p_payload->>'centerNameAtSend'
      or not exists(select from private.directory where id=dest and eligible) then
    raise sqlstate 'PT409' using message='CENTER_UNAVAILABLE';
  end if;
  -- Publishers take the exclusive side of this transaction lock.
  if edu is not null then perform pg_advisory_xact_lock_shared(305,1); end if;
  perform private.check_education(f,edu,s->>'locale');
  ts:=clock_timestamp();
  if not exists(select from private.consent_notices where notice_version=consent->>'noticeVersion'
    and locale=consent->>'language' and payload_version=1 and retired_at is null
    and effective_at<=least(ts,agreed) and valid_through>greatest(ts,agreed)) then
    raise sqlstate 'PT409' using message='NOTICE_CHANGED';
  end if;
  day_key:=(ts at time zone 'Asia/Manila')::date;
  if exists(select from private.clinic_queues where center_id=dest and clinic_date>day_key) then
    raise sqlstate 'PT409' using message='CLOCK_CONFLICT';
  end if;
  insert into private.clinic_queues as counter(center_id,clinic_date,last_number)
    values(dest,day_key,1) on conflict(center_id,clinic_date)
    do update set last_number=counter.last_number+1 returning * into q;
  loop
    n:=n+1;
    code:='RB-'||to_char(day_key,'YYYY')||'-'||upper(left(replace(gen_random_uuid()::text,'-',''),8));
    insert into private.referrals(id,owner_id,request_id,incident_id,center_id,center_name_at_send,queue_id,
      ticket_number,reference,submitted_at,status_at,updated_at)
    values(ref_id,owner_uid,req,inc,dest,clinic.name,q.id,q.last_number,code,ts,ts,ts)
      on conflict(reference) do nothing;
    exit when found;
    if n>=5 then raise sqlstate 'PT409' using message='REFERENCE_CONFLICT'; end if;
  end loop;
  insert into private.submission_snapshots(referral_id,summary_id,revision,locale,confirmed_at,confirmed_facts,
    reviewed_text,incident_town_id,reported_category,rule_version_id,patient_name,age_years,mobile,barangay,
    patient_town_id,guardian_name,guardian_relationship,payload_version,payload_digest,notice_version,
    consent_language,consent_action,actor_role,accepted_at,recorded_at)
  values(ref_id,(s->>'summaryId')::uuid,(s->>'revision')::integer,s->>'locale',confirmed,f,
    btrim(s->>'reviewedText'),f->>'incidentTownId',edu->>'category',(edu->>'ruleVersionId')::uuid,
    btrim(pat->>'fullName'),ages,phone_value,btrim(pat->>'barangay'),pat->>'townId',
    btrim(g->>'fullName'),btrim(g->>'relationship'),1,fingerprint,consent->>'noticeVersion',
    consent->>'language',consent->>'action',consent->>'actorRole',agreed,ts);
  insert into private.queue_events(referral_id,center_id,action_id,actor_id,action,new_state,server_time,revision,action_digest)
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
  a private.portal_accounts:=private.portal('{STAFF}'); r private.referrals; e private.queue_events;
  ts timestamptz; next_state text; issue_date date; fingerprint bytea; reason text;
begin
  perform private.lock_staff_center(a.center_id);
  select * into r from private.referrals where id=p_referral_id and center_id=a.center_id for update;
  if not found then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  if p_action_id is null or p_action is null or p_evidence is null then
    raise sqlstate 'PT422' using message='INVALID_ACTION';
  end if;
  fingerprint:=sha256(convert_to(jsonb_build_array(p_referral_id,p_expected_version,p_action,p_evidence)::text,'UTF8'));
  select * into e from private.queue_events where action_id=p_action_id and actor_id=a.user_id;
  if found then
    if e.action_digest<>fingerprint then raise sqlstate 'PT409' using message='ACTION_CONFLICT'; end if;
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
  select clinic_date into issue_date from private.clinic_queues where id=r.queue_id;
  ts:=clock_timestamp();
  if p_action='ARRIVE' then
    if not private.named_fields(p_evidence,'{identityChecked,guardianChecked}','{identityChecked}')
      or p_evidence->'identityChecked' is distinct from 'true'::jsonb
      or (p_evidence ? 'guardianChecked' and jsonb_typeof(p_evidence->'guardianChecked')<>'boolean')
      or (exists(select from private.submission_snapshots where referral_id=r.id and age_years<18)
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
    status_at=case when private.mobile_status(next_state)=private.mobile_status(state) then status_at else ts end,
    terminal_at=case when next_state in ('CLOSED','NOT_CONFIRMED') then ts end
    where id=r.id;
  insert into private.queue_events(referral_id,center_id,action_id,actor_id,action,previous_state,new_state,
    server_time,revision,expected_version,reason_code,identity_checked,guardian_checked,action_digest)
    values(r.id,r.center_id,p_action_id,a.user_id,p_action,r.state,next_state,ts,r.version+1,r.version,
      reason,(p_evidence->>'identityChecked')::boolean,(p_evidence->>'guardianChecked')::boolean,fingerprint);
  if next_state in ('CLOSED','NOT_CONFIRMED') then
    update private.referrals later set version=later.version+1, updated_at=ts
    from private.clinic_queues q where later.queue_id=q.id and later.center_id=r.center_id
      and later.terminal_at is null and (q.clinic_date,later.ticket_number)>(issue_date,r.ticket_number);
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
declare a private.portal_accounts:=private.portal('{STAFF}');
begin
  perform private.audit('QUEUE_READ',a.center_id);
  return (with filtered as (
    select * from private.staff_rows where center_id=a.center_id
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
declare a private.portal_accounts:=private.portal('{STAFF}');
begin
  perform private.audit('ACTIVITY_READ',a.center_id);
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.server_time desc),'[]')
    from (select e.referral_id,e.action,e.server_time,r.ticket,r.reference,r.version
       from private.queue_events e join private.referrals r on r.id=e.referral_id
       where e.center_id=a.center_id and not exists(select from private.queue_events z
         where z.referral_id=e.referral_id and z.revision>e.revision)
       order by e.server_time desc,e.id limit 50 offset greatest(0,p_cursor)) x);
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
declare a private.portal_accounts:=private.portal('{STAFF}'); result jsonb;
begin
  result:=private.case_projection(p_referral_id,a.center_id);
  if result is null then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  perform private.audit('CASE_READ',a.center_id);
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
declare a private.portal_accounts:=private.portal('{STAFF}'); r private.referrals;
begin
  perform private.lock_staff_center(a.center_id);
  select * into r from private.referrals where id=p_referral_id and center_id=a.center_id;
  if not found then raise sqlstate 'PT404' using message='NOT_FOUND'; end if;
  perform private.check_version(r.version,p_expected_version);
  if p_purpose is null or p_purpose not in ('CONTACT','PRINT','MISMATCH')
    or (p_purpose='MISMATCH' and r.state<>'RECEIVED') then
    raise sqlstate 'PT422' using message='INVALID_PURPOSE';
  end if;
  perform private.audit(p_purpose,a.center_id);
  if p_purpose='MISMATCH' then return jsonb_build_object('state',r.state); end if;
  if p_purpose='CONTACT' then return (select jsonb_build_object('mobile',mobile)
    from private.submission_snapshots where referral_id=r.id); end if;
  return private.case_projection(r.id,a.center_id)-'{events,mobile,barangay,townId}'::text[];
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
declare c private.centers:=private.lock_staff_center(p_center_id);
begin
  perform private.check_version(c.version,p_expected_version);
  if p_phone is null and p_hours is null then raise sqlstate 'PT422' using message='EMPTY_EDIT'; end if;
  perform private.validate_hours(p_hours);
  update private.centers set phone=coalesce(btrim(p_phone),phone),hours=coalesce(p_hours,hours),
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
declare c private.centers:=private.lock_staff_center(p_center_id); ts timestamptz:=clock_timestamp();
begin
  perform private.check_version(c.version,p_expected_version);
  if p_note='SUPPLY_CONFIRMED' and p_status<>'AVAILABLE' then
    raise sqlstate 'PT422' using message='INVALID_REPORT';
  end if;
  update private.centers set version=version+1,updated_at=ts where id=c.id;
  insert into private.vaccine_reports(center_id,status,note,reported_by,reported_at,expires_at,center_version)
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
declare target uuid:=private.verified_account(p_email); old_account private.portal_accounts; c private.centers;
begin
  perform pg_advisory_xact_lock(hashtextextended(target::text,1));
  select * into old_account from private.portal_accounts where user_id=target;
  if old_account.role in ('HEALTH_OFFICE','ADMIN') or p_active is null or
    (old_account.active and old_account.center_id<>p_center_id) then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  perform private.check_version(coalesce(old_account.version,0),p_expected_version);
  perform from private.centers where id in (p_center_id,old_account.center_id) order by id for update;
  select * into c from private.centers where id=p_center_id;
  if not found or c.type<>'ABTC' or (p_active and (c.verified_at is null or not c.active))
    or (not p_active and (old_account.user_id is null or old_account.center_id<>p_center_id)) then
    raise sqlstate 'PT422' using message='INVALID_ASSIGNMENT';
  end if;
  insert into private.portal_accounts as accounts(user_id,display_name,role,center_id,active,verified_by)
    values(target,btrim(p_name),'STAFF',c.id,p_active,private.subject())
    on conflict(user_id) do update set display_name=excluded.display_name,center_id=excluded.center_id,
    active=p_active,verified_by=private.subject(),verified_at=now(),updated_at=now(),version=accounts.version+1
    where accounts.role='STAFF' and accounts.version=p_expected_version;
  if not found then raise sqlstate 'PT412' using message='STALE_VERSION'; end if;
  update private.centers set version=version+1,updated_at=clock_timestamp(),
    accepting_referrals=accepting_referrals and exists(select from private.portal_accounts
        where role='STAFF' and center_id=c.id and active) where id=c.id;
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
    from (select user_id,display_name,center_id,active,version,verified_at,role
      from private.portal_accounts where role='STAFF' order by display_name,user_id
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
    from (select c.*,d.vaccine,coalesce(d.eligible,false) as eligible,
      (select count(*) from private.portal_accounts a where a.center_id=c.id and a.active) as staff_count
      from private.centers c left join private.directory d on d.id=c.id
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
declare c private.centers; target uuid;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform private.validate_hours(p_hours);
  if not exists(select from public.towns where id=p_town_id) then
    raise sqlstate 'PT422' using message='INVALID_TOWN';
  end if;
  if p_center_id is null then
    perform private.check_version(0,p_expected_version);
    insert into private.centers(name,type,town_id,address,phone,hours,accreditation,registry_ref,latitude,longitude)
      values(btrim(p_name),p_type,p_town_id,btrim(p_address),btrim(p_phone),p_hours,
        p_accreditation,p_registry_ref,p_latitude,p_longitude) returning id into target;
  else
    select * into c from private.centers where id=p_center_id for update;
    perform private.check_version(c.version,p_expected_version);
    if c.type<>p_type or (c.registry_ref is not null and c.registry_ref is distinct from p_registry_ref) then
      raise sqlstate 'PT409' using message='IDENTITY_LOCKED';
    end if;
    update private.centers set name=btrim(p_name),town_id=p_town_id,address=btrim(p_address),
      phone=btrim(p_phone),hours=p_hours,accreditation=p_accreditation,registry_ref=p_registry_ref,
      latitude=p_latitude,longitude=p_longitude,point_verified_at=null,verified_by=null,verified_at=null,
      contact_checked_at=null,accepting_referrals=false,published=false,updated_at=clock_timestamp(),version=version+1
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
declare c private.centers; ts timestamptz:=clock_timestamp();
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.centers where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  update private.centers set verified_at=ts,verified_by=private.subject(),point_verified_at=case when latitude is not null then ts end,
    contact_checked_at=case when phone is not null and hours is not null then ts end,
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
declare c private.centers; staffed boolean;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.centers where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  staffed:=exists(select from private.portal_accounts where center_id=c.id and active and role='STAFF');
  if p_accepting and not staffed then raise sqlstate 'PT409' using message='STAFF_REQUIRED'; end if;
  if ((c.published and not p_published) or (c.active and not p_active)) and
    (staffed or exists(select from private.referrals where center_id=c.id and terminal_at is null)) then
    raise sqlstate 'PT409' using message='CENTER_IN_USE';
  end if;
  update private.centers set active=p_active,published=p_published,participating=p_participating,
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
  select role into actor from private.portal_accounts
    where user_id=private.subject() and active and role in ('ADMIN','HEALTH_OFFICE');
  if not found or (private.anonymous_flag()) is distinct from 'false' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  insert into private.audit_log(actor_id,actor_role,action) values(private.subject(),actor,'REPORT_READ');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.center_id,x.status),'[]')
    from (select r.center_id,q.clinic_date,case when r.state='CALLED' then 'SERVING' else r.state end as status,
        count(*) as count from private.referrals r join private.clinic_queues q on q.id=r.queue_id
        where q.clinic_date=p_day and (p_center_id is null or r.center_id=p_center_id)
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
    from (select actor_role,action,center_id,occurred_at,outcome from private.audit_log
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
    from (select v.*,i.kind,i.topic,i.guide_id,i.is_sample,i.version as item_version
       from private.content_versions v join private.content_items i on i.id=v.item_id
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
declare item private.content_items; rev uuid; label text:=btrim(p_title);
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  if p_item_id is null then
    perform private.check_version(0,p_expected_version);
    if p_kind='POST' and not exists(select from private.content_items where id=p_guide_id and kind='GUIDE' and topic=p_topic) then
      raise sqlstate 'PT422' using message='INVALID_GUIDE';
    end if;
    insert into private.content_items(kind,topic,guide_id)
      values(p_kind,p_topic,p_guide_id) returning * into item;
  else
    select * into item from private.content_items where id=p_item_id for update;
    perform private.check_version(item.version,p_expected_version);
    if (item.kind,item.topic,item.guide_id) is distinct from (p_kind,p_topic,p_guide_id)
       or (item.is_sample and label not like 'SAMPLE %') then
      raise sqlstate 'PT422' using message='INVALID_CONTENT';
    end if;
    update private.content_items set version=version+1,updated_at=clock_timestamp()
      where id=item.id returning * into item;
  end if;
  insert into private.content_versions(item_id,revision,locale,title,body,sources,edited_by)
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
declare v private.content_versions; item private.content_items; ts timestamptz;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform pg_advisory_xact_lock(305,1);
  select * into item from private.content_items where id=(select item_id from private.content_versions where id=p_version_id) for update;
  perform private.check_version(item.version,p_item_version);
  select * into v from private.content_versions where id=p_version_id for update;
  perform private.check_version(v.version,p_expected_version);
  ts:=clock_timestamp();
  if v.state<>'DRAFT' or v.title ilike '%PLACEHOLDER%' or v.body::text ilike '%PLACEHOLDER%'
    or p_review_date>(ts at time zone 'Asia/Manila')::date
    or coalesce(btrim(p_reviewer_name),'')='' or p_review_date is null
    or (upper(btrim(p_reviewer_name))='PENDING CLINICAL REVIEW'
        and (not item.is_sample or v.title not like 'SAMPLE %PENDING CLINICAL REVIEW%'))
    or exists(select from jsonb_array_elements(v.sources) source
         where not private.require_text(source,'{title,url,section}') or source->>'url' !~ '^https://[^ ]+$')
    or (item.kind='GUIDE' and (jsonb_typeof(v.body->'items') is distinct from 'array' or v.body->'items'='[]'::jsonb))
    or (item.kind='RULE_SET' and (jsonb_typeof(v.body->'rules') is distinct from 'array' or v.body->'rules'='[]'::jsonb))
    or (item.kind='POST' and (not private.require_text(v.body,'{text}') or not exists(
      select from private.releases where id=item.guide_id and locale=v.locale))) then
    raise sqlstate 'PT422' using message='INVALID_RELEASE';
  end if;
  update private.content_versions set state='ARCHIVED',withdrawn_at=ts,updated_at=ts,version=version+1
    where item_id=item.id and locale=v.locale and state='PUBLISHED';
  update private.content_versions set state='PUBLISHED',published_at=ts,updated_at=ts,version=version+1,
    reviewer_name=btrim(p_reviewer_name),review_date=p_review_date,valid_through=p_valid_through
    where id=v.id;
  update private.content_items set version=version+1,updated_at=ts where id=item.id;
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
declare v private.content_versions; item private.content_items;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  perform pg_advisory_xact_lock(305,1);
  select * into item from private.content_items where id=(select item_id from private.content_versions where id=p_version_id) for update;
  perform private.check_version(item.version,p_item_version);
  select * into v from private.content_versions where id=p_version_id for update;
  perform private.check_version(v.version,p_expected_version);
  if v.state='ARCHIVED' then raise sqlstate 'PT409' using message='ALREADY_ARCHIVED'; end if;
  update private.content_versions set state='ARCHIVED',withdrawn_at=clock_timestamp(),updated_at=clock_timestamp(),
    version=version+1 where id=v.id;
  update private.content_items set version=version+1,updated_at=clock_timestamp() where id=item.id;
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
