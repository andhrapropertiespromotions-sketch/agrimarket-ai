package com.example.data

import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class KccQueryRecord(
    val id: String,
    val state: String,
    val district: String,
    val block: String,
    val crop: String,
    val sector: String,
    val category: String,
    val queryType: String,
    val queryText: String,
    val answer: String,
    val createdOn: String
)

data class AgmarknetPriceRecord(
    val dateIso: String,
    val state: String,
    val district: String,
    val market: String,
    val commodity: String,
    val variety: String,
    val grade: String,
    val minPrice: Double,
    val maxPrice: Double,
    val modalPrice: Double,
    val arrivalsTonnes: Double? = null,
    val sourceType: DataSourceType = DataSourceType.OFFICIAL_API
)

class MissingDataGovKeyException : IllegalStateException(
    "Add DATA_GOV_API_KEY in the AI Studio Secrets panel to enable live data.gov.in feeds."
)

/**
 * Connects to official India Open Government Data (data.gov.in) endpoints using
 * BuildConfig.DATA_GOV_API_KEY (injected via Secrets Gradle Plugin, never hardcoded).
 *
 * 1. Kisan Call Centre (KCC) Query Logs: cef25fe2-9231-4128-8aec-2c948fedd43f
 * 2. AGMARKNET Current Daily Mandi Prices: 9ef84268-d588-465a-a308-a864a43d0070
 */
class DataGovRepository {
    companion object {
        private const val BASE_URL = "https://api.data.gov.in/resource/"
        const val KCC_RESOURCE_ID = "cef25fe2-9231-4128-8aec-2c948fedd43f"
        const val AGMARKNET_RESOURCE_ID = "9ef84268-d588-465a-a308-a864a43d0070"
    }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    private fun apiKey(): String {
        val raw = runCatching { BuildConfig.DATA_GOV_API_KEY }.getOrDefault("").trim()
        return raw
    }

    fun isKeyConfigured(): Boolean {
        val key = apiKey()
        return key.length >= 16 && !key.startsWith("YOUR_", ignoreCase = true)
    }

    suspend fun fetchKccQueries(
        state: TargetState,
        year: Int = currentYear(),
        monthName: String = currentMonthNameLower(),
        limit: Int = 100
    ): Result<List<KccQueryRecord>> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (!isKeyConfigured()) return@withContext Result.failure(MissingDataGovKeyException())

