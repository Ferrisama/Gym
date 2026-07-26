create or replace function public.save_parsed_log(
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
declare
  current_user_id uuid := auth.uid();
  saved_id uuid;
begin
  if current_user_id is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;

  if p_date is null or nullif(trim(p_raw_text), '') is null then
    raise exception using errcode = '22023', message = 'Date and raw text are required';
  end if;

  if p_log_type = 'workout' then
    if jsonb_typeof(p_result -> 'sets') <> 'array'
      or jsonb_array_length(p_result -> 'sets') = 0 then
      raise exception using errcode = '22023', message = 'Workout sets are required';
    end if;

    insert into public.workouts (user_id, performed_on, raw_text, notes)
    values (
      current_user_id,
      p_date,
      p_raw_text,
      nullif(p_result ->> 'notes', '')
    )
    returning id into saved_id;

    insert into public.sets (
      workout_id,
      exercise_name,
      set_order,
      weight_kg,
      reps,
      rpe,
      confidence
    )
    select
      saved_id,
      parsed.item ->> 'exerciseName',
      parsed.position::int,
      nullif(parsed.item ->> 'weightKg', '')::numeric,
      nullif(parsed.item ->> 'reps', '')::int,
      nullif(parsed.item ->> 'rpe', '')::numeric,
      case parsed.item ->> 'confidence'
        when 'confident' then 'confident'
        else 'uncertain'
      end
    from jsonb_array_elements(p_result -> 'sets') with ordinality
      as parsed(item, position);

  elsif p_log_type = 'meal' then
    if jsonb_typeof(p_result -> 'items') <> 'array'
      or jsonb_array_length(p_result -> 'items') = 0 then
      raise exception using errcode = '22023', message = 'Meal items are required';
    end if;

    insert into public.meals (user_id, eaten_on, meal_type, raw_text)
    values (
      current_user_id,
      p_date,
      coalesce(nullif(p_result ->> 'mealType', ''), 'unspecified'),
      p_raw_text
    )
    returning id into saved_id;

    insert into public.meal_items (
      meal_id,
      food_name,
      quantity_description,
      calories_kcal,
      protein_g,
      carbs_g,
      fat_g,
      confidence
    )
    select
      saved_id,
      parsed.item ->> 'foodName',
      parsed.item ->> 'quantityDescription',
      nullif(parsed.item ->> 'caloriesKcal', '')::numeric,
      nullif(parsed.item ->> 'proteinG', '')::numeric,
      nullif(parsed.item ->> 'carbsG', '')::numeric,
      nullif(parsed.item ->> 'fatG', '')::numeric,
      case parsed.item ->> 'confidence'
        when 'confident' then 'confident'
        else 'uncertain'
      end
    from jsonb_array_elements(p_result -> 'items') with ordinality
      as parsed(item, position);

  else
    raise exception using errcode = '22023', message = 'Unsupported log type';
  end if;

  return saved_id;
end;
$$;

revoke all on function public.save_parsed_log(text, date, text, jsonb) from public;
grant execute on function public.save_parsed_log(text, date, text, jsonb) to authenticated;
