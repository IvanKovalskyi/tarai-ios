import SwiftUI

/// The privacy policy and terms of use, bundled with the app so they open offline.
/// Sources: `docs/privacy.md` and `docs/terms.md` (English), Ukrainian copies in Resources/Legal.
enum LegalDocument: String, Identifiable {
    case privacy
    case terms

    var id: String { rawValue }

    var title: LocalizedStringKey {
        switch self {
        case .privacy: "Privacy policy"
        case .terms: "Terms of use"
        }
    }

    /// The bundled Markdown text in the UI language, falling back to English.
    func text(language: AppLanguage = .current, bundle: Bundle = .main) -> String {
        for code in [language.rawValue, AppLanguage.en.rawValue] {
            if let url = bundle.url(forResource: "\(rawValue).\(code)", withExtension: "md"),
               let text = try? String(contentsOf: url, encoding: .utf8) {
                return text
            }
        }
        return ""
    }
}

struct LegalDocumentView: View {
    let document: LegalDocument

    var body: some View {
        ZStack {
            StarfieldBackground()
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    ForEach(Array(Self.blocks(from: document.text()).enumerated()), id: \.offset) { _, block in
                        blockView(block)
                    }
                }
                .padding(24)
                .frame(maxWidth: .infinity, alignment: .leading)
            }
        }
        .navigationTitle(document.title)
        .navigationBarTitleDisplayMode(.inline)
    }

    @ViewBuilder
    private func blockView(_ block: Block) -> some View {
        switch block {
        case .title:
            // The navigation bar already shows the title.
            EmptyView()
        case .heading(let text):
            Text(text)
                .font(.headline)
                .foregroundStyle(Theme.paleGold)
                .padding(.top, 6)
                .accessibilityAddTraits(.isHeader)
        case .paragraph(let text):
            Text(Self.inline(text))
                .font(.body)
                .foregroundStyle(Theme.text)
                .tint(Theme.gold)
                .fixedSize(horizontal: false, vertical: true)
        }
    }

    enum Block: Equatable {
        case title(String)
        case heading(String)
        case paragraph(String)
    }

    /// Splits the small Markdown subset the documents use: `#` title, `##` headings, paragraphs.
    static func blocks(from markdown: String) -> [Block] {
        var blocks: [Block] = []
        var paragraph: [String] = []
        func flush() {
            if !paragraph.isEmpty {
                blocks.append(.paragraph(paragraph.joined(separator: " ")))
                paragraph = []
            }
        }
        for rawLine in markdown.components(separatedBy: .newlines) {
            let line = rawLine.trimmingCharacters(in: .whitespaces)
            if line.isEmpty {
                flush()
            } else if line.hasPrefix("## ") {
                flush()
                blocks.append(.heading(String(line.dropFirst(3))))
            } else if line.hasPrefix("# ") {
                flush()
                blocks.append(.title(String(line.dropFirst(2))))
            } else {
                paragraph.append(line)
            }
        }
        flush()
        return blocks
    }

    /// Inline Markdown (links, italics) for one paragraph.
    static func inline(_ text: String) -> AttributedString {
        (try? AttributedString(markdown: text)) ?? AttributedString(text)
    }
}

#Preview {
    NavigationStack { LegalDocumentView(document: .privacy) }
}
