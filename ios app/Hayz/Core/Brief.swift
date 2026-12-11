// The morning brief ("good morning"): the date, the weather, today's reminders, open list items and
// the newest note. Everything but the weather comes from the phone itself. The weather comes from
// Open-Meteo (open-meteo.com): free, no key and no account. Only the city name (to find it) and then
// its position are sent, and only while the AI switch is on (D-060, FR-14).
// Mirrors android/.../brief/Brief.kt and Weather.kt.

import Foundation

/// A reminder due today.
struct TodayReminder: Equatable {
    let text: String
    let at: Int64
}

/// What the phone knows for the brief. `openItems` is how many items are still open on each list.
struct BriefFacts: Equatable {
    let reminders: [TodayReminder]
    let openItems: [(list: String, count: Int)]
    let newestNote: String?

    static func == (a: BriefFacts, b: BriefFacts) -> Bool {
        a.reminders == b.reminders && a.newestNote == b.newestNote
            && a.openItems.map(\.list) == b.openItems.map(\.list) && a.openItems.map(\.count) == b.openItems.map(\.count)
    }
}

/// What came of asking for the weather. Temperatures in °C; `rainChance` in percent.
enum WeatherAnswer: Equatable {
    case report(place: String, now: Int, low: Int, high: Int, rainChance: Int?, sky: String)
    /// No city has been set yet.
    case noCity
    /// The AI switch is off, and with it every network request (FR-14).
    case offline
    /// The weather service could not be reached or gave nothing usable.
    case unreachable
}

enum CityAnswer: Equatable {
    case saved(String)
    case notFound, offline, unreachable
}

/// A place found for the weather.
struct Place: Codable, Equatable {
    let label: String
    let latitude: Double
    let longitude: Double
}

private func english(_ shape: String, _ zone: TimeZone) -> DateFormatter {
    let format = DateFormatter()
    format.locale = Locale(identifier: "en_US_POSIX")
    format.timeZone = zone
    format.dateFormat = shape
    format.amSymbol = "AM"
    format.pmSymbol = "PM"
    return format
}

private let maxListed = 5

/// "Good morning" before noon, then afternoon and evening.
func greeting(_ now: Date, zone: TimeZone) -> String {
    switch calendar(zone).component(.hour, from: now) {
    case 4...11: return "Good morning"
    case 12...16: return "Good afternoon"
    default: return "Good evening"
    }
}

/// The weather as a sentence, or how to get it.
func weatherText(_ answer: WeatherAnswer) -> String {
    switch answer {
    case let .report(place, now, low, high, rain, sky):
        var text = "In \(place) it’s \(now)°C and \(sky). Today \(low)° to \(high)°"
        if let rain { text += ", with a \(rain)% chance of rain" }
        return text + "."
    case .noCity: return "For the weather, say “my weather city is” and your city."
    case .offline: return "The weather needs the internet, so it’s off while the AI switch is off."
    case .unreachable: return "The weather service didn’t answer just now."
    }
}

/// The reply to setting the weather city.
func cityText(_ answer: CityAnswer, asked: String) -> String {
    switch answer {
    case let .saved(place): return "Weather city set to \(place). Only the city goes to Open-Meteo, a free weather service."
    case .notFound: return "I couldn’t find a place called \(asked). Try its full name, like “New Delhi”."
    case .offline: return "Finding the city needs the internet, so it can’t be set while the AI switch is off."
    case .unreachable: return "The weather service didn’t answer, so the city wasn’t set. Try again in a bit."
    }
}

/// The first line of a text, cut to 80 characters.
func firstLine(_ text: String) -> String {
    let line = text.components(separatedBy: .newlines).first ?? ""
    return line.count > 80 ? String(line.prefix(79)) + "…" : line
}

