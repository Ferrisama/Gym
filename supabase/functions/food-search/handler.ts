import type { FoodOption, FoodSearchRequest } from "./types.ts";
import { searchUsdaFoods } from "./usda.ts";

export interface FoodCatalogClient {
  searchLocalFoods(query: string, limit: number): Promise<FoodOption[]>;
}

export interface SupabaseUserClient {
  getUser(): Promise<{ userId: string | null }>;
  foodCatalog: FoodCatalogClient;
}

export interface HandlerDeps {
  createUserClient: (authHeader: string) => SupabaseUserClient;
  fdcApiKey: string | undefined;
  searchUsda?: typeof searchUsdaFoods;
}

export async function handleFoodSearchRequest(req: Request, deps: HandlerDeps): Promise<Response> {
  if (req.method !== "POST") return jsonError("Method not allowed", 405);

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) return jsonError("Missing Authorization header", 401);

  let body: FoodSearchRequest;
  try {
    body = await req.json();
  } catch {
    return jsonError("Invalid JSON body", 400);
  }

  const query = body.query?.trim() ?? "";
  if (!query) return json([]);

  const limit = Math.min(Math.max(body.limit ?? 12, 1), 25);
  const userClient = deps.createUserClient(authHeader);
  const { userId } = await userClient.getUser();
  if (!userId) return jsonError("Invalid or expired session", 401);

  const local = await userClient.foodCatalog.searchLocalFoods(query, limit);
  const remaining = Math.max(0, limit - local.length);
  const external = remaining > 0
    ? await (deps.searchUsda ?? searchUsdaFoods)(query, deps.fdcApiKey, remaining)
    : [];

  return json(dedupe([...local, ...external]).slice(0, limit));
}

function dedupe(foods: FoodOption[]): FoodOption[] {
  const seen = new Set<string>();
  return foods.filter((food) => {
    const key = `${food.source}:${food.sourceId ?? food.key}`;
    if (seen.has(key)) return false;
    seen.add(key);
    return true;
  });
}

function json(value: unknown, status = 200): Response {
  return new Response(JSON.stringify(value), {
    status,
    headers: { "content-type": "application/json" },
  });
}

function jsonError(message: string, status: number): Response {
  return json({ error: message }, status);
}
