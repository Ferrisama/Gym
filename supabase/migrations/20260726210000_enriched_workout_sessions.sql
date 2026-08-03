create unique index workouts_activity_session_unique_idx
  on public.workouts (activity_session_id)
  where activity_session_id is not null;

create or replace function public.get_workouts_v2()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', w.id,
    'performedOn', w.performed_on,
    'startedAt', w.started_at,
    'endedAt', w.ended_at,
    'activitySessionId', w.activity_session_id,
    'rawText', w.raw_text,
    'notes', w.notes,
    'createdAt', w.created_at,
    'sets', coalesce((
      select jsonb_agg(jsonb_build_object(
        'exerciseName', s.exercise_name,
        'exerciseKey', s.exercise_key,
        'weightKg', s.weight_kg,
        'reps', s.reps,
        'rpe', s.rpe,
        'confidence', s.confidence
      ) order by s.set_order)
      from public.sets s
      where s.workout_id = w.id
    ), '[]'::jsonb)
  ) order by w.performed_on desc, w.created_at desc), '[]'::jsonb)
  from public.workouts w
  where w.user_id = auth.uid();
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
    'linkedWorkoutId', (
      select w.id from public.workouts w
      where w.activity_session_id = s.id and w.user_id = auth.uid()
      limit 1
    ),
    'createdAt', s.created_at
  ) order by s.started_at desc), '[]'::jsonb)
  from public.activity_sessions s
  where s.user_id = auth.uid()
    and s.started_at >= p_since::timestamptz;
$$;

create or replace function public.save_enriched_workout(
  p_date date,
  p_raw_text text,
  p_result jsonb,
  p_started_at timestamptz,
  p_ended_at timestamptz,
  p_activity_session_id uuid
)
returns uuid
language plpgsql
security invoker
set search_path = ''
as $$
declare
  saved_id uuid;
begin
  if auth.uid() is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if p_started_at is null or p_ended_at is null or p_ended_at <= p_started_at then
    raise exception using errcode = '22023', message = 'Valid workout start and end times are required';
  end if;
  if jsonb_typeof(p_result -> 'sets') <> 'array'
    or jsonb_array_length(p_result -> 'sets') = 0 then
    raise exception using errcode = '22023', message = 'Workout sets are required';
  end if;
  if p_activity_session_id is not null and not exists (
    select 1 from public.activity_sessions s
    where s.id = p_activity_session_id
      and s.user_id = auth.uid()
      and s.category = 'strength'
      and not exists (
        select 1 from public.workouts linked where linked.activity_session_id = s.id
      )
  ) then
    raise exception using errcode = '22023', message = 'Strength session is unavailable for enrichment';
  end if;

  insert into public.workouts (
    user_id, performed_on, started_at, ended_at, activity_session_id, raw_text, notes
  ) values (
    auth.uid(), p_date, p_started_at, p_ended_at, p_activity_session_id,
    nullif(trim(p_raw_text), ''), nullif(p_result ->> 'notes', '')
  ) returning id into saved_id;

  insert into public.sets (
    workout_id, exercise_name, set_order, weight_kg, reps, rpe, confidence
  )
  select
    saved_id,
    item ->> 'exerciseName',
    position::int,
    nullif(item ->> 'weightKg', '')::numeric,
    nullif(item ->> 'reps', '')::int,
    nullif(item ->> 'rpe', '')::numeric,
    case item ->> 'confidence' when 'confident' then 'confident' else 'uncertain' end
  from jsonb_array_elements(p_result -> 'sets') with ordinality parsed(item, position);

  if p_activity_session_id is not null then
    update public.activity_sessions
    set source_kind = 'combined', updated_at = now()
    where id = p_activity_session_id and user_id = auth.uid();

    update public.health_connect_activity
    set linked_workout_id = saved_id
    where user_id = auth.uid() and activity_session_id = p_activity_session_id;
  end if;

  return saved_id;
end;
$$;

create or replace function public.unlink_workout_activity(p_workout_id uuid)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
  session_id uuid;
begin
  select activity_session_id into session_id
  from public.workouts
  where id = p_workout_id and user_id = auth.uid();

  if session_id is null then
    raise exception using errcode = '22023', message = 'Linked workout not found';
  end if;

  update public.workouts set activity_session_id = null where id = p_workout_id;
  update public.activity_sessions
  set source_kind = 'health_connect', updated_at = now()
  where id = session_id and user_id = auth.uid();
  update public.health_connect_activity
  set linked_workout_id = null
  where user_id = auth.uid() and activity_session_id = session_id;
end;
$$;

create or replace function public.delete_log(p_id uuid, p_log_type text)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
declare
  session_id uuid;
begin
  if p_log_type = 'workout' then
    select activity_session_id into session_id
    from public.workouts
    where id = p_id and user_id = auth.uid();

    delete from public.workouts where id = p_id and user_id = auth.uid();
    if not found then
      raise exception using errcode = '42501', message = 'Entry not found';
    end if;

    if session_id is not null then
      update public.activity_sessions
      set source_kind = 'health_connect', updated_at = now()
      where id = session_id and user_id = auth.uid();
    end if;
  elsif p_log_type = 'meal' then
    delete from public.meals where id = p_id and user_id = auth.uid();
    if not found then
      raise exception using errcode = '42501', message = 'Entry not found';
    end if;
  else
    raise exception using errcode = '22023', message = 'Unsupported log type';
  end if;
end;
$$;

revoke all on function public.get_workouts_v2() from public;
revoke all on function public.save_enriched_workout(date, text, jsonb, timestamptz, timestamptz, uuid) from public;
revoke all on function public.unlink_workout_activity(uuid) from public;
grant execute on function public.get_workouts_v2() to authenticated;
grant execute on function public.save_enriched_workout(date, text, jsonb, timestamptz, timestamptz, uuid) to authenticated;
grant execute on function public.unlink_workout_activity(uuid) to authenticated;
