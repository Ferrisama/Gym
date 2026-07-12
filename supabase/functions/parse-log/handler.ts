import type { ParseRequest, ParseResult, LogType } from "./types.ts";
import type { ProfileContext } from "./claude.ts";

export interface SupabaseUserClient {
  getUser(): Promise<{ userId: string | null }>;
  getProfile(userId: string): Promise<ProfileContext>;
}

export type ClaudeParser = (
  logType: LogType,
  rawText: string,
  profile: ProfileContext,
  apiKey: string,
) => Promise<ParseResult>;

export interface HandlerDeps {
  createUserClient: (authHeader: string) => SupabaseUserClient;
  callClaude: ClaudeParser;
  anthropicApiKey: string | undefined;
}

export async function handleParseRequest(req: Request, deps: HandlerDeps): Promise<Response> {
  if (req.method !== "POST") {
    return jsonError("Method not allowed", 405);
  }

  const authHeader = req.headers.get("Authorization");
  if (!authHeader) {
    return jsonError("Missing Authorization header", 401);
  }

  let body: ParseRequest;
  try {
    body = await req.json();
  } catch {
    return jsonError("Invalid JSON body", 400);
  }

  if (!body.logType || !body.rawText || !body.date) {
    return jsonError("logType, rawText, and date are required", 400);
  }

  if (body.logType !== "workout" && body.logType !== "meal") {
    return jsonError("logType must be 'workout' or 'meal'", 400);
  }

  if (!deps.anthropicApiKey) {
    return jsonError("Server misconfiguration: missing Anthropic API key", 500);
  }

  const userClient = deps.createUserClient(authHeader);
  const { userId } = await userClient.getUser();
  if (!userId) {
    return jsonError("Invalid or expired session", 401);
  }

  const profile = await userClient.getProfile(userId);

  try {
    const result = await deps.callClaude(body.logType, body.rawText, profile, deps.anthropicApiKey);
    return new Response(JSON.stringify(result), {
      status: 200,
      headers: { "content-type": "application/json" },
    });
  } catch (err) {
    return jsonError(`Parsing failed: ${(err as Error).message}`, 502);
  }
}

function jsonError(message: string, status: number): Response {
  return new Response(JSON.stringify({ error: message }), {
    status,
    headers: { "content-type": "application/json" },
  });
}
