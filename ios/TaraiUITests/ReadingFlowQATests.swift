import XCTest

/// QA automation for TASK-001 (TC-012, 018, 021, 030, 034, 040, 048, 054).
/// Every test prepares its own state: `-resetState` plus a forced language.
/// History (SwiftData) is not reset, so tests find their own entries by a unique question.
final class ReadingFlowQATests: XCTestCase {
    override func setUp() {
        continueAfterFailure = false
    }

    // MARK: - Helpers

    private func launch(language: String = "en", reset: Bool = true) -> XCUIApplication {
        let app = XCUIApplication()
        var args = ["-demoMode", "-muteSounds"]
        if reset { args.append("-resetState") }
        let locale = language == "uk" ? "uk_UA" : "en_US"
        args += ["-AppleLanguages", "(\(language))", "-AppleLocale", locale]
        app.launchArguments = args
        app.launch()
        return app
    }

    private func faceDownCards(_ app: XCUIApplication) -> XCUIElementQuery {
        app.buttons.matching(NSPredicate(format: "label ENDSWITH %@ OR label ENDSWITH %@", "Face-down card", "Карта сорочкою догори"))
    }

    private struct OpenedCard {
        let position: String
        let name: String
    }

    private struct TextItem {
        let label: String
        let frame: CGRect
    }

    private func screenTexts(_ app: XCUIApplication) -> [TextItem] {
        guard let snapshot = try? app.snapshot() else { return [] }
        var items = [TextItem]()
        func walk(_ node: XCUIElementSnapshot) {
            if node.elementType == .staticText { items.append(TextItem(label: node.label, frame: node.frame)) }
            node.children.forEach { walk($0) }
        }
        walk(snapshot)
        return items
    }

    private func position(of faceDownLabel: String) -> String {
        faceDownLabel.components(separatedBy: ", ").first ?? faceDownLabel
    }

