import SwiftUI
import UIKit

struct FalahColors {
    private typealias RGB = (light: UInt32, dark: UInt32)

    private struct Palette {
        let background: RGB
        let card: RGB
        let chrome: RGB
        let chromeInk: RGB
        let accent: RGB
        let onAccent: RGB
        let selection: RGB
        let onSelection: RGB
        let countdown: RGB
        let onCountdown: RGB
    }

    static let accents = [
        "themeDefault", "themeEmerald", "themeRed", "themePurple", "themeViolet", "themeYellow", "themeMono"
    ]

    let key: String
    private let palette: Palette
    var hasDarkChrome: Bool { key == "themeDefault" }

    init(key: String = "themeDefault") {
        self.key = Self.palettes[key] == nil ? "themeDefault" : key
        palette = Self.palettes[key] ?? Self.defaultPalette
    }

    var background: Color { adaptive(palette.background) }
    var card: Color { adaptive(palette.card) }
    var chrome: Color { adaptive(palette.chrome) }
    var chromeInk: Color { adaptive(palette.chromeInk) }
    var accent: Color { adaptive(palette.accent) }
    var onAccent: Color { adaptive(palette.onAccent) }
    var selection: Color { adaptive(palette.selection) }
    var onSelection: Color { adaptive(palette.onSelection) }
    var countdown: Color { adaptive(palette.countdown) }
    var onCountdown: Color { adaptive(palette.onCountdown) }

    var chromeAccent: Color { hasDarkChrome ? Self.color(0xF0BF70) : accent }
    var surfaceContainer: Color { hasDarkChrome ? adaptive((0xF5E8D8, 0x3C1521)) : chrome }

    struct WidgetColors {
        let background: Color
        let ink: Color
        let activeInk: Color
    }

    func widgetColors(dark: Bool) -> WidgetColors {
        let background = hasDarkChrome ? (light: UInt32(0xF5E8D8), dark: UInt32(0x3C1521)) : palette.chrome
        let ink = hasDarkChrome ? (light: UInt32(0x301B19), dark: UInt32(0xFFECEB)) : palette.chromeInk
        return WidgetColors(
            background: resolved(background, dark: dark), ink: resolved(ink, dark: dark),
            activeInk: resolved(palette.accent, dark: dark)
        )
    }

    func countdownWidgetColors(dark: Bool) -> (background: Color, ink: Color) {
        (resolved(palette.countdown, dark: dark), resolved(palette.onCountdown, dark: dark))
    }

    private func adaptive(_ rgb: RGB) -> Color {
        Color(uiColor: UIColor { traits in Self.uiColor(traits.userInterfaceStyle == .dark ? rgb.dark : rgb.light) })
    }

    private func resolved(_ rgb: RGB, dark: Bool) -> Color {
        Self.color(dark ? rgb.dark : rgb.light)
    }

    private static func color(_ rgb: UInt32) -> Color {
        Color(uiColor: uiColor(rgb))
    }

    private static func uiColor(_ rgb: UInt32) -> UIColor {
        UIColor(
            red: CGFloat((rgb >> 16) & 255) / 255,
            green: CGFloat((rgb >> 8) & 255) / 255,
            blue: CGFloat(rgb & 255) / 255,
            alpha: 1
        )
    }

    private static let defaultPalette = Palette(
        background: (0xFCF7EF, 0x230A12), card: (0xFFFDF8, 0x2B0E17),
        chrome: (0x501522, 0x3C1521), chromeInk: (0xFFF2DF, 0xFFECEB),
        accent: (0x805015, 0xF0BF71), onAccent: (0xFFFFFF, 0x3D250D),
        selection: (0xF2DEDB, 0x661F34), onSelection: (0x491B25, 0xFFE1E7),
        countdown: (0xF8DBA7, 0x5E3815), onCountdown: (0x361E05, 0xFFE1AA)
    )

