-- Public information has no clinic permissions or queue identity.
create table private.center_listings (
  id text primary key check (id ~ '^[a-z][a-z0-9]*(-[a-z0-9]+)*$'
    and id !~ '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$'),
  source_date date,
  source_number integer,
  foreign key (source_date,source_number)
    references private.provider_listings(list_date,entry_number) match full,
  unique (source_date,source_number),
  name text not null check (btrim(name) <> ''),
  type text not null check (type in ('ABTC','RHU','PRIVATE_ABC')),
  town_id text not null references public.towns(id),
  address text,
  phone text check (phone ~ '^[+]?[0-9() -]{5,40}$' and phone ~ '[0-9]'),
  hours_text text,
  schedule text,
  latitude numeric check (latitude between -90 and 90),
  longitude numeric check (longitude between -180 and 180),
  check ((latitude is null) = (longitude is null)),
  expiry date,
  source_name text not null check (btrim(source_name) <> ''),
  source_url text not null check (source_url ~ '^https://[^/[:space:]]+/[^[:space:]]*$'),
  checked_on date not null,
  updated_at timestamptz not null default statement_timestamp(),
  version integer not null default 1 check (version > 0),
  is_published boolean not null default false,
  clinic_id uuid references private.clinics(id)
);
create unique index center_listing_identity
  on private.center_listings (town_id, lower(btrim(name)));

alter table private.center_listings enable row level security;
revoke all on private.center_listings from public, anon, authenticated;
grant select on private.center_listings to rabi_runtime;
create policy published_listings on private.center_listings for select to rabi_runtime
  using (is_published and clinic_id is null);

-- Keep the existing invoker wrapper, function owner and execute grants.
-- The referral and queue functions still use the verified clinic directory alone.
create or replace function internal.list_centers(
  p_town_id text default null, p_type text default null, p_search text default null,
  p_eligible_only boolean default false, p_cursor integer default 0
) returns jsonb language plpgsql security definer set search_path='' as $$
begin
  return (
    with centers as (
      select d.id::text, d.name, d.type, d.address, d."townId", d.town, d.phone, d.hours,
        d.accreditation, d."verifiedAt", d."updatedAt", d.version, d.latitude, d.longitude,
        d.eligible, d.vaccine, 'VERIFIED'::text as "listingStatus",
        null::text as "sourceName", null::text as "sourceUrl", null::date as "checkedOn",
        null::text as "hoursText", null::text as schedule, null::date as expiry
      from private.directory d
      union all
      select l.id, l.name, l.type, l.address, l.town_id, t.display_name, l.phone, '{}'::jsonb,
        null, null, l.updated_at, l.version, l.latitude, l.longitude,
        false, null, 'LISTED', l.source_name, l.source_url, l.checked_on,
        l.hours_text, l.schedule, l.expiry
      from private.center_listings l
      join public.towns t on t.id = l.town_id
      where t.is_published and t.province = 'Pangasinan'
        and l.is_published and l.clinic_id is null
        and not exists (
          select from private.clinics c
          where c.verified_at is not null and c.town_id = l.town_id
            and lower(btrim(c.name)) = lower(btrim(l.name))
        )
    ), page as (
      select * from centers c
      where (p_town_id is null or c."townId" = p_town_id)
        and (p_type is null or c.type = p_type)
        and (not p_eligible_only or c.eligible)
        and (p_search is null or strpos(lower(concat_ws(' ',c.name,c.town,c.address)),
          lower(left(p_search,100))) > 0)
      order by c.name,c.id limit 50 offset greatest(p_cursor,0)
    )
    select jsonb_build_object(
      'items',coalesce(jsonb_agg(to_jsonb(p) order by p.name,p.id),'[]'),
      'nextCursor',case when count(*) = 50 then greatest(p_cursor,0) + 50 end
    ) from page p
  );
end;
$$;
