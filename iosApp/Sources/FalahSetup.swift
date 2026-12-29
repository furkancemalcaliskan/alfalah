import AlFalah
import SwiftUI
import UIKit

struct FalahSetup: View {
    private enum Step: Int, CaseIterable {
        case language, theme, location

        var title: String {
            switch self {
            case .language: "language"
            case .theme: "theme"
            case .location: "location"
            }
        }

        var description: String {
            switch self {
            case .language: "setupLanguage"
            case .theme: "setupTheme"
            case .location: "setupLocation"
            }
        }

        var icon: String {
            switch self {
            case .language: "Language"
            case .theme: "Theme"
            case .location: "Kaaba"
            }
        }
    }

    @ObservedObject var model: FalahModel
    @SceneStorage("alfalah.setupStep") private var position = 0
    @Environment(\.falahColors) private var colors
    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    private var step: Step { Step(rawValue: position) ?? .location }
    private var text: AppText { model.text }

    var body: some View {
        Group {
            if model.preferences.notificationSetupComplete {
                GeometryReader { viewport in
                    let wide = viewport.size.width >= 600 && viewport.size.width > viewport.size.height
                    if wide {
                        HStack(spacing: 16) {
                            VStack(spacing: 0) {
                                ScrollView { header(compact: viewport.size.height < 450, wide: true) }
                                footer
                            }
                            .frame(width: viewport.size.width * 0.38)
                            .background(colors.surfaceContainer.ignoresSafeArea(edges: .vertical))
                            page
                                .frame(maxWidth: .infinity, maxHeight: .infinity)
                                .background(colors.card, in: RoundedRectangle(cornerRadius: 20))
                                .clipShape(RoundedRectangle(cornerRadius: 20))
                                .padding([.trailing, .vertical], 16)
                        }
                    } else {
                        VStack(spacing: 0) {
                            ViewThatFits(in: .vertical) {
                                header(compact: viewport.size.height < 700, wide: false)
                                    .fixedSize(horizontal: false, vertical: true)
                                ScrollView { header(compact: true, wide: false) }
                            }
                            .frame(maxHeight: viewport.size.height * 0.45)
                            .background(colors.surfaceContainer.ignoresSafeArea(edges: .top))
                            page.frame(maxWidth: .infinity, maxHeight: .infinity)
                            footer
                        }
                    }
                }
            } else {
                FalahPermissionSetup(model: model)
            }
        }
        .background(colors.background.ignoresSafeArea())
        .environment(\.layoutDirection, text.language == "ar" ? .rightToLeft : .leftToRight)
        .tint(colors.accent)
    }

    private func header(compact: Bool, wide: Bool) -> some View {
        VStack(alignment: .leading, spacing: compact ? 12 : 24) {
            Text("\(step.rawValue + 1) / \(Step.allCases.count)")
                .font(.caption.weight(.medium).monospacedDigit())
                .environment(\.layoutDirection, .leftToRight)
                .padding(.horizontal, 12)
                .padding(.vertical, 4)
                .foregroundStyle(colors.onCountdown)
                .background(colors.countdown, in: Capsule())

            VStack(alignment: wide ? .leading : .center, spacing: compact ? 8 : 12) {
                FalahIcon(name: step.icon, size: compact ? 30 : 40)
                    .frame(width: compact ? 60 : 80, height: compact ? 60 : 80)
                    .foregroundStyle(colors.accent)
                    .background(colors.accent.opacity(0.12), in: RoundedRectangle(cornerRadius: compact ? 18 : 24))
                Text(text.get(key: step.title))
                    .font((compact ? Font.headline : .title2).bold())
                    .accessibilityAddTraits(.isHeader)
                Text(text.get(key: step.description))
                    .font(compact ? .caption : .subheadline)
                    .foregroundStyle(.secondary)
            }
            .multilineTextAlignment(wide ? .leading : .center)
            .frame(maxWidth: .infinity, alignment: wide ? .leading : .center)
            .id(step)
            .transition(.opacity)
        }
        .padding(.horizontal, 24)
        .padding(.top, 12)
        .padding(.bottom, compact ? 20 : 28)
    }

