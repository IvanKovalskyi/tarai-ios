import { assert, assertEquals } from "jsr:@std/assert@1";
import { devPremiumIDs } from "./access.ts";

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
