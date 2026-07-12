import { createClient } from "npm:@supabase/supabase-js@2.45.4";
import { handleParseRequest, type SupabaseUserClient } from "./handler.ts";
import { callClaudeForParse } from "./claude.ts";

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
    async getProfile(userId: string) {
      const { data } = await supabase
        .from("profile")
        .select("ethnicity, dietary_pattern, active_goal")
        .eq("user_id", userId)
        .maybeSingle();
      return {
        ethnicity: data?.ethnicity ?? null,
        dietaryPattern: data?.dietary_pattern ?? null,
        activeGoal: data?.active_goal ?? null,
      };
    },
  };
}

Deno.serve((req) =>
  handleParseRequest(req, {
    createUserClient,
    callClaude: callClaudeForParse,
    anthropicApiKey: Deno.env.get("ANTHROPIC_API_KEY"),
  })
);
