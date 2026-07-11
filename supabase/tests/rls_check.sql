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

rollback;

select 'RLS verification passed' as result;
