import { z } from "zod";

const API_BASE = "https://generativelanguage.googleapis.com/v1beta/models";
const DEFAULT_MODEL = "gemini-2.5-flash";
const REQUEST_TIMEOUT_MS = 30_000;

export class GeminiError extends Error {
  constructor(message: string, readonly status?: number) {
    super(message);
    this.name = "GeminiError";
  }
}

/** A file sent with a turn: inline bytes (images and PDFs, base64-encoded) or a URI Gemini fetches itself (YouTube). */
export type GeminiFile = { mimeType: string; data: string } | { mimeType?: string; fileUri: string };

export type GeminiTurn = { role: "user" | "model"; text: string; files?: GeminiFile[] };

export type GeminiThinking = "none" | "low" | "medium" | "high";

type GenerateOptions<T extends z.ZodType> = {
  system: string;
  /** Either a single prompt or a full conversation history. */
  contents: string | GeminiTurn[];
  schema: T;
  thinking?: GeminiThinking;
  temperature?: number;
  timeoutMs?: number;
};

/** Maps our thinking preference to the model's wire format (zero thinking by default for fast chat latency). */
export function buildThinkingConfig(thinking: GeminiThinking, model: string): Record<string, unknown> {
  if (thinking === "none") {
    if (/^gemini-3\.(?:[789])/.test(model)) {
      return { thinkingLevel: "low" };
    }
    if (/^gemini-3/.test(model)) {
      return { thinkingLevel: "minimal" };
    }
    return { thinkingBudget: 0 };
  }
  return { thinkingLevel: thinking };
}

/**
 * Calls Gemini with a JSON schema and validates the reply with the matching zod schema,
 * so callers always get typed, well-formed data or a GeminiError.
 */
export async function generateJson<T extends z.ZodType>(options: GenerateOptions<T>): Promise<z.infer<T>> {
  const apiKey = process.env.GEMINI_API_KEY;
  if (!apiKey) throw new GeminiError("GEMINI_API_KEY is not configured");

  const model = process.env.GEMINI_MODEL || DEFAULT_MODEL;
  const contents =
    typeof options.contents === "string"
      ? [{ role: "user", parts: [{ text: options.contents }] }]
      : options.contents.map((turn) => ({
          role: turn.role,
          parts: [
            ...(turn.files ?? []).map((file) =>
              "data" in file
                ? { inlineData: { mimeType: file.mimeType, data: file.data } }
                : { fileData: { fileUri: file.fileUri, ...(file.mimeType && { mimeType: file.mimeType }) } },
            ),
            { text: turn.text },
          ],
        }));

  const body = {
    systemInstruction: { parts: [{ text: options.system }] },
    contents,
    generationConfig: {
      temperature: options.temperature ?? 0.7,
      thinkingConfig: buildThinkingConfig(options.thinking ?? "none", model),
      responseMimeType: "application/json",
      responseJsonSchema: z.toJSONSchema(options.schema, { target: "draft-7" }),
    },
  };

  const response = await fetch(`${API_BASE}/${model}:generateContent`, {
    method: "POST",
    headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
    body: JSON.stringify(body),
    signal: AbortSignal.timeout(options.timeoutMs ?? REQUEST_TIMEOUT_MS),
  }).catch((err: unknown) => {
    throw new GeminiError(`Gemini request failed: ${err instanceof Error ? err.message : String(err)}`);
  });

  if (!response.ok) {
    const detail = await response.text().catch(() => "");
    throw new GeminiError(`Gemini returned ${response.status}: ${detail.slice(0, 300)}`, response.status);
  }

  const payload = (await response.json()) as {
    candidates?: { content?: { parts?: { text?: string; thought?: boolean }[] }; finishReason?: string }[];
  };
  const text = payload.candidates?.[0]?.content?.parts
    ?.filter((part) => !part.thought && part.text)
    .map((part) => part.text)
    .join("");
  if (!text) {
    throw new GeminiError(`Gemini returned no content (${payload.candidates?.[0]?.finishReason ?? "unknown"})`);
  }

  let parsed: unknown;
  try {
    parsed = JSON.parse(text);
  } catch {
    throw new GeminiError("Gemini returned malformed JSON");
  }
  const result = options.schema.safeParse(parsed);
  if (!result.success) throw new GeminiError(`Gemini reply failed validation: ${result.error.message}`);
  return result.data;
}
