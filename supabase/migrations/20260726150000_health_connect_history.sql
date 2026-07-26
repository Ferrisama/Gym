alter table public.health_connect_activity
  add column record_type text not null default 'exercise_session',
  add column data_origin text,
  add column source_device text,
  add column last_modified_at timestamptz;

create or replace function public.import_health_connect_activities(p_activities jsonb)
returns integer
language plpgsql
security invoker
set search_path = ''
as $$
declare
  imported_count integer;
begin
  if auth.uid() is null then
    raise exception using errcode = '42501', message = 'Authentication required';
  end if;
  if jsonb_typeof(p_activities) <> 'array' then
    raise exception using errcode = '22023', message = 'Activities must be an array';
  end if;

  insert into public.health_connect_activity (
    user_id,
    source_record_id,
    record_type,
    activity_type,
    started_at,
    ended_at,
    value,
    data_origin,
    source_device,
    last_modified_at
  )
  select
    auth.uid(),
    item ->> 'sourceRecordId',
    coalesce(nullif(item ->> 'recordType', ''), 'exercise_session'),
    item ->> 'activityType',
    (item ->> 'startedAt')::timestamptz,
    nullif(item ->> 'endedAt', '')::timestamptz,
    coalesce(item -> 'value', '{}'::jsonb),
    nullif(item ->> 'dataOrigin', ''),
    nullif(item ->> 'sourceDevice', ''),
    nullif(item ->> 'lastModifiedAt', '')::timestamptz
  from jsonb_array_elements(p_activities) item
  where nullif(item ->> 'sourceRecordId', '') is not null
    and nullif(item ->> 'activityType', '') is not null
    and nullif(item ->> 'startedAt', '') is not null
  on conflict (user_id, source_record_id) do update set
    record_type = excluded.record_type,
    activity_type = excluded.activity_type,
    started_at = excluded.started_at,
    ended_at = excluded.ended_at,
    value = excluded.value,
    data_origin = excluded.data_origin,
    source_device = excluded.source_device,
    last_modified_at = excluded.last_modified_at;

  get diagnostics imported_count = row_count;
  return imported_count;
end;
$$;

create or replace function public.get_health_activities(p_since date)
returns jsonb
language sql
stable
security invoker
set search_path = ''
as $$
  select coalesce(jsonb_agg(jsonb_build_object(
    'id', a.id,
    'sourceRecordId', a.source_record_id,
    'recordType', a.record_type,
    'activityType', a.activity_type,
    'startedAt', a.started_at,
    'endedAt', a.ended_at,
    'value', a.value,
    'dataOrigin', a.data_origin,
    'sourceDevice', a.source_device,
    'lastModifiedAt', a.last_modified_at,
    'createdAt', a.created_at
  ) order by a.started_at desc), '[]'::jsonb)
  from public.health_connect_activity a
  where a.user_id = auth.uid()
    and a.started_at >= p_since::timestamptz;
$$;

revoke all on function public.import_health_connect_activities(jsonb) from public;
revoke all on function public.get_health_activities(date) from public;
grant execute on function public.import_health_connect_activities(jsonb) to authenticated;
grant execute on function public.get_health_activities(date) to authenticated;
