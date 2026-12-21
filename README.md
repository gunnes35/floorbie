# Floorbie

Herkesin kolayca kat planı çizebileceği bir uygulama: ev, karavan, konteynır ev, tiny house…
*A floor plan maker anyone can use: houses, caravans, container homes, tiny houses…*

- **Uygulamayı aç / Open the app:** https://gunnes35.github.io/floorbie/
- **Gizlilik politikası / Privacy policy:** https://gunnes35.github.io/floorbie/privacy.html

## Özellikler / Features
- Sürükleyerek oda ve duvar çizme, kapı, pencere ve eşya ekleme
  *Drag to draw rooms and walls, add doors, windows and furniture*
- Kat ve bodrum katları ayrı ayrı tasarlama
  *Design each floor and basement separately*
- m² hedefi, zemin ve duvar malzemeleri, malzeme listesi
  *Area target, floor and wall materials, material list*
- Metre veya feet/inç, Türkçe veya İngilizce
  *Metres or feet/inches, Turkish or English*
- PNG resim, PDF çıktı (A4/A3, 1:50 · 1:100 · 1:200) ve proje dosyası
  *PNG image, printable PDF (A4/A3, 1:50 · 1:100 · 1:200) and project file*
- Çizimler yalnızca cihazda saklanır, hiçbir veri toplanmaz
  *Drawings stay on your device; no data is collected*

## Dosyalar / Files
- `index.html` – uygulamanın tamamı / the whole app
- `privacy.html` – gizlilik politikası / privacy policy
- `manifest.json`, `sw.js` – PWA ayarları ve internetsiz çalışma / PWA manifest and offline support
- `icons/`, `screenshots/` – uygulama simgeleri ve mağaza görselleri / app icons and store screenshots
- `fonts/` – Schibsted Grotesk yazı tipi (SIL Open Font License, bkz. `fonts/LICENSE`)

> `index.html` değiştiğinde `sw.js` içindeki `VERSION` değerini artırın (ör. `floorbie-v2`), telefonlar yeni sürümü böyle alır.
> *When `index.html` changes, bump `VERSION` in `sw.js` (e.g. `floorbie-v2`) so phones pick up the new version.*
