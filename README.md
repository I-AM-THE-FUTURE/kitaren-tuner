# <img src="icon.png" alt="Guitar Tuner icon" width="72"> Китарен тунер / Guitar Tuner

Лек офлайн тунер за китара, бас и укулеле с метроном и акорди — ~161 KB, без реклами, без акаунт и без интернет.
Light offline guitar, bass and ukulele tuner with metronome and chords — ~161 KB, no ads, no account, no internet.

Автор / Author: **I-AM-THE-FUTURE**
Лиценз / License: **GNU GPL-3.0-or-later** (виж [LICENSE](LICENSE))

## Ново във версия 2.1 / New in 2.1

- 🖼️ Нова икона на приложението (изображение, предоставено от потребителя): черна кожа, златен безел и монограм със скала −50…+50 цента; същата емблема е и в хедъра на приложението.
  New app icon (image supplied by the user): black leather, gold bezel and monogram with a −50…+50 cents scale; the same emblem appears in the app header.

## Ново във версия 2.0 Студио / New in 2.0 Studio

- 🎛️ Студиен дизайн: графитни слоеве, месингов панел с работещи копчета ВХОД/СИЛА/ТОН (скала 0–10), входен жак, червена пилотна лампа, решетъчен плат с крем кант, шевове и месингови нитове, гриф на китара в центъра.
  Studio design: layered graphite, brass panel with working INPUT/VOLUME/TONE knobs (0–10 scale), input jack, red pilot light, grille cloth with cream piping, stitching and brass rivets, guitar neck/headstock in the centre.
- 🎨 Теми Черно/Крем/Кафяво, златен еквалайзер (160 Hz–6.25 kHz), адаптивна сила на тона, метален превключвател.
  Black/Cream/Brown themes, gold EQ sliders (160 Hz–6.25 kHz), adaptive loudness, metal toggle switch.

## Функции / Features

- 🎯 **Тунер / Tuner** — собствен YIN алгоритъм, визуален екран с графика на тона, мехурче с центове (+2/−15), глава на китара, рисувана в код, странични бутони за струните (D A E / G B E), AUTO/ръчен режим, референтни тонове, A4 калибрация 430–450 Hz.
  Own YIN pitch detection, visual tuner screen with pitch graph, cents bubble, code-drawn guitar headstock, side string buttons, AUTO/manual mode, reference tones, A4 calibration.
- 🆓 **Всичко безплатно / Everything free** — всички настройки, инструменти, игри и упражнения са отключени: без платен план, без реклами, без акаунт. Китара (вкл. 7 струни, Drop C, Open E/A), бас (вкл. 5 струни), укулеле, цигулка, мандолина, хроматичен; своя настройка; режим за лява ръка; упражнения за слух и треньор за смяна на акорди.
  All tunings, instruments, games and exercises are unlocked: no paid plan, no ads, no account. Custom tuning creator, left-handed mode, ear training and chord-change trainer included.
- 🎸 **Настройки / Tunings** — китара: Стандарт, Drop D, Половин тон надолу, DADGAD, Open G, Open D; бас; укулеле; хроматичен режим.
  Guitar: Standard, Drop D, Half-step down, DADGAD, Open G, Open D; bass; ukulele; chromatic mode.
- 🥁 **Метроном / Metronome** — 30–240 BPM, tap tempo, размери 2/4, 3/4, 4/4, 6/8, акцент на първия удар, визуален флаш, таймер за упражнение.
  30–240 BPM, tap tempo, 2/4, 3/4, 4/4, 6/8 time signatures, first-beat accent, visual flash, practice timer.
- 🎼 **Акорди / Chords** — 21 акорда (A–G major/minor/7) с диаграми, рисувани в код, изсвирване на акорд и струни една по една, капо помощник 0–7 с транспониране.
  21 chords (A–G major/minor/7) with code-drawn diagrams, chord and single-string playback, capo helper 0–7 with transposition.
