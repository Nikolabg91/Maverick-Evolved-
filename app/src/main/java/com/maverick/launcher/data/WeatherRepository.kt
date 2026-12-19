package com.maverick.launcher.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import kotlin.math.roundToInt

data class Weather(val temperature: Int, val code: Int, val city: String)

data class City(val name: String, val latitude: Double, val longitude: Double)

/**
 * Trenutno vreme sa Open-Meteo (besplatno, bez API kljuca) za mesto gde je TV.
 * Mesto se odredjuje po javnoj IP adresi (ipwho.is, rezervno ipapi.co), cuva se 24 h;
 * bez mesta nema ni prognoze (nikakav podrazumevani grad).
 */
class WeatherRepository(context: Context) {
    private val prefs = context.getSharedPreferences("weather", Context.MODE_PRIVATE)

    suspend fun fetch(): Weather = withContext(Dispatchers.IO) {
        val city = location() ?: throw IllegalStateException("location unknown")
        val body = Http.get(
            "https://api.open-meteo.com/v1/forecast?latitude=${city.latitude}&longitude=${city.longitude}&current=temperature_2m,weather_code",
        )
        val current = JSONObject(body).getJSONObject("current")
        Weather(
            temperature = current.getDouble("temperature_2m").roundToInt(),
            code = current.getInt("weather_code"),
            city = city.name,
        )
    }

    /** Sacuvano mesto (mladje od 24 h) ili novo po IP adresi; ako servis ne odgovara, poslednje poznato. */
    private fun location(): City? {
        val saved = saved()
        if (saved != null && System.currentTimeMillis() - prefs.getLong("at", 0) < DAY_MS) return saved
        val fresh = LOOKUPS.firstNotNullOfOrNull { lookup -> runCatching { lookup() }.getOrNull() }
        if (fresh != null) {
            prefs.edit().putString("city", fresh.name).putFloat("lat", fresh.latitude.toFloat())
                .putFloat("lon", fresh.longitude.toFloat()).putLong("at", System.currentTimeMillis()).apply()
            return fresh
        }
        return saved
    }

    private fun saved(): City? {
        if (!prefs.contains("lat")) return null
        return City(prefs.getString("city", null).orEmpty(), prefs.getFloat("lat", 0f).toDouble(), prefs.getFloat("lon", 0f).toDouble())
    }

    companion object {
        private const val DAY_MS = 24 * 60 * 60_000L

        private val LOOKUPS: List<() -> City?> = listOf(
            { parseIpWhoIs(Http.get("https://ipwho.is/?fields=success,city,latitude,longitude")) },
            { parseIpApi(Http.get("https://ipapi.co/json/")) },
        )

        internal fun parseIpWhoIs(json: String): City? {
            val o = JSONObject(json)
            if (!o.optBoolean("success", false)) return null
            return city(o)
        }

        internal fun parseIpApi(json: String): City? {
            val o = JSONObject(json)
            if (o.optBoolean("error", false)) return null
            return city(o)
        }

        private fun city(o: JSONObject): City? {
            if (!o.has("latitude") || !o.has("longitude")) return null
            val lat = o.optDouble("latitude")
            val lon = o.optDouble("longitude")
            if (lat.isNaN() || lon.isNaN()) return null
            return City(o.optString("city"), lat, lon)
        }
    }
}
