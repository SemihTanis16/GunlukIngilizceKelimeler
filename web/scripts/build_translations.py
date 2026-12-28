#!/usr/bin/env python3
"""Build complete Oxford 3000 dataset with Turkish meanings, sentences, and in-sentence word glossary."""
import concurrent.futures
import json
import re
import time
import urllib.parse
import urllib.request
from pathlib import Path

BASE = Path("/home/antigravity/oxford3000-app/data")
SCRATCH = Path(
    "/home/antigravity/.gemini/jetski/brain/v1/default/jetski_remote_agents_3p_devbox/"
    "2b5bff49-5f8c-44cf-9b4e-cfddda5b1271/scratch"
)
RAW_WORDS = BASE / "raw_words.json"
MATCHED_SENTENCES = BASE / "matched_sentences.json"
CACHE_PATH = SCRATCH / "tr_cache.json"
BD_CACHE_PATH = SCRATCH / "bd_cache.json"
OUT_DATASET = BASE / "oxford3000.json"

WORD_RE = re.compile(r"[A-Za-z]+(?:'[A-Za-z]+)*")

# Hand-curated Turkish meanings for high-frequency function words, contractions, pronouns & essentials
CURATED_GLOSS = {
    "a": "bir",
    "an": "bir",
    "the": "(belirli tanımlık) o, şu",
    "i": "ben",
    "you": "sen, siz",
    "he": "o (erkek)",
    "she": "o (kadın)",
    "it": "o (cansız/hayvan)",
    "we": "biz",
    "they": "onlar",
    "me": "beni, bana",
    "him": "onu, ona (erkek)",
    "her": "onu, ona, onun (kadın)",
    "us": "bizi, bize",
    "them": "onları, onlara",
    "my": "benim",
    "your": "senin, sizin",
    "his": "onun (erkek)",
    "its": "onun (cansız/hayvan)",
    "our": "bizim",
    "their": "onların",
    "mine": "benimki",
    "yours": "seninki, sizinki",
    "hers": "onunki",
    "ours": "bizimki",
    "theirs": "onlarınki",
    "myself": "kendim",
    "yourself": "kendin",
    "himself": "kendisi (erkek)",
    "herself": "kendisi (kadın)",
    "itself": "kendisi",
    "ourselves": "kendimiz",
    "themselves": "kendileri",
    "this": "bu",
    "that": "şu, o, ki",
    "these": "bunlar",
    "those": "şunlar, onlar",
    "is": "-dır, -dir (olmak)",
    "am": "-ım, -im (olmak)",
    "are": "-dır, -siniz (olmak)",
    "was": "idi (olmak - geçmiş)",
    "were": "idiler (olmak - geçmiş)",
    "be": "olmak",
    "been": "olmuş",
    "being": "olma, varlık",
    "have": "sahip olmak, -miş olmak",
    "has": "sahip (3. tekil)",
    "had": "sahipti, -mişti",
    "do": "yapmak",
    "does": "yapar (3. tekil)",
    "did": "yaptı (geçmiş)",
    "done": "yapılmış, bitmiş",
    "will": "-ecek, -acak (gelecek)",
    "would": "-erdi, -ecekti",
    "can": "-ebilmek, yapabilmek",
    "could": "-ebilirdi, yapabildi",
    "should": "-meli, -malı",
    "must": "-meli, zorunda olmak",
    "may": "-ebilir, belki",
    "might": "-ebilir (olasılık)",
    "shall": "-ecek, -elim mi",
    "not": "değil, hayır",
    "no": "hayır, hiç",
    "yes": "evet",
    "and": "ve",
    "or": "veya, ya da",
    "but": "ama, fakat",
    "so": "bu yüzden, çok",
    "if": "eğer",
    "because": "çünkü",
    "when": "ne zaman, -dığında",
    "where": "nerede, nereye",
    "what": "ne",
    "who": "kim",
    "whom": "kimi, kime",
    "whose": "kimin",
    "which": "hangi, hangisi",
    "why": "neden, niçin",
    "how": "nasıl",
    "in": "içinde, -de, -da",
    "on": "üstünde, -de, -da",
    "at": "-de, -da (yer/saat)",
    "to": "-e, -a, -mek için",
    "for": "için, boyunca",
    "of": "-ın, -in (aitlik)",
    "with": "ile, birlikte",
    "without": "-sız, olmadan",
    "from": "-den, -dan",
    "by": "tarafından, ile, yanında",
    "about": "hakkında, yaklaşık",
    "into": "içine",
    "out": "dışarı",
    "up": "yukarı",
    "down": "aşağı",
    "off": "kapalı, dışarı, uzakta",
    "over": "üzerinde, bitti",
    "under": "altında",
    "after": "sonra",
    "before": "önce",
    "between": "arasında",
    "through": "içinden, boyunca",
    "during": "sırasında, boyunca",
    "since": "-den beri, mademki",
    "until": "-e kadar",
    "till": "-e kadar",
    "as": "gibi, olarak, -iken",
    "than": "-den (karşılaştırma)",
    "there": "orada, var",
    "here": "burada",
    "very": "çok",
    "too": "de/da, aşırı",
    "also": "ayrıca, de/da",
    "just": "sadece, az önce",
    "only": "sadece, yalnız",
    "now": "şimdi",
    "then": "sonra, o zaman",
    "still": "hâlâ",
    "yet": "henüz, yine de",
    "already": "zaten, çoktan",
    "even": "bile, hatta",
    "ever": "hiç, her zaman",
    "never": "asla, hiç",
    "always": "her zaman",
    "often": "sık sık",
    "sometimes": "bazen",
    "usually": "genellikle",
    "all": "hepsi, bütün",
    "some": "bazı, biraz",
    "any": "herhangi bir, hiç",
    "many": "birçok, çok (sayılabilir)",
    "much": "çok (sayılamayan)",
    "more": "daha fazla",
    "most": "en çok, çoğu",
    "few": "az, birkaç",
    "little": "küçük, az",
    "other": "diğer, başka",
    "another": "bir başka, diğer",
    "each": "her biri",
    "every": "her",
    "both": "her ikisi",
    "either": "ikisi de, ya",
    "neither": "hiçbiri",
    "such": "böyle, öylesine",
    "same": "aynı",
    "own": "kendi, sahip olmak",
    "i'm": "benim / ben ...-ım",
    "i've": "ben ...-dım / sahibim",
    "i'll": "ben ...-eceğim",
    "i'd": "ben ...-erdim / isterdim",
    "you're": "sensin / sizsiniz",
    "you've": "sen ...-dın / sahipsin",
    "you'll": "sen ...-eceksin",
    "you'd": "sen ...-erdin",
    "he's": "o (erkek) ...-dır / -mış",
    "he'll": "o (erkek) ...-ecek",
    "he'd": "o (erkek) ...-erdi",
    "she's": "o (kadın) ...-dır / -mış",
    "she'll": "o (kadın) ...-ecek",
    "she'd": "o (kadın) ...-erdi",
    "it's": "bu / o ...-dır",
    "it'll": "bu ...-ecek",
    "we're": "biziz / biz ...-ız",
    "we've": "biz ...-dık / sahibiz",
    "we'll": "biz ...-eceğiz",
    "we'd": "biz ...-erdik",
    "they're": "onlar ...-dır",
    "they've": "onlar ...-dılar",
    "they'll": "onlar ...-ecekler",
    "they'd": "onlar ...-erlerdi",
    "don't": "yapma / -mez (olumsuz)",
    "doesn't": "yapmaz / -mez (3. tekil)",
    "didn't": "yapmadı / -medi (geçmiş)",
    "can't": "yapamaz / -emez",
    "cannot": "yapamaz / -emez",
    "couldn't": "yapamadı / -emedi",
    "won't": "yapmayacak / -meyecek",
    "wouldn't": "yapmazdı / -mezdi",
    "shouldn't": "yapmamalı / -memeli",
    "mustn't": "yapmamalı (yasak)",
    "isn't": "değil (tekil)",
    "aren't": "değil (çoğul)",
    "wasn't": "değildi (tekil)",
    "weren't": "değildi (çoğul)",
    "haven't": "sahip değil / -medi",
    "hasn't": "sahip değil / -medi (3. tekil)",
    "hadn't": "-memişti",
    "that's": "bu / şu ...-dır",
    "there's": "orada var",
    "here's": "işte burada",
    "what's": "nedir / ne var",
    "who's": "kimdir",
    "where's": "nerededir",
    "let's": "hadi ...-elim",
    "o'clock": "saat (tam saat)",
    "went": "gitti (go - geçmiş)",
    "gone": "gitmiş (go - 3. hâl)",
    "came": "geldi (come - geçmiş)",
    "saw": "gördü (see - geçmiş)",
    "seen": "görülmüş (see - 3. hâl)",
    "took": "aldı, götürdü (take - geçmiş)",
    "taken": "alınmış (take - 3. hâl)",
    "gave": "verdi (give - geçmiş)",
    "given": "verilmiş (give - 3. hâl)",
    "made": "yaptı, üretildi (make - geçmiş)",
    "got": "aldı, elde etti (get - geçmiş)",
    "said": "söyledi (say - geçmiş)",
    "told": "anlattı, söyledi (tell - geçmiş)",
    "knew": "biliyordu (know - geçmiş)",
    "known": "bilinen (know - 3. hâl)",
    "thought": "düşündü, düşünce",
    "found": "buldu (find - geçmiş)",
    "left": "ayrıldı, bıraktı, sol",
    "felt": "hissetti (feel - geçmiş)",
    "kept": "tuttu, sakladı (keep - geçmiş)",
    "held": "tuttu, düzenledi (hold - geçmiş)",
    "brought": "getirdi (bring - geçmiş)",
    "bought": "satın aldı (buy - geçmiş)",
    "caught": "yakaladı (catch - geçmiş)",
    "taught": "öğretti (teach - geçmiş)",
    "wrote": "yazdı (write - geçmiş)",
    "written": "yazılmış (write - 3. hâl)",
    "spoke": "konuştu (speak - geçmiş)",
    "spoken": "konuşulmuş (speak - 3. hâl)",
    "broke": "kırdı, parasız",
    "broken": "kırık, bozuk",
    "chose": "seçti (choose - geçmiş)",
    "chosen": "seçilmiş (choose - 3. hâl)",
    "ate": "yedi (eat - geçmiş)",
    "eaten": "yenmiş (eat - 3. hâl)",
    "drank": "içti (drink - geçmiş)",
    "drunk": "sarhoş, içilmiş",
    "ran": "koştu (run - geçmiş)",
    "sat": "oturdu (sit - geçmiş)",
    "stood": "ayakta durdu (stand - geçmiş)",
    "met": "tanıştı, buluştu (meet - geçmiş)",
    "paid": "ödedi (pay - geçmiş)",
    "sent": "gönderdi (send - geçmiş)",
    "spent": "harcadı, geçirdi (spend - geçmiş)",
    "built": "inşa etti (build - geçmiş)",
    "lost": "kaybetti, kayıp",
    "won": "kazandı (win - geçmiş)",
    "began": "başladı (begin - geçmiş)",
    "begun": "başlamış (begin - 3. hâl)",
    "heard": "duydu (hear - geçmiş)",
    "read": "okumak, okudu",
    "put": "koymak, koydu",
    "cut": "kesmek, kesti",
    "let": "izin vermek, bırakmak",
    "set": "ayarlamak, koymak, takım",
    "children": "çocuklar",
    "men": "erkekler, adamlar",
    "women": "kadınlar",
    "people": "insanlar, halk",
    "feet": "ayaklar",
    "teeth": "dişler",
}

