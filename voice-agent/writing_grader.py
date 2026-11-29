"""Language-agnostic diacritic-tolerant writing, dictation, cloze, and syntax grading."""

from __future__ import annotations

import re
import unicodedata
from dataclasses import dataclass, field
from typing import Any

# Scripts that do not use spaces between words (tokenization falls back to characters).
_NON_SPACE_SCRIPT_LANGS = {"zh", "ja", "th", "lo", "km", "my"}


def _base_lang(lang: str) -> str:
    return (lang or "es").strip().lower().split("-")[0].split("_")[0]


def strip_diacritics(text: str) -> str:
    folded = unicodedata.normalize("NFD", text or "")
    return "".join(ch for ch in folded if unicodedata.category(ch) != "Mn")


def normalize_exact(text: str) -> str:
    """Preserves diacritics & case-folds, normalizes quotes and whitespace, strips outer quotes."""
    t = unicodedata.normalize("NFC", text or "").strip()
    t = t.replace("“", '"').replace("”", '"').replace("‘", "'").replace("’", "'")
    t = t.strip('"').strip("'").strip()
    t = re.sub(r"\s+", " ", t)
    return t.lower()


def normalize_tolerant(text: str) -> str:
    """Strips diacritics and punctuation for diacritic/punctuation-tolerant comparison."""
    t = strip_diacritics(normalize_exact(text))
    t = re.sub(r"[^\w\s]", " ", t, flags=re.UNICODE)
    t = re.sub(r"\s+", " ", t).strip()
    return t


def tokenize_language_aware(text: str, lang: str = "es", *, strip_marks: bool = True) -> list[str]:
    base = normalize_tolerant(text) if strip_marks else re.sub(r"[^\w\s]", " ", normalize_exact(text), flags=re.UNICODE)
    base = re.sub(r"\s+", " ", base).strip()
    if not base:
        return []
    if _base_lang(lang) in _NON_SPACE_SCRIPT_LANGS and " " not in base:
        return [ch for ch in base if not ch.isspace()]
    return [tok for tok in base.split() if tok]


def levenshtein(seq_a: list[str] | str, seq_b: list[str] | str) -> int:
    m, n = len(seq_a), len(seq_b)
    if m == 0:
        return n
    if n == 0:
        return m
    prev = list(range(n + 1))
    for i in range(1, m + 1):
        curr = [i] + [0] * n
        for j in range(1, n + 1):
            cost = 0 if seq_a[i - 1] == seq_b[j - 1] else 1
            curr[j] = min(curr[j - 1] + 1, prev[j] + 1, prev[j - 1] + cost)
        prev = curr
    return prev[n]


def similarity(seq_a: list[str] | str, seq_b: list[str] | str) -> float:
    if not seq_a and not seq_b:
        return 1.0
    if not seq_a or not seq_b:
        return 0.0
    dist = levenshtein(seq_a, seq_b)
    return max(0.0, 1.0 - dist / max(len(seq_a), len(seq_b)))


def _has_diacritics(text: str) -> bool:
    return strip_diacritics(text) != unicodedata.normalize("NFC", text or "")


@dataclass
class WritingGrade:
    score: int
    passed: bool
    diacritic_only: bool
    polished_text: str
    feedback_text: str
    diffs: list[dict[str, str]] = field(default_factory=list)
    show_keyboard_tip: bool = False

    def to_event_payload(self) -> dict[str, Any]:
        return {
            "type": "writing_eval",
            "score": self.score,
            "passed": self.passed,
            "diacriticOnly": self.diacritic_only,
            "polishedText": self.polished_text,
            "feedbackText": self.feedback_text,
            "diffs": self.diffs,
            "showKeyboardTip": self.show_keyboard_tip,
        }


def compute_token_diffs(typed: str, expected: str, lang: str = "es") -> list[dict[str, str]]:
    """Produces compact word/token diff spans for inline UI highlighting."""
    exp_raw = [w for w in re.split(r"\s+", (expected or "").strip()) if w]
    typed_raw = [w for w in re.split(r"\s+", (typed or "").strip()) if w]
    if _base_lang(lang) in _NON_SPACE_SCRIPT_LANGS and len(exp_raw) == 1:
        exp_raw = list(exp_raw[0])
        typed_raw = list(typed_raw[0]) if typed_raw else []

    typed_norm = [normalize_tolerant(w) for w in typed_raw]
    typed_exact = [normalize_exact(w) for w in typed_raw]
    diffs: list[dict[str, str]] = []
    for idx, exp_w in enumerate(exp_raw):
        en = normalize_tolerant(exp_w)
        ee = normalize_exact(exp_w)
        if idx < len(typed_exact) and typed_exact[idx] == ee:
            diffs.append({"text": exp_w, "status": "ok"})
        elif en in typed_norm:
            # Word present with missing accent or punctuation difference
            t_idx = typed_norm.index(en)
            if typed_exact[t_idx] == ee:
                diffs.append({"text": exp_w, "status": "ok"})
            else:
                diffs.append({"text": exp_w, "status": "diacritic"})
        else:
            diffs.append({"text": exp_w, "status": "missing"})
    return diffs


