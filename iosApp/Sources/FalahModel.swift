import AlFalah
import CoreLocation
import SwiftUI
import UserNotifications
import WidgetKit

enum PrayerReminderMode: String {
    case off, notification, sound
}

struct PrayerReminder {
    var mode: PrayerReminderMode
    var offsetMinutes = 0
}

struct FalahPreferences {
    var language = "system"
    var theme = "system"
    var accent = "themeDefault"
    var location: PrayerLocation?
    var useDeviceLocation = false
    var country: String?
    var cityID: String?
    var districtID: String?
    var district: String?
    var method = "world"
    var turkeyMethodOverride: String?
    var adjustments = PrayerAdjustments()
    var notifications = true
    var reminders: [String: PrayerReminder] = [:]
    var prayerSound: ImportedPrayerSound?
    var setupComplete = false
    var notificationSetupComplete = false

    func reminder(for prayer: String) -> PrayerReminder {
        reminders[prayer] ?? PrayerReminder(mode: prayer == "sunrise" ? .off : .sound)
    }
}

private struct ScheduledPrayerAlert {
    let prayer: PrayerTime
    let reminder: PrayerReminder

    var offsetMinutes: Int { reminder.offsetMinutes }
    var identifier: String { "prayer-\(prayer.epochMillis)-\(prayer.key)" }
    var fireAt: Int64 { prayer.epochMillis + Int64(offsetMinutes) * 60_000 }
    var date: Date { Date(timeIntervalSince1970: Double(fireAt) / 1000) }
}

@MainActor
final class FalahModel: NSObject, ObservableObject, @preconcurrency CLLocationManagerDelegate {
    static let shared = FalahModel()
    private static let refreshReminderID = "alfalah.prayer-refresh-reminder"

    @Published private(set) var preferences: FalahPreferences
    @Published private(set) var gettingLocation = false
    @Published private(set) var locationMessage: String?
    @Published private(set) var notificationAuthorization: UNAuthorizationStatus = .notDetermined
    @Published var openLocationSettings = false

    private let defaults: UserDefaults
    private let manager = CLLocationManager()
    private var refreshTask: Task<Bool, Never>?
    private var locationTimeout: Task<Void, Never>?
    private var locationResolution: Task<Void, Never>?
    private var lastLocationRefresh: Date?

    var text: AppText {
        AppText(language: AppTextKt.appLanguage(choice: preferences.language, systemLanguage: Locale.preferredLanguages.first ?? "en"))
    }

    var notificationsAllowed: Bool {
        notificationAuthorization == .authorized || notificationAuthorization == .provisional ||
            notificationAuthorization == .ephemeral
    }

    var locationTitle: String {
        guard let location = preferences.location else { return text.get(key: "chooseLocation") }
        let name = locationLabel(location, text: text)
        guard let district = preferences.district, district != name else { return name }
        return "\(name) / \(district)"
    }

    private var inTurkey: Bool {
        PrayerCalendarKt.isTurkeyLocation(country: preferences.country, zoneId: preferences.location?.zoneId)
    }

    var calculationMethod: String {
        PrayerCalendarKt.selectedPrayerMethod(
            inTurkey: inTurkey, savedMethod: preferences.method, turkeyMethodOverride: preferences.turkeyMethodOverride
        )
    }

    var calendar: PrayerCalendar? {
        preferences.location.map { PrayerCalendar(location: $0, method: calculationMethod, adjustments: preferences.adjustments) }
    }

    func selectCalculationMethod(_ method: String) {
        let specificToTurkey = inTurkey
        update {
            if specificToTurkey { $0.turkeyMethodOverride = method }
            else { $0.method = method }
        }
    }

