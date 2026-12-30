-- Run locally with supabase test db. The settings checks always roll back.
begin;
create extension if not exists pgtap with schema extensions;
set local search_path=public,extensions;
select plan(10);

select is((select count(*) from private.referral_limits
  where single_row and max_per_hour>0 and max_active_referrals>0),
  1::bigint,'one usable settings row for submit_referral');
select throws_ok('insert into private.referral_limits(max_per_hour,max_active_referrals) values (5,3)',
  '23505',null,'no second settings row with the default key');
select throws_ok('insert into private.referral_limits values (false,5,3)',
  '23514',null,'false cannot create a second settings row');
select throws_ok('update private.referral_limits set max_per_hour=0',
  '23514',null,'hourly cap must be positive');
select throws_ok('update private.referral_limits set max_active_referrals=0',
  '23514',null,'active cap must be positive');

-- Keep the referenced and referencing columns in constraint order.
create temporary view app_fks as
select c.conrelid as child, c.confrelid as parent, c.convalidated as valid,
       c.condeferrable and c.condeferred as deferred,
       array(select a.attname::text from unnest(c.conkey) with ordinality k(num,pos)
             join pg_attribute a on a.attrelid=c.conrelid and a.attnum=k.num order by k.pos) as child_fields,
       array(select a.attname::text from unnest(c.confkey) with ordinality k(num,pos)
             join pg_attribute a on a.attrelid=c.confrelid and a.attnum=k.num order by k.pos) as parent_fields
from pg_constraint c
where c.contype='f' and c.connamespace in ('public'::regnamespace,'private'::regnamespace);

select is((select count(*) from app_fks),27::bigint,'24 original foreign keys and 3 listing relationships');
select ok((select bool_and(valid) from app_fks),'all ERD foreign keys are validated');
select ok(exists(select from app_fks
  where child='private.referrals'::regclass and parent='private.referral_details'::regclass
    and child_fields='{id}' and parent_fields='{referral_id}' and deferred)
  and exists(select from app_fks
  where child='private.referral_details'::regclass and parent='private.referrals'::regclass
    and child_fields='{referral_id}' and parent_fields='{id}' and not deferred),
  'a referral and its details require each other at commit');
select ok(exists(select from app_fks
  where child='private.referrals'::regclass and parent='private.daily_queues'::regclass
    and child_fields='{queue_id,clinic_id}' and parent_fields='{id,clinic_id}')
  and exists(select from app_fks
  where child='private.queue_history'::regclass and parent='private.referrals'::regclass
    and child_fields='{referral_id,clinic_id}' and parent_fields='{id,clinic_id}'),
  'the ticket and its history must stay at the same clinic');
select ok(exists(select from app_fks
  where child='private.referral_details'::regclass and parent='private.consent_notices'::regclass
    and child_fields='{notice_version,consent_language,payload_version}'
    and parent_fields='{notice_version,language_code,payload_version}'),
  'the consent reference identifies the exact notice, language and payload version');
select * from finish();
rollback;
