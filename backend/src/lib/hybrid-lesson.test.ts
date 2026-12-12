import assert from "node:assert/strict";
import test from "node:test";
import { computeXpDelta, isActiveDay } from "./activity.js";
import { serializeLessonEvaluation, serializeCourseDetail } from "./serializers.js";
import { lessonCurriculumSchema } from "./tutor.js";
import { normalizeVocabPhrase } from "../routes/vocabulary.js";

test("lessonCurriculumSchema parses full v2 Speaking & Writing curriculum", () => {
  const parsed = lessonCurriculumSchema.parse({
    targetPhrases: [
      {
        id: "p1",
        setupNative: "First, listen to how to ask if a bus goes downtown:",
        phrase: "Disculpe, ¿este autobús va al centro?",
        translation: "Excuse me, does this bus go downtown?",
        focusWord: "autobús",
        syllables: "au · to · BÚS",
        pronunciationCue: "Stress the final syllable",
        chunks: ["va al centro", "este autobús"],
        lockInWord: { target: "estación", meaningNative: "station" },
      },
    ],
    dictationItems: [
      {
        id: "dict_1",
        promptNative: "Listen carefully, then type the exact sentence you heard.",
        audioText: "Disculpe, ¿este autobús va al centro?",
        translation: "Excuse me, does this bus go downtown?",
        focusWord: "autobús",
      },
    ],
    listeningChecks: [
      {
        id: "lc_1",
        speakerRole: "Bus driver",
        clipText: "Este va al norte, pero el doce para justo frente al hospital.",
        clipTranslation: "This one goes north, but #12 stops right across from the hospital.",
        questionNative: "Which bus stops at the hospital?",
        expectedAnswers: ["El autobús doce", "el doce"],
        keyPhrase: "el doce",
        hintNative: "Listen for the bus number.",
      },
    ],
    buildingBlocks: [
      {
        exerciseType: "cloze",
        promptNative: "Complete the question.",
        newWord: "pasa por",
        meaning: "passes by",
        stemHint: "Disculpe, ¿este autobús ______ la estación?",
        expectedTarget: "Disculpe, ¿este autobús pasa por la estación?",
        clozeTemplate: "Disculpe, ¿este autobús ______ la estación?",
        clozeTranslation: "Excuse me, does this bus pass by the station?",
        options: ["pasa por", "va en", "llega con"],
      },
    ],
    recallPrompts: [
      {
        situationNative: "Ask the driver which bus goes downtown.",
        firstWordHint: "Disculpe, ¿este…",
        expectedTargets: ["Disculpe, ¿este autobús va al centro?"],
      },
    ],
    roleplay: {
      aiRole: "Bus driver",
      setting: "At a city bus stop in Madrid.",
      goals: [
        { id: "goal_1", label: "Ask route", description: "Ask if this bus goes downtown", preferredModality: "any" },
        { id: "goal_2", label: "Give street", description: "Type exact street address", preferredModality: "write" },
      ],
    },
  });

  assert.equal(parsed.dictationItems.length, 1);
  assert.equal(parsed.listeningChecks.length, 1);
  assert.equal(parsed.buildingBlocks[0].exerciseType, "cloze");
  assert.equal(parsed.roleplay.goals[1].preferredModality, "write");
});

test("serializeCourseDetail surfaces paused lesson checkpoint and Speaking & Writing summary", () => {
  const now = new Date();
  const topicRow = {
    id: "t1",
    userId: "u1",
    prompt: "Bus stop",
    title: "Encuentra la parada",
    translation: "Find the bus stop",
    language: "es",
    level: "B1",
    category: "travel" as const,
    visibility: "private" as const,
    sourceKind: "user" as const,
    shareToken: null,
    sourceCourseId: null,
    authorHandle: null,
    learnersCount: 0,
    pinnedAt: null,
    publishedAt: null,
    material: null,
    createdAt: now,
    updatedAt: now,
  };
  const lessons = [
    { id: "l1", courseId: "t1", position: 1, title: "L1", translation: "L1", objective: "O1", curriculum: null, curriculumLanguage: null, completedAt: now },
    { id: "l2", courseId: "t1", position: 2, title: "L2", translation: "L2", objective: "O2", curriculum: null, curriculumLanguage: null, completedAt: null },
    { id: "l3", courseId: "t1", position: 3, title: "L3", translation: "L3", objective: "O3", curriculum: null, curriculumLanguage: null, completedAt: null },
  ];
  const checkpoints = [
    {
      id: "cp1",
      userId: "u1",
      lessonId: "l2",
      courseId: "t1",
      conversationId: "c1",
      status: "paused" as const,
      stage: "active_recall",
      stageNumber: 3,
      totalStages: 4,
      stageLabel: "Stage 3 · Recall",
      progressPct: 50,
      elapsedSec: 150,
      quietMode: false,
      stateSnapshot: {},
      recentTurns: [],
      createdAt: now,
      updatedAt: now,
    },
  ];

  const detail = serializeCourseDetail(topicRow, lessons, checkpoints);
  assert.equal(detail.modeSummary, "Speaking & Writing");
  assert.equal(detail.lessons[0].status, "done");
  assert.equal(detail.lessons[1].status, "paused");
  assert.equal(detail.lessons[1].checkpoint?.stageNumber, 3);
  assert.equal(detail.lessons[1].checkpoint?.progressPct, 50);
  assert.equal(detail.lessons[2].status, "upcoming");
});

test("serializeLessonEvaluation includes speakingScore, writingScore, partial, and phrase modalities", () => {
  const now = new Date();
  const res = serializeLessonEvaluation(
    {
      id: "ev1",
      sessionId: "sess1",
      lessonId: "l2",
      conversationId: "c1",
      userId: "u1",
      durationSec: 280,
      pronunciationScore: 91,
      speakingScore: 91,
      writingScore: 88,
      spokenTurnsCount: 6,
      writtenTurnsCount: 4,
      partial: false,
      goalsCompleted: 5,
      goalsTotal: 5,
      fluencyLabel: "Natural",
      coachNotes: [
        { category: "Writing · Spelling & punctuation", correction: "estacion -> estación", ttsSampleText: "estación", kind: "writing" },
      ],
      phraseResults: [
        { phrase: "¿Este autobús va al centro?", status: "mastered", modality: "both" },
      ],
      createdAt: now,
    },
    { id: "l2", courseId: "t1", position: 2, title: "Elige el autobús", translation: "Pick the bus" },
    5,
    "l3",
  );

  assert.equal(res.speakingScore, 91);
  assert.equal(res.writingScore, 88);
  assert.equal(res.partial, false);
  assert.equal(res.phraseResults[0].modality, "both");
});

test("normalizeVocabPhrase normalizes quotes, punctuation, and casing", () => {
  assert.equal(normalizeVocabPhrase(" “Enfrente.” "), "enfrente");
  assert.equal(normalizeVocabPhrase("¿Este  autobús?"), "este autobús");
});

test("activity XP and streak recognize writtenSec alongside spokenSec", () => {
  assert.equal(isActiveDay({ spokenSec: 0, writtenSec: 60, messagesCount: 0, lessonsCompleted: 0, vocabReviewed: 0 }), true);
  assert.equal(computeXpDelta({ spokenSec: 60, writtenSec: 60, lessonsCompleted: 1 }), 70);
});
