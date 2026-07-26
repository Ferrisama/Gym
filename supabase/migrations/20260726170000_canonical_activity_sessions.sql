create table public.activity_sessions (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  reconciliation_key text not null,
  activity_type text not null,
  category text not null,
  started_at timestamptz not null,
  ended_at timestamptz not null,
  duration_minutes integer not null check (duration_minutes >= 0),
  calories_kcal numeric,
  distance_km numeric,
  average_heart_rate_bpm integer,
  maximum_heart_rate_bpm integer,
  primary_source text,
  source_packages jsonb not null default '[]'::jsonb,
  source_kind text not null default 'health_connect'
    check (source_kind in ('health_connect', 'manual', 'combined')),
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  unique (user_id, reconciliation_key)
);

alter table public.health_connect_activity
  add column activity_session_id uuid references public.activity_sessions(id) on delete set null;

alter table public.workouts
  add column started_at timestamptz,
  add column ended_at timestamptz,
  add column activity_session_id uuid references public.activity_sessions(id) on delete set null;

create index activity_sessions_user_started_idx
  on public.activity_sessions (user_id, started_at desc);
create index health_connect_activity_session_idx
  on public.health_connect_activity (activity_session_id);

alter table public.activity_sessions enable row level security;
create policy "activity_sessions_select_own"
  on public.activity_sessions for select using (auth.uid() = user_id);
create policy "activity_sessions_insert_own"
  on public.activity_sessions for insert with check (auth.uid() = user_id);
create policy "activity_sessions_update_own"
  on public.activity_sessions for update
  using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "activity_sessions_delete_own"
  on public.activity_sessions for delete using (auth.uid() = user_id);
grant select, insert, update, delete on public.activity_sessions to authenticated;

insert into public.activity_sessions (
  user_id,
  reconciliation_key,
  activity_type,
  category,
  started_at,
  ended_at,
  duration_minutes,
  calories_kcal,
  distance_km,
  average_heart_rate_bpm,
  maximum_heart_rate_bpm,
  primary_source,
  source_packages
)
select
  h.user_id,
  'health:' || h.id,
  h.activity_type,
  case
    when lower(h.activity_type) like any (array['%strength%', '%weight%', '%gym%']) then 'strength'
    when lower(h.activity_type) like any (array['%walk%', '%run%', '%cycl%', '%rowing%', '%elliptical%', '%swim%', '%hiking%']) then 'cardio'
    when lower(h.activity_type) like any (array['%yoga%', '%pilates%', '%stretch%']) then 'mobility'
    else 'other'
  end,
  h.started_at,
  coalesce(h.ended_at, h.started_at),
  coalesce((h.value ->> 'durationMinutes')::numeric::integer, 0),
  nullif(h.value ->> 'totalCaloriesKcal', '')::numeric,
  nullif(h.value ->> 'distanceKm', '')::numeric,
  nullif(h.value ->> 'averageHeartRateBpm', '')::numeric::integer,
  nullif(h.value ->> 'maximumHeartRateBpm', '')::numeric::integer,
  h.data_origin,
  case when h.data_origin is null then '[]'::jsonb else jsonb_build_array(h.data_origin) end
from public.health_connect_activity h;

update public.health_connect_activity h
set activity_session_id = s.id
from public.activity_sessions s
where s.user_id = h.user_id
  and s.reconciliation_key = 'health:' || h.id;

create or replace function public.save_reconciled_activity_sessions(
  p_since date,
  p_sessions jsonb
)
returns integer
language plpgsql
security invoker
set search_path = ''
as $$
declare
  saved_count integer;
