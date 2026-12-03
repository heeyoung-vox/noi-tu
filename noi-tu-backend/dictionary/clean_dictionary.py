"""Build the game's word list from the original Viet74K.txt.

Usage (from the repo root):
    python -X utf8 noi-tu-backend/dictionary/clean_dictionary.py

Reads  noi-tu-backend/dictionary/Viet74K.txt              (original, never edited)
Writes noi-tu-backend/src/main/resources/dictionary/words.txt (two-syllable words, used by the game)
       noi-tu-backend/dictionary/words-all.txt                (two or more syllables, kept for later)

Rules, in order:
  1. Trim each line and collapse repeated spaces.
  2. Normalize to Unicode NFC.
  3. Keep only entries of two or more syllables, all lowercase, letters only.
  4. Each syllable must be a valid Vietnamese syllable: at most one tone mark,
     native letters only (no f, j, w, z), and initial + vowel group + final
     that exist in Vietnamese. This drops typos ("cướì") and loanwords ("cacbon").
  5. Put every tone mark in the traditional position ("hòa", "thủy", "quý"),
     so "hoà"/"hòa" and "thuỷ"/"thủy" become one word.
  6. Remove duplicates and sort.
  7. words-all.txt gets every word; words.txt only the two-syllable ones.
"""

import sys
import unicodedata
from pathlib import Path

HERE = Path(__file__).resolve().parent
SOURCE = HERE / "Viet74K.txt"
OUTPUT = HERE.parent / "src" / "main" / "resources" / "dictionary" / "words.txt"
OUTPUT_ALL = HERE / "words-all.txt"

TONE_MARKS = {"̀", "́", "̉", "̃", "̣"}
VOWELS = set("aăâeêioôơuưy")
MARKED_VOWELS = set("ăâêôơư")

INITIALS = sorted(
    ["", "b", "c", "ch", "d", "đ", "g", "gh", "gi", "h", "k", "kh", "l", "m", "n",
     "ng", "ngh", "nh", "p", "ph", "qu", "r", "s", "t", "th", "tr", "v", "x"],
    key=len, reverse=True)
FINALS = {"", "c", "ch", "m", "n", "ng", "nh", "p", "t"}
NUCLEI = {
    "a", "ă", "â", "e", "ê", "i", "o", "ô", "ơ", "u", "ư", "y",
    "ai", "ao", "au", "ay", "âu", "ây", "eo", "êu", "ia", "iê", "iu", "oa", "oă",
    "oe", "oi", "oo", "ôi", "ơi", "ua", "uâ", "uê", "ui", "uô", "uơ", "uy", "ưa",
    "ưi", "ưu", "ươ", "yê",
    "iêu", "yêu", "oai", "oao", "oay", "oây", "oeo", "uây", "uôi", "uya", "uyê", "uyu",
    "ươi", "ươu",
}


def split_tone(syllable):
    """Return (syllable without tone mark, tone mark or ""), or None if it has two tones."""
    decomposed = unicodedata.normalize("NFD", syllable)
    tones = [c for c in decomposed if c in TONE_MARKS]
    if len(tones) > 1:
        return None
    base = unicodedata.normalize("NFC", "".join(c for c in decomposed if c not in TONE_MARKS))
    return base, (tones[0] if tones else "")


def parse(base):
    """Split a toneless syllable into (initial, nucleus, final), or None if it isn't Vietnamese."""
    if base.startswith(("qu", "gi")) and len(base) > 2 and base[2] in VOWELS:
        initial = base[:2]  # "qu"/"gi" + vowel: the u/i belongs to the initial
    else:
        # otherwise "gi"/"qu" are not initials: in "gìn" the i is the vowel
        initial = next(i for i in INITIALS if i not in ("gi", "qu") and base.startswith(i))
    rest = base[len(initial):]
    end = 0
    while end < len(rest) and rest[end] in VOWELS:
        end += 1
    nucleus, final = rest[:end], rest[end:]
    if nucleus in NUCLEI and final in FINALS:
        return initial, nucleus, final
    return None


