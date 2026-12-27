-- A notice operator may retire a notice while a submission is in progress.
-- This trigger locks only the matched row, without granting runtime UPDATE
-- permission on any notice. It cannot be invoked as a client RPC.
create function private.guard_snapshot_insert() returns trigger
language plpgsql security definer set search_path='' as $$
declare
  notice private.consent_notices;
  facts jsonb:=new.confirmed_facts;
  site text:=facts->'affectedAreas'->>0;
begin
  if tg_relid<>'private.submission_snapshots'::regclass or tg_op<>'INSERT' then
    raise sqlstate 'PT403' using message='FORBIDDEN';
  end if;
  if new.reported_category is not null and (
    jsonb_array_length(facts->'affectedAreas')<>1 or site='UNKNOWN'
    or ((site in ('EYES','NOSE','MOUTH','OTHER_MUCOSA')) is distinct from
          coalesce(facts->>'skin'='MUCOSAL',false))
  ) then
    raise sqlstate 'PT422' using message='INVALID_EDUCATIONAL_RESULT';
  end if;
  select * into notice from private.consent_notices
    where notice_version=new.notice_version and locale=new.consent_language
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
create trigger validate_snapshot before insert on private.submission_snapshots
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
