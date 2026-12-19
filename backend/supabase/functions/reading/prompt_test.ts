import { assert, assertEquals } from "jsr:@std/assert@1";
import { SYSTEM_PROMPT, userMessage, validate } from "./prompt.ts";

const valid = {
  appUserID: "user-1",
  language: "uk",
  question: "Чи варто змінити роботу?",
  spread: "Three Cards",
  cards: [
    { position: "Past", positionMeaning: "What led here", card: "The Tower", reversed: true, meaning: "Avoided upheaval." },
  ],
};

Deno.test("accepts a well-formed request", () => {
  assert(validate(valid));
});

Deno.test("rejects oversized or malformed requests", () => {
  assertEquals(validate({ ...valid, question: "x".repeat(501) }), null);
  assertEquals(validate({ ...valid, cards: [] }), null);
  assertEquals(validate({ ...valid, appUserID: "" }), null);
  assertEquals(validate({ ...valid, cards: [{ ...valid.cards[0], reversed: "yes" }] }), null);
  assertEquals(validate(null), null);
});

Deno.test("user message lists every card and the question", () => {
  const text = userMessage(validate(valid)!);
  assert(text.includes("The Tower, reversed"));
  assert(text.includes("Чи варто змінити роботу?"));
  assert(text.includes("App language: uk"));
});

Deno.test("no question is described explicitly", () => {
  const text = userMessage({ ...valid, question: "" });
  assert(text.includes("no question"));
});

Deno.test("the cards speak in the first person plural", () => {
  assert(SYSTEM_PROMPT.includes('"we"'));
  assert(SYSTEM_PROMPT.includes("ми бачимо"));
  assert(!SYSTEM_PROMPT.includes("You are the reader"));
});

Deno.test("address form: sent value is used, missing means neutral, odd values are rejected", () => {
  assert(validate({ ...valid, addressForm: "feminine" }));
  assert(validate(valid));
  assertEquals(validate({ ...valid, addressForm: "other" }), null);
  assert(userMessage({ ...valid, addressForm: "masculine" } as never).includes("Address the person: masculine"));
  assert(userMessage(valid as never).includes("Address the person: neutral"));
});

Deno.test("the prompt explains each address form with rewrites for neutral", () => {
  for (const form of ['"feminine"', '"masculine"', '"neutral"']) assert(SYSTEM_PROMPT.includes(form));
  assert(SYSTEM_PROMPT.includes("у тебе є впевненість"));
});

Deno.test("the reading answers the question and stays in character", () => {
  assert(SYSTEM_PROMPT.includes("Answer the question itself"));
  assert(SYSTEM_PROMPT.includes("Never step out of it"));
  assert(SYSTEM_PROMPT.includes("Lifeline Ukraine"));
});
