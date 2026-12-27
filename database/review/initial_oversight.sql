-- First-time setup by the database operator only. Leave this file unchanged in source control.
-- In a private copy, fill the six NULL values from the signed appointment and Auth dashboard.
-- Do not enter credentials. Use a distinct, confirmed verifier who has checked the appointment.
-- Applies one initial appointment per role. Use manage_staff for clinic assignments.
do $appointment$
declare
  account_id uuid := null;
  confirmed_email text := null;
  app_role text := null;
  full_name text := null;
  office_name text := null;
  verifier_id uuid := null;
begin
  if account_id is null or verifier_id is null or account_id=verifier_id
     or nullif(btrim(confirmed_email),'') is null
     or coalesce(app_role,'') not in ('ADMIN','HEALTH_OFFICE')
     or nullif(btrim(full_name),'') is null or nullif(btrim(office_name),'') is null then
    raise exception 'Missing or invalid appointment details';
  end if;
  lock table private.staff_accounts in share row exclusive mode;
  if exists(select from private.staff_accounts where role=app_role or user_id=account_id) then
    raise exception 'Initial appointment only. Review existing role holders and account';
  end if;
  perform 1 from auth.users where id in (account_id,verifier_id) order by id for share;
  if not private.verified_worker(account_id) or not private.verified_worker(verifier_id)
     or not exists(select from auth.users where id=account_id and lower(email)=lower(btrim(confirmed_email))) then
    raise exception 'Verify both identities and the appointee email in Auth';
  end if;
  insert into private.staff_accounts(user_id,display_name,role,office,verified_by)
  values(account_id,btrim(full_name),app_role,btrim(office_name),verifier_id);
end
$appointment$;