begin
  if auth.uid() is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if jsonb_typeof(p_sessions) <> 'array' then
    raise exception using errcode = '22023', message = 'Sessions must be an array';
  end if;

  insert into public.activity_sessions (
    user_id,
    reconciliation_key,
    activity_type,
    category,
    started_at,
    ended_at,
    duration_minutes,
    calories_kcal,
    distance_km,
    average_heart_rate_bpm,
    maximum_heart_rate_bpm,
    primary_source,
    source_packages,
    source_kind,
    updated_at
  )
  select
    auth.uid(),
    item ->> 'reconciliationKey',
    item ->> 'activityType',
    item ->> 'category',
    (item ->> 'startedAt')::timestamptz,
    (item ->> 'endedAt')::timestamptz,
    coalesce((item ->> 'durationMinutes')::integer, 0),
    nullif(item ->> 'caloriesKcal', '')::numeric,
    nullif(item ->> 'distanceKm', '')::numeric,
    nullif(item ->> 'averageHeartRateBpm', '')::integer,
    nullif(item ->> 'maximumHeartRateBpm', '')::integer,
    nullif(item ->> 'primarySource', ''),
    coalesce(item -> 'sourcePackages', '[]'::jsonb),
    'health_connect',
    now()
  from jsonb_array_elements(p_sessions) item
  where nullif(item ->> 'reconciliationKey', '') is not null
    and nullif(item ->> 'activityType', '') is not null
    and nullif(item ->> 'category', '') is not null
    and nullif(item ->> 'startedAt', '') is not null
    and nullif(item ->> 'endedAt', '') is not null
  on conflict (user_id, reconciliation_key) do update set
    activity_type = excluded.activity_type,
    category = excluded.category,
    started_at = excluded.started_at,
    ended_at = excluded.ended_at,
    duration_minutes = excluded.duration_minutes,
    calories_kcal = excluded.calories_kcal,
    distance_km = excluded.distance_km,
    average_heart_rate_bpm = excluded.average_heart_rate_bpm,
    maximum_heart_rate_bpm = excluded.maximum_heart_rate_bpm,
    primary_source = excluded.primary_source,
    source_packages = excluded.source_packages,
    source_kind = excluded.source_kind,
    updated_at = now();

  get diagnostics saved_count = row_count;

  update public.health_connect_activity
  set activity_session_id = null
  where user_id = auth.uid()
    and started_at >= p_since::timestamptz;

  with mappings as (
    select
      item ->> 'reconciliationKey' as reconciliation_key,
      jsonb_array_elements_text(item -> 'sourceRecordIds') as source_record_id
    from jsonb_array_elements(p_sessions) item
  ), resolved as (
    select s.id as session_id, m.source_record_id
    from mappings m
    join public.activity_sessions s
      on s.user_id = auth.uid()
     and s.reconciliation_key = m.reconciliation_key
  )
  update public.health_connect_activity h
  set activity_session_id = r.session_id
  from resolved r
  where h.user_id = auth.uid()
    and h.source_record_id = r.source_record_id;

  delete from public.activity_sessions s
  where s.user_id = auth.uid()
    and s.source_kind = 'health_connect'
    and s.started_at >= p_since::timestamptz
    and not exists (
      select 1
      from jsonb_array_elements(p_sessions) item
      where item ->> 'reconciliationKey' = s.reconciliation_key
    );

  return saved_count;
end;
$$;

create or replace function public.get_activity_sessions(p_since date)
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', s.id,
    'reconciliationKey', s.reconciliation_key,
    'activityType', s.activity_type,
    'category', s.category,
    'startedAt', s.started_at,
    'endedAt', s.ended_at,
    'durationMinutes', s.duration_minutes,
    'caloriesKcal', s.calories_kcal,
    'distanceKm', s.distance_km,
    'averageHeartRateBpm', s.average_heart_rate_bpm,
    'maximumHeartRateBpm', s.maximum_heart_rate_bpm,
    'primarySource', s.primary_source,
    'sourcePackages', s.source_packages,
    'sourceKind', s.source_kind,
    'createdAt', s.created_at
  ) order by s.started_at desc), '[]'::jsonb)
  from public.activity_sessions s
  where s.user_id = auth.uid()
    and s.started_at >= p_since::timestamptz;
$$;

revoke all on function public.save_reconciled_activity_sessions(date, jsonb) from public;
revoke all on function public.get_activity_sessions(date) from public;
grant execute on function public.save_reconciled_activity_sessions(date, jsonb) to authenticated;
grant execute on function public.get_activity_sessions(date) to authenticated;
