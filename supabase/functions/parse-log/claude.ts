import type { LogType, ParseResult } from "./types.ts";

const ANTHROPIC_API_URL = "https://api.anthropic.com/v1/messages";
const ANTHROPIC_VERSION = "2023-06-01";
const MODEL = "claude-haiku-4-5-20251001";

export interface ProfileContext {
  ethnicity: string | null;
  dietaryPattern: string | null;
  activeGoal: string | null;
}

const WORKOUT_TOOL = {
  name: "record_parsed_workout",
  description: "Record the structured sets parsed from a natural-language workout log entry.",
  input_schema: {
    type: "object",
    properties: {
      sets: {
        type: "array",
        items: {
          type: "object",
          properties: {
            exerciseName: { type: "string" },
            weightKg: { type: ["number", "null"] },
            reps: { type: ["integer", "null"] },
            rpe: { type: ["number", "null"] },
            confidence: { type: "string", enum: ["confident", "uncertain"] },
          },
          required: ["exerciseName", "weightKg", "reps", "rpe", "confidence"],
        },
      },
      notes: { type: ["string", "null"] },
    },
    required: ["sets", "notes"],
  },
};

const MEAL_TOOL = {
  name: "record_parsed_meal",
  description: "Record the structured food items parsed from a natural-language meal log entry.",
  input_schema: {
    type: "object",
    properties: {
      mealType: {
        type: ["string", "null"],
        enum: ["breakfast", "lunch", "dinner", "snack", null],
      },
      items: {
        type: "array",
        items: {
          type: "object",
          properties: {
            foodName: { type: "string" },
            quantityDescription: { type: "string" },
            caloriesKcal: { type: ["number", "null"] },
            proteinG: { type: ["number", "null"] },
            carbsG: { type: ["number", "null"] },
            fatG: { type: ["number", "null"] },
            confidence: { type: "string", enum: ["confident", "uncertain"] },
          },
          required: [
            "foodName",
            "quantityDescription",
            "caloriesKcal",
            "proteinG",
            "carbsG",
            "fatG",
            "confidence",
          ],
        },
      },
    },
    required: ["mealType", "items"],
  },
};

function buildSystemPrompt(logType: LogType, profile: ProfileContext): string {
  const context = [
    profile.ethnicity ? `The user's ethnicity is ${profile.ethnicity}.` : null,
    profile.dietaryPattern ? `Their dietary pattern is ${profile.dietaryPattern}.` : null,
    profile.activeGoal ? `Their active goal is: ${profile.activeGoal}.` : null,
  ]
    .filter(Boolean)
    .join(" ");

  if (logType === "workout") {
    return `You parse natural-language gym log entries into structured sets. ${context} ` +
      `For each set, extract the exercise name, weight in kg, reps, and RPE if mentioned. ` +
      `If a value is missing or genuinely ambiguous, use null and set confidence to "uncertain". ` +
      `Call the record_parsed_workout tool with the result.`;
  }

  return `You parse natural-language meal log entries, including Indian dishes (e.g. roti, dal, sabzi, paneer), ` +
    `into structured food items with estimated macros. ${context} ` +
    `Estimate calories/protein/carbs/fat per item based on typical serving sizes described. ` +
    `If a quantity or macro estimate is genuinely uncertain, still provide your best estimate but set confidence to "uncertain". ` +
    `Call the record_parsed_meal tool with the result.`;
}

export async function callClaudeForParse(
  logType: LogType,
  rawText: string,
  profile: ProfileContext,
  apiKey: string,
  fetchImpl: typeof fetch = fetch,
): Promise<ParseResult> {
  const tool = logType === "workout" ? WORKOUT_TOOL : MEAL_TOOL;

  const response = await fetchImpl(ANTHROPIC_API_URL, {
    method: "POST",
    headers: {
      "x-api-key": apiKey,
      "anthropic-version": ANTHROPIC_VERSION,
      "content-type": "application/json",
    },
    body: JSON.stringify({
      model: MODEL,
      max_tokens: 1024,
      system: buildSystemPrompt(logType, profile),
      messages: [{ role: "user", content: rawText }],
      tools: [tool],
      tool_choice: { type: "tool", name: tool.name },
    }),
  });

  if (!response.ok) {
    throw new Error(`Anthropic API error: ${response.status} ${await response.text()}`);
  }

  const data = await response.json();
  const toolUseBlock = data.content?.find((block: { type: string }) => block.type === "tool_use");

  if (!toolUseBlock) {
    throw new Error("Anthropic response did not include a tool_use block");
  }

  return { logType, ...toolUseBlock.input } as ParseResult;
}
