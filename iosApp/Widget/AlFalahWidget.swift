import SwiftUI
import WidgetKit

private struct PrayerEntry: TimelineEntry {
    let date: Date
    let record: PrayerWidgetEntryData?
}

private struct PrayerProvider: TimelineProvider {
    func placeholder(in context: Context) -> PrayerEntry {
        PrayerEntry(date: Date(), record: nil)
    }

    func getSnapshot(in context: Context, completion: @escaping (PrayerEntry) -> Void) {
        completion(entries(context).first ?? placeholder(in: context))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<PrayerEntry>) -> Void) {
        completion(Timeline(entries: entries(context), policy: .never))
    }

    private func entries(_ context: Context) -> [PrayerEntry] {
        let now = Date()
        let records = PrayerWidgetStorage.load()
        let current = records.last { $0.date <= now }
        var result = current.map { [PrayerEntry(date: now, record: $0)] } ?? [placeholder(in: context)]
        result += records.filter { $0.date > now }.map { PrayerEntry(date: $0.date, record: $0) }
        return result
    }
}

private struct PrayerWidgetView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme

    let entry: PrayerEntry

    var body: some View {
        let theme = entry.record?.theme
        let dark = theme == "dark" || (theme != "light" && colorScheme == .dark)
        let colors = FalahColors(key: entry.record?.accent ?? "themeDefault").widgetColors(dark: dark)
        let layout = content(colors: colors)
            .foregroundStyle(colors.ink)
            .environment(\.layoutDirection, entry.record?.timetable?.language == "ar" ? .rightToLeft : .leftToRight)
        if #available(iOS 17, *) {
            layout.containerBackground(colors.background, for: .widget)
        } else {
            layout.padding(10).background(colors.background)
        }
    }

    @ViewBuilder
    private func content(colors: FalahColors.WidgetColors) -> some View {
        if let table = entry.record?.timetable {
            VStack(spacing: 5) {
                let dateLayout = family == .systemSmall ? AnyLayout(VStackLayout(spacing: 2))
                    : AnyLayout(HStackLayout(spacing: 4))
                dateLayout {
                    Text(table.hijriDate).frame(maxWidth: .infinity)
                    Text(table.gregorianDate).frame(maxWidth: .infinity)
                }
                .font(.caption2)
                .lineLimit(1)
                .minimumScaleFactor(0.65)

                let columns = Array(repeating: GridItem(.flexible(), spacing: 2), count: family == .systemSmall ? 3 : 6)
                LazyVGrid(columns: columns, spacing: 3) {
                    ForEach(table.times) { prayer in
                        let active = prayer.id == table.activePrayer
                        VStack(spacing: 1) {
                            Text(prayer.title)
                            Text(prayer.time).monospacedDigit()
                        }
                        .font(.caption2.weight(active ? .bold : .regular))
                        .foregroundStyle(active ? colors.activeInk : colors.ink)
                        .lineLimit(1)
                        .minimumScaleFactor(0.65)
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 2)
                        .accessibilityAddTraits(active ? .isSelected : [])
                    }
                }

                if let end = table.nextPrayerDate, end > entry.date, let name = table.nextPrayer {
                    (Text(name + " · ") + Text(timerInterval: entry.date...end, countsDown: true))
                        .monospacedDigit()
                        .lineLimit(1)
                }
            }
            .font(.caption)
            .multilineTextAlignment(.center)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        } else {
            let lines = entry.record?.lines ?? [String(localized: "Open Al-Falah to set your location.")]
            VStack(spacing: 3) {
                ForEach(lines.indices, id: \.self) { index in
                    Text(lines[index]).font(.caption2).lineLimit(1).minimumScaleFactor(0.7)
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
        }
    }
}

private struct AlFalahWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "AlFalahPrayerWidget", provider: PrayerProvider()) { entry in
            PrayerWidgetView(entry: entry)
        }
        .configurationDisplayName("Al-Falah")
        .description("See today’s prayer times, the current prayer, and the next countdown.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

private struct CountdownWidgetView: View {
    @ScaledMetric(relativeTo: .largeTitle) private var countdownSize: CGFloat = 52
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme
    let entry: PrayerEntry

    var body: some View {
        if family == .accessoryRectangular {
            if #available(iOS 17, *) {
                accessory.containerBackground(for: .widget) { Color.clear }
            } else {
                accessory
            }
        } else {
            homeCountdown
        }
    }

    private var accessory: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let table = entry.record?.timetable,
               let end = table.nextPrayerDate, end > entry.date, let name = table.nextPrayer {
                Text([name, table.nextPrayerTime].compactMap { $0 }.joined(separator: " · "))
                    .font(.caption.bold())
                Text(timerInterval: entry.date...end, countsDown: true)
                    .font(.headline.monospacedDigit())
                    .widgetAccentable()
            } else {
                Text(entry.record?.lines.first ?? String(localized: "Open Al-Falah to set your location."))
                    .font(.caption)
            }
        }
        .lineLimit(1)
        .minimumScaleFactor(0.7)
        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .leading)
        .environment(\.layoutDirection, entry.record?.timetable?.language == "ar" ? .rightToLeft : .leftToRight)
    }

    @ViewBuilder
    private var homeCountdown: some View {
        let theme = entry.record?.theme
        let dark = theme == "dark" || (theme != "light" && colorScheme == .dark)
        let colors = FalahColors(key: entry.record?.accent ?? "themeDefault").countdownWidgetColors(dark: dark)
        let layout = VStack(spacing: 5) {
            if let table = entry.record?.timetable {
                if let end = table.nextPrayerDate, end > entry.date, let name = table.nextPrayer {
                    Text(table.countdownLabel ?? String(localized: "Time remaining"))
                        .font(.subheadline.weight(.medium))
                    Text(timerInterval: entry.date...end, countsDown: true)
                        .font(.system(size: countdownSize, weight: .bold))
                        .monospacedDigit()
                        .lineLimit(1)
                        .minimumScaleFactor(0.55)
                        .frame(maxWidth: .infinity)
                    Text([name, table.nextPrayerTime].compactMap { $0 }.joined(separator: " · "))
                        .font(.headline)
                        .monospacedDigit()
                }
                Text(table.hijriDate).font(.caption)
            } else {
                Text(entry.record?.lines.first ?? String(localized: "Open Al-Falah to set your location."))
                    .font(.subheadline)
            }
        }
        .multilineTextAlignment(.center)
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .foregroundStyle(colors.ink)
        .environment(\.layoutDirection, entry.record?.timetable?.language == "ar" ? .rightToLeft : .leftToRight)
        if #available(iOS 17, *) {
            layout.containerBackground(colors.background, for: .widget)
        } else {
            layout.padding(12).background(colors.background)
        }
    }
}

private struct AlFalahCountdownWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "AlFalahCountdownWidget", provider: PrayerProvider()) { entry in
            CountdownWidgetView(entry: entry)
        }
        .configurationDisplayName("Al-Falah countdown")
        .description("See the time remaining until the next prayer.")
        .supportedFamilies([.systemMedium, .accessoryRectangular])
    }
}

@main
struct AlFalahWidgets: WidgetBundle {
    var body: some Widget {
        AlFalahWidget()
        AlFalahCountdownWidget()
    }
}
