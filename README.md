# SmoothKeys

iOS-style na Android keyboard. Native Kotlin, Canvas ang gumuguhit ng keys (walang XML layouts), kaya magaan at smooth.

## Features
- Glass na keys: gradient, highlight at manipis na gilid, may anino sa ilalim, light at dark mode (sumusunod sa phone)
- Popup bubble kapag pumipindot ng letra, may fade-out
- Multi-touch: puwedeng mabilis mag-type gamit ang dalawang hinlalaki
- Commit sa pag-release ng daliri, puwede kang mag-slide papunta sa katabing key
- Shift: isang tap = isang capital, double tap = caps lock, auto-capital sa simula ng sentence
- Backspace na may hold-to-repeat na bumibilis
- 123 / #+= layers, globe key para magpalit ng keyboard
- Emoji panel (8 categories, i-swipe pakaliwa/pakanan) at globe key para magpalit ng keyboard
- Return key: nakatago by default. I-on sa app settings kung kailangan (search, go, send, atbp.)
- Auto-correct (English + Tagalog, offline): itatama ang maling spelling pagpindot ng space o bantas. Pindutin ang backspace agad para ibalik ang orihinal, at hindi na niya itatama ulit ang salitang yun. I-off sa app settings.
- Auto-capital: naka-off by default, i-on sa app settings
- Kulay: Dark glass (gray), Light, o sundin ang phone
- Long-press sa letra para sa ñ at accents (é, ü, ₱ sa $, atbp.)
- Space bar trackpad: pindutin nang matagal at i-slide para igalaw ang cursor
- Globe (keyboard switch) nasa kanan ng space bar
- Background: Black gray, Light, Liquid color; taas ng keyboard (maliit, normal, malaki); key sound
- Haptic vibration (puwedeng i-off sa app)
- Walang auto-space. Isang space lang ang nilalagay kapag pinindot mo ang space bar.

## Paano makuha ang APK (walang Android Studio)
1. Gumawa ng bagong repo sa GitHub (private ok lang).
2. I-upload ang **lahat** ng laman ng folder na ito, kasama ang `.github` folder.
3. Pumunta sa tab na **Actions**, buksan ang **Build APK**, tapos **Run workflow**.
4. Pag green na, i-click ang run at i-download ang **SmoothKeys-debug-apk** sa ilalim ng Artifacts. I-unzip, nandun ang `app-debug.apk`.
5. I-install sa phone.

## Paano gamitin
1. Buksan ang SmoothKeys app.
2. Pindutin ang **1. I-enable** at i-on ang SmoothKeys.
3. Pindutin ang **2. Piliin bilang active keyboard**.
4. Mag-test sa text box sa baba.

## Paano baguhin ang itsura
Lahat ng sukat at kulay ay nasa `KeyboardView.kt`:
- Taas at gaps: constants sa taas ng file (`ROW_H`, `V_GAP`, `H_GAP`, `KEY_RADIUS`)
- Kulay: function na `refreshTheme()`
- Layout ng keys: `buildLetters()`, `buildNumbers()`, `buildSymbols()`

## Hindi pa kasama
- Suggestion bar
- Long-press accents (é, ñ, etc.)
