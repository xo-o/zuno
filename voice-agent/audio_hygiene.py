"""Unified audio/transcript noise hygiene and script-family verification for ZunoAI voice modes."""

from __future__ import annotations

import re
import unicodedata

# Bracketed or parenthesized non-speech audio event markers emitted by STT engines
# e.g. "(coughing)", "[music]", "(background noise)", "(laughter)", "(inaudible)", "[silence]"
_AUDIO_EVENT_TAG_RE = re.compile(
    r"[\(\[\{]\s*(?:"
    r"music|singing|applause|laughter|laughing|laughs?|chuckles?|cough(?:ing|s)?|"
    r"sneez(?:e|ing)|sigh(?:s|ing)?|breath(?:e|ing)?|gasp(?:ing)?|yawn(?:ing)?|"
    r"snor(?:e|ing)|throat\s*clearing|clears?\s*throat|background\s*(?:noise|chatter|voices?|music|tv|sound)?|"
    r"noise|static|silence|inaudible|unintelligible|crosstalk|beep|ringing|clicking|"
    r"typing|footsteps|door|wind|traffic|siren|dog\s*barking|baby\s*crying|"
    r"foreign\s*language|speaking\s*in\s*foreign\s*language|blank_audio"
    r")\s*[\)\]\}]",
    re.IGNORECASE,
)

# Common single-utterance STT silence hallucinations when confidence is low
_LOW_CONF_FILLER_NOISE = frozenset({
    "uh", "um", "uhh", "umm", "hmm", "hm", "mm", "mhm", "ah", "eh", "oh",
    "shh", "psst", "tss", "tsk", "pff", "huh",
})

# Script families for the 20 supported languages (ISO-639-1 base code -> script family)
LANG_SCRIPT_FAMILY: dict[str, str] = {
    "en": "latin",
    "es": "latin",
    "fr": "latin",
    "de": "latin",
    "it": "latin",
    "pt": "latin",
    "nl": "latin",
    "pl": "latin",
    "tr": "latin",
    "vi": "latin",
    "id": "latin",
    "sv": "latin",
    "ru": "cyrillic",
    "uk": "cyrillic",
    "ar": "arabic",
    "hi": "devanagari",
    "ja": "japanese",
    "ko": "hangul",
    "zh": "han",
    "th": "thai",
    "el": "greek",
}


def strip_audio_event_tags(text: str) -> str:
    """Removes bracketed/parenthesized non-speech STT audio event annotations."""
    if not text:
        return ""
    cleaned = _AUDIO_EVENT_TAG_RE.sub(" ", text)
    return re.sub(r"\s{2,}", " ", cleaned).strip()


def _char_script_family(ch: str) -> str | None:
    cp = ord(ch)
    if (0x0041 <= cp <= 0x024F) or (0x1E00 <= cp <= 0x1EFF):
        return "latin"
    if 0x0400 <= cp <= 0x052F:
        return "cyrillic"
    if (0x0600 <= cp <= 0x06FF) or (0x0750 <= cp <= 0x077F) or (0x08A0 <= cp <= 0x08FF):
        return "arabic"
    if 0x0900 <= cp <= 0x097F:
        return "devanagari"
    if (0x3040 <= cp <= 0x30FF) or (0x31F0 <= cp <= 0x31FF):
        return "japanese"
    if (0xAC00 <= cp <= 0xD7AF) or (0x1100 <= cp <= 0x11FF) or (0x3130 <= cp <= 0x318F):
        return "hangul"
    if (0x4E00 <= cp <= 0x9FFF) or (0x3400 <= cp <= 0x4DBF):
        return "han"
    if 0x0E00 <= cp <= 0x0E7F:
        return "thai"
    if 0x0370 <= cp <= 0x03FF:
        return "greek"
    return None


def detect_script_families(text: str) -> set[str]:
    """Returns the set of alphabetic/ideographic script families present in text."""
    families: set[str] = set()
    for ch in unicodedata.normalize("NFC", text or ""):
        fam = _char_script_family(ch)
        if fam:
            families.add(fam)
    return families


def script_matches_expected(
    spoken: str,
    expected_langs: list[str | None],
) -> bool:
    """Returns True if spoken text contains at least one character compatible with any expected language script
    (or if digits are present, e.g. '10', '2026', or expected_langs has no mapped script)."""
    if any(ch.isdigit() for ch in spoken):
        return True

    allowed: set[str] = set()
    for code in expected_langs:
        if not code:
            continue
        base = code.lower().split("-")[0].strip()
        fam = LANG_SCRIPT_FAMILY.get(base)
        if fam:
            allowed.add(fam)
            # Japanese legitimately mixes Hiragana/Katakana + Kanji (Han) + occasional Latin loanwords
            if fam == "japanese":
                allowed.add("han")
                allowed.add("latin")
            elif fam in ("hangul", "han", "arabic", "devanagari", "cyrillic", "thai", "greek"):
                # Learners and bilingual transcripts may contain Latin brand names / numbers
                pass

    if not allowed:
        return True

    spoken_scripts = detect_script_families(spoken)
    if not spoken_scripts:
        return False
    return bool(spoken_scripts & allowed)


def has_alphanumeric_content(text: str) -> bool:
    return any(ch.isalnum() for ch in (text or ""))


def is_non_speech_noise(
    text: str,
    *,
    expected_lang: str | None = None,
    secondary_lang: str | None = None,
    confidence: float | None = None,
) -> bool:
    """Unified non-speech / noise transcript detector used across all voice modes.

    Returns True when a transcript should be treated as background noise / non-speech
    rather than a genuine learner turn.
    """
    cleaned = strip_audio_event_tags(text or "")
    if not cleaned or not has_alphanumeric_content(cleaned):
        return True

    # Strip punctuation for token check
    alnum_tokens = re.findall(r"[^\W_]+", cleaned.lower(), flags=re.UNICODE)
    if not alnum_tokens:
        return True

    # Low-confidence single-token filler or noise burst
    if confidence is not None and 0.0 < confidence < 0.35 and len(alnum_tokens) <= 1:
        return True

    # Pure single non-lexical filler sound (e.g. "hmm", "uh", "shh") with very low confidence
    if len(alnum_tokens) == 1 and alnum_tokens[0] in _LOW_CONF_FILLER_NOISE:
        if confidence is None or confidence < 0.55:
            return True

    # Wrong-script hallucination check (e.g. Hebrew/Armenian/garbage script when expecting EN/ES or JA/EN)
    expected_langs = [lang for lang in (expected_lang, secondary_lang) if lang]
    if expected_langs and not script_matches_expected(cleaned, expected_langs):
        return True

    return False
