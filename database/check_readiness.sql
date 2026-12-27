-- Operator-only inventory. Counts are necessary checks, never legal or clinical approval.
-- Run with the SQL Editor's postgres role. No patient identifiers or record contents.
with workers as (
  -- Mirror private.verified_worker for SQL readers without EXECUTE on private helpers.
  select p.role,p.clinic_id from private.staff_accounts p join auth.users u on u.id=p.user_id
  where p.is_active and not u.is_anonymous and u.deleted_at is null
    and u.email_confirmed_at is not null
    and (u.banned_until is null or u.banned_until<=statement_timestamp())
), listed as (
  -- Match private.directory. Never grant the operator reader extra function access.
  select c.clinic_type, c.clinic_type='ABTC' and c.is_participating and c.accepting_referrals
    and c.contact_checked_at is not null
    and exists(select from workers w where w.role='STAFF' and w.clinic_id=c.id) as eligible
  from private.clinics c join public.towns t on t.id=c.town_id
  where c.is_published and c.is_active and c.verified_at is not null
    and t.is_published and t.province='Pangasinan'
), approved_text as (
  select n.language_code from private.consent_notices n
  where n.payload_version=1 and n.retired_at is null
    and n.effective_at<=statement_timestamp() and n.valid_through>statement_timestamp()
    and n.approved_by !~* '^(sample|draft|pending)'
    and n.notice_version !~* '^(sample|draft|pending)'
    and n.body !~* '^(sample|draft|pending)'
), releases as (
  select r.kind as content_type,r.topic,r.locale as language_code from private.releases r
  join private.content_versions v on v.id=r."versionId"
  where v.reviewer_name !~* '^(sample|draft|pending)'
    and r.title !~* '^(sample|draft|pending)'
), checks(item,found,needed) as (
  values
    -- single_row allows at most one row. submit_referral needs exactly one.
    ('Valid app-wide referral limits', (select count(*) from private.referral_limits
      where single_row and max_per_hour>0 and max_active_referrals>0),1),
    ('Published Pangasinan towns', (select count(*) from public.towns where is_published and province='Pangasinan'),48),
    ('Active Admin', (select count(*) from workers where role='ADMIN'),1),
    ('Active Health Office', (select count(*) from workers where role='HEALTH_OFFICE'),1),
    ('Active Staff', (select count(*) from workers where role='STAFF'),1),
    ('Eligible ABTCs with assigned Staff', (select count(*) from listed where eligible),1),
    ('Listed RHUs', (select count(*) from listed where clinic_type='RHU'),1),
    ('Sharing notices in en and fil', (select count(distinct language_code) from approved_text),2),
    ('Wound care guides in en and fil', (select count(distinct language_code) from releases where content_type='GUIDE' and topic='WOUND_CARE'),2),
    ('Exposure checker in en and fil', (select count(distinct language_code) from releases where content_type='RULE_SET' and topic='EXPOSURE'),2),
    ('Provider reference entries', (select count(*) from private.provider_listings),53)
)
select item,found,needed,found>=needed as meets_count from checks order by item;
