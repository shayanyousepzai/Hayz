// "Mist" look (D-059): a dark, smoky screen with a grey-green haze from the top and a thin beam of
// light, frosted panes, white pill buttons and a pale lime highlight. Dark is the main look; the light
// one is the same idea in daylight (D-053). No purple. Details: branding/screen-designs/DESIGN-LOOK.md.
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
    /// The haze behind the panes: the top haze in three steps, a low glow, then the warm and cool
    /// ends of the beam of light.
    let glows: [Color]
    /// The sheen of a pane from top to bottom (`surface` is its lowest part), and the light around it.
    let glassTop, glassLow, glow: Color
    let text, textMuted, primary, onPrimary, success, warning, error: Color
    /// The pale lime highlight: a few words, the chosen tab and small marks. Never a fill behind text.
    let accent: Color
    let outline: Color
    /// True for the dark screen, which gets the cat's pale outline and softer white light.
    let dark: Bool

    static let light = Brand(
        background: Color(argb: 0xFFE6EAE7), surface: Color(argb: 0x80FFFFFF), surfaceAlt: Color(argb: 0x1F3E4943),
        solid: Color(argb: 0xFFFFFFFF), edge: Color(argb: 0xFFFFFFFF), edgeFaint: Color(argb: 0x40708078),
        glows: [0xFFFFFFFF, 0xFFCAD5CE, 0x00E6EAE7, 0x33C9DA8A, 0x66FFCF6B, 0x6680CCE6].map { Color(argb: $0) },
        glassTop: Color(argb: 0xD9FFFFFF), glassLow: Color(argb: 0x66FFFFFF), glow: Color(argb: 0x80FFFFFF),
        text: Color(argb: 0xFF121413), textMuted: Color(argb: 0xFF525A55), primary: Color(argb: 0xFF121413),
        onPrimary: Color(argb: 0xFFFFFFFF), success: Color(argb: 0xFF1F7345), warning: Color(argb: 0xFF7F5000),
        error: Color(argb: 0xFFB3261E), accent: Color(argb: 0xFF4E5C0E), outline: Color(argb: 0x26000000), dark: false)

    static let dark = Brand(
        background: Color(argb: 0xFF0D0F0E), surface: Color(argb: 0x14FFFFFF), surfaceAlt: Color(argb: 0x24FFFFFF),
        solid: Color(argb: 0xFF1A1E1C), edge: Color(argb: 0x40FFFFFF), edgeFaint: Color(argb: 0x14FFFFFF),
        glows: [0xFF7E9186, 0xFF3E4943, 0x001B1F1D, 0x1FB8D4A0, 0x8CFFD678, 0x8C8CDCF0].map { Color(argb: $0) },
        glassTop: Color(argb: 0x4796AAA0), glassLow: Color(argb: 0x1FFFFFFF), glow: Color(argb: 0x14E6F5EB),
        text: Color(argb: 0xFFF1F4F2), textMuted: Color(argb: 0xFFA3ABA6), primary: Color(argb: 0xFFF7F8F6),
        onPrimary: Color(argb: 0xFF0D0F0E), success: Color(argb: 0xFF8FDCA8), warning: Color(argb: 0xFFF0C46A),
        error: Color(argb: 0xFFFF9A91), accent: Color(argb: 0xFFE3F0A0), outline: Color(argb: 0x29FFFFFF), dark: true)
}

private struct BrandKey: EnvironmentKey { static let defaultValue = Brand.dark }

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

    // Mist titles are thin IBM Plex Sans (D-059).
    static let headlineLarge = plex("Light", 34, .largeTitle)
    static let headlineMedium = plex("Light", 28, .title)
    static let headlineSmall = plex("Light", 24, .title2)
    static let titleLight = plex("Light", 22, .title3)
    /// The lower-case "hayz" beside the Ear wave mark.
    static let wordmark = grotesk(22, .title3)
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
