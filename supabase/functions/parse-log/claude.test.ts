import { assertEquals, assertRejects } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { callClaudeForParse } from "./claude.ts";

function fakeFetch(responseBody: unknown, ok = true, status = 200): typeof fetch {
  return () =>
    Promise.resolve(
      new Response(JSON.stringify(responseBody), {
        status,
        headers: { "content-type": "application/json" },
      }),
    ) as unknown as Promise<Response>;
}

Deno.test("callClaudeForParse returns parsed workout sets from tool_use block", async () => {
  const mockResponse = {
    content: [
      {
        type: "tool_use",
        name: "record_parsed_workout",
        input: {
          sets: [
            { exerciseName: "bench press", weightKg: 70, reps: 8, rpe: null, confidence: "confident" },
          ],
          notes: null,
        },
      },
    ],
  };

  const result = await callClaudeForParse(
    "workout",
    "bench 1x8 70kg",
    { ethnicity: null, dietaryPattern: null, activeGoal: null },
    "fake-key",
    fakeFetch(mockResponse),
  );

  assertEquals(result.logType, "workout");
  if (result.logType === "workout") {
    assertEquals(result.sets.length, 1);
    assertEquals(result.sets[0].exerciseName, "bench press");
  }
});

Deno.test("callClaudeForParse throws when Anthropic API returns an error status", async () => {
  await assertRejects(
    () =>
      callClaudeForParse(
        "workout",
        "bench 1x8 70kg",
        { ethnicity: null, dietaryPattern: null, activeGoal: null },
        "fake-key",
        fakeFetch({ error: "rate limited" }, false, 429),
      ),
    Error,
    "Anthropic API error",
  );
});

Deno.test("callClaudeForParse throws when response has no tool_use block", async () => {
  await assertRejects(
    () =>
      callClaudeForParse(
        "workout",
        "bench 1x8 70kg",
        { ethnicity: null, dietaryPattern: null, activeGoal: null },
        "fake-key",
        fakeFetch({ content: [{ type: "text", text: "sorry, I cannot parse this" }] }),
      ),
    Error,
    "did not include a tool_use block",
  );
});
