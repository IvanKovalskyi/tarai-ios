-- Lets an unfinished reading be resumed after the app restarts without being counted twice.
-- The function stores a fingerprint (sha-256) of each accepted request: spread, question and cards.
-- Re-sending exactly the same request within 24 hours is allowed and not counted again. Different
-- cards make a different fingerprint, so this can't be used to get extra readings. The fingerprint
-- is a one-way hash: the question itself is still not stored.

create table if not exists public.accepted_readings (
  app_user_id text not null,
  request_hash text not null,
  accepted_at timestamptz not null default now(),
  primary key (app_user_id, request_hash)
);

alter table public.accepted_readings enable row level security;

drop function if exists public.consume_reading(text, boolean, integer);

-- Returns 'ok', 'limit' (subscriber over the daily limit) or 'paywall' (free reading used).
create or replace function public.consume_reading(
  p_user text, p_premium boolean, p_daily_limit integer, p_request_hash text default null
)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  v_count integer;
begin
  -- Old fingerprints are only needed for a day.
  delete from accepted_readings where accepted_at < now() - interval '1 day';

  if p_request_hash is not null and exists (
    select 1 from accepted_readings where app_user_id = p_user and request_hash = p_request_hash
  ) then
    return 'ok';
  end if;

  if p_premium then
    insert into reading_usage (app_user_id, day, count)
    values (p_user, (now() at time zone 'utc')::date, 1)
    on conflict (app_user_id, day) do update set count = reading_usage.count + 1
    returning count into v_count;

    if v_count > p_daily_limit then
      update reading_usage set count = count - 1
      where app_user_id = p_user and day = (now() at time zone 'utc')::date;
      return 'limit';
    end if;
  else
    insert into free_readings (app_user_id) values (p_user) on conflict do nothing;
    if not found then
      return 'paywall';
    end if;
  end if;

  if p_request_hash is not null then
    insert into accepted_readings (app_user_id, request_hash) values (p_user, p_request_hash)
    on conflict do nothing;
  end if;
  return 'ok';
end;
$$;

revoke all on function public.consume_reading(text, boolean, integer, text) from public, anon, authenticated;
-- Explicit, so it works even when the project doesn't grant API access to new objects automatically.
grant execute on function public.consume_reading(text, boolean, integer, text) to service_role;
