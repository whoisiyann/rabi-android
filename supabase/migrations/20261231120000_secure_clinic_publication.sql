-- The hosted automatic RLS event trigger runs as its owner. Clients never invoke it.
do $$
begin
  if exists (select from pg_catalog.pg_proc p
      where p.oid = to_regprocedure('public.rls_auto_enable()')
        and p.prorettype = 'pg_catalog.event_trigger'::regtype) then
    revoke execute on function public.rls_auto_enable() from public, anon, authenticated;
  end if;
end $$;

-- Match the directory's normalized identity under concurrent admin edits.
create unique index clinics_town_identity on private.clinics (town_id, lower(btrim(name)));
create index center_listings_clinic_id on private.center_listings (clinic_id) where clinic_id is not null;
alter table private.vaccine_reports add constraint report_max_age
  check (expires_at <= reported_at + interval '24 hours');

-- save_center clears verification and publication. Apply the same active-use rule
-- as set_center_access, including when a clinic has an open referral.
create function private.guard_clinic_publication() returns trigger
language plpgsql security invoker set search_path = '' as $$
begin
  if exists (select from private.staff_accounts where clinic_id=old.id and is_active)
    or exists (select from private.referrals where clinic_id=old.id and ended_at is null) then
    raise sqlstate 'PT409' using message='CENTER_IN_USE';
  end if;
  return new;
end $$;
revoke all on function private.guard_clinic_publication() from public, anon, authenticated;
create trigger guard_clinic_publication before update on private.clinics
for each row when ((old.is_published and not new.is_published) or
  (old.verified_at is not null and new.verified_at is null) or (old.is_active and not new.is_active))
execute function private.guard_clinic_publication();

-- Preserve the provenance of an exact listing after publication, including if
-- the clinic is renamed or withdrawn later. Never attach a staff account here.
create function private.link_published_listing() returns trigger
language plpgsql security definer set search_path = '' as $$
begin
  update private.center_listings
     set clinic_id = new.id, updated_at = statement_timestamp(), version = version + 1
   where clinic_id is null and is_published and town_id = new.town_id
     and type = new.clinic_type and lower(btrim(name)) = lower(btrim(new.name));
  return new;
end $$;
revoke all on function private.link_published_listing() from public, anon, authenticated;
create trigger link_published_listing
after insert or update of is_published, is_active on private.clinics
for each row when (new.is_published and new.is_active and new.verified_at is not null)
execute function private.link_published_listing();

-- Keep the existing invoker wrapper, grants and version check. Only published
-- clinics can submit statuses that patients can actually see.
CREATE OR REPLACE FUNCTION internal.staff_report_vaccine(p_center_id uuid, p_expected_version integer, p_status text, p_note text DEFAULT NULL::text)
 RETURNS jsonb
 LANGUAGE plpgsql
 SECURITY DEFINER
 SET search_path TO ''
AS $function$
declare c private.clinics:=private.lock_staff_center(p_center_id); ts timestamptz:=clock_timestamp();
begin
  perform private.check_version(c.version,p_expected_version);
  if c.clinic_type <> 'ABTC' or not c.is_active or not c.is_published or c.verified_at is null then
    raise sqlstate 'PT409' using message='CENTER_UNAVAILABLE';
  end if;
  update private.clinics set version=version+1,updated_at=ts where id=c.id;
  insert into private.vaccine_reports(clinic_id,status,note,reported_by,reported_at,expires_at,clinic_version)
    values(c.id,p_status,p_note,private.subject(),ts,ts+interval '24 hours',c.version+1);
  perform private.audit('REPORT_VACCINE',c.id);
  return jsonb_build_object('version',c.version+1,'reportedAt',ts,'expiresAt',ts+interval '24 hours');
exception when check_violation or not_null_violation then raise sqlstate 'PT422' using message='INVALID_REPORT';
end;
$function$;

notify pgrst, 'reload schema';
