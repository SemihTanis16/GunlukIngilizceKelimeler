#!/usr/bin/env python3
"""Parse The Oxford 3000 by CEFR level PDF into structured JSON."""
import json
import re
from pathlib import Path
from pypdf import PdfReader

PDF_PATH = Path(
    "/home/antigravity/upload/3e33e850-158e-4856-9637-9c242665c2a6/"
    "The_Oxford_3000_by_CEFR_level_240229_095617-nqtoel.pdf"
)
OUT_PATH = Path("/home/antigravity/oxford3000-app/data/raw_words.json")

POS_TOKENS = [
    "indefinite article",
    "definite article",
    "infinitive marker",
    "auxiliary v.",
    "modal v.",
    "exclam.",
    "number",
    "prep.",
    "pron.",
    "conj.",
    "adj.",
    "adv.",
    "det.",
    "n.",
    "v.",
]
POS_RE = re.compile(
    r"\s+(?=(?:"
    + "|".join(re.escape(p) for p in POS_TOKENS)
    + r")(?:\s|/|,|$))"
)

POS_TR_MAP = {
    "n.": "İsim",
    "v.": "Fiil",
    "adj.": "Sıfat",
    "adv.": "Zarf",
    "prep.": "Edat",
    "pron.": "Zamir",
    "conj.": "Bağlaç",
    "det.": "Belirteç",
    "exclam.": "Ünlem",
    "number": "Sayı",
    "modal v.": "Kip Fiili",
    "auxiliary v.": "Yardımcı Fiil",
    "indefinite article": "Belirsiz Tanımlık",
    "definite article": "Belirli Tanımlık",
    "infinitive marker": "Mastar Eki",
}


def pos_to_tr(pos_str: str) -> str:
    found = []
    # Match longest tokens first
    s = pos_str
    for tok in POS_TOKENS:
        if tok in s:
            label = POS_TR_MAP[tok]
            if label not in found:
                found.append(label)
            s = s.replace(tok, " ")
    return " / ".join(found) if found else pos_str


def parse_line(line: str, level: str, idx: int) -> dict:
    m = POS_RE.search(line)
    if not m:
        raise ValueError(f"Could not split POS in line: {line!r}")
    head_raw = line[: m.start()].strip()
    pos_raw = line[m.start() :].strip()

    # Extract optional parenthetical hint like "bank (money)"
    hint = ""
    hint_m = re.search(r"\(([^)]+)\)", head_raw)
    if hint_m:
        hint = hint_m.group(1).strip()
        head_clean = re.sub(r"\s*\([^)]+\)", "", head_raw).strip()
    else:
        head_clean = head_raw

    # Extract optional Oxford homograph superscript digit like "live1", "close2", "wind2"
    homograph = None
    hom_m = re.search(r"([A-Za-z\-]+)(\d)$", head_clean)
    if hom_m:
        homograph = int(hom_m.group(2))
        head_clean = head_clean[:-1]

    # Display word keeps clean form, e.g., "a, an" or "bank"
    return {
        "id": idx,
        "level": level,
        "word": head_clean,
        "raw": head_raw,
        "hint": hint,
        "homograph": homograph,
        "pos": pos_raw,
        "posTr": pos_to_tr(pos_raw),
    }


def main():
    reader = PdfReader(str(PDF_PATH))
    entries = []
    current_level = None
    idx = 1

    raw_lines = []
    for page in reader.pages:
        for raw_line in page.extract_text().splitlines():
            line = raw_line.replace("\xa0", " ").strip()
            if not line:
                continue
            if (
                "© Oxford University Press" in line
                or "The Oxford 3000™" in line
                or "The Oxford 3000 is the list" in line
            ):
                continue
            if raw_lines and (raw_lines[-1].endswith(",") or raw_lines[-1].endswith("/")):
                sep = " " if raw_lines[-1].endswith(",") else ""
                raw_lines[-1] = raw_lines[-1] + sep + line
            else:
                raw_lines.append(line)

    for line in raw_lines:
        if line in ("A1", "A2", "B1", "B2"):
            current_level = line
            continue
        entries.append(parse_line(line, current_level, idx))
        idx += 1

    OUT_PATH.parent.mkdir(parents=True, exist_ok=True)
    OUT_PATH.write_text(json.dumps(entries, ensure_ascii=False, indent=2), encoding="utf-8")

    # Report summary & special cases
    by_level = {}
    specials = []
    for e in entries:
        by_level[e["level"]] = by_level.get(e["level"], 0) + 1
        if e["hint"] or e["homograph"] or "," in e["word"] or " " in e["word"]:
            specials.append(e)

    print("Parsed entries:", len(entries))
    print("By level:", by_level)
    print("Special entries count:", len(specials))
    for s in specials[:40]:
        print(" ", s["level"], s["raw"], "->", s["word"], "| hint:", s["hint"], "| hom:", s["homograph"], "| pos:", s["pos"])


if __name__ == "__main__":
    main()
