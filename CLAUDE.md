# Tarai

Native iOS tarot app (SwiftUI, iOS 17+). See README.md for layout and DECISIONS.md for decisions.

- Build: `cd ios && xcodebuild -project Tarai.xcodeproj -scheme Tarai -destination 'platform=iOS Simulator,name=<device>' build`
- Test: same with `test`. UI tests run the main flow in demo mode (no Config.plist).
- Xcode groups are folder-synchronized: add files by creating them in the folder, don't edit project.pbxproj for that.
- Card meanings: edit content/*.py, then `python3 content/build_content.py`.
- Never commit ios/Tarai/Config.plist or any key.
- User-facing strings are English keys with Ukrainian in ios/Tarai/Resources/Localizable.xcstrings; add both.
- Product decisions are settled; don't change them while fixing bugs.