    init(defaults: UserDefaults = .standard) {
        self.defaults = defaults
        var saved = FalahPreferences()
        saved.language = defaults.string(forKey: "language") ?? "system"
        saved.theme = defaults.string(forKey: "theme") ?? "system"
        saved.accent = defaults.string(forKey: "accent") ?? "themeDefault"
        saved.country = defaults.string(forKey: "country")
        saved.cityID = defaults.string(forKey: "cityID")
        saved.districtID = defaults.string(forKey: "districtID")
        saved.district = defaults.string(forKey: "district")
        if let file = defaults.string(forKey: "prayerSoundFile"),
           let name = defaults.string(forKey: "prayerSoundName") {
            saved.prayerSound = ImportedPrayerSound(file: file, name: name)
        }
        saved.method = defaults.string(forKey: "method") ?? "world"
        saved.turkeyMethodOverride = defaults.string(forKey: "turkeyMethodOverride")
        for prayer in prayerKeys {
            let minutes = Int32(clamping: defaults.integer(forKey: "adjustment.\(prayer)"))
            saved.adjustments = saved.adjustments.withMinutes(prayer: prayer, minutes: minutes)
        }
        saved.notifications = defaults.object(forKey: "notifications") as? Bool ?? true
        let legacyOffset = -min(max(defaults.integer(forKey: "leadMinutes"), -30), 30)
        for prayer in prayerKeys {
            let key = "alert.\(prayer)"
            // Older iOS versions used one offset for all five prayer notifications.
            let fallback = saved.reminder(for: prayer)
            let mode = defaults.string(forKey: key + ".mode").flatMap(PrayerReminderMode.init)
            let offset = (defaults.object(forKey: key + ".offset") as? Int) ?? (prayer == "sunrise" ? 0 : legacyOffset)
            saved.reminders[prayer] = PrayerReminder(mode: mode ?? fallback.mode, offsetMinutes: min(max(offset, -30), 30))
        }
        saved.setupComplete = defaults.bool(forKey: "setupComplete")
        saved.notificationSetupComplete = defaults.object(forKey: "notificationSetupComplete") as? Bool ?? saved.setupComplete
        if let zone = defaults.string(forKey: "zone"), TimeZone(identifier: zone) != nil,
           defaults.object(forKey: "latitude") != nil, defaults.object(forKey: "longitude") != nil {
            let latitude = defaults.double(forKey: "latitude")
            let longitude = defaults.double(forKey: "longitude")
            if (-90...90).contains(latitude), (-180...180).contains(longitude) {
                saved.location = PrayerLocation(
                    name: defaults.string(forKey: "city") ?? "",
                    latitude: latitude, longitude: longitude, zoneId: zone
                )
            }
        }
        saved.useDeviceLocation = defaults.object(forKey: "useDeviceLocation") as? Bool ?? (saved.location?.name == "")
        preferences = saved
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyKilometer
        UNUserNotificationCenter.current().delegate = self
    }

    func update(_ edit: (inout FalahPreferences) -> Void) {
        var value = preferences
        edit(&value)
        preferences = value
        defaults.set(preferences.language, forKey: "language")
        defaults.set(preferences.theme, forKey: "theme")
        defaults.set(preferences.accent, forKey: "accent")
        defaults.set(preferences.useDeviceLocation, forKey: "useDeviceLocation")
        defaults.set(preferences.country, forKey: "country")
        defaults.set(preferences.cityID, forKey: "cityID")
        defaults.set(preferences.districtID, forKey: "districtID")
        defaults.set(preferences.district, forKey: "district")
        defaults.set(preferences.prayerSound?.file, forKey: "prayerSoundFile")
        defaults.set(preferences.prayerSound?.name, forKey: "prayerSoundName")
        defaults.set(preferences.method, forKey: "method")
        defaults.set(preferences.turkeyMethodOverride, forKey: "turkeyMethodOverride")
        for prayer in prayerKeys {
            defaults.set(Int(preferences.adjustments.minutesFor(prayer: prayer)), forKey: "adjustment.\(prayer)")
            let reminder = preferences.reminder(for: prayer)
            defaults.set(reminder.mode.rawValue, forKey: "alert.\(prayer).mode")
            defaults.set(reminder.offsetMinutes, forKey: "alert.\(prayer).offset")
        }
        defaults.set(preferences.notifications, forKey: "notifications")
        defaults.set(preferences.setupComplete, forKey: "setupComplete")
        defaults.set(preferences.notificationSetupComplete, forKey: "notificationSetupComplete")
        if let location = preferences.location {
            defaults.set(location.name, forKey: "city")
            defaults.set(location.latitude, forKey: "latitude")
            defaults.set(location.longitude, forKey: "longitude")
            defaults.set(location.zoneId, forKey: "zone")
        }
        if preferences.location == nil {
            for key in ["city", "latitude", "longitude", "zone"] { defaults.removeObject(forKey: key) }
        }
        refreshIntegrations()
    }

