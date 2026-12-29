import AlFalah
import SwiftUI
import UIKit

private let repositoryURL = URL(string: "https://github.com/furkancemalcaliskan/alfalah")!
private let privacyURL = URL(string: repositoryURL.absoluteString + "/blob/main/PRIVACY.md")!

private let reminderOffsets = [-30, -15, -10, -5, 0, 5, 10, 15, 30]

struct SettingsPage: View {
    @Environment(\.falahColors) private var colors
    @ObservedObject var model: FalahModel
    let open: (String) -> Void

    private var text: AppText { model.text }

    var body: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 8) {
                sectionTitle(text.get(key: "appSettings"))
                row("language", icon: "Language", subtitle: languageName(model.preferences.language, text: text))
                row("theme", icon: "Theme", subtitle: text.get(key: model.preferences.theme))
                sectionTitle(text.get(key: "prayerSettings"))
                row(
                    "notifications", icon: "PrayerAlert",
                    subtitle: text.get(key: model.preferences.notifications && model.notificationsAllowed
                                       ? "notificationsOn" : "notificationsOff")
                )
                row("location", icon: "Kaaba", subtitle: model.preferences.location == nil ? nil : model.locationTitle)
                row("calculation", icon: "Mosque", subtitle: text.get(key: model.calculationMethod))
                sectionTitle("Al-Falah")
                row("about", icon: "Information")
            }
            .padding(.horizontal, 12)
            .padding(.top, 16)
            .padding(.bottom, 24)
        }
    }

    private func sectionTitle(_ title: String) -> some View {
        Text(title)
            .font(.caption.weight(.medium))
            .foregroundStyle(colors.accent)
            .padding(.leading, 16)
            .padding(.top, 16)
            .padding(.bottom, 10)
            .accessibilityAddTraits(.isHeader)
    }

    private func row(_ key: String, icon: String, subtitle: String? = nil) -> some View {
        Button {
            open(key)
        } label: {
            FalahSettingsLabel(title: text.get(key: key), subtitle: subtitle, icon: icon, trailing: true)
        }
        .buttonStyle(.plain)
    }
}

struct SettingsDetailPage: View {
    @Environment(\.falahColors) private var colors
    let route: SettingsRoute
    @ObservedObject var model: FalahModel
    @Environment(\.dismiss) private var dismiss
    @Environment(\.openURL) private var openURL
    @State private var editingPrayer: String?
    @State private var versionCopied = false
    #if DEBUG
    @State private var showingNotificationTest = false
    #endif
    private var text: AppText { model.text }

