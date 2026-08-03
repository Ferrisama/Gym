import { createClient } from "npm:@supabase/supabase-js@2.45.4";
import { handleCoachRequest, type SupabaseUserClient } from "./handler.ts";
import { callClaudeForCoach } from "./claude.ts";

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
  };
}

Deno.serve((req) =>
  handleCoachRequest(req, {
    createUserClient,
    callClaude: callClaudeForCoach,
    anthropicApiKey: Deno.env.get("ANTHROPIC_API_KEY"),
  })
);