def tone_position(nucleus, final):
    """Index in the nucleus that carries the tone, traditional style (hòa, thủy)."""
    marked = [i for i, c in enumerate(nucleus) if c in MARKED_VOWELS]
    if marked:
        return marked[-1]          # ươ -> ơ, iê -> ê, uyê -> ê
    if len(nucleus) == 1:
        return 0
    if final:
        return len(nucleus) - 1    # hoàn, huýt, boóng
    if len(nucleus) == 3:
        return 1                   # ngoài, xoáy, khuỷu
    return 0                       # hòa, thủy, cái, mía, múa


def normalize_syllable(syllable):
    """Canonical spelling of one syllable, or None if it isn't a valid Vietnamese syllable."""
    split = split_tone(syllable)
    if split is None:
        return None
    base, tone = split
    parts = parse(base)
    if parts is None:
        return None
    initial, nucleus, final = parts
    if tone:
        i = tone_position(nucleus, final)
        nucleus = nucleus[:i] + unicodedata.normalize("NFC", nucleus[i] + tone) + nucleus[i + 1:]
    return initial + nucleus + final


def normalize_entry(line):
    """Canonical word of two or more syllables, or None if the entry should be dropped."""
    word = unicodedata.normalize("NFC", " ".join(line.split()))
    syllables = word.split(" ")
    if len(syllables) < 2 or word != word.lower():
        return None
    if not all(s.isalpha() for s in syllables):
        return None
    normalized = [normalize_syllable(s) for s in syllables]
    if None in normalized:
        return None
    return " ".join(normalized)


def self_test():
    cases = {
        "hoà": "hòa", "thuỷ": "thủy", "khoá": "khóa", "toạ": "tọa", "luỹ": "lũy",
        "oẹ": "ọe", "qúy": "quý", "quý": "quý", "rià": "rìa", "ngoài": "ngoài",
        "khuỷu": "khuỷu", "giữ": "giữ", "gìn": "gìn", "người": "người", "khuyến": "khuyến",
        "hoàn": "hoàn", "huýt": "huýt", "quả": "quả", "già": "già",
        "cướì": None, "lạị": None, "cacbon": None, "alpha": None, "jean": None,
    }
    for raw, expected in cases.items():
        got = normalize_syllable(raw)
        assert got == expected, f"{raw!r}: expected {expected!r}, got {got!r}"
    decomposed = unicodedata.normalize("NFD", "hòa bình")
    assert normalize_entry(decomposed) == "hòa bình"
    assert normalize_entry("  nhà  trai ") == "nhà trai"
    assert normalize_entry("An Toàn") is None
    assert normalize_entry("hoà") is None
    assert normalize_entry("hoà bình thế giới") == "hòa bình thế giới"
    for s in ["hòa", "thủy", "ngoài", "quý"]:
        assert normalize_syllable(normalize_syllable(s)) == normalize_syllable(s)


def main():
    self_test()
    lines = SOURCE.read_text(encoding="utf-8").splitlines()
    all_words = sorted({w for w in (normalize_entry(l) for l in lines) if w})
    words = [w for w in all_words if w.count(" ") == 1]
    OUTPUT_ALL.write_text("\n".join(all_words) + "\n", encoding="utf-8")
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text("\n".join(words) + "\n", encoding="utf-8")

    firsts = {w.split(" ")[0] for w in words}
    lasts = {w.split(" ")[-1] for w in words}
    dead_ends = lasts - firsts
    print(f"source lines:          {len(lines)}")
    print(f"words, 2+ syllables:   {len(all_words)} (written to {OUTPUT_ALL.relative_to(HERE.parent.parent)})")
    print(f"words, 2 syllables:    {len(words)}")
    print(f"first syllables:       {len(firsts)}")
    print(f"dead-end syllables:    {len(dead_ends)}")
    print(f"words ending in one:   {sum(1 for w in words if w.split(' ')[-1] in dead_ends)}")
    print(f"written to:            {OUTPUT.relative_to(HERE.parent.parent)}")


if __name__ == "__main__":
    sys.exit(main())
