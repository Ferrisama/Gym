export interface FoodSearchRequest {
  query: string;
  limit?: number;
}

export interface FoodOption {
  key: string;
  name: string;
  defaultUnit: string;
  servingDescription: string;
  caloriesKcal: number;
  proteinG: number;
  carbsG: number;
  fatG: number;
  source: string;
  sourceId: string | null;
}
