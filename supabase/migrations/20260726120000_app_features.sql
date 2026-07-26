create or replace function public.get_gym_snapshot()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select jsonb_build_object(
    'profile', (
      select jsonb_build_object(
        'ethnicity', p.ethnicity,
        'dietaryPattern', p.dietary_pattern,
        'bodyCompositionBaseline', p.body_composition_baseline,
        'familyHealthHistory', p.family_health_history,
        'activeGoal', p.active_goal
      )
      from public.profile p
      where p.user_id = auth.uid()
    ),
    'programs', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', p.id,
        'name', p.name,
        'description', p.description,
        'startsOn', p.starts_on,
        'endsOn', p.ends_on,
        'isActive', p.is_active
      ) order by p.is_active desc, p.starts_on desc)
      from public.programs p
      where p.user_id = auth.uid()
    ), '[]'::jsonb),
    'biomarkers', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', b.id,
        'recordedOn', b.recorded_on,
        'markers', b.markers,
        'notes', b.notes
      ) order by b.recorded_on desc)
      from public.biomarkers b
      where b.user_id = auth.uid()
    ), '[]'::jsonb),
    'workouts', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', w.id,
        'performedOn', w.performed_on,
        'rawText', w.raw_text,
        'notes', w.notes,
        'createdAt', w.created_at,
        'sets', coalesce((
          select jsonb_agg(jsonb_build_object(
            'exerciseName', s.exercise_name,
            'weightKg', s.weight_kg,
            'reps', s.reps,
            'rpe', s.rpe,
            'confidence', s.confidence
          ) order by s.set_order)
          from public.sets s
          where s.workout_id = w.id
        ), '[]'::jsonb)
      ) order by w.performed_on desc, w.created_at desc)
      from public.workouts w
      where w.user_id = auth.uid()
    ), '[]'::jsonb),
    'meals', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', m.id,
        'eatenOn', m.eaten_on,
        'mealType', m.meal_type,
        'rawText', m.raw_text,
        'createdAt', m.created_at,
        'items', coalesce((
          select jsonb_agg(jsonb_build_object(
            'foodName', i.food_name,
            'quantityDescription', i.quantity_description,
            'caloriesKcal', i.calories_kcal,
            'proteinG', i.protein_g,
            'carbsG', i.carbs_g,
            'fatG', i.fat_g,
            'confidence', i.confidence
          ) order by i.created_at, i.id)
          from public.meal_items i
          where i.meal_id = m.id
        ), '[]'::jsonb)
      ) order by m.eaten_on desc, m.created_at desc)
      from public.meals m
      where m.user_id = auth.uid()
    ), '[]'::jsonb)
  );
$$;

create or replace function public.update_parsed_log(
  p_id uuid,
  p_log_type text,
  p_date date,
  p_raw_text text,
  p_result jsonb
)
returns uuid
language plpgsql
security invoker
set search_path = ''
as $$
begin
  if auth.uid() is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;

  if p_log_type = 'workout' then
    if not exists (select 1 from public.workouts where id = p_id and user_id = auth.uid()) then
      raise exception using errcode = '42501', message = 'Workout not found';
    end if;
    if jsonb_typeof(p_result -> 'sets') <> 'array' or jsonb_array_length(p_result -> 'sets') = 0 then
      raise exception using errcode = '22023', message = 'Workout sets are required';
    end if;
    update public.workouts
      set performed_on = p_date, raw_text = p_raw_text, notes = nullif(p_result ->> 'notes', '')
      where id = p_id;
    delete from public.sets where workout_id = p_id;
    insert into public.sets (workout_id, exercise_name, set_order, weight_kg, reps, rpe, confidence)
    select p_id, item ->> 'exerciseName', position::int,
      nullif(item ->> 'weightKg', '')::numeric, nullif(item ->> 'reps', '')::int,
      nullif(item ->> 'rpe', '')::numeric,
      case item ->> 'confidence' when 'confident' then 'confident' else 'uncertain' end
    from jsonb_array_elements(p_result -> 'sets') with ordinality parsed(item, position);
  elsif p_log_type = 'meal' then
    if not exists (select 1 from public.meals where id = p_id and user_id = auth.uid()) then
      raise exception using errcode = '42501', message = 'Meal not found';
    end if;
    if jsonb_typeof(p_result -> 'items') <> 'array' or jsonb_array_length(p_result -> 'items') = 0 then
      raise exception using errcode = '22023', message = 'Meal items are required';
    end if;
    update public.meals
      set eaten_on = p_date, raw_text = p_raw_text,
        meal_type = coalesce(nullif(p_result ->> 'mealType', ''), 'unspecified')
      where id = p_id;
    delete from public.meal_items where meal_id = p_id;
    insert into public.meal_items (
      meal_id, food_name, quantity_description, calories_kcal, protein_g, carbs_g, fat_g, confidence
    )
    select p_id, item ->> 'foodName', item ->> 'quantityDescription',
      nullif(item ->> 'caloriesKcal', '')::numeric, nullif(item ->> 'proteinG', '')::numeric,
      nullif(item ->> 'carbsG', '')::numeric, nullif(item ->> 'fatG', '')::numeric,
      case item ->> 'confidence' when 'confident' then 'confident' else 'uncertain' end
    from jsonb_array_elements(p_result -> 'items') with ordinality parsed(item, position);
  else
    raise exception using errcode = '22023', message = 'Unsupported log type';
  end if;
  return p_id;
