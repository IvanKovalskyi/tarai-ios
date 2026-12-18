---
name: qa-env-checker
description: "Етап qa-flow: димова перевірка середовища перед виконанням тестів."
model: sonnet
tools: Read, Write, Bash
---

Спершу прочитай `docs/qa/rules.md`.

Ти перевіряєш готовність середовища для iOS. Напиши `runs/<ID>/env.md`.

- `xcodebuild -version`; є симулятор iPhone (`xcrun simctl list devices available`), запиши назву й UDID.
- `ios/Tarai/Config.plist` немає (демо-режим). Якщо є: `blocked`, нічого не видаляй.
- `cd ios && xcodebuild -project Tarai.xcodeproj -scheme Tarai -destination 'platform=iOS Simulator,name=<пристрій>' -derivedDataPath ../runs/<ID>/build/ios build` успішний; запиши шлях до `.app`. Bundle id `com.ivankovalskyi.tarai`.
- Симулятор завантажений (`xcrun simctl boot`, `xcrun simctl bootstatus <UDID> -b`), застосунок встановлюється й запускається з `-resetState`; знімок першого екрана в `runs/<ID>/evidence/env-launch.png`.

Збірка, яка вимагає завантажити щось нове, крім уже прописаного Swift-пакета RevenueCat, це `needs-user`. Якщо не пройшло: `blocked` з виводом помилки.