    func becameActive() {
        refreshIntegrations()
        let authorized = manager.authorizationStatus == .authorizedAlways || manager.authorizationStatus == .authorizedWhenInUse
        if preferences.useDeviceLocation, authorized, !gettingLocation,
           (lastLocationRefresh?.timeIntervalSinceNow ?? -.infinity) < -15 * 60 {
            fetchLocation()
        }
    }

    func setUseDeviceLocation(_ enabled: Bool) {
        if !enabled { finishLocation() }
        update { $0.useDeviceLocation = enabled }
        if enabled { requestLocation() }
    }

    func chooseCity(_ city: DirectoryCity, district: DirectoryDistrict?) {
        saveManualLocation(city.location(district: district), city: city, district: district)
    }

    func saveManualLocation(_ location: PrayerLocation, city: DirectoryCity? = nil, district: DirectoryDistrict? = nil) {
        finishLocation()
        update {
            $0.location = location
            $0.useDeviceLocation = false
            $0.country = city?.country
            $0.cityID = city?.id
            $0.districtID = district?.id
            $0.district = district?.name
        }
    }

    func changeReminder(_ prayer: String, edit: (inout PrayerReminder) -> Void) {
        var reminder = preferences.reminder(for: prayer)
        edit(&reminder)
        update { $0.reminders[prayer] = reminder }
    }

    func requestLocation() {
        locationMessage = nil
        switch manager.authorizationStatus {
        case .notDetermined:
            gettingLocation = true
            manager.requestWhenInUseAuthorization()
        case .authorizedAlways, .authorizedWhenInUse:
            fetchLocation()
        case .denied, .restricted:
            openLocationSettings = true
        @unknown default:
            locationMessage = "locationFailure"
        }
    }

