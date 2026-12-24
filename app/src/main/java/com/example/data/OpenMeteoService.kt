package com.example.data

import android.content.Context
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import org.json.JSONArray
import org.json.JSONObject
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

@JsonClass(generateAdapter = true)
data class OpenMeteoResponse(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val current: CurrentWeatherDto? = null,
    val daily: DailyWeatherDto? = null
)

@JsonClass(generateAdapter = true)
data class CurrentWeatherDto(
    val time: String = "",
    @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
    @Json(name = "relative_humidity_2m") val humidity: Int = 0,
    val precipitation: Double = 0.0,
    @Json(name = "wind_speed_10m") val windSpeed: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class DailyWeatherDto(
    val time: List<String> = emptyList(),
    @Json(name = "temperature_2m_max") val tempMax: List<Double?> = emptyList(),
    @Json(name = "temperature_2m_min") val tempMin: List<Double?> = emptyList(),
    @Json(name = "temperature_2m_mean") val tempMean: List<Double?> = emptyList(),
    @Json(name = "precipitation_sum") val precipitationSum: List<Double?> = emptyList()
)

interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m",
        @Query("daily") daily: String = "temperature_2m_max,temperature_2m_min,precipitation_sum",
        @Query("timezone") timezone: String = "Asia/Kolkata",
        @Query("forecast_days") forecastDays: Int = 7
    ): OpenMeteoResponse
}

interface OpenMeteoArchiveApi {
    @GET("v1/archive")
    suspend fun getHistoricalArchive(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("start_date") startDate: String,
        @Query("end_date") endDate: String,
        @Query("daily") daily: String = "temperature_2m_mean,precipitation_sum",
        @Query("timezone") timezone: String = "Asia/Kolkata"
    ): OpenMeteoResponse
}

data class DistrictWeather(
    val districtName: String,
    val tempC: Double,
    val humidityPct: Int,
    val windKmh: Double,
    val precipitationMm: Double,
    val observedAt: String,
    val dailyForecast: List<DailyWeatherItem>,
    val source: String = "Open-Meteo Live API",
    val fromCache: Boolean = false,
    val fetchedAtEpochMs: Long = System.currentTimeMillis()
)

data class DailyWeatherItem(
    val date: String,
    val tempMaxC: Double,
    val tempMinC: Double,
    val rainMm: Double
)

data class DailyArchiveWeather(
    val date: String,
    val tempMeanC: Double,
    val rainMm: Double
)

/**
 * App-private offline disk cache for Open-Meteo current/7-day forecast and 5-year historical archive.
 * Excluded from cloud backups and device transfer in backup_rules.xml / data_extraction_rules.xml.
 */
object OpenMeteoDiskCache {
    private fun safeKey(name: String): String =
        name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "default" }

    private fun forecastFile(context: Context, districtName: String): File =
        File(context.filesDir, "weather_forecast_${safeKey(districtName)}.json")

    private fun archiveFile(context: Context, districtName: String): File =
        File(context.filesDir, "weather_archive_${safeKey(districtName)}.json")

    suspend fun saveForecast(context: Context, weather: DistrictWeather) = withContext(Dispatchers.IO) {
        runCatching {
            val dailyArr = JSONArray()
            weather.dailyForecast.forEach { d ->
                dailyArr.put(
                    JSONObject().apply {
                        put("date", d.date)
                        put("tempMaxC", d.tempMaxC)
                        put("tempMinC", d.tempMinC)
                        put("rainMm", d.rainMm)
                    }
                )
            }
            val root = JSONObject().apply {
                put("districtName", weather.districtName)
                put("tempC", weather.tempC)
                put("humidityPct", weather.humidityPct)
                put("windKmh", weather.windKmh)
                put("precipitationMm", weather.precipitationMm)
                put("observedAt", weather.observedAt)
                put("fetchedAtEpochMs", weather.fetchedAtEpochMs)
                put("dailyForecast", dailyArr)
            }
            forecastFile(context, weather.districtName).writeText(root.toString(), Charsets.UTF_8)
        }
    }

    suspend fun loadForecast(context: Context, districtName: String): DistrictWeather? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = forecastFile(context, districtName)
                if (!file.exists()) return@withContext null
                val root = JSONObject(file.readText(Charsets.UTF_8))
                val arr = root.optJSONArray("dailyForecast") ?: JSONArray()
                val items = ArrayList<DailyWeatherItem>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val date = o.optString("date", "")
                    if (date.isBlank()) continue
                    items.add(
                        DailyWeatherItem(
                            date = date,
                            tempMaxC = o.optDouble("tempMaxC", 0.0),
                            tempMinC = o.optDouble("tempMinC", 0.0),
                            rainMm = o.optDouble("rainMm", 0.0)
                        )
                    )
                }
                DistrictWeather(
                    districtName = root.optString("districtName", districtName),
                    tempC = root.optDouble("tempC", 0.0),
                    humidityPct = root.optInt("humidityPct", 0),
                    windKmh = root.optDouble("windKmh", 0.0),
                    precipitationMm = root.optDouble("precipitationMm", 0.0),
                    observedAt = root.optString("observedAt", ""),
                    dailyForecast = items,
                    source = "Open-Meteo Cached Forecast",
                    fromCache = true,
                    fetchedAtEpochMs = root.optLong("fetchedAtEpochMs", file.lastModified())
                )
            }.getOrNull()
        }

    suspend fun saveArchive(context: Context, districtName: String, data: Map<String, DailyArchiveWeather>) =
        withContext(Dispatchers.IO) {
            runCatching {
                val arr = JSONArray()
                data.values.forEach { d ->
                    arr.put(
                        JSONObject().apply {
                            put("date", d.date)
                            put("tempMeanC", d.tempMeanC)
                            put("rainMm", d.rainMm)
                        }
                    )
                }
                val root = JSONObject().apply {
                    put("districtName", districtName)
                    put("fetchedAtEpochMs", System.currentTimeMillis())
                    put("rows", arr)
                }
                archiveFile(context, districtName).writeText(root.toString(), Charsets.UTF_8)
            }
        }

    suspend fun loadArchive(context: Context, districtName: String): Map<String, DailyArchiveWeather>? =
        withContext(Dispatchers.IO) {
            runCatching {
                val file = archiveFile(context, districtName)
                if (!file.exists()) return@withContext null
                val root = JSONObject(file.readText(Charsets.UTF_8))
                val arr = root.optJSONArray("rows") ?: return@withContext null
                val map = LinkedHashMap<String, DailyArchiveWeather>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val d = o.optString("date", "")
                    if (d.isBlank()) continue
                    val t = o.optDouble("tempMeanC", Double.NaN)
                    if (!t.isFinite()) continue
                    map[d] = DailyArchiveWeather(d, t, o.optDouble("rainMm", 0.0))
                }
                map.takeIf { it.isNotEmpty() }
            }.getOrNull()
        }

    fun clearAll(context: Context) {
        context.filesDir.listFiles { f ->
            f.name.startsWith("weather_forecast_") || f.name.startsWith("weather_archive_")
        }?.forEach { runCatching { it.delete() } }
    }
}

