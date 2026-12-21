/** Parses DEV_PREMIUM_USER_IDS: comma-separated app user ids, blanks ignored. */
export function devPremiumIDs(raw: string | undefined): Set<string> {
  return new Set((raw ?? "").split(",").map((id) => id.trim()).filter((id) => id.length > 0));
}

/** One-way fingerprint of what makes a reading: spread, question and cards (not the user id or language). */
export async function requestHash(request: { spread: string; question: string; cards: unknown[] }): Promise<string> {
  const canonical = JSON.stringify([request.spread, request.question, request.cards]);
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(canonical));
  return Array.from(new Uint8Array(digest), (b) => b.toString(16).padStart(2, "0")).join("");
}
