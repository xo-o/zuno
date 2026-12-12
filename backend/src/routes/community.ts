import { Hono } from "hono";
import { getWeeklyLeague } from "../lib/activity.js";
import { requireAuth, type AuthEnv } from "../lib/http.js";
import { getProfile } from "../lib/profile.js";
import { resolveRequestLang } from "../lib/ui-copy.js";

export const communityRoutes = new Hono<AuthEnv>()
  .use(requireAuth)
  .get("/league", async (c) => {
    const userId = c.get("user").id;
    const profile = await getProfile(userId);
    const lang = resolveRequestLang(c, profile.nativeLanguage);
    const league = await getWeeklyLeague(userId, profile.targetLanguage, new Date(), lang);
    return c.json(league);
  });