class OpenMeteoRepository(
    private val forecastBaseUrl: String = "https://api.open-meteo.com/",
    private val archiveBaseUrl: String = "https://archive-api.open-meteo.com/",
    private val client: OkHttpClient = defaultClient,
    private val maxRetries: Int = 3,
    private val retryBaseDelayMs: Long = 300L
) {
    companion object {
        private val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .followRedirects(false)
                .build()
        }
    }

    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val forecastApi: OpenMeteoApi by lazy {
        Retrofit.Builder()
            .baseUrl(forecastBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)
    }

    private val archiveApi: OpenMeteoArchiveApi by lazy {
        Retrofit.Builder()
            .baseUrl(archiveBaseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoArchiveApi::class.java)
    }

    private suspend fun <T> retryTransient(block: suspend () -> T): T {
        val attempts = maxRetries.coerceIn(1, 5)
        var lastError: Exception? = null
        for (attempt in 0 until attempts) {
            try {
                return block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: HttpException) {
                val code = e.code()
                val retryable = code == 429 || code in listOf(500, 502, 503, 504)
                if (!retryable) throw e
                lastError = e
                if (attempt < attempts - 1) delay(retryBaseDelayMs * (1L shl attempt))
            } catch (e: IOException) {
                lastError = e
                if (attempt < attempts - 1) delay(retryBaseDelayMs * (1L shl attempt))
            }
        }
        throw lastError ?: IOException("Unable to reach Open-Meteo after $attempts attempts.")
    }

    suspend fun fetchDistrictWeather(district: ApDistrict): Result<DistrictWeather> {
        return try {
            val res = retryTransient {
                forecastApi.getForecast(
                    latitude = district.latitude,
                    longitude = district.longitude
                )
            }
            val current = res.current
                ?: return Result.failure(IllegalStateException("Weather payload missing current block"))
            val daily = res.daily
            val items = daily?.time?.indices?.map { idx ->
                DailyWeatherItem(
                    date = daily.time[idx],
                    tempMaxC = daily.tempMax.getOrNull(idx) ?: 0.0,
                    tempMinC = daily.tempMin.getOrNull(idx) ?: 0.0,
                    rainMm = daily.precipitationSum.getOrNull(idx) ?: 0.0
                )
            } ?: emptyList()

            Result.success(
                DistrictWeather(
                    districtName = district.name,
                    tempC = current.temperature2m,
                    humidityPct = current.humidity,
                    windKmh = current.windSpeed,
                    precipitationMm = current.precipitation,
                    observedAt = current.time,
                    dailyForecast = items,
                    source = "Open-Meteo Live API",
                    fromCache = false,
                    fetchedAtEpochMs = System.currentTimeMillis()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fetches REAL 5-year daily historical temperature & rainfall from Open-Meteo Archive API
     * (free, no API key required) for the selected AP or Telangana district.
     */
    suspend fun fetchFiveYearArchiveWeather(district: ApDistrict): Result<Map<String, DailyArchiveWeather>> {
        return try {
            val todayEpoch = System.currentTimeMillis() / 86_400_000L
            val startDate = AgriReferenceData.formatEpochDay(todayEpoch - 1825)
            val endDate = AgriReferenceData.formatEpochDay(todayEpoch - 2)
            val res = retryTransient {
                archiveApi.getHistoricalArchive(
                    latitude = district.latitude,
                    longitude = district.longitude,
                    startDate = startDate,
                    endDate = endDate
                )
            }
            val daily = res.daily ?: return Result.success(emptyMap())
            val map = LinkedHashMap<String, DailyArchiveWeather>(daily.time.size)
            for (i in daily.time.indices) {
                val d = daily.time[i]
                val t = daily.tempMean.getOrNull(i) ?: continue
                val r = daily.precipitationSum.getOrNull(i) ?: 0.0
                map[d] = DailyArchiveWeather(d, t, r)
            }
            Result.success(map)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
