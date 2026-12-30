-- The OSM gate lies inside hospital way 973099343.
-- https://www.openstreetmap.org/node/7927326094
update private.center_listings
set latitude = 16.0368299, longitude = 120.3472826,
    version = version + 1, updated_at = statement_timestamp()
where id = 'ph-46' and town_id = '0105518000'
  and latitude = 16.0369985 and longitude = 120.3465255
  and checked_on = date '2026-12-30' and clinic_id is null;
