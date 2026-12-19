import { assert, assertEquals } from "jsr:@std/assert@1";
import { devPremiumIDs, requestHash } from "./access.ts";

Deno.test("unset or empty means nobody is a test subscriber", () => {
  assertEquals(devPremiumIDs(undefined).size, 0);
  assertEquals(devPremiumIDs("").size, 0);
  assertEquals(devPremiumIDs(" , ,").size, 0);
});

Deno.test("ids are trimmed and matched exactly", () => {
  const ids = devPremiumIDs(" abc-1 ,def-2,");
  assert(ids.has("abc-1"));
  assert(ids.has("def-2"));
  assert(!ids.has("abc"));
  assertEquals(ids.size, 2);
});

Deno.test("the same reading gets the same fingerprint, other cards a different one", async () => {
  const card = { position: "Past", positionMeaning: "What led here", card: "The Tower", reversed: true, meaning: "x" };
  const a = await requestHash({ spread: "Three Cards", question: "Q", cards: [card] });
  const b = await requestHash({ spread: "Three Cards", question: "Q", cards: [{ ...card }] });
  const c = await requestHash({ spread: "Three Cards", question: "Q", cards: [{ ...card, reversed: false }] });
  assertEquals(a, b);
  assert(a !== c);
  assertEquals(a.length, 64);
});
