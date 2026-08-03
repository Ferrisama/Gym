import { assertEquals } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { handleFoodSearchRequest, type HandlerDeps } from "./handler.ts";

const localFood = {
  key: "dal",
  name: "Dal",
  defaultUnit: "1 bowl",
  servingDescription: "1 bowl",
  caloriesKcal: 180,
  proteinG: 9,
  carbsG: 28,
  fatG: 5,
  source: "indb_seed",
  sourceId: null,
};

function makeDeps(overrides: Partial<HandlerDeps> = {}): HandlerDeps {
  return {
    createUserClient: () => ({
      getUser: () => Promise.resolve({ userId: "user-1" }),
      foodCatalog: { searchLocalFoods: () => Promise.resolve([localFood]) },
    }),
    fdcApiKey: "fake-key",
    searchUsda: () => Promise.resolve([]),
    ...overrides,
  };
}

Deno.test("returns 401 when Authorization header is missing", async () => {
  const res = await handleFoodSearchRequest(
    new Request("http://x", { method: "POST", body: JSON.stringify({ query: "dal" }) }),
    makeDeps(),
  );
  assertEquals(res.status, 401);
});

Deno.test("returns local food matches", async () => {
  const res = await handleFoodSearchRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ query: "dal" }),
    }),
    makeDeps(),
  );
  assertEquals(res.status, 200);
  const json = await res.json();
  assertEquals(json[0].name, "Dal");
});

Deno.test("uses USDA when local results leave space", async () => {
  const res = await handleFoodSearchRequest(
    new Request("http://x", {
      method: "POST",
      headers: { Authorization: "Bearer t", "content-type": "application/json" },
      body: JSON.stringify({ query: "apple", limit: 2 }),
    }),
    makeDeps({
      searchUsda: () =>
        Promise.resolve([{
          key: "usda_1",
          name: "Apple",
          defaultUnit: "100 g",
          servingDescription: "100 g",
          caloriesKcal: 52,
          proteinG: 0.3,
          carbsG: 14,
          fatG: 0.2,
          source: "usda_fdc",
          sourceId: "1",
        }]),
    }),
  );
  const json = await res.json();
  assertEquals(json.length, 2);
  assertEquals(json[1].source, "usda_fdc");
});
