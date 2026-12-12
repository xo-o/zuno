import assert from "node:assert/strict";
import test from "node:test";
import { Hono } from "hono";
import { buildDailyGoals, formatMonthShort, formatWeekdayNarrow, localizeSkillArea } from "./activity.js";
import { t } from "./copy.js";
import { formatActiveLabel } from "./presence.js";
import { serializeCourseDetail, courseProgressLabel } from "./serializers.js";
import {
  normalizeUiLocale,
  parseAcceptLanguage,
  resolveRequestLang,
  UI_LOCALES,
  UI_STRINGS,
  uiT,
  type UiCopyKey,
} from "./ui-copy.js";
import { localizedTutorCatalog, TUTOR_IDS, TUTOR_LOCALIZED_COPY } from "./voices.js";

test("ui-copy: covers all 17 app UI locales for every key and preserves placeholders", () => {
  assert.equal(UI_LOCALES.length, 17);
  const placeholderRe = /\{(\w+)\}/g;

  for (const key of Object.keys(UI_STRINGS) as UiCopyKey[]) {
    const entry = UI_STRINGS[key];
    const expectedVars = [...entry.en.matchAll(placeholderRe)].map((m) => m[1]).sort();
    for (const locale of UI_LOCALES) {
      const value = entry[locale];
      assert.equal(typeof value, "string", `${key}.${locale} must be a string`);
      assert.ok(value.trim().length > 0, `${key}.${locale} must be non-empty`);
      const actualVars = [...value.matchAll(placeholderRe)].map((m) => m[1]).sort();
      assert.deepEqual(actualVars, expectedVars, `${key}.${locale} placeholders mismatch`);
    }
  }
});

test("ui-copy: normalizeUiLocale and parseAcceptLanguage handle BCP-47 tags and q-values", () => {
  assert.equal(normalizeUiLocale("es-MX"), "es");
  assert.equal(normalizeUiLocale("zh-Hans-CN"), "zh");
  assert.equal(normalizeUiLocale("pt_BR"), "pt");
  assert.equal(normalizeUiLocale("in-ID"), "id");
  assert.equal(normalizeUiLocale("sv-SE"), null);
  assert.equal(normalizeUiLocale(""), null);

  assert.equal(parseAcceptLanguage("sv-SE,fr-CA;q=0.8,ja;q=0.9"), "ja");
  assert.equal(parseAcceptLanguage("ar-EG,en;q=0.5"), "ar");
  assert.equal(parseAcceptLanguage("xx-YY;q=0.9"), null);
});

test("ui-copy: resolveRequestLang follows ?lang= > Accept-Language > profileNativeLang > en", async () => {
  const app = new Hono();
  app.get("/check", (c) => {
    const profileLang = c.req.query("profile");
    return c.json({ lang: resolveRequestLang(c, profileLang) });
  });

  // 1. ?lang= wins over Accept-Language and profile
  const r1 = await app.request("/check?lang=ja&profile=fr", {
    headers: { "Accept-Language": "de-DE,de;q=0.9" },
  });
  assert.equal(((await r1.json()) as { lang: string }).lang, "ja");

  // 2. Accept-Language wins over profile
  const r2 = await app.request("/check?profile=fr", {
    headers: { "Accept-Language": "es-419,es;q=0.9" },
  });
  assert.equal(((await r2.json()) as { lang: string }).lang, "es");

  // 3. profileNativeLang wins over default en
  const r3 = await app.request("/check?profile=ko");
  assert.equal(((await r3.json()) as { lang: string }).lang, "ko");

  // 4. Fallback to en
  const r4 = await app.request("/check");
  assert.equal(((await r4.json()) as { lang: string }).lang, "en");
});

test("presence: formatActiveLabel localizes across languages and defaults to English", () => {
  const now = Date.UTC(2026, 11, 11, 12, 0, 0);
  // Default English
  assert.equal(formatActiveLabel(new Date(now - 10_000), true, now), "Open to speak");
  assert.equal(formatActiveLabel(new Date(now - 10_000), false, now), "Online");
  assert.equal(formatActiveLabel(new Date(now - 5 * 60_000), true, now), "Active 5m ago");
  assert.equal(formatActiveLabel(new Date(now - 2 * 3_600_000), true, now), "Active 2h ago");
  assert.equal(formatActiveLabel(new Date(now - 72 * 3_600_000), false, now), "Active 3d ago");

  // Spanish
  assert.equal(formatActiveLabel(new Date(now - 10_000), true, now, undefined, "es"), "Disponible para hablar");
  assert.equal(formatActiveLabel(new Date(now - 10_000), false, now, undefined, "es"), "En línea");
  assert.equal(formatActiveLabel(new Date(now - 5 * 60_000), true, now, undefined, "es"), "Activo hace 5 min");

  // Arabic & Japanese
  assert.equal(formatActiveLabel(new Date(now - 10_000), true, now, undefined, "ar"), "متاح للتحدث");
  assert.equal(formatActiveLabel(new Date(now - 2 * 3_600_000), false, now, undefined, "ja"), "2時間前にアクティブ");
});