- 🔒 **Поверителност / Privacy** — само разрешение за микрофон, **без INTERNET разрешение**, всичко работи офлайн на телефона.
  Microphone permission only, **no INTERNET permission**, everything runs offline on the phone.
- 🇧🇬 Интерфейс на български / Bulgarian user interface.

## Инсталиране / Install

1. Свали `KitarenTuner.apk` от това хранилище.
   Download `KitarenTuner.apk` from this repository.
2. Отвори файла на телефона и разреши инсталиране от този източник, ако Android попита.
   Open the file on your phone and allow installation from this source if Android asks.
3. При първо пускане разреши достъп до микрофона — нужен е само за тунера.
   On first launch, allow microphone access — it is needed only for the tuner.

Изисквания / Requirements: Android 8.0+ (minSdk 26), targetSdk 35. Размер / Size: ~161 KB.

## Сглобяване от код / Build from source

Нужни са JDK 17+, Android SDK build-tools и platform android-35.
Requires JDK 17+, Android SDK build-tools and the android-35 platform.

```bash
export JAVA_HOME=/path/to/jdk
export ANDROID_SDK=/path/to/android-sdk
./build.sh
```

Скриптът компилира с `javac`, прави dex с `d8`, подравнява със `zipalign` и подписва с debug ключ от `~/.android/debug.keystore` (създай го с `keytool`, ако липсва). Резултатът е `KitarenTuner.apk` в корена на проекта.
The script compiles with `javac`, dexes with `d8`, aligns with `zipalign` and signs with the debug key at `~/.android/debug.keystore` (create it with `keytool` if missing). The result is `KitarenTuner.apk` in the project root.

Тестовете на логиката са в `test/Test.java` — синтетични тонове за YIN, математика за ноти/центове, метроном и акорди.
Logic tests live in `test/Test.java` — synthetic tones for YIN, note/cent math, metronome and chords.

## Честни ограничения / Honest limits

- Точността зависи от микрофона на телефона и шума в стаята; свири близо до телефона в тиха среда.
  Accuracy depends on the phone microphone and room noise; play close to the phone in a quiet place.
- Акордите са основните 21 (A–G major/minor/7), не пълна библиотека с баре варианти.
  Chords cover the basic 21 (A–G major/minor/7), not a full barre-chord library.
- Приложението е тествано със синтетични тонове; поведението с истинска китара се доказва на реален телефон.
  Tested with synthetic tones; real-guitar behavior is proven on a real phone.

## Произход и лиценз / Origin and license

Кодът е изцяло собствен, написан за този проект. Функциите са вдъхновени от идеи на open-source тунери като BP Tuner, FretFree Tuner и OpenTuner — без копиран код от тях.
The code is entirely original, written for this project. Features were inspired by ideas from open-source tuners such as BP Tuner, FretFree Tuner and OpenTuner — no code was copied from them.

Copyright (C) 2026 I-AM-THE-FUTURE

Това приложение е свободен софтуер: можеш да го разпространяваш и/или променяш при условията на GNU General Public License, версия 3 или по-нова, публикувана от Free Software Foundation. Пълният текст е във файла [LICENSE](LICENSE). Приложението се разпространява БЕЗ НИКАКВА ГАРАНЦИЯ.
This app is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. See [LICENSE](LICENSE) for the full text. This app comes with ABSOLUTELY NO WARRANTY.


## Други приложения / More apps
Всички приложения на едно място: [Каталог / Catalogue](https://github.com/I-AM-THE-FUTURE) · [CyberBrowser](https://github.com/I-AM-THE-FUTURE/cyberbrowser) · [Облак / Oblak](https://github.com/I-AM-THE-FUTURE/oblak) · [Шах Wi-Fi / Chess WiFi](https://github.com/I-AM-THE-FUTURE/chess-wifi) · [Измери AR / Izmeri AR](https://github.com/I-AM-THE-FUTURE/izmeri-ar)
