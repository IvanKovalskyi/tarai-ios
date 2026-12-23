# TAROSHI for Android

The same app as `ios/`, written natively in Kotlin and Jetpack Compose (Android 8.0+). Uses the same Supabase function, so both apps get the same readings.

## Run it

Open the `android/` folder in Android Studio and press Run, or:

```bash
cd android
./gradlew :app:installDebug      # to a connected phone or emulator
./gradlew :app:assembleRelease   # small, fast APK in app/build/outputs/apk/release
```

With no configuration the app runs in **demo mode**: readings are composed from the bundled card meanings and purchases are simulated.

To connect the real backend, copy `config.example.properties` to `config.properties` (git-ignored) and fill in the keys. `READING_FUNCTION_URL` and `SUPABASE_ANON_KEY` are the same as in `ios/Tarai/Config.plist`.

For Google Play, create `keystore.properties` (git-ignored) with `storeFile`, `storePassword`, `keyAlias` and `keyPassword`. Without it the release build is signed with the debug key and can only be installed by hand.

## Shared with iOS

The deck, spreads, card scans and sounds exist once, in `ios/Tarai`. The `sharedAssets` Gradle task copies them into the APK. Strings live in `app/src/main/res/values` (English) and `values-uk` (Ukrainian); add both. The legal texts in `app/src/main/assets/legal` differ from iOS where they name the store.

## Layout

```
app/src/main/java/com/ivankovalskyi/tarai/
  app/       entry point, navigation, config
  domain/    cards, spreads, deck, card of the day
  data/      app state (SharedPreferences), history (Room)
  service/   interpretation, purchases, sound, reminder
  ui/        theme, card, controls, transitions
  feature/   one folder per screen
```

Unit tests: `./gradlew :app:testDebugUnitTest`.