test("activity: dailyGoals, skill areas, weekday labels, and month names localize cleanly", () => {
  const goalsEn = buildDailyGoals(15, 5, 2, 0);
  assert.equal(goalsEn[0].title, "Speak for 15 minutes");
  assert.equal(goalsEn[1].title, "Review 5 saved phrases");
  assert.equal(goalsEn[2].title, "Complete 1 lesson or drill");

  const goalsEs = buildDailyGoals(15, 5, 2, 0, "es");
  assert.equal(goalsEs[0].title, "Habla durante 15 minutos");
  assert.equal(goalsEs[1].title, "Repasa 5 frases guardadas");
  assert.equal(goalsEs[2].title, "Completa 1 lección o práctica");

  assert.equal(localizeSkillArea("pronunciation"), "Pronunciation");
  assert.equal(localizeSkillArea("pronunciation", "fr"), "Prononciation");
  assert.equal(localizeSkillArea("wordStress", "de"), "Wortbetonung");

  assert.equal(formatMonthShort(12, "en"), "Dec");
  assert.notEqual(formatMonthShort(12, "ja"), "Dec");
  assert.ok(formatMonthShort(12, "ja").length > 0);
  assert.ok(formatWeekdayNarrow(0, "ja").length > 0);
  assert.equal(formatWeekdayNarrow(0, "en"), "M");
});

test("serializers: courseProgressLabel and serializeCourseDetail localize labels", () => {
  const now = new Date("2026-12-11T10:00:00Z");
  const topicRow = {
    id: "t1",
    userId: "u1",
    prompt: "Ordering coffee",
    title: "At the cafe",
    translation: "En la cafetería",
    language: "es",
    level: "B1",
    category: "daily_life",
    visibility: "private",
    shareToken: null,
    publishedAt: null,
    sourceKind: "user",
    sourceCourseId: null,
    authorHandle: null,
    learnersCount: 0,
    pinnedAt: null,
    material: null,
    createdAt: now,
    updatedAt: now,
  } as any;

  const lessons = [
    {
      id: "l1",
      courseId: "t1",
      position: 1,
      title: "Greeting",
      translation: "Saludo",
      objective: "Say hi",
      curriculum: null,
      curriculumLanguage: null,
      completedAt: now,
      createdAt: now,
    },
    {
      id: "l2",
      courseId: "t1",
      position: 2,
      title: "Ordering",
      translation: "Pedir",
      objective: "Order",
      curriculum: null,
      curriculumLanguage: null,
      completedAt: null,
      createdAt: now,
    },
  ] as any[];

  assert.equal(courseProgressLabel(lessons), "1 of 2 lessons");
  assert.equal(courseProgressLabel(lessons, "es"), "1 de 2 lecciones");
  assert.equal(courseProgressLabel([lessons[0]], "fr"), "Terminé");

  const detailEn = serializeCourseDetail(topicRow, lessons, []);
  assert.equal(detailEn.modeSummary, "Speaking & Writing");

  const detailZh = serializeCourseDetail(topicRow, lessons, [], "zh");
  assert.equal(detailZh.modeSummary, "口语与写作");
});

test("voices: localized tutor catalog covers all 6 tutors across all 17 locales", () => {
  for (const id of TUTOR_IDS) {
    for (const locale of UI_LOCALES) {
      const entry = TUTOR_LOCALIZED_COPY[id][locale];
      assert.ok(entry.tagline.trim().length > 0, `voices.${id}.${locale}.tagline`);
      assert.ok(entry.traitLabel.trim().length > 0, `voices.${id}.${locale}.traitLabel`);
      assert.ok(entry.chatSubtitle.trim().length > 0, `voices.${id}.${locale}.chatSubtitle`);
    }
  }

  const jaCatalog = localizedTutorCatalog("ja");
  assert.equal(jaCatalog.length, 6);
  const sofiaJa = jaCatalog.find((v) => v.id === "sofia");
  assert.equal(sofiaJa?.chatSubtitle, "日常会話と旅行");
});

test("copy: peer attachment and voice note push strings cover all 17 locales", () => {
  for (const locale of UI_LOCALES) {
    assert.ok(t(locale, "peerSentPhoto").length > 0);
    assert.ok(t(locale, "peerSentAttachment").length > 0);
    const vn = t(locale, "peerVoiceNote", { duration: "0:18" });
    assert.ok(vn.includes("0:18"), `peerVoiceNote(${locale}) should include duration`);
  }
  assert.equal(t("es", "peerSentPhoto"), "Envió una foto");
  assert.equal(t("fr", "peerSentAttachment"), "A envoyé une pièce jointe");
  assert.equal(uiT("de", "vocabDueNow"), "Jetzt fällig");
});