    @ViewBuilder
    private var page: some View {
        switch step {
        case .language: FalahLanguageSettings(model: model)
        case .theme: FalahAppearanceSettings(model: model)
        case .location: FalahLocationChoices(model: model) {}
        }
    }

    private var footer: some View {
        HStack(spacing: 12) {
            Button {
                go(to: step.rawValue - 1)
            } label: {
                FalahIcon(name: "ChevronLeft", size: 20, mirrorsInRTL: true)
                    .foregroundStyle(colors.onSelection)
                    .frame(width: 48, height: 48)
                    .background(colors.selection, in: Circle())
            }
            .buttonStyle(.plain)
            .accessibilityLabel(text.get(key: "setupBack"))
            .opacity(step == .language ? 0 : 1)
            .disabled(step == .language)
            .accessibilityHidden(step == .language)

            Spacer(minLength: 0)
            HStack(spacing: 6) {
                ForEach(Step.allCases, id: \.self) { item in
                    Capsule()
                        .fill(item == step ? colors.accent : Color.secondary.opacity(0.35))
                        .frame(width: item == step ? 24 : 6, height: 6)
                }
            }
            .accessibilityHidden(true)
            Spacer(minLength: 0)
            Button(text.get(key: nextLabel), action: advance).buttonStyle(FalahPillStyle())
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 12)
        .background(colors.surfaceContainer.ignoresSafeArea(edges: .bottom))
        .shadow(color: .black.opacity(0.12), radius: 4, y: -1)
    }

    private var nextLabel: String {
        if step != .location { return "setupNext" }
        return model.preferences.location == nil ? "setupLater" : "setupStart"
    }

    private func advance() {
        if step == .location { model.update { $0.setupComplete = true } }
        else { go(to: step.rawValue + 1) }
    }

    private func go(to destination: Int) {
        withAnimation(reduceMotion ? nil : .easeInOut(duration: 0.22)) { position = destination }
    }
}

private struct FalahPermissionSetup: View {
    @ObservedObject var model: FalahModel
    @Environment(\.falahColors) private var colors
    @Environment(\.openURL) private var openURL

    private var text: AppText { model.text }

    var body: some View {
        VStack(spacing: 0) {
            ScrollView {
                VStack(spacing: 16) {
                    Text(text.get(key: "fixCommonIssues"))
                        .font(.title2.weight(.medium))
                        .accessibilityAddTraits(.isHeader)
                        .multilineTextAlignment(.center)

                    VStack(alignment: .leading, spacing: 8) {
                        Text(text.get(key: "notifications")).font(.headline)
                        Text(text.get(key: "notificationPermission")).font(.subheadline)
                        if model.notificationsAllowed {
                            Text(text.get(key: "accessGranted"))
                                .font(.subheadline.weight(.medium))
                                .foregroundStyle(colors.accent)
                        } else {
                            Button(text.get(key: model.notificationAuthorization == .denied ? "systemSettings" : "allowAccess")) {
                                if model.notificationAuthorization == .denied {
                                    if let url = URL(string: UIApplication.openSettingsURLString) { openURL(url) }
                                } else {
                                    model.setNotifications(true)
                                }
                            }
                            .buttonStyle(FalahPillStyle())
                            .frame(maxWidth: .infinity, alignment: .trailing)
                        }
                    }
                    .padding(16)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(colors.card, in: RoundedRectangle(cornerRadius: 12))
                    .shadow(color: .black.opacity(0.10), radius: 2, y: 1)
                }
                .frame(maxWidth: 680)
                .padding(16)
                .padding(.top, 8)
                .frame(maxWidth: .infinity)
            }

            Button(text.get(key: model.notificationsAllowed ? "setupNext" : "setupLater")) {
                model.update {
                    $0.notifications = model.notificationsAllowed
                    $0.notificationSetupComplete = true
                }
            }
            .buttonStyle(FalahPillStyle())
            .padding(.horizontal, 20)
            .padding(.vertical, 12)
            .frame(maxWidth: .infinity, alignment: .trailing)
            .background(colors.surfaceContainer.ignoresSafeArea(edges: .bottom))
            .shadow(color: .black.opacity(0.12), radius: 4, y: -1)
        }
    }
}
