import { RELEASE_TRANSLATIONS } from "./app-releases-i18n.js";
import { resolveUiLocale, type UiLocale } from "./ui-copy.js";

export type ReleaseHighlightCategory = "new" | "improved" | "fixed";

export interface AppReleaseHighlight {
  category: ReleaseHighlightCategory;
  title: string;
  description: string;
}

export interface AppReleaseEntry {
  version: string;
  versionCode: number;
  dateLabel: string;
  summary: string;
  highlights: AppReleaseHighlight[];
}

export const ANDROID_STORE_URL =
  "https://play.google.com/store/apps/details?id=com.zuno.ai";

const RELEASE_DATES_ISO: Record<string, string> = {
  "1.0.20": "2026-12-12",
  "1.0.19": "2026-12-12",
  "1.0.18": "2026-12-11",
  "1.0.17": "2026-12-11",
  "1.0.16": "2026-12-11",
  "1.0.15": "2026-12-11",
  "1.0.14": "2026-12-11",
  "1.0.13": "2026-12-10",
};

export function formatReleaseDateLabel(isoDate: string | undefined, fallbackLabel: string, lang: UiLocale): string {
  if (!isoDate) return fallbackLabel;
  if (lang === "en") return fallbackLabel;
  const parsed = new Date(`${isoDate}T12:00:00Z`);
  if (Number.isNaN(parsed.getTime())) return fallbackLabel;
  try {
    return new Intl.DateTimeFormat(lang, {
      month: "short",
      day: "numeric",
      year: "numeric",
      timeZone: "UTC",
    }).format(parsed);
  } catch {
    return fallbackLabel;
  }
}

export function localizeReleaseEntry(entry: AppReleaseEntry, lang?: string | null): AppReleaseEntry {
  const locale = resolveUiLocale(lang);
  const dateLabel = formatReleaseDateLabel(RELEASE_DATES_ISO[entry.version], entry.dateLabel, locale);
  if (locale === "en") {
    return { ...entry, dateLabel, highlights: entry.highlights.map((h) => ({ ...h })) };
  }
  const translated = RELEASE_TRANSLATIONS[entry.version]?.[locale];
  if (!translated) {
    return { ...entry, dateLabel, highlights: entry.highlights.map((h) => ({ ...h })) };
  }
  return {
    ...entry,
    dateLabel,
    summary: translated.summary,
    highlights: entry.highlights.map((h, idx) => ({
      category: h.category,
      title: translated.highlights[idx]?.title ?? h.title,
      description: translated.highlights[idx]?.description ?? h.description,
    })),
  };
}

/**
 * Ordered newest-first. Prepend a new entry here whenever publishing a new Android release
 * (see `.agents/skills/publish-android-release/SKILL.md`).
 */