# Hand-curated Oxford special / homograph / disambiguated headword overrides keyed by (raw, pos)
SPECIAL_HEADWORD_TR = {
    ("a, an", "indefinite article"): ("bir", ""),
    ("bank (money)", "n."): ("banka", "para / finans"),
    ("bank (river)", "n."): ("nehir kıyısı, sahil", "nehir"),
    ("bear (animal)", "n."): ("ayı", "hayvan"),
    ("bear (deal with)", "v."): ("katlanmak, dayanmak", "dayanmak"),
    ("can1", "modal v."): ("-ebilmek, yapabilmek", "yetenek / izin"),
    ("can2", "n."): ("teneke kutu, konserve", "kutu"),
    ("close1", "v."): ("kapatmak, kapanmak", "fiil"),
    ("close2", "adj."): ("yakın, samimi", "sıfat"),
    ("close2", "adv."): ("yakında, yakından", "zarf"),
    ("close1", "n."): ("son, kapanış", "isim"),
    ("do1", "v., auxiliary v."): ("yapmak", ""),
    ("have to", "modal v."): ("zorunda olmak, -meli", ""),
    ("ice cream", "n."): ("dondurma", ""),
    ("kind (type)", "n."): ("tür, çeşit", "tür / çeşit"),
    ("kind (caring)", "adj."): ("nazik, kibar", "nazik"),
    ("last1 (final)", "det."): ("son, geçen", "son / geçen"),
    ("last1 (final)", "adv., n."): ("son olarak, sonuncu", "son"),
    ("last1 (taking time)", "v."): ("sürmek, dayanmak", "zaman almak"),
    ("lead1", "v."): ("önderlik etmek, yol göstermek", "fiil"),
    ("lead1", "n."): ("liderlik, ipucu, tasma", "isim"),
    ("lie1", "v."): ("uzanmak, yatmak", "uzanmak"),
    ("lie2", "v., n."): ("yalan söylemek, yalan", "yalan"),
    ("light (from the sun/a lamp)", "n., adj."): ("ışık, aydınlık, açık renk", "ışık"),
    ("light (from the sun/a lamp)", "v."): ("yakmak, aydınlatmak", "ışık / yakmak"),
    ("light (not heavy)", "adj."): ("hafif", "ağır olmayan"),
    ("like (similar)", "prep."): ("gibi, benzer", "benzerlik"),
    ("like (find sb/sth pleasant)", "v."): ("sevmek, hoşlanmak", "beğenmek"),
    ("like (similar)", "n."): ("benzer, beğeni", "benzer"),
    ("live1", "v."): ("yaşamak, oturmak", "yaşamak"),
    ("live2", "adj., adv."): ("canlı, canlı yayında", "canlı"),
    ("long1", "adj., adv."): ("uzun, uzun süre", ""),
    ("match (contest/correspond)", "n., v."): ("maç, eşleşmek, uymak", "maç / eşleşme"),
    ("match (fire)", "n."): ("kibrit", "ateş / kibrit"),
    ("mine (belongs to me)", "pron."): ("benimki", "aitlik"),
    ("mine (hole in the ground)", "n."): ("maden, mayın", "maden"),
    ("minute1", "n."): ("dakika", "zaman"),
    ("next to", "prep."): ("yanında, bitişiğinde", ""),
    ("no one", "pron."): ("hiç kimse", ""),
    ("o’clock", "adv."): ("saat (tam saatlerde)", ""),
    ("per cent", "n., adj./adv."): ("yüzde (%)", ""),
    ("race (competition)", "n., v."): ("yarış, yarışmak", "yarış"),
    ("race (people)", "n."): ("ırk, soy", "insan topluluğu"),
    ("refuse1", "v."): ("reddetmek, kabul etmemek", ""),
    ("rest (remaining part)", "n."): ("geri kalan, diğerleri", "geri kalan"),
    ("rest (sleep/relax)", "n., v."): ("dinlenme, dinlenmek", "dinlenme"),
    ("ring1", "n."): ("yüzük, halka", "yüzük / halka"),
    ("ring2", "v."): ("çalmak (zil/telefon), aramak", "zil / telefon"),
    ("row1", "n."): ("sıra, dizi, satır", "sıra"),
    ("second1 (next after the first)", "det./number"): ("ikinci", "sıra sayısı"),
    ("second1 (unit of time)", "n."): ("saniye", "zaman birimi"),
    ("second1 (next after the first)", "adv."): ("ikinci olarak", "sıra"),
    ("tear1", "v., n."): ("yırtmak, yırtık", "yırtmak"),
    ("tear2", "n."): ("gözyaşı", "gözyaşı"),
    ("used to", "modal v."): ("eskiden yapardı", ""),
    ("wind1", "n."): ("rüzgâr", "rüzgâr"),
    ("wind2", "v."): ("sarmak, dolamak, kurmak", "sarmak"),
    ("according to", "prep."): ("-e göre", ""),
    ("all right", "adj./adv., exclam."): ("tamam, iyi, yolunda", ""),
    ("any more", "adv."): ("artık (olumsuz cümlede)", ""),
    ("each other", "pron."): ("birbirini, birbirine", ""),
    ("one another", "pron."): ("birbirini, birbirine", ""),
    ("up to", "prep."): ("-e kadar, bağlı olmak", ""),
    ("as well", "adv."): ("ayrıca, de/da", ""),
    ("as well as", "prep."): ("yanı sıra, hem de", ""),
    ("at least", "adv."): ("en azından", ""),
}

