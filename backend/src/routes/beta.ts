import { randomUUID } from "node:crypto";
import { Hono } from "hono";
import { z } from "zod";
import { betaSignups } from "../db/app-schema.js";
import { db } from "../db/index.js";
import { sendBetaWelcomeEmail } from "../lib/email.js";
import { clientIp, createLimiter } from "../lib/http.js";

const betaLimit = createLimiter({
  windowMs: 60 * 60_000,
  max: 10,
  message: "Too many signups. Please try again later.",
});

const betaSchema = z.object({
  email: z.string({ error: "Enter a valid email address." }).trim().pipe(z.email("Enter a valid email address.").max(254)),
  platform: z.enum(["android", "ios"], { error: "Select a platform." }),
  targetLanguage: z.string().optional(),
});

export const betaRoutes = new Hono().post("/signup", async (c) => {
  const raw = await c.req.json().catch(() => undefined);
  const parsed = betaSchema.safeParse(raw ?? {});
  if (!parsed.success) return c.json({ error: parsed.error.issues[0]?.message ?? "Invalid request." }, 400);

  betaLimit(c, clientIp(c));

  const { email, platform, targetLanguage } = parsed.data;
  const lowerEmail = email.toLowerCase();

  try {
    await db
      .insert(betaSignups)
      .values({
        id: randomUUID(),
        email: lowerEmail,
        platform,
        targetLanguage,
      })
      .onConflictDoNothing({ target: [betaSignups.email, betaSignups.platform] });

    try {
      await sendBetaWelcomeEmail({ to: lowerEmail, platform });
    } catch (emailError) {
      console.error("Failed to send beta welcome email:", emailError);
    }

    return c.json({ ok: true });
  } catch (error) {
    console.error("Failed to sign up for beta:", error);
    return c.json({ error: "Something went wrong. Please try again." }, 500);
  }
});
