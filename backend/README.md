# Backend

One Supabase Edge Function (`reading`) and two tiny tables for usage counters.

## What you need

- A Supabase project (free tier is enough)
- A Claude API key from the Claude Console (separate from a claude.ai subscription)
- A RevenueCat project with an iOS app, an entitlement (ours is `taroshi_premium`; the code defaults to `premium`), and monthly and yearly products attached to the current offering

## Deploy

```bash
npm i -g supabase          # or: brew install supabase/tap/supabase
cd backend
supabase login
supabase link --project-ref <your-project-ref>
supabase db push           # creates reading_usage, free_readings, consume_reading()

supabase secrets set ANTHROPIC_API_KEY=... REVENUECAT_SECRET_KEY=...
# optional: CLAUDE_MODEL=claude-haiku-5-5 DAILY_LIMIT=10 REVENUECAT_ENTITLEMENT=premium
# TAROSHI uses REVENUECAT_ENTITLEMENT=taroshi_premium (set 19.12)
# testing before RevenueCat: DEV_PREMIUM_USER_IDS=<id>,<id>  (see below)

supabase functions deploy reading
```

Then put these in `ios/Tarai/Config.plist`:

| Key | Value |
| --- | --- |
| `READING_FUNCTION_URL` | `https://<project-ref>.supabase.co/functions/v1/reading` |
| `SUPABASE_ANON_KEY` | Project Settings → API → anon public key |
| `REVENUECAT_API_KEY` | RevenueCat → API keys → public iOS key (for now the Test Store key, Debug builds only) |
| `REVENUECAT_ENTITLEMENT_ID` | `taroshi_premium` (must match the server's `REVENUECAT_ENTITLEMENT`) |

## Testing before RevenueCat is set up

Without `REVENUECAT_SECRET_KEY` nobody counts as a subscriber, so every reading after the first free
one gets `402`. To test subscriber readings anyway, list app user ids in `DEV_PREMIUM_USER_IDS`
(comma-separated). A test build without a RevenueCat key shows its id in Settings → Testing, with a
Copy button.

```bash
supabase secrets set DEV_PREMIUM_USER_IDS="<id from the app>"
```

Listed ids still go through the daily limit. Unset it (`supabase secrets unset DEV_PREMIUM_USER_IDS`)
once RevenueCat is live.

## How a request flows

1. The app posts the question, spread and cards with its anonymous RevenueCat app user id.
2. The function asks RevenueCat whether that user has the entitlement (`taroshi_premium`).
3. `consume_reading()` atomically allows the reading (first free reading, or under the daily limit) or refuses it (`402` paywall, `429` limit).
4. The function streams Claude's text back as server-sent events: `{"type":"text"}` chunks, then `{"type":"done"}` or `{"type":"error"}`.

Nothing about the question or the reading is stored.

## Cost

With `claude-haiku-5-5` a reading is roughly 2,000 input and 1,500 output tokens, about $1 per 1,000 readings at December 2026 prices. The model can be changed with the `CLAUDE_MODEL` secret, no app release needed.
