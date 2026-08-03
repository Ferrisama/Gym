create table public.routine_templates (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  program_id uuid references public.programs(id) on delete set null,
  name text not null,
  notes text,
  is_active boolean not null default true,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.routine_exercises (
  id uuid primary key default gen_random_uuid(),
  routine_id uuid not null references public.routine_templates(id) on delete cascade,
  exercise_key text,
  exercise_name text not null,
  exercise_order int not null,
  notes text,
  created_at timestamptz not null default now()
);

create table public.routine_set_targets (
  id uuid primary key default gen_random_uuid(),
  routine_exercise_id uuid not null references public.routine_exercises(id) on delete cascade,
  set_order int not null,
  set_type text not null default 'working',
  target_weight_kg numeric,
  reps_min int,
  reps_max int,
  rpe numeric,
  rest_seconds int,
  created_at timestamptz not null default now()
);

create index routine_templates_user_idx
  on public.routine_templates (user_id, updated_at desc);
create index routine_exercises_routine_order_idx
  on public.routine_exercises (routine_id, exercise_order);
create index routine_set_targets_exercise_order_idx
  on public.routine_set_targets (routine_exercise_id, set_order);

alter table public.routine_templates enable row level security;
alter table public.routine_exercises enable row level security;
alter table public.routine_set_targets enable row level security;

create policy "routine_templates_select_own"
  on public.routine_templates for select using (auth.uid() = user_id);
create policy "routine_templates_insert_own"
  on public.routine_templates for insert with check (auth.uid() = user_id);
create policy "routine_templates_update_own"
  on public.routine_templates for update
  using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "routine_templates_delete_own"
  on public.routine_templates for delete using (auth.uid() = user_id);

create policy "routine_exercises_select_own"
  on public.routine_exercises for select using (
    exists (
      select 1 from public.routine_templates r
      where r.id = routine_id and r.user_id = auth.uid()
    )
  );
create policy "routine_exercises_insert_own"
  on public.routine_exercises for insert with check (
    exists (
      select 1 from public.routine_templates r
      where r.id = routine_id and r.user_id = auth.uid()
    )
  );
create policy "routine_exercises_update_own"
  on public.routine_exercises for update
  using (
    exists (
      select 1 from public.routine_templates r
      where r.id = routine_id and r.user_id = auth.uid()
    )
  ) with check (
    exists (
      select 1 from public.routine_templates r
      where r.id = routine_id and r.user_id = auth.uid()
    )
  );
create policy "routine_exercises_delete_own"
  on public.routine_exercises for delete using (
    exists (
      select 1 from public.routine_templates r
      where r.id = routine_id and r.user_id = auth.uid()
    )
  );

create policy "routine_set_targets_select_own"
  on public.routine_set_targets for select using (
    exists (
      select 1
      from public.routine_exercises e
      join public.routine_templates r on r.id = e.routine_id
      where e.id = routine_exercise_id and r.user_id = auth.uid()
    )
  );
create policy "routine_set_targets_insert_own"
  on public.routine_set_targets for insert with check (
    exists (
      select 1
      from public.routine_exercises e
      join public.routine_templates r on r.id = e.routine_id
      where e.id = routine_exercise_id and r.user_id = auth.uid()
    )
  );
create policy "routine_set_targets_update_own"
  on public.routine_set_targets for update
  using (
    exists (
      select 1
      from public.routine_exercises e
      join public.routine_templates r on r.id = e.routine_id
      where e.id = routine_exercise_id and r.user_id = auth.uid()
    )
  ) with check (
    exists (
      select 1
      from public.routine_exercises e
      join public.routine_templates r on r.id = e.routine_id
      where e.id = routine_exercise_id and r.user_id = auth.uid()
    )
  );
create policy "routine_set_targets_delete_own"
  on public.routine_set_targets for delete using (
    exists (
      select 1
      from public.routine_exercises e
      join public.routine_templates r on r.id = e.routine_id
      where e.id = routine_exercise_id and r.user_id = auth.uid()
    )
  );

grant select, insert, update, delete on public.routine_templates to authenticated;
grant select, insert, update, delete on public.routine_exercises to authenticated;
grant select, insert, update, delete on public.routine_set_targets to authenticated;

create or replace function public.get_workout_routines()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', r.id,
    'programId', r.program_id,
    'name', r.name,
    'notes', r.notes,
    'isActive', r.is_active,
    'createdAt', r.created_at,
    'exercises', coalesce((
      select jsonb_agg(jsonb_build_object(
        'id', e.id,
        'exerciseKey', e.exercise_key,
        'exerciseName', e.exercise_name,
        'notes', e.notes,
        'setTargets', coalesce((
          select jsonb_agg(jsonb_build_object(
            'id', s.id,
            'setType', s.set_type,
            'targetWeightKg', s.target_weight_kg,
            'repsMin', s.reps_min,
            'repsMax', s.reps_max,
            'rpe', s.rpe,
            'restSeconds', s.rest_seconds
          ) order by s.set_order)
          from public.routine_set_targets s
          where s.routine_exercise_id = e.id
        ), '[]'::jsonb)
      ) order by e.exercise_order)
      from public.routine_exercises e
      where e.routine_id = r.id
    ), '[]'::jsonb)
  ) order by r.updated_at desc, r.created_at desc), '[]'::jsonb)
  from public.routine_templates r
  where r.user_id = auth.uid();
