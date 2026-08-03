import type { FoodOption } from "./types.ts";

interface FdcFoodNutrient {
  nutrientId?: number;
  nutrientNumber?: string;
  nutrientName?: string;
  unitName?: string;
  value?: number;
}

interface FdcFood {
  fdcId: number;
  description: string;
  foodNutrients?: FdcFoodNutrient[];
}

interface FdcSearchResponse {
  foods?: FdcFood[];
}

const FDC_URL = "https://api.nal.usda.gov/fdc/v1/foods/search";

export async function searchUsdaFoods(
  query: string,
  apiKey: string | undefined,
  limit: number,
  fetchImpl: typeof fetch = fetch,
): Promise<FoodOption[]> {
  if (!apiKey || !query.trim()) return [];

  const response = await fetchImpl(`${FDC_URL}?api_key=${encodeURIComponent(apiKey)}`, {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: JSON.stringify({
      query,
      pageSize: limit,
      dataType: ["Foundation", "SR Legacy", "Survey (FNDDS)"],
    }),
  });
  if (!response.ok) return [];

  const data = await response.json() as FdcSearchResponse;
  return (data.foods ?? []).map(toFoodOption).filter(Boolean) as FoodOption[];
}

function toFoodOption(food: FdcFood): FoodOption | null {
  const nutrients = food.foodNutrients ?? [];
  const calories = nutrient(nutrients, 1008, "208", "Energy", "KCAL");
  if (calories == null) return null;

  return {
    key: `usda_${food.fdcId}`,
    name: titleCase(food.description),
    defaultUnit: "100 g",
    servingDescription: "100 g",
    caloriesKcal: calories,
    proteinG: nutrient(nutrients, 1003, "203", "Protein", "G") ?? 0,
    carbsG: nutrient(nutrients, 1005, "205", "Carbohydrate", "G") ?? 0,
    fatG: nutrient(nutrients, 1004, "204", "Total lipid", "G") ?? 0,
    source: "usda_fdc",
    sourceId: String(food.fdcId),
  };
}

function nutrient(
  nutrients: FdcFoodNutrient[],
  id: number,
  number: string,
  name: string,
  unitName: string,
): number | null {
  const targetUnit = unitName.toLowerCase();
  const match = nutrients.find((item) =>
    (item.nutrientId === id || item.nutrientNumber === number) &&
    item.unitName?.toLowerCase() === targetUnit
  ) ?? nutrients.find((item) =>
    item.nutrientName?.toLowerCase().includes(name.toLowerCase()) &&
    item.unitName?.toLowerCase() === targetUnit
  );
  return typeof match?.value === "number" ? match.value : null;
}

function titleCase(value: string): string {
  return value.toLowerCase().replace(/\b\w/g, (char) => char.toUpperCase());
}
