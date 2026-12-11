---
name: publish-android-release
description: Bump the Android version, generate user-facing release notes in the backend catalog and Android fallback, build a signed release AAB, publish to Google Play tracks (internal/alpha/beta/production), and push to main so users immediately see the new version and release notes in-app. Use whenever the user asks to create a new Android release, publish to Play Store, or push a build to private/closed/open testing.
---

# Publish Android Release

Always follow this end-to-end procedure when publishing a new ZunoAI Android release so Google Play, the backend `/api/app/version` catalog, and the in-app **About / What's New** screens stay in sync.

## 1. Review Changes Since the Last Release

1. Inspect recent commits and current version:
   ```bash
   git log -n 15 --oneline
   grep -nE "versionCode|versionName" android/app/build.gradle.kts
   ```
2. Determine the next version:
   - Increment `versionCode` by `+1`.
   - Bump `versionName` (patch by default, e.g. `1.0.15` → `1.0.16`, unless the user requests a minor/major bump).

## 2. Draft Release Notes (Two Formats)

From the commits since the previous release, write clear, user-facing release notes (no internal commit hashes or code jargon):

1. **Google Play plain-text notes (`en-US`, ≤ 500 characters):** 3–4 concise bullet points (`• ...`).
2. **Structured in-app release entry:**
   - `version`: e.g. `"1.0.16"`
   - `versionCode`: integer matching `build.gradle.kts`
   - `dateLabel`: formatted e.g. `"Dec 11, 2026"`
   - `summary`: 1-sentence overview
   - `highlights`: 2–4 items, each with `category` (`"new" | "improved" | "fixed"`), `title`, and `description`.

## 3. Update All Three Version & Release Note Sources

1. **`android/app/build.gradle.kts`**:
   - Update `versionCode` and `versionName`.
2. **`backend/src/lib/app-releases.ts`**:
   - Prepend the new `AppReleaseEntry` at the top of `ANDROID_RELEASES` (newest-first).
   - This powers `GET /api/app/version` so existing users on older builds immediately see the new version name, summary, and highlights when Play Store or the app checks for updates.
3. **`android/app/src/main/java/com/zuno/ai/data/AppUpdatesAndNotifications.kt`**:
   - Prepend the matching `AppReleaseNote` in `AppReleaseCatalog.bundledReleases(...)` (offline fallback). Keep the 2–3 most recent releases.

## 4. Verify Tests & Build Signed Release Bundle

1. Verify Play Console API access:
   ```bash
   node android/scripts/play-upload.mjs --check
   ```
2. Run backend tests and Android unit tests + signed release bundle:
   ```bash
   cd backend && pnpm test
   cd android && ./gradlew testDebugUnitTest compileDebugAndroidTestKotlin bundleRelease
   ```
   Confirm `android/app/build/outputs/bundle/release/app-release.aab` builds and signs cleanly.

## 5. Publish to Google Play

1. Upload the `.aab` to the primary requested track (usually `internal` for private testing):
   ```bash
   node android/scripts/play-upload.mjs \
     --aab android/app/build/outputs/bundle/release/app-release.aab \
     --track internal \
     --status completed \
     --release-name "<versionName> (<versionCode>)" \
     --release-notes "<playStoreNotes>"
   ```
2. Promote the same `versionCode` to any additional requested tracks (e.g. `alpha` for closed testing, `beta`, or `production`) using `--version-code` instead of re-uploading:
   ```bash
   node android/scripts/play-upload.mjs \
     --version-code <versionCode> \
     --track alpha \
     --status completed \
     --release-name "<versionName> (<versionCode>)" \
     --release-notes "<playStoreNotes>"
   ```

## 6. Commit & Push to `main`

Commit the version bump and release notes together and push to `origin/main`:
```bash
git add android/app/build.gradle.kts backend/src/lib/app-releases.ts android/app/src/main/java/com/zuno/ai/data/AppUpdatesAndNotifications.kt
git commit -m "chore(release): publish Android <versionName> (<versionCode>) with release notes"
git push origin main
```
Pushing to `main` triggers Railway auto-deploy for `backend/`, making `/api/app/version` serve the new release notes live to all users.

## 7. Report Summary

Report:
- New `versionName (versionCode)` and commit hash
- Bundle size & SHA-256
- Published Play Console tracks and edit IDs
- Final `en-US` release notes published
