-- Add only two facility points from OpenStreetMap contributors (ODbL).
-- Aguilar RHU II, Romulo Highway in Buer, https://www.openstreetmap.org/way/1201574358
-- Bolinao Community Hospital, Sampaloc campus, https://www.openstreetmap.org/way/169450721
-- Both are grounds, not verified entrances. See database/review/centers.csv.
do $$
declare
  changed integer;
begin
  update private.center_listings as l
  set latitude = p.lat, longitude = p.lon,
      version = l.version + 1, updated_at = statement_timestamp()
  from (values
    ('ph-100', '0105502000', 'Aguilar Rural Health Unit II', 'Romulo Highway, Buer, Aguilar, Pangasinan', 15.8425471, 120.2600525),
    ('ph-111', '0105514000', 'Bolinao Community Hospital', 'Sampaloc, Bolinao, Pangasinan', 16.2678352, 119.8789296)
  ) as p(id, town_id, name, address, lat, lon)
  where l.id = p.id and l.town_id = p.town_id and l.name = p.name and l.address = p.address
    and l.latitude is null and l.longitude is null
    and l.checked_on = date '2026-12-30' and l.clinic_id is null and l.is_published;
  get diagnostics changed = row_count;
  if changed <> 2 then
    raise exception 'The two reviewed clinic records have changed. Recheck the directory.';
  end if;
end;
$$;
