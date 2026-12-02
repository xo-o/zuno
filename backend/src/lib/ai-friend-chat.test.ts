import { describe, it } from "node:test";
import assert from "node:assert/strict";
import {
  callCoachingNotesSchema,
  extractChatLearningCard,
  isAiFriendConversation,
  resolveTypingHintAnnotations,
  sanitizePracticeBridge,
  structuredExplanationSchema,
  tutorSystem,
  voiceInstructions,
  voiceNoteEvalSchema,
} from "./tutor.js";
import { serializeLessonEvaluation } from "./serializers.js";
import { createConversationSchema, sendMessageSchema } from "../routes/conversations.js";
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

    const rescue = extractChatLearningCard(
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

    const clarification = extractChatLearningCard(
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

    const pronunciation = extractChatLearningCard(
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

    const none = extractChatLearningCard({ ...base, learningCardType: "none" }, "Spanish");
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

  it("resolves non-overlapping inline typing hint annotations cleanly (AF-04)", () => {
    const draft = "Quero una caliente café";
    const annotations = resolveTypingHintAnnotations(draft, [
      { original: "caliente café", suggestion: "café caliente", kind: "order", explanation: "adjective goes after noun" },
      { original: "Quero", suggestion: "Quiero", kind: "spelling", explanation: "needs an i" },
      { original: "caliente", suggestion: "caliente", kind: "spelling", explanation: "no-op ignored" },
    ]);
    assert.equal(annotations.length, 2);
    assert.deepEqual(annotations[0], {
      start: 0,
      end: 5,
      original: "Quero",
      suggestion: "Quiero",
      kind: "spelling",
      explanation: "needs an i",
    });
    assert.deepEqual(annotations[1], {
      start: 10,
      end: 23,
      original: "caliente café",
      suggestion: "café caliente",
      kind: "order",
      explanation: "adjective goes after noun",
    });
  });

  it("uses Zuno identity (never Sofía) for Home Free Talk and deduplicates practiceBridge actions", () => {
    const profile = {
      targetLanguage: "es" as const,
      nativeLanguage: "en" as const,
      level: "B1" as const,
      accent: "es-ES",
      tutorId: "sofia" as const,
      tutorVoice: "warm" as const,
      teachingStyle: "balanced" as const,
      strictMode: false,
      handsFree: true,
      suggestReplies: true,
      showTranslations: true,
      teachInTarget: false,
      dailyGoalMin: 15,
      focus: "travel" as const,
      interests: [],
      goalNote: null,
      levelChecked: true,
      onboardingCompleted: true,
      onboardingCompletedAt: null,
      keyboardTipDismissed: false,
      recommendedTopics: [],
      plan: "free" as const,
      planExpiresAt: null,
    };
    const textSys = tutorSystem({ kind: "freetalk" }, profile, null);
    const voiceSys = voiceInstructions({ kind: "freetalk" }, profile, null);
    assert.match(textSys, /You are Zuno/);
    assert.doesNotMatch(textSys, /Sofía/);
    assert.match(voiceSys, /You are Zuno/);
    assert.doesNotMatch(voiceSys, /Sofía/);

    const bridge = sanitizePracticeBridge([
      { kind: "roleplay", label: "Start Café Roleplay", seedPrompt: "Order breakfast at a café in Madrid." },
      { kind: "roleplay", label: "Duplicate Roleplay", seedPrompt: "Ignored duplicate kind." },
      { kind: "topic", label: "Turn into Topic", seedPrompt: "Ordering food & dietary preferences in Spain." },
    ]);
    assert.equal(bridge.length, 2);
    assert.equal(bridge[0].kind, "roleplay");
    assert.equal(bridge[1].kind, "topic");
  });

  it("preserves null speakingScore on Quiet Mode lesson evaluations (UC-15)", () => {
    const serialized = serializeLessonEvaluation(
      {
        id: "eval-1",
        userId: "user-1",
        lessonId: "lesson-1",
        conversationId: null,
        sessionId: "sess-1",
        durationSec: 240,
        pronunciationScore: 94,
        speakingScore: null,
        writingScore: 94,
        spokenTurnsCount: 0,
        writtenTurnsCount: 6,
        partial: false,
        goalsCompleted: 4,
        goalsTotal: 4,
        fluencyLabel: "Natural",
        coachNotes: [],
        phraseResults: [],
        createdAt: new Date("2026-12-01T10:00:00Z"),
      },
      {
        id: "lesson-1",
        topicId: "topic-1",
        position: 3,
        title: "Elige el autobús adecuado",
        translation: "Choose the right bus",
      },
      5,
      "lesson-2",
    );
    assert.equal(serialized.speakingScore, null);
    assert.equal(serialized.writingScore, 94);
    assert.equal(serialized.spokenTurnsCount, 0);
  });

  it("validates structured Call Notes coaching tips with highlighted phrase segments (00e / AF-10)", () => {
    const parsed = callCoachingNotesSchema.parse({
      coachingTips: [
        {
          segments: [
            { text: "¿Me pones", highlight: false },
            { text: "un café…", highlight: true },
            { text: "?", highlight: false },
          ],
          explanation: "Natural phrasing — warmer and more idiomatic.",
        },
        {
          segments: [
            { text: "un", highlight: true },
            { text: "café", highlight: false },
            { text: "caliente", highlight: true },
          ],
          explanation: "Gender agreement — use masculine un with café.",
        },
      ],
      phrases: [{ phrase: "para llevar", translation: "to go / takeaway" }],
      title: "Pedir un café",
    });
    assert.equal(parsed.coachingTips.length, 2);
    assert.equal(parsed.coachingTips[0].segments[1].highlight, true);
    assert.equal(parsed.coachingTips[1].explanation, "Gender agreement — use masculine un with café.");
  });

  it("validates lazy-draft client UUID creation & atomic createIfMissing on first message", () => {
    const clientUuid = "3fa85f64-5717-4562-b3fc-2c963f66afa6";
    const createParsed = createConversationSchema.parse({
      id: clientUuid,
      tutorId: "sofia",
    });
    assert.equal(createParsed.id, clientUuid);
    assert.equal(createParsed.tutorId, "sofia");
    assert.equal(createParsed.levelCheck, false);

    // Non-UUID ids must be rejected
    assert.equal(createConversationSchema.safeParse({ id: "not-a-uuid", tutorId: "sofia" }).success, false);

    // First message on a lazy draft atomically carries createIfMissing with tutorId
    const msgParsed = sendMessageSchema.parse({
      text: "¡Hola Sofía!",
      createIfMissing: { tutorId: "sofia" },
    });
    assert.equal(msgParsed.text, "¡Hola Sofía!");
    assert.equal(msgParsed.createIfMissing?.tutorId, "sofia");

    // Home Free Talk lazy draft omits tutorId (null)
    const homeMsgParsed = sendMessageSchema.parse({
      text: "How do I say good morning?",
      createIfMissing: { tutorId: null },
    });
    assert.equal(homeMsgParsed.createIfMissing?.tutorId, null);
  });
});
