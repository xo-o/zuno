import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  extractAiFriendLearningCard,
  isAiFriendConversation,
  structuredExplanationSchema,
  voiceNoteEvalSchema,
} from "./tutor.js";
import { normalizeVocabPhrase } from "../routes/vocabulary.js";

describe("AI Friend Chat Learning UX contracts", () => {
  it("scopes AI Friend behavior strictly to freetalk conversations with a tutorId", () => {
    assert.equal(isAiFriendConversation({ kind: "freetalk" }, "sofia"), true);
    assert.equal(isAiFriendConversation({ kind: "freetalk" }, null), false);
    assert.equal(isAiFriendConversation({ kind: "freetalk" }, "   "), false);
    assert.equal(isAiFriendConversation({ kind: "levelcheck" }, "sofia"), false);
    assert.equal(
      isAiFriendConversation(
        { kind: "roleplay", scenario: "Cafe", userRole: "Guest", aiRole: "Barista", setting: "Madrid" },
        "sofia",
      ),
      false,
    );
  });

  it("extracts rescue, clarification, and pronunciation learning cards cleanly", () => {
    const base = {
      feedback: "",
      feedbackKind: "none" as const,
      reply: "¡No pasa nada!",
      translation: "No worries!",
      glossary: [],
      suggestedReplies: [],
      objectiveMet: false,
      title: "",
      contextNote: "",
      assessedLevel: "" as const,
      rescuePhrase: "",
      rescueTranslation: "",
      clarificationTerm: "",
      clarificationMeaning: "",
      clarificationUsageNote: "",
      clarificationExample: "",
      clarificationExampleTranslation: "",
      pronunciationWord: "",
      pronunciationSyllables: [] as Array<{ text: string; stressed: boolean }>,
      pronunciationCue: "",
    };

    const rescue = extractAiFriendLearningCard(
      {
        ...base,
        learningCardType: "rescue",
        rescuePhrase: "Voy con diez minutos de retraso por el tráfico.",
        rescueTranslation: "I'm running 10 minutes late because of traffic.",
      },
      "Spanish",
    );
    assert.deepEqual(rescue, {
      type: "rescue",
      targetLanguageLabel: "Spanish",
      phrase: "Voy con diez minutos de retraso por el tráfico.",
      translation: "I'm running 10 minutes late because of traffic.",
    });

    const clarification = extractAiFriendLearningCard(
      {
        ...base,
        learningCardType: "clarification",
        clarificationTerm: "echar de menos",
        clarificationMeaning: "to miss (someone or something)",
        clarificationUsageNote: "Used in Spain & Latin America when you miss a person, place, or habit.",
        clarificationExample: "Echo de menos el café de mi barrio.",
      },
      "Spanish",
    );
    assert.equal(clarification?.type, "clarification");
    assert.equal(clarification?.type === "clarification" ? clarification.term : "", "echar de menos");

    const pronunciation = extractAiFriendLearningCard(
      {
        ...base,
        learningCardType: "pronunciation",
        pronunciationWord: "ferrocarril",
        pronunciationSyllables: [
          { text: "fe", stressed: false },
          { text: "rro", stressed: false },
          { text: "ca", stressed: false },
          { text: "RRIL", stressed: true },
        ],
        pronunciationCue: "Roll the double r (rr) cleanly and stress the final syllable (-RRIL).",
      },
      "Spanish",
    );
    assert.equal(pronunciation?.type, "pronunciation");
    assert.equal(
      pronunciation?.type === "pronunciation" ? pronunciation.syllables.find((s) => s.stressed)?.text : "",
      "RRIL",
    );

    const none = extractAiFriendLearningCard({ ...base, learningCardType: "none" }, "Spanish");
    assert.equal(none, null);
  });

  it("validates structured Explain Sheet payloads (How it works)", () => {
    const parsed = structuredExplanationSchema.parse({
      sentenceSegments: [
        { text: "¿Prefieres ", highlight: false },
        { text: "un café tranquilo", highlight: true },
        { text: " o ", highlight: false },
        { text: "salir a caminar", highlight: true },
        { text: "?", highlight: false },
      ],
      translation: "Do you prefer a quiet coffee or going for a walk?",
      keyPhrases: [
        { phrase: "un café tranquilo", meaning: "a quiet coffee" },
        { phrase: "salir a caminar", meaning: "to go for a walk" },
      ],
      patterns: [
        {
          parts: [
            { text: "¿Prefieres", isSlot: false, muted: false },
            { text: "something", isSlot: true, muted: false },
            { text: "o", isSlot: false, muted: true },
            { text: "action", isSlot: true, muted: false },
            { text: "?", isSlot: false, muted: false },
          ],
          explanation: "Ask what someone prefers between two options — nouns or verbs.",
        },
      ],
    });
    assert.equal(parsed.keyPhrases.length, 2);
    assert.equal(parsed.patterns[0].parts.filter((p) => p.isSlot).length, 2);
  });

  it("validates voice note pronunciation evaluation payloads and vocab normalization", () => {
    const evalRes = voiceNoteEvalSchema.parse({
      transcript: "ferrocarril",
      passed: true,
      score: 92,
      feedbackKind: "praise",
      feedback: 'Great rolled "rr" and stress on -RRIL!',
    });
    assert.equal(evalRes.passed, true);
    assert.equal(evalRes.feedbackKind, "praise");
    assert.equal(normalizeVocabPhrase("“un café tranquilo”"), "un café tranquilo");
  });
});
