import AlFalah
import SwiftUI

@main
@MainActor
struct AlFalahApplication: App {
    @UIApplicationDelegateAdaptor(FalahAppDelegate.self) private var appDelegate
    @StateObject private var model = FalahModel.shared
    @State private var showingLaunchHandoff = true
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            Group {
                if model.preferences.setupComplete {
                    FalahRoot(model: model)
                } else {
                    FalahSetup(model: model)
                }
            }
            .overlay {
                if showingLaunchHandoff {
                    FalahLaunchHandoff { showingLaunchHandoff = false }
                        .transition(.opacity)
                }
            }
            .environment(\.falahColors, FalahColors(key: model.preferences.accent))
            .preferredColorScheme(colorScheme)
            .onChange(of: scenePhase) { phase in
                if phase == .active { model.becameActive() }
            }
            .onAppear {
                if scenePhase == .active { model.becameActive() }
            }
        }
    }

    private var colorScheme: ColorScheme? {
        switch model.preferences.theme {
        case "dark": .dark
        case "light": .light
        default: nil
        }
    }
}

private struct FalahLaunchHandoff: View {
    let finish: () -> Void
    @Environment(\.falahColors) private var colors
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        let usesDefaultPalette = colors.key == "themeDefault"
        Image("Brand")
            .resizable()
            .renderingMode(.template)
            .scaledToFit()
            .foregroundStyle(usesDefaultPalette ? Color("LaunchInk") : colors.accent)
            .frame(width: 132, height: 132)
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .background(usesDefaultPalette ? Color("LaunchBackground") : colors.background)
            .ignoresSafeArea()
            .allowsHitTesting(false)
            .accessibilityHidden(true)
            .task {
                await Task.yield()
                guard !Task.isCancelled else { return }
                withAnimation(reduceMotion ? nil : .easeOut(duration: 0.15), finish)
            }
    }
}

private enum FalahTab: String, CaseIterable {
    case times, qibla, settings

    var icon: String {
        switch self {
        case .times: "Mosque"
        case .qibla: "Kaaba"
        case .settings: "Settings"
        }
    }
}

struct SettingsRoute: Hashable {
    let id: String
}

struct FalahRoot: View {
    @Environment(\.falahColors) private var colors
    @ObservedObject var model: FalahModel
    @Environment(\.verticalSizeClass) private var heightClass
    @State private var tab = FalahTab.times
    @State private var monthly = false
    @State private var settings: [SettingsRoute] = []

    private var text: AppText { model.text }
    private var direction: LayoutDirection { text.language == "ar" ? .rightToLeft : .leftToRight }

