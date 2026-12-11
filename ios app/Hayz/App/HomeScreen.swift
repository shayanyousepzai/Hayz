// Home and Tools. Mirrors android/.../ui/home/HomeScreen.kt and ui/tools/ToolsScreen.kt.

import SwiftUI
import UIKit

/// A shortcut: it puts `words` in the message box, or opens Notes when there are none.
struct Shortcut: Identifiable {
    let icon: String
    let label: String
    let words: String?
    var id: String { label }
}

let ideas = [
    Shortcut(icon: "note.text", label: "Summarize this page", words: "Summarize this: "),
    Shortcut(icon: "calendar", label: "Plan my day", words: "Plan my day"),
    Shortcut(icon: "music.note", label: "Play some music", words: "Open Spotify"),
    Shortcut(icon: "play.rectangle", label: "Open YouTube", words: "Open YouTube"),
]

let quickTools = [
    Shortcut(icon: "timer", label: "Timer", words: "Set a timer for "),
    Shortcut(icon: "note.text", label: "Notes", words: nil),
    Shortcut(icon: "character.bubble", label: "Translate", words: "Translate to English: "),
    Shortcut(icon: "plus.forwardslash.minus", label: "Calculator", words: "Calculate "),
]

/// Where the app opens: the cat peeking over the greeting card, ideas, your day, quick tools.
struct HomeScreen: View {
    @Environment(\.brand) private var brand
    @Bindable var model: AppModel
    let keyboardUp: Bool

    private var ready: Bool { model.status != .aiOff && model.status != .setupNeeded }

    var body: some View {
        ScreenBase(underBar: !keyboardUp) {
            ScrollView {
                VStack(spacing: 10) {
                    header
                    greetingCard
                    if ready { ideaGrid }
                    YourDay()
                    tools
                }
                // Room for the light around the panes.
                .padding(.horizontal, glowRoom).padding(.vertical, 6)
            }
            .padding(.horizontal, -glowRoom)
            .scrollIndicators(.hidden)
            .scrollDismissesKeyboard(.interactively)
            .contentMargins(.bottom, keyboardUp ? 0 : barRoom, for: .scrollContent)
        }
    }

    private var header: some View {
        HStack(spacing: 8) {
            // The Ear wave mark and the wordmark (D-063).
            Wordmark()
            Spacer()
            // Only speaks up when something needs attention.
            if model.status != .online { StatusChip(status: model.status) }
            RoundButton(icon: "gearshape", label: "Profile") { model.open(.settings) }
        }
    }

    private var greetingCard: some View {
        VStack(spacing: 0) {
            // The cat peeks over the card, with a speech bubble beside it.
            HStack(alignment: .top, spacing: 0) {
                Cat(width: 232)
                // The cat speaks up only when it is doing something or something went wrong.
                if model.mood.pose != .idle {
                    Text(model.mood.words).font(Face.labelLarge)
                        .padding(.horizontal, 14).padding(.vertical, 9)
                        .glass(UnevenRoundedRectangle(topLeadingRadius: 18, bottomLeadingRadius: 4,
                                                      bottomTrailingRadius: 18, topTrailingRadius: 18))
                        .padding(.top, 12)
                }
                Spacer(minLength: 0)
            }
            .padding(.leading, 30)
            .offset(y: 6)
            .zIndex(1)
            GlassCard(padding: 16, gap: 6) {
                Text(Words.greeting(hour: Calendar.current.component(.hour, from: Date()))).font(Face.headlineMedium)
                switch model.status {
                case .aiOff: AiOffNote { model.open(.settings) }
                case .setupNeeded: MainButton(title: "Finish setup") { model.openSetup() }
                default: Composer(model: model, home: true)
                }
            }
        }
    }

