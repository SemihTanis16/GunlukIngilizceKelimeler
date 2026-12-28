#!/usr/bin/env python3
"""Verify integrity of oxford3000.json across all 3,308 entries and 6,616 sentences."""
import json
import re
from pathlib import Path

DATA_PATH = Path("/home/antigravity/oxford3000-app/data/oxford3000.json")
WORD_RE = re.compile(r"[A-Za-z]+(?:'[A-Za-z]+)*")
LEVEL_ORDER = {"A1": 0, "A2": 1, "B1": 2, "B2": 3}


def main():
    data = json.loads(DATA_PATH.read_text(encoding="utf-8"))
    words = data["words"]
    word_dict = data["dict"]

    assert len(words) == 3308, f"Expected 3308 words, got {len(words)}"
    assert data["meta"]["total"] == 3308

    prev_rank = -1
    missing_dict_tokens = set()
    empty_tr = []
    empty_sents = []

    for i, w in enumerate(words):
        assert w["id"] == i + 1, f"Non-sequential id at index {i}: {w['id']}"
        rank = LEVEL_ORDER[w["l"]]
        assert rank >= prev_rank, f"CEFR order violated at id={w['id']} ({w['l']})"
        prev_rank = rank

        if not w["w"].strip() or not w["t"].strip() or not w["p"].strip():
            empty_tr.append(w["id"])

        sents = w["s"]
        if len(sents) != 2:
            empty_sents.append(w["id"])
        for en, tr in sents:
            if not en.strip() or not tr.strip():
                empty_sents.append(w["id"])
            for tok in WORD_RE.findall(en.replace("’", "'")):
                tl = tok.lower()
                if tl not in word_dict:
                    missing_dict_tokens.add(tl)

    assert not empty_tr, f"Words with empty translation/POS: {empty_tr[:10]}"
    assert not empty_sents, f"Words with missing/empty sentences: {empty_sents[:10]}"
    assert not missing_dict_tokens, f"Missing dict tokens ({len(missing_dict_tokens)}): {list(missing_dict_tokens)[:20]}"

    print(f"PASS: All {len(words)} words verified in strict A1->B2 order.")
    print(f"PASS: All {len(words) * 2} EN-TR sentences present and non-empty.")
    print(f"PASS: 100% of clickable sentence tokens covered ({len(word_dict)} dictionary entries).")


if __name__ == "__main__":
    main()