$$;

create or replace function public.save_workout_routine(
  p_name text,
  p_notes text,
  p_program_id uuid,
  p_exercises jsonb
)
returns uuid
language plpgsql
security invoker
set search_path = ''
as $$
declare
  saved_routine_id uuid;
  saved_exercise_id uuid;
  exercise_item jsonb;
  exercise_position int;
begin
  if auth.uid() is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if nullif(trim(p_name), '') is null then
    raise exception using errcode = '22023', message = 'Routine name is required';
  end if;
  if jsonb_typeof(p_exercises) <> 'array' or jsonb_array_length(p_exercises) = 0 then
    raise exception using errcode = '22023', message = 'At least one exercise is required';
  end if;
  if p_program_id is not null and not exists (
    select 1 from public.programs p where p.id = p_program_id and p.user_id = auth.uid()
  ) then
    raise exception using errcode = '42501', message = 'Program not found';
  end if;

  insert into public.routine_templates (user_id, program_id, name, notes)
  values (auth.uid(), p_program_id, trim(p_name), nullif(trim(p_notes), ''))
  returning id into saved_routine_id;

  for exercise_item, exercise_position in
    select item, position::int
    from jsonb_array_elements(p_exercises) with ordinality parsed(item, position)
  loop
    if nullif(trim(exercise_item ->> 'exerciseName'), '') is null then
      raise exception using errcode = '22023', message = 'Every routine exercise needs a name';
    end if;
    if jsonb_typeof(exercise_item -> 'setTargets') <> 'array'
      or jsonb_array_length(exercise_item -> 'setTargets') = 0 then
      raise exception using errcode = '22023', message = 'Every exercise needs at least one set target';
    end if;

    insert into public.routine_exercises (
      routine_id, exercise_key, exercise_name, exercise_order, notes
    ) values (
      saved_routine_id,
      nullif(exercise_item ->> 'exerciseKey', ''),
      trim(exercise_item ->> 'exerciseName'),
      exercise_position,
      nullif(trim(exercise_item ->> 'notes'), '')
    ) returning id into saved_exercise_id;

    insert into public.routine_set_targets (
      routine_exercise_id, set_order, set_type, target_weight_kg,
      reps_min, reps_max, rpe, rest_seconds
    )
    select
      saved_exercise_id,
      position::int,
      coalesce(nullif(item ->> 'setType', ''), 'working'),
      nullif(item ->> 'targetWeightKg', '')::numeric,
      nullif(item ->> 'repsMin', '')::int,
      nullif(item ->> 'repsMax', '')::int,
      nullif(item ->> 'rpe', '')::numeric,
      nullif(item ->> 'restSeconds', '')::int
    from jsonb_array_elements(exercise_item -> 'setTargets') with ordinality parsed(item, position);
  end loop;

  return saved_routine_id;
end;
$$;

revoke all on function public.get_workout_routines() from public;
revoke all on function public.save_workout_routine(text, text, uuid, jsonb) from public;
grant execute on function public.get_workout_routines() to authenticated;
grant execute on function public.save_workout_routine(text, text, uuid, jsonb) to authenticated;
