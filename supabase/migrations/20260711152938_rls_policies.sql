alter table public.profile enable row level security;
create policy "profile_select_own" on public.profile for select using (auth.uid() = user_id);
create policy "profile_insert_own" on public.profile for insert with check (auth.uid() = user_id);
create policy "profile_update_own" on public.profile for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "profile_delete_own" on public.profile for delete using (auth.uid() = user_id);

alter table public.biomarkers enable row level security;
create policy "biomarkers_select_own" on public.biomarkers for select using (auth.uid() = user_id);
create policy "biomarkers_insert_own" on public.biomarkers for insert with check (auth.uid() = user_id);
create policy "biomarkers_update_own" on public.biomarkers for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "biomarkers_delete_own" on public.biomarkers for delete using (auth.uid() = user_id);

alter table public.programs enable row level security;
create policy "programs_select_own" on public.programs for select using (auth.uid() = user_id);
create policy "programs_insert_own" on public.programs for insert with check (auth.uid() = user_id);
create policy "programs_update_own" on public.programs for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "programs_delete_own" on public.programs for delete using (auth.uid() = user_id);

alter table public.workouts enable row level security;
create policy "workouts_select_own" on public.workouts for select using (auth.uid() = user_id);
create policy "workouts_insert_own" on public.workouts for insert with check (auth.uid() = user_id);
create policy "workouts_update_own" on public.workouts for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "workouts_delete_own" on public.workouts for delete using (auth.uid() = user_id);

alter table public.health_connect_activity enable row level security;
create policy "hc_activity_select_own" on public.health_connect_activity for select using (auth.uid() = user_id);
create policy "hc_activity_insert_own" on public.health_connect_activity for insert with check (auth.uid() = user_id);
create policy "hc_activity_update_own" on public.health_connect_activity for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "hc_activity_delete_own" on public.health_connect_activity for delete using (auth.uid() = user_id);

alter table public.meals enable row level security;
create policy "meals_select_own" on public.meals for select using (auth.uid() = user_id);
create policy "meals_insert_own" on public.meals for insert with check (auth.uid() = user_id);
create policy "meals_update_own" on public.meals for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "meals_delete_own" on public.meals for delete using (auth.uid() = user_id);

alter table public.ai_reviews enable row level security;
create policy "ai_reviews_select_own" on public.ai_reviews for select using (auth.uid() = user_id);
create policy "ai_reviews_insert_own" on public.ai_reviews for insert with check (auth.uid() = user_id);
create policy "ai_reviews_update_own" on public.ai_reviews for update using (auth.uid() = user_id) with check (auth.uid() = user_id);
create policy "ai_reviews_delete_own" on public.ai_reviews for delete using (auth.uid() = user_id);

alter table public.sets enable row level security;
create policy "sets_select_own" on public.sets for select using (
  exists (select 1 from public.workouts w where w.id = sets.workout_id and w.user_id = auth.uid())
);
create policy "sets_insert_own" on public.sets for insert with check (
  exists (select 1 from public.workouts w where w.id = sets.workout_id and w.user_id = auth.uid())
);
create policy "sets_update_own" on public.sets for update using (
  exists (select 1 from public.workouts w where w.id = sets.workout_id and w.user_id = auth.uid())
) with check (
  exists (select 1 from public.workouts w where w.id = sets.workout_id and w.user_id = auth.uid())
);
create policy "sets_delete_own" on public.sets for delete using (
  exists (select 1 from public.workouts w where w.id = sets.workout_id and w.user_id = auth.uid())
);

alter table public.meal_items enable row level security;
create policy "meal_items_select_own" on public.meal_items for select using (
  exists (select 1 from public.meals m where m.id = meal_items.meal_id and m.user_id = auth.uid())
);
create policy "meal_items_insert_own" on public.meal_items for insert with check (
  exists (select 1 from public.meals m where m.id = meal_items.meal_id and m.user_id = auth.uid())
);
create policy "meal_items_update_own" on public.meal_items for update using (
  exists (select 1 from public.meals m where m.id = meal_items.meal_id and m.user_id = auth.uid())
) with check (
  exists (select 1 from public.meals m where m.id = meal_items.meal_id and m.user_id = auth.uid())
);
create policy "meal_items_delete_own" on public.meal_items for delete using (
  exists (select 1 from public.meals m where m.id = meal_items.meal_id and m.user_id = auth.uid())
);

-- Grant basic permissions to authenticated role (RLS policies enforce row-level access)
grant usage on schema public to authenticated;
grant select, insert, update, delete on public.profile to authenticated;
grant select, insert, update, delete on public.biomarkers to authenticated;
grant select, insert, update, delete on public.programs to authenticated;
grant select, insert, update, delete on public.workouts to authenticated;
grant select, insert, update, delete on public.sets to authenticated;
grant select, insert, update, delete on public.health_connect_activity to authenticated;
grant select, insert, update, delete on public.meals to authenticated;
grant select, insert, update, delete on public.meal_items to authenticated;
grant select, insert, update, delete on public.ai_reviews to authenticated;
