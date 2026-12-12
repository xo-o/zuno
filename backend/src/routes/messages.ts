import { Hono } from "hono";
import { HTTPException } from "hono/http-exception";
import { z } from "zod";
import { parseBody, rateLimit, requireAuth, type AuthEnv } from "../lib/http.js";
import {
  declinePeerCall,
  deletePeerConversation,
  endPeerCall,
  findOrCreatePeerConversation,
  generateCoachPrompts,
  getMessagesOverview,
  getPeerConversationDetail,
  joinPeerCall,
  markPeerConversationRead,
  pingPeerCall,
  reportPeerUser,
  sendPeerMessage,
  sendPeerVoiceNote,
  setOpenToSpeak,
  setPartner,
  startPeerCall,
  translatePeerMessage,
  updatePeerConversation,
} from "../lib/peers.js";
import { MAX_ATTACHMENTS_PER_MESSAGE } from "../lib/attachments.js";
import { resolveTutor, TUTOR_IDS } from "../lib/voices.js";
import { getProfile, resolveExplanationLanguage } from "../lib/profile.js";
import { resolveRequestLang } from "../lib/ui-copy.js";

const openToSpeakSchema = z.object({
  openToSpeak: z.boolean(),
});

const peerMessageSchema = z
  .object({
    text: z.string().trim().max(2000).default(""),
    attachmentIds: z.array(z.string().min(1).max(64)).max(MAX_ATTACHMENTS_PER_MESSAGE).default([]),
  })
  .refine((body) => body.text.length > 0 || body.attachmentIds.length > 0, {
    message: "Message must include text or at least one attachment",
  });

const peerUpdateSchema = z.object({
  muted: z.boolean(),
});

const peerReportSchema = z.object({
  reason: z.string().trim().min(1).max(60),
  details: z.string().trim().max(1000).optional(),
  alsoBlock: z.boolean().optional().default(false),
});

const PEER_VOICE_NOTE_MIMES: Record<string, string> = {
  "audio/mp4": "m4a",
  "audio/m4a": "m4a",
  "audio/x-m4a": "m4a",
  "audio/aac": "aac",
  "audio/wav": "wav",
  "audio/x-wav": "wav",
  "audio/webm": "webm",
  "audio/ogg": "ogg",
};
const MAX_PEER_VOICE_NOTE_BYTES = 10 * 1024 * 1024;

const startCallSchema = z.object({
  cameraEnabled: z.boolean().default(false),
});

const endCallSchema = z.object({
  durationSec: z.number().int().min(0).max(36_000).default(0),
  isVideo: z.boolean().default(false),
});

const coachPromptMessageSchema = z.object({
  role: z.enum(["user", "other"]),
  text: z.string().trim().min(1).max(300),
});

const coachPromptsSchema = z.object({
  mode: z.enum(["freetalk", "peer", "ai_friend"]).optional(),
  tutorId: z.enum(TUTOR_IDS).optional(),
  targetLanguage: z.string().trim().min(2).max(16).optional(),
  contextLabel: z.string().trim().max(160).optional(),
  partnerName: z.string().trim().max(80).optional(),
  lastLine: z.string().trim().max(400).optional(),
  recentMessages: z.array(coachPromptMessageSchema).max(10).optional(),
});

const messageLimit = rateLimit({ windowMs: 60_000, max: 60 });