export const ANDROID_RELEASES: readonly AppReleaseEntry[] = [
  {
    version: "1.0.20",
    versionCode: 22,
    dateLabel: "Dec 12, 2026",
    summary:
      "Smoother ZunoAI Home orb transitions, multi-line chat typing, full-context Free Talk resume, and smarter Ideas suggestions.",
    highlights: [
      {
        category: "improved",
        title: "Seamless Home orb & voice transitions",
        description:
          "Pressing the Home orb immediately morphs into the connecting state and smoothly transitions into your Zuno voice call when held.",
      },
      {
        category: "improved",
        title: "Multi-line chat keyboard",
        description:
          "Press Enter on your keyboard to insert line breaks across every chat, and send messages only when you tap the Send button.",
      },
      {
        category: "fixed",
        title: "Free Talk resume with full context",
        description:
          "Continuing a recent Free Talk session from the sidebar now opens your chat and Zuno Voice Orb while remembering your previous conversation.",
      },
      {
        category: "improved",
        title: "History-aware Ideas tips",
        description:
          "Ideas now adapts to your recent conversation and offers natural greetings and icebreakers when starting a fresh chat.",
      },
    ],
  },
  {
    version: "1.0.19",
    versionCode: 21,
    dateLabel: "Dec 12, 2026",
    summary:
      "Clearer navigation across ZunoAI: Topics are now Courses, Chats is now Messages, and Free Talk & Notifications are cleaner.",
    highlights: [
      {
        category: "improved",
        title: "Topics are now Courses",
        description:
          "Guided learning paths now use Courses consistently across the sidebar, library, and session screens.",
      },
      {
        category: "improved",
        title: "Chats is now Messages",
        description:
          "Your messaging hub is now Messages with a unified All tab alongside AI Friends and People.",
      },
      {
        category: "improved",
        title: "Cleaner Free Talk & Notifications",
        description:
          "Consistent Free Talk naming, a shorter New session button in the drawer, and a simpler Notifications header.",
      },
    ],
  },
  {
    version: "1.0.18",
    versionCode: 20,
    dateLabel: "Dec 11, 2026",
    summary:
      "Redesigned interactive Topic lessons guided by ZunoAI, smarter app-switch pause & replay, and cleaner discovery.",
    highlights: [
      {
        category: "new",
        title: "Redesigned Topic sessions",
        description:
          "Clearer step-by-step speaking, listening, and writing prompts led by ZunoAI so you always know what to do next.",
      },
      {
        category: "improved",
        title: "Smart pause & replay on app switch",
        description:
          "Switching apps mid-lesson pauses automatically, and tapping Continue replays the current phrase so you never lose your place.",
      },
      {
        category: "improved",
        title: "Streamlined Topics & Roleplays browse",
        description:
          "Cleaner full-width search and refined lesson detail cards for faster navigation.",
      },
    ],
  },
  {
    version: "1.0.17",
    versionCode: 19,
    dateLabel: "Dec 11, 2026",
    summary:
      "9 new global UI languages including Chinese & Arabic (with full RTL layout), plus rock-solid app language persistence.",
    highlights: [
      {
        category: "new",
        title: "9 new global UI languages",
        description:
          "Full app menus and notifications in Chinese, Hindi, Arabic, Russian, Indonesian, Japanese, Korean, Turkish, and Vietnamese.",
      },
      {
        category: "new",
        title: "Right-to-left (RTL) layout for Arabic",
        description:
          "Switching to Arabic now mirrors navigation, rows, and directional icons cleanly across the app.",
      },
      {
        category: "fixed",
        title: "App language now persists reliably",
        description:
          "Your selected app language stays saved across restarts and Play Store installs, with accurate device-language matching on Android 13+.",
      },
    ],
  },
  {
    version: "1.0.16",
    versionCode: 18,
    dateLabel: "Dec 11, 2026",
    summary:
      "Native Google Play in-app updates, live What's New release history, and reliable update status checks.",
    highlights: [
      {
        category: "new",
        title: "In-app Google Play updates",
        description:
          "Update ZunoAI right from Settings → About with automatic detection for your Play track.",
      },
      {
        category: "improved",
        title: "Live What's New release notes",
        description:
          "Always see the latest release highlights and version history directly from ZunoAI.",
      },
      {
        category: "fixed",
        title: "Accurate update check status",
        description:
          "Clearly distinguishes connection issues from being up to date when checking for new versions.",
      },
    ],
  },
  {
    version: "1.0.15",
    versionCode: 17,
    dateLabel: "Dec 11, 2026",
    summary:
      "Clearer voice calls with noise cancellation, smarter turn detection, and voice note silence detection.",
    highlights: [
      {
        category: "new",
        title: "Studio-grade noise cancellation",
        description:
          "Background noise filtering and hardware echo cancellation keep your voice crisp in busy spaces.",
      },
      {
        category: "improved",
        title: "Smarter turn detection & audio routing",
        description:
          "More natural pauses across all 20 languages, smoother speaker/headset switching, and synced mute states.",
      },
      {
        category: "fixed",
        title: "Voice note silence detection",
        description:
          "Detects silent recordings locally and gives clear feedback when no speech is captured.",
      },
    ],
  },
  {
    version: "1.0.14",
    versionCode: 16,
    dateLabel: "Dec 11, 2026",
    summary:
      "Faster 500ms hold-to-call from Home, top-20 global languages, and consistent explanation language settings.",
    highlights: [
      {
        category: "improved",
        title: "Instant 500ms hold-to-call",
        description:
          "Press and hold the Home voice orb for half a second to jump straight into a call.",
      },
      {
        category: "new",
        title: "Top 20 global languages",
        description:
          "Choose from 20 supported languages with dedicated ElevenLabs voices and per-language explanation settings.",
      },
      {
        category: "fixed",
        title: "Consistent language switching",
        description:
          "Home, Topics, Roleplays, and AI Friends stay cleanly aligned when you change target or teaching languages.",
      },
    ],
  },
  {
    version: "1.0.13",
    versionCode: 15,
    dateLabel: "Dec 10, 2026",
    summary:
      "1:1 peer chat with voice notes, attachments, live presence, and refreshed V2 visuals.",
    highlights: [
      {
        category: "new",
        title: "Peer chat & voice notes",
        description:
          "Practice directly with other learners using text, voice notes, attachments, and instant translations.",
      },
      {
        category: "improved",
        title: "Live presence & V2 visual polish",
        description:
          "Real-time online status indicators, updated color tokens, and crisp Lexend typography.",
      },
    ],
  },
];

export interface AndroidVersionResponse {
  platform: "android";
  latestVersion: string;
  latestVersionCode: number;
  minSupportedVersionCode: number;
  required: boolean;
  summary: string;
  releasedAtLabel: string;
  highlights: AppReleaseHighlight[];
  storeUrl: string;
  releases: AppReleaseEntry[];
}

export function resolveAndroidVersionPayload(options: {
  currentVersionCode?: number;
  availableVersionCode?: number;
  minSupportedVersionCode?: number;
  lang?: string | null;
}): AndroidVersionResponse {
  const locale = resolveUiLocale(options.lang);
  const minSupported =
    options.minSupportedVersionCode ??
    Math.max(1, Number.parseInt(process.env.ANDROID_MIN_SUPPORTED_VERSION_CODE ?? "1", 10) || 1);

  const localizedReleases = ANDROID_RELEASES.map((entry) => localizeReleaseEntry(entry, locale));
  const latestCatalog = localizedReleases[0];
  const requestedCode =
    options.availableVersionCode && options.availableVersionCode > 0
      ? options.availableVersionCode
      : undefined;

  const matched = requestedCode
    ? localizedReleases.find((entry) => entry.versionCode === requestedCode)
    : undefined;

  const target = matched ?? latestCatalog;
  const effectiveLatestCode =
    requestedCode && !matched && requestedCode > latestCatalog.versionCode
      ? requestedCode
      : target.versionCode;

  const currentCode = options.currentVersionCode ?? 0;
  const required = currentCode > 0 && currentCode < minSupported;

  return {
    platform: "android",
    latestVersion: target.version,
    latestVersionCode: effectiveLatestCode,
    minSupportedVersionCode: minSupported,
    required,
    summary: target.summary,
    releasedAtLabel: target.dateLabel,
    highlights: target.highlights,
    storeUrl: ANDROID_STORE_URL,
    releases: localizedReleases,
  };
}