        try {
            val safeLimit = limit.coerceIn(10, 500)
            val stateVariants = listOf(
                state.displayName.uppercase(Locale.US),
                state.displayName,
                state.displayName.lowercase(Locale.US)
            ).distinct()
            val monthParam = enc(monthName.lowercase(Locale.US))

            var records = JSONArray()
            // 1. Try with exact year + month first
            for (stName in stateVariants) {
                val urlWithDate =
                    "${BASE_URL}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}" +
                        "&filters%5BStateName%5D=${enc(stName)}&filters%5Byear%5D=${year}&filters%5Bmonth%5D=${monthParam}"
                records = executeJsonRecords(urlWithDate)
                if (records.length() > 0) break
            }
            // 2. Fallback without year/month (useful if current month isn't published yet)
            if (records.length() == 0) {
                for (stName in stateVariants) {
                    val urlStateOnly =
                        "${BASE_URL}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}" +
                            "&filters%5BStateName%5D=${enc(stName)}"
                    records = executeJsonRecords(urlStateOnly)
                    if (records.length() > 0) break
                }
            }
            // 3. Final fallback: fetch unfiltered sample so user can still verify connectivity
            if (records.length() == 0) {
                val urlUnfiltered =
                    "${BASE_URL}${KCC_RESOURCE_ID}?api-key=${enc(key)}&format=json&offset=0&limit=${safeLimit}"
                records = executeJsonRecords(urlUnfiltered)
            }

            val parsed = buildList {
                for (i in 0 until records.length()) {
                    val obj = records.optJSONObject(i) ?: continue
                    val qText = obj.optAny("QueryText", "query_text", "querytext")
                    val ans = obj.optAny("KccAns", "kcc_ans", "kccans", "Answer")
                    if (qText.isBlank() && ans.isBlank()) continue
                    add(
                        KccQueryRecord(
                            id = "kcc_${i}_${obj.optAny("CreatedOn", "created_on", "createdon")}",
                            state = obj.optAny("StateName", "state_name", "statename", "State").ifBlank { state.displayName },
                            district = obj.optAny("DistrictName", "district_name", "districtname", "District").ifBlank { "General" },
                            block = obj.optAny("BlockName", "block_name", "blockname"),
                            crop = obj.optAny("Crop", "crop").ifBlank { "General" },
                            sector = obj.optAny("Sector", "sector"),
                            category = obj.optAny("Category", "category"),
                            queryType = obj.optAny("QueryType", "query_type", "querytype"),
                            queryText = qText,
                            answer = ans,
                            createdOn = obj.optAny("CreatedOn", "created_on", "createdon")
                        )
                    )
                }
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeError(e, key)))
        }
    }

    suspend fun fetchAgmarknetPrices(
        state: TargetState,
        limit: Int = 500
    ): Result<List<AgmarknetPriceRecord>> = withContext(Dispatchers.IO) {
        val key = apiKey()
        if (!isKeyConfigured()) return@withContext Result.failure(MissingDataGovKeyException())

        try {
            val stateParam = enc(state.displayName)
            val safeLimit = limit.coerceIn(20, 1000)

            val urlKeyword =
                "${BASE_URL}${AGMARKNET_RESOURCE_ID}?api-key=${enc(key)}&format=json&limit=${safeLimit}" +
                    "&filters%5Bstate.keyword%5D=${stateParam}"
            var records = executeJsonRecords(urlKeyword)
            if (records.length() == 0) {
                val urlPlain =
                    "${BASE_URL}${AGMARKNET_RESOURCE_ID}?api-key=${enc(key)}&format=json&limit=${safeLimit}" +
                        "&filters%5Bstate%5D=${stateParam}"
                records = executeJsonRecords(urlPlain)
            }

            val seenKeys = HashSet<String>()
            val parsed = buildList {
                for (i in 0 until records.length()) {
                    val obj = records.optJSONObject(i) ?: continue
                    val modal = obj.optAny("modal_price", "Modal_Price", "ModalPrice").toDoubleOrNull() ?: continue
                    if (modal <= 0.0 || modal > 500_000.0) continue
                    val minP = (obj.optAny("min_price", "Min_Price", "MinPrice").toDoubleOrNull() ?: modal)
                        .coerceAtLeast(0.0).coerceAtMost(modal)
                    val maxP = (obj.optAny("max_price", "Max_Price", "MaxPrice").toDoubleOrNull() ?: modal)
                        .coerceAtLeast(modal).coerceAtMost(500_000.0)
                    val rawDate = obj.optAny("arrival_date", "Arrival_Date", "ArrivalDate")
                    val isoDate = normalizeDateToIso(rawDate)
                    val district = obj.optAny("district", "District").trim()
                    val market = obj.optAny("market", "Market").trim()
                    val commodity = obj.optAny("commodity", "Commodity").trim()
                    if (commodity.isBlank()) continue
                    val dedupKey = "$isoDate|${district.lowercase(Locale.US)}|${market.lowercase(Locale.US)}|${commodity.lowercase(Locale.US)}"
                    if (!seenKeys.add(dedupKey)) continue
                    val rawArrivals = obj.optAny(
                        "arrivals", "Arrivals", "arrival_qty", "Arrival_Qty",
                        "arrivals_tonnes", "Arrivals_Tonnes", "arrival_quantity"
                    ).replace(",", "").toDoubleOrNull()?.takeIf { it > 0.0 }
                    add(
                        AgmarknetPriceRecord(
                            dateIso = isoDate,
                            state = obj.optAny("state", "State").ifBlank { state.displayName },
                            district = district,
                            market = market,
                            commodity = commodity,
                            variety = obj.optAny("variety", "Variety"),
                            grade = obj.optAny("grade", "Grade"),
                            minPrice = minP,
                            maxPrice = maxP,
                            modalPrice = modal,
                            arrivalsTonnes = rawArrivals,
                            sourceType = DataSourceType.OFFICIAL_API
                        )
                    )
                }
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(sanitizeError(e, key)))
        }
    }

    private fun executeJsonRecords(url: String): JSONArray {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                val msg = when (response.code) {
                    429 -> "data.gov.in rate limit reached (HTTP 429). Wait a minute and retry."
                    401, 403 -> "data.gov.in rejected the API key (HTTP ${response.code}). Verify DATA_GOV_API_KEY."
                    else -> "data.gov.in returned HTTP ${response.code}"
                }
                throw IllegalStateException(msg)
            }
            val body = response.body?.string().orEmpty()
            if (body.isBlank()) return JSONArray()
            val root = JSONObject(body)
            return root.optJSONArray("records") ?: JSONArray()
        }
    }

    private fun JSONObject.optAny(vararg candidates: String): String {
        for (c in candidates) {
            if (has(c) && !isNull(c)) {
                val v = optString(c, "").trim()
                if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
            }
        }
        val keys = keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (candidates.any { it.equals(k, ignoreCase = true) } && !isNull(k)) {
                val v = optString(k, "").trim()
                if (v.isNotEmpty() && !v.equals("null", ignoreCase = true)) return v
            }
        }
        return ""
    }

    private fun normalizeDateToIso(raw: String): String {
        val trimmed = raw.trim()
        // data.gov.in AGMARKNET usually formats dates as dd/MM/yyyy
        val slashParts = trimmed.split("/")
        if (slashParts.size == 3 && slashParts[2].length == 4) {
            val d = slashParts[0].toIntOrNull() ?: return AgriReferenceData.todayIso()
            val m = slashParts[1].toIntOrNull() ?: return AgriReferenceData.todayIso()
            val y = slashParts[2].toIntOrNull() ?: return AgriReferenceData.todayIso()
            return "%04d-%02d-%02d".format(Locale.US, y, m, d)
        }
        if (trimmed.matches(Regex("^\\d{4}-\\d{2}-\\d{2}.*"))) {
            return trimmed.take(10)
        }
        return AgriReferenceData.todayIso()
    }

    private fun sanitizeError(e: Exception, key: String): String {
        val raw = e.localizedMessage ?: "Unable to reach data.gov.in right now."
        return if (key.isNotEmpty()) raw.replace(key, "[REDACTED]") else raw
    }

    private fun enc(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun currentYear(): Int =
        Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.YEAR)

    private fun currentMonthNameLower(): String {
        val month = Calendar.getInstance(TimeZone.getTimeZone("Asia/Kolkata")).get(Calendar.MONTH)
        val names = listOf(
            "january", "february", "march", "april", "may", "june",
            "july", "august", "september", "october", "november", "december"
        )
        return names.getOrElse(month) { "december" }
    }
}
