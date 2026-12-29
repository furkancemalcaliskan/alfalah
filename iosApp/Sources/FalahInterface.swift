import AlFalah
import SwiftUI

struct FalahIcon: View {
    let name: String
    var size: CGFloat = 24
    var mirrorsInRTL = false
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        Image(name)
            .renderingMode(.template)
            .resizable()
            .scaledToFit()
            .frame(width: size, height: size)
            .scaleEffect(x: mirrorsInRTL && direction == .rightToLeft ? -1 : 1, y: 1)
            .accessibilityHidden(true)
    }
}

struct FalahTopBar: View {
    let title: String
    var backLabel: String?
    var back: (() -> Void)?
    @Environment(\.falahColors) private var colors

    var body: some View {
        HStack(spacing: 4) {
            if let back, let backLabel {
                Button(action: back) {
                    FalahIcon(name: "Back", mirrorsInRTL: true)
                        .frame(width: 48, height: 48)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(backLabel)
            }
            Text(title)
                .font(.title3.weight(.medium))
                .lineLimit(1)
                .accessibilityAddTraits(.isHeader)
                .padding(.leading, back == nil ? 16 : 0)
            Spacer(minLength: 12)
        }
        .frame(minHeight: 56)
        .foregroundStyle(colors.chromeInk)
        .background(colors.chrome.ignoresSafeArea(edges: .top))
        .shadow(color: .black.opacity(0.15), radius: 2, y: 2)
    }
}

struct FalahPillStyle: ButtonStyle {
    var tonal = false
    @Environment(\.falahColors) private var colors
    @Environment(\.isEnabled) private var enabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(.subheadline.weight(.medium))
            .multilineTextAlignment(.center)
            .padding(.horizontal, 24)
            .padding(.vertical, 10)
            .frame(minHeight: 44)
            .foregroundStyle(tonal ? colors.onSelection : colors.onAccent)
            .background(tonal ? colors.selection : colors.accent, in: Capsule())
            .opacity(enabled ? (configuration.isPressed ? 0.78 : 1) : 0.45)
    }
}

struct FalahSearchField: View {
    @Binding var query: String
    let placeholder: String
    let clearLabel: String
    @FocusState private var focused: Bool
    @Environment(\.falahColors) private var colors

    var body: some View {
        HStack(spacing: 8) {
            FalahIcon(name: "Search", size: 20).foregroundStyle(.secondary)
            TextField(placeholder, text: $query)
                .font(.subheadline)
                .focused($focused)
                .autocorrectionDisabled()
                .submitLabel(.search)
                .onSubmit { focused = false }
            if !query.isEmpty {
                Button {
                    query = ""
                } label: {
                    FalahIcon(name: "Close", size: 18)
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(clearLabel)
            }
        }
        .padding(.horizontal, 12)
        .frame(minHeight: 48)
        .background(focused ? colors.background : colors.card, in: RoundedRectangle(cornerRadius: 12))
        .overlay {
            RoundedRectangle(cornerRadius: 12)
                .strokeBorder(focused ? colors.accent : .secondary.opacity(0.35))
        }
    }
}

struct FalahChoiceDialog<Content: View>: View {
    let title: String
    let closeLabel: String
    let close: () -> Void
    @ViewBuilder let content: Content
    @Environment(\.falahColors) private var colors

    var body: some View {
        ZStack {
            Color.black.opacity(0.40)
                .ignoresSafeArea()
                .onTapGesture(perform: close)
                .accessibilityHidden(true)
            VStack(alignment: .leading, spacing: 12) {
                Text(title).font(.title2).accessibilityAddTraits(.isHeader)
                content
                Button(closeLabel, action: close)
                    .font(.subheadline.weight(.medium))
                    .tint(colors.accent)
                    .frame(minHeight: 44)
                    .frame(maxWidth: .infinity, alignment: .trailing)
            }
            .padding(20)
            .frame(maxWidth: 430)
            .background(colors.surfaceContainer, in: RoundedRectangle(cornerRadius: 24))
            .padding(20)
            .accessibilityAddTraits(.isModal)
            .accessibilityAction(.escape, close)
        }
    }
}
