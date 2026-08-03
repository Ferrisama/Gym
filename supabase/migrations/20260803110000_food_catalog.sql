create table if not exists public.food_catalog (
  id uuid primary key default gen_random_uuid(),
  source text not null,
  source_id text,
  food_key text not null unique,
  name text not null,
  default_unit text not null,
  serving_description text not null,
  calories_kcal numeric not null,
  protein_g numeric not null,
  carbs_g numeric not null,
  fat_g numeric not null,
  search_text text generated always as (
    lower(name || ' ' || food_key || ' ' || coalesce(source_id, '') || ' ' || serving_description)
  ) stored,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

alter table public.food_catalog enable row level security;

create policy "Authenticated users can read food catalog"
  on public.food_catalog for select
  to authenticated
  using (true);

insert into public.food_catalog
  (source, source_id, food_key, name, default_unit, serving_description, calories_kcal, protein_g, carbs_g, fat_g)
values
  ('indb_seed', null, 'cooked_rice', 'Cooked rice', '100 g', '100 g', 130, 2.7, 28, 0.3),
  ('indb_seed', null, 'basmati_rice', 'Basmati rice', '100 g', '100 g cooked', 121, 3.5, 25, 0.4),
  ('indb_seed', null, 'jeera_rice', 'Jeera rice', '1 bowl', '1 bowl prepared', 260, 5, 45, 7),
  ('indb_seed', null, 'veg_pulao', 'Veg pulao', '1 bowl', '1 bowl prepared', 310, 7, 52, 9),
  ('indb_seed', null, 'chicken_biryani', 'Chicken biryani', '1 plate', '1 medium plate', 520, 24, 65, 18),
  ('indb_seed', null, 'roti', 'Roti', '1 piece', '1 medium roti', 110, 3, 22, 3),
  ('indb_seed', null, 'chapati', 'Chapati', '1 piece', '1 medium chapati', 105, 3, 21, 2.5),
  ('indb_seed', null, 'paratha', 'Paratha', '1 piece', '1 medium plain paratha', 260, 6, 36, 10),
  ('indb_seed', null, 'naan', 'Naan', '1 piece', '1 plain naan', 310, 9, 52, 8),
  ('indb_seed', null, 'dal', 'Dal', '1 bowl', '1 bowl', 180, 9, 28, 5),
  ('indb_seed', null, 'dal_tadka', 'Dal tadka', '1 bowl', '1 bowl', 230, 10, 30, 9),
  ('indb_seed', null, 'rajma', 'Rajma', '1 bowl', '1 bowl', 240, 12, 38, 5),
  ('indb_seed', null, 'chole', 'Chole', '1 bowl', '1 bowl', 280, 13, 42, 8),
  ('indb_seed', null, 'paneer', 'Paneer', '100 g', '100 g', 265, 18, 6, 20),
  ('indb_seed', null, 'palak_paneer', 'Palak paneer', '1 bowl', '1 bowl', 330, 17, 15, 23),
  ('indb_seed', null, 'paneer_bhurji', 'Paneer bhurji', '1 bowl', '1 bowl', 360, 22, 12, 26),
  ('indb_seed', null, 'chicken_breast', 'Chicken breast', '100 g', '100 g cooked', 165, 31, 0, 3.6),
  ('indb_seed', null, 'chicken_curry', 'Chicken curry', '1 bowl', '1 bowl', 320, 28, 8, 20),
  ('indb_seed', null, 'fish_curry', 'Fish curry', '1 bowl', '1 bowl', 260, 24, 6, 16),
  ('indb_seed', null, 'boiled_egg', 'Boiled egg', '1 piece', '1 large boiled egg', 78, 6.3, 0.6, 5.3),
  ('indb_seed', null, 'sunny_side_up', 'Sunny side up egg', '1 piece', '1 large egg cooked with light oil', 110, 6.5, 0.6, 8.8),
  ('indb_seed', null, 'omelette', 'Omelette', '1 piece', '2-egg plain omelette', 190, 13, 1.2, 15),
  ('indb_seed', null, 'whey_protein', 'Whey protein', '1 scoop', '1 scoop', 120, 24, 3, 2),
  ('indb_seed', null, 'banana', 'Banana', '1 piece', '1 medium banana', 105, 1.3, 27, 0.4),
  ('indb_seed', null, 'oats', 'Oats', '40 g', '40 g dry', 150, 5, 27, 3),
  ('indb_seed', null, 'pancake', 'Pancake', '1 piece', '1 medium pancake', 175, 4, 28, 6),
  ('indb_seed', null, 'curd', 'Curd', '100 g', '100 g', 98, 3.5, 4.7, 4.3),
  ('indb_seed', null, 'buttermilk', 'Buttermilk', '250 ml', '250 ml plain chaas', 80, 4, 8, 3),
  ('indb_seed', null, 'lassi', 'Lassi', '250 ml', '250 ml sweet lassi', 210, 7, 32, 6),
  ('indb_seed', null, 'milk', 'Milk', '250 ml', '250 ml', 150, 8, 12, 8),
  ('indb_seed', null, 'greek_yogurt', 'Greek yogurt', '100 g', '100 g plain', 97, 9, 3.6, 5),
  ('indb_seed', null, 'peanut_butter', 'Peanut butter', '1 tbsp', '1 tablespoon', 95, 3.5, 3, 8),
  ('indb_seed', null, 'apple', 'Apple', '1 piece', '1 medium apple', 95, 0.5, 25, 0.3),
  ('indb_seed', null, 'poha', 'Poha', '1 bowl', '1 bowl prepared', 250, 5, 45, 6),
  ('indb_seed', null, 'upma', 'Upma', '1 bowl', '1 bowl prepared', 230, 6, 38, 7),
  ('indb_seed', null, 'idli', 'Idli', '2 pieces', '2 medium idlis', 130, 4, 28, 1),
  ('indb_seed', null, 'dosa', 'Dosa', '1 piece', '1 plain dosa', 170, 4, 30, 4),
  ('indb_seed', null, 'masala_dosa', 'Masala dosa', '1 piece', '1 medium masala dosa', 330, 8, 52, 10),
  ('indb_seed', null, 'sambar', 'Sambar', '1 bowl', '1 bowl', 150, 6, 22, 5),
  ('indb_seed', null, 'vada', 'Vada', '1 piece', '1 medu vada', 135, 4, 16, 7),
  ('indb_seed', null, 'uttapam', 'Uttapam', '1 piece', '1 medium uttapam', 260, 7, 42, 8),
  ('indb_seed', null, 'dhokla', 'Dhokla', '4 pieces', '4 small pieces', 160, 6, 28, 3),
  ('indb_seed', null, 'aloo_sabzi', 'Aloo sabzi', '1 bowl', '1 bowl', 220, 4, 34, 8),
  ('indb_seed', null, 'mixed_veg_sabzi', 'Mixed veg sabzi', '1 bowl', '1 bowl', 180, 5, 20, 9),
  ('indb_seed', null, 'bhindi_sabzi', 'Bhindi sabzi', '1 bowl', '1 bowl', 170, 4, 16, 10),
  ('indb_seed', null, 'salad_kachumber', 'Kachumber salad', '1 bowl', '1 bowl', 45, 2, 9, 0.5)
on conflict (food_key) do update set
  name = excluded.name,
  default_unit = excluded.default_unit,
  serving_description = excluded.serving_description,
  calories_kcal = excluded.calories_kcal,
  protein_g = excluded.protein_g,
  carbs_g = excluded.carbs_g,
  fat_g = excluded.fat_g,
  updated_at = now();
