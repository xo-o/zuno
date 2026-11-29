import { createHash } from "node:crypto";
import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { z } from "zod";
import { parseBody, rateLimit, requireAuth, type AuthEnv } from "../lib/http.js";
import { getProfile } from "../lib/profile.js";
import { generateAiFriendSampleLine } from "../lib/tutor.js";
import {
  DEFAULT_ELEVENLABS_MODEL,
  FALLBACK_PREMADE_VOICE_ID,
  resolveTutor,
  TUTOR_IDS,
} from "../lib/voices.js";
import { buildWavFromPcm, cleanTextForTts } from "../lib/bilingual-tts.js";

const previewSchema = z.object({
  text: z.string().trim().min(1).max(600),
  language: z.string().trim().max(16).optional(),
  nativeLanguage: z.string().trim().max(16).optional(),
  defaultLanguage: z.string().trim().max(16).optional(),
  tutorId: z.string().trim().max(32).optional(),
  tutorVoice: z.string().trim().max(32).optional(),
  slow: z.boolean().optional(),
  speed: z.number().min(0.7).max(1.2).optional(),
});

const friendSampleSchema = z.object({
  tutorId: z.enum(TUTOR_IDS),
});

/** Bounded in-memory cache of generated AI Friend intro lines by (tutor, target, accent, level). */
const friendSampleLineCache = new Map<string, string>();
const MAX_SAMPLE_CACHE = 200;

/** Bounded LRU cache of synthesized WAV previews to prevent duplicate ElevenLabs calls on Replay/0.75x/Word Lookup. */
const previewWavCache = new Map<string, Uint8Array>();
const MAX_PREVIEW_WAV_ENTRIES = 400;
const MAX_PREVIEW_WAV_BYTES = 48 * 1024 * 1024;
let previewWavCacheBytes = 0;

function getCachedWav(key: string): Uint8Array | undefined {
  const hit = previewWavCache.get(key);
  if (!hit) return undefined;
  // Refresh LRU order
  previewWavCache.delete(key);
  previewWavCache.set(key, hit);
  return hit;
}

function putCachedWav(key: string, wav: Uint8Array): void {
  if (wav.byteLength === 0 || wav.byteLength > 2 * 1024 * 1024) return;
  const existing = previewWavCache.get(key);
  if (existing) {
    previewWavCacheBytes -= existing.byteLength;
    previewWavCache.delete(key);
  }
  while (
    (previewWavCache.size >= MAX_PREVIEW_WAV_ENTRIES || previewWavCacheBytes + wav.byteLength > MAX_PREVIEW_WAV_BYTES) &&
    previewWavCache.size > 0
  ) {
    const oldestKey = previewWavCache.keys().next().value;
    if (!oldestKey) break;
    const oldest = previewWavCache.get(oldestKey);
    if (oldest) previewWavCacheBytes -= oldest.byteLength;
    previewWavCache.delete(oldestKey);
  }
  previewWavCache.set(key, wav);
  previewWavCacheBytes += wav.byteLength;
}

const ttsLimit = rateLimit({ windowMs: 60_000, max: 60 });

function clampSpeed(speed: number): number {
  return Math.round(Math.max(0.7, Math.min(1.2, speed)) * 100) / 100;
}

function normalizeIso2(lang?: string): string | undefined {
  if (!lang) return undefined;
  const base = lang.trim().toLowerCase().split(/[-_]/)[0];
  return /^[a-z]{2}$/.test(base) ? base : undefined;
}

