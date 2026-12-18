import XCTest
@testable import Tarai

final class CardOfTheDayTests: XCTestCase {
    private var calendar: Calendar = {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = TimeZone(secondsFromGMT: 2 * 3600)!
        return calendar
    }()

    private func date(_ day: Int, hour: Int) -> Date {
        calendar.date(from: DateComponents(year: 2026, month: 12, day: day, hour: hour))!
    }

    func testSameDayGivesSameCard() {
        let picker = CardOfTheDay(deck: .bundled, installID: "install-a", calendar: calendar)
        XCTAssertEqual(picker.draw(on: date(19, hour: 0)), picker.draw(on: date(19, hour: 23)))
    }

    func testCardChangesAcrossDays() {
        let picker = CardOfTheDay(deck: .bundled, installID: "install-a", calendar: calendar)
        let week = (1...14).map { picker.draw(on: date($0, hour: 12)).cardID }
        XCTAssertGreaterThan(Set(week).count, 7, "Two weeks should not repeat the same few cards")
    }

    func testDifferentInstallsGetDifferentCards() {
        let ids = (0..<20).map { CardOfTheDay(deck: .bundled, installID: "install-\($0)", calendar: calendar).draw(on: date(19, hour: 9)).cardID }
        XCTAssertGreaterThan(Set(ids).count, 5)
    }

    func testStableHashIsStable() {
        XCTAssertEqual(stableHash("tarai"), stableHash("tarai"))
        XCTAssertNotEqual(stableHash("tarai"), stableHash("taraj"))
    }
}
