import AlFalah
import SwiftUI

let prayerKeys = ["fajr", "sunrise", "dhuhr", "asr", "maghrib", "isha"]

struct PrayerPage: View {
    @Environment(\.falahColors) private var colors
    let calendar: PrayerCalendar
    let text: AppText
    @Binding var monthly: Bool
    let isActive: Bool
    let openCalculation: () -> Void

    @State private var dayChoice: String?
    @State private var monthChoice: String?
    @State private var now = nowMillis()
    @State private var timeline: [PrayerTime] = []
    @State private var warningDate: String?
    @ScaledMetric(relativeTo: .largeTitle) private var countdownSize: CGFloat = 54
    private let timer = Timer.publish(every: 1, on: .main, in: .common).autoconnect()

    private var today: String { calendar.today(epochMillis: now) }
    private var date: String { (monthly ? monthChoice : dayChoice) ?? today }

    var body: some View {
        VStack(spacing: 0) {
            FalahPrayerTabs(text: text, monthly: $monthly)
                .zIndex(1)
            TabView(selection: $monthly) {
                ScrollView {
                    VStack(spacing: 12) {
                        calculationWarning
                        dailyTimes
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                    .frame(maxWidth: 680)
                    .frame(maxWidth: .infinity)
                }
                .tag(false)

                ScrollView {
                    monthTable.frame(maxWidth: 680).frame(maxWidth: .infinity)
                }
                .id(String((monthChoice ?? today).prefix(7)))
                .tag(true)
            }
            .tabViewStyle(.page(indexDisplayMode: .never))
            dateControls
                .padding(.horizontal, 12)
                .frame(maxWidth: 680)
                .frame(maxWidth: .infinity)
                .foregroundStyle(colors.chromeInk)
                .tint(colors.chromeAccent)
                .background(colors.chrome)
        }
        .task(id: today) {
            timeline = calendar.neighboringTimes(date: today)
            warningDate = calendar.firstUnavailableDate(startDate: today, days: 30)
        }
        .onChange(of: isActive) { active in
            if active { now = nowMillis() }
        }
        .onReceive(timer) { date in
            guard isActive else { return }
            let instant = Int64(date.timeIntervalSince1970 * 1000)
            let nextBoundary = timeline.first { $0.epochMillis > now }?.epochMillis
            if !monthly || calendar.today(epochMillis: instant) != today || instant >= (nextBoundary ?? Int64.max) {
                now = instant
            }
        }
    }

    @ViewBuilder
    private var calculationWarning: some View {
        if let warningDate, let zone = TimeZone(identifier: calendar.location.zoneId) {
            VStack(alignment: .leading, spacing: 8) {
                Text(text.unavailablePrayerDate(date: prayerDateLabel(warningDate, zone: zone, text: text)))
                    .font(.subheadline)
                Button(text.get(key: "calculation"), action: openCalculation)
                    .buttonStyle(.borderless)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(12)
            .background(colors.card, in: RoundedRectangle(cornerRadius: 16))
            .overlay {
                RoundedRectangle(cornerRadius: 16).strokeBorder(.orange.opacity(0.45))
            }
        }
    }

    private var dateControls: some View {
        let dateTitle = formattedDate(date, monthly: monthly)
        return HStack {
            navButton(-1)
            Spacer()
            let todaySelected = monthly ? date.prefix(7) == today.prefix(7) : date == today
            if todaySelected {
                Text(dateTitle).font(.headline).multilineTextAlignment(.center)
            } else {
                Button {
                    if monthly { monthChoice = nil } else { dayChoice = nil }
                } label: {
                    Text(dateTitle).font(.headline).multilineTextAlignment(.center)
                }
                .buttonStyle(.borderless)
                .accessibilityLabel(dateTitle + " · " + text.get(key: "today"))
            }
            Spacer()
            navButton(1)
        }
    }

    private func navButton(_ offset: Int32) -> some View {
        let selectedYear = Int(date.prefix(4)) ?? 0
        let year = Int(today.prefix(4)) ?? 0
        return Button {
            let chosen = PrayerCalendarKt.movePrayerDate(date: date, delta: offset, monthly: monthly)
            if monthly { monthChoice = chosen } else { dayChoice = chosen }
        } label: {
            FalahIcon(name: offset == -1 ? "ChevronLeft" : "ChevronRight", mirrorsInRTL: true)
                .frame(width: 48, height: 48)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .foregroundStyle(colors.chromeAccent)
        .disabled(offset == -1 ? selectedYear <= year - 5 : selectedYear >= year + 5)
        .accessibilityLabel(text.get(key: offset == -1 ? "previous" : "next"))
    }

    private func formattedDate(_ date: String, monthly: Bool = false, hijri: Bool = false) -> String {
        guard let zone = TimeZone(identifier: calendar.location.zoneId) else { return date }
        return prayerDateLabel(date, zone: zone, text: text, monthly: monthly, hijri: hijri)
    }

    private var dailyTimes: some View {
        let date = dayChoice ?? today
        let schedule = calendar.day(date: date).times
        let next = date == today ? timeline.first { $0.epochMillis > now && $0.key != "sunrise" } : nil
        let current = date == today ? timeline.last { $0.epochMillis <= now }?.key : nil
        return VStack(spacing: 12) {
            nextCard(next, date: date)
            if schedule.isEmpty {
                Text(text.get(key: "unavailable")).frame(maxWidth: .infinity, alignment: .leading).padding()
            } else {
                VStack(spacing: 0) {
                    ForEach(schedule, id: \.key) { prayer in
                        HStack {
                            Text(text.get(key: prayer.key))
                            if prayer.key == current {
                                Text(text.get(key: "currentPrayer")).font(.caption)
                            }
                            Spacer()
                            Text(prayer.time).monospacedDigit()
                        }
                        .padding(.horizontal, 20)
                        .padding(.vertical, 15)
                        .fontWeight(prayer.key == current ? .semibold : .regular)
                        .foregroundStyle(prayer.key == current ? colors.onSelection : Color.primary)
                        .background(prayer.key == current ? colors.selection : colors.card)
                        .accessibilityAddTraits(prayer.key == current ? .isSelected : [])
                        if prayer.key != schedule.last?.key { Divider().padding(.horizontal, 16) }
                    }
                }
                .background(colors.card)
                .clipShape(RoundedRectangle(cornerRadius: 20))
            }
            if date != today {
                Button(text.get(key: "returnToday")) { dayChoice = nil }
                    .buttonStyle(FalahPillStyle(tonal: true))
            }
        }
    }

    private func nextCard(_ prayer: PrayerTime?, date: String) -> some View {
        VStack(spacing: 7) {
            if let prayer {
                Text(text.get(key: "timeRemaining")).font(.subheadline.weight(.medium))
                Text(PrayerCalendarKt.prayerCountdown(remainingMillis: prayer.epochMillis - now))
                    .font(.system(size: countdownSize, weight: .bold))
                    .monospacedDigit()
                    .lineLimit(1)
                    .minimumScaleFactor(0.55)
                Text(text.get(key: prayer.key) + " · " + prayer.time).font(.headline).monospacedDigit()
            }
            Text(formattedDate(date, hijri: true)).font(.caption)
        }
        .multilineTextAlignment(.center)
        .padding(.horizontal, 16)
        .padding(.vertical, 22)
        .frame(maxWidth: .infinity, minHeight: prayer == nil ? 64 : 208)
        .foregroundStyle(colors.onCountdown)
        .background(colors.countdown, in: RoundedRectangle(cornerRadius: 24))
    }

    private var monthTable: some View {
        let current = timeline.last { $0.epochMillis <= now }?.key
        return LazyVStack(spacing: 12, pinnedViews: [.sectionHeaders]) {
            Section {
                if warningDate != nil {
                    calculationWarning.padding(12)
                }
                ForEach(calendar.month(date: monthChoice ?? today), id: \.date) { day in
                    Button {
                        dayChoice = day.date
                        monthly = false
                    } label: {
                        monthRow(day, current: current)
                    }
                    .buttonStyle(.plain)
                }
            } header: {
                monthRow(nil)
            }
        }
    }

    private func monthRow(_ day: PrayerDay?, current: String? = nil) -> some View {
        let highlighted = day?.date == today
        let values = [day.map { String($0.date.suffix(2)) } ?? text.get(key: "date")] + prayerKeys.map { key in
            guard let day else { return text.get(key: key) }
            return day.times.first(where: { $0.key == key })?.time ?? "—"
        }
        let activeColumn = highlighted ? prayerKeys.firstIndex { $0 == current }.map { $0 + 1 } : nil
        return HStack(spacing: 2) {
            ForEach(values.indices, id: \.self) { index in
                let active = index == activeColumn && values[index] != "—"
                Text(values[index])
                    .font(.caption.weight(highlighted || day == nil ? .semibold : .regular))
                    .foregroundStyle(active ? colors.onAccent : highlighted ? colors.onSelection : Color.primary)
                    .monospacedDigit()
                    .lineLimit(1)
                    .minimumScaleFactor(0.65)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 3)
                    .background(active ? colors.accent : .clear, in: RoundedRectangle(cornerRadius: 6))
                    .accessibilityAddTraits(active ? .isSelected : [])
            }
        }
        .padding(.vertical, 8)
        .padding(.horizontal, 4)
        .background(highlighted ? colors.selection : day == nil ? colors.surfaceContainer : colors.card)
    }
}

struct FalahPrayerTabs: View {
    let text: AppText
    @Binding var monthly: Bool
    @Environment(\.falahColors) private var colors
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        HStack(spacing: 0) {
            ForEach([false, true], id: \.self) { month in
                Button {
                    withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.22)) { monthly = month }
                } label: {
                    Text(text.get(key: month ? "month" : "day"))
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(monthly == month ? colors.chromeAccent : colors.chromeInk.opacity(0.8))
                        .frame(maxWidth: .infinity, minHeight: 48)
                        .contentShape(Rectangle())
                        .overlay(alignment: .bottom) {
                            Rectangle().fill(monthly == month ? colors.chromeAccent : .clear).frame(height: 2)
                        }
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(monthly == month ? .isSelected : [])
            }
        }
        .background(colors.chrome)
        .shadow(color: .black.opacity(0.12), radius: 2, y: 2)
    }
}

func prayerDateLabel(_ date: String, zone: TimeZone, text: AppText, monthly: Bool = false, hijri: Bool = false) -> String {
    guard let civil = civilDate(date, zone: zone) else { return date }
    let formatter = DateFormatter()
    formatter.locale = Locale(identifier: text.language)
    formatter.calendar = Calendar(identifier: .gregorian)
    formatter.setLocalizedDateFormatFromTemplate(monthly ? "yMMMM" : "yMMMMd")
    if hijri {
        let localDatePattern = formatter.dateFormat
        formatter.calendar = Calendar(identifier: .islamicUmmAlQura)
        formatter.dateFormat = localDatePattern
    }
    formatter.timeZone = zone
    let dateLabel = formatter.string(from: civil)
    if monthly { return dateLabel }
    if hijri { return text.get(key: "hijriDate") + " " + dateLabel }

    formatter.setLocalizedDateFormatFromTemplate("EEEE")
    let separator = text.language == "ar" ? "، " : ", "
    return dateLabel + separator + formatter.string(from: civil)
}