# Fallback curated example sentences for any Oxford entry with < 2 Tatoeba matches
FALLBACK_SENTENCES = {
    "firstly": [
        ("Firstly, we need to check the schedule carefully.", "İlk olarak, programı dikkatlice kontrol etmemiz gerekiyor."),
        ("Firstly, I want to thank everyone for coming today.", "İlk olarak, bugün geldiğiniz için herkese teşekkür etmek istiyorum."),
    ],
    "secondly": [
        ("Secondly, this option saves both time and money.", "İkinci olarak, bu seçenek hem zaman hem de para kazandırır."),
        ("Secondly, we must consider the long-term effects.", "İkinci olarak, uzun vadeli etkileri göz önünde bulundurmalıyız."),
    ],
    "o’clock": [
        ("The train leaves at seven o'clock every morning.", "Tren her sabah saat yedide kalkar."),
        ("Let's meet in front of the library at three o'clock.", "Saat üçte kütüphanenin önünde buluşalım."),
    ],
    "t-shirt": [
        ("He is wearing a clean white T-shirt today.", "Bugün temiz beyaz bir tişört giyiyor."),
        ("I bought a new blue T-shirt at the market.", "Pazardan yeni mavi bir tişört aldım."),
    ],
    "old-fashioned": [
        ("My grandfather prefers old-fashioned wooden furniture.", "Büyükbabam eski moda ahşap mobilyaları tercih ediyor."),
        ("Some people think writing letters is old-fashioned now.", "Bazı insanlar mektup yazmanın artık eski moda olduğunu düşünüyor."),
    ],
    "organizer": [
        ("The event organizer welcomed all the guests warmly.", "Etkinlik organizatörü tüm konukları sıcak bir şekilde karşıladı."),
        ("She is a great organizer who plans every detail.", "Her ayrıntıyı planlayan harika bir organizatördür."),
    ],
    "downwards": [
        ("The path goes downwards toward the small valley.", "Patika küçük vadiye doğru aşağı iner."),
        ("Prices have moved downwards over the last few months.", "Fiyatlar son birkaç ayda aşağı yönlü hareket etti."),
    ],
    "upwards": [
        ("She looked upwards at the bright stars in the sky.", "Gökyüzündeki parlak yıldızlara doğru yukarı baktı."),
        ("The warm air rises upwards very quickly.", "Sıcak hava çok hızlı bir şekilde yukarı yükselir."),
    ],
    "well-known": [
        ("This city is well-known for its historic bridges.", "Bu şehir tarihi köprüleriyle tanınır."),
        ("She is a well-known author of children's books.", "O, çocuk kitaplarının tanınmış bir yazarıdır."),
    ],
    "full-time": [
        ("He started a full-time job at the hospital.", "Hastanede tam zamanlı bir işe başladı."),
        ("Being a full-time student requires good time management.", "Tam zamanlı öğrenci olmak iyi zaman yönetimi gerektirir."),
    ],
    "part-time": [
        ("She works part-time at a local bookstore.", "Yerel bir kitapçıda yarı zamanlı çalışıyor."),
        ("Many university students look for part-time jobs.", "Birçok üniversite öğrencisi yarı zamanlı iş arar."),
    ],
    "long-term": [
        ("Regular exercise brings many long-term health benefits.", "Düzenli egzersiz birçok uzun vadeli sağlık faydası sağlar."),
        ("We need a clear long-term plan for the project.", "Proje için net bir uzun vadeli plana ihtiyacımız var."),
    ],
    "short-term": [
        ("This is only a short-term solution to the problem.", "Bu, soruna yalnızca kısa vadeli bir çözümdür."),
        ("They signed a short-term contract for six months.", "Altı aylık kısa vadeli bir sözleşme imzaladılar."),
    ],
    "make-up": [
        ("She rarely wears heavy make-up to work.", "İşe giderken nadiren ağır makyaj yapar."),
        ("The actor spent an hour in the make-up room.", "Oyuncu makyaj odasında bir saat geçirdi."),
    ],
    "e-book": [
        ("I prefer reading an e-book when I travel.", "Seyahat ederken e-kitap okumayı tercih ediyorum."),
        ("You can download this e-book for free online.", "Bu e-kitabı internetten ücretsiz indirebilirsiniz."),
    ],
    "check-in": [
        ("Please arrive at the check-in desk two hours early.", "Lütfen check-in kontuarına iki saat erken gelin."),
        ("Online check-in saves a lot of time at the airport.", "Çevrimiçi check-in havaalanında çok zaman kazandırır."),
    ],
}


