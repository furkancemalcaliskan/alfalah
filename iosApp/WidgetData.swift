import Foundation

struct PrayerWidgetTimetable: Codable {
    struct Time: Codable, Identifiable {
        let id: String
        let title: String
        let time: String
    }

    let hijriDate: String
    let gregorianDate: String
    let times: [Time]
    let activePrayer: String?
    let nextPrayer: String?
    let nextPrayerTime: String?
    let countdownLabel: String?
    let nextPrayerDate: Date?
    let language: String
}

struct PrayerWidgetEntryData: Codable {
    let date: Date
    let lines: [String]
    let theme: String?
    var accent: String? = nil
    let timetable: PrayerWidgetTimetable?
}

enum PrayerWidgetStorage {
    private static let group = "group.com.alfalah.shared"
    private static let key = "prayer-widget-timeline"

    static func load() -> [PrayerWidgetEntryData] {
        guard let data = UserDefaults(suiteName: group)?.data(forKey: key),
              let items = try? JSONDecoder().decode([PrayerWidgetEntryData].self, from: data) else { return [] }
        return items
    }

    static func save(_ entries: [PrayerWidgetEntryData]) {
        guard let data = try? JSONEncoder().encode(entries) else { return }
        UserDefaults(suiteName: group)?.set(data, forKey: key)
    }
}