    var body: some View {
        Group {
            if #available(iOS 26.0, *) {
                detailContent
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
                    .navigationTitle(text.get(key: route.id))
                    .navigationBarTitleDisplayMode(.inline)
                    .navigationBarBackButtonHidden(editingPrayer != nil)
                    .toolbar(.visible, for: .navigationBar)
            } else {
                VStack(spacing: 0) {
                    FalahTopBar(title: text.get(key: route.id), backLabel: text.get(key: "setupBack")) { dismiss() }
                        .zIndex(1)
                    detailContent.frame(maxWidth: .infinity, maxHeight: .infinity)
                }
                .toolbar(.hidden, for: .navigationBar)
            }
        }
        .background(colors.background.ignoresSafeArea())
        .allowsHitTesting(editingPrayer == nil)
        .accessibilityHidden(editingPrayer != nil)
        .overlay {
            if let prayer = editingPrayer {
                reminderTiming(prayer)
            }
        }
    }

    @ViewBuilder
    private var detailContent: some View {
        switch route.id {
        case "language":
            FalahLanguageSettings(model: model)
        case "theme":
            FalahAppearanceSettings(model: model)
        case "location":
            FalahLocationChoices(model: model) { dismiss() }
        default:
            ScrollView {
                LazyVStack(alignment: .leading, spacing: 10) {
                    switch route.id {
                    case "calculation":
                        calculationSettings
                    case "manualAdjustments":
                        adjustmentSettings
                    case "notifications":
                        notificationSettings
                    case "about":
                        aboutSettings
                    default:
                        EmptyView()
                    }
                }
                .frame(maxWidth: 680)
                .padding(12)
                .padding(.vertical, 4)
                .frame(maxWidth: .infinity)
            }
        }
    }

    private var aboutSettings: some View {
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String
        return VStack(spacing: 8) {
            Image("Brand")
                .renderingMode(.template)
                .resizable()
                .scaledToFit()
                .frame(height: 80)
                .foregroundStyle(colors.accent)
                .frame(maxWidth: .infinity)
                .padding(16)
                .accessibilityLabel("Al-Falah")

            Button {
                guard let version else { return }
                UIPasteboard.general.string = version
                versionCopied = true
                UIAccessibility.post(notification: .announcement, argument: text.get(key: "versionCopied"))
            } label: {
                FalahSettingsLabel(
                    title: text.get(key: "appVersion"), subtitle: version,
                    icon: "Information", trailingSystemIcon: versionCopied ? "checkmark" : "doc.on.doc"
                )
            }
            .buttonStyle(.plain)
            .disabled(version == nil)

            Link(destination: repositoryURL) {
                FalahSettingsLabel(
                    title: text.get(key: "sourceCode"), systemIcon: "chevron.left.forwardslash.chevron.right", trailing: true
                )
            }
            .buttonStyle(.plain)

            Link(destination: privacyURL) {
                FalahSettingsLabel(title: text.get(key: "privacyPolicy"), systemIcon: "hand.raised", trailing: true)
            }
            .buttonStyle(.plain)
        }
        .task(id: versionCopied) {
            guard versionCopied else { return }
            try? await Task.sleep(nanoseconds: 1_500_000_000)
            guard !Task.isCancelled else { return }
            versionCopied = false
        }
    }

    private var calculationSettings: some View {
        Group {
            Text(text.get(key: "method"))
                .font(.caption.weight(.medium))
                .foregroundStyle(colors.accent)
                .padding(.leading, 16)
                .accessibilityAddTraits(.isHeader)
            ForEach(["turkey", "world", "egypt", "makkah", "karachi", "northAmerica"], id: \.self) { key in
                FalahSettingsChoice(text.get(key: key), selected: model.calculationMethod == key) {
                    model.selectCalculationMethod(key)
                }
                .background(colors.card, in: RoundedRectangle(cornerRadius: 8))
            }
            Text(text.get(key: "calculationNote")).font(.caption).foregroundStyle(.secondary).padding(12)
            NavigationLink(value: SettingsRoute(id: "manualAdjustments")) {
                let count = model.preferences.adjustments.count
                FalahSettingsLabel(
                    title: text.get(key: "manualAdjustments"),
                    subtitle: count > 0 ? text.adjustmentSummary(count: count) : nil,
                    trailing: true
                )
            }
            .buttonStyle(.plain)
        }
    }

    private var adjustmentSettings: some View {
        let adjustments = model.preferences.adjustments
        return Group {
            Text(text.get(key: "manualAdjustmentsHelp")).font(.subheadline).padding(12)
            ForEach(prayerKeys, id: \.self) { prayer in
                let minutes = adjustments.minutesFor(prayer: prayer)
                HStack(spacing: 0) {
                    Text(text.get(key: prayer)).font(.subheadline.weight(.medium))
                    Spacer(minLength: 2)
                    adjustmentButton(prayer, delta: -1, enabled: minutes > -adjustments.limitMinutes)
                    Text(text.adjustmentMinutes(minutes: minutes))
                        .font(.subheadline.monospacedDigit())
                        .multilineTextAlignment(.center)
                        .frame(minWidth: 62)
                    adjustmentButton(prayer, delta: 1, enabled: minutes < adjustments.limitMinutes)
                }
                .padding(.horizontal, 12)
                .background(colors.card, in: RoundedRectangle(cornerRadius: 8))
            }
            Button(text.get(key: "resetAdjustments")) {
                model.update { $0.adjustments = PrayerAdjustments() }
            }
            .frame(minHeight: 44)
            .disabled(adjustments.count == 0)
        }
    }

    private func adjustmentButton(_ prayer: String, delta: Int32, enabled: Bool) -> some View {
        Button {
            model.update {
                let offset = $0.adjustments.minutesFor(prayer: prayer)
                $0.adjustments = $0.adjustments.withMinutes(prayer: prayer, minutes: offset + delta)
            }
        } label: {
            Text(delta < 0 ? "−" : "+")
                .font(.title2)
                .foregroundStyle(enabled ? colors.accent : .secondary)
                .frame(width: 48, height: 48)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .disabled(!enabled)
        .accessibilityLabel(
            text.get(key: prayer) + " · " + text.get(key: delta < 0 ? "decreaseAdjustment" : "increaseAdjustment")
        )
    }

    private var notificationSettings: some View {
        Group {
            Toggle(
                text.get(key: "prayerAlerts"),
                isOn: Binding(get: { model.preferences.notifications && model.notificationsAllowed }, set: setNotifications)
            )
            .font(.subheadline.weight(.medium))
            .padding(14)
            .background(colors.card, in: RoundedRectangle(cornerRadius: 8))

            if model.notificationAuthorization == .denied {
                Button(action: systemSettings) {
                    FalahSettingsLabel(
                        title: text.get(key: "systemSettings"), subtitle: text.get(key: "notificationPermission"), trailing: true
                    )
                }
                .buttonStyle(.plain)
            }

            if model.preferences.notifications && model.notificationsAllowed {
                PrayerSoundSettings(model: model)
                VStack(spacing: 0) {
                    ForEach(prayerKeys, id: \.self) { prayer in
                        reminderRow(prayer)
                        if prayer != prayerKeys.last { Divider() }
                    }
                }
                .padding(.horizontal, 12)
                .background(colors.card, in: RoundedRectangle(cornerRadius: 8))
                .accessibilityElement(children: .contain)
                .accessibilityLabel(text.get(key: "prayerSchedule"))
            }
            #if DEBUG
            Button { showingNotificationTest = true } label: {
                FalahSettingsLabel(title: text.get(key: "notificationTest"), trailing: true)
            }
            .buttonStyle(.plain)
            .sheet(isPresented: $showingNotificationTest) { PrayerNotificationTestPage(model: model) }
            #endif
        }
    }

    private func reminderRow(_ prayer: String) -> some View {
        let reminder = model.preferences.reminder(for: prayer)
        let title = text.get(key: prayer)
        return ViewThatFits(in: .horizontal) {
            HStack(spacing: 5) {
                reminderTitle(title, offset: reminder.offsetMinutes).frame(minWidth: 72, alignment: .leading)
                Spacer(minLength: 0)
                reminderActions(prayer, mode: reminder.mode)
            }
            VStack(alignment: .leading, spacing: 0) {
                reminderTitle(title, offset: reminder.offsetMinutes)
                reminderActions(prayer, mode: reminder.mode)
            }
        }
        .padding(.vertical, 4)
    }

    private func reminderTitle(_ title: String, offset: Int) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title).font(.subheadline.weight(.medium))
            if offset != 0 {
                Text(text.reminderTime(offsetMinutes: Int32(offset))).font(.caption2).foregroundStyle(.secondary)
            }
        }
    }

    private func reminderActions(_ prayer: String, mode: PrayerReminderMode) -> some View {
        HStack(spacing: 5) {
            reminderChip("notificationMode", prayer: prayer, selected: mode != .off) {
                model.changeReminder(prayer) { $0.mode = mode == .off ? .notification : .off }
            }
            reminderChip("soundMode", prayer: prayer, selected: mode == .sound) {
                model.changeReminder(prayer) { $0.mode = mode == .sound ? .notification : .sound }
            }
            Button { editingPrayer = prayer } label: {
                FalahIcon(name: "Settings", size: 20).frame(width: 44, height: 44).contentShape(Rectangle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(text.get(key: prayer) + " · " + text.get(key: "notificationTiming"))
        }
    }

    private func reminderChip(_ key: String, prayer: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            HStack(spacing: 4) {
                if selected { Image(systemName: "checkmark").font(.caption2).accessibilityHidden(true) }
                Text(text.get(key: key)).font(.caption.weight(.medium))
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 7)
            .foregroundStyle(selected ? colors.onSelection : .primary)
            .background(selected ? colors.selection : .clear, in: RoundedRectangle(cornerRadius: 8))
            .overlay {
                RoundedRectangle(cornerRadius: 8).strokeBorder(selected ? .clear : .secondary.opacity(0.55))
            }
            .frame(minHeight: 44)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(text.get(key: prayer) + " · " + text.get(key: key))
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private func reminderTiming(_ prayer: String) -> some View {
        let current = model.preferences.reminder(for: prayer).offsetMinutes
        return FalahChoiceDialog(title: text.get(key: prayer), closeLabel: text.get(key: "close"),
                                 close: { editingPrayer = nil }) {
            ScrollView {
                LazyVStack(spacing: 0) {
                    ForEach(Set(reminderOffsets + [current]).sorted(), id: \.self) { minutes in
                        FalahSettingsChoice(text.reminderTime(offsetMinutes: Int32(minutes)), selected: minutes == current) {
                            model.changeReminder(prayer) { $0.offsetMinutes = minutes }
                            editingPrayer = nil
                        }
                        .background(minutes == current ? colors.selection : .clear, in: RoundedRectangle(cornerRadius: 8))
                    }
                }
            }
            .frame(maxHeight: 380)
        }
    }

    private func setNotifications(_ enabled: Bool) {
        if enabled && model.notificationAuthorization == .denied { systemSettings() }
        else { model.setNotifications(enabled) }
    }

    private func systemSettings() {
        if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
    }
}

#if DEBUG
private struct PrayerNotificationTestPage: View {
    @ObservedObject var model: FalahModel
    @Environment(\.dismiss) private var dismiss
    @State private var prayer = "fajr"
    @State private var offset = 0
    @State private var audible = true

    private var text: AppText { model.text }

    var body: some View {
        NavigationStack {
            Form {
                Picker(text.get(key: "times"), selection: $prayer) {
                    ForEach(prayerKeys, id: \.self) { Text(text.get(key: $0)).tag($0) }
                }
                Picker(text.get(key: "notificationTiming"), selection: $offset) {
                    ForEach(reminderOffsets, id: \.self) {
                        Text(text.reminderTime(offsetMinutes: Int32($0))).tag($0)
                    }
                }
                Toggle(text.get(key: "soundMode"), isOn: $audible)
                Button(text.get(key: "notificationTest")) {
                    model.sendTestNotification(prayer: prayer, offsetMinutes: offset, audible: audible)
                    dismiss()
                }
            }
            .navigationTitle(text.get(key: "notificationTest"))
            .navigationBarTitleDisplayMode(.inline)
        }
    }
}
#endif

func languageName(_ key: String, text: AppText) -> String {
    switch key {
    case "tr": "Türkçe"
    case "en": "English"
    case "ar": "العربية"
    default: text.get(key: "system")
    }
}
