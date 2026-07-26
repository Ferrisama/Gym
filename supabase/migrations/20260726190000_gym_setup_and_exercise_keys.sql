create table public.user_gym_equipment (
  user_id uuid not null references auth.users(id) on delete cascade,
  equipment_key text not null,
  created_at timestamptz not null default now(),
  primary key (user_id, equipment_key),
  check (equipment_key ~ '^[a-z0-9_]+$')
);

alter table public.user_gym_equipment enable row level security;
create policy "gym_equipment_select_own"
  on public.user_gym_equipment for select using (auth.uid() = user_id);
create policy "gym_equipment_insert_own"
  on public.user_gym_equipment for insert with check (auth.uid() = user_id);
create policy "gym_equipment_delete_own"
  on public.user_gym_equipment for delete using (auth.uid() = user_id);
grant select, insert, delete on public.user_gym_equipment to authenticated;

alter table public.sets add column exercise_key text;

create or replace function public.normalize_exercise_key(p_name text)
returns text
language sql
immutable
strict
set search_path = ''
as $$
  select trim(both '_' from regexp_replace(lower(trim(p_name)), '[^a-z0-9]+', '_', 'g'));
$$;

create or replace function public.set_normalized_exercise_key()
returns trigger
language plpgsql
set search_path = ''
as $$
begin
  new.exercise_key := public.normalize_exercise_key(new.exercise_name);
  return new;
end;
$$;

create trigger sets_normalize_exercise_key
before insert or update of exercise_name on public.sets
for each row execute function public.set_normalized_exercise_key();

update public.sets
set exercise_key = public.normalize_exercise_key(exercise_name)
where exercise_key is null;

alter table public.sets alter column exercise_key set not null;
create index sets_exercise_key_idx on public.sets (exercise_key);

create or replace function public.get_gym_equipment()
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select coalesce(jsonb_agg(e.equipment_key order by e.equipment_key), '[]'::jsonb)
  from public.user_gym_equipment e
  where e.user_id = auth.uid();
$$;

create or replace function public.save_gym_equipment(p_equipment_keys jsonb)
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
  if jsonb_typeof(p_equipment_keys) <> 'array' then
    raise exception using errcode = '22023', message = 'Equipment must be an array';
  end if;

  delete from public.user_gym_equipment where user_id = auth.uid();
  insert into public.user_gym_equipment (user_id, equipment_key)
  select auth.uid(), value
  from jsonb_array_elements_text(p_equipment_keys) selected(value)
  where value ~ '^[a-z0-9_]+$'
  on conflict do nothing;

  get diagnostics saved_count = row_count;
  return saved_count;
end;
$$;

revoke all on function public.normalize_exercise_key(text) from public;
revoke all on function public.get_gym_equipment() from public;
revoke all on function public.save_gym_equipment(jsonb) from public;
grant execute on function public.normalize_exercise_key(text) to authenticated;
grant execute on function public.get_gym_equipment() to authenticated;
grant execute on function public.save_gym_equipment(jsonb) to authenticated;
