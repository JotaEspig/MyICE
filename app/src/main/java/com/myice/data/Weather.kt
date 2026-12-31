package com.myice.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt

data class Weather(val tempC: Int, val code: Int, val isDay: Boolean) {
    val text: String
        get() = when (code) {
            0 -> "Céu limpo"
            1, 2 -> "Parc. nublado"
            3 -> "Nublado"
            45, 48 -> "Neblina"
            in 51..57 -> "Garoa"
            in 61..67 -> "Chuva"
            in 71..77 -> "Neve"
            in 80..82 -> "Pancadas"
            in 95..99 -> "Tempestade"
            else -> "—"
        }
}

/** Open-Meteo: gratuito e sem chave. */
fun fetchWeather(lat: Double, lon: Double): Weather? = try {
    val url = URL(
        String.format(
            Locale.US,
            "https://api.open-meteo.com/v1/forecast?latitude=%.3f&longitude=%.3f&current=temperature_2m,weather_code,is_day",
            lat, lon,
        )
    )
    val conn = (url.openConnection() as HttpURLConnection).apply {
        connectTimeout = 8000
        readTimeout = 8000
    }
    conn.inputStream.bufferedReader().use { r ->
        val cur = JSONObject(r.readText()).getJSONObject("current")
        Weather(
            cur.getDouble("temperature_2m").roundToInt(),
            cur.getInt("weather_code"),
            cur.optInt("is_day", 1) == 1,
        )
    }.also { conn.disconnect() }
} catch (_: Exception) {
    null
}