def grade_written_target(
    typed: str,
    expected_targets: list[str],
    lang: str = "es",
    *,
    pass_threshold: int = 84,
    keyboard_tip_eligible: bool = False,
) -> WritingGrade:
    """
    Language-agnostic, diacritic-tolerant grading against one or more expected target strings.
    - Exact match -> 100%, passed=True
    - Diacritic/punctuation-only difference -> 90–95%, passed=True, diacritic_only=True, polished_text shown
    - Fuzzy grapheme/token similarity >= pass_threshold -> passed=True
    """
    candidates = [t.strip() for t in expected_targets if t and t.strip()]
    primary = candidates[0] if candidates else ""
    typed_clean = (typed or "").strip()
    if not typed_clean or not primary:
        return WritingGrade(
            score=0,
            passed=False,
            diacritic_only=False,
            polished_text=primary,
            feedback_text="Try typing your answer above.",
            diffs=compute_token_diffs(typed_clean, primary, lang),
            show_keyboard_tip=False,
        )

    typed_ex = normalize_exact(typed_clean)
    typed_tol = normalize_tolerant(typed_clean)

    # 1. Exact match (with diacritics & punctuation)
    for cand in candidates:
        if typed_ex == normalize_exact(cand):
            return WritingGrade(
                score=100,
                passed=True,
                diacritic_only=False,
                polished_text=cand,
                feedback_text="Spot-on spelling and punctuation!",
                diffs=compute_token_diffs(typed_clean, cand, lang),
                show_keyboard_tip=False,
            )

    # 2. Diacritic / punctuation-only match (UC-01 & UC-05)
    for cand in candidates:
        if typed_tol == normalize_tolerant(cand):
            missed_accents = _has_diacritics(cand) and not _has_diacritics(typed_clean)
            score = 92 if missed_accents else 95
            if len(tokenize_language_aware(cand, lang)) <= 2 and missed_accents:
                fb = f'Correct! Written with accent: “{cand}”'
            else:
                fb = f'Great ear! Polished: “{cand}”'
            return WritingGrade(
                score=score,
                passed=True,
                diacritic_only=True,
                polished_text=cand,
                feedback_text=fb,
                diffs=compute_token_diffs(typed_clean, cand, lang),
                show_keyboard_tip=bool(keyboard_tip_eligible and missed_accents),
            )

    # 3. Best language-aware token + character similarity across candidates
    best_cand = primary
    best_score = 0
    for cand in candidates:
        t_toks = tokenize_language_aware(typed_clean, lang, strip_marks=True)
        e_toks = tokenize_language_aware(cand, lang, strip_marks=True)
        tok_sim = similarity(t_toks, e_toks)
        char_sim = similarity(typed_tol, normalize_tolerant(cand))
        combined = int(round((0.55 * char_sim + 0.45 * tok_sim) * 100))
        if combined > best_score:
            best_score = combined
            best_cand = cand

    passed = best_score >= pass_threshold
    diffs = compute_token_diffs(typed_clean, best_cand, lang)
    if passed:
        fb = f'Almost exact! Polished: “{best_cand}”'
    elif best_score >= 60:
        fb = f'Close — check the spelling and try once more.'
    else:
        fb = "Not quite — replay the prompt or tap Hint to try again."

    return WritingGrade(
        score=max(10, min(99, best_score)),
        passed=passed,
        diacritic_only=False,
        polished_text=best_cand,
        feedback_text=fb,
        diffs=diffs,
        show_keyboard_tip=False,
    )


def grade_cloze_response(
    typed: str,
    *,
    expected_gap: str,
    expected_full: str,
    lang: str = "es",
    keyboard_tip_eligible: bool = False,
) -> WritingGrade:
    """Accepts either the missing gap phrase OR the complete filled sentence (UC-03)."""
    targets = [t for t in (expected_gap, expected_full) if t and t.strip()]
    grade = grade_written_target(
        typed,
        targets,
        lang,
        pass_threshold=82,
        keyboard_tip_eligible=keyboard_tip_eligible,
    )
    if grade.passed and expected_gap:
        grade.feedback_text = f'Correct! “{expected_gap}” fits naturally here.'
    return grade


def mask_word_in_text(text: str, target_word: str) -> tuple[str, list[dict[str, int]]]:
    """
    Replaces occurrences of target_word (case & diacritic-insensitive) with [••••••] for UC-05 spoiler masking.
    Returns (masked_text, masked_ranges).
    """
    if not text or not target_word:
        return text, []
    needle = normalize_tolerant(target_word)
    if not needle:
        return text, []

    tokens = list(re.finditer(r"[^\s¿¡.,!?;:\"“”'()]+", text))
    ranges: list[dict[str, int]] = []
    out_parts: list[str] = []
    cursor = 0
    for m in tokens:
        if normalize_tolerant(m.group(0)) == needle:
            out_parts.append(text[cursor : m.start()])
            placeholder = "[••••••]"
            start_idx = sum(len(p) for p in out_parts)
            out_parts.append(placeholder)
            ranges.append({"start": start_idx, "end": start_idx + len(placeholder)})
            cursor = m.end()
    out_parts.append(text[cursor:])
    return "".join(out_parts), ranges
