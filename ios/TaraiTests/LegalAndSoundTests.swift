import XCTest
@testable import Tarai

final class LegalAndSoundTests: XCTestCase {
    private let bundle = Bundle(for: PurchaseService.self)

    func testLegalDocumentsAreBundledInBothLanguages() {
        for document in [LegalDocument.privacy, .terms] {
            for language in [AppLanguage.en, .uk] {
                let text = document.text(language: language, bundle: bundle)
                XCTAssertFalse(text.isEmpty, "\(document) \(language) is missing")
                XCTAssertTrue(text.hasPrefix("# "), "\(document) \(language) should start with its title")
            }
        }
        XCTAssertTrue(LegalDocument.privacy.text(language: .uk, bundle: bundle).contains("Політика приватності"))
        XCTAssertTrue(LegalDocument.terms.text(language: .en, bundle: bundle).contains("Terms of use"))
    }

    func testMarkdownBlocks() {
        let blocks = LegalDocumentView.blocks(from: "# Title\n\n_Updated_\n\n## Section\nLine one\nline two\n\nNext")
        XCTAssertEqual(blocks, [
            .title("Title"),
            .paragraph("_Updated_"),
            .heading("Section"),
            .paragraph("Line one line two"),
            .paragraph("Next"),
        ])
    }

    func testLinksStayTappable() {
        let text = LegalDocumentView.inline("See [policy](https://example.com/p).")
        XCTAssertEqual(String(text.characters), "See policy.")
        XCTAssertTrue(text.runs.contains { $0.link == URL(string: "https://example.com/p") })
    }

    func testSoundFilesAreBundled() {
        for name in ["shuffle", "flip", "ambient"] {
            XCTAssertNotNil(bundle.url(forResource: name, withExtension: "m4a"), "\(name).m4a is missing")
        }
    }
}
