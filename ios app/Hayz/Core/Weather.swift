// The phone side of the weather: the city is kept in the app's small settings file (left out of
// backups), and Open-Meteo is asked over https. Only the city name, and then its position, are sent,
// and nothing at all while the AI switch is off (FR-14). Mirrors android/.../brief/PhoneWeather.kt.

import Foundation

@MainActor
final class WeatherService {
    private let settings: FileSmallSettings
    private let online: () -> Bool
    private let fetch: (URL) async -> Data?

    init(settings: FileSmallSettings, online: @escaping () -> Bool, fetch: ((URL) async -> Data?)? = nil) {
        self.settings = settings
        self.online = online
        self.fetch = fetch ?? WeatherService.get
    }

    func today() async -> WeatherAnswer {
        guard let place = settings.read().place else { return .noCity }
        if !online() { return .offline }
        guard let url = forecastURL(place), let body = await fetch(url) else { return .unreachable }
        return reportFrom(body, place: place.label) ?? .unreachable
    }

    func setCity(_ city: String) async -> CityAnswer {
        if !online() { return .offline }
        guard let url = placeSearchURL(city), let body = await fetch(url) else { return .unreachable }
        guard let place = placeFrom(body) else { return .notFound }
        settings.update { $0.place = place }
        return .saved(place.label)
    }

    // Far more than Open-Meteo sends for one day; a limit so a wrong answer cannot fill the memory.
    private nonisolated static func get(_ url: URL) async -> Data? {
        let configuration = URLSessionConfiguration.ephemeral
        configuration.timeoutIntervalForRequest = 8
        configuration.urlCache = nil
        configuration.httpCookieStorage = nil
        let web = URLSession(configuration: configuration)
        defer { web.finishTasksAndInvalidate() }
        guard let (data, response) = try? await web.data(from: url),
              (response as? HTTPURLResponse)?.statusCode == 200 else { return nil }
        return Data(data.prefix(64_000))
    }
}
