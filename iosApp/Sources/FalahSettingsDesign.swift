import AlFalah
import SwiftUI

struct FalahLanguageSettings: View {
    @ObservedObject var model: FalahModel
    @State private var search = ""

    private struct Option: Identifiable {
        let id: String
        let title: String
        let native: String
    }

    private var options: [Option] {
        let locale = Locale(identifier: model.text.language)
        let filter = search.trimmingCharacters(in: .whitespacesAndNewlines)
        return ["system", "tr", "en", "ar"].compactMap { key in
            let native = key == "system" ? "" : languageName(key, text: model.text)
            let title = key == "system" ? model.text.get(key: "system") :
                locale.localizedString(forLanguageCode: key)?.capitalized(with: locale) ?? native
            guard filter.isEmpty || [key, title, native].contains(where: { $0.localizedCaseInsensitiveContains(filter) }) else {
                return nil
            }
            return Option(id: key, title: title, native: native)
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            FalahSearchField(
                query: $search, placeholder: model.text.get(key: "languageSearch"),
                clearLabel: model.text.get(key: "clearSearch")
            )
            .padding(.horizontal, 16)
            .padding(.vertical, 8)

            ScrollView {
                LazyVStack(spacing: 4) {
                    ForEach(options) { option in
                        let active = option.id == model.preferences.language
                        FalahSettingsChoice(
                            option.title, selected: active,
                            subtitle: option.native.isEmpty || option.native == option.title ? nil : option.native
                        ) {
                            model.update { $0.language = option.id }
                        }
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 8)
            }
            .scrollDismissesKeyboard(.interactively)
        }
        .frame(maxWidth: 680)
        .frame(maxWidth: .infinity)
    }
}

struct FalahAppearanceSettings: View {
    @Environment(\.falahColors) private var colors
    @ObservedObject var model: FalahModel
    @State private var choosingMode = false

    var body: some View {
        let text = model.text
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Button { choosingMode = true } label: {
                    FalahSettingsLabel(
                        title: text.get(key: "themeMode"), subtitle: text.get(key: model.preferences.theme),
                        trailing: true
                    )
                }
                .buttonStyle(.plain)

                Text(text.get(key: "themeColors"))
                    .font(.caption.weight(.medium))
                    .foregroundStyle(colors.accent)
                    .accessibilityAddTraits(.isHeader)
                    .padding(.leading, 16)
                    .padding(.top, 16)
                    .padding(.bottom, 10)

                ScrollView(.horizontal) {
                    ScrollViewReader { proxy in
                        LazyHStack(spacing: 10) {
                            ForEach(FalahColors.accents, id: \.self) { accent in
                                paletteButton(accent, text: text).id(accent)
                            }
                        }
                        .onAppear { proxy.scrollTo(model.preferences.accent, anchor: .center) }
                    }
                }
                .scrollIndicators(.hidden)
            }
            .frame(maxWidth: 680)
            .padding(16)
            .frame(maxWidth: .infinity)
        }
        .sheet(isPresented: $choosingMode) {
            ScrollView {
                VStack(spacing: 8) {
                    HStack(spacing: 8) {
                        FalahIcon(name: "Theme")
                        Text(text.get(key: "theme")).font(.headline).accessibilityAddTraits(.isHeader)
                    }
                    .padding(.vertical, 12)

                    ForEach(["system", "dark", "light"], id: \.self) { mode in
                        FalahSettingsChoice(
                            text.get(key: mode), selected: mode == model.preferences.theme,
                            subtitle: mode == "light" ? nil : text.get(key: mode == "dark" ? "themeDarkDescription" : "themeSystemDescription"),
                            radioOnTrailing: true
                        ) {
                            model.update { $0.theme = mode }
                            choosingMode = false
                        }
                    }
                }
                .padding(16)
            }
            .background(colors.card.ignoresSafeArea())
            .presentationDragIndicator(.visible)
            .presentationDetents([.height(285), .large])
        }
    }

    private func paletteButton(_ accent: String, text: AppText) -> some View {
        let palette = FalahColors(key: accent)
        let selected = model.preferences.accent == accent
        let shape = RoundedRectangle(cornerRadius: 12)
        return Button {
            model.update { $0.accent = accent }
        } label: {
            Text(text.get(key: accent))
                .font(.caption.weight(.bold))
                .multilineTextAlignment(.center)
                .foregroundStyle(selected ? Color.primary : palette.accent)
                .padding(12)
                .frame(width: 132, height: 100)
                .background(colors.card, in: shape)
                .overlay {
                    shape.fill(selected ? palette.accent.opacity(0.16) : .clear).allowsHitTesting(false)
                    shape.strokeBorder(palette.accent.opacity(selected ? 1 : 0.25), lineWidth: 2)
                }
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }
}

struct FalahSettingsLabel: View {
    @Environment(\.falahColors) private var colors
    let title: String
    var subtitle: String? = nil
    var icon: String? = nil
    var systemIcon: String? = nil
    var trailing = false
    var trailingSystemIcon: String? = nil

    var body: some View {
        HStack(spacing: 16) {
            if let icon {
                FalahIcon(name: icon)
            } else if let systemIcon {
                Image(systemName: systemIcon)
                    .font(.system(size: 20))
                    .frame(width: 24, height: 24)
                    .accessibilityHidden(true)
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(title).font(.subheadline.weight(.medium))
                if let subtitle { Text(subtitle).font(.caption).foregroundStyle(.secondary) }
            }
            Spacer(minLength: 8)
            if let trailingSystemIcon {
                Image(systemName: trailingSystemIcon)
                    .font(.system(size: 20))
                    .frame(width: 24, height: 24)
                    .accessibilityHidden(true)
            } else if trailing {
                FalahIcon(name: "ChevronRight", size: 20, mirrorsInRTL: true)
            }
        }
        .foregroundStyle(.primary)
        .padding(15)
        .frame(maxWidth: .infinity, minHeight: 48, alignment: .leading)
        .background(colors.card, in: RoundedRectangle(cornerRadius: 8))
        .shadow(color: .black.opacity(0.10), radius: 2, y: 1)
        .contentShape(Rectangle())
    }
}

struct FalahSettingsChoice: View {
    let title: String
    let selected: Bool
    var subtitle: String?
    var radioOnTrailing: Bool
    let action: () -> Void
    @Environment(\.falahColors) private var colors

    init(_ title: String, selected: Bool, subtitle: String? = nil, radioOnTrailing: Bool = false,
         action: @escaping () -> Void) {
        self.title = title
        self.selected = selected
        self.subtitle = subtitle
        self.radioOnTrailing = radioOnTrailing
        self.action = action
    }

    var body: some View {
        Button(action: action) {
            HStack(spacing: 16) {
                if !radioOnTrailing { radio }
                VStack(alignment: .leading, spacing: 3) {
                    Text(title).font(.subheadline.weight(.medium))
                        .foregroundStyle(selected ? colors.accent : Color.primary)
                    if let subtitle { Text(subtitle).font(.caption).foregroundStyle(.secondary) }
                }
                Spacer(minLength: 0)
                if radioOnTrailing { radio }
            }
            .padding(.horizontal, 8)
            .padding(.vertical, 6)
            .frame(minHeight: 48)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityAddTraits(selected ? .isSelected : [])
    }

    private var radio: some View {
        Image(systemName: selected ? "largecircle.fill.circle" : "circle")
            .font(.system(size: 20))
            .foregroundStyle(selected ? colors.accent : .secondary)
            .accessibilityHidden(true)
    }
}
