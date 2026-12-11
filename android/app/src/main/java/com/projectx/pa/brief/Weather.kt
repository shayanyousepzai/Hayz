package com.projectx.pa.brief

import java.net.URLEncoder
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull

// The weather comes from Open-Meteo (open-meteo.com): free, no key and no account. Only the city name
// (to find it) and then its position are sent. Its answers are outside data, so nothing about their
// shape is assumed.

/** A place found for the weather. */
data class Place(val label: String, val latitude: Double, val longitude: Double)

/** The address that looks up a city by name. */
fun placeSearchUrl(city: String): String =
    "https://geocoding-api.open-meteo.com/v1/search?count=1&language=en&format=json&name=" +
        URLEncoder.encode(city.trim(), "UTF-8")

/** The address of today's weather at a place, in its own time zone. */
fun forecastUrl(place: Place): String = String.format(
    Locale.ROOT,
    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f" +
        "&current=temperature_2m,weather_code" +
        "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max" +
        "&timezone=auto&forecast_days=1",
    place.latitude,
    place.longitude,
)

private fun parse(body: String): JsonObject? = try {
    Json.parseToJsonElement(body) as? JsonObject
} catch (_: Exception) {
    null
}

private fun JsonElement?.text(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content?.trim()?.ifEmpty { null }
private fun JsonElement?.number(): Double? = (this as? JsonPrimitive)?.takeIf { !it.isString }?.doubleOrNull
private fun JsonElement?.first(): JsonElement? = (this as? JsonArray)?.firstOrNull()

/** The first place in a search answer, or null if none was found or the answer is not usable. */
fun placeFrom(body: String): Place? {
    val found = parse(body)?.get("results").first() as? JsonObject ?: return null
    val name = found["name"].text() ?: return null
    val latitude = found["latitude"].number()?.takeIf { it in -90.0..90.0 } ?: return null
    val longitude = found["longitude"].number()?.takeIf { it in -180.0..180.0 } ?: return null
    val country = found["country"].text()
    val label = listOfNotNull(name, country?.takeIf { it != name }).joinToString(", ").take(80)
    return Place(label, latitude, longitude)
}

/** Today's weather from a forecast answer, or null if it is not usable. */
fun reportFrom(body: String, place: String): WeatherAnswer.Report? {
    val root = parse(body) ?: return null
    val current = root["current"] as? JsonObject ?: return null
    val daily = root["daily"] as? JsonObject ?: return null
    val now = current["temperature_2m"].number() ?: return null
    val code = (current["weather_code"] as? JsonPrimitive)?.intOrNull
    val high = daily["temperature_2m_max"].first().number() ?: return null
    val low = daily["temperature_2m_min"].first().number() ?: return null
    val rain = daily["precipitation_probability_max"].first().number()?.roundToInt()?.coerceIn(0, 100)
    return WeatherAnswer.Report(place, now.roundToInt(), low.roundToInt(), high.roundToInt(), rain, skyWords(code))
}

/** The WMO weather code Open-Meteo gives, in words. */
fun skyWords(code: Int?): String = when (code) {
    0 -> "clear"
    1 -> "mostly clear"
    2 -> "partly cloudy"
    3 -> "cloudy"
    45, 48 -> "foggy"
    51, 53, 55, 56, 57 -> "drizzly"
    61, 63, 66, 80, 81 -> "rainy"
    65, 67, 82 -> "raining hard"
    71, 73, 75, 77, 85, 86 -> "snowy"
    95, 96, 99 -> "stormy"
    else -> "as forecast"
}