    /// The ideas as one frosted card on a small stack of others (D-059): "I can help you" with a
    /// pale lime line under it, then one row for each idea. A tap puts the idea's words in the box.
    private var ideaGrid: some View {
        ZStack(alignment: .top) {
            // The edges of the cards behind, peeking out above this one.
            ForEach([CGSize(width: 22, height: 14), CGSize(width: 11, height: 7)], id: \.width) { edge in
                RoundedRectangle(cornerRadius: 26, style: .continuous).fill(.clear)
                    .frame(height: 40)
                    .glass(RoundedRectangle(cornerRadius: 26, style: .continuous))
                    .padding(.horizontal, edge.width)
                    .offset(y: -edge.height)
            }
            GlassCard(padding: 16, gap: 8) {
                VStack(alignment: .leading, spacing: 0) {
                    Text("I can help you").font(Face.titleLight)
                    Text("get things done").font(Face.titleLight).foregroundStyle(brand.accent)
                }
                .padding(.leading, 4).padding(.bottom, 6)
                ForEach(ideas) { idea in
                    Button {
                        // Never overwrites something already typed.
                        if tidied(model.draft).isEmpty { model.draft = idea.words ?? "" }
                    } label: {
                        HStack(spacing: 12) {
                            Text(idea.label).font(Face.bodyLarge).frame(maxWidth: .infinity, alignment: .leading)
                            Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold))
                                .frame(width: 30, height: 30)
                                .overlay(Circle().strokeBorder(brand.outline, lineWidth: 1))
                        }
                        .padding(.leading, 14).padding(.trailing, 8).padding(.vertical, 8)
                        .frame(minHeight: 48)
                        .background(RoundedRectangle(cornerRadius: 16, style: .continuous).fill(brand.surface))
                        .overlay(RoundedRectangle(cornerRadius: 16, style: .continuous).strokeBorder(brand.outline, lineWidth: 1))
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
        .padding(.top, 14)
    }

    private var tools: some View {
        GlassCard(padding: 14, gap: 8) {
            Text("Quick Tools").font(Face.titleMedium)
            HStack(spacing: 0) {
                ForEach(quickTools) { tool in
                    Button {
                        if let words = tool.words {
                            if !ready {
                                model.open(.tools)
                            } else if tidied(model.draft).isEmpty {
                                model.draft = words
                            }
                        } else {
                            model.open(.notes)
                        }
                    } label: {
                        VStack(spacing: 4) {
                            Image(systemName: tool.icon).font(.system(size: 20))
                                .frame(width: 48, height: 48).glass(Circle())
                            Text(tool.label).font(Face.labelSmall).lineLimit(1).minimumScaleFactor(0.7)
                        }
                        .frame(maxWidth: .infinity)
                        .contentShape(Rectangle())
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }
}

/// Today's date and a way into the phone's calendar. Hayz does not read the calendar.
private struct YourDay: View {
    @Environment(\.brand) private var brand
    @Environment(\.openURL) private var openURL
    @State private var missing = false

    var body: some View {
        Button {
            if let url = URL(string: "calshow://") {
                openURL(url) { opened in missing = !opened }
            }
        } label: {
            GlassCard(padding: 14, gap: 8) {
                HStack {
                    Text("Your Day").font(Face.titleMedium)
                    Spacer()
                    Text("View all  →").font(Face.labelMedium)
                }
                HStack(spacing: 10) {
                    VStack(spacing: 0) {
                        Text(today("d")).font(Face.headlineSmall)
                        Text(today("MMM")).font(Face.labelMedium)
                    }
                    .padding(.horizontal, 16).padding(.vertical, 8)
                    .glass(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    Text(missing ? "No calendar app found." : "Open your calendar").font(Face.labelLarge)
                        .padding(.horizontal, 16).padding(.vertical, 10)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(RoundedRectangle(cornerRadius: 18, style: .continuous).fill(brand.surfaceAlt))
                }
            }
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }

    private func today(_ shape: String) -> String {
        let format = DateFormatter()
        format.locale = Locale(identifier: "en_US_POSIX")
        format.dateFormat = shape
        return format.string(from: Date())
    }
}

struct IdeaTile: View {
    @Environment(\.brand) private var brand
    let idea: Shortcut
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: idea.icon).frame(width: 22).foregroundStyle(brand.accent)
                Text(idea.label).font(Face.labelLarge).multilineTextAlignment(.leading)
                Spacer(minLength: 0)
            }
            .padding(.horizontal, 16).padding(.vertical, 10)
            .frame(maxWidth: .infinity, minHeight: 56, maxHeight: .infinity)
            .glass(RoundedRectangle(cornerRadius: 24, style: .continuous))
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}

// Reminders, Memory, Lists and Photo open their screens, like Notes. The brief puts its words in the box.
private let screenTools: [(Shortcut, Screen)] = [
    (Shortcut(icon: "alarm", label: "Reminders", words: nil), .reminders),
    (Shortcut(icon: "lock", label: "Memory", words: nil), .memory),
    (Shortcut(icon: "checklist", label: "Lists", words: nil), .lists),
    (Shortcut(icon: "camera", label: "Ask about a photo", words: nil), .photo),
]
private let brief = Shortcut(icon: "sun.max", label: "Morning brief", words: "Good morning")

/// Every shortcut in one place.
struct ToolsScreen: View {
    let model: AppModel

    var body: some View {
        ScreenBase(underBar: true) {
            BackBar(title: "Tools") { model.back() }
            ScrollingBody {
                LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible())], spacing: 16) {
                    ForEach(screenTools, id: \.0.label) { entry in
                        IdeaTile(idea: entry.0) { model.open(entry.1) }
                    }
                    IdeaTile(idea: brief) {
                        if tidied(model.draft).isEmpty { model.draft = brief.words ?? "" }
                        model.goHome()
                    }
                    ForEach(quickTools + ideas) { tool in
                        IdeaTile(idea: tool) {
                            if let words = tool.words {
                                if tidied(model.draft).isEmpty { model.draft = words }
                                model.goHome()
                            } else {
                                model.open(.notes)
                            }
                        }
                    }
                }
            }
            .contentMargins(.bottom, barRoom, for: .scrollContent)
        }
    }
}
