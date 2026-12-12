import test from "node:test";
import assert from "node:assert/strict";
import { buildCoachPromptsPrompt } from "./peers.js";

test("coachPrompts: empty peer chat asks for greetings, icebreakers, and first questions", () => {
  const result = buildCoachPromptsPrompt({
    mode: "peer",
    targetLanguage: "es",
    nativeLanguage: "en",
    level: "B1",
    partnerName: "Lucía M.",
    recentMessages: [],
  });

  assert.equal(result.turnState, "empty");
  assert.match(result.system, /No messages have been exchanged yet/);
  assert.match(result.system, /greetings \/ hello openers addressed to Lucía M\./);
  assert.match(result.contents, /conversation has not started yet/);
});

test("coachPrompts: user-last 1-message chat avoids answering own message", () => {
  const result = buildCoachPromptsPrompt({
    mode: "peer",
    targetLanguage: "es",
    nativeLanguage: "en",
    level: "B1",
    partnerName: "Lucía M.",
    recentMessages: [{ role: "user", text: "¡Hola Lucía! ¿Cómo estás?" }],
  });

  assert.equal(result.turnState, "user_last");
  assert.match(result.system, /learner sent the most recent message/);
  assert.match(result.system, /NEVER generate replies answering the learner's own message/);
  assert.match(result.contents, /Learner: ¡Hola Lucía! ¿Cómo estás\?/);
});

test("coachPrompts: multi-turn history with short partner reply includes full context", () => {
  const result = buildCoachPromptsPrompt({
    mode: "ai_friend",
    targetLanguage: "es",
    nativeLanguage: "en",
    level: "B1",
    tutorName: "Sofía",
    recentMessages: [
      { role: "user", text: "Ayer fui a un restaurante mexicano increíble." },
      { role: "other", text: "¡Qué rico! ¿Qué pediste?" },
      { role: "user", text: "Tacos al pastor y agua de horchata." },
      { role: "other", text: "¿Y te gustó?" },
    ],
  });

  assert.equal(result.turnState, "other_last");
  assert.match(result.system, /Read the full recent chat history carefully/);
  assert.match(result.contents, /Tacos al pastor y agua de horchata\./);
  assert.match(result.contents, /Sofía: ¿Y te gustó\?/);
});

test("coachPrompts: falls back to lastLine when recentMessages is omitted (voice call compatibility)", () => {
  const result = buildCoachPromptsPrompt({
    mode: "ai_friend",
    targetLanguage: "es",
    nativeLanguage: "en",
    level: "A2",
    tutorName: "Sofía",
    lastLine: "¿Tienes planes para el fin de semana?",
  });

  assert.equal(result.turnState, "other_last");
  assert.match(result.contents, /Sofía: ¿Tienes planes para el fin de semana\?/);
});