/// The whole brief, as it is shown and read aloud.
func briefText(_ now: Date, zone: TimeZone, facts: BriefFacts?, weather: WeatherAnswer) -> String {
    var text = "\(greeting(now, zone: zone))! It’s \(english("EEEE, d MMMM", zone).string(from: now))."
    text += "\n" + weatherText(weather)
    guard let facts else { return text + "\nYour reminders and lists couldn’t be read just now." }
    let later = facts.reminders.filter { $0.at > millisOf(now) }.sorted { $0.at < $1.at }
    if later.isEmpty {
        text += "\nNo more reminders today."
    } else {
        text += "\n" + (later.count == 1 ? "1 reminder today:" : "\(later.count) reminders today:")
        let clock = english("h:mm a", zone)
        for reminder in later.prefix(maxListed) { text += "\n• \(clock.string(from: dateOf(reminder.at))), \(reminder.text)" }
        if later.count > maxListed { text += "\n• and \(later.count - maxListed) more" }
    }
    let lists = facts.openItems.filter { $0.count > 0 }
    if !lists.isEmpty { text += "\nOn your lists: " + lists.map { "\($0.count) on \($0.list)" }.joined(separator: ", ") + "." }
    if let note = facts.newestNote { text += "\nNewest note: \(firstLine(note))" }
    return text
}

// MARK: - Open-Meteo

/// The address that looks up a city by name.
func placeSearchURL(_ city: String) -> URL? {
    var parts = URLComponents(string: "https://geocoding-api.open-meteo.com/v1/search")
    parts?.queryItems = [URLQueryItem(name: "count", value: "1"), URLQueryItem(name: "language", value: "en"),
                         URLQueryItem(name: "format", value: "json"), URLQueryItem(name: "name", value: tidied(city))]
    return parts?.url
}

/// The address of today's weather at a place, in its own time zone.
func forecastURL(_ place: Place) -> URL? {
    URL(string: String(format: "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f"
        + "&current=temperature_2m,weather_code"
        + "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max"
        + "&timezone=auto&forecast_days=1", locale: Locale(identifier: "en_US_POSIX"), place.latitude, place.longitude))
}

// Its answers are outside data, so nothing about their shape is assumed.
private func object(_ body: Data) -> [String: Any]? { (try? JSONSerialization.jsonObject(with: body)) as? [String: Any] }
private func text(_ value: Any?) -> String? {
    guard let words = value as? String else { return nil }
    let clean = tidied(words)
    return clean.isEmpty ? nil : clean
}
private func number(_ value: Any?) -> Double? {
    guard let found = value as? NSNumber, CFGetTypeID(found) != CFBooleanGetTypeID() else { return nil }
    let value = found.doubleValue
    return value.isFinite ? value : nil
}
private func first(_ value: Any?) -> Any? { (value as? [Any])?.first }

/// The first place in a search answer, or nil if none was found or the answer is not usable.
func placeFrom(_ body: Data) -> Place? {
    guard let found = first(object(body)?["results"]) as? [String: Any], let name = text(found["name"]),
          let latitude = number(found["latitude"]), (-90...90).contains(latitude),
          let longitude = number(found["longitude"]), (-180...180).contains(longitude) else { return nil }
    let country = text(found["country"])
    let label = ([name] + (country.map { $0 == name ? [] : [$0] } ?? [])).joined(separator: ", ")
    return Place(label: String(label.prefix(80)), latitude: latitude, longitude: longitude)
}

/// Today's weather from a forecast answer, or nil if it is not usable.
func reportFrom(_ body: Data, place: String) -> WeatherAnswer? {
    guard let root = object(body), let current = root["current"] as? [String: Any],
          let daily = root["daily"] as? [String: Any], let now = number(current["temperature_2m"]),
          let high = number(first(daily["temperature_2m_max"])), let low = number(first(daily["temperature_2m_min"]))
    else { return nil }
    let code = number(current["weather_code"]).map { Int($0) }
    let rain = number(first(daily["precipitation_probability_max"])).map { min(max(Int($0.rounded()), 0), 100) }
    return .report(place: place, now: Int(now.rounded()), low: Int(low.rounded()), high: Int(high.rounded()),
                   rainChance: rain, sky: skyWords(code))
}

/// The WMO weather code Open-Meteo gives, in words.
func skyWords(_ code: Int?) -> String {
    switch code {
    case 0?: return "clear"
    case 1?: return "mostly clear"
    case 2?: return "partly cloudy"
    case 3?: return "cloudy"
    case 45?, 48?: return "foggy"
    case 51?, 53?, 55?, 56?, 57?: return "drizzly"
    case 61?, 63?, 66?, 80?, 81?: return "rainy"
    case 65?, 67?, 82?: return "raining hard"
    case 71?, 73?, 75?, 77?, 85?, 86?: return "snowy"
    case 95?, 96?, 99?: return "stormy"
    default: return "as forecast"
    }
}
