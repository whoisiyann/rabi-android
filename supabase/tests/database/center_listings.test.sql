-- Local only. All synthetic changes roll back.
begin;
create extension if not exists pgtap with schema extensions;
set local search_path=public,extensions;
select plan(21);

select ok((select relrowsecurity from pg_class where oid='private.center_listings'::regclass),
  'listing storage uses RLS');
select ok(has_table_privilege('rabi_runtime','private.center_listings','select')
  and not has_table_privilege('rabi_runtime','private.center_listings','insert,update,delete'),
  'runtime can only read listings');
select is((select count(*) from private.center_listings where source_date='2026-09-30'),
  53::bigint,'all original PhilHealth entries are represented');

select ok(exists(select from private.center_listings where id = 'ph-46'
  and latitude = 16.0368299 and longitude = 120.3472826),
  'Villaflor uses the mapped hospital gate');

select is((select count(*) from private.center_listings
  where (id, latitude, longitude) in (('ph-100', 15.8425471, 120.2600525),
    ('ph-111', 16.2678352, 119.8789296)) and clinic_id is null and is_published),
  2::bigint, 'Aguilar and Bolinao keep distinct public facility points');

-- Exercise the public paging contract without assuming a fixed total.
create temporary view all_listings as
with recursive pages(payload) as (
  select public.list_centers()
  union all
  select public.list_centers(p_cursor => (payload->>'nextCursor')::integer)
  from pages where payload->>'nextCursor' is not null
)
select jsonb_array_elements(payload->'items') as item from pages;
select is((select count(*) from all_listings),
  (select count(*) from private.center_listings),'paging includes the full research load');
select is((select count(distinct item->>'id') from all_listings),
  (select count(*) from all_listings),'no duplicate IDs across pages');
select ok((select bool_and(item @> '{"listingStatus":"LISTED","eligible":false,
    "vaccine":null,"verifiedAt":null,"accreditation":null,"hours":{}}'
    and item->>'sourceName' <> '' and item->>'sourceUrl' like 'https://%'
    and item->>'checkedOn' is not null and not item ? 'clinic_id') from all_listings),
  'listings carry evidence and never claim verification, intake, accreditation or supply');
select is(public.list_centers(p_eligible_only => true)->'items','[]'::jsonb,
  'research alone cannot create a referral destination');

insert into private.center_listings
  (id,name,type,town_id,address,hours_text,schedule,latitude,longitude,source_name,source_url,
   checked_on,expiry,is_published)
values
  ('test-abc','Example clinic','PRIVATE_ABC','0105501000','Brgy. Synthetic','Mon AM','By appointment',
   16,120,'Example','https://example.org/test','2026-01-01','2025-12-31',true),
  ('test-hidden','Hidden example','RHU','0105501000',null,null,null,null,null,
   'Example','https://example.org/test','2026-01-01',null,false),
  ('test-rhu','Example RHU','RHU','0105501000',null,null,null,null,null,
   'Example','https://example.org/test','2026-01-01',null,true);
select throws_ok($$update private.center_listings set latitude=16 where id='test-rhu'$$,
  '23514',null,'a pin needs both coordinates');
select throws_ok($$update private.center_listings set name='EXAMPLE CLINIC' where id='test-rhu'$$,
  '23505',null,'duplicate names in one town are rejected');

set local role anon;
select throws_ok('select * from private.center_listings','42501',null,'no anonymous table reads');
select is(public.list_centers()->>'nextCursor','50','public first page includes a cursor');
select ok(public.list_centers('0105501000','PRIVATE_ABC','synthetic')->'items' @>
  '[{"id":"test-abc","hoursText":"Mon AM","schedule":"By appointment",
     "latitude":16,"longitude":120,"expiry":"2025-12-31","accreditation":null}]'::jsonb,
  'search works across addresses, town and type, returning sourced hours and pin');
select is(public.list_centers(p_search => 'Hidden example')->'items','[]'::jsonb,
  'unpublished listings are excluded');
reset role;
set local role authenticated;
select throws_ok('update private.center_listings set is_published=true','42501',null,
  'no authenticated writes');
select ok(public.list_centers(p_search => 'example rhu')->'items' @>
  '[{"id":"test-rhu","latitude":null,"longitude":null,"address":null,"phone":null}]'::jsonb,
  'unknown contact and location fields stay null');
reset role;

update public.towns set is_published=false where id='0105501000';
select is(public.list_centers(p_search => 'example')->'items','[]'::jsonb,
  'hidden towns stay hidden');
update public.towns set is_published=true where id='0105501000';

-- Simulate an independently approved clinic and a matched historical alias.
insert into auth.users(id) values ('99880000-0000-4000-8000-000000000001');
insert into private.clinics
  (id,name,clinic_type,town_id,address,registry_number,verified_by,verified_at,is_active,is_published)
values
  ('99880000-0000-4000-8000-000000000002','EXAMPLE RHU','RHU','0105501000','Test','test-code',
   '99880000-0000-4000-8000-000000000001',now(),true,true);
select is(jsonb_array_length(public.list_centers(p_search => 'example RHU')->'items'),1,
  'verified clinic replaces a matching name in the same town');
select is(public.list_centers(p_search => 'example RHU')#>>'{items,0,listingStatus}','VERIFIED',
  'only the approved clinic carries verified status');
update private.center_listings set clinic_id='99880000-0000-4000-8000-000000000002' where id='test-abc';
select is(public.list_centers(p_search => 'example clinic')->'items','[]'::jsonb,
  'operator match suppresses an alias even if the name differs');

select * from finish();
rollback;
