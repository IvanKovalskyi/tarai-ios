# Tarai

A native tarot app with AI readings for iOS and Android. Ask a question, pick a spread, turn the cards over one by one and get a reading of the whole spread written by Claude, streamed in as you watch.

Built with SwiftUI (iOS 17+), SwiftData, RevenueCat and a single Supabase Edge Function. The Android app is Kotlin and Jetpack Compose, see [android/README.md](android/README.md).

## Features

- **Card of the day**: one free card per day, same card all day, optional morning reminder (local notification).
- **Spreads**: three cards, five cards and the Celtic Cross, each with named positions.
- **The ritual**: shuffle animation, cards dealt face down, tap to flip each one in 3D with haptics. Every card can land upright or reversed (15% chance of reversed).
- **AI reading**: the request starts while you're still turning cards, so the text is usually ready when the last card flips. It streams word by word.
- **Subscription**: first reading free, then one subscription (monthly or yearly) with a fair-use limit of 10 readings a day.
- **Private history**: readings are stored only on the device with SwiftData. The server keeps nothing but an anonymous usage counter.
- **Ukrainian and English**: UI follows the system language; the AI answers in the language of the question.

## Architecture

```
iPhone app (SwiftUI)            Supabase Edge Function            Claude API
 ├─ Deck + meanings (JSON)  ──▶  checks subscription (RevenueCat) ──▶ claude-haiku-5-5
 ├─ History (SwiftData)     ◀──  checks daily limit (Postgres)    ◀── streamed text
 └─ RevenueCat SDK               streams SSE back, stores nothing
```

```
ios/
  Tarai/            app sources (folder-synced Xcode groups)
    App/            entry point, config
    Domain/         cards, spreads, deck, card of the day
    Features/       one folder per screen
    Services/       interpretation, purchases, app state, sound, notifications
    Persistence/    SwiftData model
    Resources/      deck.json, spreads.json, string catalog
  TaraiTests/       unit tests
  TaraiUITests/     UI test of the main flow
android/            the same app in Kotlin + Jetpack Compose, see android/README.md
backend/supabase/   edge function + migration
content/            source of the card meanings (generates deck.json)
docs/               privacy policy and terms (GitHub Pages)
```

## Run it

1. Open `ios/Tarai.xcodeproj` in Xcode 16 or newer.
2. Pick an iPhone simulator and press Run.

With no configuration the app runs in **demo mode**: readings are composed from the bundled card meanings and purchases are simulated, so every screen works offline.

To connect the real backend, copy `ios/Config.example.plist` to `ios/Tarai/Config.plist` (git-ignored) and fill in the keys. See [backend/README.md](backend/README.md).

### On your iPhone

Connect the phone, select it as the run destination, choose your Personal Team under Signing & Capabilities, and enable Developer Mode on the phone when asked.

## Tests

```bash
cd ios
xcodebuild test -project Tarai.xcodeproj -scheme Tarai \
  -destination 'platform=iOS Simulator,name=iPhone 16'
```

Backend prompt tests: `cd backend/supabase/functions/reading && deno test`.

## Content

Card meanings live in `content/majors.py` and `content/minors.py`. After editing, run `python3 content/build_content.py` to regenerate `ios/Tarai/Resources/deck.json`.

Card images: the Rider-Waite-Smith deck (1909, illustrated by Pamela Colman Smith), public domain. Scans via [metabismuth/tarot-json](https://github.com/metabismuth/tarot-json).

## Decisions

Product and technical decisions made along the way are listed in [DECISIONS.md](DECISIONS.md).
