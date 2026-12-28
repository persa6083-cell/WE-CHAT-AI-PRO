package com.example.data.weather

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.example.data.model.WeatherSnapshot
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

class WeatherService(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @SuppressLint("MissingPermission")
    suspend fun fetchLiveWeather(): WeatherSnapshot = withContext(Dispatchers.IO) {
        val fused = LocationServices.getFusedLocationProviderClient(context)
        val cts = CancellationTokenSource()
        val location = try {
            fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
        } catch (_: Exception) {
            null
        } ?: try {
            fused.lastLocation.await()
        } catch (_: Exception) {
            null
        } ?: throw IllegalStateException("تعذر تحديد موقعك الحالي. تأكد من تفعيل خدمة الموقع (GPS).")

        val lat = location.latitude
        val lon = location.longitude
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
            "&timezone=auto"

        val request = Request.Builder().url(url).build()
        val bodyStr = client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("تعذر جلب النشرة الجوية حالياً (${response.code}).")
            }
            response.body?.string() ?: throw IllegalStateException("بيانات الطقس غير متوفرة.")
        }

        val json = JSONObject(bodyStr)
        val current = json.getJSONObject("current")
        val temp = current.optDouble("temperature_2m", 0.0)
        val feelsLike = current.optDouble("apparent_temperature", temp)
        val humidity = current.optInt("relative_humidity_2m", 0)
        val wind = current.optDouble("wind_speed_10m", 0.0)
        val code = current.optInt("weather_code", 0)
        val isDay = current.optInt("is_day", 1) == 1

        val city = resolveCityName(lat, lon)

        WeatherSnapshot(
            cityName = city,
            temperatureC = temp,
            feelsLikeC = feelsLike,
            humidityPercent = humidity,
            windSpeedKmh = wind,
            conditionAr = weatherCodeToArabic(code, isDay),
            weatherCode = code,
            latitude = lat,
            longitude = lon,
            isDay = isDay
        )
    }

    private suspend fun resolveCityName(lat: Double, lon: Double): String {
        if (!Geocoder.isPresent()) return "موقعك الحالي"
        val geocoder = Geocoder(context, Locale("ar"))
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lon, 1) { addresses ->
                        val addr = addresses.firstOrNull()
                        val name = addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: addr?.countryName
                        if (cont.isActive) cont.resume(name ?: "موقعك الحالي")
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocation(lat, lon, 1)
                val addr = addresses?.firstOrNull()
                addr?.locality ?: addr?.subAdminArea ?: addr?.adminArea ?: addr?.countryName ?: "موقعك الحالي"
            }
        } catch (_: Exception) {
            "موقعك الحالي"
        }
    }

    private fun weatherCodeToArabic(code: Int, isDay: Boolean): String = when (code) {
        0 -> if (isDay) "صافٍ ومشمس" else "صافٍ ليلاً"
        1, 2 -> "غائم جزئياً"
        3 -> "غائم"
        45, 48 -> "ضباب"
        51, 53, 55, 56, 57 -> "رذاذ خفيف"
        61, 63 -> "أمطار خفيفة إلى معتدلة"
        65, 66, 67 -> "أمطار غزيرة"
        71, 73, 75, 77 -> "ثلوج"
        80, 81, 82 -> "زخات مطرية"
        85, 86 -> "زخات ثلجية"
        95, 96, 99 -> "عاصفة رعدية"
        else -> "معتدل"
    }
}
