import type { CoachRequest, CoachSummary } from "./types.ts";

const ANTHROPIC_API_URL = "https://api.anthropic.com/v1/messages";
const ANTHROPIC_VERSION = "2023-06-01";
const MODEL = "claude-haiku-4-5-20251001";

const COACH_TOOL = {
  name: "record_coach_summary",
  description: "Record concise fitness and nutrition coaching guidance from aggregate user data.",
  input_schema: {
    type: "object",
    properties: {
      weeklySummary: { type: "string" },
      monthlySummary: { type: "string" },
      readiness: { type: "string" },
      suggestions: { type: "array", items: { type: "string" }, minItems: 1, maxItems: 5 },
      cautions: { type: "array", items: { type: "string" }, maxItems: 3 },
    },
    required: ["weeklySummary", "monthlySummary", "readiness", "suggestions", "cautions"],
  },
};

export async function callClaudeForCoach(
  request: CoachRequest,
  apiKey: string,
  fetchImpl: typeof fetch = fetch,
): Promise<CoachSummary> {
  const response = await fetchImpl(ANTHROPIC_API_URL, {
    method: "POST",
    headers: {
      "x-api-key": apiKey,
      "anthropic-version": ANTHROPIC_VERSION,
      "content-type": "application/json",
    },
    body: JSON.stringify({
      model: MODEL,
      max_tokens: 900,
      system:
        "You are a cautious fitness and nutrition coach. Use only the aggregate data provided. " +
        "Give practical weekly and monthly summaries, readiness guidance for today, and suggestions. " +
        "Do not diagnose medical conditions. If data is sparse, say so and keep guidance conservative. " +
        "For training, consider recent workout count, training minutes, calories burned, and load progress. " +
        "For diet, compare logged intake consistency and protein against the user's active goal when present.",
      messages: [{ role: "user", content: JSON.stringify(request) }],
      tools: [COACH_TOOL],
      tool_choice: { type: "tool", name: COACH_TOOL.name },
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

  return toolUseBlock.input as CoachSummary;
}
