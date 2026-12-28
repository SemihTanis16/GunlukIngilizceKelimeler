#!/usr/bin/env python3
"""Build both the Antigravity interactive HTML artifact and the portable offline HTML bundle."""
from pathlib import Path

APP_DIR = Path("/home/antigravity/oxford3000-app")
ARTIFACT_HTML = Path(
    "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/"
    "2b5bff49-5f8c-44cf-9b4e-cfddda5b1271/oxford_3000_kelime_uygulamasi.html"
)
DIST_HTML = APP_DIR / "dist" / "oxford_3000_standalone.html"

DATA_JSON = (APP_DIR / "data" / "oxford3000.json").read_text(encoding="utf-8")
APP_JS = (APP_DIR / "app.js").read_text(encoding="utf-8")
STYLES_CSS = (APP_DIR / "styles.css").read_text(encoding="utf-8")

FAVICON_TAG = (
    "<link rel=\"icon\" href=\"data:image/svg+xml,"
    "<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 32 32'>"
    "<rect width='32' height='32' rx='8' fill='%230f766e'/>"
    "<text x='16' y='22' text-anchor='middle' font-size='18' font-family='sans-serif' font-weight='700' fill='white'>O</text>"
    "</svg>\" />"
)


def safe_script(text: str) -> str:
    return text.replace("</script>", "<\\/script>")


