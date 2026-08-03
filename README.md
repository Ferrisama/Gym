# Gym

Gym is a personal Android fitness and nutrition journal built with Kotlin, Jetpack
Compose, Health Connect, and Supabase. It combines detailed user-entered workouts with
activity recorded by fitness apps and wearables while retaining the source of every
measurement. The app is currently optimized for personal testing, Indian food logging,
structured strength training, and AI-assisted review.

## Current Features

- Health Connect access for exercise sessions, steps, distance, speed, heart rate,
  calories, and sleep.
- Historical Health Connect imports with source attribution for Fit, Nothing X, and
  other providers.
- Canonical activity reconciliation that prevents defensible cross-provider overlaps
  from being counted twice.
- Monthly history calendar with calories burnt and calories consumed modes.
- Day-grouped history containing workouts, Health Connect activity, and meals.
- Structured strength-workout entry with exercise search, set duplication, weight,
  repetitions, and RPE.
- Workout routines/plans with exercise targets, set targets, rest targets, and active
  workout logging.
- Detailed workout session view with linked Health Connect sensor summaries.
- Curated exercise catalogue filtered by the equipment available in the user's gym.
- Quick meal builder with Indian staples and Supabase-backed food search.
- USDA FoodData Central fallback search through a server-side Edge Function.
- Optional natural-language workout and meal parsing through a Supabase Edge Function.
- AI coach summaries for weekly/monthly training and nutrition patterns.
- Editable structured results before saving.
- Guided profile fields with ethnicity/phenotype context, calculated BMI/body-fat
  estimates, workout-program, body-composition, and biomarker records.
- Android backup/data extraction disabled for safer sideload testing.

## Architecture

```text
Android app (Kotlin + Compose)
  |-- Supabase Auth
  |-- Supabase PostgREST RPCs
  |-- Supabase Edge Functions
  `-- Android Health Connect

Supabase
  |-- PostgreSQL schema and RLS policies
  |-- Canonical activity sessions
  |-- Workouts, routines, sets, meals, food catalogue, programs, and profile data
  |-- Natural-language parsing function
  |-- AI coach summary function
  `-- Food search function
```

Raw Health Connect provider records are retained separately from canonical activity
sessions. Detailed workouts can therefore be linked to sensor summaries later without
discarding or fabricating source data.

## Repository Layout

```text
android/                  Native Android application
supabase/                 Supabase configuration, migrations, and Edge Functions
docs/superpowers/         Product specifications and implementation plans
```

## Supabase Edge Functions

- `parse-log` parses natural-language workout and meal logs with Anthropic.
- `coach-summary` summarizes aggregate weekly/monthly training and nutrition data.
- `food-search` searches the Supabase Indian food catalogue first and USDA FoodData
  Central second when `FDC_API_KEY` is configured.

Server-side secrets:

```bash
supabase secrets set ANTHROPIC_API_KEY=your_anthropic_key
supabase secrets set FDC_API_KEY=your_usda_fdc_key
```

Do not put these keys in Android config or commit them to git.

## Requirements

- JDK 17
- Android SDK with API 37
- Android device or emulator running API 26 or newer
- Health Connect on the test device for health-data features
- A Supabase project
- Supabase CLI for applying database migrations and deploying Edge Functions
- Anthropic API key for AI parsing/coaching
- USDA FoodData Central API key for USDA fallback food search

## Local Configuration

Create the ignored Android configuration file:

```bash
cp android/local.properties.example android/local.properties
```

Fill in the Android SDK location and Supabase values:

```properties
sdk.dir=/path/to/Android/sdk
SUPABASE_URL=https://your-project-ref.supabase.co
SUPABASE_ANON_KEY=your-anon-key
```

`android/local.properties` and `supabase/functions/.env` are intentionally ignored and
must never be committed.

The Android app uses interactive Supabase email/password sign-in. Keep account
passwords out of `local.properties`; only the project URL and anon key belong in the
APK.

## Database Setup

Link the local Supabase directory and apply all migrations:

```bash
supabase link --project-ref your-project-ref
supabase db push
```

The migrations create the schema, row-level security policies, application RPCs,
Health Connect history storage, canonical activity sessions, gym-equipment selection,
normalized exercise keys, workout routines, enriched workout sessions, and the food
catalogue table.

Deploy Edge Functions after setting the required secrets:

```bash
supabase functions deploy parse-log
supabase functions deploy coach-summary
supabase functions deploy food-search
```

Structured workout entry, quick meal fallback foods, and Health Connect history do not
depend on AI or USDA being available.

## Build And Test

```bash
cd android
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Supabase function tests:

```bash
deno test supabase/functions/food-search/handler.test.ts \
  supabase/functions/coach-summary/handler.test.ts \
  supabase/functions/parse-log/handler.test.ts \
  supabase/functions/parse-log/claude.test.ts
```

Install on a connected Android device with USB debugging enabled:

```bash
./gradlew installDebug
```

After installation, grant the requested Health Connect read permissions from the app's
Health data screen.

For manual tester distribution, share the generated APK from:

```text
android/app/build/outputs/apk/debug/app-debug.apk
```

The debug APK is for sideload testing only. Testers need an account in the connected
Supabase project and must sign in with email/password inside the app.

## Data Principles

- Sensor measurements, user-entered facts, and estimated values remain distinguishable.
- Imported provider records are preserved even after reconciliation.
- Activity calories and food calories are displayed separately.
- Generic Health Connect strength sessions never imply exercises, sets, or repetitions
  that the user did not enter.
- Calendar and dashboard totals use canonical sessions rather than raw provider rows.
- External food/AI APIs are called only from Supabase Edge Functions, never directly
  from the APK.

## Next Development Block

- Add explicit daily targets: calories, protein, training days, steps, and rest rules.
- Add notifications when calorie budgets are exceeded or daily targets are missed.
- Import a fuller licensed Indian Nutrient Databank dataset into `food_catalog`.
- Add barcode/product lookup for packaged foods.
- Add cached food details using USDA `GET /food/{fdcId}` and batch hydration using
  `POST /foods`.
- Add incremental foreground and background Health Connect synchronization.

## Status

The project is under active development as a personal-use application. It is not yet
prepared for public distribution or medical decision-making.
