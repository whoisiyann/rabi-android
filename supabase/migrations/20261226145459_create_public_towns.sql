create table public.towns (
    id text primary key check (id = btrim(id) and id <> ''),
    display_name text not null check (btrim(display_name) <> ''),
    province text not null default 'Pangasinan' check (btrim(province) <> ''),
    is_published boolean not null default false
);

alter table public.towns enable row level security;

revoke all on table public.towns from public, anon, authenticated;
grant select (id, display_name) on table public.towns to anon, authenticated;

create policy "Read published Pangasinan towns"
    on public.towns for select
    to anon, authenticated
    using (is_published and province = 'Pangasinan');