    var body: some View {
        NavigationStack(path: $settings) {
            Group {
                if #available(iOS 26.0, *) {
                    systemTabs
                } else {
                    classicTabs
                }
            }
            .background(colors.background.ignoresSafeArea())
            .navigationDestination(for: SettingsRoute.self) { route in
                SettingsDetailPage(route: route, model: model)
            }
        }
        .environment(\.layoutDirection, direction)
        .tint(colors.accent)
    }

    @available(iOS 26.0, *)
    private var systemTabs: some View {
        TabView(selection: $tab) {
            ForEach(FalahTab.allCases, id: \.self) { item in
                Tab(text.get(key: item.rawValue), image: item.icon, value: item) {
                    tabContent(item)
                        .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
                        .background(colors.background.ignoresSafeArea())
                        .environment(\.layoutDirection, direction)
                }
            }
        }
        .tabViewStyle(.tabBarOnly)
        .environment(\.layoutDirection, .leftToRight)
        .navigationTitle(tab == .times ? "" : text.get(key: tab.rawValue))
        .navigationBarTitleDisplayMode(.inline)
        .toolbar(tab == .times ? .hidden : .visible, for: .navigationBar)
    }

    private var classicTabs: some View {
        VStack(spacing: 0) {
            if tab != .times { FalahTopBar(title: text.get(key: tab.rawValue)).zIndex(1) }
            ZStack(alignment: .top) {
                tabContent(.times)
                    .opacity(tab == .times ? 1 : 0)
                    .allowsHitTesting(tab == .times)
                    .accessibilityHidden(tab != .times)
                if tab != .times { tabContent(tab) }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
            bottomBar
        }
        .toolbar(.hidden, for: .navigationBar)
    }

    @ViewBuilder
    private func tabContent(_ item: FalahTab) -> some View {
        switch item {
        case .times:
            VStack(spacing: 0) {
                header
                timesPage
            }
        case .qibla:
            if let calendar = model.calendar {
                QiblaPage(
                    calendar: calendar, text: text, locationTitle: model.locationTitle,
                    chooseLocation: openLocation
                )
                .frame(maxWidth: 680)
            } else {
                locationRequired
            }
        case .settings:
            SettingsPage(model: model, open: openSettings).frame(maxWidth: 680)
        }
    }

    @ViewBuilder
    private var timesPage: some View {
        if let calendar = model.calendar {
            let offsets = prayerKeys.map { model.preferences.adjustments.minutesFor(prayer: $0) }
            PrayerPage(calendar: calendar, text: text, monthly: $monthly, isActive: tab == .times && settings.isEmpty) {
                openSettings("calculation")
            }
            .id("\(calendar.location.latitude):\(calendar.location.longitude):\(calendar.location.zoneId):\(model.calculationMethod):\(offsets)")
        } else {
            VStack(spacing: 0) {
                FalahPrayerTabs(text: text, monthly: $monthly)
                Text(text.get(key: "locationHelp"))
                    .multilineTextAlignment(.center)
                    .padding(24)
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .top)
        }
    }

    private var bottomBar: some View {
        HStack(spacing: 0) {
            ForEach(FalahTab.allCases, id: \.self) { item in
                Button {
                    tab = item
                } label: {
                    VStack(spacing: 4) {
                        FalahIcon(name: item.icon)
                        Text(text.get(key: item.rawValue))
                            .font(.caption2.weight(.medium))
                            .lineLimit(1)
                            .minimumScaleFactor(0.7)
                    }
                    .foregroundStyle(item == tab ? colors.chromeAccent : colors.chromeInk.opacity(0.75))
                    .padding(.horizontal, 4)
                    .frame(maxWidth: .infinity, minHeight: 70)
                    .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityAddTraits(item == tab ? .isSelected : [])
            }
        }
        .environment(\.layoutDirection, .leftToRight)
        .background(colors.chrome.ignoresSafeArea(edges: .bottom))
    }

    private var header: some View {
        VStack(spacing: 6) {
            Image("Brand")
                .resizable()
                .renderingMode(.template)
                .scaledToFit()
                .foregroundStyle(colors.chromeAccent)
                .frame(width: heightClass == .compact ? 48 : 76, height: heightClass == .compact ? 48 : 76)
                .accessibilityLabel("Al-Falah")
            Text(text.get(key: "homeSubtitle"))
                .font(.headline.weight(.medium))
                .multilineTextAlignment(.center)
                .accessibilityAddTraits(.isHeader)
            Button(action: openLocation) {
                HStack(spacing: 6) {
                    FalahIcon(name: "Location", size: 18)
                    Text(model.locationTitle).multilineTextAlignment(.center)
                }
                .font(.subheadline.weight(.medium))
                .frame(minHeight: 44)
                .contentShape(Rectangle())
            }
            .buttonStyle(.borderless)
        }
        .padding(.horizontal, 20)
        .padding(.top, 12)
        .frame(maxWidth: .infinity)
        .foregroundStyle(colors.chromeInk)
        .tint(colors.chromeAccent)
        .background(colors.chrome.ignoresSafeArea(edges: .top))
    }

    private var locationRequired: some View {
        VStack(spacing: 12) {
            Text(text.get(key: "locationHelp")).multilineTextAlignment(.center)
            Button(action: openLocation) {
                HStack(spacing: 6) {
                    FalahIcon(name: "Location", size: 18)
                    Text(text.get(key: "chooseLocation"))
                }
                .frame(minHeight: 44)
            }
            .buttonStyle(.borderless)
        }
        .padding(24)
        .frame(maxWidth: .infinity)
    }

    private func openLocation() { openSettings("location") }
    private func openSettings(_ page: String) { settings.append(SettingsRoute(id: page)) }
}