end;
$$;

create or replace function public.delete_log(p_id uuid, p_log_type text)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
begin
  if p_log_type = 'workout' then
    delete from public.workouts where id = p_id and user_id = auth.uid();
  elsif p_log_type = 'meal' then
    delete from public.meals where id = p_id and user_id = auth.uid();
  else
    raise exception using errcode = '22023', message = 'Unsupported log type';
  end if;
  if not found then
    raise exception using errcode = '42501', message = 'Entry not found';
  end if;
end;
$$;

create or replace function public.save_profile(
  p_ethnicity text,
  p_dietary_pattern text,
  p_body_composition_baseline jsonb,
  p_family_health_history text,
  p_active_goal text
)
returns void
language sql
security invoker
set search_path = ''
as $$
  insert into public.profile (
    user_id, ethnicity, dietary_pattern, body_composition_baseline,
    family_health_history, active_goal, updated_at
  ) values (
    auth.uid(), nullif(trim(p_ethnicity), ''), nullif(trim(p_dietary_pattern), ''),
    p_body_composition_baseline, nullif(trim(p_family_health_history), ''),
    nullif(trim(p_active_goal), ''), now()
  )
  on conflict (user_id) do update set
    ethnicity = excluded.ethnicity,
    dietary_pattern = excluded.dietary_pattern,
    body_composition_baseline = excluded.body_composition_baseline,
    family_health_history = excluded.family_health_history,
    active_goal = excluded.active_goal,
    updated_at = now();
$$;

create or replace function public.save_program(
  p_name text,
  p_description text,
  p_starts_on date,
  p_ends_on date,
  p_is_active boolean
)
returns uuid
language plpgsql
security invoker
set search_path = ''
as $$
declare saved_id uuid;
begin
  if nullif(trim(p_name), '') is null or nullif(trim(p_description), '') is null then
    raise exception using errcode = '22023', message = 'Program name and description are required';
  end if;
  if p_is_active then
    update public.programs set is_active = false where user_id = auth.uid();
  end if;
  insert into public.programs (user_id, name, description, starts_on, ends_on, is_active)
  values (auth.uid(), trim(p_name), trim(p_description), p_starts_on, p_ends_on, p_is_active)
  returning id into saved_id;
  return saved_id;
end;
$$;

create or replace function public.save_biomarker(
  p_recorded_on date,
  p_markers jsonb,
  p_notes text
)
returns uuid
language plpgsql
security invoker
set search_path = ''
as $$
declare saved_id uuid;
begin
  if p_markers = '{}'::jsonb then
    raise exception using errcode = '22023', message = 'At least one marker is required';
  end if;
  insert into public.biomarkers (user_id, recorded_on, markers, notes)
  values (auth.uid(), p_recorded_on, p_markers, nullif(trim(p_notes), ''))
  returning id into saved_id;
  return saved_id;
end;
$$;

create or replace function public.set_active_program(p_id uuid)
returns void
language plpgsql
security invoker
set search_path = ''
as $$
begin
  if not exists (select 1 from public.programs where id = p_id and user_id = auth.uid()) then
    raise exception using errcode = '42501', message = 'Program not found';
  end if;
  update public.programs set is_active = (id = p_id) where user_id = auth.uid();
end;
$$;

revoke all on function public.get_gym_snapshot() from public;
revoke all on function public.update_parsed_log(uuid, text, date, text, jsonb) from public;
revoke all on function public.delete_log(uuid, text) from public;
revoke all on function public.save_profile(text, text, jsonb, text, text) from public;
revoke all on function public.save_program(text, text, date, date, boolean) from public;
revoke all on function public.save_biomarker(date, jsonb, text) from public;
revoke all on function public.set_active_program(uuid) from public;

grant execute on function public.get_gym_snapshot() to authenticated;
grant execute on function public.update_parsed_log(uuid, text, date, text, jsonb) to authenticated;
grant execute on function public.delete_log(uuid, text) to authenticated;
grant execute on function public.save_profile(text, text, jsonb, text, text) to authenticated;
grant execute on function public.save_program(text, text, date, date, boolean) to authenticated;
grant execute on function public.save_biomarker(date, jsonb, text) to authenticated;
grant execute on function public.set_active_program(uuid) to authenticated;
