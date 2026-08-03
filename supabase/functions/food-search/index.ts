import { createClient } from "npm:@supabase/supabase-js@2.45.4";
import { handleFoodSearchRequest, type SupabaseUserClient } from "./handler.ts";
import type { FoodOption } from "./types.ts";

function createUserClient(authHeader: string): SupabaseUserClient {
  const supabase = createClient(
    Deno.env.get("SUPABASE_URL")!,
    Deno.env.get("SUPABASE_ANON_KEY")!,
    { global: { headers: { Authorization: authHeader } } },
  );

  return {
    async getUser() {
      const { data, error } = await supabase.auth.getUser();
      if (error || !data.user) return { userId: null };
      return { userId: data.user.id };
    },
    foodCatalog: {
      async searchLocalFoods(query: string, limit: number): Promise<FoodOption[]> {
        const normalized = query.toLowerCase().replace(/\s+/g, " ").trim();
        const { data, error } = await supabase
          .from("food_catalog")
          .select(
            "source, source_id, food_key, name, default_unit, serving_description, calories_kcal, protein_g, carbs_g, fat_g",
          )
          .ilike("search_text", `%${normalized}%`)
          .order("source", { ascending: true })
          .limit(limit);
        if (error || !data) return [];
        return data.map((row) => ({
          key: row.food_key,
          name: row.name,
          defaultUnit: row.default_unit,
          servingDescription: row.serving_description,
          caloriesKcal: Number(row.calories_kcal),
          proteinG: Number(row.protein_g),
          carbsG: Number(row.carbs_g),
          fatG: Number(row.fat_g),
          source: row.source,
          sourceId: row.source_id,
        }));
      },
    },
  };
}

Deno.serve((req) =>
  handleFoodSearchRequest(req, {
    createUserClient,
    fdcApiKey: Deno.env.get("FDC_API_KEY"),
  })
);
