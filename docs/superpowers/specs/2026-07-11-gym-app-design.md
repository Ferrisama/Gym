# Personal Fitness & Nutrition Coach App — Design

**Date:** 2026-07-11
**Status:** Approved for planning
**Scope:** Personal use, single user (the app's owner), not commercial

## Purpose

A personal fitness and nutrition tracking app that goes beyond passive logging. The
standout feature is an AI coach (Claude) that reviews actual logged history (workouts,
meals, Health Connect activity) and produces forward-looking guidance — "here's what
happened, here's what's left out, here's the plan for tomorrow/next week" — rather than
just displaying stats or answering questions in a chat window.

Distinguishing factors from generic fitness apps (MyFitnessPal, Strong, Hevy, etc.):

- Natural-language logging of Indian meals, handled by Claude's general knowledge
  instead of a US-centric barcode/nutrition database that handles Indian dishes poorly.
- An AI coach that actively reviews history and plans forward, calibrated to the user's
  ethnicity/phenotype (South Asian) rather than generic Western defaults.
- A single unified timeline (workouts, meals, Health Connect activity, AI reviews) instead
  of siloed tabs.

## Platforms

- **Android**: native app (Kotlin, Jetpack Compose). Primary logging surface; integrates
  with Health Connect for auto-imported activity.
- **Mac**: accessed via browser (responsive web app), not a separate native Mac app.
- **Sync**: automatic, since both clients read/write the same backend database. No custom
  sync logic required.

## Language stack

- **Kotlin** (Jetpack Compose) — Android app.
- **TypeScript** — web app (React) and Supabase Edge Functions (Deno-based, TypeScript
  native). Using one language across the web app and backend glue code minimizes context
  switching for a solo, non-expert builder.
- Rust/Go considered and rejected: the actual latency bottleneck is the Claude API
  round-trip and personal-scale Postgres queries, not compute — a compiled systems
  language buys no real performance benefit here, and would require self-hosting a
  backend service instead of using Supabase's managed Edge Functions.

## Architecture

- **Backend**: Supabase (managed Postgres + auth + file storage). Both the Android app
  and the web app talk directly to the same database (via Supabase client SDKs, secured
  with row-level security), which is what makes sync automatic rather than something we
  build.
- **AI calls**: A Supabase Edge Function holds the Anthropic API key server-side and
  handles (a) natural-language parsing of logged entries into structured data, and
  (b) generating daily/weekly coach reviews and plans. The API key never lives in either
  client app.
- Chosen over Firebase/Firestore because the AI coach's core job — reasoning over trends
  across workouts, meals, and biomarkers over time — is naturally relational, and
  Postgres/SQL fits that much better than a NoSQL document store. Offline-first sync
  (Firestore's main advantage) is not needed: logging happens after the fact (post-gym,
  post-meal), not live during activity, so occasional connectivity is sufficient.
- Chosen over a fully custom backend because personal-scale use doesn't justify the extra
  maintenance burden (server security, uptime, deployment) of running your own service.

## Data model

Core Postgres tables (via Supabase):

- **profile** — ethnicity/phenotype context, dietary pattern (e.g. vegetarian), body
  composition baseline, family health history, active goal. Feeds every AI coach call so
  targets are phenotype-calibrated (e.g. South Asian body-fat/insulin-resistance
  thresholds, awareness of common vegetarian-diet deficiencies like B12/iron/vitamin D)
  rather than generic Western defaults.
- **biomarkers** — periodic lab entries (date + values: HbA1c, lipid panel, B12, vitamin
  D, iron, etc.), entered manually (~once/year), factored into AI coach reasoning when
  present.
- **programs** — the structured workout program the user brings (split description,
  active date range). The AI coach adjusts within this program; it does not design or
  replace it in v1.
- **workouts** / **sets** — logged sessions and individual sets (exercise, weight, reps,
  optional RPE).
- **health_connect_activity** — raw imported Health Connect data (steps, auto-detected
  sessions, active calories), stored separately from manually-logged workouts/sets so the
  two can be reconciled rather than one overwriting the other.
- **meals** / **meal_items** — logged meals (date, time, meal type) and their parsed food
  items with estimated macros (calories/protein/carbs/fat).
- **ai_reviews** — saved daily/weekly coach output (review + plan text), linked to a date
  range, so the timeline shows a persistent history of coach guidance rather than
  regenerating it each time it's viewed.

## Feature: natural-language logging

1. User types a free-text entry, e.g. *"chest day - bench 4x8 70kg, incline db press
   3x10 20kg. lunch: 3 roti, dal, palak paneer, small rice."*
2. The app sends this text to the Edge Function, which prompts Claude to parse it into
   structured sets and meal items with estimated macros. Claude's general knowledge of
   Indian dishes is used directly — no separate nutrition database or API is needed.
3. The app displays the parsed structured result (e.g. "bench press 4x8 @ 70kg", "dal
   ~180kcal 12g protein") for the user to review and correct before saving.
4. This confirm-before-save step exists because macro/quantity estimates from an LLM are
   estimation, not lookup — a lightweight review step prevents silently wrong data from
   feeding trend analysis and the AI coach's later reasoning.

## Feature: AI coach (review & planning)

- **Trigger**: on-demand (a "Coach" section in the app), optionally pre-generated each
  morning.
- **Daily review**: summarizes the previous day against the active program and nutrition
  targets, and produces today's guidance:
  - **Concrete** when today is a scheduled program day — e.g. exact next-progression
    sets/reps/weight, based on the user's last performance on that exercise.
  - **Directional** when the guidance is about closing gaps — e.g. "protein has been low
    this week, prioritize it," "you've missed leg day twice."
- **Weekly review**: summarizes adherence to the program, nutrition trends, and flags
  what's been left out (untrained muscle groups, skipped sessions, nutrient gaps).
  Proposes adjustments for the coming week *within* the existing program — the AI does
  not redesign the program from scratch in v1.
- **Personalization**: every coach call includes the user's profile (ethnicity/phenotype,
  dietary pattern, biomarkers if present) as context, so recommendations and thresholds
  are calibrated rather than generic.
- Reviews are persisted (`ai_reviews`) and appear in the timeline as their own entries.

## Feature: Health Connect integration

- The Android app requests Health Connect permissions (steps, workout sessions, active
  calories) and pulls new records on app open.
- **Reconciliation**: if a Health Connect session overlaps in time with a manually-logged
  workout, they are linked — Health Connect enriches the manual log (e.g. heart rate,
  calories) rather than duplicating or overwriting the detailed set-by-set data.
- Unmatched Health Connect activity (e.g. a walk or run with no manual log) appears as its
  own timeline entry.
- This data is included in the AI coach's context (e.g. step-count trends).

## Feature: dashboard / timeline

- **Primary view**: a single reverse-chronological timeline mixing workouts, meals, Health
  Connect activity, and AI review entries — a unified journal rather than separate tabs
  per data type.
- **Nutrition chart**: daily macro breakdown (protein/carbs/fat/calories) against target,
  with a weekly trend view.
- **Purpose**: the user's active goal (from profile/program) is shown persistently as
  context for the current session.
- **"What's left out"**: a computed summary (untrained muscle groups this week, days
  without meal logs, nutrient/protein deficits), primarily driven by the weekly AI
  review and surfaced prominently on the dashboard rather than buried in chat history.

## Error handling

- **Claude API failure/timeout during parsing**: falls back to a manual structured-entry
  form pre-filled with the user's raw text, so a failed AI call never blocks logging.
- **Ambiguous parsing** (Claude can't confidently determine a quantity or exercise): the
  response flags the uncertain field(s), and the app highlights them for the user to fix
  before confirming.
- **Health Connect permission denied/revoked**: the app degrades gracefully to
  manual-only logging, with a dashboard banner prompting the user to re-enable.

## Testing approach

Given this is a solo-built, personal-use app, testing effort is concentrated where
correctness actually matters most, rather than broad UI test automation:

- **NL-parsing prompt**: a fixed set of example log sentences (workouts and Indian meals)
  with expected structured output, checked whenever the parsing prompt changes.
- **Health Connect reconciliation logic**: unit tests for the matching between imported
  activity sessions and manually-logged workouts.

## Cost estimate

- **Anthropic API** (pay-as-you-go, separate from any Claude.ai subscription): roughly
  $1–15/month at personal-use volume, depending on how much daily/weekly coaching and
  NL-parsing volume is used.
- **Supabase**: free tier, expected to comfortably cover personal-scale data (single
  user).
- **Android distribution**: $0 if sideloaded; $25 one-time if published via Google Play.
- **Total**: realistically under $10/month.

## Explicitly out of scope for v1

- iOS app.
- Full genotype/DNA upload (raw DNA-based personalization).
- Photo-based meal recognition (v1 is natural-language text only; a natural v2 addition).
- AI redesigning the workout program from scratch (v1: AI adjusts within the user's
  existing program only).
- Multi-user/sharing features.