async function fetchElevenLabsPcm(options: {
  apiKey: string;
  voiceId: string;
  modelId: string;
  text: string;
  speed: number;
  languageCode?: string;
}): Promise<Uint8Array> {
  const cleanedText = cleanTextForTts(options.text);
  if (!cleanedText) return new Uint8Array(0);

  const clampedSpeed = clampSpeed(options.speed);
  const payload: Record<string, unknown> = {
    text: cleanedText,
    model_id: options.modelId,
    apply_text_normalization: "auto",
  };
  // Pass explicit language_code for isolated short lookups (1-2 words) so single target words
  // like "enfrente" aren't misread by auto language detection.
  const wordCount = cleanedText.split(/\s+/).filter(Boolean).length;
  const iso2 = normalizeIso2(options.languageCode);
  if (iso2 && wordCount <= 2) {
    payload.language_code = iso2;
  }
  if (clampedSpeed !== 1.0) {
    payload.voice_settings = { speed: clampedSpeed };
  }

  let activeVoiceId = options.voiceId;
  for (let attempt = 0; attempt < 2; attempt++) {
    const res = await fetch(
      `https://api.elevenlabs.io/v1/text-to-speech/${encodeURIComponent(activeVoiceId)}?output_format=pcm_24000`,
      {
        method: "POST",
        headers: {
          "xi-api-key": options.apiKey,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(payload),
      },
    );
    if (res.ok) {
      return new Uint8Array(await res.arrayBuffer());
    }
    if (res.status === 402 && activeVoiceId !== FALLBACK_PREMADE_VOICE_ID && attempt === 0) {
      activeVoiceId = FALLBACK_PREMADE_VOICE_ID;
      continue;
    }
    if (res.status === 429 && attempt === 0) {
      await new Promise((resolve) => setTimeout(resolve, 300));
      continue;
    }

    const errText = await res.text().catch(() => "");
    console.error(`ElevenLabs TTS preview failed (${res.status}):`, errText);
    throw new HTTPException(502, { message: "Voice preview unavailable right now" });
  }
  throw new HTTPException(502, { message: "Voice preview unavailable right now" });
}

export const ttsRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .post("/preview", ttsLimit, async (c) => {
    const apiKey = (process.env.ELEVENLABS_API_KEY ?? process.env.ELEVEN_API_KEY ?? "").trim();
    if (!apiKey) {
      throw new HTTPException(500, { message: "ElevenLabs TTS is not configured" });
    }
    const modelId = (process.env.ELEVENLABS_MODEL || DEFAULT_ELEVENLABS_MODEL).trim();
    const userId = c.get("user").id;
    const body = await parseBody(c, previewSchema);
    const profile = await getProfile(userId);
    const chosenTutor = resolveTutor(
      body.tutorId ?? profile.tutorId,
      body.tutorVoice ?? profile.tutorVoice,
    );
    const speed = clampSpeed(body.speed ?? (body.slow ? 0.75 : 1.0));
    const langHint = body.language ?? body.defaultLanguage ?? profile.targetLanguage;
    const cleaned = cleanTextForTts(body.text);

    const cacheKey = createHash("sha256")
      .update(`${modelId}:${chosenTutor.voiceId}:${speed}:${normalizeIso2(langHint) ?? ""}:${cleaned}`)
      .digest("hex");

    let wav = getCachedWav(cacheKey);
    const cacheStatus = wav ? "HIT" : "MISS";
    if (!wav) {
      const pcmBuffer = await fetchElevenLabsPcm({
        apiKey,
        voiceId: chosenTutor.voiceId,
        modelId,
        text: body.text,
        speed,
        languageCode: langHint,
      });
      wav = buildWavFromPcm(pcmBuffer, 24000);
      putCachedWav(cacheKey, wav);
    }

    return new Response(Buffer.from(wav), {
      status: 200,
      headers: {
        "Content-Type": "audio/wav",
        "Content-Length": String(wav.byteLength),
        "Cache-Control": "private, max-age=86400",
        "X-TTS-Cache": cacheStatus,
      },
    });
  })
  .post("/friend-sample", ttsLimit, async (c) => {
    const apiKey = (process.env.ELEVENLABS_API_KEY ?? process.env.ELEVEN_API_KEY ?? "").trim();
    if (!apiKey) {
      throw new HTTPException(500, { message: "ElevenLabs TTS is not configured" });
    }
    const modelId = (process.env.ELEVENLABS_MODEL || DEFAULT_ELEVENLABS_MODEL).trim();
    const userId = c.get("user").id;
    const { tutorId } = await parseBody(c, friendSampleSchema);
    const profile = await getProfile(userId);
    const chosenTutor = resolveTutor(tutorId);
    const cacheKey = `${chosenTutor.id}:${profile.targetLanguage}:${profile.accent}:${profile.level}`;
    let sampleLine = friendSampleLineCache.get(cacheKey);
    if (!sampleLine) {
      sampleLine = await generateAiFriendSampleLine(chosenTutor.id, profile);
      if (friendSampleLineCache.size >= MAX_SAMPLE_CACHE) {
        const firstKey = friendSampleLineCache.keys().next().value;
        if (firstKey) friendSampleLineCache.delete(firstKey);
      }
      friendSampleLineCache.set(cacheKey, sampleLine);
    }

    const speed =
      profile.level === "A1" ? 0.9 : profile.level === "A2" || chosenTutor.pace === "slow" ? 0.94 : 1.0;

    const pcmBuffer = await fetchElevenLabsPcm({
      apiKey,
      voiceId: chosenTutor.voiceId,
      modelId,
      text: sampleLine,
      speed,
    });

    const wav = buildWavFromPcm(pcmBuffer, 24000);

    return new Response(wav, {
      status: 200,
      headers: {
        "Content-Type": "audio/wav",
        "Content-Length": String(wav.byteLength),
        "Cache-Control": "private, max-age=86400",
      },
    });
  });
