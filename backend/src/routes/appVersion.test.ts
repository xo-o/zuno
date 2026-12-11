import assert from "node:assert/strict";
import test from "node:test";
import { ANDROID_RELEASES, resolveAndroidVersionPayload } from "../lib/app-releases.js";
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
