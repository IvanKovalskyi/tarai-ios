/** Parses DEV_PREMIUM_USER_IDS: comma-separated app user ids, blanks ignored. */
export function devPremiumIDs(raw: string | undefined): Set<string> {
  return new Set((raw ?? "").split(",").map((id) => id.trim()).filter((id) => id.length > 0));
}
