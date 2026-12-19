import assert, { deepStrictEqual as assertEquals } from "node:assert";
const assertThrows = (fn: () => unknown, _E: unknown, msg: string) => assert.throws(fn, (e: Error) => e.message.includes(msg));
import { formatIST, parseMessageRef, parseQuizzes, parseWhenIST, spamReason, textAfterCommand } from "./lib.ts";

Deno.test("quiz: letters, Hindi answer line, explanation", () => {
  const [q] = parseQuizzes(`/quiz
बिहार की राजधानी क्या है?
A) गया
B) पटना
C) भागलपुर
D) दरभंगा
उत्तर: B
व्याख्या: पटना बिहार की राजधानी है।`);
  assertEquals(q.question, "बिहार की राजधानी क्या है?");
  assertEquals(q.options, ["गया", "पटना", "भागलपुर", "दरभंगा"]);
  assertEquals(q.correct, 1);
  assertEquals(q.explanation, "पटना बिहार की राजधानी है।");
});

Deno.test("quiz: several blocks, numbers, English answer", () => {
  const qs = parseQuizzes(`/quiz
Q1. Who wrote Hamlet?
1. Marlowe
2. Shakespeare
3. Jonson
Answer: 2

Q2. RTE Act year?
(a) 2005
(b) 2009
(c) 2012
(d) 2010
Ans: (b)`);
  assertEquals(qs.length, 2);
  assertEquals(qs[0].question, "Who wrote Hamlet?");
  assertEquals(qs[0].correct, 1);
  assertEquals(qs[1].options[1], "2009");
  assertEquals(qs[1].correct, 1);
});

Deno.test("quiz: answer given as option text", () => {
  const [q] = parseQuizzes("/quiz\n2+2?\nA) 3\nB) 4\nउत्तर: 4");
  assertEquals(q.correct, 1);
});

Deno.test("quiz: helpful errors", () => {
  assertThrows(() => parseQuizzes("/quiz\nप्रश्न?\nA) एक\nB) दो"), Error, "उत्तर");
  assertThrows(() => parseQuizzes("/quiz\nप्रश्न?\nA) एक\nउत्तर: A"), Error, "2 विकल्प");
  assertThrows(() => parseQuizzes("/quiz\nप्रश्न?\nA) एक\nB) दो\nउत्तर: E"), Error, "नहीं मिला");
});

Deno.test("message refs", () => {
  assertEquals(parseMessageRef("https://t.me/bpsctrestet/25"), 25);
  assertEquals(parseMessageRef("t.me/c/3935993266/7"), 7);
  assertEquals(parseMessageRef("42"), 42);
  assertEquals(parseMessageRef("hello"), null);
});

Deno.test("times are IST", () => {
  // 20 Dec 2026 10:00 IST = 04:30 UTC
  const now = Date.UTC(2026, 11, 20, 4, 30);
  assertEquals(formatIST(parseWhenIST("18:30", now)!), "20-12-2026 18:30");
  assertEquals(formatIST(parseWhenIST("7:00am", now)!), "21-12-2026 07:00"); // already passed today
  assertEquals(formatIST(parseWhenIST("6pm", now)!), "20-12-2026 18:00");
  assertEquals(formatIST(parseWhenIST("24-12 9:15", now)!), "24-12-2026 09:15");
  assertEquals(formatIST(parseWhenIST("01/01/2027 07:00", now)!), "01-01-2027 07:00");
  assertEquals(parseWhenIST("18", now), null);
  assertEquals(parseWhenIST("kal", now), null);
});

Deno.test("text after command keeps formatting", () => {
  const r = textAfterCommand("/post नमस्ते दोस्तों", [
    { type: "bot_command", offset: 0, length: 5 },
    { type: "bold", offset: 6, length: 6 },
  ]);
  assertEquals(r.text, "नमस्ते दोस्तों");
  assertEquals(r.entities, [{ type: "bold", offset: 0, length: 6 }]);
});

Deno.test("spam filter", () => {
  const own = ["bpsctrestet", "bpsctre4_admin_bot"];
  assertEquals(spamReason("TRE 4.0 कब होगा?", [], own), null);
  assertEquals(spamReason("शिक्षकों का promotion कब होगा?", [], own), null);
  assertEquals(spamReason("join https://t.me/otherchannel", [], own), "लिंक");
  assertEquals(spamReason("चैनल देखें t.me/bpsctrestet", [], own), null);
  assertEquals(spamReason("@otherchannel join karo", [{ type: "mention", offset: 0, length: 13 }], own), "दूसरे चैनल/यूज़र का प्रचार");
  assertEquals(spamReason("daily earning 5000 sureshot", [], own), "प्रचार/स्पैम");
  assert(spamReason("visit www.xyz.com", [], own) !== null);
});
