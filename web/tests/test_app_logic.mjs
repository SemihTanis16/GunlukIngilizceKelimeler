import assert from "node:assert/strict";
import fs from "node:fs";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const Core = require("../app.js");
const data = JSON.parse(
  fs.readFileSync("/home/antigravity/oxford3000-app/data/oxford3000.json", "utf8")
);

// 1. Daily 5 words sequential progression A1 -> B2
const day1 = Core.getDayWords(data.words, 1);
assert.equal(day1.length, 5);
assert.equal(day1[0].l, "A1");
assert.equal(day1[0].id, 1);
assert.equal(day1[4].id, 5);

const day2 = Core.getDayWords(data.words, 2);
assert.equal(day2.length, 5);
assert.equal(day2[0].id, 6);

const lastDay = Math.ceil(data.words.length / Core.WORDS_PER_DAY);
const finalWords = Core.getDayWords(data.words, lastDay);
assert.ok(finalWords.length >= 1 && finalWords.length <= 5);
assert.equal(finalWords[finalWords.length - 1].l, "B2");

// 2. Sentence tokenizer preserves punctuation & splits every clickable word
const tokens = Core.tokenizeSentence("We don't know, yet! It's 100% fine.");
const wordTokens = tokens.filter((t) => t.type === "word").map((t) => t.text);
assert.deepEqual(wordTokens, ["We", "don't", "know", "yet", "It's", "fine"]);
assert.equal(tokens.map((t) => t.text).join(""), "We don't know, yet! It's 100% fine.");

// 3. Word-by-word Turkish lookup resolves every single word in Day 1 & Day 500 sentences
for (const day of [1, 100, 300, 500]) {
  for (const entry of Core.getDayWords(data.words, day)) {
    for (const [en] of entry.s) {
      for (const tok of Core.tokenizeSentence(en)) {
        if (tok.type === "word") {
          const res = Core.lookupWordMeaning(tok.text, data.dict, entry);
          assert.ok(
            res.meaning && res.meaning !== "Sözlükte karşılık aranıyor",
            `Missing meaning for token "${tok.text}" in "${en}"`
          );
        }
      }
    }
  }
}

// 4. Learned toggle & daily streak progression
let st = Core.createInitialState("2026-12-24");
for (let i = 0; i < 4; i++) {
  st = Core.toggleLearnedWord(st, day1[i].id, data.words, "2026-12-24");
  assert.equal(st.streak, 0, "Streak should not increment until all 5 words are learned");
}
st = Core.toggleLearnedWord(st, day1[4].id, data.words, "2026-12-24");
assert.equal(st.streak, 1, "Streak should become 1 when Day 1 is completed");
assert.ok(st.completedDays.includes(1));

// Next calendar day auto-unlocks Day 2 & keeps streak
st = Core.syncDailyProgress(st, "2026-12-25", lastDay);
assert.equal(st.currentDay, 2);
assert.equal(st.unlockedDay, 2);
assert.equal(st.streak, 1);

// Completing Day 2 increments streak to 2
for (const w of day2) {
  st = Core.toggleLearnedWord(st, w.id, data.words, "2026-12-25");
}
assert.equal(st.streak, 2);

// Skipping 3 days resets streak
const afterGap = Core.syncDailyProgress(st, "2026-12-28", lastDay);
assert.equal(afterGap.streak, 0);
assert.equal(afterGap.currentDay, 5);

// 5. Quiz generator produces 5 unique questions with 4 options and 1 correct answer each
const quiz = Core.generateQuiz(day1, data.words, 5);
assert.equal(quiz.length, 5);
for (const q of quiz) {
  assert.equal(q.options.length, 4);
  assert.equal(q.options.filter((o) => o.correct).length, 1);
  assert.ok(q.prompt.length > 0 && q.subPrompt.length > 0);
}

console.log("PASS: All OxfordCore unit tests passed!");
