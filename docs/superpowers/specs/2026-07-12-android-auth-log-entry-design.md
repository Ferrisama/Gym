# Android App Shell — Auth + Natural-Language Logging — Design

**Date:** 2026-07-12
**Status:** Approved for planning
**Parent spec:** `docs/superpowers/specs/2026-07-11-gym-app-design.md`

## Purpose

The first Android UI slice for the personal fitness & nutrition coach app. Scope is
deliberately narrow: get a real, on-device screen that can send a natural-language log
entry to the already-deployed `parse-log` Edge Function and show the structured result —
nothing more. Persistence-after-confirmation, the AI coach, the dashboard/timeline, and
Health Connect integration are separate, later slices (per the parent spec's "explicitly
out of scope" list and the backend-foundation plan's own scope note).

This slice exists to validate the real Android ↔ Supabase ↔ Claude path end-to-end on a
physical device, before building anything else on top of it.

## Out of scope for this slice

- Saving confirmed entries to the database (`workouts`/`sets`/`meals`/`meal_items` inserts).
- Editing individual parsed fields before confirming (view-only; discard-and-retype instead).
- A visible login screen.
- AI coach, dashboard/timeline, Health Connect — all untouched by this slice.

## Architecture

- New `android/` Gradle project (Kotlin, Jetpack Compose, single-activity) added to this
  repo alongside `supabase/`.
- `minSdk 26`, `targetSdk` latest stable at implementation time.
- Networking/auth via the official `supabase-kt` Kotlin multiplatform client — handles
  session persistence/refresh, and is used to invoke the deployed `parse-log` Edge
  Function. Chosen over raw Retrofit/Ktor because upcoming slices (persistence, coach
  review, timeline) all need the same auth + Postgrest + Functions plumbing; building it
  once now avoids rework.
- Standard modern Android architecture: `ViewModel` + `StateFlow`, screens as Compose
  functions observing UI state.

## Auth flow (no login screen)

- This is a single-user personal app; a login UI is unnecessary ceremony.
- On launch, check for a persisted Supabase session via `supabase-kt`'s built-in session
  storage.
  - If a session exists, proceed straight to the log entry screen (silent auto-refresh
    handled by `supabase-kt`).
  - If none exists (first run), sign in using credentials baked into a gitignored local
    config file (`local.properties` or similar) at build time, surfaced via `BuildConfig`.
    The raw credentials are used once to obtain a session, then the session is persisted by
    `supabase-kt`'s default Android session storage (app-private `SharedPreferences`, not
    encrypted — the OS sandbox already keeps other apps from reading it on a non-shared,
    non-rooted personal device, so added encryption isn't warranted here). Plaintext
    credentials from `BuildConfig` are not kept around after that first sign-in.
- The account itself (email/password, profile row) already exists in the live Supabase
  project from earlier backend verification work — this slice does not create it.

## Screens

### 1. Splash / loading state
Shown briefly while the stored-session check (and first-run silent sign-in, if needed)
resolves. Transitions automatically to the log entry screen.

### 2. Log entry screen
- Workout/meal toggle.
- Date field, defaults to today.
- Multi-line text field for the raw natural-language entry.
- "Parse" button — calls `parse-log` with the current session's access token, passing
  `{ logType, rawText, date }` per the existing `ParseRequest` shape in
  `supabase/functions/parse-log/types.ts`.
- While the request is in flight, the button shows a loading state and the text field is
  disabled.

### 3. Result screen (review)
- Displays the parsed structured result read-only:
  - Workout: list of sets (exercise name, weight, reps, RPE).
  - Meal: meal type + list of items (food name, quantity description, calories, protein,
    carbs, fat).
- Any field with `confidence: "uncertain"` is visually flagged (e.g. amber background or
  icon on that row), per the parent spec's ambiguous-parsing requirement.
- Two actions:
  - **Confirm** — shows a success state (e.g. a checkmark/snackbar). No database write;
    persistence is a later slice.
  - **Discard** — returns to the log entry screen with the original raw text preserved in
    the input field, so the user can edit and re-submit.

## Error handling

- **`parse-log` returns an error status (e.g. 502 from a failed Claude call) or the
  network request fails/times out**: show an inline, non-blocking error on the log entry
  screen with a retry action. The raw text the user typed is never cleared, per the parent
  spec's "a failed AI call never blocks logging" principle.
- **Silent sign-in fails on first run** (e.g. bad stored credentials, account issue): show
  a blocking full-screen error, since there is no login UI to fall back to and this
  indicates a real configuration problem, not a transient failure.
- **Session refresh fails on a later launch**: same blocking error treatment as above —
  this is unexpected for a single stored account and warrants surfacing rather than silent
  retry.

## Testing

- **Unit tests (JVM, no Android framework dependency)**: the `parse-log` API request/
  response mapping (building the request body, parsing the `ParseResult` response,
  mapping HTTP error statuses to the app's error states), and the uncertain-field
  highlighting logic.
- **Manual verification**: run on your physical Android device via USB (debugging already
  available — Android Studio and SDK are installed). Compose UI test automation is not set
  up for this slice; the screen surface is small enough that manual verification is
  proportionate, and automated Compose UI tests can be added later if the screen count
  grows.
