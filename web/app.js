/* Oxford 3000 Günlük Kelime Uygulaması - Core Logic & UI Controller */
(function (global) {
  "use strict";

  const STORAGE_KEY = "oxford3000_tr_state_v1";
  const WORDS_PER_DAY = 5;

  // --- Pure Helpers (exported for automated testing) ---

  function getLocalDateKey(date = new Date()) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, "0");
    const d = String(date.getDate()).padStart(2, "0");
    return `${y}-${m}-${d}`;
  }

  function daysBetween(dateKeyA, dateKeyB) {
    if (!dateKeyA || !dateKeyB) return 0;
    const [ya, ma, da] = dateKeyA.split("-").map(Number);
    const [yb, mb, db] = dateKeyB.split("-").map(Number);
    const a = Date.UTC(ya, ma - 1, da);
    const b = Date.UTC(yb, mb - 1, db);
    return Math.round((b - a) / 86400000);
  }

  /**
   * Split an English sentence into alternating word & non-word tokens
   * so every word becomes individually clickable while preserving punctuation.
   */
  function tokenizeSentence(sentence) {
    const tokens = [];
    const regex = /([A-Za-z]+(?:['’][A-Za-z]+)*)/g;
    let lastIndex = 0;
    let match;
    while ((match = regex.exec(sentence)) !== null) {
      if (match.index > lastIndex) {
        tokens.push({ type: "sep", text: sentence.slice(lastIndex, match.index) });
      }
      tokens.push({ type: "word", text: match[0] });
      lastIndex = regex.lastIndex;
    }
    if (lastIndex < sentence.length) {
      tokens.push({ type: "sep", text: sentence.slice(lastIndex) });
    }
    return tokens;
  }

  /**
   * Check whether a clickable word token matches the card's target Oxford word.
   */
  function isTargetToken(tokenText, targetWord) {
    const normTok = tokenText.replace(/’/g, "'").toLowerCase();
    const variants = targetWord
      .replace(/’/g, "'")
      .toLowerCase()
      .split(",")
      .map((s) => s.trim())
      .filter(Boolean);
    for (const v of variants) {
      const parts = v.split(/\s+/);
      for (const p of parts) {
        if (normTok === p) return true;
        if (p.length >= 3 && (normTok === p + "s" || normTok === p + "es" || normTok === p + "ed" || normTok === p + "d" || normTok === p + "ing")) {
          return true;
        }
        if (p.endsWith("e") && p.length >= 4 && normTok === p.slice(0, -1) + "ing") {
          return true;
        }
        if (p.endsWith("y") && p.length >= 3 && (normTok === p.slice(0, -1) + "ies" || normTok === p.slice(0, -1) + "ied")) {
          return true;
        }
      }
    }
    return false;
  }

  /**
   * Look up Turkish meaning for ANY tapped word in a sentence.
   * Uses target word meaning if it matches, then exact dictionary, then morphological stem fallback.
   */
  function lookupWordMeaning(tokenText, dict, targetEntry) {
    const clean = tokenText.replace(/’/g, "'").toLowerCase();
    if (targetEntry && isTargetToken(tokenText, targetEntry.w)) {
      return {
        meaning: targetEntry.t,
        pos: targetEntry.p,
        isTarget: true,
      };
    }
    if (dict[clean]) {
      return { meaning: dict[clean], pos: "", isTarget: false };
    }
    // Possessive 's
    if (clean.endsWith("'s")) {
      const base = clean.slice(0, -2);
      if (dict[base]) {
        return { meaning: `${dict[base]} (-ın/-in)`, pos: "", isTarget: false };
      }
    }
    // Simple inflection fallbacks
    const candidates = [];
    if (clean.endsWith("ies") && clean.length > 4) candidates.push(clean.slice(0, -3) + "y");
    if (clean.endsWith("ied") && clean.length > 4) candidates.push(clean.slice(0, -3) + "y");
    if (clean.endsWith("es") && clean.length > 3) candidates.push(clean.slice(0, -2));
    if (clean.endsWith("s") && clean.length > 2) candidates.push(clean.slice(0, -1));
    if (clean.endsWith("ed") && clean.length > 3) {
      candidates.push(clean.slice(0, -2), clean.slice(0, -1));
    }
    if (clean.endsWith("ing") && clean.length > 4) {
      candidates.push(clean.slice(0, -3), clean.slice(0, -3) + "e");
    }
    for (const c of candidates) {
      if (dict[c]) {
        return { meaning: dict[c], pos: "", isTarget: false };
      }
    }
    return { meaning: "Sözlükte karşılık aranıyor", pos: "", isTarget: false };
  }

  function createInitialState(todayKey) {
    return {
      startDate: todayKey,
      lastVisitDate: todayKey,
      currentDay: 1,       // 1-indexed day currently being viewed
      unlockedDay: 1,      // highest day unlocked (auto-advances each calendar day or via "Sonraki 5 Kelime")
      learnedIds: [],      // array of word IDs marked "Öğrendim"
      favoriteIds: [],     // array of starred word IDs
      streak: 0,           // consecutive days with a completed 5-word set
      lastCompletedDate: null,
      completedDays: [],   // array of day numbers completed (all 5 learned)
      hideMeanings: false, // active recall mode
      slowSpeech: false,   // 0.75x audio speed
    };
  }

  function syncDailyProgress(state, todayKey, totalDays) {
    const next = Object.assign({}, state);
    if (!next.startDate) next.startDate = todayKey;
    const elapsedDays = Math.max(0, daysBetween(next.startDate, todayKey));
    const calendarDay = Math.min(totalDays, elapsedDays + 1);

    if (next.lastVisitDate !== todayKey) {
      // If user missed more than 1 day since last completion, reset streak
      if (next.lastCompletedDate && daysBetween(next.lastCompletedDate, todayKey) > 1) {
        next.streak = 0;
      }
      // Automatically unlock a new calendar day's 5 words
      if (calendarDay > next.unlockedDay) {
        next.unlockedDay = calendarDay;
        next.currentDay = calendarDay;
      }
      next.lastVisitDate = todayKey;
    }
    next.currentDay = Math.max(1, Math.min(totalDays, next.currentDay || 1));
    next.unlockedDay = Math.max(next.currentDay, Math.min(totalDays, next.unlockedDay || 1));
    return next;
  }

  function getDayWords(words, dayNumber) {
    const start = (dayNumber - 1) * WORDS_PER_DAY;
    return words.slice(start, start + WORDS_PER_DAY);
  }

  function toggleLearnedWord(state, wordId, words, todayKey) {
    const learnedSet = new Set(state.learnedIds);
    if (learnedSet.has(wordId)) {
      learnedSet.delete(wordId);
    } else {
      learnedSet.add(wordId);
    }
    const next = Object.assign({}, state, {
      learnedIds: Array.from(learnedSet),
    });

    // Check if the current day's 5 words are now all learned
    const dayWords = getDayWords(words, next.currentDay);
    const allDone = dayWords.length > 0 && dayWords.every((w) => learnedSet.has(w.id));
    if (allDone) {
      const compSet = new Set(next.completedDays || []);
      compSet.add(next.currentDay);
      next.completedDays = Array.from(compSet);
      if (next.lastCompletedDate !== todayKey) {
        const gap = next.lastCompletedDate ? daysBetween(next.lastCompletedDate, todayKey) : null;
        next.streak = gap === 1 ? (next.streak || 0) + 1 : 1;
        next.lastCompletedDate = todayKey;
      }
    }
    return next;
  }

  function generateQuiz(sourceWords, allWords, count = 5) {
    if (!sourceWords.length) return [];
    const pool = sourceWords.slice(0, count);
    return pool.map((target, idx) => {
      // Alternate question styles: EN->TR meaning & TR->EN word
      const mode = idx % 2 === 0 ? "en_to_tr" : "tr_to_en";
      // Pick 3 plausible distractors from same CEFR level first
      const sameLevel = allWords.filter(
        (w) => w.id !== target.id && w.l === target.l && w.t.toLowerCase() !== target.t.toLowerCase()
      );
      const fallbackPool = sameLevel.length >= 3 ? sameLevel : allWords.filter((w) => w.id !== target.id);
      const distractors = [];
      const used = new Set([target.t.toLowerCase(), target.w.toLowerCase()]);
      let guard = 0;
      while (distractors.length < 3 && guard < 200) {
        guard++;
        const pick = fallbackPool[Math.floor(Math.random() * fallbackPool.length)];
        const key = mode === "en_to_tr" ? pick.t.toLowerCase() : pick.w.toLowerCase();
        if (!used.has(key)) {
          used.add(key);
          distractors.push(pick);
        }
      }
      const options = [target, ...distractors]
        .map((item) => ({
          id: item.id,
          label: mode === "en_to_tr" ? item.t : item.w,
          correct: item.id === target.id,
        }))
        .sort(() => Math.random() - 0.5);

      return {
        target,
        mode,
        prompt: mode === "en_to_tr" ? target.w : target.t,
        subPrompt: mode === "en_to_tr" ? target.s[0][0] : target.s[0][1],
        options,
      };
    });
  }

  // Export pure helpers for Node.js tests
  const Core = {
    WORDS_PER_DAY,
    getLocalDateKey,
    daysBetween,
    tokenizeSentence,
    isTargetToken,
    lookupWordMeaning,
    createInitialState,
    syncDailyProgress,
    getDayWords,
    toggleLearnedWord,
    generateQuiz,
  };

  if (typeof module !== "undefined" && module.exports) {
    module.exports = Core;
    return;
  }

  global.OxfordCore = Core;

  // --- Browser UI Controller ---

  let DATA = null;
  let state = null;
  let activeTab = "today"; // today | quiz | favorites | library
  let quizState = null;    // { sourceLabel, questions, index, score, answered, selectedIdx }
  let openTranslations = new Set(); // keys: `${wordId}_${sentIdx}`
  let activePopover = null; // { key, wordText, meaning, pos, isTarget, rectEl }
  let libFilter = { level: "ALL", status: "ALL", query: "", page: 1 };
  let activeSpeechBtn = null;

  function escapeHtml(str) {
    return String(str)
      .replace(/&/g, "&amp;")
      .replace(/</g, "&lt;")
      .replace(/>/g, "&gt;")
      .replace(/"/g, "&quot;")
      .replace(/'/g, "&#39;");
  }

  function loadState(totalDays) {
    const today = getLocalDateKey();
    try {
      const raw = localStorage.getItem(STORAGE_KEY);
      if (raw) {
        const parsed = JSON.parse(raw);
        return syncDailyProgress(Object.assign(createInitialState(today), parsed), today, totalDays);
      }
    } catch (_) {
      // ignore storage errors in restricted iframes
    }
    return createInitialState(today);
  }

  function saveState() {
    try {
      localStorage.setItem(STORAGE_KEY, JSON.stringify(state));
    } catch (_) {
      // ignore storage errors
    }
  }

  // --- Web Speech API Pronunciation ---
  function speakEnglish(text, btnEl) {
    if (activeSpeechBtn) {
      activeSpeechBtn.classList.remove("is-speaking");
      activeSpeechBtn = null;
    }
    if (!("speechSynthesis" in window)) {
      showToast("Tarayıcınız sesli telaffuzu desteklemiyor.");
      return;
    }
    try {
      window.speechSynthesis.cancel();
      const utter = new SpeechSynthesisUtterance(text);
      utter.lang = "en-US";
      utter.rate = state.slowSpeech ? 0.72 : 0.96;
      const voices = window.speechSynthesis.getVoices() || [];
      const enVoice =
        voices.find((v) => v.lang === "en-GB" || v.lang === "en-US") ||
        voices.find((v) => v.lang && v.lang.startsWith("en"));
      if (enVoice) utter.voice = enVoice;
      if (btnEl) {
        btnEl.classList.add("is-speaking");
        activeSpeechBtn = btnEl;
        utter.onend = () => {
          btnEl.classList.remove("is-speaking");
          if (activeSpeechBtn === btnEl) activeSpeechBtn = null;
        };
        utter.onerror = () => {
          btnEl.classList.remove("is-speaking");
          if (activeSpeechBtn === btnEl) activeSpeechBtn = null;
        };
      }
      window.speechSynthesis.speak(utter);
    } catch (_) {
      showToast("Sesli okuma başlatılamadı.");
    }
  }

  function showToast(msg) {
    const el = document.getElementById("app-toast");
    if (!el) return;
    el.textContent = msg;
    el.classList.add("visible");
    clearTimeout(el._timer);
    el._timer = setTimeout(() => el.classList.remove("visible"), 2400);
  }

  function getTotalDays() {
    return Math.ceil(DATA.words.length / WORDS_PER_DAY);
  }

  function levelBadgeClass(level) {
    return `badge-level badge-${level.toLowerCase()}`;
  }

  // --- Render Interactive Sentence HTML ---
  function renderSentenceBlock(wordEntry, sentPair, sentIdx) {
    const [en, tr] = sentPair;
    const key = `${wordEntry.id}_${sentIdx}`;
    const isTranslated = openTranslations.has(key);
    const tokens = tokenizeSentence(en);

    const tokenHtml = tokens
      .map((tok, tIdx) => {
        if (tok.type === "sep") return escapeHtml(tok.text);
        const targetCls = isTargetToken(tok.text, wordEntry.w) ? " is-target" : "";
        const popKey = `${key}_${tIdx}`;
        const activeCls = activePopover && activePopover.key === popKey ? " is-active" : "";
        return `<button type="button" class="sent-word${targetCls}${activeCls}" data-action="tap-word" data-word-id="${wordEntry.id}" data-sent-idx="${sentIdx}" data-tok-idx="${tIdx}" data-token="${escapeHtml(tok.text)}">${escapeHtml(tok.text)}</button>`;
      })
      .join("");

    // Inline word meaning drawer if a word in THIS sentence is tapped
    let wordPopoverHtml = "";
    if (activePopover && activePopover.sentKey === key) {
      wordPopoverHtml = `
        <div class="word-gloss-bar" role="status" aria-live="polite">
          <div class="word-gloss-main">
            <span class="word-gloss-en">${escapeHtml(activePopover.wordText)}</span>
            <span class="word-gloss-arrow">→</span>
            <span class="word-gloss-tr">${escapeHtml(activePopover.meaning)}</span>
            ${activePopover.pos ? `<span class="word-gloss-pos">${escapeHtml(activePopover.pos)}</span>` : ""}
          </div>
          <div class="word-gloss-actions">
            <button type="button" class="icon-mini-btn" data-action="speak" data-text="${escapeHtml(activePopover.wordText)}" title="Kelimeyi dinle" aria-label="Kelimeyi dinle">
              ${iconSpeaker(14)}
            </button>
            <button type="button" class="icon-mini-btn" data-action="close-gloss" title="Kapat" aria-label="Kapat">✕</button>
          </div>
        </div>`;
    }

    return `
      <div class="sentence-box" data-sent-key="${key}">
        <p class="sentence-en">${tokenHtml}</p>
        ${wordPopoverHtml}
        <div class="sentence-controls">
          <button type="button" class="btn-translate ${isTranslated ? "is-open" : ""}" data-action="toggle-sentence" data-sent-key="${key}" aria-expanded="${isTranslated}">
            ${iconTranslate(14)}
            <span>${isTranslated ? "Çeviriyi Gizle" : "Cümlenin Tamamını Çevir"}</span>
          </button>
          <button type="button" class="btn-listen-sm" data-action="speak" data-text="${escapeHtml(en)}" title="Cümleyi dinle">
            ${iconSpeaker(14)}
            <span>Dinle</span>
          </button>
        </div>
        ${isTranslated ? `<div class="sentence-tr-box"><span class="tr-tag">TR</span><p class="sentence-tr-text">${escapeHtml(tr)}</p></div>` : ""}
      </div>`;
  }

  function renderWordCard(wordEntry, indexInDay, options = {}) {
    const isLearned = state.learnedIds.includes(wordEntry.id);
    const isFav = state.favoriteIds.includes(wordEntry.id);
    const meaningHidden = state.hideMeanings && !options.revealedIds?.has(wordEntry.id);
    const dayOfWord = Math.floor((wordEntry.id - 1) / WORDS_PER_DAY) + 1;

    return `
      <article class="word-card ${isLearned ? "is-learned" : ""}" data-word-id="${wordEntry.id}">
        <div class="word-card-header">
          <div class="word-title-group">
            <div class="word-meta-row">
              ${indexInDay !== null ? `<span class="word-index">#${indexInDay + 1}</span>` : `<span class="word-index">Gün ${dayOfWord}</span>`}
              <span class="${levelBadgeClass(wordEntry.l)}">${wordEntry.l}</span>
              <span class="pos-pill">${escapeHtml(wordEntry.p)}</span>
              ${wordEntry.h ? `<span class="hint-pill">${escapeHtml(wordEntry.h)}</span>` : ""}
            </div>
            <div class="word-heading-row">
              <h2 class="word-head">${escapeHtml(wordEntry.w)}</h2>
              <button type="button" class="btn-audio-word" data-action="speak" data-text="${escapeHtml(wordEntry.w.split(",")[0])}" title="İngilizce telaffuzu dinle" aria-label="${escapeHtml(wordEntry.w)} kelimesini dinle">
                ${iconSpeaker(18)}
              </button>
            </div>
          </div>

          <div class="word-card-actions">
            <button type="button" class="btn-fav ${isFav ? "is-active" : ""}" data-action="toggle-fav" data-word-id="${wordEntry.id}" title="${isFav ? "Favorilerden çıkar" : "Favorilere ekle"}" aria-pressed="${isFav}">
              ${iconStar(16, isFav)}
            </button>
            <button type="button" class="btn-learned ${isLearned ? "is-active" : ""}" data-action="toggle-learned" data-word-id="${wordEntry.id}" aria-pressed="${isLearned}">
              ${iconCheck(15)}
              <span>${isLearned ? "Öğrendim" : "Öğrendim İşaretle"}</span>
            </button>
          </div>
        </div>

        <div class="meaning-row">
          ${
            meaningHidden
              ? `<button type="button" class="meaning-masked" data-action="reveal-meaning" data-word-id="${wordEntry.id}">Türkçe anlamını görmek için tıkla</button>`
              : `<div class="meaning-value"><span class="meaning-label">Türkçe:</span> <strong>${escapeHtml(wordEntry.t)}</strong></div>`
          }
        </div>

        <div class="sentences-section">
          <div class="sentences-hint">
            <span>Örnek Cümleler</span>
            <span class="tap-tip">Anlamı için cümledeki herhangi bir kelimenin üstüne bas</span>
          </div>
          ${wordEntry.s.map((pair, sIdx) => renderSentenceBlock(wordEntry, pair, sIdx)).join("")}
        </div>
      </article>`;
  }

  let localRevealed = new Set();

  // --- Tab Views ---
  function renderTodayView() {
    const totalDays = getTotalDays();
    const dayWords = getDayWords(DATA.words, state.currentDay);
    const learnedCount = dayWords.filter((w) => state.learnedIds.includes(w.id)).length;
    const progressPct = Math.round((learnedCount / Math.max(1, dayWords.length)) * 100);
    const levelRange =
      dayWords.length > 0
        ? dayWords[0].l === dayWords[dayWords.length - 1].l
          ? dayWords[0].l
          : `${dayWords[0].l} → ${dayWords[dayWords.length - 1].l}`
        : "A1";

    const completionBanner =
      learnedCount === dayWords.length && dayWords.length > 0
        ? `
          <div class="completion-banner">
            <div class="completion-text">
              <strong>Tebrikler! Gün ${state.currentDay} tamamlandı.</strong>
              <span>Öğrendiklerini kısa bir testle pekiştirebilir veya sonraki 5 kelimeye geçebilirsin.</span>
            </div>
            <div class="completion-actions">
              <button type="button" class="btn-primary" data-action="start-day-quiz">Günün Testini Çöz</button>
              ${
                state.currentDay < totalDays
                  ? `<button type="button" class="btn-secondary" data-action="next-day">Sonraki 5 Kelime →</button>`
                  : ""
              }
            </div>
          </div>`
        : "";

    return `
      <section class="today-controls">
        <div class="day-nav-row">
          <div class="day-title-block">
            <div class="day-kicker">
              <span class="${levelBadgeClass(dayWords[0]?.l || "A1")}">${levelRange}</span>
              <span>Gün ${state.currentDay} / ${totalDays}</span>
            </div>
            <div class="day-progress-meta">
              <span>Bugünün ilerlemesi: <strong>${learnedCount} / ${dayWords.length} kelime</strong></span>
            </div>
          </div>
          <div class="day-nav-buttons">
            <button type="button" class="btn-ghost" data-action="prev-day" ${state.currentDay <= 1 ? "disabled" : ""} id="btn-prev-day">← Önceki</button>
            <button type="button" class="btn-primary" data-action="next-day" ${state.currentDay >= totalDays ? "disabled" : ""} id="btn-next-day">Sonraki 5 Kelime →</button>
          </div>
        </div>

        <div class="progress-track" role="progressbar" aria-valuenow="${progressPct}" aria-valuemin="0" aria-valuemax="100">
          <div class="progress-fill" style="width:${progressPct}%"></div>
        </div>

        <div class="study-toolbar">
          <label class="toggle-chip">
            <input type="checkbox" data-action="toggle-hide-meanings" ${state.hideMeanings ? "checked" : ""} />
            <span>Türkçe anlamları gizle (Kendini dene)</span>
          </label>
          <label class="toggle-chip">
            <input type="checkbox" data-action="toggle-slow-speech" ${state.slowSpeech ? "checked" : ""} />
            <span>Yavaş telaffuz (0.7x)</span>
          </label>
          <button type="button" class="btn-subtle" data-action="start-day-quiz" id="btn-quick-quiz">Günün Testi</button>
        </div>
      </section>

      ${completionBanner}

      <section class="words-list" aria-label="Günün 5 kelimesi">
        ${dayWords.map((w, idx) => renderWordCard(w, idx, { revealedIds: localRevealed })).join("")}
      </section>

      <div class="bottom-day-footer">
        <button type="button" class="btn-ghost" data-action="prev-day" ${state.currentDay <= 1 ? "disabled" : ""}>← Gün ${Math.max(1, state.currentDay - 1)}</button>
        <button type="button" class="btn-primary" data-action="next-day" ${state.currentDay >= totalDays ? "disabled" : ""}>Sonraki 5 Kelime (Gün ${Math.min(totalDays, state.currentDay + 1)}) →</button>
      </div>`;
  }

  function renderQuizView() {
    const dayWords = getDayWords(DATA.words, state.currentDay);
    const favWords = DATA.words.filter((w) => state.favoriteIds.includes(w.id));
    const learnedWords = DATA.words.filter((w) => state.learnedIds.includes(w.id));

    if (!quizState) {
      return `
        <section class="quiz-launcher">
          <h2>Kısa Tekrar Testi</h2>
          <p class="muted-copy">Öğrendiğin kelimeleri pekiştirmek için hangi listeden test çözmek istersin?</p>
          <div class="quiz-mode-grid">
            <button type="button" class="quiz-mode-card" data-action="launch-quiz" data-source="day" id="quiz-src-day">
              <strong>Gün ${state.currentDay} Kelimeleri</strong>
              <span>Şu anki 5 kelimeyle hızlı 5 soruluk test</span>
            </button>
            <button type="button" class="quiz-mode-card" data-action="launch-quiz" data-source="favorites" ${favWords.length === 0 ? "disabled" : ""} id="quiz-src-fav">
              <strong>Favori Kelimeler (${favWords.length})</strong>
              <span>${favWords.length > 0 ? "Zorlandığın kelimeleri tekrar et" : "Önce kelimeleri yıldızlayarak favori ekle"}</span>
            </button>
            <button type="button" class="quiz-mode-card" data-action="launch-quiz" data-source="learned" ${learnedWords.length === 0 ? "disabled" : ""} id="quiz-src-learned">
              <strong>Öğrendiklerim (${learnedWords.length})</strong>
              <span>${learnedWords.length > 0 ? "Öğrendiğin kelimelerden rastgele 5 soru" : "Önce kelimeleri 'Öğrendim' olarak işaretle"}</span>
            </button>
          </div>
        </section>`;
    }

    if (quizState.index >= quizState.questions.length) {
      const total = quizState.questions.length;
      const pct = Math.round((quizState.score / Math.max(1, total)) * 100);
      return `
        <section class="quiz-result">
          <div class="quiz-score-circle">${quizState.score} / ${total}</div>
          <h2>${pct >= 80 ? "Harika Gidiyorsun!" : pct >= 50 ? "İyi Çalışma!" : "Biraz Daha Tekrar Edelim"}</h2>
          <p class="muted-copy">${escapeHtml(quizState.sourceLabel)} testinde %${pct} başarı sağladın.</p>
          <div class="quiz-result-actions">
            <button type="button" class="btn-primary" data-action="restart-quiz">Tekrar Çöz</button>
            <button type="button" class="btn-secondary" data-action="reset-quiz">Başka Test Seç</button>
            <button type="button" class="btn-ghost" data-action="switch-tab" data-tab="today">Kelimelere Dön</button>
          </div>
        </section>`;
    }

    const q = quizState.questions[quizState.index];
    const qNum = quizState.index + 1;
    const total = quizState.questions.length;

    return `
      <section class="quiz-card">
        <div class="quiz-top">
          <span class="quiz-source">${escapeHtml(quizState.sourceLabel)}</span>
          <span class="quiz-counter">Soru ${qNum} / ${total} · Doğru: ${quizState.score}</span>
        </div>
        <div class="progress-track">
          <div class="progress-fill" style="width:${Math.round(((qNum - 1) / total) * 100)}%"></div>
        </div>

        <div class="quiz-prompt-box">
          <span class="quiz-instruction">${q.mode === "en_to_tr" ? "Bu İngilizce kelimenin Türkçe karşılığı nedir?" : "Bu Türkçe anlamın İngilizce karşılığı hangisidir?"}</span>
          <div class="quiz-prompt-word">
            <span>${escapeHtml(q.prompt)}</span>
            ${
              q.mode === "en_to_tr"
                ? `<button type="button" class="btn-audio-word" data-action="speak" data-text="${escapeHtml(q.target.w.split(",")[0])}" aria-label="Dinle">${iconSpeaker(16)}</button>`
                : ""
            }
          </div>
          <p class="quiz-context-hint">${escapeHtml(q.subPrompt)}</p>
        </div>

        <div class="quiz-options">
          ${q.options
            .map((opt, oIdx) => {
              let cls = "quiz-opt";
              if (quizState.answered) {
                if (opt.correct) cls += " is-correct";
                else if (oIdx === quizState.selectedIdx) cls += " is-wrong";
              }
              return `<button type="button" class="${cls}" data-action="answer-quiz" data-opt-idx="${oIdx}" ${quizState.answered ? "disabled" : ""}>${escapeHtml(opt.label)}</button>`;
            })
            .join("")}
        </div>

        ${
          quizState.answered
            ? `
          <div class="quiz-feedback">
            <p><strong>${escapeHtml(q.target.w)}</strong> (${escapeHtml(q.target.p)}) = ${escapeHtml(q.target.t)}</p>
            <p class="muted-copy">${escapeHtml(q.target.s[0][0])} — ${escapeHtml(q.target.s[0][1])}</p>
            <button type="button" class="btn-primary" data-action="next-question" id="btn-quiz-next">
              ${qNum < total ? "Sonraki Soru →" : "Sonucu Gör"}
            </button>
          </div>`
            : ""
        }
      </section>`;
  }

  function renderFavoritesView() {
    const favWords = DATA.words.filter((w) => state.favoriteIds.includes(w.id));
    if (!favWords.length) {
      return `
        <section class="empty-state">
          <div class="empty-icon">${iconStar(28, false)}</div>
          <h2>Henüz favori kelimen yok</h2>
          <p class="muted-copy">Zorlandığın veya tekrar etmek istediğin kelimelerin sağ üstündeki yıldız simgesine basarak buraya ekleyebilirsin.</p>
          <button type="button" class="btn-primary" data-action="switch-tab" data-tab="today">Günün Kelimelerine Git</button>
        </section>`;
    }
    return `
      <section class="section-header-bar">
        <div>
          <h2>Favoriler & Tekrar Listesi (${favWords.length})</h2>
          <p class="muted-copy">Zorlandığın kelimeleri burada tekrar edebilir veya özel test başlatabilirsin.</p>
        </div>
        <button type="button" class="btn-primary" data-action="launch-quiz" data-source="favorites">Favorilerle Test Çöz</button>
      </section>
      <section class="words-list">
        ${favWords.map((w) => renderWordCard(w, null, { revealedIds: localRevealed })).join("")}
      </section>`;
  }

  function renderLibraryResultsMarkup() {
    const learnedSet = new Set(state.learnedIds);
    const q = libFilter.query.trim().toLowerCase();
    const filtered = DATA.words.filter((w) => {
      if (libFilter.level !== "ALL" && w.l !== libFilter.level) return false;
      if (libFilter.status === "LEARNED" && !learnedSet.has(w.id)) return false;
      if (libFilter.status === "TODO" && learnedSet.has(w.id)) return false;
      if (q && !w.w.toLowerCase().includes(q) && !w.t.toLowerCase().includes(q)) return false;
      return true;
    });

    const pageSize = 25;
    const totalPages = Math.max(1, Math.ceil(filtered.length / pageSize));
    const page = Math.min(libFilter.page, totalPages);
    const slice = filtered.slice((page - 1) * pageSize, page * pageSize);

    return `
      <div class="lib-summary-line">
        <span>${filtered.length} kelime listeleniyor</span>
        <span>Sayfa ${page} / ${totalPages}</span>
      </div>

      <section class="library-list">
        ${
          slice.length === 0
            ? `<p class="empty-inline">Aramana uygun kelime bulunamadı.</p>`
            : slice
                .map((w) => {
                  const dayNum = Math.floor((w.id - 1) / WORDS_PER_DAY) + 1;
                  const isL = learnedSet.has(w.id);
                  return `
                  <div class="lib-row">
                    <div class="lib-row-main">
                      <span class="${levelBadgeClass(w.l)}">${w.l}</span>
                      <strong>${escapeHtml(w.w)}</strong>
                      <span class="lib-pos">(${escapeHtml(w.p)})</span>
                      <span class="lib-tr">— ${escapeHtml(w.t)}</span>
                    </div>
                    <div class="lib-row-actions">
                      ${isL ? `<span class="learned-dot" title="Öğrenildi">✓</span>` : ""}
                      <button type="button" class="icon-mini-btn" data-action="speak" data-text="${escapeHtml(w.w.split(",")[0])}" title="Dinle">${iconSpeaker(14)}</button>
                      <button type="button" class="btn-jump" data-action="jump-day" data-day="${dayNum}">Gün ${dayNum}</button>
                    </div>
                  </div>`;
                })
                .join("")
        }
      </section>

      ${
        totalPages > 1
          ? `
        <div class="pagination-row">
          <button type="button" class="btn-ghost" data-action="lib-page" data-page="${Math.max(1, page - 1)}" ${page <= 1 ? "disabled" : ""}>← Önceki</button>
          <span class="muted-copy">Sayfa ${page} / ${totalPages}</span>
          <button type="button" class="btn-ghost" data-action="lib-page" data-page="${Math.min(totalPages, page + 1)}" ${page >= totalPages ? "disabled" : ""}>Sonraki →</button>
        </div>`
          : ""
      }`;
  }

  function renderLibraryView() {
    const levels = ["A1", "A2", "B1", "B2"];
    const learnedSet = new Set(state.learnedIds);
    const levelStats = levels.map((lv) => {
      const total = DATA.meta.levels[lv];
      const done = DATA.words.filter((w) => w.l === lv && learnedSet.has(w.id)).length;
      return { lv, total, done, pct: Math.round((done / Math.max(1, total)) * 100) };
    });

    return `
      <section class="cefr-overview">
        ${levelStats
          .map(
            (st) => `
          <div class="cefr-stat-card">
            <div class="cefr-stat-top">
              <span class="${levelBadgeClass(st.lv)}">${st.lv}</span>
              <span class="cefr-count">${st.done} / ${st.total}</span>
            </div>
            <div class="progress-track">
              <div class="progress-fill" style="width:${st.pct}%"></div>
            </div>
          </div>`
          )
          .join("")}
      </section>

      <section class="library-controls">
        <input type="search" id="lib-search" class="search-input" placeholder="İngilizce veya Türkçe kelime ara (3.308 kelime)..." value="${escapeHtml(libFilter.query)}" />
        <div class="filter-pills">
          ${["ALL", "A1", "A2", "B1", "B2"]
            .map(
              (lv) =>
                `<button type="button" class="filter-pill ${libFilter.level === lv ? "is-active" : ""}" data-action="lib-level" data-level="${lv}">${lv === "ALL" ? "Tümü" : lv}</button>`
            )
            .join("")}
          <span class="filter-divider"></span>
          ${[
            ["ALL", "Hepsi"],
            ["LEARNED", "Öğrendiklerim"],
            ["TODO", "Öğrenilecek"],
          ]
            .map(
              ([st, lbl]) =>
                `<button type="button" class="filter-pill ${libFilter.status === st ? "is-active" : ""}" data-action="lib-status" data-status="${st}">${lbl}</button>`
            )
            .join("")}
        </div>
      </section>

      <div id="library-results">${renderLibraryResultsMarkup()}</div>`;
  }

  function renderApp() {
    const root = document.getElementById("app-root");
    if (!root || !DATA) return;

    const totalWords = DATA.words.length;
    const learnedTotal = state.learnedIds.length;
    const favCount = state.favoriteIds.length;

    let bodyHtml = "";
    if (activeTab === "today") bodyHtml = renderTodayView();
    else if (activeTab === "quiz") bodyHtml = renderQuizView();
    else if (activeTab === "favorites") bodyHtml = renderFavoritesView();
    else bodyHtml = renderLibraryView();

    root.innerHTML = `
      <header class="app-header">
        <div class="brand-block">
          <h1>Oxford 3000 Günlük</h1>
          <p class="brand-sub">A1'den B2'ye her gün 5 kelime · Türkçe anlam ve interaktif cümleler</p>
        </div>
        <div class="header-stats">
          <div class="stat-pill" title="Günlük çalışma serisi">
            <span class="stat-val" id="stat-streak">${state.streak} gün</span>
            <span class="stat-lbl">Seri</span>
          </div>
          <div class="stat-pill" title="Öğrenilen toplam kelime">
            <span class="stat-val" id="stat-learned">${learnedTotal} / ${totalWords}</span>
            <span class="stat-lbl">Öğrenilen</span>
          </div>
        </div>
      </header>

      <nav class="tab-bar" role="tablist" aria-label="Ana menü">
        <button type="button" role="tab" id="tab-today" class="tab-btn ${activeTab === "today" ? "is-active" : ""}" data-action="switch-tab" data-tab="today" aria-selected="${activeTab === "today"}">Bugün (5 Kelime)</button>
        <button type="button" role="tab" id="tab-quiz" class="tab-btn ${activeTab === "quiz" ? "is-active" : ""}" data-action="switch-tab" data-tab="quiz" aria-selected="${activeTab === "quiz"}">Günün Testi</button>
        <button type="button" role="tab" id="tab-favorites" class="tab-btn ${activeTab === "favorites" ? "is-active" : ""}" data-action="switch-tab" data-tab="favorites" aria-selected="${activeTab === "favorites"}">Favoriler${favCount ? ` (${favCount})` : ""}</button>
        <button type="button" role="tab" id="tab-library" class="tab-btn ${activeTab === "library" ? "is-active" : ""}" data-action="switch-tab" data-tab="library" aria-selected="${activeTab === "library"}">Sözlük & İlerleme</button>
      </nav>

      <main class="app-main">${bodyHtml}</main>
      <div id="app-toast" class="app-toast" role="status" aria-live="polite"></div>`;
  }

  // --- Event Delegation ---
  function handleAction(e) {
    const el = e.target.closest("[data-action]");
    if (!el) return;
    const action = el.dataset.action;

    if (action === "switch-tab") {
      activeTab = el.dataset.tab;
      activePopover = null;
      renderApp();
      return;
    }

    if (action === "tap-word") {
      const wordId = Number(el.dataset.wordId);
      const sentIdx = Number(el.dataset.sentIdx);
      const tokIdx = Number(el.dataset.tokIdx);
      const tokenText = el.dataset.token;
      const sentKey = `${wordId}_${sentIdx}`;
      const key = `${sentKey}_${tokIdx}`;
      if (activePopover && activePopover.key === key) {
        activePopover = null;
      } else {
        const entry = DATA.words[wordId - 1];
        const info = lookupWordMeaning(tokenText, DATA.dict, entry);
        activePopover = {
          key,
          sentKey,
          wordText: tokenText,
          meaning: info.meaning,
          pos: info.pos,
          isTarget: info.isTarget,
        };
      }
      renderApp();
      return;
    }

    if (action === "close-gloss") {
      activePopover = null;
      renderApp();
      return;
    }

    if (action === "toggle-sentence") {
      const key = el.dataset.sentKey;
      if (openTranslations.has(key)) openTranslations.delete(key);
      else openTranslations.add(key);
      renderApp();
      return;
    }

    if (action === "speak") {
      speakEnglish(el.dataset.text || "", el);
      return;
    }

    if (action === "toggle-learned") {
      const wordId = Number(el.dataset.wordId);
      const wasDone = state.learnedIds.includes(wordId);
      state = toggleLearnedWord(state, wordId, DATA.words, getLocalDateKey());
      saveState();
      if (!wasDone) showToast("Kelime öğrenildi olarak işaretlendi.");
      renderApp();
      return;
    }

    if (action === "toggle-fav") {
      const wordId = Number(el.dataset.wordId);
      const set = new Set(state.favoriteIds);
      if (set.has(wordId)) {
        set.delete(wordId);
        showToast("Favorilerden çıkarıldı.");
      } else {
        set.add(wordId);
        showToast("Favorilere eklendi.");
      }
      state.favoriteIds = Array.from(set);
      saveState();
      renderApp();
      return;
    }

    if (action === "reveal-meaning") {
      localRevealed.add(Number(el.dataset.wordId));
      renderApp();
      return;
    }

    if (action === "prev-day") {
      if (state.currentDay > 1) {
        state.currentDay -= 1;
        activePopover = null;
        localRevealed.clear();
        saveState();
        renderApp();
        window.scrollTo({ top: 0, behavior: "smooth" });
      }
      return;
    }

    if (action === "next-day") {
      const totalDays = getTotalDays();
      if (state.currentDay < totalDays) {
        state.currentDay += 1;
        if (state.currentDay > state.unlockedDay) state.unlockedDay = state.currentDay;
        activePopover = null;
        localRevealed.clear();
        saveState();
        renderApp();
        window.scrollTo({ top: 0, behavior: "smooth" });
      }
      return;
    }

    if (action === "start-day-quiz") {
      startQuiz("day");
      return;
    }

    if (action === "launch-quiz") {
      startQuiz(el.dataset.source);
      return;
    }

    if (action === "answer-quiz") {
      if (!quizState || quizState.answered) return;
      const idx = Number(el.dataset.optIdx);
      const q = quizState.questions[quizState.index];
      quizState.answered = true;
      quizState.selectedIdx = idx;
      if (q.options[idx] && q.options[idx].correct) {
        quizState.score += 1;
      }
      renderApp();
      return;
    }

    if (action === "next-question") {
      if (!quizState) return;
      quizState.index += 1;
      quizState.answered = false;
      quizState.selectedIdx = null;
      renderApp();
      return;
    }

    if (action === "restart-quiz") {
      if (quizState) startQuiz(quizState.source);
      return;
    }

    if (action === "reset-quiz") {
      quizState = null;
      renderApp();
      return;
    }

    if (action === "lib-level") {
      libFilter.level = el.dataset.level;
      libFilter.page = 1;
      renderApp();
      return;
    }

    if (action === "lib-status") {
      libFilter.status = el.dataset.status;
      libFilter.page = 1;
      renderApp();
      return;
    }

    if (action === "lib-page") {
      libFilter.page = Number(el.dataset.page);
      renderApp();
      return;
    }

    if (action === "jump-day") {
      const dayNum = Number(el.dataset.day);
      state.currentDay = Math.max(1, Math.min(getTotalDays(), dayNum));
      if (state.currentDay > state.unlockedDay) state.unlockedDay = state.currentDay;
      activeTab = "today";
      activePopover = null;
      localRevealed.clear();
      saveState();
      renderApp();
      window.scrollTo({ top: 0, behavior: "smooth" });
      return;
    }
  }

  function handleChange(e) {
    const el = e.target.closest("[data-action]");
    if (!el) return;
    if (el.dataset.action === "toggle-hide-meanings") {
      state.hideMeanings = !!el.checked;
      localRevealed.clear();
      saveState();
      renderApp();
    } else if (el.dataset.action === "toggle-slow-speech") {
      state.slowSpeech = !!el.checked;
      saveState();
      showToast(state.slowSpeech ? "Yavaş telaffuz açıldı (0.7x)" : "Normal telaffuz hızı (1x)");
    }
  }

  function handleInput(e) {
    if (e.target && e.target.id === "lib-search") {
      libFilter.query = e.target.value;
      libFilter.page = 1;
      const box = document.getElementById("library-results");
      if (box) {
        box.innerHTML = renderLibraryResultsMarkup();
      } else {
        renderApp();
      }
    }
  }

  function startQuiz(source) {
    let words = [];
    let label = "";
    if (source === "day") {
      words = getDayWords(DATA.words, state.currentDay);
      label = `Gün ${state.currentDay} Kelimeleri`;
    } else if (source === "favorites") {
      words = DATA.words.filter((w) => state.favoriteIds.includes(w.id)).sort(() => Math.random() - 0.5);
      label = "Favori Kelimeler";
    } else {
      words = DATA.words.filter((w) => state.learnedIds.includes(w.id)).sort(() => Math.random() - 0.5);
      label = "Öğrendiklerim";
    }
    if (!words.length) {
      showToast("Bu liste henüz boş.");
      return;
    }
    quizState = {
      source,
      sourceLabel: label,
      questions: generateQuiz(words, DATA.words, Math.min(5, words.length)),
      index: 0,
      score: 0,
      answered: false,
      selectedIdx: null,
    };
    activeTab = "quiz";
    renderApp();
  }

  // --- Clean Inline SVG Icons ---
  function iconSpeaker(size) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polygon points="11 5 6 9 2 9 2 15 6 15 11 19 11 5"/><path d="M15.54 8.46a5 5 0 0 1 0 7.07"/><path d="M19.07 4.93a10 10 0 0 1 0 14.14"/></svg>`;
  }

  function iconTranslate(size) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="m5 8 6 6"/><path d="m4 14 6-6 2-3"/><path d="M2 5h12"/><path d="M7 2h1"/><path d="m22 22-5-10-5 10"/><path d="M14 18h6"/></svg>`;
  }

  function iconStar(size, filled) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="${filled ? "currentColor" : "none"}" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polygon points="12 2 15.09 8.26 22 9.27 17 14.14 18.18 21.02 12 17.77 5.82 21.02 7 14.14 2 9.27 8.91 8.26 12 2"/></svg>`;
  }

  function iconCheck(size) {
    return `<svg width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><polyline points="20 6 9 17 4 12"/></svg>`;
  }

  // --- Bootstrap ---
  async function init() {
    document.addEventListener("click", handleAction);
    document.addEventListener("change", handleChange);
    document.addEventListener("input", handleInput);

    if (global.__OXFORD_DATA__) {
      DATA = global.__OXFORD_DATA__;
    } else {
      const resp = await fetch("./data/oxford3000.json");
      DATA = await resp.json();
    }
    state = loadState(getTotalDays());
    saveState();
    renderApp();
  }

  if (document.readyState === "loading") {
    document.addEventListener("DOMContentLoaded", init);
  } else {
    init();
  }
})(typeof window !== "undefined" ? window : globalThis);
