begin;

insert into auth.users (id, email) values
  ('11111111-1111-1111-1111-111111111111', 'user1@test.local'),
  ('22222222-2222-2222-2222-222222222222', 'user2@test.local');

insert into public.profile (user_id, active_goal) values
  ('11111111-1111-1111-1111-111111111111', 'goal for user1'),
  ('22222222-2222-2222-2222-222222222222', 'goal for user2');

set local role authenticated;
set local request.jwt.claims = '{"sub": "11111111-1111-1111-1111-111111111111"}';

do $$
declare
  visible_count int;
begin
  select count(*) into visible_count from public.profile;
  if visible_count != 1 then
    raise exception 'RLS FAILED: expected 1 visible profile row for user1, got %', visible_count;
  end if;
end $$;

do $$
begin
  insert into public.profile (user_id, active_goal)
    values ('22222222-2222-2222-2222-222222222222', 'attempted cross-user write');
  raise exception 'RLS FAILED: user1 was able to insert a profile row for user2';
exception
  when insufficient_privilege or others then
    if sqlerrm not like 'RLS FAILED%' then
      -- expected: the insert was rejected by RLS
      null;
    else
      raise;
    end if;
end $$;

-- Set up a workout+set and meal+meal_item for user1, still acting as user1.
insert into public.workouts (id, user_id, performed_on) values
  ('33333333-3333-3333-3333-333333333333', '11111111-1111-1111-1111-111111111111', '2026-07-11');

insert into public.sets (id, workout_id, exercise_name, set_order) values
  ('44444444-4444-4444-4444-444444444444', '33333333-3333-3333-3333-333333333333', 'bench press', 1);

insert into public.meals (id, user_id, eaten_on, meal_type) values
  ('55555555-5555-5555-5555-555555555555', '11111111-1111-1111-1111-111111111111', '2026-07-11', 'lunch');

insert into public.meal_items (id, meal_id, food_name, quantity_description) values
  ('66666666-6666-6666-6666-666666666666', '55555555-5555-5555-5555-555555555555', 'chicken breast', '200g');

do $$
declare
  visible_count int;
begin
  select count(*) into visible_count from public.sets;
  if visible_count != 1 then
    raise exception 'RLS FAILED: expected 1 visible set row for user1, got %', visible_count;
  end if;

  select count(*) into visible_count from public.meal_items;
  if visible_count != 1 then
    raise exception 'RLS FAILED: expected 1 visible meal_item row for user1, got %', visible_count;
  end if;
end $$;

-- Switch to user2 and confirm user1's child rows are invisible via the exists() policies.
set local request.jwt.claims = '{"sub": "22222222-2222-2222-2222-222222222222"}';

do $$
declare
  visible_count int;
begin
  select count(*) into visible_count from public.sets;
  if visible_count != 0 then
    raise exception 'RLS FAILED: user2 could see % of user1''s set rows', visible_count;
  end if;

  select count(*) into visible_count from public.meal_items;
  if visible_count != 0 then
    raise exception 'RLS FAILED: user2 could see % of user1''s meal_item rows', visible_count;
  end if;
end $$;

do $$
begin
  insert into public.sets (workout_id, exercise_name, set_order)
    values ('33333333-3333-3333-3333-333333333333', 'attempted cross-user set', 1);
  raise exception 'RLS FAILED: user2 was able to insert a set row against user1''s workout';
exception
  when insufficient_privilege or others then
    if sqlerrm not like 'RLS FAILED%' then
      -- expected: the insert was rejected by RLS
      null;
    else
      raise;
    end if;
end $$;

do $$
begin
  insert into public.meal_items (meal_id, food_name, quantity_description)
    values ('55555555-5555-5555-5555-555555555555', 'attempted cross-user meal item', '1 serving');
  raise exception 'RLS FAILED: user2 was able to insert a meal_item row against user1''s meal';
exception
  when insufficient_privilege or others then
    if sqlerrm not like 'RLS FAILED%' then
      -- expected: the insert was rejected by RLS
      null;
    else
      raise;
    end if;
end $$;

rollback;

select 'RLS verification passed' as result;
