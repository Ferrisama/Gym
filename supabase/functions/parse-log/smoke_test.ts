import { callClaudeForParse } from "./claude.ts";

const apiKey = Deno.env.get("ANTHROPIC_API_KEY");
if (!apiKey) {
  console.error("Set ANTHROPIC_API_KEY before running this script.");
  Deno.exit(1);
}

const profile = {
  ethnicity: "South Asian (Indian)",
  dietaryPattern: "vegetarian",
  activeGoal: "build strength",
};

const workoutResult = await callClaudeForParse(
  "workout",
  "chest day - bench press 4 sets of 8 at 70kg, incline dumbbell press 3x10 at 20kg each side",
  profile,
  apiKey,
);
console.log("Workout parse:", JSON.stringify(workoutResult, null, 2));

const mealResult = await callClaudeForParse(
  "meal",
  "lunch: 3 rotis, a bowl of dal, palak paneer, small bowl of rice",
  profile,
  apiKey,
);
console.log("Meal parse:", JSON.stringify(mealResult, null, 2));
