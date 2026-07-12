import { assertEquals } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { handleParseRequest, type HandlerDeps } from "./handler.ts";

function makeDeps(overrides: Partial<HandlerDeps> = {}): HandlerDeps {
  return {
    createUserClient: () => ({
      getUser: () => Promise.resolve({ userId: "user-1" }),
      getProfile: () =>
        Promise.resolve({ ethnicity: null, dietaryPattern: null, activeGoal: null }),
    }),
    callClaude: () =>
      Promise.resolve({ logType: "workout", sets: [], notes: null } as const),
    anthropicApiKey: "fake-key",
    ...overrides,
  };
}

Deno.test("returns 405 for non-POST requests", async () => {
  const res = await handleParseRequest(new Request("http://x", { method: "GET" }), makeDeps());
  assertEquals(res.status, 405);
});

Deno.test("returns 401 when Authorization header is missing", async () => {
  const res = await handleParseRequest(
    new Request("http://x", { method: "POST", body: "{}" }),
    makeDeps(),
  );
  assertEquals(res.status, 401);
});

Deno.test("returns 400 when required fields are missing", async () => {
  const res = await handleParseRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ logType: "workout" }),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 400);
});

Deno.test("returns 200 with parsed result on success", async () => {
  const res = await handleParseRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ logType: "workout", rawText: "bench 4x8 70kg", date: "2026-07-11" }),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 200);
  const json = await res.json();
  assertEquals(json.logType, "workout");
});

Deno.test("returns 400 when logType is invalid", async () => {
  const res = await handleParseRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ logType: "invalid", rawText: "bench 4x8 70kg", date: "2026-07-11" }),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 400);
});

Deno.test("returns 500 when Anthropic API key is not configured", async () => {
  const res = await handleParseRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ logType: "workout", rawText: "bench 4x8 70kg", date: "2026-07-11" }),
    }),
    makeDeps({ anthropicApiKey: undefined }),
  );
  assertEquals(res.status, 500);
});

Deno.test("returns 502 when Claude call fails", async () => {
  const res = await handleParseRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ logType: "workout", rawText: "bench 4x8 70kg", date: "2026-07-11" }),
    }),
    makeDeps({ callClaude: () => Promise.reject(new Error("upstream boom")) }),
  );
  assertEquals(res.status, 502);
});
