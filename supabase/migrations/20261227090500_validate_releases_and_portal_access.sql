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
returns private.portal_accounts language plpgsql stable set search_path='' as $$
declare a private.portal_accounts;
begin
  select * into a from private.portal_accounts where user_id=private.subject() and active and role=any(allowed);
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
  select role into actor from private.portal_accounts
    where user_id=private.subject() and active and role in ('ADMIN','HEALTH_OFFICE');
  if not found or (private.anonymous_flag()) is distinct from 'false'
    or not private.verified_worker(private.subject()) then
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

create or replace view private.directory with (security_invoker=true) as
select c.id,c.name,c.type,c.address,c.town_id as "townId",t.display_name as town,
  c.phone,c.hours,c.accreditation,c.is_sample as "isSample",c.verified_at as "verifiedAt",
  c.updated_at as "updatedAt",c.version,
  case when c.point_verified_at is not null then c.latitude end as latitude,
  case when c.point_verified_at is not null then c.longitude end as longitude,
  (c.type='ABTC' and c.participating and c.accepting_referrals and c.contact_checked_at is not null
   and exists(select from private.portal_accounts p where p.center_id=c.id and p.active and p.role='STAFF'
     and private.verified_worker(p.user_id))) as eligible,
  jsonb_build_object('status',case when v.expires_at>statement_timestamp() then v.status else 'UNKNOWN' end,
    'reportedAt',v.reported_at,'expiresAt',v.expires_at,'isStale',coalesce(v.expires_at<=statement_timestamp(),true),
    'note',case when v.expires_at>statement_timestamp() then v.note end) as vaccine
from private.centers c join public.towns t on t.id=c.town_id
left join lateral (select * from private.vaccine_reports r where r.center_id=c.id order by r.center_version desc limit 1) v on true
where c.published and c.active and c.verified_at is not null and t.is_published and t.province='Pangasinan';

create or replace function internal.manage_staff(p_email text, p_name text, p_center_id uuid, p_active boolean, p_expected_version integer)
returns jsonb language plpgsql security definer set search_path='' as $$
declare target uuid; old_account private.portal_accounts; c private.centers;
begin
  perform private.portal('{ADMIN}');
  -- Disabling uses the current assignment, even when Auth has already banned
  -- the account. A new assignment or reinstatement always needs full verification.
  if p_active is false then
    select user_id into target from private.portal_accounts
      where role='STAFF' and user_id::text=lower(btrim(p_email));
  end if;
  if target is null then target:=private.verified_account(p_email); end if;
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
        where role='STAFF' and center_id=c.id and active and private.verified_worker(user_id)) where id=c.id;
  perform private.audit('MANAGE_STAFF',c.id);
  return jsonb_build_object('userId',target,'version',p_expected_version+1,'centerVersion',c.version+1);
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_ACCOUNT';
end;
$$;

create or replace function internal.set_center_access(p_center_id uuid, p_expected_version integer, p_active boolean, p_published boolean,
  p_participating boolean, p_accepting boolean)
returns jsonb language plpgsql security definer set search_path='' as $$
declare c private.centers; staffed boolean;
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  select * into c from private.centers where id=p_center_id for update;
  perform private.check_version(c.version,p_expected_version);
  staffed:=exists(select from private.portal_accounts where center_id=c.id and active and role='STAFF');
  if p_accepting and not exists(select from private.portal_accounts
      where center_id=c.id and active and role='STAFF' and private.verified_worker(user_id)) then raise sqlstate 'PT409' using message='STAFF_REQUIRED'; end if;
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

create or replace function internal.directory_admin(p_cursor integer default 0)
returns jsonb language plpgsql security definer set search_path='' as $$
begin
  perform private.portal('{ADMIN,HEALTH_OFFICE}');
  return (select coalesce(jsonb_agg(to_jsonb(x) order by x.name,x.id),'[]')
    from (select c.*,d.vaccine,coalesce(d.eligible,false) as eligible,
      (select count(*) from private.portal_accounts a where a.center_id=c.id and a.active
        and private.verified_worker(a.user_id)) as staff_count
      from private.centers c left join private.directory d on d.id=c.id
      order by c.name,c.id limit 50 offset greatest(p_cursor,0)) x);
end;
$$;

-- A report may omit the note. If present it must agree with its public status.
alter table private.vaccine_reports add constraint vaccine_note_matches_status check (
  note is null or (status,note) in (('AVAILABLE','SUPPLY_CONFIRMED'),('LIMITED','CALL_FIRST'),
    ('OUT_OF_STOCK','CHECK_ALTERNATIVES'),('UNKNOWN','NO_CURRENT_REPORT'))
);

-- This field mirrors the fact for the town foreign key.
alter table private.submission_snapshots add constraint incident_town_matches_facts
  check (incident_town_id is not distinct from (confirmed_facts->>'incidentTownId'));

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
  select kind into strict item_kind from private.content_items where id=new.item_id;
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