def gt_batch(texts: list[str]) -> list[str]:
    """Translate a batch of short lines EN->TR using Google Translate endpoint."""
    joined = "\n".join(texts)
    q = urllib.parse.quote(joined)
    url = f"https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=tr&dt=t&q={q}"
    for attempt in range(4):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=15) as r:
                data = json.loads(r.read().decode("utf-8"))
            full = "".join(seg[0] for seg in data[0] if seg and seg[0])
            lines = [ln.strip() for ln in full.split("\n")]
            if len(lines) == len(texts):
                return lines
            # Fallback: translate individually if newline count mismatched
            break
        except Exception:
            time.sleep(0.5 * (attempt + 1))

    # Individual fallback
    out = []
    for t in texts:
        out.append(gt_single(t))
    return out


def gt_single(text: str) -> str:
    q = urllib.parse.quote(text)
    url = f"https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=tr&dt=t&q={q}"
    for attempt in range(3):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=10) as r:
                data = json.loads(r.read().decode("utf-8"))
            return "".join(seg[0] for seg in data[0] if seg and seg[0]).strip()
        except Exception:
            time.sleep(0.4 * (attempt + 1))
    return text


def gt_dict_single(word: str) -> dict:
    """Fetch bilingual dictionary POS breakdown for a single word."""
    q = urllib.parse.quote(word)
    url = f"https://translate.googleapis.com/translate_a/single?client=gtx&sl=en&tl=tr&dt=t&dt=bd&q={q}"
    for attempt in range(3):
        try:
            req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0"})
            with urllib.request.urlopen(req, timeout=10) as r:
                data = json.loads(r.read().decode("utf-8"))
            primary = "".join(seg[0] for seg in data[0] if seg and seg[0]).strip()
            bd = {}
            if len(data) > 1 and data[1]:
                for item in data[1]:
                    pos_name = (item[0] or "").lower()
                    terms = item[1][:3] if len(item) > 1 and item[1] else []
                    if pos_name and terms:
                        bd[pos_name] = terms
            return {"t": primary, "bd": bd}
        except Exception:
            time.sleep(0.4 * (attempt + 1))
    return {"t": word, "bd": {}}