ARTIFACT_STYLE = """
    *, *::before, *::after { box-sizing: border-box; }
    body {
      margin: 0; padding: 0;
      background: var(--background); color: var(--foreground);
      line-height: 1.55; -webkit-font-smoothing: antialiased;
    }
    #app-root { max-width: 860px; margin: 0 auto; padding: 18px 14px 48px; }
    .app-header {
      display: flex; flex-wrap: wrap; align-items: flex-end;
      justify-content: space-between; gap: 12px;
      padding-bottom: 14px; border-bottom: 1px solid var(--border);
    }
    .brand-block h1 { margin: 0; font-size: 1.45rem; font-weight: 700; letter-spacing: -0.02em; line-height: 1.2; color: var(--foreground); }
    .brand-sub { margin: 4px 0 0; font-size: 0.85rem; color: var(--muted-foreground); }
    .header-stats { display: flex; gap: 8px; }
    .stat-pill { background: var(--card); border: 1px solid var(--border); border-radius: 10px; padding: 6px 12px; display: flex; flex-direction: column; align-items: flex-end; }
    .stat-val { font-size: 0.92rem; font-weight: 700; font-variant-numeric: tabular-nums; color: var(--foreground); }
    .stat-lbl { font-size: 0.75rem; color: var(--muted-foreground); }

    .tab-bar { display: flex; gap: 6px; margin: 14px 0 16px; overflow-x: auto; padding-bottom: 4px; scrollbar-width: thin; }
    .tab-btn {
      appearance: none; border: 1px solid transparent; background: transparent; color: var(--muted-foreground);
      font: inherit; font-size: 0.88rem; font-weight: 600; padding: 7px 13px; border-radius: 8px; cursor: pointer; white-space: nowrap;
      transition: background 0.15s ease, color 0.15s ease;
    }
    .tab-btn:hover { background: var(--secondary); color: var(--foreground); }
    .tab-btn.is-active { background: var(--primary); color: var(--primary-foreground); }

    .today-controls, .word-card, .quiz-launcher, .quiz-card, .quiz-result, .empty-state, .cefr-stat-card, .library-list {
      background: var(--card); border: 1px solid var(--border); border-radius: 14px;
    }
    .today-controls { padding: 15px 16px; margin-bottom: 16px; }
    .day-nav-row { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px; }
    .day-kicker { display: flex; align-items: center; gap: 8px; font-weight: 700; font-size: 1rem; }
    .day-progress-meta { font-size: 0.84rem; color: var(--muted-foreground); margin-top: 2px; }
    .day-nav-buttons { display: flex; gap: 8px; flex-wrap: wrap; }

    .progress-track { height: 7px; background: var(--secondary); border-radius: 999px; overflow: hidden; margin-bottom: 11px; }
    .progress-fill { height: 100%; background: var(--primary); border-radius: 999px; transition: width 0.25s ease; }
    .study-toolbar { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
    .toggle-chip {
      display: inline-flex; align-items: center; gap: 6px; font-size: 0.82rem; color: var(--muted-foreground);
      background: var(--secondary); padding: 5px 10px; border-radius: 8px; cursor: pointer; user-select: none;
    }
    .toggle-chip input { accent-color: var(--primary); cursor: pointer; }

    .btn-primary, .btn-secondary, .btn-ghost, .btn-subtle, .btn-jump {
      appearance: none; font: inherit; font-size: 0.84rem; font-weight: 600; border-radius: 8px;
      padding: 7px 13px; cursor: pointer; display: inline-flex; align-items: center; justify-content: center; gap: 6px;
      transition: opacity 0.15s ease, border-color 0.15s ease, background 0.15s ease;
    }
    .btn-primary { background: var(--primary); color: var(--primary-foreground); border: 1px solid var(--primary); }
    .btn-primary:hover:not(:disabled) { opacity: 0.9; }
    .btn-secondary { background: var(--secondary); color: var(--foreground); border: 1px solid var(--border); }
    .btn-secondary:hover:not(:disabled) { border-color: var(--primary); }
    .btn-ghost { background: transparent; color: var(--foreground); border: 1px solid var(--border); }
    .btn-ghost:hover:not(:disabled) { background: var(--secondary); }
    .btn-subtle { background: transparent; color: var(--primary); border: 1px solid var(--border); margin-left: auto; }
    .btn-subtle:hover { background: var(--secondary); }
    button:disabled { opacity: 0.45; cursor: not-allowed; }

    .completion-banner {
      background: var(--card); border: 1px solid var(--success); border-radius: 12px;
      padding: 13px 15px; margin-bottom: 16px; display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px;
    }
    .completion-text { display: flex; flex-direction: column; gap: 2px; }
    .completion-text strong { color: var(--success); font-size: 0.95rem; }
    .completion-text span { font-size: 0.84rem; color: var(--muted-foreground); }
    .completion-actions { display: flex; gap: 8px; flex-wrap: wrap; }

    .words-list { display: flex; flex-direction: column; gap: 14px; }
    .word-card { padding: 16px 18px; }
    .word-card.is-learned { border-color: var(--success); }
    .word-card-header { display: flex; flex-wrap: wrap; align-items: flex-start; justify-content: space-between; gap: 10px; }
    .word-meta-row { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; margin-bottom: 5px; }
    .word-index { font-size: 0.78rem; font-weight: 700; color: var(--muted-foreground); font-variant-numeric: tabular-nums; }
    .badge-level { font-size: 0.75rem; font-weight: 700; padding: 2px 7px; border-radius: 6px; background: var(--secondary); color: var(--foreground); border: 1px solid var(--border); }
    .badge-a1 { border-color: var(--success); color: var(--success); }
    .badge-a2 { border-color: var(--primary); color: var(--primary); }
    .badge-b1 { border-color: var(--warning); color: var(--warning); }
    .badge-b2 { border-color: var(--error); color: var(--error); }

    .pos-pill, .hint-pill { font-size: 0.75rem; color: var(--muted-foreground); background: var(--secondary); padding: 2px 8px; border-radius: 6px; }
    .hint-pill { font-style: italic; }
    .word-heading-row { display: flex; align-items: center; gap: 10px; }
    .word-head { margin: 0; font-size: 1.48rem; font-weight: 750; letter-spacing: -0.02em; line-height: 1.15; }

    .btn-audio-word {
      appearance: none; border: 1px solid var(--border); background: var(--secondary); color: var(--primary);
      width: 32px; height: 32px; border-radius: 999px; display: inline-flex; align-items: center; justify-content: center; cursor: pointer;
    }
    .btn-audio-word:hover, .btn-audio-word.is-speaking { background: var(--primary); color: var(--primary-foreground); border-color: var(--primary); }

    .word-card-actions { display: flex; align-items: center; gap: 7px; }
    .btn-fav {
      appearance: none; border: 1px solid var(--border); background: transparent; color: var(--muted-foreground);
      width: 34px; height: 34px; border-radius: 8px; display: inline-flex; align-items: center; justify-content: center; cursor: pointer;
    }
    .btn-fav:hover, .btn-fav.is-active { border-color: var(--warning); color: var(--warning); background: var(--secondary); }
    .btn-learned {
      appearance: none; border: 1px solid var(--border); background: transparent; color: var(--foreground);
      font: inherit; font-size: 0.8rem; font-weight: 600; padding: 6px 10px; border-radius: 8px; display: inline-flex; align-items: center; gap: 5px; cursor: pointer;
    }
    .btn-learned:hover { border-color: var(--success); color: var(--success); }
    .btn-learned.is-active { background: var(--success); border-color: var(--success); color: var(--primary-foreground); }

    .meaning-row { margin: 11px 0 13px; padding: 9px 12px; background: var(--secondary); border-radius: 8px; }
    .meaning-label { color: var(--muted-foreground); font-size: 0.85rem; margin-right: 4px; }
    .meaning-value { font-size: 1rem; }
    .meaning-masked { appearance: none; border: 1px dashed var(--border); background: transparent; color: var(--muted-foreground); font: inherit; font-size: 0.86rem; padding: 4px 10px; border-radius: 6px; cursor: pointer; }
    .meaning-masked:hover { color: var(--primary); border-color: var(--primary); }

    .sentences-section { display: flex; flex-direction: column; gap: 10px; }
    .sentences-hint { display: flex; flex-wrap: wrap; align-items: baseline; justify-content: space-between; gap: 6px; font-size: 0.78rem; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--muted-foreground); }
    .tap-tip { text-transform: none; letter-spacing: 0; font-weight: 500; font-size: 0.78rem; }
    .sentence-box { border: 1px solid var(--border); border-radius: 10px; padding: 12px 13px; background: var(--background); }
    .sentence-en { margin: 0 0 9px; font-size: 1.02rem; line-height: 1.85; color: var(--foreground); }
    .sent-word {
      appearance: none; background: transparent; border: none; border-bottom: 1.5px dotted var(--muted-foreground);
      padding: 1px 2px; margin: 0; font: inherit; color: inherit; border-radius: 4px; cursor: pointer;
      transition: background 0.12s ease, color 0.12s ease;
    }
    .sent-word:hover { background: var(--secondary); border-bottom-color: var(--primary); color: var(--primary); }
    .sent-word.is-target { background: var(--secondary); border-bottom: 2px solid var(--primary); font-weight: 650; padding: 1px 4px; }
    .sent-word.is-active { background: var(--primary); color: var(--primary-foreground); border-bottom-color: var(--primary); padding: 1px 5px; }

    .word-gloss-bar { display: flex; align-items: center; justify-content: space-between; gap: 10px; background: var(--card); border: 1px solid var(--primary); border-radius: 8px; padding: 7px 10px; margin-bottom: 9px; }
    .word-gloss-main { display: flex; flex-wrap: wrap; align-items: baseline; gap: 6px; font-size: 0.88rem; }
    .word-gloss-en { font-weight: 700; color: var(--primary); }
    .word-gloss-arrow { color: var(--muted-foreground); }
    .word-gloss-tr { font-weight: 600; color: var(--foreground); }
    .word-gloss-pos { font-size: 0.75rem; color: var(--muted-foreground); background: var(--secondary); padding: 1px 6px; border-radius: 4px; }
    .word-gloss-actions { display: flex; align-items: center; gap: 4px; flex-shrink: 0; }
    .icon-mini-btn {
      appearance: none; border: 1px solid var(--border); background: var(--secondary); color: var(--muted-foreground);
      width: 28px; height: 28px; border-radius: 6px; display: inline-flex; align-items: center; justify-content: center; cursor: pointer; font-size: 0.76rem;
    }
    .icon-mini-btn:hover { color: var(--primary); border-color: var(--primary); }

    .sentence-controls { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
    .btn-translate {
      appearance: none; border: 1px solid var(--border); background: var(--card); color: var(--foreground);
      font: inherit; font-size: 0.8rem; font-weight: 600; padding: 6px 10px; border-radius: 8px; display: inline-flex; align-items: center; gap: 6px; cursor: pointer;
    }
    .btn-translate:hover, .btn-translate.is-open { border-color: var(--primary); color: var(--primary); background: var(--secondary); }
    .btn-listen-sm {
      appearance: none; border: 1px solid var(--border); background: transparent; color: var(--muted-foreground);
      font: inherit; font-size: 0.8rem; font-weight: 500; padding: 6px 10px; border-radius: 8px; display: inline-flex; align-items: center; gap: 5px; cursor: pointer;
    }
    .btn-listen-sm:hover, .btn-listen-sm.is-speaking { color: var(--primary); border-color: var(--primary); }

    .sentence-tr-box { margin-top: 9px; padding: 8px 11px; background: var(--secondary); border-left: 3px solid var(--primary); border-radius: 6px; display: flex; align-items: baseline; gap: 8px; }
    .tr-tag { font-size: 0.75rem; font-weight: 800; color: var(--primary); flex-shrink: 0; }
    .sentence-tr-text { margin: 0; font-size: 0.92rem; color: var(--foreground); font-weight: 500; }

    .bottom-day-footer { display: flex; justify-content: space-between; gap: 10px; margin-top: 20px; padding-top: 14px; border-top: 1px solid var(--border); }

    .quiz-launcher, .quiz-card, .quiz-result, .empty-state { padding: 22px 20px; }
    .quiz-launcher h2, .quiz-result h2, .empty-state h2, .section-header-bar h2 { margin: 0 0 6px; font-size: 1.2rem; }
    .muted-copy { margin: 0; color: var(--muted-foreground); font-size: 0.88rem; }
    .quiz-mode-grid { display: grid; grid-template-columns: repeat(auto-fit, minmax(200px, 1fr)); gap: 10px; margin-top: 14px; }
    .quiz-mode-card {
      appearance: none; text-align: left; background: var(--background); border: 1px solid var(--border);
      border-radius: 10px; padding: 14px; cursor: pointer; display: flex; flex-direction: column; gap: 4px; font: inherit; color: var(--foreground);
    }
    .quiz-mode-card:hover:not(:disabled) { border-color: var(--primary); background: var(--secondary); }
    .quiz-mode-card span { font-size: 0.82rem; color: var(--muted-foreground); }

    .quiz-top { display: flex; justify-content: space-between; align-items: center; font-size: 0.84rem; color: var(--muted-foreground); margin-bottom: 9px; }
    .quiz-prompt-box { text-align: center; padding: 14px 10px 18px; }
    .quiz-instruction { font-size: 0.84rem; color: var(--muted-foreground); }
    .quiz-prompt-word { display: flex; align-items: center; justify-content: center; gap: 10px; font-size: 1.6rem; font-weight: 750; margin: 8px 0; }
    .quiz-context-hint { margin: 0; font-size: 0.88rem; color: var(--muted-foreground); font-style: italic; }
    .quiz-options { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 9px; }
    .quiz-opt {
      appearance: none; border: 1px solid var(--border); background: var(--background); color: var(--foreground);
      font: inherit; font-weight: 600; padding: 12px 14px; border-radius: 10px; cursor: pointer; text-align: left;
    }
    .quiz-opt:hover:not(:disabled) { border-color: var(--primary); background: var(--secondary); }
    .quiz-opt.is-correct { border-color: var(--success); color: var(--success); background: var(--secondary); opacity: 1; }
    .quiz-opt.is-wrong { border-color: var(--error); color: var(--error); background: var(--secondary); opacity: 1; }
    .quiz-feedback { margin-top: 14px; padding-top: 12px; border-top: 1px solid var(--border); display: flex; flex-direction: column; gap: 7px; align-items: flex-start; }
    .quiz-feedback p { margin: 0; }
    .quiz-result, .empty-state { text-align: center; display: flex; flex-direction: column; align-items: center; gap: 10px; }
    .quiz-score-circle {
      width: 80px; height: 80px; border-radius: 999px; background: var(--secondary); border: 2px solid var(--primary);
      color: var(--primary); font-size: 1.35rem; font-weight: 800; display: flex; align-items: center; justify-content: center;
    }
    .quiz-result-actions { display: flex; flex-wrap: wrap; justify-content: center; gap: 8px; margin-top: 6px; }

    .section-header-bar { display: flex; flex-wrap: wrap; justify-content: space-between; align-items: center; gap: 10px; margin-bottom: 14px; }
    .cefr-overview { display: grid; grid-template-columns: repeat(auto-fit, minmax(150px, 1fr)); gap: 10px; margin-bottom: 14px; }
    .cefr-stat-card { padding: 11px 13px; border-radius: 10px; }
    .cefr-stat-top { display: flex; justify-content: space-between; align-items: center; margin-bottom: 7px; }
    .cefr-count { font-size: 0.82rem; font-weight: 700; font-variant-numeric: tabular-nums; }

    .library-controls { display: flex; flex-direction: column; gap: 9px; margin-bottom: 11px; }
    .search-input { width: 100%; padding: 9px 13px; border-radius: 8px; border: 1px solid var(--border); background: var(--card); color: var(--foreground); font: inherit; }
    .search-input:focus { outline: 2px solid var(--primary); outline-offset: 1px; }
    .filter-pills { display: flex; flex-wrap: wrap; align-items: center; gap: 6px; }
    .filter-pill { appearance: none; border: 1px solid var(--border); background: var(--card); color: var(--muted-foreground); font: inherit; font-size: 0.8rem; font-weight: 600; padding: 4px 10px; border-radius: 999px; cursor: pointer; }
    .filter-pill.is-active { background: var(--primary); border-color: var(--primary); color: var(--primary-foreground); }
    .filter-divider { width: 1px; height: 16px; background: var(--border); margin: 0 2px; }
    .lib-summary-line { display: flex; justify-content: space-between; font-size: 0.8rem; color: var(--muted-foreground); margin-bottom: 8px; }
    .library-list { overflow: hidden; border-radius: 12px; }
    .lib-row { display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 8px; padding: 9px 13px; border-bottom: 1px solid var(--border); }
    .lib-row:last-child { border-bottom: none; }
    .lib-row-main { display: flex; flex-wrap: wrap; align-items: baseline; gap: 6px; font-size: 0.9rem; }
    .lib-pos, .lib-tr { color: var(--muted-foreground); font-size: 0.84rem; }
    .lib-row-actions { display: flex; align-items: center; gap: 6px; }
    .learned-dot { color: var(--success); font-weight: 800; }
    .btn-jump { background: var(--secondary); color: var(--foreground); border: 1px solid var(--border); padding: 4px 9px; font-size: 0.78rem; }
    .btn-jump:hover { border-color: var(--primary); color: var(--primary); }
    .pagination-row { display: flex; align-items: center; justify-content: space-between; margin-top: 12px; }
    .empty-inline { padding: 20px; text-align: center; color: var(--muted-foreground); margin: 0; }

    .app-toast {
      position: fixed; bottom: 18px; left: 50%; transform: translateX(-50%) translateY(14px);
      background: var(--foreground); color: var(--background);
      font-size: 0.84rem; font-weight: 600; padding: 8px 15px; border-radius: 999px;
      opacity: 0; pointer-events: none; transition: opacity 0.2s ease, transform 0.2s ease; z-index: 100;
    }
    .app-toast.visible { opacity: 1; transform: translateX(-50%) translateY(0); }

    @media (max-width: 560px) {
      #app-root { padding: 12px 10px 44px; }
      .word-card { padding: 14px 13px; }
      .word-head { font-size: 1.32rem; }
      .btn-subtle { margin-left: 0; }
      .bottom-day-footer { flex-direction: column; }
      .quiz-options { grid-template-columns: 1fr; }
    }
"""