    private static let palettes: [String: Palette] = [
        "themeDefault": defaultPalette,
        "themeEmerald": Palette(
            background: (0xF2F2F2, 0x101010), card: (0xFFFFFF, 0x1A1A1A),
            chrome: (0xFFFFFF, 0x242424), chromeInk: (0x1B1B1F, 0xE5E5E5),
            accent: (0x008B5B, 0x5FE0AA), onAccent: (0xFFFFFF, 0x002116),
            selection: (0xB8F4FC, 0x004E59), onSelection: (0x001F24, 0xB8F4FC),
            countdown: (0xB8F2D7, 0x005C3D), onCountdown: (0x002116, 0xB8F2D7)
        ),
        "themeRed": Palette(
            background: (0xFFF4F2, 0x140F0E), card: (0xFFFFFF, 0x211917),
            chrome: (0xFFFFFF, 0x2A201E), chromeInk: (0x221919, 0xF0E0DD),
            accent: (0xB3261E, 0xFFB4A8), onAccent: (0xFFFFFF, 0x690003),
            selection: (0xFFDAD5, 0x6B3C37), onSelection: (0x3A1F1B, 0xFFDAD5),
            countdown: (0xFFDAD4, 0x8C1D18), onCountdown: (0x410001, 0xFFDAD4)
        ),
        "themePurple": Palette(
            background: (0xFFF5FA, 0x140D12), card: (0xFFFFFF, 0x21171D),
            chrome: (0xFFFFFF, 0x2A1D25), chromeInk: (0x251821, 0xF2E0EA),
            accent: (0xD14BA5, 0xFFA7DF), onAccent: (0xFFFFFF, 0x5A003F),
            selection: (0xFFDDF4, 0x633550), onSelection: (0x35112E, 0xFFDDF4),
            countdown: (0xFFD9F2, 0x7A1E63), onCountdown: (0x3B002B, 0xFFD9F2)
        ),
        "themeViolet": Palette(
            background: (0xF7F2FF, 0x140F1A), card: (0xFFFFFF, 0x201728),
            chrome: (0xFFFFFF, 0x2B2034), chromeInk: (0x24182F, 0xF0DFFF),
            accent: (0x7C4DFF, 0xD7BAFF), onAccent: (0xFFFFFF, 0x4A187F),
            selection: (0xF0E4FF, 0x6B42A5), onSelection: (0x32005A, 0xF0E4FF),
            countdown: (0xEBDDFF, 0x62359A), onCountdown: (0x2E0052, 0xEBDDFF)
        ),
        "themeYellow": Palette(
            background: (0xF6EBDD, 0x1E1712), card: (0xFFF8EF, 0x2A211A),
            chrome: (0xF9F0E5, 0x342920), chromeInk: (0x2F241B, 0xF0E2D3),
            accent: (0x7B5A3A, 0xD8B58E), onAccent: (0xFFFFFF, 0x422D19),
            selection: (0xF5E4D3, 0x644A38), onSelection: (0x352216, 0xF5E4D3),
            countdown: (0xF0DEC9, 0x5A412C), onCountdown: (0x2E1D10, 0xF0DEC9)
        ),
        "themeMono": Palette(
            background: (0xF2F2F2, 0x000000), card: (0xFFFFFF, 0x000000),
            chrome: (0xFFFFFF, 0x141414), chromeInk: (0x272727, 0xE0E0E0),
            accent: (0x616161, 0xBDBDBD), onAccent: (0xFFFFFF, 0x000000),
            selection: (0xE5E5E5, 0x1F1F1F), onSelection: (0x272727, 0xDADADA),
            countdown: (0xDCDCDC, 0x2A2A2A), onCountdown: (0x272727, 0xE5E5E5)
        ),
    ]
}

private struct FalahColorsKey: EnvironmentKey {
    static let defaultValue = FalahColors()
}

extension EnvironmentValues {
    var falahColors: FalahColors {
        get { self[FalahColorsKey.self] }
        set { self[FalahColorsKey.self] = newValue }
    }
}
