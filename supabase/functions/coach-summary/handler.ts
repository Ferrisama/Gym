import type { CoachRequest, CoachSummary } from "./types.ts";

export interface SupabaseUserClient {
  getUser(): Promise<{ userId: string | null }>;
}

export type ClaudeCoach = (request: CoachRequest, apiKey: string) => Promise<CoachSummary>;

export interface HandlerDeps {
  createUserClient: (authHeader: string) => SupabaseUserClient;
  callClaude: ClaudeCoach;
  anthropicApiKey: string | undefined;
}

export async function handleCoachRequest(req: Request, deps: HandlerDeps): Promise<Response> {
  if (req.method !== "POST") return jsonError("Method not allowed", 405);

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) return jsonError("Missing Authorization header", 401);

  let body: CoachRequest;
  try {
    body = await req.json();
  } catch {
    return jsonError("Invalid JSON body", 400);
  }

  if (!body.generatedOn || !body.week || !body.month) {
    return jsonError("generatedOn, week, and month are required", 400);
  }

  if (!deps.anthropicApiKey) {
    return jsonError("Server misconfiguration: missing Anthropic API key", 500);
  }

  const userClient = deps.createUserClient(authHeader);
  const { userId } = await userClient.getUser();
  if (!userId) return jsonError("Invalid or expired session", 401);

  try {
    const result = await deps.callClaude(body, deps.anthropicApiKey);
    return new Response(JSON.stringify(result), {
      status: 200,
      headers: { "content-type": "application/json" },
    });
  } catch (err) {
    return jsonError(`Coach summary failed: ${(err as Error).message}`, 502);
  }
}

function jsonError(message: string, status: number): Response {
  return new Response(JSON.stringify({ error: message }), {
    status,
    headers: { "content-type": "application/json" },
  });
}
