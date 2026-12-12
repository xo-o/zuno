import { Hono } from "hono";
import { resolveAndroidVersionPayload } from "../lib/app-releases.js";
import { resolveRequestLang } from "../lib/ui-copy.js";

export const appVersionRoutes = new Hono();

function parsePositiveInt(raw: string | undefined): number | undefined {
  if (!raw) return undefined;
  const parsed = Number.parseInt(raw, 10);
  return Number.isFinite(parsed) && parsed > 0 ? parsed : undefined;
}

/**
 * Public app version & release notes endpoint.
 * GET /api/app/version?platform=android&versionCode=16&versionName=1.0.14&availableVersionCode=17&lang=es
 */
appVersionRoutes.get("/version", (c) => {
  const platform = (c.req.query("platform") ?? "android").toLowerCase();
  if (platform !== "android") {
    return c.json({ error: `Unsupported platform: ${platform}` }, 400);
  }

  const currentVersionCode = parsePositiveInt(c.req.query("versionCode"));
  const availableVersionCode = parsePositiveInt(c.req.query("availableVersionCode"));
  const lang = resolveRequestLang(c);

  c.header("Cache-Control", "no-store");
  return c.json(
    resolveAndroidVersionPayload({
      currentVersionCode,
      availableVersionCode,
      lang,
    })
  );
});
