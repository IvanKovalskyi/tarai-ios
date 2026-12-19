// Supabase Edge Function: checks the subscription and the daily limit, then streams a
// tarot reading from Claude back to the app as server-sent events.
//
// Stores nothing about the reading itself: the question and the answer only pass through.
//
// Secrets (supabase secrets set ...):
//   ANTHROPIC_API_KEY       Claude API key
//   REVENUECAT_SECRET_KEY   RevenueCat secret API key (v1)
//   REVENUECAT_ENTITLEMENT  entitlement id, default "premium"
//   CLAUDE_MODEL            optional, default "claude-haiku-5-5"
//   DAILY_LIMIT             optional, default 10
//   DEV_PREMIUM_USER_IDS    optional, comma-separated app user ids treated as subscribers.
//                           For testing before RevenueCat is set up; leave unset in production.
// SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY are provided by Supabase.

import Anthropic from "npm:@anthropic-ai/sdk@1";
import { createClient } from "npm:@supabase/supabase-js@2";
import { SYSTEM_PROMPT, userMessage, validate } from "./prompt.ts";
import { devPremiumIDs, requestHash } from "./access.ts";

const MODEL = Deno.env.get("CLAUDE_MODEL") ?? "claude-haiku-5-5";
const DAILY_LIMIT = Number(Deno.env.get("DAILY_LIMIT") ?? "10");
const ENTITLEMENT = Deno.env.get("REVENUECAT_ENTITLEMENT") ?? "premium";

const anthropic = new Anthropic({ apiKey: Deno.env.get("ANTHROPIC_API_KEY") });
const supabase = createClient(
  Deno.env.get("SUPABASE_URL")!,
  Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!,
);

const json = (status: number, body: unknown) =>
  new Response(JSON.stringify(body), { status, headers: { "Content-Type": "application/json" } });

const DEV_PREMIUM_USER_IDS = devPremiumIDs(Deno.env.get("DEV_PREMIUM_USER_IDS"));

/** True when the id is on the test list, or RevenueCat says the user has the active entitlement. */
async function isPremium(appUserID: string): Promise<boolean> {
  if (DEV_PREMIUM_USER_IDS.has(appUserID)) return true;
  const key = Deno.env.get("REVENUECAT_SECRET_KEY");
  if (!key) return false;
  const res = await fetch(`https://api.revenuecat.com/v1/subscribers/${encodeURIComponent(appUserID)}`, {
    headers: { Authorization: `Bearer ${key}` },
  });
  if (!res.ok) return false;
  const data = await res.json();
  const entitlement = data?.subscriber?.entitlements?.[ENTITLEMENT];
  if (!entitlement) return false;
  return entitlement.expires_date === null || new Date(entitlement.expires_date).getTime() > Date.now();
}

Deno.serve(async (req) => {
  if (req.method !== "POST") return json(405, { error: "method_not_allowed" });

  let body: unknown;
  try {
    body = await req.json();
  } catch {
    return json(400, { error: "invalid_json" });
  }
  const request = validate(body);
  if (!request) return json(400, { error: "invalid_request" });

  const premium = await isPremium(request.appUserID);
  const { data: decision, error } = await supabase.rpc("consume_reading", {
    p_user: request.appUserID,
    p_premium: premium,
    p_daily_limit: DAILY_LIMIT,
    // Lets a reading resumed after an app restart through without counting it again.
    p_request_hash: await requestHash(request),
  });
  if (error) {
    console.error("consume_reading failed", error.message);
    return json(500, { error: "usage_check_failed" });
  }
  if (decision === "paywall") return json(402, { error: "subscription_required" });
  if (decision === "limit") return json(429, { error: "daily_limit" });

  const encoder = new TextEncoder();
  const send = (controller: ReadableStreamDefaultController, event: unknown) =>
    controller.enqueue(encoder.encode(`data: ${JSON.stringify(event)}\n\n`));

  const stream = new ReadableStream({
    async start(controller) {
      try {
        const messageStream = anthropic.messages.stream({
          model: MODEL,
          max_tokens: 4000,
          // Readings are short and the user is waiting: low effort keeps the first words quick.
          output_config: { effort: "low" },
          system: [{ type: "text", text: SYSTEM_PROMPT, cache_control: { type: "ephemeral" } }],
          messages: [{ role: "user", content: userMessage(request) }],
        });

        for await (const event of messageStream) {
          if (event.type === "content_block_delta" && event.delta.type === "text_delta") {
            send(controller, { type: "text", text: event.delta.text });
          }
        }

        const final = await messageStream.finalMessage();
        if (final.stop_reason === "refusal") {
          send(controller, { type: "error", code: "declined" });
        } else {
          send(controller, { type: "done" });
        }
      } catch (err) {
        console.error("Claude request failed", err instanceof Error ? err.message : err);
        send(controller, { type: "error", code: "upstream" });
      } finally {
        controller.close();
      }
    },
  });

  return new Response(stream, {
    headers: {
      "Content-Type": "text/event-stream; charset=utf-8",
      "Cache-Control": "no-cache",
      Connection: "keep-alive",
    },
  });
});
