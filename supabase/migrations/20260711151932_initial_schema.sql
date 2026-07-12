create table public.profile (
  user_id uuid primary key references auth.users(id) on delete cascade,
  ethnicity text,
  dietary_pattern text,
  body_composition_baseline jsonb,
  family_health_history text,
  active_goal text,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create table public.biomarkers (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  recorded_on date not null,
  markers jsonb not null,
  notes text,
  created_at timestamptz not null default now()
);

create table public.programs (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  name text not null,
  description text not null,
  starts_on date not null,
  ends_on date,
  is_active boolean not null default true,
  created_at timestamptz not null default now()
);

create table public.workouts (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  program_id uuid references public.programs(id) on delete set null,
  performed_on date not null,
  raw_text text,
  notes text,
  created_at timestamptz not null default now()
);

create table public.sets (
  id uuid primary key default gen_random_uuid(),
  workout_id uuid not null references public.workouts(id) on delete cascade,
  exercise_name text not null,
  set_order int not null,
  weight_kg numeric,
  reps int,
  rpe numeric,
  confidence text not null default 'confident',
  created_at timestamptz not null default now()
);

create table public.health_connect_activity (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  source_record_id text not null,
  activity_type text not null,
  started_at timestamptz not null,
  ended_at timestamptz,
  value jsonb not null,
  linked_workout_id uuid references public.workouts(id) on delete set null,
  created_at timestamptz not null default now(),
  unique (user_id, source_record_id)
);

create table public.meals (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  eaten_on date not null,
  meal_type text not null,
  raw_text text,
  created_at timestamptz not null default now()
);

create table public.meal_items (
  id uuid primary key default gen_random_uuid(),
  meal_id uuid not null references public.meals(id) on delete cascade,
  food_name text not null,
  quantity_description text not null,
  calories_kcal numeric,
  protein_g numeric,
  carbs_g numeric,
  fat_g numeric,
  confidence text not null default 'confident',
  created_at timestamptz not null default now()
);

create table public.ai_reviews (
  id uuid primary key default gen_random_uuid(),
  user_id uuid not null references auth.users(id) on delete cascade,
  review_type text not null,
  period_start date not null,
  period_end date not null,
  content text not null,
  created_at timestamptz not null default now()
);

create index workouts_user_date_idx on public.workouts (user_id, performed_on desc);
create index meals_user_date_idx on public.meals (user_id, eaten_on desc);
create index health_connect_activity_user_started_idx on public.health_connect_activity (user_id, started_at desc);
create index ai_reviews_user_period_idx on public.ai_reviews (user_id, period_start desc);
