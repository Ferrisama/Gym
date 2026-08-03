import { assertEquals } from "https://deno.land/std@0.224.0/assert/mod.ts";
import { searchUsdaFoods } from "./usda.ts";

Deno.test("searchUsdaFoods maps kcal energy instead of kJ energy", async () => {
  const foods = await searchUsdaFoods("banana", "fake-key", 1, () =>
    Promise.resolve(
      new Response(
        JSON.stringify({
          foods: [{
            fdcId: 173945,
            description: "Bananas, dehydrated, or banana powder",
            foodNutrients: [
              { nutrientName: "Energy", unitName: "kJ", value: 1450 },
              { nutrientId: 1008, nutrientNumber: "208", nutrientName: "Energy", unitName: "KCAL", value: 346 },
              { nutrientId: 1003, nutrientNumber: "203", nutrientName: "Protein", unitName: "G", value: 3.89 },
              { nutrientId: 1005, nutrientNumber: "205", nutrientName: "Carbohydrate, by difference", unitName: "G", value: 88.3 },
              { nutrientId: 1004, nutrientNumber: "204", nutrientName: "Total lipid (fat)", unitName: "G", value: 1.81 },
            ],
          }],
        }),
        { status: 200 },
      ),
    ) as Promise<Response>
  );

  assertEquals(foods[0].caloriesKcal, 346);
  assertEquals(foods[0].proteinG, 3.89);
});
