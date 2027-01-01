-- D Delivery shared delivery and live-location foundation.
-- Client identities are derived from auth.uid(); no actor ID is accepted from clients.
create table if not exists public.driver_profiles (
  user_id uuid primary key references auth.users(id) on delete cascade,
  approval_status text not null default 'PENDING' check (approval_status in ('PENDING','APPROVED','REJECTED','SUSPENDED')),
  is_online boolean not null default false,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
create table if not exists public.deliveries (
  id uuid primary key default gen_random_uuid(),
  booking_ref text not null unique,
  customer_id uuid not null references auth.users(id) on delete restrict,
  assigned_driver_id uuid references auth.users(id) on delete restrict,
  status text not null default 'SEARCHING_FOR_DRIVER' check (status in (
    'SEARCHING_FOR_DRIVER','DRIVER_ASSIGNED','DRIVER_TRAVELLING_TO_PICKUP','DRIVER_ARRIVED_AT_PICKUP',
    'COLLECTION_VERIFICATION_PENDING','PARCEL_COLLECTED','DELIVERY_IN_PROGRESS','DRIVER_ARRIVED_AT_DESTINATION',
    'DELIVERY_CONFIRMATION_PENDING','DELIVERED','COMPLETED','CANCELLED','COLLECTION_FAILED','DELIVERY_FAILED',
    'RETURN_REQUIRED','RETURN_IN_PROGRESS','RETURNED','DISPUTED'
  )),
  pickup_label text not null, pickup_address text not null default '',
  pickup_lat double precision not null check (pickup_lat between -90 and 90),
  pickup_lng double precision not null check (pickup_lng between -180 and 180),
  destination_label text not null, destination_address text not null default '',
  destination_lat double precision not null check (destination_lat between -90 and 90),
  destination_lng double precision not null check (destination_lng between -180 and 180),
  details jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(), updated_at timestamptz not null default now()
);
create index if not exists deliveries_customer_created_idx on public.deliveries (customer_id, created_at desc);
create index if not exists deliveries_driver_created_idx on public.deliveries (assigned_driver_id, created_at desc);
create index if not exists deliveries_open_created_idx on public.deliveries (created_at desc) where status = 'SEARCHING_FOR_DRIVER';
create table if not exists public.driver_locations (
  delivery_id uuid primary key references public.deliveries(id) on delete cascade,
  driver_id uuid not null references auth.users(id) on delete cascade,
  lat double precision not null check (lat between -90 and 90),
  lng double precision not null check (lng between -180 and 180),
  heading double precision check (heading is null or heading between 0 and 360),
  updated_at timestamptz not null default now()
);
alter table public.driver_profiles enable row level security;
alter table public.deliveries enable row level security;
alter table public.driver_locations enable row level security;
revoke all on public.driver_profiles, public.deliveries, public.driver_locations from anon, authenticated;
grant select, insert on public.driver_profiles to authenticated;
grant select, insert on public.deliveries to authenticated;
grant update (status, updated_at) on public.deliveries to authenticated;
grant select, insert, update on public.driver_locations to authenticated;
create policy "driver reads own profile or staff reads profiles" on public.driver_profiles for select to authenticated
using (user_id = (select auth.uid()) or (auth.jwt() -> 'app_metadata' ->> 'role') in ('ADMIN','OPERATIONS_ADMIN'));
create policy "driver creates own pending profile" on public.driver_profiles for insert to authenticated
with check (user_id = (select auth.uid()) and approval_status = 'PENDING' and is_online = false);
create policy "customer driver or staff reads delivery" on public.deliveries for select to authenticated
using (
  customer_id = (select auth.uid()) or assigned_driver_id = (select auth.uid())
  or (status = 'SEARCHING_FOR_DRIVER' and exists (
    select 1 from public.driver_profiles dp where dp.user_id = (select auth.uid())
    and dp.approval_status = 'APPROVED' and dp.is_online = true
  ))
  or (auth.jwt() -> 'app_metadata' ->> 'role') in ('ADMIN','OPERATIONS_ADMIN')
);
create policy "customer creates own delivery" on public.deliveries for insert to authenticated
with check (customer_id = (select auth.uid()) and assigned_driver_id is null and status = 'SEARCHING_FOR_DRIVER');
create policy "participants and staff read active driver location" on public.driver_locations for select to authenticated
using (exists (
  select 1 from public.deliveries d
  where d.id = driver_locations.delivery_id and d.assigned_driver_id = driver_locations.driver_id
    and d.status in ('DRIVER_ASSIGNED','DRIVER_TRAVELLING_TO_PICKUP','DRIVER_ARRIVED_AT_PICKUP',
      'COLLECTION_VERIFICATION_PENDING','PARCEL_COLLECTED','DELIVERY_IN_PROGRESS',
      'DRIVER_ARRIVED_AT_DESTINATION','DELIVERY_CONFIRMATION_PENDING','DISPUTED','RETURN_REQUIRED','RETURN_IN_PROGRESS')
    and (d.customer_id = (select auth.uid()) or d.assigned_driver_id = (select auth.uid())
      or (auth.jwt() -> 'app_metadata' ->> 'role') in ('ADMIN','OPERATIONS_ADMIN'))
));
create policy "assigned driver writes own active location" on public.driver_locations for insert to authenticated
with check (driver_id = (select auth.uid()) and exists (
  select 1 from public.deliveries d where d.id = delivery_id and d.assigned_driver_id = (select auth.uid())
    and d.status in ('DRIVER_ASSIGNED','DRIVER_TRAVELLING_TO_PICKUP','DRIVER_ARRIVED_AT_PICKUP',
      'COLLECTION_VERIFICATION_PENDING','PARCEL_COLLECTED','DELIVERY_IN_PROGRESS',
      'DRIVER_ARRIVED_AT_DESTINATION','DELIVERY_CONFIRMATION_PENDING','RETURN_REQUIRED','RETURN_IN_PROGRESS')
));
create policy "assigned driver updates own active location" on public.driver_locations for update to authenticated
using (driver_id = (select auth.uid()) and exists (
  select 1 from public.deliveries d where d.id = delivery_id and d.assigned_driver_id = (select auth.uid())
    and d.status not in ('DELIVERED','COMPLETED','CANCELLED','RETURNED')
))
with check (driver_id = (select auth.uid()) and exists (
  select 1 from public.deliveries d where d.id = delivery_id and d.assigned_driver_id = (select auth.uid())
    and d.status not in ('DELIVERED','COMPLETED','CANCELLED','RETURNED')
));
create or replace function public.assign_delivery(p_delivery_id uuid)
returns public.deliveries language plpgsql security definer set search_path = ''
as $$
declare v_user_id uuid := auth.uid(); v_delivery public.deliveries;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  if not exists (select 1 from public.driver_profiles dp where dp.user_id = v_user_id
    and dp.approval_status = 'APPROVED' and dp.is_online = true) then
    raise exception 'Driver is not approved and online' using errcode = '42501';
  end if;
  update public.deliveries d set assigned_driver_id = v_user_id, status = 'DRIVER_ASSIGNED', updated_at = now()
  where d.id = p_delivery_id and d.status = 'SEARCHING_FOR_DRIVER' and d.assigned_driver_id is null
  returning d.* into v_delivery;
  if not found then raise exception 'Delivery is no longer available' using errcode = '40001'; end if;
  return v_delivery;
end; $$;
revoke all on function public.assign_delivery(uuid) from public, anon;
grant execute on function public.assign_delivery(uuid) to authenticated;
create or replace function public.remove_completed_delivery_location()
returns trigger language plpgsql security definer set search_path = ''
as $$
begin
  if new.status in ('DELIVERED','COMPLETED','CANCELLED','RETURNED') then
    delete from public.driver_locations where delivery_id = new.id;
  end if;
  return new;
end; $$;
revoke all on function public.remove_completed_delivery_location() from public, anon, authenticated;
create trigger deliveries_remove_location_on_terminal after update of status on public.deliveries
for each row execute function public.remove_completed_delivery_location();
do $$
begin
  if not exists (select 1 from pg_publication_tables where pubname = 'supabase_realtime'
    and schemaname = 'public' and tablename = 'driver_locations') then
    alter publication supabase_realtime add table public.driver_locations;
  end if;
end $$;
