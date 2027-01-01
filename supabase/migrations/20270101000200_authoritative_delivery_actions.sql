-- Restrict delivery changes to server-authoritative RPCs.
revoke update (status, updated_at) on public.deliveries from authenticated;
create or replace function public.set_driver_online(p_online boolean)
returns void language plpgsql security definer set search_path = ''
as $$
declare v_user_id uuid := auth.uid();
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.driver_profiles set is_online = (p_online and approval_status = 'APPROVED'), updated_at = now()
  where user_id = v_user_id;
  if not found then raise exception 'Driver profile not found' using errcode = 'P0002'; end if;
end; $$;
revoke all on function public.set_driver_online(boolean) from public, anon;
grant execute on function public.set_driver_online(boolean) to authenticated;
create or replace function public.advance_delivery_status(p_delivery_id uuid, p_next_status text)
returns public.deliveries language plpgsql security definer set search_path = ''
as $$
declare v_user_id uuid := auth.uid(); v_current text; v_delivery public.deliveries; v_allowed boolean := false;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  select d.status into v_current from public.deliveries d
  where d.id = p_delivery_id and d.assigned_driver_id = v_user_id for update;
  if not found then raise exception 'Assigned delivery not found' using errcode = '42501'; end if;
  v_allowed := case v_current
    when 'DRIVER_ASSIGNED' then p_next_status in ('DRIVER_TRAVELLING_TO_PICKUP','CANCELLED')
    when 'DRIVER_TRAVELLING_TO_PICKUP' then p_next_status in ('DRIVER_ARRIVED_AT_PICKUP','COLLECTION_FAILED','CANCELLED')
    when 'DRIVER_ARRIVED_AT_PICKUP' then p_next_status in ('COLLECTION_VERIFICATION_PENDING','COLLECTION_FAILED','CANCELLED')
    when 'COLLECTION_VERIFICATION_PENDING' then p_next_status in ('PARCEL_COLLECTED','COLLECTION_FAILED','DISPUTED')
    when 'PARCEL_COLLECTED' then p_next_status in ('DELIVERY_IN_PROGRESS','DELIVERY_FAILED','RETURN_REQUIRED','DISPUTED')
    when 'DELIVERY_IN_PROGRESS' then p_next_status in ('DRIVER_ARRIVED_AT_DESTINATION','DELIVERY_FAILED','RETURN_REQUIRED','DISPUTED')
    when 'DRIVER_ARRIVED_AT_DESTINATION' then p_next_status in ('DELIVERY_CONFIRMATION_PENDING','DELIVERY_FAILED','RETURN_REQUIRED','DISPUTED')
    when 'DELIVERY_CONFIRMATION_PENDING' then p_next_status in ('DELIVERED','COMPLETED','DELIVERY_FAILED','RETURN_REQUIRED','DISPUTED')
    when 'DELIVERED' then p_next_status in ('COMPLETED','DISPUTED')
    when 'COLLECTION_FAILED' then p_next_status in ('CANCELLED','DISPUTED','SEARCHING_FOR_DRIVER')
    when 'DELIVERY_FAILED' then p_next_status in ('RETURN_REQUIRED','DISPUTED')
    when 'RETURN_REQUIRED' then p_next_status in ('RETURN_IN_PROGRESS','DISPUTED')
    when 'RETURN_IN_PROGRESS' then p_next_status in ('RETURNED','DISPUTED')
    when 'DISPUTED' then p_next_status in ('RETURN_REQUIRED','COMPLETED','CANCELLED','RETURNED')
    else false end;
  if not v_allowed then raise exception 'Invalid delivery status transition' using errcode = '22023'; end if;
  update public.deliveries set status = p_next_status, updated_at = now()
  where id = p_delivery_id returning * into v_delivery;
  return v_delivery;
end; $$;
revoke all on function public.advance_delivery_status(uuid, text) from public, anon;
grant execute on function public.advance_delivery_status(uuid, text) to authenticated;
create or replace function public.cancel_customer_delivery(p_delivery_id uuid)
returns public.deliveries language plpgsql security definer set search_path = ''
as $$
declare v_user_id uuid := auth.uid(); v_delivery public.deliveries;
begin
  if v_user_id is null then raise exception 'Authentication required' using errcode = '28000'; end if;
  update public.deliveries d set status = 'CANCELLED', updated_at = now()
  where d.id = p_delivery_id and d.customer_id = v_user_id
    and d.status in ('SEARCHING_FOR_DRIVER','DRIVER_ASSIGNED','DRIVER_TRAVELLING_TO_PICKUP','DRIVER_ARRIVED_AT_PICKUP')
  returning d.* into v_delivery;
  if not found then raise exception 'Delivery cannot be cancelled by this account' using errcode = '42501'; end if;
  return v_delivery;
end; $$;
revoke all on function public.cancel_customer_delivery(uuid) from public, anon;
grant execute on function public.cancel_customer_delivery(uuid) to authenticated;
