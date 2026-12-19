import XCTest

/// The main happy path in demo mode (no backend keys): onboarding, free first reading,
/// turning the cards over and getting a reading.
final class FirstReadingUITests: XCTestCase {
    override func setUp() {
        continueAfterFailure = false
    }

    @MainActor
    func testOnboardingLeadsToFreeReading() {
        let app = XCUIApplication()
        app.launchArguments = ["-resetState", "-demoMode", "-muteSounds", "-AppleLanguages", "(en)", "-AppleLocale", "en_US"]
        app.launch()

        app.buttons["Continue"].tap()
        app.buttons["Continue"].tap()
        app.buttons["Make my first reading"].tap()

        let questionField = app.textFields.firstMatch
        XCTAssertTrue(questionField.waitForExistence(timeout: 5))
        questionField.tap()
        questionField.typeText("Should I start the project?")

        app.buttons["Make a reading"].tap()

        let faceDown = app.descendants(matching: .any).matching(NSPredicate(format: "label ENDSWITH %@", "Face-down card"))
        XCTAssertTrue(faceDown.firstMatch.waitForExistence(timeout: 10))
        for _ in 0..<3 {
            let card = faceDown.firstMatch
            if card.exists { card.tap() }
        }

        XCTAssertTrue(app.staticTexts["Reading"].waitForExistence(timeout: 10))
        XCTAssertTrue(app.buttons["Done"].waitForExistence(timeout: 30))
        app.buttons["Done"].tap()

        // The free reading is used, so a second one opens the paywall.
        app.buttons["New reading"].tap()
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(app.staticTexts["Unlock full readings"].waitForExistence(timeout: 5))
    }
}
