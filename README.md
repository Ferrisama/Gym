# Gym

Gym is a personal Android fitness and nutrition journal built with Kotlin, Jetpack
Compose, Health Connect, and Supabase. It combines detailed user-entered workouts with
activity recorded by fitness apps and wearables while retaining the source of every
measurement.

## Current Features

- Health Connect access for exercise sessions, steps, distance, speed, heart rate,
  calories, and sleep.
- Historical Health Connect imports with source attribution for Fit, Nothing X, and
  other providers.
- Canonical activity reconciliation that prevents defensible cross-provider overlaps
  from being counted twice.
- Monthly activity calendar with Calories and Training time modes.
- Day-grouped history containing workouts, Health Connect activity, and meals.
- Structured strength-workout entry with exercise search, set duplication, weight,
  repetitions, and RPE.
- Curated exercise catalogue filtered by the equipment available in the user's gym.
- Optional natural-language workout and meal parsing through a Supabase Edge Function.
- Editable structured results before saving.
- Profile, workout-program, body-composition, and biomarker records.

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
  |-- Workouts, sets, meals, programs, and profile data
  `-- Natural-language parsing function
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

## Requirements

- JDK 17
- Android SDK with API 37
- Android device or emulator running API 26 or newer
- Health Connect on the test device for health-data features
- A Supabase project
- Supabase CLI for applying database migrations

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
SUPABASE_EMAIL=your-account-email
SUPABASE_PASSWORD=your-account-password
```

`android/local.properties` and `supabase/functions/.env` are intentionally ignored and
must never be committed.

The current silent-login flow embeds the configured account credentials in the debug
APK. This is acceptable only for a personal sideloaded build. Replace it with an
interactive authentication flow before distributing the application.

## Database Setup

Link the local Supabase directory and apply all migrations:

```bash
supabase link --project-ref your-project-ref
supabase db push
```

The migrations create the schema, row-level security policies, application RPCs,
Health Connect history storage, canonical activity sessions, gym-equipment selection,
and normalized exercise keys.

Configure the parsing Edge Function separately if natural-language logging is needed.
Structured workout entry and Health Connect history do not depend on AI parsing.

## Build And Test

```bash
cd android
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Install on a connected Android device with USB debugging enabled:

```bash
./gradlew installDebug
```

After installation, grant the requested Health Connect read permissions from the app's
Health data screen.

## Data Principles

- Sensor measurements, user-entered facts, and estimated values remain distinguishable.
- Imported provider records are preserved even after reconciliation.
- Activity calories and food calories are displayed separately.
- Generic Health Connect strength sessions never imply exercises, sets, or repetitions
  that the user did not enter.
- Calendar and dashboard totals use canonical sessions rather than raw provider rows.

## Next Development Block

- Add workout start/end times.
- Match detailed workouts with overlapping Health Connect strength sessions.
- Display combined sensor metrics and user-entered sets as one enriched session.
- Add incremental foreground and background Health Connect synchronization.
- Add a complete session-detail screen.

## Status

The project is under active development as a personal-use application. It is not yet
prepared for public distribution or medical decision-making.
