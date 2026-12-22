package com.example.data

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

/**
 * Fetches live weather data from Open-Meteo (free public meteorological API, no API key required).
 */
class WeatherService {
    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    suspend fun fetchCurrentWeather(
        cityName: String,
        latitude: Double,
        longitude: Double
    ): Result<WeatherInfo> = withContext(Dispatchers.IO) {
        try {
            val latStr = String.format(Locale.US, "%.4f", latitude)
            val lonStr = String.format(Locale.US, "%.4f", longitude)
            val url =
                "https://api.open-meteo.com/v1/forecast?latitude=$latStr&longitude=$lonStr&current=temperature_2m,is_day,weather_code&timezone=auto"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("تعذّر تحديث حالة الطقس (${response.code})")
                    )
                }
                val body = response.body?.string()
                    ?: return@withContext Result.failure(IllegalStateException("رد الطقس فارغ"))
                val json = JSONObject(body)
                val current = json.getJSONObject("current")
                val temp = current.getDouble("temperature_2m").roundToInt()
                val isDay = current.optInt("is_day", 1) == 1
                val code = current.optInt("weather_code", 0)
                val (label, type) = mapWmoCode(code, isDay)
                Result.success(
                    WeatherInfo(
                        cityName = cityName,
                        temperatureC = temp,
                        conditionArabic = label,
                        type = type,
                        isDay = isDay
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("WeatherService", "Weather fetch failed: ${e.message}")
            Result.failure(e)
        }
    }

    private fun mapWmoCode(code: Int, isDay: Boolean): Pair<String, WeatherConditionType> {
        return when (code) {
            0 -> (if (isDay) "صافي ومشمس" else "سماء صافية") to WeatherConditionType.CLEAR
            1 -> (if (isDay) "صحو غالباً" else "صافي غالباً") to WeatherConditionType.CLEAR
            2 -> "غائم جزئياً" to WeatherConditionType.PARTLY_CLOUDY
            3 -> "غائم" to WeatherConditionType.CLOUDY
            45, 48 -> "ضباب" to WeatherConditionType.FOG
            51, 53, 55, 56, 57 -> "رذاذ خفيف" to WeatherConditionType.RAIN
            61, 63, 65, 66, 67, 80, 81, 82 -> "أمطار" to WeatherConditionType.RAIN
            71, 73, 75, 77, 85, 86 -> "ثلوج" to WeatherConditionType.SNOW
            95, 96, 99 -> "عواصف رعدية" to WeatherConditionType.STORM
            else -> "طقس معتدل" to WeatherConditionType.PARTLY_CLOUDY
        }
    }
}