def pick_pos_translation(entry: dict, bd_info: dict, fallback_tr: str) -> str:
    """Choose best Turkish meaning matching the entry's POS."""
    bd = bd_info.get("bd", {})
    pos = entry["pos"]
    wanted_pos = []
    if "n." in pos:
        wanted_pos.append("noun")
    if "v." in pos:
        wanted_pos.append("verb")
    if "adj." in pos:
        wanted_pos.append("adjective")
    if "adv." in pos:
        wanted_pos.append("adverb")
    if "prep." in pos:
        wanted_pos.append("preposition")
    if "conj." in pos:
        wanted_pos.append("conjunction")
    if "pron." in pos:
        wanted_pos.append("pronoun")

    chosen = []
    for wp in wanted_pos:
        if wp in bd:
            for term in bd[wp][:2]:
                tl = term.strip()
                if tl and tl.lower() not in [c.lower() for c in chosen]:
                    chosen.append(tl)
        if len(chosen) >= 2:
            break
    if chosen:
        return ", ".join(chosen[:2])
    prim = bd_info.get("t") or fallback_tr
    return prim.strip()


def make_generic_sentences(entry: dict) -> list[dict]:
    """Generate 2 clean fallback sentences when Tatoeba has < 2 matches."""
    w = entry["word"].replace("’", "'")
    pos = entry["pos"]
    if "v." in pos and "n." not in pos:
        s1 = f"We need to {w} carefully before making a decision."
        s2 = f"Can you explain how to {w} in this situation?"
    elif "adj." in pos and "n." not in pos:
        s1 = f"That was a very {w} idea for the whole team."
        s2 = f"Everything seemed quite {w} when we arrived there."
    elif "adv." in pos:
        s1 = f"She explained the main point {w} during the meeting."
        s2 = f"The new plan worked {w} for everyone involved."
    else:
        s1 = f"We talked about the {w} during our English class."
        s2 = f"This {w} is very important for our daily work."
    return [{"en": s1, "tr": gt_single(s1)}, {"en": s2, "tr": gt_single(s2)}]


