package com.projectx.pa.brief

import android.content.Context
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The phone side of the weather: the city is kept in the app's own settings file (left out of
// backups), and Open-Meteo is asked over https. Only the city name, and then its position, are sent.

private const val FILE = "weather"
private const val KEY_LABEL = "label"
private const val KEY_LAT = "lat"
private const val KEY_LON = "lon"

// Far more than Open-Meteo sends for one day; a limit so a wrong answer cannot fill the phone's memory.
private const val MAX_ANSWER_CHARS = 64_000

/**
 * The weather for the brief and "what's the weather".
 *
 * @param online false while the AI switch is off, when the app makes no network requests (FR-14).
 */
class PhoneWeather(context: Context, private val online: suspend () -> Boolean) {
    private val saved = context.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun place(): Place? {
        val label = saved.getString(KEY_LABEL, null) ?: return null
        val lat = saved.getString(KEY_LAT, null)?.toDoubleOrNull() ?: return null
        val lon = saved.getString(KEY_LON, null)?.toDoubleOrNull() ?: return null
        return Place(label, lat, lon)
    }

    suspend fun today(): WeatherAnswer {
        val place = place() ?: return WeatherAnswer.NoCity
        if (!online()) return WeatherAnswer.Offline
        val body = fetch(forecastUrl(place)) ?: return WeatherAnswer.Unreachable
        return reportFrom(body, place.label) ?: WeatherAnswer.Unreachable
    }

    suspend fun setCity(city: String): CityAnswer {
        if (!online()) return CityAnswer.Offline
        val body = fetch(placeSearchUrl(city)) ?: return CityAnswer.Unreachable
        val place = placeFrom(body) ?: return CityAnswer.NotFound
        saved.edit()
            .putString(KEY_LABEL, place.label)
            .putString(KEY_LAT, place.latitude.toString())
            .putString(KEY_LON, place.longitude.toString())
            .apply()
        return CityAnswer.Saved(place.label)
    }

    /** Forgets the city, for Delete all data. */
    fun forget() {
        saved.edit().clear().apply()
    }

    private suspend fun fetch(address: String): String? = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(address).openConnection() as HttpURLConnection).apply {
                connectTimeout = 5_000
                readTimeout = 8_000
                instanceFollowRedirects = false
                useCaches = false
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            connection.inputStream.reader().use { reader ->
                val text = StringBuilder()
                val buffer = CharArray(4096)
                while (text.length < MAX_ANSWER_CHARS) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    text.append(buffer, 0, count)
                }
                text.toString()
            }
        } catch (_: IOException) {
            null
        } finally {
            connection?.disconnect()
        }
    }
}