    func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        guard gettingLocation else { return }
        switch manager.authorizationStatus {
        case .authorizedAlways, .authorizedWhenInUse:
            fetchLocation()
        case .denied, .restricted:
            finishLocation()
            openLocationSettings = true
        default:
            break
        }
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard gettingLocation, let location = locations.last, location.horizontalAccuracy >= 0,
              abs(location.timestamp.timeIntervalSinceNow) < 15 * 60 else {
            if gettingLocation { failLocation() }
            return
        }
        locationTimeout?.cancel()
        locationResolution?.cancel()
        let latitude = location.coordinate.latitude
        let longitude = location.coordinate.longitude
        locationResolution = Task {
            let catalog = try? await LocationDirectory.catalog()
            let place = await Task.detached(priority: .utility) {
                catalog?.nearest(latitude: latitude, longitude: longitude)
            }.value
            guard !Task.isCancelled, preferences.useDeviceLocation else { return }

            let (city, district) = place ?? (nil, nil)
            let zone = city?.zone ?? TimeZone.current.identifier
            locationResolution = nil
            finishLocation()
            update {
                $0.location = PrayerLocation(
                    name: city?.name ?? "coordinates", latitude: latitude, longitude: longitude, zoneId: zone
                )
                $0.country = city?.country
                $0.cityID = city?.id
                $0.districtID = district?.id
                $0.district = district?.name
            }
        }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        if gettingLocation { failLocation() }
    }

    func setNotifications(_ enabled: Bool) {
        guard enabled else {
            update { $0.notifications = false }
            return
        }
        Task {
            let allowed = await requestNotificationPermission()
            update { $0.notifications = allowed }
        }
    }

    private func requestNotificationPermission() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let status = await center.notificationSettings().authorizationStatus
        if status == .notDetermined {
            _ = try? await center.requestAuthorization(options: [.alert, .sound, .badge])
        }
        notificationAuthorization = await center.notificationSettings().authorizationStatus
        return notificationsAllowed
    }

    func previewDefaultNotificationSound() async -> Bool {
        guard notificationsAllowed else { return false }
        let content = UNMutableNotificationContent()
        content.sound = .default
        let request = UNNotificationRequest(identifier: "alfalah.sound-preview", content: content, trigger: nil)
        do {
            try await UNUserNotificationCenter.current().add(request)
            return true
        } catch {
            return false
        }
    }

    #if DEBUG
    func sendTestNotification(prayer: String, offsetMinutes: Int, audible: Bool) {
        Task {
            guard await requestNotificationPermission() else { return }
            let time = calendar.flatMap { calendar in
                calendar.day(date: calendar.today(epochMillis: nowMillis())).times.first { $0.key == prayer }?.time
            } ?? Date(timeIntervalSinceNow: -Double(offsetMinutes) * 60).formatted(date: .omitted, time: .shortened)
            let content = prayerNotification(prayer: prayer, time: time, offsetMinutes: offsetMinutes, audible: audible)
            let request = UNNotificationRequest(identifier: "alfalah.debug.notification", content: content, trigger: nil)
            try? await UNUserNotificationCenter.current().add(request)
        }
    }
    #endif

    private func prayerNotification(
        prayer: String,
        time: String,
        offsetMinutes: Int,
        audible: Bool = true
    ) -> UNMutableNotificationContent {
        let content = UNMutableNotificationContent()
        let language = text
        content.title = language.get(key: prayer)
        content.body = language.prayerNotificationBody(time: time, offsetMinutes: Int32(offsetMinutes)) ?? ""
        if audible {
            if let sound = preferences.prayerSound, sound.isAvailable {
                content.sound = UNNotificationSound(named: UNNotificationSoundName(rawValue: sound.file))
                content.userInfo["sound"] = sound.file
            } else {
                content.sound = .default
                content.userInfo["sound"] = "default"
            }
        } else {
            content.userInfo["sound"] = "silent"
        }
        return content
    }

    private func fetchLocation() {
        gettingLocation = true
        lastLocationRefresh = Date()
        manager.requestLocation()
        locationTimeout?.cancel()
        locationTimeout = Task {
            try? await Task.sleep(nanoseconds: 15_000_000_000)
            if !Task.isCancelled { failLocation() }
        }
    }

    private func finishLocation() {
        gettingLocation = false
        locationMessage = nil
        locationTimeout?.cancel()
        locationTimeout = nil
        locationResolution?.cancel()
        locationResolution = nil
    }

    private func failLocation() {
        finishLocation()
        locationMessage = "locationFailure"
    }

    private func refreshIntegrations() {
        updateWidgetData()
        enqueueNotificationRefresh()
    }

    func refreshPrayerNotificationsInBackground() async -> Bool {
        updateWidgetData()
        let refresh = enqueueNotificationRefresh()
        return await withTaskCancellationHandler {
            await refresh.value
        } onCancel: {
            refresh.cancel()
        }
    }

    @discardableResult
    private func enqueueNotificationRefresh() -> Task<Bool, Never> {
        let previous = refreshTask
        previous?.cancel()
        let refresh = Task {
            _ = await previous?.value
            guard !Task.isCancelled else { return false }
            return await scheduleNotifications()
        }
        refreshTask = refresh
        return refresh
    }

    private func scheduleNotifications() async -> Bool {
        let center = UNUserNotificationCenter.current()
        let status = await center.notificationSettings().authorizationStatus
        let pending = await center.pendingNotificationRequests()
        guard !Task.isCancelled else { return false }
        notificationAuthorization = status

        let existingPrayers = pending.filter { $0.identifier.hasPrefix("prayer-") }
        guard preferences.notifications, notificationsAllowed, let calendar else {
            FalahAppDelegate.cancelPrayerRefresh()
            center.removePendingNotificationRequests(withIdentifiers: existingPrayers.map(\.identifier) + [Self.refreshReminderID])
            ImportedPrayerSound.removeUnused(keeping: preferences.prayerSound?.file)
            return true
        }
        let reminders = preferences.reminders
        let now = nowMillis()
        // Include recently elapsed prayers because a positive offset can still be pending.
        let plan = calendar.upcomingTimes(epochMillis: now - 30 * 60_000, days: 30, includeSunrise: true)
            .compactMap { prayer -> ScheduledPrayerAlert? in
                guard let reminder = reminders[prayer.key], reminder.mode != .off else { return nil }
                let alert = ScheduledPrayerAlert(prayer: prayer, reminder: reminder)
                return alert.fireAt > now ? alert : nil
            }
            .sorted { $0.fireAt < $1.fireAt }
            .prefix(60)
        if reminders.values.contains(where: { $0.mode != .off }) {
            FalahAppDelegate.requestPrayerRefresh()
        } else {
            FalahAppDelegate.cancelPrayerRefresh()
        }

        let planIDs = Set(plan.map(\.identifier))
        let obsolete = existingPrayers.map(\.identifier).filter { !planIDs.contains($0) }
        if !obsolete.isEmpty { center.removePendingNotificationRequests(withIdentifiers: obsolete) }

        let existing = Dictionary(uniqueKeysWithValues: pending.map { ($0.identifier, $0) })
        var coveredUntil: Date?
        var succeeded = true
        for alert in plan {
            guard !Task.isCancelled else { return false }
            guard alert.date > Date() else { continue }
            let content = prayerNotification(
                prayer: alert.prayer.key, time: alert.prayer.time, offsetMinutes: alert.offsetMinutes,
                audible: alert.reminder.mode == .sound
            )
            let sameDate = (existing[alert.identifier]?.content.userInfo["fireAt"] as? NSNumber)?.int64Value == alert.fireAt
            if let current = existing[alert.identifier], sameDate,
               current.content.title == content.title, current.content.body == content.body,
               current.content.userInfo["sound"] as? String == content.userInfo["sound"] as? String {
                coveredUntil = alert.date
                continue
            }
            content.userInfo["fireAt"] = alert.fireAt
            let request = notificationRequest(identifier: alert.identifier, content: content, at: alert.date)
            do {
                try await center.add(request)
                coveredUntil = alert.date
            } catch {
                succeeded = false
            }
        }

        guard !Task.isCancelled else { return false }
        let reminderDate = coveredUntil?.addingTimeInterval(-24 * 60 * 60)
        if let reminderDate, reminderDate > Date() {
            let content = UNMutableNotificationContent()
            content.title = text.get(key: "notificationRefreshTitle")
            content.body = text.get(key: "notificationRefreshBody")
            let request = notificationRequest(identifier: Self.refreshReminderID, content: content, at: reminderDate)
            do {
                try await center.add(request)
            } catch {
                succeeded = false
            }
        } else {
            center.removePendingNotificationRequests(withIdentifiers: [Self.refreshReminderID])
        }
        if succeeded && !Task.isCancelled {
            ImportedPrayerSound.removeUnused(keeping: preferences.prayerSound?.file)
        }
        return succeeded
    }

    private func notificationRequest(
        identifier: String,
        content: UNNotificationContent,
        at date: Date
    ) -> UNNotificationRequest {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = .gmt
        var components = calendar.dateComponents([.year, .month, .day, .hour, .minute, .second], from: date)
        components.timeZone = calendar.timeZone
        let trigger = UNCalendarNotificationTrigger(dateMatching: components, repeats: false)
        return UNNotificationRequest(identifier: identifier, content: content, trigger: trigger)
    }

    private func updateWidgetData() {
        let language = text
        let now = nowMillis()
        let theme = preferences.theme
        let accent = preferences.accent
        guard let calendar, let zone = TimeZone(identifier: calendar.location.zoneId) else {
            PrayerWidgetStorage.save([
                .init(date: Date(), lines: [language.get(key: "chooseLocation")], theme: theme, accent: accent, timetable: nil)
            ])
            WidgetCenter.shared.reloadAllTimelines()
            return
        }

        let today = calendar.today(epochMillis: now)
        let events = calendar.upcomingTimes(epochMillis: now - 36 * 60 * 60 * 1000, days: 24, includeSunrise: true)
        var entries: [PrayerWidgetEntryData] = []
        let displayDays = 21
        for offset in 0..<displayDays {
            let day = PrayerCalendarKt.movePrayerDate(date: today, delta: Int32(offset), monthly: false)
            let tomorrow = PrayerCalendarKt.movePrayerDate(date: day, delta: 1, monthly: false)
            guard let startDate = civilDate(day, zone: zone),
                  let endDate = civilDate(tomorrow, zone: zone) else { continue }
            let first = max(now, Int64(startDate.timeIntervalSince1970 * 1000))
            let end = Int64(endDate.timeIntervalSince1970 * 1000)
            let transitions = events.filter { $0.epochMillis > first && $0.epochMillis < end }
            let schedule = calendar.day(date: day).times
            let times = prayerKeys.map { key in
                PrayerWidgetTimetable.Time(id: key, title: language.get(key: key),
                                          time: schedule.first { $0.key == key }?.time ?? "—")
            }
            let hijri = prayerDateLabel(day, zone: zone, text: language, hijri: true)
            let gregorian = prayerDateLabel(day, zone: zone, text: language)
            for instant in [first] + transitions.map(\.epochMillis) {
                let next = events.first { $0.epochMillis > instant && $0.key != "sunrise" }
                entries.append(.init(
                    date: Date(timeIntervalSince1970: Double(instant) / 1000),
                    lines: [],
                    theme: theme,
                    accent: accent,
                    timetable: .init(
                        hijriDate: hijri, gregorianDate: gregorian, times: times,
                        activePrayer: events.last { $0.epochMillis <= instant }?.key,
                        nextPrayer: next.map { language.get(key: $0.key) },
                        nextPrayerTime: next?.time,
                        countdownLabel: language.get(key: "timeRemaining"),
                        nextPrayerDate: next.map { Date(timeIntervalSince1970: Double($0.epochMillis) / 1000) },
                        language: language.language
                    )
                ))
            }
        }
        let expiry = PrayerCalendarKt.movePrayerDate(date: today, delta: Int32(displayDays), monthly: false)
        if let end = civilDate(expiry, zone: zone) {
            entries.append(.init(date: end, lines: [language.get(key: "unavailable")], theme: theme, accent: accent, timetable: nil))
        }
        PrayerWidgetStorage.save(entries)
        WidgetCenter.shared.reloadAllTimelines()
    }
}

extension FalahModel: UNUserNotificationCenterDelegate {
    nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification
    ) async -> UNNotificationPresentationOptions {
        let identifier = notification.request.identifier
        if identifier == "alfalah.sound-preview" { return [.sound] }
        return identifier.hasPrefix("prayer-") || identifier == "alfalah.debug.notification"
            ? [.banner, .list, .sound] : []
    }
}

func nowMillis() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

func civilDate(_ date: String, zone: TimeZone) -> Date? {
    let parts = date.split(separator: "-").compactMap { Int($0) }
    guard parts.count == 3 else { return nil }
    var calendar = Calendar(identifier: .gregorian)
    calendar.timeZone = zone
    return calendar.date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2]))
}

func locationLabel(_ location: PrayerLocation, text: AppText) -> String {
    switch location.name {
    case "": text.get(key: "deviceLocation")
    case "coordinates": text.get(key: "deviceLocation")
    default: location.name
    }
}
