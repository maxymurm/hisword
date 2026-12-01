import SwiftUI
import WidgetKit

private let appGroupSuite = "group.com.adventdigital.hisword"

struct VotdEntry: TimelineEntry {
    let date: Date
    let text: String
    let reference: String
    let version: String
    let ari: Int

    var deepLinkURL: URL? {
        let book = max(1, (ari >> 16) & 0xFF)
        let chapter = max(1, (ari >> 8) & 0xFF)
        let verse = max(1, ari & 0xFF)
        return URL(string: "hisword://verse/\(book)/\(chapter)/\(verse)")
    }
}

struct VotdProvider: TimelineProvider {
    private static let fallback = VotdEntry(
        date: Date(),
        text: "Thy word is a lamp unto my feet, and a light unto my path.",
        reference: "Psalm 119:105",
        version: "KJV",
        ari: (19 << 16) | (119 << 8) | 105
    )

    func placeholder(in context: Context) -> VotdEntry {
        Self.fallback
    }

    func getSnapshot(in context: Context, completion: @escaping (VotdEntry) -> Void) {
        completion(loadStoredEntry())
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<VotdEntry>) -> Void) {
        let entry = loadStoredEntry()
        let nextMidnight = Calendar.current.startOfDay(
            for: Calendar.current.date(byAdding: .day, value: 1, to: Date()) ?? Date().addingTimeInterval(86400)
        )
        completion(Timeline(entries: [entry], policy: .after(nextMidnight)))
    }

    private func loadStoredEntry() -> VotdEntry {
        let defaults = UserDefaults(suiteName: appGroupSuite) ?? UserDefaults.standard
        guard let text = defaults.string(forKey: "votd_text"), !text.isEmpty,
              let reference = defaults.string(forKey: "votd_reference"), !reference.isEmpty else {
            return Self.fallback
        }
        let version = defaults.string(forKey: "votd_version") ?? "KJV"
        let ari = defaults.integer(forKey: "votd_ari")
        return VotdEntry(
            date: Date(),
            text: text,
            reference: reference,
            version: version,
            ari: ari > 0 ? ari : Self.fallback.ari
        )
    }
}

struct VotdWidgetView: View {
    @Environment(\.widgetFamily) private var family
    let entry: VotdEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("VERSE OF THE DAY")
                    .font(.caption2.weight(.bold))
                    .foregroundStyle(.secondary)
                Spacer()
                if family != .systemSmall {
                    Text(entry.version)
                        .font(.caption2.weight(.semibold))
                        .foregroundStyle(.secondary)
                }
            }

            Text("\u{201C}\(entry.text)\u{201D}")
                .font(family == .systemSmall ? .caption : .subheadline)
                .italic()
                .lineLimit(family == .systemSmall ? 4 : 3)
                .minimumScaleFactor(0.85)

            Spacer(minLength: 2)

            Text("\u{2014} \(entry.reference)")
                .font(.caption.weight(.bold))
                .foregroundStyle(.tint)
        }
        .padding(12)
        .widgetURL(entry.deepLinkURL)
        .containerBackground(.fill.tertiary, for: .widget)
    }
}

@main
struct HisWordVotdWidget: Widget {
    let kind: String = "HisWordVotdWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: VotdProvider()) { entry in
            VotdWidgetView(entry: entry)
        }
        .configurationDisplayName("Verse of the Day")
        .description("Daily Bible verse from HisWord.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}
