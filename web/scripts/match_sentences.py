#!/usr/bin/env python3
"""Match all 3,308 Oxford 3000 entries to natural EN-TR Tatoeba sentences."""
import json
import re
import zipfile
from collections import defaultdict
from pathlib import Path

RAW_WORDS_PATH = Path("/home/antigravity/oxford3000-app/data/raw_words.json")
TATOEBA_ZIP = Path(
    "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/"
    "2b5bff49-5f8c-44cf-9b4e-cfddda5b1271/scratch/tur-eng.zip"
)
OUT_MATCHED = Path("/home/antigravity/oxford3000-app/data/matched_sentences.json")

WORD_RE = re.compile(r"[A-Za-z]+(?:['-][A-Za-z]+)*")

# Common UK -> US spelling fallbacks for matching Tatoeba sentences
UK_TO_US = {
    "analyse": "analyze",
    "apologise": "apologize",
    "behaviour": "behavior",
    "catalogue": "catalog",
    "centre": "center",
    "cheque": "check",
    "cinema": "movie theater",
    "colour": "color",
    "coloured": "colored",
    "criticise": "criticize",
    "defence": "defense",
    "dialogue": "dialog",
    "emphasise": "emphasize",
    "favour": "favor",
    "favourite": "favorite",
    "flavour": "flavor",
    "grey": "gray",
    "honour": "honor",
    "humour": "humor",
    "jewellery": "jewelry",
    "kilometre": "kilometer",
    "labour": "labor",
    "licence": "license",
    "litre": "liter",
    "lorry": "truck",
    "maths": "math",
    "metre": "meter",
    "mum": "mom",
    "neighbour": "neighbor",
    "neighbourhood": "neighborhood",
    "offence": "offense",
    "organise": "organize",
    "organised": "organized",
    "organiser": "organizer",
    "per cent": "percent",
    "petrol": "gasoline",
    "practise": "practice",
    "programme": "program",
    "realise": "realize",
    "recognise": "recognize",
    "rumour": "rumor",
    "skilful": "skillful",
    "specialise": "specialize",
    "theatre": "theater",
    "traveller": "traveler",
    "tyre": "tire",
    "yoghurt": "yogurt",
}

BAD_WORDS = {
    "suicide", "damn", "bastard", "bitch", "asshole", "shit", "fuck", "crap",
    "porn", "nazi", "rape", "terrorist", "cocaine", "heroin", "marijuana",
    "prostitute", "slut", "whore", "dick", "cock", "pussy",
}

LEVEL_IDEAL_LEN = {
    "A1": (4, 8),
    "A2": (5, 10),
    "B1": (6, 12),
    "B2": (7, 14),
}


def load_tatoeba():
    pairs = []
    seen_en = set()
    with zipfile.ZipFile(TATOEBA_ZIP) as z:
        with z.open("tur.txt") as f:
            for raw in f:
                parts = raw.decode("utf-8").strip().split("\t")
                if len(parts) < 2:
                    continue
                en, tr = parts[0].strip(), parts[1].strip()
                if not en or not tr:
                    continue
                if len(en) < 10 or len(en) > 105:
                    continue
                if any(c in en for c in ['"', "“", "”", "(", ")", "[", "]", "/", "\\", ";", ":", "—", "--"]):
                    continue
                if en.lower() in seen_en:
                    continue
                tokens = WORD_RE.findall(en.replace("’", "'"))
                if len(tokens) < 3 or len(tokens) > 16:
                    continue
                low_tokens = [t.lower() for t in tokens]
                if any(t in BAD_WORDS for t in low_tokens):
                    continue
                seen_en.add(en.lower())
                pairs.append((en, tr, low_tokens))
    return pairs