def main():
    artifact_html = f"""<!DOCTYPE html>
<html lang="tr">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Oxford 3000 Günlük — Her Gün 5 İngilizce Kelime</title>
  {FAVICON_TAG}
  <script src="https://www.gstatic.com/antigravity/web/dev/tailwindcss.min.js"></script>
  <style>{ARTIFACT_STYLE}</style>
</head>
<body class="antialiased">
  <div id="app-root">
    <p class="p-8 text-center text-[var(--muted-foreground)]">Oxford 3000 kelimeleri yükleniyor...</p>
  </div>
  <script>window.__OXFORD_DATA__ = {safe_script(DATA_JSON)};</script>
  <script>{safe_script(APP_JS)}</script>
</body>
</html>
"""
    ARTIFACT_HTML.write_text(artifact_html, encoding="utf-8")
    print(f"Built artifact: {ARTIFACT_HTML} ({ARTIFACT_HTML.stat().st_size / 1024:.1f} KB)")

    DIST_HTML.parent.mkdir(parents=True, exist_ok=True)
    standalone = f"""<!DOCTYPE html>
<html lang="tr">
<head>
  <meta charset="UTF-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
  <title>Oxford 3000 Günlük — Her Gün 5 İngilizce Kelime</title>
  {FAVICON_TAG}
  <meta name="description" content="Oxford 3000 listesinden A1'den B2'ye sırayla her gün 5 İngilizce kelime, Türkçe karşılıklar, tıklanabilir kelimeli örnek cümleler, sesli telaffuz ve kısa testler." />
  <style>{STYLES_CSS}</style>
</head>
<body>
  <div id="app-root">
    <p style="padding:32px;text-align:center;color:#57534e;">Oxford 3000 kelimeleri yükleniyor...</p>
  </div>
  <script>window.__OXFORD_DATA__ = {safe_script(DATA_JSON)};</script>
  <script>{safe_script(APP_JS)}</script>
</body>
</html>
"""
    DIST_HTML.write_text(standalone, encoding="utf-8")
    print(f"Built standalone portable HTML: {DIST_HTML} ({DIST_HTML.stat().st_size / 1024:.1f} KB)")


if __name__ == "__main__":
    main()