export const messagesHubRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .get("/overview", async (c) => {
    const userId = c.get("user").id;
    const profile = await getProfile(userId);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const overview = await getMessagesOverview(userId, lang);
    return c.json(overview);
  })
  .patch("/open-to-speak", async (c) => {
    const { openToSpeak } = await parseBody(c, openToSpeakSchema);
    const updated = await setOpenToSpeak(c.get("user").id, openToSpeak);
    return c.json({ openToSpeak: updated });
  })
  .post("/partners/:partnerId", async (c) => {
    await setPartner(c.get("user").id, c.req.param("partnerId"), true);
    return c.json({ isPartner: true });
  })
  .delete("/partners/:partnerId", async (c) => {
    await setPartner(c.get("user").id, c.req.param("partnerId"), false);
    return c.json({ isPartner: false });
  })
  .post("/people/:partnerId/open", async (c) => {
    const userId = c.get("user").id;
    const partnerId = c.req.param("partnerId");
    if (partnerId === userId) throw new HTTPException(400, { message: "Cannot start a chat with yourself" });
    const profile = await getProfile(userId);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const conv = await findOrCreatePeerConversation(userId, partnerId);
    const detail = await getPeerConversationDetail(userId, conv.id, lang);
    if (!detail) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json(detail);
  })
  .get("/people/:conversationId", async (c) => {
    const userId = c.get("user").id;
    const profile = await getProfile(userId);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const detail = await getPeerConversationDetail(userId, c.req.param("conversationId"), lang);
    if (!detail) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json(detail);
  })
  .post("/people/:conversationId/read", async (c) => {
    const ok = await markPeerConversationRead(c.get("user").id, c.req.param("conversationId"));
    if (!ok) throw new HTTPException(404, { message: "Conversation not found" });
    return c.body(null, 204);
  })
  .post("/people/:conversationId/messages", messageLimit, async (c) => {
    const { text, attachmentIds } = await parseBody(c, peerMessageSchema);
    const saved = await sendPeerMessage(c.get("user").id, c.req.param("conversationId"), text, attachmentIds);
    if (!saved) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json({ message: saved }, 201);
  })
  .post("/people/:conversationId/voice-note", messageLimit, async (c) => {
    const form = await c.req.formData().catch(() => {
      throw new HTTPException(400, { message: "Expected multipart form data" });
    });
    const audioField = form.get("audio");
    if (!(audioField instanceof File)) {
      throw new HTTPException(400, { message: "Missing audio file" });
    }
    const rawMime = (audioField.type || "audio/mp4").split(";")[0].trim().toLowerCase();
    const ext = PEER_VOICE_NOTE_MIMES[rawMime];
    if (!ext) {
      throw new HTTPException(415, { message: "Unsupported audio format" });
    }
    if (audioField.size === 0 || audioField.size > MAX_PEER_VOICE_NOTE_BYTES) {
      throw new HTTPException(413, { message: "Voice note exceeds maximum size" });
    }
    const durationSec = Math.max(1, Math.min(300, Math.round(Number(form.get("durationSec") ?? 1) || 1)));
    let waveform: number[] = [];
    const rawWaveform = form.get("waveform");
    if (typeof rawWaveform === "string" && rawWaveform.trim()) {
      try {
        const parsed = JSON.parse(rawWaveform);
        if (Array.isArray(parsed)) {
          waveform = parsed.map((v) => Number(v)).filter((v) => Number.isFinite(v));
        }
      } catch {
        waveform = [];
      }
    }
    const audioBytes = Buffer.from(await audioField.arrayBuffer());
    const saved = await sendPeerVoiceNote(c.get("user").id, c.req.param("conversationId"), {
      audioBytes,
      mimeType: rawMime === "audio/m4a" || rawMime === "audio/x-m4a" ? "audio/mp4" : rawMime,
      ext,
      durationSec,
      waveform,
    });
    if (!saved) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json({ message: saved }, 201);
  })
  .post("/people/:conversationId/messages/:messageId/translate", messageLimit, async (c) => {
    const result = await translatePeerMessage(
      c.get("user").id,
      c.req.param("conversationId"),
      c.req.param("messageId"),
    );
    if (!result) throw new HTTPException(404, { message: "Message not found" });
    return c.json(result);
  })
  .patch("/people/:conversationId", async (c) => {
    const { muted } = await parseBody(c, peerUpdateSchema);
    const updated = await updatePeerConversation(c.get("user").id, c.req.param("conversationId"), muted);
    if (!updated) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json(updated);
  })
  .post("/people/:conversationId/report", async (c) => {
    const body = await parseBody(c, peerReportSchema);
    const reported = await reportPeerUser(
      c.get("user").id,
      c.req.param("conversationId"),
      body.reason,
      body.details,
      body.alsoBlock,
    );
    if (!reported) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json(reported, 201);
  })
  .delete("/people/:conversationId", async (c) => {
    const ok = await deletePeerConversation(c.get("user").id, c.req.param("conversationId"));
    if (!ok) throw new HTTPException(404, { message: "Conversation not found" });
    return c.body(null, 204);
  })
  .post("/people/:conversationId/call", async (c) => {
    const { cameraEnabled } = await parseBody(c, startCallSchema);
    const started = await startPeerCall(c.get("user").id, c.req.param("conversationId"), cameraEnabled);
    if (!started) throw new HTTPException(404, { message: "Conversation not found" });
    return c.json(started, 201);
  })
  .post("/calls/:callId/join", async (c) => {
    const joined = await joinPeerCall(c.get("user").id, c.req.param("callId"));
    if (!joined) throw new HTTPException(404, { message: "Call room not found" });
    return c.json(joined);
  })
  .post("/calls/:callId/decline", async (c) => {
    const declined = await declinePeerCall(c.get("user").id, c.req.param("callId"));
    if (!declined) throw new HTTPException(404, { message: "Call room not found" });
    return c.json({ call: declined });
  })
  .post("/calls/:callId/ping", async (c) => {
    const pinged = await pingPeerCall(c.get("user").id, c.req.param("callId"));
    if (!pinged) throw new HTTPException(404, { message: "Call room not found" });
    return c.json(pinged);
  })
  .post("/calls/:callId/end", async (c) => {
    const body = await parseBody(c, endCallSchema);
    const ended = await endPeerCall(c.get("user").id, c.req.param("callId"), body.durationSec, body.isVideo);
    if (!ended) throw new HTTPException(404, { message: "Call room not found" });
    return c.json(ended);
  })
  .post("/coach-prompts", async (c) => {
    const profile = await getProfile(c.get("user").id);
    const body = await parseBody(c, coachPromptsSchema);
    const tutor = body.tutorId ? resolveTutor(body.tutorId) : resolveTutor(profile.tutorId, profile.tutorVoice);
    const prompts = await generateCoachPrompts({
      mode: body.mode ?? (body.tutorId ? "ai_friend" : undefined),
      targetLanguage: body.targetLanguage ?? profile.targetLanguage,
      nativeLanguage: resolveExplanationLanguage(profile),
      level: profile.level,
      tutorName: tutor.name,
      tutorSubtitle: tutor.chatSubtitle,
      contextLabel: body.contextLabel,
      partnerName: body.partnerName,
      lastLine: body.lastLine,
      recentMessages: body.recentMessages,
    });
    return c.json(prompts);
  });
