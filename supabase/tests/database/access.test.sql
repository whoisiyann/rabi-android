-- Run with supabase test db on a local database with migrations applied.
begin;
create extension if not exists pgtap with schema extensions;
set local search_path=public,extensions;
select plan(20);

select is((select count(*) from pg_tables where schemaname='private' and rowsecurity),14::bigint,'RLS on private storage');
select ok((select relrowsecurity from pg_class where oid='public.towns'::regclass),'RLS on towns');
select is((select count(*) from pg_tables cross join (values ('anon'),('authenticated')) as u(role_name)
 where schemaname='private' and has_table_privilege(role_name::name,('private.'||tablename)::regclass,
 'SELECT,INSERT,UPDATE,DELETE,TRUNCATE')),0::bigint,'no raw client access');
select ok(not has_schema_privilege('authenticated','private','usage'),'private schema inaccessible');
select ok(not has_column_privilege('rabi_counts','private.referral_details','incident_summary','select')
 and not has_column_privilege('rabi_counts','private.referrals','submitted_by','select'),'count owner cannot read narrative or owner');
select ok(not has_table_privilege('rabi_runtime','private.referral_details','update,delete')
 and not has_column_privilege('rabi_runtime','private.referrals','ticket_number','update'),'runtime cannot edit snapshot or ticket');
select is((select count(*) from pg_proc where pronamespace in ('internal'::regnamespace,'private'::regnamespace)
 and prosecdef and not coalesce(proconfig @> array['search_path=""'],false)),0::bigint,'all definers pin an empty path');
select is((select count(*) from pg_proc a join pg_proc b using(proname)
 where a.pronamespace='internal'::regnamespace and b.pronamespace='public'::regnamespace
 and a.prosecdef and not b.prosecdef and a.proargtypes=b.proargtypes),30::bigint,'typed invoker wrappers');
select is((select count(*) from pg_class where relnamespace='private'::regnamespace and relkind='v'
 and reloptions @> array['security_invoker=true']),4::bigint,'invoker views');
select ok(not has_function_privilege('anon','public.submit_referral(jsonb)','execute')
 and not has_function_privilege('authenticated','private.case_projection(uuid,uuid)','execute'),'no bypass grants');
select is((select count(*) from private.provider_listings),53::bigint,'PhilHealth listings');
select is((select count(distinct town_id) from private.provider_listings),35::bigint,'provider towns');
select is((select count(*) from private.clinics),0::bigint,'no clinic is enabled by research');
select is((select count(*) from private.referrals),0::bigint,'no fabricated referrals');
select is((select count(*) from information_schema.columns where table_schema='private' and column_name='is_sample'),0::bigint,'no fixture flags');
select ok(not has_table_privilege('rabi_runtime','private.provider_listings','select'),'raw directory evidence stays private');
set local role anon;
select is((select count(*) from (select id,display_name from public.towns) t),48::bigint,'Android town query');
select throws_ok('select is_published from public.towns','42501',null,'hidden columns stay hidden');
reset role;
set local role authenticated;
select throws_ok('update private.portal_accounts set role=''ADMIN''','42501',null,'no direct role change');
select throws_ok('select reviewed_text from private.submission_snapshots','42501',null,'no case access from raw tables');
reset role;
select * from finish();
rollback;
