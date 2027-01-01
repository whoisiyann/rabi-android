-- Role changes are simulated only inside this rolled-back local test.
begin;
create extension if not exists pgtap with schema extensions;
set local search_path=public,extensions;
select no_plan();

insert into auth.users(id,email,email_confirmed_at,is_anonymous) values
 ('cac00000-0000-4000-8000-000000000001','test-admin@example.com',now(),false),
 ('cac00000-0000-4000-8000-000000000002','test-staff@example.com',now(),false);
insert into private.staff_accounts(user_id,role,display_name,is_active)
values ('cac00000-0000-4000-8000-000000000001','ADMIN','Test admin',true);
insert into private.center_listings(id,name,type,town_id,address,source_name,source_url,checked_on,is_published)
values ('test-portal','Test Portal ABTC','ABTC','0105506000','Test street','Example','https://example.org/test',current_date,true);

set local role authenticated;
set local request.jwt.claims = '{"sub":"cac00000-0000-4000-8000-000000000001","is_anonymous":false}';
select is(public.my_portal()->>'role','ADMIN','confirmed admin can sign in');
select set_config('test.clinic',public.save_center(null,0,'Test Portal ABTC','ABTC','0105506000',
 'Test street','0750000000',null,'Test only','TEST-REG')->>'id',true);
select throws_ok($$select public.save_center(null,0,' TEST PORTAL ABTC ','ABTC','0105506000',
 'Another street',null,null,'Test only','TEST-REG2')$$,'PT409','DUPLICATE_CENTER','prevent parallel duplicates');
select is(public.list_centers(p_search=>'Test Portal')#>>'{items,0,listingStatus}','LISTED','a draft is not public');
select public.verify_center(current_setting('test.clinic')::uuid,1);
select public.set_center_access(current_setting('test.clinic')::uuid,2,true,true,false,false);
select public.manage_staff('test-staff@example.com','Test staff',current_setting('test.clinic')::uuid,true,0);
select throws_ok($$select public.save_center(current_setting('test.clinic')::uuid,4,'Changed','ABTC',
 '0105506000','Test street',null,null,'Test only','TEST-REG')$$,'PT409','CENTER_IN_USE','editing cannot bypass access checks');
select throws_ok($$select public.staff_report_vaccine(current_setting('test.clinic')::uuid,4,'AVAILABLE')$$,
 'PT403','FORBIDDEN','oversight cannot publish a staff report');

set local request.jwt.claims = '{"sub":"cac00000-0000-4000-8000-000000000002","is_anonymous":false}';
select is(public.my_portal()->>'center_id',current_setting('test.clinic'),'staff is scoped to the assignment');
select throws_ok('select public.directory_admin()','PT403','FORBIDDEN','staff cannot load admin records');
select throws_ok($$select public.staff_report_vaccine(gen_random_uuid(),4,'AVAILABLE')$$,
 'PT403','FORBIDDEN','a different clinic cannot be updated');
select public.staff_report_vaccine(current_setting('test.clinic')::uuid,4,'LIMITED','CALL_FIRST');
select throws_ok($$select public.staff_report_vaccine(current_setting('test.clinic')::uuid,4,'AVAILABLE')$$,
 'PT412','STALE_VERSION','version prevents lost updates');
select throws_ok($$select public.staff_report_vaccine(current_setting('test.clinic')::uuid,5,'AVAILABLE','CALL_FIRST')$$,
 'PT422','INVALID_REPORT','mismatched patient note rejected');

reset role;
select is((select clinic_id::text from private.center_listings where id='test-portal'),current_setting('test.clinic'),
 'published site has a durable listing link');
select throws_ok($$update private.vaccine_reports set expires_at=reported_at+interval '25 hours'
 where clinic_id=current_setting('test.clinic')::uuid$$,'23514',null,'expiry cannot exceed one day');
set local role anon;
set local request.jwt.claims='{}';
select is(jsonb_array_length(public.list_centers(p_search=>'Test Portal')->'items'),1,'mobile sees one clinic');
select is(public.list_centers(p_search=>'Test Portal')#>>'{items,0,vaccine,status}','LIMITED','staff status reaches mobile');
select is(public.get_center(current_setting('test.clinic')::uuid)#>>'{vaccine,note}','CALL_FIRST','approved note shared');
select ok(not (public.get_center(current_setting('test.clinic')::uuid)->'vaccine' ? 'reported_by'),'staff identity remains private');
select throws_ok('select public.my_portal()','42501',null,'anonymous clients cannot access the portal');

set local role authenticated;
set local request.jwt.claims = '{"sub":"cac00000-0000-4000-8000-000000000001","is_anonymous":false}';
select is(public.directory_admin()#>>'{0,vaccine,status}','LIMITED','admin reads the same report');
select public.manage_staff('test-staff@example.com','Test staff',current_setting('test.clinic')::uuid,false,1);
select public.set_center_access(current_setting('test.clinic')::uuid,6,false,false,false,false);
select public.save_center(current_setting('test.clinic')::uuid,7,'New name','ABTC','0105506000','Test street',
 null,null,'Test only','TEST-REG');
select is(public.list_centers(p_search=>'Test Portal')->'items','[]'::jsonb,'an old listing cannot return after withdrawal');
set local request.jwt.claims = '{"sub":"cac00000-0000-4000-8000-000000000002","is_anonymous":false}';
select throws_ok('select public.my_portal()','PT403','FORBIDDEN','revoked assignment takes effect on the next request');
reset role;
select * from finish();
rollback;
