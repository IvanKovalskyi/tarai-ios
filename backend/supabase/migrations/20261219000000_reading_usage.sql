-- Usage counters for the reading function. Stores no questions and no readings:
-- only an anonymous RevenueCat app user id, a date and a number.

create table if not exists public.reading_usage (
  app_user_id text not null,
  day date not null,
  count integer not null default 0,
  primary key (app_user_id, day)
);

create table if not exists public.free_readings (
  app_user_id text primary key,
  used_at timestamptz not null default now()
);

-- Only the edge function (service role) touches these tables.
alter table public.reading_usage enable row level security;
alter table public.free_readings enable row level security;

-- Decides atomically whether a reading may run and records it.
-- Returns 'ok', 'limit' (subscriber over the daily limit) or 'paywall' (free reading used).
create or replace function public.consume_reading(p_user text, p_premium boolean, p_daily_limit integer)
returns text
language plpgsql
security definer
set search_path = public
as $$
declare
  v_count integer;
begin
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
    return 'ok';
  end if;

  insert into free_readings (app_user_id) values (p_user) on conflict do nothing;
  if found then
    return 'ok';
  end if;
  return 'paywall';
end;
$$;

revoke all on function public.consume_reading(text, boolean, integer) from public, anon, authenticated;
