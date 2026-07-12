export type LogType = "workout" | "meal";

export interface ParseRequest {
  logType: LogType;
  rawText: string;
  date: string;
}

export interface ParsedSet {
  exerciseName: string;
  weightKg: number | null;
  reps: number | null;
  rpe: number | null;
  confidence: "confident" | "uncertain";
}

export interface ParsedWorkoutResult {
  logType: "workout";
  sets: ParsedSet[];
  notes: string | null;
}

export interface ParsedMealItem {
  foodName: string;
  quantityDescription: string;
  caloriesKcal: number | null;
  proteinG: number | null;
  carbsG: number | null;
  fatG: number | null;
  confidence: "confident" | "uncertain";
}

export interface ParsedMealResult {
  logType: "meal";
  mealType: "breakfast" | "lunch" | "dinner" | "snack" | null;
  items: ParsedMealItem[];
}

export type ParseResult = ParsedWorkoutResult | ParsedMealResult;
