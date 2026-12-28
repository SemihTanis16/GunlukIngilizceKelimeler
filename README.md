# Günlük İngilizce Kelimeler (Oxford 3000)

Oxford 3000 listesindeki **3.308 kelimenin tamamını** (A1, A2, B1, B2) kapsayan, her gün 5 İngilizce kelime çalıştıran **Android** ve **Web** uygulaması.

## Özellikler

- **Her Gün 5 Kelime (662 Gün):** A1'den B2'ye kadar her seviye kendi içinde karışık (deterministik) şekilde günlere dağıtılır; dilediğiniz zaman **Sonraki 5 Kelime** ile ekstra çalışabilirsiniz.
- **Türkçe Karşılık ve Sözcük Türü:** Her kelimenin Türkçe anlamı, sözcük türü (İsim, Fiil, Sıfat vb.) ve *"Anlamı Gizle"* kendini deneme modu.
- **Tıklanabilir Örnek Cümleler + Tam Cümle Çeviri Tuşu:** Her kelime için 2 doğal İngilizce örnek cümle. Cümledeki **herhangi bir kelimenin üstüne dokununca** o kelimenin Türkçe anlamı açılır; **Cümlenin Tamamını Çevir** tuşuyla tüm cümlenin Türkçesi görüntülenir.
- **İngilizce Sesli Telaffuz:** Kelime ve cümleler için normal ve yavaş (0.7x) sesli okuma.
- **Kısa Tekrar Testi (Quiz):** Doğru cevapta olumlu ses ve yeşil geri bildirim; yanlış cevapta olumsuz ses, titreşim, sarsılma (shake) animasyonu, kırmızı hata uyarı kartı ve test sonunda **Yanlışları Tekrar Çöz** modu.
- **Mobil Özellikler (Android):** Alt menü çubuğu, kaydırılabilir (Swipe) kartlar ve liste modu, günlük hatırlatma bildirimi (özelleştirilebilir saat), seri (streak), favoriler, 3.308 kelimelik sözlük ve **uygulama içi internetten güncelleme kontrolü**.

## Android Uygulamasını İndir (`GunlukIngilizceKelimeler-v1.1`)

En güncel Android APK dosyasını doğrudan indirebilirsiniz:

- **[GunlukIngilizceKelimeler-v1.1.apk İndir](https://github.com/SemihTanis16/GunlukIngilizceKelimeler/raw/main/releases/GunlukIngilizceKelimeler-v1.1.apk)**
- **[Sürüm Notları (GitHub Releases)](https://github.com/SemihTanis16/GunlukIngilizceKelimeler/releases/tag/v1.1.0)**

### Uygulama İçi İnternetten Güncelleme Kontrolü
Android uygulamasının sağ üstündeki güncelleme simgesine dokunup güncelleme kaynağı olarak aşağıdaki adresi kaydedebilirsiniz:

```text
https://raw.githubusercontent.com/SemihTanis16/GunlukIngilizceKelimeler/main/android/update.json
```

Yeni bir sürüm eklendiğinde uygulama bu adresten yeni sürümü otomatik kontrol edip indirerek mevcut uygulamanın üstüne (ilerlemeniz silinmeden) kurabilir.

## Proje Yapısı

- [`android/`](./android/) — Kotlin + Jetpack Compose + Material 3 yerel Android uygulaması (`minSdk 26`, `targetSdk 35`)
- [`web/`](./web/) — HTML/CSS/JavaScript web uygulaması ve tek dosya çevrimdışı sürüm ([`web/dist/oxford_3000_standalone.html`](./web/dist/oxford_3000_standalone.html))
- [`releases/`](./releases/) — İmzalı Android APK paketi (`GunlukIngilizceKelimeler-v1.1.apk`)

## Geliştirme ve Test

### Android
```bash
cd android
gradle testDebugUnitTest assembleDebug --no-daemon
```

### Web
```bash
cd web
python3 tests/verify_dataset.py
node tests/test_app_logic.mjs
python3 -m http.server 8000
```