def main():
    entries = json.loads(RAW_WORDS.read_text(encoding="utf-8"))
    matched = json.loads(MATCHED_SENTENCES.read_text(encoding="utf-8"))

    tr_cache = json.loads(CACHE_PATH.read_text(encoding="utf-8")) if CACHE_PATH.exists() else {}
    bd_cache = json.loads(BD_CACHE_PATH.read_text(encoding="utf-8")) if BD_CACHE_PATH.exists() else {}

    # 1. Ensure every entry has 2 sentences
    filled_count = 0
    for e in entries:
        sid = str(e["id"])
        sents = matched.get(sid, [])
        key = e["word"].lower().strip()
        if len(sents) < 2 and key in FALLBACK_SENTENCES:
            for en, tr in FALLBACK_SENTENCES[key]:
                if len(sents) < 2 and not any(x["en"] == en for x in sents):
                    sents.append({"en": en, "tr": tr})
        if len(sents) < 2:
            gen = make_generic_sentences(e)
            for item in gen:
                if len(sents) < 2:
                    sents.append(item)
            filled_count += 1
        matched[sid] = sents[:2]
    print(f"All 3308 entries now have 2 sentences (generated fallback for {filled_count} entries).")

    # 2. Collect all unique words to translate:
    #    - Oxford headwords (excluding curated)
    #    - Every unique lowercase word token across all 6,616 sentences
    sentence_tokens = set()
    for e in entries:
        for s in matched[str(e["id"])]:
            for tok in WORD_RE.findall(s["en"].replace("’", "'")):
                tl = tok.lower()
                if tl not in CURATED_GLOSS:
                    sentence_tokens.add(tl)

    headwords_needed = set()
    for e in entries:
        if (e["raw"], e["pos"]) in SPECIAL_HEADWORD_TR:
            continue
        w = e["word"].replace("’", "'").lower().strip()
        if w not in CURATED_GLOSS:
            headwords_needed.add(w)

    all_to_translate = sorted((sentence_tokens | headwords_needed) - set(tr_cache.keys()))
    print(f"Total unique words to batch-translate: {len(all_to_translate)} (cached: {len(tr_cache)})")

    # Batch translate in chunks of 45 with 8 threads
    if all_to_translate:
        chunks = [all_to_translate[i : i + 45] for i in range(0, len(all_to_translate), 45)]
        done = 0
        with concurrent.futures.ThreadPoolExecutor(max_workers=8) as ex:
            futs = {ex.submit(gt_batch, ch): ch for ch in chunks}
            for fut in concurrent.futures.as_completed(futs):
                ch = futs[fut]
                res = fut.result()
                for src, dst in zip(ch, res):
                    tr_cache[src] = dst
                done += len(ch)
                if done % 900 < 45 or done == len(all_to_translate):
                    print(f"  Batch translated {done}/{len(all_to_translate)}...")
                    CACHE_PATH.write_text(json.dumps(tr_cache, ensure_ascii=False), encoding="utf-8")
        CACHE_PATH.write_text(json.dumps(tr_cache, ensure_ascii=False), encoding="utf-8")

    # 3. For Oxford headwords that appear multiple times with different POS or returned untranslated,
    #    fetch POS-specific bilingual dictionary entries!
    word_counts = {}
    for e in entries:
        w = e["word"].replace("’", "'").lower().strip()
        word_counts[w] = word_counts.get(w, 0) + 1

    bd_needed = []
    for e in entries:
        if (e["raw"], e["pos"]) in SPECIAL_HEADWORD_TR:
            continue
        w = e["word"].replace("’", "'").lower().strip()
        if w in CURATED_GLOSS:
            continue
        tr_val = tr_cache.get(w, "")
        # Fetch rich POS-aware dictionary for polysemous words, A1/A2 words, or untranslated matches
        if w not in bd_cache and (word_counts[w] > 1 or e["level"] in ("A1", "A2") or tr_val.lower() == w):
            bd_needed.append(w)
    bd_needed = sorted(set(bd_needed))
    print(f"Fetching POS-aware dictionary for {len(bd_needed)} key headwords (cached: {len(bd_cache)})...")

    if bd_needed:
        done = 0
        with concurrent.futures.ThreadPoolExecutor(max_workers=10) as ex:
            futs = {ex.submit(gt_dict_single, w): w for w in bd_needed}
            for fut in concurrent.futures.as_completed(futs):
                w = futs[fut]
                bd_cache[w] = fut.result()
                done += 1
                if done % 300 == 0 or done == len(bd_needed):
                    print(f"  POS dictionary {done}/{len(bd_needed)}...")
                    BD_CACHE_PATH.write_text(json.dumps(bd_cache, ensure_ascii=False), encoding="utf-8")
        BD_CACHE_PATH.write_text(json.dumps(bd_cache, ensure_ascii=False), encoding="utf-8")

    # 4. Assemble final compact dataset
    final_words = []
    word_dict = dict(CURATED_GLOSS)

    # Populate word_dict with all sentence tokens
    for tok in sorted(sentence_tokens):
        if tok in bd_cache and bd_cache[tok].get("t"):
            word_dict[tok] = bd_cache[tok]["t"].lower() if bd_cache[tok]["t"].isupper() else bd_cache[tok]["t"]
        else:
            val = tr_cache.get(tok, tok)
            word_dict[tok] = val

    for e in entries:
        raw_key = (e["raw"], e["pos"])
        w_low = e["word"].replace("’", "'").lower().strip()
        if raw_key in SPECIAL_HEADWORD_TR:
            tr_text, hint_tr = SPECIAL_HEADWORD_TR[raw_key]
        elif w_low in CURATED_GLOSS and word_counts[w_low] == 1:
            tr_text = CURATED_GLOSS[w_low]
            hint_tr = e["hint"]
        elif w_low in bd_cache:
            tr_text = pick_pos_translation(e, bd_cache[w_low], tr_cache.get(w_low, w_low))
            hint_tr = e["hint"]
        else:
            tr_text = tr_cache.get(w_low, w_low)
            hint_tr = e["hint"]

        # Clean casing (lowercase unless proper noun like Monday, April, English, Internet)
        if not e["word"][0].isupper() and tr_text and len(tr_text) > 1 and tr_text[0].isupper() and not tr_text.isupper():
            tr_text = tr_text[0].lower() + tr_text[1:]

        # Also ensure headword itself is in word_dict (only if not already curated)
        if w_low not in CURATED_GLOSS and " " not in w_low and "," not in w_low:
            if w_low not in word_dict or word_dict[w_low].lower() == w_low:
                word_dict[w_low] = tr_text

        sents = [[s["en"], s["tr"]] for s in matched[str(e["id"])]]
        rec = {
            "id": e["id"],
            "l": e["level"],
            "w": e["word"].replace("’", "'"),
            "p": e["posTr"],
            "t": tr_text,
            "s": sents,
        }
        if hint_tr:
            rec["h"] = hint_tr
        final_words.append(rec)

    # Prune word_dict to ONLY tokens that actually appear in the 6,616 sentences (+ headwords) to keep bundle slim!
    used_tokens = set()
    for rec in final_words:
        for en, _ in rec["s"]:
            for tok in WORD_RE.findall(en.replace("’", "'")):
                used_tokens.add(tok.lower())
    pruned_dict = {k: v for k, v in sorted(word_dict.items()) if k in used_tokens}

    payload = {
        "meta": {
            "total": len(final_words),
            "levels": {
                lv: sum(1 for r in final_words if r["l"] == lv)
                for lv in ("A1", "A2", "B1", "B2")
            },
            "dictSize": len(pruned_dict),
        },
        "words": final_words,
        "dict": pruned_dict,
    }
    OUT_DATASET.write_text(json.dumps(payload, ensure_ascii=False, separators=(",", ":")), encoding="utf-8")
    size_kb = OUT_DATASET.stat().st_size / 1024
    print(f"Saved {OUT_DATASET} ({size_kb:.1f} KB) | words={len(final_words)} | dict={len(pruned_dict)}")
    print("First 10 A1 words:")
    for r in final_words[:10]:
        print(f"  [{r['id']}] {r['w']} ({r['p']}) -> {r['t']} | {r['s'][0][0]} => {r['s'][0][1]}")


if __name__ == "__main__":
    main()