    private func waitUntil(timeout: TimeInterval = 10, _ condition: () -> Bool) -> Bool {
        let deadline = Date().addingTimeInterval(timeout)
        while Date() < deadline {
            if condition() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.25))
        }
        return condition()
    }

    private func passOnboarding(_ app: XCUIApplication) {
        XCTAssertTrue(app.buttons["Continue"].waitForExistence(timeout: 10))
        app.buttons["Continue"].tap()
        app.buttons["Continue"].tap()
        app.buttons["Make my first reading"].tap()
        XCTAssertTrue(app.buttons["Make a reading"].waitForExistence(timeout: 10))
    }

    private func typeQuestion(_ app: XCUIApplication, _ text: String) {
        let field = app.textFields.firstMatch
        XCTAssertTrue(field.waitForExistence(timeout: 5))
        field.tap()
        field.typeText(text)
    }

    private func selectSpread(_ app: XCUIApplication, _ name: String) {
        let option = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", name)).firstMatch
        XCTAssertTrue(option.waitForExistence(timeout: 5), "Spread option \(name) not found")
        option.tap()
    }

    /// Taps "Make a reading" and waits for the dealt face-down cards.
    @discardableResult
    private func deal(_ app: XCUIApplication, expectedCards: Int) -> [String] {
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(faceDownCards(app).firstMatch.waitForExistence(timeout: 10), "Cards were not dealt")
        XCTAssertTrue(waitUntil { self.faceDownCards(app).count == expectedCards })
        return (0..<faceDownCards(app).count).map { faceDownCards(app).element(boundBy: $0).label }
    }

    /// Turns a face-down card over and returns its position and the revealed card name.
    @discardableResult
    private func flip(_ app: XCUIApplication, label: String) -> OpenedCard {
        let before = faceDownCards(app).count
        let card = faceDownCards(app).matching(NSPredicate(format: "label == %@", label)).firstMatch
        XCTAssertTrue(card.waitForExistence(timeout: 5), "Card \(label) not found")
        card.tap()
        XCTAssertTrue(waitUntil { self.faceDownCards(app).count < before }, "Card \(label) did not turn over")
        let pos = position(of: label)
        let opened = app.buttons.matching(NSPredicate(format: "label BEGINSWITH %@ AND NOT (label ENDSWITH %@) AND NOT (label ENDSWITH %@)", pos + ", ", "Face-down card", "Карта сорочкою догори")).firstMatch
        XCTAssertTrue(opened.waitForExistence(timeout: 5), "Opened card for position \(pos) not found")
        return OpenedCard(position: pos, name: String(opened.label.dropFirst(pos.count + 2)))
    }

    private func flipAll(_ app: XCUIApplication) -> [OpenedCard] {
        var result = [OpenedCard]()
        while faceDownCards(app).count > 0 {
            result.append(flip(app, label: faceDownCards(app).firstMatch.label))
        }
        return result
    }

    /// True when any card row (name text), the "Reading" heading, the demo text or "Done" is on the screen.
    private func interpretationVisible(_ app: XCUIApplication, names: [String] = []) -> Bool {
        if app.staticTexts["Reading"].exists || app.buttons["Done"].exists { return true }
        let texts = screenTexts(app)
        return texts.contains { $0.label.hasPrefix("Demo mode") || $0.label.hasPrefix("Демо-режим") || names.contains($0.label) }
    }

    /// READ-5: one row per card (position, name, meaning) with each position next to its own card.
    private func assertRows(_ app: XCUIApplication, _ cards: [OpenedCard], file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(waitUntil { self.screenTexts(app).contains { $0.label == cards[0].name } }, "Rows did not appear", file: file, line: line)
        let texts = screenTexts(app)
        for card in cards {
            guard let name = texts.first(where: { $0.label == card.name }) else {
                XCTFail("No row for \(card.name)", file: file, line: line); continue
            }
            let hasPosition = texts.contains { $0.label == card.position && abs($0.frame.minX - name.frame.minX) < 1 && name.frame.minY - $0.frame.minY > 0 && name.frame.minY - $0.frame.minY < 40 }
            XCTAssertTrue(hasPosition, "Row of \(card.name) is not under position \(card.position)", file: file, line: line)
            let hasMeaning = texts.contains { abs($0.frame.minX - name.frame.minX) < 1 && $0.frame.minY >= name.frame.maxY - 1 && $0.frame.minY - name.frame.maxY < 20 && !$0.label.isEmpty }
            XCTAssertTrue(hasMeaning, "No meaning under \(card.name)", file: file, line: line)
        }
    }

    private func assertDemoReading(_ app: XCUIApplication, file: StaticString = #filePath, line: UInt = #line) {
        XCTAssertTrue(app.staticTexts["Reading"].waitForExistence(timeout: 15), file: file, line: line)
        let demo = app.staticTexts.matching(NSPredicate(format: "label BEGINSWITH %@", "Demo mode")).firstMatch
        XCTAssertTrue(demo.waitForExistence(timeout: 30), "Interpretation does not start with the demo note", file: file, line: line)
        XCTAssertTrue(app.buttons["Done"].waitForExistence(timeout: 30), file: file, line: line)
    }

    private func finishReading(_ app: XCUIApplication) {
        flipAll(app)
        XCTAssertTrue(app.buttons["Done"].waitForExistence(timeout: 30), "Done not shown")
        app.buttons["Done"].tap()
        XCTAssertTrue(app.buttons["New reading"].waitForExistence(timeout: 10))
    }

    private func startNewReading(_ app: XCUIApplication) {
        app.buttons["New reading"].tap()
        XCTAssertTrue(app.buttons["Make a reading"].waitForExistence(timeout: 5))
    }

    /// Free reading with an optional unique question; lands on the home screen.
    private func useFreeReading(_ app: XCUIApplication, question: String? = nil) {
        passOnboarding(app)
        if let question { typeQuestion(app, question) }
        deal(app, expectedCards: 3)
        finishReading(app)
    }

    /// Opens the paywall via a new reading attempt and subscribes (simulated).
    private func subscribeViaPaywall(_ app: XCUIApplication) {
        startNewReading(app)
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(app.staticTexts["Unlock full readings"].waitForExistence(timeout: 5))
        app.buttons["Subscribe"].tap()
        XCTAssertTrue(faceDownCards(app).firstMatch.waitForExistence(timeout: 10), "Reading did not start after subscribing")
    }

    /// Free reading, then subscription; the reading started by the paywall is finished. Lands on home.
    private func becomeSubscriber(_ app: XCUIApplication) {
        useFreeReading(app)
        subscribeViaPaywall(app)
        finishReading(app)
    }

    private func questionShown(_ app: XCUIApplication, _ question: String) -> Bool {
        app.descendants(matching: .any).matching(NSPredicate(format: "label CONTAINS %@", question)).firstMatch.waitForExistence(timeout: 3)
    }

    private func historyEntries(_ app: XCUIApplication) -> [String] {
        let cells = app.cells
        _ = cells.firstMatch.waitForExistence(timeout: 5)
        return (0..<cells.count).map { index in
            let cell = cells.element(boundBy: index)
            let texts = cell.staticTexts
            return ([cell.label] + (0..<texts.count).map { texts.element(boundBy: $0).label }).joined(separator: "|")
        }
    }

    // MARK: - Tests

    // TC-018: PAY-1, READ-1, READ-3, READ-5..READ-9
    @MainActor
    func test_TC018_firstFreeThreeCardReadingWithQuestionIsSavedToHistory() {
        let question = "What should I know about my new job? \(Int(Date().timeIntervalSince1970))"
        let app = launch()
        passOnboarding(app)
        typeQuestion(app, question)
        let labels = deal(app, expectedCards: 3)

        XCTAssertFalse(app.staticTexts["Unlock full readings"].exists, "Paywall on the first reading")
        XCTAssertEqual(labels.map(position(of:)), ["Past", "Present", "Future"])
        XCTAssertTrue(questionShown(app, question), "Question is not shown")
        XCTAssertFalse(interpretationVisible(app))

        var opened = [flip(app, label: labels[0])]
        assertRows(app, opened)  // READ-5 (19.12): a row as soon as its card is turned
        opened.append(flip(app, label: labels[1]))
        assertRows(app, opened)
        XCTAssertFalse(interpretationVisible(app), "Interpretation before the last card")
        opened.append(flip(app, label: labels[2]))

        assertRows(app, opened)
        assertDemoReading(app)
        XCTAssertTrue(app.staticTexts.matching(NSPredicate(format: "label CONTAINS %@", "Not medical, legal or financial advice")).firstMatch.exists, "Disclaimer missing")
        app.buttons["Done"].tap()

        XCTAssertTrue(app.buttons["History"].waitForExistence(timeout: 10))
        app.buttons["History"].tap()
        _ = app.cells.firstMatch.waitForExistence(timeout: 10)
        XCTAssertTrue(waitUntil { self.historyEntries(app).contains { $0.contains(question) } }, "History entry not found: \(historyEntries(app))")
        let entry = historyEntries(app).first { $0.contains(question) } ?? ""
        XCTAssertTrue(entry.contains("Three Cards"), entry)
    }

    // TC-021: READ-6, READ-5 (n-1 cards open: their rows, but no interpretation)
    @MainActor
    func test_TC021_noInterpretationUntilLastOfFiveCardsIsOpen() {
        let app = launch()
        becomeSubscriber(app)

        startNewReading(app)
        selectSpread(app, "Five Cards")
        let labels = deal(app, expectedCards: 5)
        var opened = [OpenedCard]()
        for label in labels.prefix(4) { opened.append(flip(app, label: label)) }
        Thread.sleep(forTimeInterval: 5)
        assertRows(app, opened)
        XCTAssertFalse(interpretationVisible(app), "Interpretation shown with 4 of 5 cards open")
        opened.append(flip(app, label: labels[4]))
        assertRows(app, opened)
        assertDemoReading(app)
    }

    // TC-054: READ-6, READ-5 (cards opened out of order, each position with its own card)
    @MainActor
    func test_TC054_interpretationAppearsOnlyAfterAllCardsOpenedOutOfOrder() {
        let app = launch()
        becomeSubscriber(app)

        startNewReading(app)
        var labels = deal(app, expectedCards: 3)
        var opened = [OpenedCard]()
        for index in [2, 1] {
            opened.append(flip(app, label: labels[index]))
            Thread.sleep(forTimeInterval: 3)
            assertRows(app, opened)
            XCTAssertFalse(interpretationVisible(app), "Interpretation before all cards are open")
        }
        opened.append(flip(app, label: labels[0]))
        assertRows(app, opened)
        XCTAssertEqual(Set(opened.map(\.position)), ["Past", "Present", "Future"])
        assertDemoReading(app)
        app.buttons["Done"].tap()

        startNewReading(app)
        selectSpread(app, "Five Cards")
        labels = deal(app, expectedCards: 5)
        opened = []
        for index in [4, 0, 3, 1] {
            opened.append(flip(app, label: labels[index]))
            Thread.sleep(forTimeInterval: 2)
            assertRows(app, opened)
            XCTAssertFalse(interpretationVisible(app), "Interpretation before all cards are open")
        }
        opened.append(flip(app, label: labels[2]))
        assertRows(app, opened)
        assertDemoReading(app)
    }

    // TC-030: PAY-2
    @MainActor
    func test_TC030_secondReadingWithoutSubscriptionOpensPaywall() {
        let app = launch()
        useFreeReading(app)
        startNewReading(app)
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(app.staticTexts["Unlock full readings"].waitForExistence(timeout: 5))
        XCTAssertEqual(faceDownCards(app).count, 0, "Cards dealt instead of the paywall")
    }

    // TC-034: PAY-5, NEW-3
    @MainActor
    func test_TC034_afterSimulatedSubscriptionReadingsStartWithoutPaywall() {
        let question = "Should I take the offer? \(Int(Date().timeIntervalSince1970))"
        let app = launch()
        useFreeReading(app)

        startNewReading(app)
        typeQuestion(app, question)
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(app.staticTexts["Unlock full readings"].waitForExistence(timeout: 5))
        let yearly = app.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Yearly")).firstMatch
        XCTAssertTrue(yearly.waitForExistence(timeout: 5))
        XCTAssertTrue(yearly.isSelected, "Yearly plan is not selected by default")
        app.buttons["Subscribe"].tap()
        XCTAssertTrue(faceDownCards(app).firstMatch.waitForExistence(timeout: 10), "Reading did not start right after subscribing")
        XCTAssertTrue(waitUntil { self.faceDownCards(app).count == 3 }, "Expected 3 dealt cards")
        XCTAssertFalse(app.staticTexts["Unlock full readings"].exists)
        XCTAssertTrue(questionShown(app, question), "Question lost after subscribing")
        finishReading(app)

        for _ in 0..<2 {
            startNewReading(app)
            XCTAssertFalse(app.staticTexts["Your first reading is free."].exists)
            deal(app, expectedCards: 3)
            XCTAssertFalse(app.staticTexts["Unlock full readings"].exists)
            finishReading(app)
        }
    }

    // TC-040: HIST-4 (own three entries, found by a unique question stamp)
    @MainActor
    func test_TC040_deletedHistoryEntryStaysDeletedAfterRelaunch() {
        let stamp = Int(Date().timeIntervalSince1970)
        let questions = ["Delete test A \(stamp)", "Delete test B \(stamp)", "Delete test C \(stamp)"]
        let app = launch()
        useFreeReading(app, question: questions[0])
        startNewReading(app)
        typeQuestion(app, questions[1])
        app.buttons["Make a reading"].tap()
        XCTAssertTrue(app.staticTexts["Unlock full readings"].waitForExistence(timeout: 5))
        app.buttons["Subscribe"].tap()
        XCTAssertTrue(faceDownCards(app).firstMatch.waitForExistence(timeout: 10))
        finishReading(app)
        startNewReading(app)
        typeQuestion(app, questions[2])
        deal(app, expectedCards: 3)
        finishReading(app)

        func ownEntries(_ application: XCUIApplication) -> [String] {
            historyEntries(application).filter { $0.contains("\(stamp)") }
        }
        app.buttons["History"].tap()
        XCTAssertTrue(waitUntil { ownEntries(app).count == 3 }, "Expected 3 own entries: \(historyEntries(app))")
        let all = historyEntries(app)
        // Newest first: C, B, A at the top. Delete the second one (B).
        XCTAssertTrue(all[0].contains(questions[2]) && all[1].contains(questions[1]) && all[2].contains(questions[0]), "Unexpected order: \(all.prefix(3))")
        app.cells.element(boundBy: 1).swipeLeft()
        let delete = app.buttons["Delete"]
        XCTAssertTrue(delete.waitForExistence(timeout: 5), "Delete action not shown")
        delete.tap()
        XCTAssertTrue(waitUntil { ownEntries(app).count == 2 }, "B was not removed: \(historyEntries(app))")
        var after = ownEntries(app)
        XCTAssertTrue(after[0].contains(questions[2]) && after[1].contains(questions[0]), "Remaining entries changed: \(after)")

        app.terminate()
        let relaunched = launch(reset: false)
        XCTAssertTrue(relaunched.buttons["History"].waitForExistence(timeout: 10))
        relaunched.buttons["History"].tap()
        XCTAssertTrue(waitUntil { ownEntries(relaunched).count == 2 }, "History differs after relaunch: \(historyEntries(relaunched))")
        after = ownEntries(relaunched)
        XCTAssertTrue(after[0].contains(questions[2]) && after[1].contains(questions[0]))
        XCTAssertFalse(after.contains { $0.contains(questions[1]) })
    }

    // TC-012: DAY-4, NEW-3, PAY-1
    @MainActor
    func test_TC012_openingCardOfTheDayDoesNotSpendFreeReading() {
        let app = launch()
        passOnboarding(app)
        // Back to the home screen without dealing.
        app.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(app.buttons["New reading"].waitForExistence(timeout: 10))

        let dayCard = faceDownCards(app).firstMatch
        XCTAssertTrue(dayCard.waitForExistence(timeout: 5), "Card of the day is not face-down")
        dayCard.tap()
        XCTAssertTrue(waitUntil { self.faceDownCards(app).count == 0 }, "Card of the day did not turn over")

        app.terminate()
        let relaunched = launch(reset: false)
        XCTAssertTrue(relaunched.buttons["New reading"].waitForExistence(timeout: 10))
        startNewReading(relaunched)
        XCTAssertTrue(relaunched.staticTexts["Your first reading is free."].exists)
        relaunched.buttons["Make a reading"].tap()
        XCTAssertFalse(relaunched.staticTexts["Unlock full readings"].waitForExistence(timeout: 3), "Paywall after only opening the card of the day")
        XCTAssertTrue(faceDownCards(relaunched).firstMatch.waitForExistence(timeout: 10))
        XCTAssertEqual(faceDownCards(relaunched).count, 3)
    }

    // TC-048: LANG-2, READ-4 (positions, card names, meanings and the reversed mark in the UI language)
    @MainActor
    func test_TC048_cardAndPositionNamesFollowInterfaceLanguage() {
        let cyrillic = try! NSRegularExpression(pattern: "[\\u0400-\\u04FF]")
        let latin = try! NSRegularExpression(pattern: "[A-Za-z]")
        func matches(_ regex: NSRegularExpression, _ s: String) -> Bool {
            regex.firstMatch(in: s, range: NSRange(s.startIndex..., in: s)) != nil
        }
        func buttonLabels(_ app: XCUIApplication) -> [String] {
            (0..<app.buttons.count).map { app.buttons.element(boundBy: $0).label }
        }

        // English: card of the day, Celtic Cross (retried until a reversed card shows up), history details.
        let en = launch(language: "en")
        passOnboarding(en)
        en.navigationBars.buttons.firstMatch.tap()
        XCTAssertTrue(faceDownCards(en).firstMatch.waitForExistence(timeout: 10), "Card of the day is not face-down")
        faceDownCards(en).firstMatch.tap()
        XCTAssertTrue(waitUntil { self.faceDownCards(en).count == 0 })
        XCTAssertFalse((screenTexts(en).map(\.label) + buttonLabels(en)).contains { matches(cyrillic, $0) }, "Cyrillic on the English home screen")
        startNewReading(en)
        deal(en, expectedCards: 3)
        finishReading(en)
        subscribeViaPaywall(en)
        finishReading(en)

        let enPositions = ["Present", "Challenge", "Foundation", "Recent past", "Crown", "Near future", "Yourself", "Environment", "Hopes and fears", "Outcome"]
        var sawReversed = false
        for attempt in 0..<3 where !sawReversed {
            startNewReading(en)
            selectSpread(en, "Celtic Cross")
            let labels = deal(en, expectedCards: 10)
            XCTAssertEqual(labels.map(position(of:)), enPositions)
            let opened = flipAll(en)
            XCTAssertEqual(opened.count, 10, "attempt \(attempt)")
            assertRows(en, opened)
            XCTAssertTrue(en.buttons["Done"].waitForExistence(timeout: 30))
            let texts = screenTexts(en).map(\.label) + buttonLabels(en)
            XCTAssertFalse(texts.contains { matches(cyrillic, $0) }, "Cyrillic text in the English UI: \(texts.filter { matches(cyrillic, $0) })")
            let reversed = opened.filter { $0.name.hasSuffix(", reversed") }
            if !reversed.isEmpty {
                sawReversed = true
                XCTAssertTrue(reversed.allSatisfy { card in screenTexts(en).contains { $0.label == card.name } }, "Reversed row without the mark")
            }
            en.buttons["Done"].tap()
        }
        XCTAssertTrue(sawReversed, "No reversed card in 3 Celtic Crosses")
        en.buttons["History"].tap()
        XCTAssertTrue(en.cells.firstMatch.waitForExistence(timeout: 10))
        en.cells.firstMatch.tap()
        Thread.sleep(forTimeInterval: 2)
        XCTAssertFalse((screenTexts(en).map(\.label) + buttonLabels(en)).contains { matches(cyrillic, $0) }, "Cyrillic in English history details")
        en.terminate()

        // Ukrainian: same flow; card names, meanings and positions must have no Latin letters.
        let uk = launch(language: "uk")
        XCTAssertTrue(uk.buttons["Далі"].waitForExistence(timeout: 10))
        uk.buttons["Далі"].tap()
        uk.buttons["Далі"].tap()
        uk.buttons["Зробити перший розклад"].tap()
        XCTAssertTrue(uk.buttons["Зробити розклад"].waitForExistence(timeout: 10))
        uk.buttons["Зробити розклад"].tap()
        XCTAssertTrue(faceDownCards(uk).firstMatch.waitForExistence(timeout: 10))
        let ukLabels = (0..<faceDownCards(uk).count).map { faceDownCards(uk).element(boundBy: $0).label }
        XCTAssertEqual(ukLabels.map(position(of:)), ["Минуле", "Теперішнє", "Майбутнє"])
        flipAll(uk)
        XCTAssertTrue(uk.buttons["Готово"].waitForExistence(timeout: 30))
        uk.buttons["Готово"].tap()
        XCTAssertTrue(uk.buttons["Новий розклад"].waitForExistence(timeout: 10))
        uk.buttons["Новий розклад"].tap()
        XCTAssertTrue(uk.buttons["Зробити розклад"].waitForExistence(timeout: 5))
        uk.buttons["Зробити розклад"].tap()
        XCTAssertTrue(uk.staticTexts["Відкрийте повні тлумачення"].waitForExistence(timeout: 5))
        uk.buttons["Оформити підписку"].tap()
        XCTAssertTrue(faceDownCards(uk).firstMatch.waitForExistence(timeout: 10))
        flipAll(uk)
        XCTAssertTrue(uk.buttons["Готово"].waitForExistence(timeout: 30))
        uk.buttons["Готово"].tap()

        var ukReversed = false
        for _ in 0..<3 where !ukReversed {
            XCTAssertTrue(uk.buttons["Новий розклад"].waitForExistence(timeout: 10))
            uk.buttons["Новий розклад"].tap()
            let option = uk.buttons.matching(NSPredicate(format: "label CONTAINS %@", "Кельтський хрест")).firstMatch
            XCTAssertTrue(option.waitForExistence(timeout: 5))
            option.tap()
            uk.buttons["Зробити розклад"].tap()
            XCTAssertTrue(faceDownCards(uk).firstMatch.waitForExistence(timeout: 10))
            XCTAssertTrue(waitUntil { self.faceDownCards(uk).count == 10 })
            let opened = flipAll(uk)
            XCTAssertEqual(opened.count, 10)
            assertRows(uk, opened)
            XCTAssertTrue(uk.buttons["Готово"].waitForExistence(timeout: 30))
            for card in opened {
                XCTAssertFalse(matches(latin, card.position) || matches(latin, card.name), "Latin letters in \(card.position) / \(card.name)")
            }
            // Meanings: every static text in the row column (x of the row names) is Ukrainian.
            let texts = screenTexts(uk)
            if let rowX = texts.first(where: { $0.label == opened[0].name })?.frame.minX {
                let rowTexts = texts.filter { abs($0.frame.minX - rowX) < 1 }.map(\.label)
                XCTAssertFalse(rowTexts.contains { matches(latin, $0) }, "Latin letters in rows: \(rowTexts.filter { matches(latin, $0) })")
            }
            XCTAssertFalse(texts.contains { $0.label == "reversed" || $0.label.hasSuffix(", reversed") }, "English reversed mark in the Ukrainian UI")
            if opened.contains(where: { $0.name.lowercased().contains("перевернута") }) { ukReversed = true }
            uk.buttons["Готово"].tap()
        }
        XCTAssertTrue(ukReversed, "No reversed card (перевернута) in 3 Ukrainian Celtic Crosses")
    }
}
