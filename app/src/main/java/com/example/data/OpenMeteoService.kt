package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.CancellationException
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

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
    val source: String = "Open-Meteo Live API"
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

class OpenMeteoRepository {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()

    private val forecastApi: OpenMeteoApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoApi::class.java)
    }

    private val archiveApi: OpenMeteoArchiveApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://archive-api.open-meteo.com/")
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoArchiveApi::class.java)
    }

    suspend fun fetchDistrictWeather(district: ApDistrict): Result<DistrictWeather> {
        return try {
            val res = forecastApi.getForecast(
                latitude = district.latitude,
                longitude = district.longitude
            )
            val current = res.current ?: return Result.failure(IllegalStateException("Weather payload missing current block"))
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
                    dailyForecast = items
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
            val res = archiveApi.getHistoricalArchive(
                latitude = district.latitude,
                longitude = district.longitude,
                startDate = startDate,
                endDate = endDate
            )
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
