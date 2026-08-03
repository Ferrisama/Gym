import { assertEquals } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { handleCoachRequest, type HandlerDeps } from "./handler.ts";

const validBody = {
  generatedOn: "2026-08-03",
  activeGoal: "Build strength while controlling calories",
  week: {
    days: 7,
    caloriesConsumedKcal: 14000,
    caloriesBurnedKcal: 2200,
    proteinG: 650,
    trainingMinutes: 210,
    workoutCount: 4,
  },
  month: {
    days: 30,
    caloriesConsumedKcal: 60000,
    caloriesBurnedKcal: 9000,
    proteinG: 2600,
    trainingMinutes: 820,
    workoutCount: 15,
  },
  recentProgress: [],
};

function makeDeps(overrides: Partial<HandlerDeps> = {}): HandlerDeps {
  return {
    createUserClient: () => ({ getUser: () => Promise.resolve({ userId: "user-1" }) }),
    callClaude: () =>
      Promise.resolve({
        weeklySummary: "Good training consistency this week.",
        monthlySummary: "The month shows a stable routine.",
        readiness: "Train today if soreness is low.",
        suggestions: ["Keep protein consistent."],
        cautions: [],
      }),
    anthropicApiKey: "fake-key",
    ...overrides,
  };
}

Deno.test("returns 401 when Authorization header is missing", async () => {
  const res = await handleCoachRequest(
    new Request("http://x", { method: "POST", body: JSON.stringify(validBody) }),
    makeDeps(),
  );
  assertEquals(res.status, 401);
});

Deno.test("returns 400 when required fields are missing", async () => {
  const res = await handleCoachRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ generatedOn: "2026-08-03" }),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 400);
});

Deno.test("returns 200 with coach summary on success", async () => {
  const res = await handleCoachRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify(validBody),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 200);
  const json = await res.json();
  assertEquals(json.suggestions.length, 1);
});

Deno.test("returns 401 when session is invalid", async () => {
  const res = await handleCoachRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify(validBody),
    }),
    makeDeps({ createUserClient: () => ({ getUser: () => Promise.resolve({ userId: null }) }) }),
  );
  assertEquals(res.status, 401);
});
