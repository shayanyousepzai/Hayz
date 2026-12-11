package com.projectx.pa.brief

import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = ZonedDateTime.of(2026, 12, 11, 7, 30, 0, 0, zone)
    private fun at(hour: Int) = ZonedDateTime.of(2026, 12, 11, hour, 0, 0, 0, zone).toInstant().toEpochMilli()

    private val sunny = WeatherAnswer.Report("New Delhi, India", 14, 9, 23, 10, "clear")

    @Test
    fun theBriefHasTheDateWeatherRemindersListsAndNote() {
        val facts = BriefFacts(
            reminders = listOf(TodayReminder("call Mum", at(18)), TodayReminder("submit assignment", at(9)), TodayReminder("gone", at(6))),
            openItems = mapOf("shopping" to 3, "to-do" to 0),
            newestNote = "Gate code is 4412\nsecond line",
        )
        assertEquals(
            """
            Good morning! It’s Friday, 11 December.
            In New Delhi, India it’s 14°C and clear. Today 9° to 23°, with a 10% chance of rain.
            2 reminders today:
            • 9:00 AM, submit assignment
            • 6:00 PM, call Mum
            On your lists: 3 on shopping.
            Newest note: Gate code is 4412
            """.trimIndent(),
            briefText(now, facts, sunny),
        )
    }

    @Test
    fun anEmptyDayAndNoCity() {
        val text = briefText(now.withHour(19), BriefFacts(emptyList(), emptyMap(), null), WeatherAnswer.NoCity)
        assertEquals(
            "Good evening! It’s Friday, 11 December.\nFor the weather, say “my weather city is” and your city.\nNo more reminders today.",
            text,
        )
    }

    @Test
    fun placesAndForecastsAreReadCarefully() {
        val place = placeFrom("""{"results":[{"name":"New Delhi","latitude":28.63,"longitude":77.22,"country":"India"}]}""")
        assertEquals(Place("New Delhi, India", 28.63, 77.22), place)
        assertNull(placeFrom("""{"generationtime_ms":0.5}"""))
        assertNull(placeFrom("""{"results":[{"name":"X","latitude":"28","longitude":77}]}"""))
        assertNull(placeFrom("not json"))

        val report = reportFrom(
            """{"current":{"temperature_2m":14.4,"weather_code":2},"daily":{"temperature_2m_max":[23.2],"temperature_2m_min":[8.6],"precipitation_probability_max":[12]}}""",
            "New Delhi, India",
        )
        assertEquals(WeatherAnswer.Report("New Delhi, India", 14, 9, 23, 12, "partly cloudy"), report)
        assertNull(reportFrom("""{"current":{}}""", "x"))
    }

    @Test
    fun addressesAreEncoded() {
        assertTrue(placeSearchUrl("São Paulo").endsWith("name=S%C3%A3o+Paulo"))
        assertEquals(
            "https://api.open-meteo.com/v1/forecast?latitude=28.6300&longitude=77.2200&current=temperature_2m,weather_code" +
                "&daily=temperature_2m_max,temperature_2m_min,precipitation_probability_max&timezone=auto&forecast_days=1",
            forecastUrl(Place("x", 28.63, 77.22)),
        )
    }
}
