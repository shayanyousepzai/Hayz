// The "Glass" look (D-048, D-051, D-054, D-055): glowing see-through panes over soft shapes. White
// glass in light mode, black glass in dark mode. Light until another is chosen (D-053). No purple.
// Colours copied from android/.../ui/theme/Color.kt; fonts as D-042.

import SwiftUI
import UIKit

extension Color {
    /// Written as in Android: 0xAARRGGBB.
    init(argb: UInt32) {
        self.init(.sRGB, red: Double((argb >> 16) & 0xFF) / 255, green: Double((argb >> 8) & 0xFF) / 255,
                  blue: Double(argb & 0xFF) / 255, opacity: Double((argb >> 24) & 0xFF) / 255)
    }
}

struct Brand {
    let background, surface, surfaceAlt, solid, edge, edgeFaint: Color
    /// Soft shapes behind the glass: they are what shows through it.
    let glows: [Color]
    /// The sheen of a pane from top to bottom (`surface` is its lowest part), and the light around it.
    let glassTop, glassLow, glow: Color
    let text, textMuted, primary, onPrimary, success, warning, error: Color
    /// True for the dark screen, which gets the cat's pale outline and softer white light.
    let dark: Bool

    static let light = Brand(
        background: Color(argb: 0xFFD7DEE7), surface: Color(argb: 0x70FFFFFF), surfaceAlt: Color(argb: 0x1F52668A),
        solid: Color(argb: 0xFFFFFFFF), edge: Color(argb: 0xFFFFFFFF), edgeFaint: Color(argb: 0x45788AA6),
        glows: [0xCCFFFFFF, 0xFF9FC3DD, 0xFFA3AFC4, 0x99FFFFFF, 0xFFBFE3EC, 0xFFAEB9CB].map { Color(argb: $0) },
        glassTop: Color(argb: 0xCCFFFFFF), glassLow: Color(argb: 0x33FFFFFF), glow: Color(argb: 0xA6FFFFFF),
        text: Color(argb: 0xFF141416), textMuted: Color(argb: 0xFF57585C), primary: Color(argb: 0xFF1C1C1E),
        onPrimary: Color(argb: 0xFFFFFFFF), success: Color(argb: 0xFF1F7345), warning: Color(argb: 0xFF7F5000),
        error: Color(argb: 0xFFB3261E), dark: false)

    static let dark = Brand(
        background: Color(argb: 0xFF000000), surface: Color(argb: 0x0DFFFFFF), surfaceAlt: Color(argb: 0x26FFFFFF),
        solid: Color(argb: 0xFF161618), edge: Color(argb: 0x38FFFFFF), edgeFaint: Color(argb: 0x0DFFFFFF),
        glows: [0x1EFFFFFF, 0x2A4E86AA, 0x145C6B80, 0x11FFFFFF, 0x1C3F8C99, 0x1966758C].map { Color(argb: $0) },
        glassTop: Color(argb: 0x17FFFFFF), glassLow: Color(argb: 0x08FFFFFF), glow: Color(argb: 0x0FCFE8FF),
        text: Color(argb: 0xFFF4F4F5), textMuted: Color(argb: 0xFFA6A7AB), primary: Color(argb: 0xFFF4F4F5),
        onPrimary: Color(argb: 0xFF141416), success: Color(argb: 0xFF7CD6A2), warning: Color(argb: 0xFFF0BE6A),
        error: Color(argb: 0xFFFF9A91), dark: true)
}

private struct BrandKey: EnvironmentKey { static let defaultValue = Brand.light }

extension EnvironmentValues {
    var brand: Brand {
        get { self[BrandKey.self] }
        set { self[BrandKey.self] = newValue }
    }
}

/// The type scale of the Android app. Sizes grow with the phone's text size setting.
enum Face {
    private static func plex(_ weight: String, _ size: CGFloat, _ style: Font.TextStyle) -> Font {
        .custom("IBMPlexSans-\(weight)", size: size, relativeTo: style)
    }
    private static func grotesk(_ size: CGFloat, _ style: Font.TextStyle) -> Font {
        .custom("SpaceGrotesk-Light_Medium", size: size, relativeTo: style)
    }

    static let headlineMedium = grotesk(28, .title)
    static let headlineSmall = grotesk(24, .title2)
    static let titleLarge = plex("SemiBold", 20, .title3)
    static let titleMedium = plex("SemiBold", 16, .headline)
    static let titleSmall = plex("SemiBold", 14, .subheadline)
    static let bodyLarge = plex("Regular", 16, .body)
    static let bodyMedium = plex("Regular", 14, .callout)
    static let bodySmall = plex("Regular", 12, .caption)
    static let labelLarge = plex("Medium", 15, .subheadline)
    static let labelMedium = plex("Medium", 13, .footnote)
    static let labelSmall = plex("Medium", 11, .caption2)
    static let mono = Font.custom("IBMPlexMono-Regular", size: 13, relativeTo: .footnote)
    static let monoLarge = Font.custom("IBMPlexMono-Regular", size: 24, relativeTo: .title2)
}

/// A picture that comes with the app.
func picture(_ name: String) -> Image {
    Image(uiImage: UIImage(named: name) ?? UIImage())
}
