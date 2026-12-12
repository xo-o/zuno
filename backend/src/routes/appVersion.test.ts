import assert from "node:assert/strict";
import test from "node:test";
import { ANDROID_RELEASES, resolveAndroidVersionPayload } from "../lib/app-releases.js";
import { UI_LOCALES } from "../lib/ui-copy.js";
import { appVersionRoutes } from "./appVersion.js";

test("resolveAndroidVersionPayload returns latest release by default", () => {
  const payload = resolveAndroidVersionPayload({ currentVersionCode: 16 });
  assert.equal(payload.platform, "android");
  assert.equal(payload.latestVersion, ANDROID_RELEASES[0].version);
  assert.equal(payload.latestVersionCode, ANDROID_RELEASES[0].versionCode);
  assert.equal(payload.required, false);
  assert.ok(payload.highlights.length > 0);
  assert.equal(payload.releases.length, ANDROID_RELEASES.length);
});

test("resolveAndroidVersionPayload matches availableVersionCode when provided", () => {
  const payload = resolveAndroidVersionPayload({
    currentVersionCode: 15,
    availableVersionCode: 16,
  });
  assert.equal(payload.latestVersion, "1.0.14");
  assert.equal(payload.latestVersionCode, 16);
});

test("resolveAndroidVersionPayload flags required updates below minSupportedVersionCode", () => {
  const payload = resolveAndroidVersionPayload({
    currentVersionCode: 10,
    minSupportedVersionCode: 15,
  });
  assert.equal(payload.required, true);
});

test("GET /version returns 200 with no-store header for android", async () => {
  const res = await appVersionRoutes.request(
    "/version?platform=android&versionCode=16&versionName=1.0.14&availableVersionCode=17"
  );
  assert.equal(res.status, 200);
  assert.equal(res.headers.get("cache-control"), "no-store");
  const body = (await res.json()) as { latestVersion: string; latestVersionCode: number; releases: unknown[] };
  assert.equal(body.latestVersion, "1.0.15");
  assert.equal(body.latestVersionCode, 17);
  assert.ok(Array.isArray(body.releases) && body.releases.length >= 2);
});

test("GET /version localizes release notes via ?lang= and Accept-Language across all 17 locales", async () => {
  // Query param ?lang=es
  const resEs = await appVersionRoutes.request("/version?platform=android&lang=es");
  assert.equal(resEs.status, 200);
  const bodyEs = (await resEs.json()) as {
    summary: string;
    releasedAtLabel: string;
    highlights: Array<{ title: string; description: string }>;
    releases: Array<{ version: string; summary: string; dateLabel: string }>;
  };
  assert.notEqual(bodyEs.summary, ANDROID_RELEASES[0].summary);
  assert.ok(bodyEs.summary.includes("ZunoAI"));
  assert.notEqual(bodyEs.highlights[0].title, ANDROID_RELEASES[0].highlights[0].title);

  // Accept-Language header fallback
  const resJa = await appVersionRoutes.request("/version?platform=android", {
    headers: { "Accept-Language": "ja-JP,ja;q=0.9,en;q=0.8" },
  });
  assert.equal(resJa.status, 200);
  const bodyJa = (await resJa.json()) as { summary: string; releasedAtLabel: string };
  assert.ok(bodyJa.summary.includes("ZunoAI"));
  assert.ok(bodyJa.releasedAtLabel.includes("2026"));

  // Every release has localized non-empty copy across all 17 UI locales
  for (const locale of UI_LOCALES) {
    const payload = resolveAndroidVersionPayload({ lang: locale });
    assert.equal(payload.releases.length, ANDROID_RELEASES.length);
    for (let i = 0; i < ANDROID_RELEASES.length; i++) {
      const enEntry = ANDROID_RELEASES[i];
      const locEntry = payload.releases[i];
      assert.ok(locEntry.summary.trim().length > 0);
      assert.ok(locEntry.dateLabel.trim().length > 0);
      assert.equal(locEntry.highlights.length, enEntry.highlights.length);
      if (locale !== "en") {
        assert.notEqual(locEntry.summary, enEntry.summary, `${enEntry.version}.${locale} should be translated`);
      }
    }
  }
});