def score_sentence(en: str, tr: str, tokens: list, level: str, hint: str) -> float:
    lo, hi = LEVEL_IDEAL_LEN[level]
    n = len(tokens)
    score = 100.0
    # Prefer ideal length for CEFR level
    if lo <= n <= hi:
        score += 25.0
    else:
        score -= abs(n - (lo + hi) / 2) * 5.0
    # Heavily penalize Tatoeba's repetitive "Tom" / "Mary" / "Sami" / "Layla" sentences
    low_tokens = set(tokens)
    for name in ("tom", "tom's", "mary", "mary's", "sami", "layla", "john", "boston", "australia"):
        if name in low_tokens:
            score -= 45.0
    # Prefer natural everyday subjects
    if tokens[0] in ("i", "we", "you", "she", "he", "they", "the", "this", "my", "our", "please", "can", "do", "what", "where", "how"):
        score += 10.0
    # Prefer ending with period or question mark
    if en.endswith("."):
        score += 5.0
    elif en.endswith("?"):
        score += 3.0
    elif en.endswith("!"):
        score -= 4.0
    # Penalize digits
    if any(ch.isdigit() for ch in en):
        score -= 15.0
    # Boost hint relevance for disambiguated entries
    if hint:
        hint_words = [w.lower() for w in WORD_RE.findall(hint) if len(w) > 2]
        for hw in hint_words:
            if hw in low_tokens:
                score += 40.0
    return score


def search_forms(entry: dict) -> list[str]:
    w = entry["word"].replace("’", "'").lower().strip()
    if "," in w:
        return [p.strip() for p in w.split(",") if p.strip()]
    forms = [w]
    if w in UK_TO_US:
        forms.append(UK_TO_US[w])
    return forms


def main():
    entries = json.loads(RAW_WORDS_PATH.read_text(encoding="utf-8"))
    print("Loading Tatoeba pairs...")
    pairs = load_tatoeba()
    print(f"Filtered clean Tatoeba pairs: {len(pairs)}")

    # Build inverted index: token -> list of pair indices
    inv = defaultdict(list)
    for idx, (en, tr, tokens) in enumerate(pairs):
        for t in set(tokens):
            inv[t].append(idx)

    # Also keep lowercase text for phrase search
    lower_texts = [p[0].lower() for p in pairs]

    matched = {}
    missing = []
    partial = []

    for e in entries:
        forms = search_forms(e)
        cand_indices = set()
        for form in forms:
            if " " in form:
                # Phrase match
                first_tok = WORD_RE.findall(form)[0]
                pat = re.compile(r"\b" + re.escape(form) + r"\b")
                for idx in inv.get(first_tok, []):
                    if pat.search(lower_texts[idx]):
                        cand_indices.add(idx)
            else:
                cand_indices.update(inv.get(form, []))
                # If few exact matches, also allow regular inflections (plural/past/ing)
                if len(cand_indices) < 5:
                    for suffix in ("s", "es", "ed", "d", "ing"):
                        cand_indices.update(inv.get(form + suffix, []))

        scored = []
        for idx in cand_indices:
            en, tr, tokens = pairs[idx]
            sc = score_sentence(en, tr, tokens, e["level"], e["hint"])
            scored.append((sc, idx))
        scored.sort(key=lambda x: -x[0])

        chosen = []
        used_starts = set()
        for sc, idx in scored:
            en, tr, tokens = pairs[idx]
            start_key = " ".join(tokens[:2])
            if start_key in used_starts and len(scored) > 5:
                continue
            used_starts.add(start_key)
            chosen.append({"en": en, "tr": tr})
            if len(chosen) >= 2:
                break

        matched[str(e["id"])] = chosen
        if len(chosen) == 0:
            missing.append(e)
        elif len(chosen) == 1:
            partial.append(e)

    OUT_MATCHED.write_text(json.dumps(matched, ensure_ascii=False), encoding="utf-8")
    print(f"Matched 2 sentences: {len(entries) - len(missing) - len(partial)} / {len(entries)}")
    print(f"Matched 1 sentence: {len(partial)}")
    print(f"Matched 0 sentences: {len(missing)}")
    if missing:
        print("Sample missing:", [(m["level"], m["word"], m["pos"]) for m in missing[:30]])


if __name__ == "__main__":
    main()
